package com.example.sync

import androidx.annotation.Keep
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreLedger(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val iconName: String = "AccountBalanceWallet",
    val color: Long = 0xFF059669L,
    val defaultLedger: Boolean = false,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): LedgerEntity = LedgerEntity(
        id = id.ifBlank { DefaultLedgers.DEFAULT_LEDGER_ID },
        name = name.ifBlank { "Sổ chi tiêu" },
        description = description,
        iconName = iconName.ifBlank { "AccountBalanceWallet" },
        color = color,
        isDefault = defaultLedger,
        createdAt = createdAt?.toDate()?.time ?: clientUpdatedAt.takeIf { it > 0 } ?: System.currentTimeMillis(),
        updatedAt = clientUpdatedAt.takeIf { it > 0 } ?: updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    companion object {
        fun toCreateMap(userId: String, ledger: LedgerEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to ledger.name.trim().ifBlank { "Sổ chi tiêu" }.take(80),
            "description" to ledger.description.trim().take(200),
            "iconName" to ledger.iconName.ifBlank { "AccountBalanceWallet" }.take(50),
            "color" to ledger.color,
            "defaultLedger" to ledger.isDefault,
            "clientUpdatedAt" to ledger.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(ledger: LedgerEntity): Map<String, Any> = mapOf(
            "name" to ledger.name.trim().ifBlank { "Sổ chi tiêu" }.take(80),
            "description" to ledger.description.trim().take(200),
            "iconName" to ledger.iconName.ifBlank { "AccountBalanceWallet" }.take(50),
            "color" to ledger.color,
            "defaultLedger" to ledger.isDefault,
            "clientUpdatedAt" to ledger.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconName: String = "Category",
    val color: Long = 0xFF0F766EL,
    val type: String = TransactionType.EXPENSE.name,
    val budgetLimit: Double = 0.0,
    val defaultCategory: Boolean = false,
    val sortOrder: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): CategoryEntity {
        val resolvedType = enumValues<TransactionType>().firstOrNull { it.name == type } ?: TransactionType.EXPENSE
        return CategoryEntity(
            id = id.ifBlank { "cat_${UUID.randomUUID()}" },
            name = name.ifBlank { "Khác" },
            iconName = iconName.ifBlank { "Category" },
            color = color,
            type = resolvedType,
            budgetLimit = budgetLimit.coerceAtLeast(0.0),
            isDefault = defaultCategory,
            sortOrder = sortOrder.toInt(),
            createdAt = clientUpdatedAt.takeIf { it > 0 } ?: createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }

    companion object {
        fun toCreateMap(userId: String, category: CategoryEntity, updatedAtMs: Long): Map<String, Any> = mapOf(
            "userId" to userId,
            "name" to category.name.trim().ifBlank { "Khác" }.take(60),
            "iconName" to category.iconName.ifBlank { "Category" }.take(50),
            "color" to category.color,
            "type" to category.type.name,
            "budgetLimit" to category.budgetLimit.coerceAtLeast(0.0),
            "defaultCategory" to category.isDefault,
            "sortOrder" to category.sortOrder.toLong(),
            "clientUpdatedAt" to updatedAtMs.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(category: CategoryEntity, updatedAtMs: Long): Map<String, Any> = mapOf(
            "name" to category.name.trim().ifBlank { "Khác" }.take(60),
            "iconName" to category.iconName.ifBlank { "Category" }.take(50),
            "color" to category.color,
            "type" to category.type.name,
            "budgetLimit" to category.budgetLimit.coerceAtLeast(0.0),
            "defaultCategory" to category.isDefault,
            "sortOrder" to category.sortOrder.toLong(),
            "clientUpdatedAt" to updatedAtMs.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ledgerId: String = DefaultLedgers.DEFAULT_LEDGER_ID,
    val categoryId: String = "",
    val categoryName: String = "",
    val monthlyLimit: Double = 0.0,
    val month: Long = 1L,
    val year: Long = 2026L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): CategoryBudgetEntity = CategoryBudgetEntity(
        id = 0L,
        ledgerId = ledgerId.ifBlank { DefaultLedgers.DEFAULT_LEDGER_ID },
        categoryId = categoryId,
        categoryName = categoryName.ifBlank { "Danh mục" },
        monthlyLimit = monthlyLimit.coerceAtLeast(0.0),
        month = month.toInt().coerceIn(1, 12),
        year = year.toInt().coerceIn(2000, 2100),
        updatedAt = clientUpdatedAt.takeIf { it > 0 } ?: updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    companion object {
        fun toCreateMap(userId: String, budget: CategoryBudgetEntity): Map<String, Any> = mapOf(
            "userId" to userId,
            "ledgerId" to sanitizeFirestoreId(budget.ledgerId),
            "categoryId" to sanitizeFirestoreId(budget.categoryId),
            "categoryName" to budget.categoryName.trim().ifBlank { "Danh mục" }.take(60),
            "monthlyLimit" to budget.monthlyLimit.coerceAtLeast(0.0),
            "month" to budget.month.coerceIn(1, 12).toLong(),
            "year" to budget.year.coerceIn(2000, 2100).toLong(),
            "clientUpdatedAt" to budget.updatedAt.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(budget: CategoryBudgetEntity): Map<String, Any> = mapOf(
            "ledgerId" to sanitizeFirestoreId(budget.ledgerId),
            "categoryId" to sanitizeFirestoreId(budget.categoryId),
            "categoryName" to budget.categoryName.trim().ifBlank { "Danh mục" }.take(60),
            "monthlyLimit" to budget.monthlyLimit.coerceAtLeast(0.0),
            "month" to budget.month.coerceIn(1, 12).toLong(),
            "year" to budget.year.coerceIn(2000, 2100).toLong(),
            "clientUpdatedAt" to budget.updatedAt.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ledgerId: String = DefaultLedgers.DEFAULT_LEDGER_ID,
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val categoryId: String = "other_expense",
    val categoryName: String = "Khác",
    val categoryIcon: String = "MoreHoriz",
    val categoryColor: Long = 0xFF64748BL,
    val date: Long = 0L,
    val note: String = "",
    val wallet: String = "Tiền mặt",
    val invoiceUri: String? = null,
    val deleted: Boolean = false,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): TransactionEntity {
        val resolvedType = enumValues<TransactionType>().firstOrNull { it.name == type } ?: TransactionType.EXPENSE
        return TransactionEntity(
            id = 0L,
            uuid = id.ifBlank { UUID.randomUUID().toString() },
            ledgerId = ledgerId.ifBlank { DefaultLedgers.DEFAULT_LEDGER_ID },
            type = resolvedType,
            amount = amount.coerceAtLeast(0.0),
            categoryId = categoryId.ifBlank { "other_expense" },
            categoryName = categoryName.ifBlank { "Khác" },
            categoryIcon = categoryIcon.ifBlank { "MoreHoriz" },
            categoryColor = categoryColor,
            date = date.coerceAtLeast(0L),
            note = note,
            wallet = wallet.ifBlank { "Tiền mặt" },
            invoiceUri = invoiceUri?.takeIf { it.isNotBlank() },
            updatedAt = clientUpdatedAt.takeIf { it > 0 } ?: updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
            isDeleted = deleted
        )
    }

    companion object {
        fun toCreateMap(userId: String, tx: TransactionEntity): Map<String, Any> {
            val map = mutableMapOf<String, Any>(
                "userId" to userId,
                "ledgerId" to sanitizeFirestoreId(tx.ledgerId),
                "type" to tx.type.name,
                "amount" to tx.amount.coerceAtLeast(0.0),
                "categoryId" to sanitizeFirestoreId(tx.categoryId),
                "categoryName" to tx.categoryName.trim().ifBlank { "Khác" }.take(60),
                "categoryIcon" to tx.categoryIcon.ifBlank { "MoreHoriz" }.take(50),
                "categoryColor" to tx.categoryColor,
                "date" to tx.date.coerceAtLeast(0L),
                "note" to tx.note.take(500),
                "wallet" to tx.wallet.trim().ifBlank { "Tiền mặt" }.take(60),
                "deleted" to tx.isDeleted,
                "clientUpdatedAt" to tx.updatedAt.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            tx.invoiceUri?.trim()?.takeIf { it.isNotBlank() }?.let {
                map["invoiceUri"] = it.take(500)
            }
            return map
        }

        fun toUpdateMap(tx: TransactionEntity): Map<String, Any> {
            val map = mutableMapOf<String, Any>(
                "ledgerId" to sanitizeFirestoreId(tx.ledgerId),
                "type" to tx.type.name,
                "amount" to tx.amount.coerceAtLeast(0.0),
                "categoryId" to sanitizeFirestoreId(tx.categoryId),
                "categoryName" to tx.categoryName.trim().ifBlank { "Khác" }.take(60),
                "categoryIcon" to tx.categoryIcon.ifBlank { "MoreHoriz" }.take(50),
                "categoryColor" to tx.categoryColor,
                "date" to tx.date.coerceAtLeast(0L),
                "note" to tx.note.take(500),
                "wallet" to tx.wallet.trim().ifBlank { "Tiền mặt" }.take(60),
                "deleted" to tx.isDeleted,
                "clientUpdatedAt" to tx.updatedAt.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanedInvoice = tx.invoiceUri?.trim()?.takeIf { it.isNotBlank() }
            if (cleanedInvoice != null) {
                map["invoiceUri"] = cleanedInvoice.take(500)
            } else {
                map["invoiceUri"] = FieldValue.delete()
            }
            return map
        }
    }
}
