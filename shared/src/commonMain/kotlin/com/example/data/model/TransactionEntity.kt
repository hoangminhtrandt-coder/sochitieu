package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.util.TimeUtils
import com.example.util.randomUuid

enum class TransactionType {
    EXPENSE,
    INCOME
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uuid: String = randomUuid(),
    val ledgerId: String = DefaultLedgers.DEFAULT_LEDGER_ID,
    val type: TransactionType,
    val amount: Double,
    val categoryId: String,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val date: Long,
    val note: String = "",
    val wallet: String = "Tiền mặt",
    val invoiceUri: String? = null,
    val updatedAt: Long = TimeUtils.currentTimeMillis(),
    val isDeleted: Boolean = false
)
