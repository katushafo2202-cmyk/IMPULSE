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
class PurchaseAccountIsolationTest {

    private lateinit var context: Context
    private lateinit var repository: PurchaseRepository

    private val databaseName = "impulse_account_isolation_test.db"

    @Before
    fun setUp() {
        // Используем контекст основного приложения, а не тестового APK.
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

    private fun purchase(id: String) = Purchase(
        id = id,
        name = "Платье",
        price = 4900.0,
        category = "Одежда",
        reason = "На праздник",
        endTime = 1800000000000L
    )

    @Test
    fun emptyAccount_hasNoPurchases() {
        assertTrue(repository.getAll().isEmpty())
    }

    @Test
    fun saveAndReadPurchase() {
        repository.saveAll(listOf(purchase("1")))

        assertEquals(
            listOf(purchase("1")),
            repository.getAll()
        )
    }

    @Test
    fun saveAll_replacesList() {
        repository.saveAll(listOf(purchase("1")))
        repository.saveAll(listOf(purchase("2")))

        assertEquals(
            listOf(purchase("2")),
            repository.getAll()
        )
    }

    @Test
    fun twoAccounts_haveSeparatePurchasesAndMoney() {
        val preferences = context.getSharedPreferences(
            "impulse_data",
            Context.MODE_PRIVATE
        )

        repository.saveAll(listOf(purchase("1")))
        repository.addSavedMoney(4900.0)

        preferences.edit()
            .putString("user_email", "second@example.org")
            .commit()

        assertTrue(repository.getAll().isEmpty())
        assertEquals(0.0, repository.getSavedMoney(), 0.01)

        repository.saveAll(listOf(purchase("2")))

        preferences.edit()
            .putString("user_email", "first@example.org")
            .commit()

        assertEquals(
            listOf(purchase("1")),
            repository.getAll()
        )
        assertEquals(4900.0, repository.getSavedMoney(), 0.01)
    }
}
