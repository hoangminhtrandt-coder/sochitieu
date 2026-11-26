package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.util.TimeUtils

@Entity(tableName = "category_budgets")
data class CategoryBudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ledgerId: String = DefaultLedgers.DEFAULT_LEDGER_ID,
    val categoryId: String,
    val categoryName: String,
    val monthlyLimit: Double,
    val month: Int,
    val year: Int,
    val updatedAt: Long = TimeUtils.currentTimeMillis()
)
