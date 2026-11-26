package com.example.platform

import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.export.ReportFormatter
import com.example.sync.AuthUser
import com.example.sync.FIRESTORE_DATABASE_ID
import com.example.util.TimeUtils
import com.example.util.randomUuid

data class IosCategoryAggregate(
    val name: String,
    val count: Int,
    val amount: Double
)

object IosEntityFactory {
    fun firestoreDatabaseId(): String = FIRESTORE_DATABASE_ID

    fun createAuthUser(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ): AuthUser = AuthUser(
        uid = uid,
        displayName = displayName,
        email = email,
        photoUrl = photoUrl
    )

    fun createLedger(
        id: String,
        name: String,
        desc: String,
        iconName: String,
        color: Long,
        isDefault: Boolean,
        createdAt: Long,
        updatedAt: Long
    ): LedgerEntity = LedgerEntity(
        id = id.ifBlank { DefaultLedgers.DEFAULT_LEDGER_ID },
        name = name.ifBlank { "Sổ chi tiêu" },
        description = desc,
        iconName = iconName.ifBlank { "AccountBalanceWallet" },
        color = color,
        isDefault = isDefault,
        createdAt = if (createdAt > 0L) createdAt else TimeUtils.currentTimeMillis(),
        updatedAt = if (updatedAt > 0L) updatedAt else TimeUtils.currentTimeMillis()
    )

    fun ledgerDesc(ledger: LedgerEntity): String = ledger.description

    fun createCategory(
        id: String,
        name: String,
        iconName: String,
        color: Long,
        typeName: String,
        budgetLimit: Double,
        isDefault: Boolean,
        sortOrder: Int,
        createdAt: Long
    ): CategoryEntity {
        val resolvedType = enumValues<TransactionType>().firstOrNull { it.name == typeName }
            ?: TransactionType.EXPENSE
        return CategoryEntity(
            id = id.ifBlank { "cat_${randomUuid()}" },
            name = name.ifBlank { "Khác" },
            iconName = iconName.ifBlank { "Category" },
            color = color,
            type = resolvedType,
            budgetLimit = budgetLimit.coerceAtLeast(0.0),
            isDefault = isDefault,
            sortOrder = sortOrder,
            createdAt = if (createdAt > 0L) createdAt else TimeUtils.currentTimeMillis()
        )
    }

    fun categoryTypeName(category: CategoryEntity): String = category.type.name

    fun createBudget(
        ledgerId: String,
        categoryId: String,
        categoryName: String,
        monthlyLimit: Double,
        month: Int,
        year: Int,
        updatedAt: Long
    ): CategoryBudgetEntity = CategoryBudgetEntity(
        id = 0L,
        ledgerId = ledgerId.ifBlank { DefaultLedgers.DEFAULT_LEDGER_ID },
        categoryId = categoryId,
        categoryName = categoryName.ifBlank { "Danh mục" },
        monthlyLimit = monthlyLimit.coerceAtLeast(0.0),
        month = month.coerceIn(1, 12),
        year = year.coerceIn(2000, 2100),
        updatedAt = if (updatedAt > 0L) updatedAt else TimeUtils.currentTimeMillis()
    )

    fun createTransaction(
        uuid: String,
        ledgerId: String,
        typeName: String,
        amount: Double,
        categoryId: String,
        categoryName: String,
        categoryIcon: String,
        categoryColor: Long,
        date: Long,
        note: String,
        wallet: String,
        invoiceUri: String?,
        updatedAt: Long,
        isDeleted: Boolean
    ): TransactionEntity {
        val resolvedType = enumValues<TransactionType>().firstOrNull { it.name == typeName }
            ?: TransactionType.EXPENSE
        return TransactionEntity(
            id = 0L,
            uuid = uuid.ifBlank { randomUuid() },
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
            updatedAt = if (updatedAt > 0L) updatedAt else TimeUtils.currentTimeMillis(),
            isDeleted = isDeleted
        )
    }

    fun transactionTypeName(tx: TransactionEntity): String = tx.type.name

    fun formatVnd(amount: Double): String = TimeUtils.formatVnd(amount)
    fun formatDate(timestamp: Long): String = TimeUtils.formatDate(timestamp)
    fun formatTime(timestamp: Long): String = TimeUtils.formatTime(timestamp)
    fun formatDateTime(timestamp: Long): String = TimeUtils.formatDateTime(timestamp)
    fun formatOneDecimal(value: Double): String = TimeUtils.formatOneDecimal(value)

    fun aggregateCategories(
        transactions: List<TransactionEntity>,
        fallbackName: String
    ): List<IosCategoryAggregate> =
        ReportFormatter.aggregateByCategory(transactions, fallbackName)
            .map { IosCategoryAggregate(name = it.name, count = it.count, amount = it.amount) }
}
