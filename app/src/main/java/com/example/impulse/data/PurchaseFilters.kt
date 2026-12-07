package com.example.impulse.data

import java.util.Locale

/** Поиск, фильтрация и сортировка активных покупок. Класс не зависит от Android UI. */
object PurchaseFilters {
    fun filterAndSort(
        purchases: List<Purchase>,
        query: String,
        category: String,
        sort: String
    ): List<Purchase> {
        val normalizedQuery = query.trim().lowercase(Locale.ROOT)
        val filtered = purchases.filter { purchase ->
            val matchesQuery = normalizedQuery.isBlank() || listOf(
                purchase.name,
                purchase.category,
                purchase.reason
            ).any { it.lowercase(Locale.ROOT).contains(normalizedQuery) }
            val matchesCategory = category == "Все категории" || purchase.category == category
            matchesQuery && matchesCategory
        }
        return when (sort) {
            "По названию" -> filtered.sortedBy { it.name.lowercase(Locale.ROOT) }
            "Сначала дешевле" -> filtered.sortedBy { it.price }
            "Сначала дороже" -> filtered.sortedByDescending { it.price }
            else -> filtered.sortedBy { it.endTime }
        }
    }
}
