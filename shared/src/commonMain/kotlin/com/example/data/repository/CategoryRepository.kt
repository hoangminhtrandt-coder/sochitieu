package com.example.data.repository

import com.example.data.db.CategoryDao
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultCategories
import com.example.data.model.TransactionType
import kotlinx.coroutines.flow.Flow

class CategoryRepository(
    private val categoryDao: CategoryDao
) {
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.getAllCategories()
    val expenseCategories: Flow<List<CategoryEntity>> = categoryDao.getCategoriesByType(TransactionType.EXPENSE)
    val incomeCategories: Flow<List<CategoryEntity>> = categoryDao.getCategoriesByType(TransactionType.INCOME)
    val budgetCategories: Flow<List<CategoryEntity>> = categoryDao.getBudgetCategories()
    val userDefinedCategories: Flow<List<CategoryEntity>> = categoryDao.getUserDefinedCategories()

    suspend fun getCategoryById(id: String): CategoryEntity? {
        return categoryDao.getCategoryByIdSync(id)
    }

    suspend fun saveCategory(category: CategoryEntity) {
        categoryDao.insertCategory(category)
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.updateCategory(category)
    }

    suspend fun updateBudgetLimit(id: String, limit: Double) {
        categoryDao.updateBudgetLimit(id, limit)
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        categoryDao.deleteCategory(category)
    }

    suspend fun deleteCategoryById(id: String) {
        categoryDao.deleteCategoryById(id)
    }

    suspend fun ensureDefaultCategoriesSeeded() {
        val count = categoryDao.getCount()
        if (count == 0) {
            val defaults = DefaultCategories.getDefaultEntities()
            categoryDao.insertAll(defaults)
        }
    }
}
