package com.example.impulse.data

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import java.util.Locale
import java.util.UUID

// Хранит покупки в SQLite. У каждого пользователя свой список.
class PurchaseRepository(
    context: Context,
    databaseName: String = "impulse.db"
) {
    private val preferences = context.getSharedPreferences(
        "impulse_data", Context.MODE_PRIVATE
    )

    private val databaseHelper = PurchaseDbHelper(context, databaseName)

    // Всегда смотрим, какой аккаунт открыт сейчас.
    private fun currentEmail(): String = preferences
        .getString("user_email", "")
        .orEmpty()
        .trim()
        .lowercase(Locale.ROOT)

    // Список покупок только текущего аккаунта.
    fun getAll(): MutableList<Purchase> {
        val email = currentEmail()
        if (email.isEmpty()) return mutableListOf()

        migrateOldPurchases(email)

        val result = mutableListOf<Purchase>()
        databaseHelper.readableDatabase.query(
            "purchases",
            arrayOf("id", "name", "price", "category", "reason", "end_time"),
            "owner_email = ?",
            arrayOf(email),
            null, null, "end_time ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    Purchase(
                        id = cursor.getString(0),
                        name = cursor.getString(1),
                        price = cursor.getDouble(2),
                        category = cursor.getString(3),
                        reason = cursor.getString(4),
                        endTime = cursor.getLong(5)
                    )
                )
            }
        }
        return result
    }

    // Заменяем список покупок только текущего аккаунта.
    fun saveAll(purchases: List<Purchase>) {
        val email = currentEmail()
        if (email.isEmpty()) return

        migrateOldPurchases(email)
        saveForUser(email, purchases)
    }

    // Получаем накопления только текущего пользователя.
    fun getSavedMoney(): Double {
        val email = currentEmail()
        if (email.isEmpty()) return 0.0

        val key = "saved_money_$email"

        // Один раз переносим старые накопления первому владельцу.
        if (email == OLD_OWNER_EMAIL &&
            !preferences.contains(key) &&
            preferences.contains("saved_money")
        ) {
            preferences.edit()
                .putFloat(key, preferences.getFloat("saved_money", 0f))
                .apply()
        }

        return preferences.getFloat(key, 0f).toDouble()
    }

    // При отказе от покупки прибавляем её цену к личным накоплениям.
    fun addSavedMoney(amount: Double) {
        val email = currentEmail()
        if (email.isEmpty() || !amount.isFinite() || amount <= 0.0) return

        val key = "saved_money_$email"
        val newTotal = getSavedMoney() + amount
        preferences.edit().putFloat(key, newTotal.toFloat()).apply()
    }

    // Запись списка в SQLite. Транзакция не позволит сохранить половину списка.
    private fun saveForUser(email: String, purchases: List<Purchase>) {
        val database = databaseHelper.writableDatabase
        database.beginTransaction()
        try {
            database.delete("purchases", "owner_email = ?", arrayOf(email))

            for (purchase in purchases) {
                val values = ContentValues().apply {
                    put("id", purchase.id)
                    put("owner_email", email)
                    put("name", purchase.name)
                    put("price", purchase.price)
                    put("category", purchase.category)
                    put("reason", purchase.reason)
                    put("end_time", purchase.endTime)
                }
                database.insertOrThrow("purchases", null, values)
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    // Однократный перенос старых покупок из SharedPreferences в SQLite.
    // Старое хранилище сохраняем как резервную копию.
    private fun migrateOldPurchases(email: String) {
        if (email != OLD_OWNER_EMAIL) return
        if (preferences.getBoolean("legacy_sqlite_migrated", false)) return

        val database = databaseHelper.writableDatabase
        val count = DatabaseUtils.queryNumEntries(
            database, "purchases", "owner_email = ?", arrayOf(email)
        )

        if (count == 0L) {
            val oldPurchases = readOldPurchases()
            if (oldPurchases.isNotEmpty()) {
                saveForUser(email, oldPurchases)
            }
        }

        preferences.edit().putBoolean("legacy_sqlite_migrated", true).apply()
    }

    // Читаем старую версию: JSON-список или одну отдельную покупку.
    private fun readOldPurchases(): List<Purchase> {
        val oldJson = preferences.getString("purchases", null)
        if (oldJson != null) {
            return try {
                val array = JSONArray(oldJson)
                val result = mutableListOf<Purchase>()

                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    result.add(
                        Purchase(
                            id = item.optString("id").ifBlank {
                                UUID.randomUUID().toString()
                            },
                            name = item.optString("name"),
                            price = item.optDouble("price", 0.0),
                            category = item.optString("category", "Другое"),
                            reason = item.optString("reason"),
                            endTime = item.optLong("endTime")
                        )
                    )
                }
                result
            } catch (e: Exception) {
                emptyList()
            }
        }

        val oldName = preferences.getString("purchase_name", null)
            ?: return emptyList()

        return listOf(
            Purchase(
                id = UUID.randomUUID().toString(),
                name = oldName,
                price = preferences.getString("purchase_price", "0")
                    ?.toDoubleOrNull() ?: 0.0,
                category = preferences.getString("purchase_category", "Другое")
                    ?: "Другое",
                reason = preferences.getString("purchase_reason", "") ?: "",
                endTime = preferences.getLong("purchase_end_time", 0L)
            )
        )
    }

    fun close() = databaseHelper.close()

    private class PurchaseDbHelper(context: Context, databaseName: String) :
        SQLiteOpenHelper(context, databaseName, null, 1) {

        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE purchases (
                    id TEXT NOT NULL,
                    owner_email TEXT NOT NULL,
                    name TEXT NOT NULL,
                    price REAL NOT NULL,
                    category TEXT NOT NULL,
                    reason TEXT NOT NULL,
                    end_time INTEGER NOT NULL,
                    PRIMARY KEY (owner_email, id)
                )""".trimIndent()
            )
            database.execSQL(
                "CREATE INDEX idx_purchase_owner ON purchases(owner_email)"
            )
        }

        override fun onUpgrade(
            database: SQLiteDatabase,
            oldVersion: Int,
            newVersion: Int
        ) {
            // Пока версия БД равна 1. При изменении таблиц добавим миграцию.
        }
    }

    private companion object {
        // Нужен ТОЛЬКО для переноса данных из старой версии.
        // Все новые аккаунты работают автоматически, без указания почты в коде.
        const val OLD_OWNER_EMAIL = "test1@mail.ru"
    }
}
