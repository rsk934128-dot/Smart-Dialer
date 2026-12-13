package com.example.util

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.ContactEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FavoritesQuickDialManager(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _quickDialOrderIds = MutableStateFlow(loadOrderIds())
    val quickDialOrderIds: StateFlow<List<Long>> = _quickDialOrderIds.asStateFlow()

    private val _isCompactGrid = MutableStateFlow(prefs.getBoolean(KEY_COMPACT_GRID, false))
    val isCompactGrid: StateFlow<Boolean> = _isCompactGrid.asStateFlow()

    fun setCompactGrid(compact: Boolean) {
        prefs.edit().putBoolean(KEY_COMPACT_GRID, compact).apply()
        _isCompactGrid.value = compact
    }

    fun toggleCompactGrid() {
        setCompactGrid(!_isCompactGrid.value)
    }

    fun moveContact(contactId: Long, delta: Int, currentSortedIds: List<Long>) {
        if (currentSortedIds.size < 2 || delta == 0) return
        val mutable = currentSortedIds.toMutableList()
        val index = mutable.indexOf(contactId)
        if (index < 0) return
        val targetIndex = (index + delta).coerceIn(0, mutable.lastIndex)
        if (targetIndex == index) return
        val item = mutable.removeAt(index)
        mutable.add(targetIndex, item)
        saveOrderIds(mutable)
    }

    fun pinContactFirst(contactId: Long, currentSortedIds: List<Long>) {
        val mutable = currentSortedIds.toMutableList()
        mutable.remove(contactId)
        mutable.add(0, contactId)
        saveOrderIds(mutable)
    }

    fun ensureContactInOrder(contactId: Long) {
        val current = _quickDialOrderIds.value
        if (contactId !in current) {
            saveOrderIds(current + contactId)
        }
    }

    fun removeContactFromOrder(contactId: Long) {
        val current = _quickDialOrderIds.value
        if (contactId in current) {
            saveOrderIds(current.filterNot { it == contactId })
        }
    }

    private fun saveOrderIds(ids: List<Long>) {
        val serialized = ids.distinct().joinToString(",")
        prefs.edit().putString(KEY_ORDER_IDS, serialized).apply()
        _quickDialOrderIds.value = ids.distinct()
    }

    private fun loadOrderIds(): List<Long> {
        val raw = prefs.getString(KEY_ORDER_IDS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .distinct()
    }

    companion object {
        private const val PREFS_NAME = "favorites_quick_dial_prefs"
        private const val KEY_ORDER_IDS = "quick_dial_order_ids"
        private const val KEY_COMPACT_GRID = "quick_dial_compact_grid"

        fun sortFavorites(
            favorites: List<ContactEntity>,
            orderIds: List<Long>
        ): List<ContactEntity> {
            if (favorites.isEmpty() || orderIds.isEmpty()) {
                return favorites.sortedBy { it.name.lowercase() }
            }
            val rankMap = orderIds.withIndex().associate { (idx, id) -> id to idx }
            return favorites.sortedWith(
                compareBy<ContactEntity>(
                    { rankMap[it.id] ?: Int.MAX_VALUE },
                    { it.name.lowercase() }
                )
            )
        }

        fun filterContacts(
            contacts: List<ContactEntity>,
            query: String
        ): List<ContactEntity> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return contacts
            val digits = trimmed.filter { it.isDigit() }
            return contacts.filter { c ->
                c.name.contains(trimmed, ignoreCase = true) ||
                    c.phoneNumber.contains(trimmed, ignoreCase = true) ||
                    c.company.contains(trimmed, ignoreCase = true) ||
                    (digits.isNotEmpty() && c.phoneNumber.filter { it.isDigit() }.contains(digits))
            }
        }
    }
}
