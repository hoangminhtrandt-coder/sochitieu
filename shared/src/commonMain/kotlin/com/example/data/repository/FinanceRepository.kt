package com.example.data.repository

import com.example.data.db.BudgetDao
import com.example.data.db.CategoryDao
import com.example.data.db.LedgerDao
import com.example.data.db.TransactionDao
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultCategories
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.util.TimeUtils
import kotlinx.coroutines.flow.Flow

class FinanceRepository(
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val categoryDao: CategoryDao,
    private val ledgerDao: LedgerDao? = null
) {
    val allTransactions: Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    val expenseCategories: Flow<List<CategoryEntity>> = categoryDao.getCategoriesByType(TransactionType.EXPENSE)
    val incomeCategories: Flow<List<CategoryEntity>> = categoryDao.getCategoriesByType(TransactionType.INCOME)
    val budgetCategories: Flow<List<CategoryEntity>> = categoryDao.getBudgetCategories()
    val userDefinedCategories: Flow<List<CategoryEntity>> = categoryDao.getUserDefinedCategories()
    val allLedgers: Flow<List<LedgerEntity>>? = ledgerDao?.getAllLedgers()

    suspend fun ensureDefaultCategoriesSeeded() {
        if (categoryDao.getCount() == 0) {
            categoryDao.insertAll(DefaultCategories.getDefaultEntities())
        }
    }

    suspend fun ensureDefaultLedgerSeeded() {
        ledgerDao?.let { dao ->
            if (dao.getCount() == 0) {
                dao.insertLedger(DefaultLedgers.getDefaultLedger())
            }
        }
    }

    suspend fun getAllLedgersSnapshot(): List<LedgerEntity> {
        return ledgerDao?.getAllLedgersSync() ?: listOf(DefaultLedgers.getDefaultLedger())
    }

    suspend fun getLedgerById(id: String): LedgerEntity? {
        return ledgerDao?.getLedgerByIdSync(id)
    }

    suspend fun saveLedger(ledger: LedgerEntity) {
        ledgerDao?.insertLedger(ledger.copy(updatedAt = TimeUtils.currentTimeMillis()))
    }

    suspend fun updateLedger(ledger: LedgerEntity) {
        ledgerDao?.updateLedger(ledger.copy(updatedAt = TimeUtils.currentTimeMillis()))
    }

    suspend fun deleteLedger(ledgerId: String): Boolean {
        val dao = ledgerDao ?: return false
        val all = dao.getAllLedgersSync()
        if (all.size <= 1) return false
        transactionDao.softDeleteByLedger(ledgerId)
        budgetDao.deleteBudgetsByLedger(ledgerId)
        dao.deleteLedgerById(ledgerId)
        return true
    }

    suspend fun mergeRemoteLedgers(remoteLedgers: List<LedgerEntity>) {
        val dao = ledgerDao ?: return
        for (remote in remoteLedgers) {
            val local = dao.getLedgerByIdSync(remote.id)
            if (local == null) {
                dao.insertLedger(remote)
            } else if (remote.updatedAt > local.updatedAt) {
                dao.updateLedger(remote)
            }
        }
    }

    suspend fun getCategoryById(id: String): CategoryEntity? {
        return categoryDao.getCategoryByIdSync(id)
    }

    suspend fun saveCategory(category: CategoryEntity) {
        categoryDao.insertCategory(category)
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.updateCategory(category)
    }

    suspend fun updateCategoryBudgetLimit(id: String, limit: Double) {
        categoryDao.updateBudgetLimit(id, limit)
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        categoryDao.deleteCategory(category)
    }

    suspend fun deleteCategoryById(id: String) {
        categoryDao.deleteCategoryById(id)
    }

    fun getTransactionsForLedger(ledgerId: String): Flow<List<TransactionEntity>> {
        return transactionDao.getTransactionsByLedger(ledgerId)
    }

    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>> {
        return transactionDao.getTransactionsBetween(startTime, endTime)
    }

    fun getBudgetsForMonth(month: Int, year: Int): Flow<List<CategoryBudgetEntity>> {
        return budgetDao.getBudgetsForMonth(month, year)
    }

    fun getBudgetsForMonthAndLedger(ledgerId: String, month: Int, year: Int): Flow<List<CategoryBudgetEntity>> {
        return budgetDao.getBudgetsForMonthByLedger(ledgerId, month, year)
    }

    suspend fun insertTransaction(transaction: TransactionEntity): Long {
        return transactionDao.insert(transaction)
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        transactionDao.update(transaction.copy(updatedAt = TimeUtils.currentTimeMillis()))
    }

    suspend fun deleteTransaction(id: Long) {
        transactionDao.softDeleteById(id)
    }

    suspend fun setBudget(
        categoryId: String,
        categoryName: String,
        limit: Double,
        month: Int,
        year: Int,
        ledgerId: String = DefaultLedgers.DEFAULT_LEDGER_ID
    ) {
        val existing = budgetDao.getBudgetForCategoryInLedger(ledgerId, categoryId, month, year)
        if (existing != null) {
            budgetDao.update(
                existing.copy(
                    monthlyLimit = limit,
                    categoryName = categoryName,
                    updatedAt = TimeUtils.currentTimeMillis()
                )
            )
        } else {
            budgetDao.insert(
                CategoryBudgetEntity(
                    ledgerId = ledgerId,
                    categoryId = categoryId,
                    categoryName = categoryName,
                    monthlyLimit = limit,
                    month = month,
                    year = year
                )
            )
        }
    }

    suspend fun deleteBudget(id: Long) {
        budgetDao.deleteById(id)
    }

    suspend fun deleteBudgetByCategoryInLedger(
        ledgerId: String,
        categoryId: String,
        month: Int,
        year: Int
    ) {
        budgetDao.deleteBudgetByCategoryInLedger(ledgerId, categoryId, month, year)
    }

    suspend fun deleteBudgetsByCategory(categoryId: String) {
        budgetDao.deleteBudgetsByCategory(categoryId)
    }

    suspend fun getAllTransactionsSnapshot(): List<TransactionEntity> {
        return transactionDao.getAllTransactionsSnapshot()
    }

    suspend fun getAllTransactionsForSyncSnapshot(): List<TransactionEntity> {
        return transactionDao.getAllTransactionsIncludingDeletedSnapshot()
    }

    suspend fun getAllCategoriesSnapshot(): List<CategoryEntity> {
        return categoryDao.getAllCategoriesSync()
    }

    suspend fun getAllBudgetsSnapshot(): List<CategoryBudgetEntity> {
        return budgetDao.getAllBudgetsSnapshot()
    }

    suspend fun getBudgetsSnapshot(month: Int, year: Int): List<CategoryBudgetEntity> {
        return budgetDao.getBudgetsForMonthSync(month, year)
    }

    suspend fun clearAllUserDataForAccountSwitch() {
        transactionDao.clearAll()
        budgetDao.clearAll()
        categoryDao.clearAll()
        ledgerDao?.clearAll()
        ensureDefaultLedgerSeeded()
        ensureDefaultCategoriesSeeded()
    }

    suspend fun mergeRemoteCategories(remoteCategories: List<CategoryEntity>) {
        for (remote in remoteCategories) {
            val local = categoryDao.getCategoryByIdSync(remote.id)
            if (local == null) {
                categoryDao.insertCategory(remote)
            } else {
                categoryDao.updateCategory(remote)
            }
        }
    }

    suspend fun mergeRemoteTransactions(remoteList: List<TransactionEntity>) {
        for (remote in remoteList) {
            val local = transactionDao.getByUuid(remote.uuid)
            if (local == null) {
                transactionDao.insert(remote)
            } else if (remote.updatedAt > local.updatedAt) {
                transactionDao.update(remote.copy(id = local.id))
            }
        }
    }

    suspend fun mergeRemoteBudgets(remoteBudgets: List<CategoryBudgetEntity>) {
        for (remote in remoteBudgets) {
            val local = budgetDao.getBudgetForCategoryInLedger(remote.ledgerId, remote.categoryId, remote.month, remote.year)
            if (local == null) {
                budgetDao.insert(remote)
            } else if (remote.updatedAt > local.updatedAt) {
                budgetDao.update(remote.copy(id = local.id))
            }
        }
    }
}
