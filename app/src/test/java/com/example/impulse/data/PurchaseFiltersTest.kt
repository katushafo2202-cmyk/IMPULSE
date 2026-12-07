package com.example.impulse.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PurchaseFiltersTest {
    private val purchases = listOf(
        Purchase(id = "1", name = "Платье", price = 4900.0, category = "Одежда", reason = "Для праздника", endTime = 3000L),
        Purchase(id = "2", name = "Наушники", price = 7500.0, category = "Техника", reason = "Старые сломались", endTime = 2000L),
        Purchase(id = "3", name = "Кружка", price = 500.0, category = "Для дома", reason = "Для кухни", endTime = 1000L)
    )

    @Test
    fun searchFindsPurchaseByNameIgnoringCase() {
        val result = PurchaseFilters.filterAndSort(
            purchases, "ПЛАТЬЕ", "Все категории", "По сроку"
        )
        assertEquals(listOf("1"), result.map { it.id })
    }

    @Test
    fun searchFindsPurchaseByReason() {
        val result = PurchaseFilters.filterAndSort(
            purchases, "кухни", "Все категории", "По сроку"
        )
        assertEquals(listOf("3"), result.map { it.id })
    }

    @Test
    fun categoryFilterKeepsOnlySelectedCategory() {
        val result = PurchaseFilters.filterAndSort(
            purchases, "", "Техника", "По сроку"
        )
        assertEquals(listOf("2"), result.map { it.id })
    }

    @Test
    fun sortByPriceAscending() {
        val result = PurchaseFilters.filterAndSort(
            purchases, "", "Все категории", "Сначала дешевле"
        )
        assertEquals(listOf("3", "1", "2"), result.map { it.id })
    }

    @Test
    fun sortByPriceDescending() {
        val result = PurchaseFilters.filterAndSort(
            purchases, "", "Все категории", "Сначала дороже"
        )
        assertEquals(listOf("2", "1", "3"), result.map { it.id })
    }
}
