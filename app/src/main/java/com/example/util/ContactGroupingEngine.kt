package com.example.util

import com.example.data.model.CallLogEntity
import com.example.data.model.CallType
import com.example.data.model.ContactEntity
import com.example.ui.viewmodel.AppLanguage
import java.util.Locale

enum class ContactGroupingMode(
    val labelEn: String,
    val labelBn: String
) {
    ALL("All", "সকল"),
    FREQUENCY("Call Frequency", "কল ফ্রিকোয়েন্সি"),
    RECENCY("Recent Calls", "সাম্প্রতিক কল"),
    RELATIONSHIP("Relationship", "সম্পর্ক ট্যাগ")
}

data class ContactInteractionMetrics(
    val callCount: Int = 0,
    val lastCallTimestamp: Long? = null,
    val totalDurationSeconds: Long = 0L,
    val lastCallType: CallType? = null,
    val resolvedRelationshipTag: String = "General"
)

data class ContactWithMetrics(
    val contact: ContactEntity,
    val metrics: ContactInteractionMetrics
)

data class ContactGroupSection(
    val key: String,
    val titleEn: String,
    val titleBn: String,
    val subtitleEn: String,
    val subtitleBn: String,
    val contacts: List<ContactWithMetrics>
)

object ContactGroupingEngine {

    private const val MILLIS_PER_HOUR = 60L * 60L * 1000L
    private const val MILLIS_PER_DAY = 24L * MILLIS_PER_HOUR

    val PRESET_RELATIONSHIP_TAGS = listOf(
        "Family",
        "Friends",
        "Work",
        "Business",
        "VIP",
        "Medical",
        "Services",
        "General"
    )

    fun buildContactsWithMetrics(
        contacts: List<ContactEntity>,
        callLogs: List<CallLogEntity>
    ): List<ContactWithMetrics> {
        if (contacts.isEmpty()) return emptyList()

        val logsByKey = HashMap<String, MutableList<CallLogEntity>>()
        callLogs.forEach { log ->
            val key = normalizeKey(log.number)
            if (key.isNotEmpty()) {
                logsByKey.getOrPut(key) { mutableListOf() }.add(log)
            }
        }

        return contacts.map { contact ->
            val contactKey = normalizeKey(contact.phoneNumber)
            val matchedLogs = if (contactKey.isNotEmpty()) {
                logsByKey[contactKey].orEmpty()
            } else {
                emptyList()
            }
            val latest = matchedLogs.maxByOrNull { it.timestamp }
            val totalDuration = matchedLogs.sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val resolvedTag = resolveRelationshipTag(contact)

            ContactWithMetrics(
                contact = contact,
                metrics = ContactInteractionMetrics(
                    callCount = matchedLogs.size,
                    lastCallTimestamp = latest?.timestamp,
                    totalDurationSeconds = totalDuration,
                    lastCallType = latest?.type,
                    resolvedRelationshipTag = resolvedTag
                )
            )
        }
    }

    fun groupContacts(
        contacts: List<ContactEntity>,
        callLogs: List<CallLogEntity>,
        mode: ContactGroupingMode,
        nowMillis: Long = System.currentTimeMillis(),
        relationshipFilterTag: String? = null
    ): List<ContactGroupSection> {
        val enriched = buildContactsWithMetrics(contacts, callLogs)
        if (enriched.isEmpty()) return emptyList()

        return when (mode) {
            ContactGroupingMode.ALL -> listOf(
                ContactGroupSection(
                    key = "all_contacts",
                    titleEn = "All Contacts",
                    titleBn = "সকল কন্টাক্ট",
                    subtitleEn = "${enriched.size} contacts",
                    subtitleBn = "${enriched.size} জন কন্টাক্ট",
                    contacts = enriched.sortedWith(
                        compareByDescending<ContactWithMetrics> { it.contact.isFavorite }
                            .thenBy { it.contact.name.lowercase(Locale.ENGLISH) }
                    )
                )
            )

            ContactGroupingMode.FREQUENCY -> groupByFrequency(enriched)
            ContactGroupingMode.RECENCY -> groupByRecency(enriched, nowMillis)
            ContactGroupingMode.RELATIONSHIP -> groupByRelationship(enriched, relationshipFilterTag)
        }
    }

