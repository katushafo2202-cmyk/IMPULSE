package com.example.impulse.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.impulse.data.Purchase
import com.example.impulse.data.PurchaseRepository

// Посредник между экраном и базой данных.
class PurchaseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PurchaseRepository(application)

    fun getPurchases(): MutableList<Purchase> = repository.getAll()

    fun savePurchases(purchases: List<Purchase>) = repository.saveAll(purchases)

    fun getSavedMoney(): Double = repository.getSavedMoney()

    fun addSavedMoney(amount: Double) = repository.addSavedMoney(amount)

    override fun onCleared() {
        repository.close()
        super.onCleared()
    }
}
