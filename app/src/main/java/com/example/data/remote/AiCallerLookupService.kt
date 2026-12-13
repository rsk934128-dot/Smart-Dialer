package com.example.data.remote

import android.util.Log
import com.example.data.model.CarrierInfo
import com.example.data.model.SpamReportEntity
import com.example.data.model.SpamRiskLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiCallerLookupService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiCallerInsights(
    val suggestedName: String,
    val callerCategory: String,
    val riskLevel: SpamRiskLevel,
    val confidencePercent: Int,
    val carrierAndRegion: String,
    val detailsSummary: String,
    val indicators: List<String>
)

sealed interface AiCallerLookupState {
    data object Idle : AiCallerLookupState
    data object NotNeeded : AiCallerLookupState
    data object Loading : AiCallerLookupState
    data class Success(val insights: AiCallerInsights, val modelUsed: String) : AiCallerLookupState
    data class Error(val message: String) : AiCallerLookupState
}

interface CallerIntelligenceProvider {
    suspend fun identifyUnknownCaller(
        rawNumber: String,
        carrierInfo: CarrierInfo,
        callerDisplayName: String = "",
        localSpamReport: SpamReportEntity? = null
    ): Pair<AiCallerInsights, String>
}

class AiCallerLookupService : CallerIntelligenceProvider {

    private val lookupSchema = Schema.obj(
        properties = mapOf(
            "suggestedName" to Schema.string(
                description = "Likely caller identity, organization type, or clear descriptive label when unknown"
            ),
            "callerCategory" to Schema.enumeration(
                values = listOf(
                    "Personal Mobile",
                    "Business / Enterprise",
                    "Telemarketer / Promo",
                    "VoIP / Automated",
                    "Fraud / Phishing Risk",
                    "Government / Helpline",
                    "Unknown Caller"
                ),
                description = "Caller classification category"
            ),
            "riskLevel" to Schema.enumeration(
                values = listOf("SAFE", "SUSPICIOUS", "HIGH_RISK"),
                description = "Estimated call safety risk"
            ),
            "confidencePercent" to Schema.integer(
                description = "Confidence score between 0 and 100"
            ),
            "carrierAndRegion" to Schema.string(
                description = "Concise carrier, line type, and region/country string"
            ),
            "detailsSummary" to Schema.string(
                description = "1-2 concise sentences explaining who likely owns this number pattern and safety guidance"
            ),
            "indicators" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 brief factual signals about prefix, number structure, CNAM, or risk"
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            "You are a real-time telecom Caller ID and fraud-screening intelligence assistant for Smart Dialer. " +
                "Analyze incoming phone numbers, telecom prefixes, carrier metadata, CNAM caller display names, and spam indicators. " +
                "Never invent a fake specific person's full name if no personal name signal is provided; instead give a clear factual label " +
                "(e.g. 'VoIP Promotional Desk (096)', 'Unknown Grameenphone Subscriber', 'Bank Helpline Shortcode'). " +
                "Keep detailsSummary crisp and readable during an active incoming ring."
        )
    }

    private fun createLookupConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lookupSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = createLookupConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = createLookupConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
    }

    override suspend fun identifyUnknownCaller(
        rawNumber: String,
        carrierInfo: CarrierInfo,
        callerDisplayName: String,
        localSpamReport: SpamReportEntity?
    ): Pair<AiCallerInsights, String> {
        val prompt = buildLookupPrompt(rawNumber, carrierInfo, callerDisplayName, localSpamReport)
        return runWithFallback { model, modelName ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            val jsonString = buffer.toString()
            if (jsonString.isBlank()) {
                throw IllegalStateException("Firebase AI returned an empty caller analysis response.")
            }
            parseCallerInsightsJson(jsonString) to modelName
        }
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                block(primaryModel, PRIMARY_MODEL_NAME)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; failing over to $FALLBACK_MODEL_NAME", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            block(fallbackModel, FALLBACK_MODEL_NAME)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    companion object {
        fun buildLookupPrompt(
            rawNumber: String,
            carrierInfo: CarrierInfo,
            callerDisplayName: String,
            localSpamReport: SpamReportEntity?
        ): String = buildString {
            appendLine("Identify and assess this incoming unknown call in real time:")
            appendLine("- Phone Number: $rawNumber")
            appendLine("- Detected Telecom Carrier: ${carrierInfo.name}")
            appendLine("- Country / Dial Code: ${carrierInfo.country} (${carrierInfo.countryCode.ifBlank { "N/A" }})")
            if (carrierInfo.circle.isNotBlank()) {
                appendLine("- Network Circle / Type: ${carrierInfo.circle}")
            }
            if (callerDisplayName.isNotBlank()) {
                appendLine("- Network Caller Display Name (CNAM): $callerDisplayName")
            } else {
                appendLine("- Network Caller Display Name (CNAM): Not provided")
            }
            if (localSpamReport != null) {
                appendLine(
                    "- Local Spam Registry Signal: ${localSpamReport.reportedName} " +
                        "(${localSpamReport.category}, ${localSpamReport.reportsCount} reports, ${localSpamReport.riskLevel})"
                )
                if (localSpamReport.notes.isNotBlank()) {
                    appendLine("- Community Notes: ${localSpamReport.notes}")
                }
            } else {
                appendLine("- Local Spam Registry Signal: None yet")
            }
            appendLine("Return structured JSON matching the response schema.")
        }

        fun parseCallerInsightsJson(jsonString: String): AiCallerInsights {
            val json = JSONObject(jsonString)
            val suggestedName = json.optString("suggestedName").ifBlank { "Unknown Caller" }
            val callerCategory = json.optString("callerCategory").ifBlank { "Unknown Caller" }
            val riskLevelStr = json.optString("riskLevel", "SAFE").uppercase()
            val riskLevel = when (riskLevelStr) {
                "HIGH_RISK" -> SpamRiskLevel.HIGH_RISK
                "SUSPICIOUS" -> SpamRiskLevel.SUSPICIOUS
                else -> SpamRiskLevel.SAFE
            }
            val confidence = json.optInt("confidencePercent", 50).coerceIn(0, 100)
            val carrierAndRegion = json.optString("carrierAndRegion")
            val detailsSummary = json.optString("detailsSummary")
            val indicatorsJson = json.optJSONArray("indicators")
            val indicators = buildList {
                if (indicatorsJson != null) {
                    for (i in 0 until indicatorsJson.length()) {
                        val item = indicatorsJson.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }

            return AiCallerInsights(
                suggestedName = suggestedName,
                callerCategory = callerCategory,
                riskLevel = riskLevel,
                confidencePercent = confidence,
                carrierAndRegion = carrierAndRegion,
                detailsSummary = detailsSummary,
                indicators = indicators
            )
        }
    }
}