    private fun groupByFrequency(items: List<ContactWithMetrics>): List<ContactGroupSection> {
        val frequent = mutableListOf<ContactWithMetrics>()
        val regular = mutableListOf<ContactWithMetrics>()
        val occasional = mutableListOf<ContactWithMetrics>()
        val neverCalled = mutableListOf<ContactWithMetrics>()

        items.forEach { item ->
            when {
                item.metrics.callCount >= 5 -> frequent.add(item)
                item.metrics.callCount in 2..4 -> regular.add(item)
                item.metrics.callCount == 1 -> occasional.add(item)
                else -> neverCalled.add(item)
            }
        }

        val freqSorter = compareByDescending<ContactWithMetrics> { it.metrics.callCount }
            .thenByDescending { it.metrics.totalDurationSeconds }
            .thenBy { it.contact.name.lowercase(Locale.ENGLISH) }

        val sections = mutableListOf<ContactGroupSection>()
        if (frequent.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "freq_high",
                    titleEn = "Frequent Callers (5+ Calls)",
                    titleBn = "সর্বাধিক কল (৫+ বার)",
                    subtitleEn = "Your top recurring conversations",
                    subtitleBn = "সবচেয়ে বেশি যোগাযোগ হওয়া কন্টাক্ট",
                    contacts = frequent.sortedWith(freqSorter)
                )
            )
        }
        if (regular.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "freq_regular",
                    titleEn = "Regular Contacts (2–4 Calls)",
                    titleBn = "নিয়মিত কন্টাক্ট (২–৪ বার)",
                    subtitleEn = "Consistent recent call activity",
                    subtitleBn = "নিয়মিত কথোপকথন",
                    contacts = regular.sortedWith(freqSorter)
                )
            )
        }
        if (occasional.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "freq_occasional",
                    titleEn = "Occasional (1 Call)",
                    titleBn = "মাঝেমধ্যে (১ বার)",
                    subtitleEn = "Single recorded call interaction",
                    subtitleBn = "একবার কথা হয়েছে",
                    contacts = occasional.sortedWith(freqSorter)
                )
            )
        }
        if (neverCalled.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "freq_none",
                    titleEn = "No Call History Yet",
                    titleBn = "এখনও কোনো কল নেই",
                    subtitleEn = "Saved contacts without logged calls",
                    subtitleBn = "সংরক্ষিত কিন্তু এখনও কল হয়নি",
                    contacts = neverCalled.sortedBy { it.contact.name.lowercase(Locale.ENGLISH) }
                )
            )
        }
        return sections
    }

    private fun groupByRecency(
        items: List<ContactWithMetrics>,
        nowMillis: Long
    ): List<ContactGroupSection> {
        val last24Hours = mutableListOf<ContactWithMetrics>()
        val last7Days = mutableListOf<ContactWithMetrics>()
        val last30Days = mutableListOf<ContactWithMetrics>()
        val olderOrNone = mutableListOf<ContactWithMetrics>()

        items.forEach { item ->
            val ts = item.metrics.lastCallTimestamp
            if (ts == null) {
                olderOrNone.add(item)
            } else {
                val ageMs = (nowMillis - ts).coerceAtLeast(0L)
                when {
                    ageMs <= MILLIS_PER_DAY -> last24Hours.add(item)
                    ageMs <= 7L * MILLIS_PER_DAY -> last7Days.add(item)
                    ageMs <= 30L * MILLIS_PER_DAY -> last30Days.add(item)
                    else -> olderOrNone.add(item)
                }
            }
        }

        val recencySorter = compareByDescending<ContactWithMetrics> { it.metrics.lastCallTimestamp ?: Long.MIN_VALUE }
            .thenBy { it.contact.name.lowercase(Locale.ENGLISH) }

        val sections = mutableListOf<ContactGroupSection>()
        if (last24Hours.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "rec_24h",
                    titleEn = "Today (Last 24 Hours)",
                    titleBn = "আজ (গত ২৪ ঘণ্টা)",
                    subtitleEn = "Most recent phone interactions",
                    subtitleBn = "সাম্প্রতিকতম কথোপকথন",
                    contacts = last24Hours.sortedWith(recencySorter)
                )
            )
        }
        if (last7Days.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "rec_7d",
                    titleEn = "This Week (2–7 Days)",
                    titleBn = "এই সপ্তাহ (২–৭ দিন)",
                    subtitleEn = "Active connections this week",
                    subtitleBn = "এই সপ্তাহের যোগাযোগ",
                    contacts = last7Days.sortedWith(recencySorter)
                )
            )
        }
        if (last30Days.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "rec_30d",
                    titleEn = "This Month (8–30 Days)",
                    titleBn = "এই মাস (৮–৩০ দিন)",
                    subtitleEn = "Contacted within the past month",
                    subtitleBn = "গত এক মাসের মধ্যে যোগাযোগ",
                    contacts = last30Days.sortedWith(recencySorter)
                )
            )
        }
        if (olderOrNone.isNotEmpty()) {
            sections.add(
                ContactGroupSection(
                    key = "rec_older",
                    titleEn = "Older / No Recent Calls",
                    titleBn = "পুরনো / সাম্প্রতিক কল নেই",
                    subtitleEn = "Over 30 days ago or never called",
                    subtitleBn = "৩০ দিনের বেশি পুরনো বা কল হয়নি",
                    contacts = olderOrNone.sortedWith(recencySorter)
                )
            )
        }
        return sections
    }

    private fun groupByRelationship(
        items: List<ContactWithMetrics>,
        filterTag: String?
    ): List<ContactGroupSection> {
        val filtered = if (filterTag.isNullOrBlank()) {
            items
        } else {
            items.filter { it.metrics.resolvedRelationshipTag.equals(filterTag, ignoreCase = true) }
        }

        val grouped = filtered.groupBy { it.metrics.resolvedRelationshipTag }
        val priorityOrder = PRESET_RELATIONSHIP_TAGS.withIndex().associate { (i, tag) -> tag.lowercase(Locale.ENGLISH) to i }

        return grouped.entries
            .sortedWith(
                compareBy<Map.Entry<String, List<ContactWithMetrics>>>(
                    { priorityOrder[it.key.lowercase(Locale.ENGLISH)] ?: Int.MAX_VALUE },
                    { it.key.lowercase(Locale.ENGLISH) }
                )
            )
            .map { (tag, groupItems) ->
                val sortedContacts = groupItems.sortedWith(
                    compareByDescending<ContactWithMetrics> { it.contact.isFavorite }
                        .thenByDescending { it.metrics.callCount }
                        .thenBy { it.contact.name.lowercase(Locale.ENGLISH) }
                )
                ContactGroupSection(
                    key = "rel_${tag.lowercase(Locale.ENGLISH).replace(" ", "_")}",
                    titleEn = tag,
                    titleBn = localizeRelationshipTagBn(tag),
                    subtitleEn = "${sortedContacts.size} contact${if (sortedContacts.size == 1) "" else "s"} tagged $tag",
                    subtitleBn = "$tag ট্যাগে ${sortedContacts.size} জন কন্টাক্ট",
                    contacts = sortedContacts
                )
            }
    }

    fun resolveRelationshipTag(contact: ContactEntity): String {
        val explicit = contact.relationshipTag.trim()
        if (explicit.isNotEmpty()) {
            return explicit.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
        }

        val combined = "${contact.name} ${contact.label} ${contact.company} ${contact.notes}".lowercase(Locale.ENGLISH)
        return when {
            combined.contains("mom") || combined.contains("dad") || combined.contains("mother") ||
                combined.contains("father") || combined.contains("sister") || combined.contains("brother") ||
                combined.contains("wife") || combined.contains("husband") || combined.contains("family") ||
                combined.contains("home") -> "Family"

            combined.contains("dr.") || combined.contains("doctor") || combined.contains("hospital") ||
                combined.contains("clinic") || combined.contains("physician") || combined.contains("med") -> "Medical"

            combined.contains("partner") || combined.contains("legal") || combined.contains("client") ||
                combined.contains("corp") || combined.contains("international") || combined.contains("business") ||
                combined.contains("vendor") -> "Business"

            combined.contains("work") || combined.contains("engineer") || combined.contains("systems") ||
                combined.contains("telecom") || combined.contains("labs") || combined.contains("gateway") ||
                combined.contains("office") || combined.contains("colleague") -> "Work"

            combined.contains("personal") || combined.contains("friend") || combined.contains("design") ||
                combined.contains("studio") || combined.contains("club") -> "Friends"

            combined.contains("bank") || combined.contains("courier") || combined.contains("delivery") ||
                combined.contains("support") || combined.contains("service") -> "Services"

            contact.isFavorite -> "VIP"
            else -> "General"
        }
    }

    fun availableRelationshipTags(contacts: List<ContactEntity>): List<String> {
        val dynamicTags = contacts.map { resolveRelationshipTag(it) }.distinct()
        return (PRESET_RELATIONSHIP_TAGS + dynamicTags)
            .distinctBy { it.lowercase(Locale.ENGLISH) }
    }

    fun formatRelativeInteraction(
        timestampMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
        language: AppLanguage = AppLanguage.ENGLISH
    ): String {
        if (timestampMillis == null) {
            return if (language == AppLanguage.BENGALI) "কল নেই" else "No calls"
        }
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val mins = diff / (60L * 1000L)
        val hours = diff / MILLIS_PER_HOUR
        val days = diff / MILLIS_PER_DAY
        return when {
            mins < 1 -> if (language == AppLanguage.BENGALI) "এইমাত্র" else "Just now"
            mins < 60 -> if (language == AppLanguage.BENGALI) "${mins}মি আগে" else "${mins}m ago"
            hours < 24 -> if (language == AppLanguage.BENGALI) "${hours}ঘ আগে" else "${hours}h ago"
            days < 30 -> if (language == AppLanguage.BENGALI) "${days}দি আগে" else "${days}d ago"
            else -> if (language == AppLanguage.BENGALI) "১মাস+" else "30d+"
        }
    }

    fun localizeRelationshipTagBn(tag: String): String {
        return when (tag.lowercase(Locale.ENGLISH)) {
            "family" -> "পরিবার"
            "friends" -> "বন্ধু"
            "work" -> "কর্মক্ষেত্র"
            "business" -> "ব্যবসা"
            "vip" -> "ভিআইপি"
            "medical" -> "চিকিৎসা"
            "services" -> "সেবা"
            "general" -> "সাধারণ"
            else -> tag
        }
    }

    fun normalizeKey(phoneNumber: String): String {
        val digits = phoneNumber.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }
}
