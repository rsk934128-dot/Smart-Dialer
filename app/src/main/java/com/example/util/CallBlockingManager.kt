package com.example.util

import android.content.Context
import android.content.SharedPreferences
import com.example.data.db.AppDao
import com.example.data.model.BlockPatternType
import com.example.data.model.BlockedNumberEntity
import com.example.data.model.BlockedPatternEntity
import com.example.data.model.SpamReportEntity
import com.example.data.model.SpamRiskLevel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CallBlockDecision(
    val shouldBlock: Boolean,
    val reason: String = "",
    val ruleType: String = "",
    val matchedRuleLabel: String = ""
)

class CallBlockingManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _autoBlockHighRisk = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_BLOCK_HIGH_RISK, true)
    )
    val autoBlockHighRisk: StateFlow<Boolean> = _autoBlockHighRisk.asStateFlow()

    private val _blockHiddenNumbers = MutableStateFlow(
        prefs.getBoolean(KEY_BLOCK_HIDDEN_NUMBERS, false)
    )
    val blockHiddenNumbers: StateFlow<Boolean> = _blockHiddenNumbers.asStateFlow()

    fun isAutoBlockHighRiskEnabled(): Boolean =
        prefs.getBoolean(KEY_AUTO_BLOCK_HIGH_RISK, true)

    fun isBlockHiddenNumbersEnabled(): Boolean =
        prefs.getBoolean(KEY_BLOCK_HIDDEN_NUMBERS, false)

    fun setAutoBlockHighRisk(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_BLOCK_HIGH_RISK, enabled).apply()
        _autoBlockHighRisk.value = enabled
    }

    fun setBlockHiddenNumbers(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_HIDDEN_NUMBERS, enabled).apply()
        _blockHiddenNumbers.value = enabled
    }

    suspend fun evaluateIncomingCall(
        rawNumber: String,
        callerName: String,
        appDao: AppDao
    ): CallBlockDecision {
        val blockedNumbers = appDao.getAllBlockedNumbersSnapshot()
        val enabledPatterns = appDao.getEnabledBlockedPatternsSnapshot()
        val cleanNumber = rawNumber.replace("[^0-9+]".toRegex(), "")
        val spamReport = if (rawNumber.isBlank()) {
            null
        } else {
            appDao.lookupSpamByNumber(rawNumber)
                ?: cleanNumber.takeIf { it.isNotEmpty() }?.let { appDao.lookupSpamByNumber(it) }
                ?: normalizeNumberVariants(rawNumber).firstNotNullOfOrNull { variant ->
                    appDao.lookupSpamByNumber(variant)
                }
        }

        return evaluateCall(
            rawNumber = rawNumber,
            callerName = callerName,
            blockedNumbers = blockedNumbers,
            patterns = enabledPatterns,
            spamReport = spamReport,
            autoBlockHighRisk = isAutoBlockHighRiskEnabled(),
            blockHiddenNumbers = isBlockHiddenNumbersEnabled()
        )
    }

    companion object {
        private const val PREFS_NAME = "call_blocking_prefs"
        private const val KEY_AUTO_BLOCK_HIGH_RISK = "auto_block_high_risk"
        private const val KEY_BLOCK_HIDDEN_NUMBERS = "block_hidden_numbers"

        private val HIDDEN_CALLER_TOKENS = setOf(
            "private",
            "unknown",
            "restricted",
            "anonymous",
            "hidden",
            "withheld",
            "payphone",
            "-1",
            "-2",
            "-3"
        )

        fun isHiddenOrPrivateNumber(rawNumber: String): Boolean {
            val trimmed = rawNumber.trim()
            if (trimmed.isEmpty()) return true
            val normalized = trimmed.lowercase()
            return HIDDEN_CALLER_TOKENS.any { token ->
                normalized == token || normalized.contains(token)
            }
        }

        fun normalizeNumberVariants(rawNumber: String): List<String> {
            val trimmed = rawNumber.trim()
            if (trimmed.isEmpty()) return emptyList()

            val cleaned = trimmed.replace("[^0-9+]".toRegex(), "")
            val digits = trimmed.filter { it.isDigit() }
            val variants = linkedSetOf<String>()

            if (cleaned.isNotEmpty()) variants.add(cleaned)
            if (digits.isNotEmpty()) variants.add(digits)

            if (digits.startsWith("880") && digits.length > 3) {
                val local = digits.removePrefix("880")
                variants.add("0$local")
                variants.add("+$digits")
                variants.add(local)
            } else if (digits.startsWith("0") && digits.length >= 10) {
                val withoutLeadingZero = digits.drop(1)
                variants.add("880$withoutLeadingZero")
                variants.add("+880$withoutLeadingZero")
                variants.add(withoutLeadingZero)
            }

            return variants.toList()
        }

        fun matchesBlockedNumber(rawNumber: String, blocked: BlockedNumberEntity): Boolean {
            val trimmedIncoming = rawNumber.trim()
            val trimmedBlocked = blocked.number.trim()
            if (trimmedIncoming.isEmpty() || trimmedBlocked.isEmpty()) return false
            if (trimmedIncoming.equals(trimmedBlocked, ignoreCase = true)) return true

            val incomingVariants = normalizeNumberVariants(trimmedIncoming)
            val blockedVariants = normalizeNumberVariants(trimmedBlocked)

            if (incomingVariants.any { iv -> blockedVariants.any { bv -> iv == bv } }) {
                return true
            }

            val incomingDigits = trimmedIncoming.filter { it.isDigit() }
            val blockedDigits = trimmedBlocked.filter { it.isDigit() }
            if (incomingDigits.length >= 10 && blockedDigits.length >= 10) {
                if (incomingDigits.takeLast(10) == blockedDigits.takeLast(10)) {
                    return true
                }
            }

            return false
        }

        fun matchesPattern(
            rawNumber: String,
            callerName: String,
            rule: BlockedPatternEntity
        ): Boolean {
            val rawPattern = rule.pattern.trim()
            if (rawPattern.isEmpty()) return false

            val numberTrimmed = rawNumber.trim()
            val variants = normalizeNumberVariants(numberTrimmed)
            val numberDigits = numberTrimmed.filter { it.isDigit() }

            return when (rule.patternType) {
                BlockPatternType.PREFIX -> {
                    val stripped = rawPattern.trimEnd('*').trim()
                    if (stripped.isEmpty()) return false
                    val patternClean = stripped.replace("[^0-9+]".toRegex(), "")
                    val patternDigits = stripped.filter { it.isDigit() }

                    variants.any { variant ->
                        (patternClean.isNotEmpty() && variant.startsWith(patternClean)) ||
                            (patternDigits.isNotEmpty() && variant.filter { it.isDigit() }.startsWith(patternDigits))
                    } || numberTrimmed.startsWith(stripped, ignoreCase = true)
                }

                BlockPatternType.CONTAINS -> {
                    val stripped = rawPattern.trim('*').trim()
                    if (stripped.isEmpty()) return false
                    val patternClean = stripped.replace("[^0-9+]".toRegex(), "")
                    val patternDigits = stripped.filter { it.isDigit() }

                    variants.any { variant ->
                        (patternClean.isNotEmpty() && variant.contains(patternClean)) ||
                            (patternDigits.isNotEmpty() && variant.filter { it.isDigit() }.contains(patternDigits))
                    } || numberTrimmed.contains(stripped, ignoreCase = true)
                }

                BlockPatternType.SUFFIX -> {
                    val stripped = rawPattern.trimStart('*').trim()
                    if (stripped.isEmpty()) return false
                    val patternDigits = stripped.filter { it.isDigit() }

                    (patternDigits.isNotEmpty() && numberDigits.endsWith(patternDigits)) ||
                        numberTrimmed.endsWith(stripped, ignoreCase = true)
                }

                BlockPatternType.WILDCARD -> {
                    val compactPattern = rawPattern.replace("[\\s-]".toRegex(), "")
                    if (compactPattern.isEmpty()) return false
                    val regex = wildcardToRegex(compactPattern)
                    variants.any { regex.matches(it) } || regex.matches(numberTrimmed.replace("[\\s-]".toRegex(), ""))
                }

                BlockPatternType.SPAM_KEYWORD -> {
                    (callerName.isNotBlank() && callerName.contains(rawPattern, ignoreCase = true)) ||
                        (numberTrimmed.isNotBlank() && numberTrimmed.contains(rawPattern, ignoreCase = true))
                }
            }
        }

        private fun wildcardToRegex(wildcardPattern: String): Regex {
            val sb = StringBuilder("^")
            for (ch in wildcardPattern) {
                when (ch) {
                    '*' -> sb.append(".*")
                    '?' -> sb.append(".")
                    else -> sb.append(Regex.escape(ch.toString()))
                }
            }
            sb.append("$")
            return Regex(sb.toString(), RegexOption.IGNORE_CASE)
        }

        fun evaluateCall(
            rawNumber: String,
            callerName: String = "",
            blockedNumbers: List<BlockedNumberEntity> = emptyList(),
            patterns: List<BlockedPatternEntity> = emptyList(),
            spamReport: SpamReportEntity? = null,
            autoBlockHighRisk: Boolean = true,
            blockHiddenNumbers: Boolean = false
        ): CallBlockDecision {
            if (blockHiddenNumbers && isHiddenOrPrivateNumber(rawNumber)) {
                return CallBlockDecision(
                    shouldBlock = true,
                    reason = "Private or hidden caller ID blocked",
                    ruleType = "HIDDEN_NUMBER",
                    matchedRuleLabel = "Block Hidden Numbers"
                )
            }

            val exactMatch = blockedNumbers.firstOrNull { matchesBlockedNumber(rawNumber, it) }
            if (exactMatch != null) {
                return CallBlockDecision(
                    shouldBlock = true,
                    reason = exactMatch.reason.ifBlank { "Blocked by personal blacklist" },
                    ruleType = "EXACT_NUMBER",
                    matchedRuleLabel = exactMatch.name.ifBlank { exactMatch.number }
                )
            }

            val patternMatch = patterns.firstOrNull { it.isEnabled && matchesPattern(rawNumber, callerName, it) }
            if (patternMatch != null) {
                return CallBlockDecision(
                    shouldBlock = true,
                    reason = patternMatch.reason.ifBlank { "Matched spam pattern ${patternMatch.pattern}" },
                    ruleType = "SPAM_PATTERN",
                    matchedRuleLabel = patternMatch.label.ifBlank { patternMatch.pattern }
                )
            }

            if (autoBlockHighRisk && spamReport != null && spamReport.riskLevel == SpamRiskLevel.HIGH_RISK) {
                return CallBlockDecision(
                    shouldBlock = true,
                    reason = "Auto-blocked high-risk spam (${spamReport.category})",
                    ruleType = "HIGH_RISK_SPAM",
                    matchedRuleLabel = spamReport.reportedName.ifBlank { spamReport.number }
                )
            }

            return CallBlockDecision(shouldBlock = false)
        }
    }
}
