package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.util.TimeUtils
import com.example.util.randomUuid

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey
    val id: String = randomUuid(),
    val name: String,
    val iconName: String = "Category",
    val color: Long = 0xFF0F766E,
    val type: TransactionType = TransactionType.EXPENSE,
    val budgetLimit: Double = 0.0,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = TimeUtils.currentTimeMillis()
) {
    fun toCategory(): Category {
        return Category(
            id = id,
            name = name,
            iconName = iconName,
            color = color,
            type = type
        )
    }
}
