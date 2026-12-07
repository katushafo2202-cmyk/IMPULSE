package com.example.impulse.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PurchaseRepositoryTest {

    private lateinit var context: Context
    private lateinit var repository: PurchaseRepository

    private val databaseName = "purchase_repository_test.db"

    @Before
    fun setUp() {
        // Для работы с базой приложения используем targetContext.
        context = InstrumentationRegistry
            .getInstrumentation()
            .targetContext

        context.deleteDatabase(databaseName)

        context.getSharedPreferences(
            "impulse_data",
            Context.MODE_PRIVATE
        ).edit()
            .clear()
            .putString("user_email", "first@example.org")
            .commit()

        repository = PurchaseRepository(context, databaseName)
    }

    @After
    fun tearDown() {
        repository.close()
        context.deleteDatabase(databaseName)

        context.getSharedPreferences(
            "impulse_data",
            Context.MODE_PRIVATE
        ).edit()
            .clear()
            .commit()
    }

    @Test
    fun getAll_returnsEmptyList() {
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun saveAllAndGetAll_returnsSavedPurchase() {
        val purchase = Purchase(
            id = "1",
            name = "Платье",
            price = 4900.0,
            category = "Одежда",
            reason = "Для особого случая",
            endTime = 1800000000000L
        )

        repository.saveAll(listOf(purchase))

        val result = repository.getAll()

        assertEquals(1, result.size)
        assertEquals(purchase, result[0])
    }

    @Test
    fun saveAll_replacesOldList() {
        val firstPurchase = Purchase(
            id = "1",
            name = "Платье",
            price = 4900.0,
            category = "Одежда",
            reason = "Покупка 1",
            endTime = 1800000000000L
        )

        val secondPurchase = Purchase(
            id = "2",
            name = "Наушники",
            price = 7500.0,
            category = "Техника",
            reason = "Покупка 2",
            endTime = 1800000000000L
        )

        repository.saveAll(listOf(firstPurchase))
        repository.saveAll(listOf(secondPurchase))

        val result = repository.getAll()

        assertEquals(1, result.size)
        assertEquals(secondPurchase, result[0])
    }
}
