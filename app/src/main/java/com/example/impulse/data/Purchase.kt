package com.example.impulse.data

// Описываем одну покупку
data class Purchase(
    val id: String,
    val name: String,
    val price: Double,
    val category: String,
    val reason: String,
    val endTime: Long
)
