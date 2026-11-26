package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.CategoryDao
import com.example.data.db.FinanceDatabase
import com.example.data.model.CategoryEntity
import com.example.data.model.TransactionType
import com.example.data.repository.CategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CategoryDaoTest {

    private lateinit var database: FinanceDatabase
    private lateinit var categoryDao: CategoryDao
    private lateinit var repository: CategoryRepository

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .setQueryCoroutineContext(Dispatchers.IO)
            .allowMainThreadQueries()
            .build()
        categoryDao = database.categoryDao()
        repository = CategoryRepository(categoryDao)
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        database.close()
    }

    @Test
    fun insertAndGetCategoryById() = runBlocking {
        val customCat = CategoryEntity(
            id = "custom_gym",
            name = "Tập Gym & Thể thao",
            iconName = "SportsEsports",
            color = 0xFF3B82F6,
            type = TransactionType.EXPENSE,
            budgetLimit = 800000.0,
            isDefault = false
        )

        categoryDao.insertCategory(customCat)

        val retrieved = categoryDao.getCategoryByIdSync("custom_gym")
        assertNotNull(retrieved)
        assertEquals("Tập Gym & Thể thao", retrieved?.name)
        assertEquals(800000.0, retrieved?.budgetLimit ?: 0.0, 0.01)
        assertFalse(retrieved?.isDefault ?: true)
    }

    @Test
    fun getCategoriesByType() = runBlocking {
        val expense = CategoryEntity(
            id = "cat_pet",
            name = "Thú cưng",
            type = TransactionType.EXPENSE,
            budgetLimit = 500000.0
        )
        val income = CategoryEntity(
            id = "cat_crypto",
            name = "Lợi nhuận Crypto",
            type = TransactionType.INCOME,
            budgetLimit = 0.0
        )

        categoryDao.insertAll(listOf(expense, income))

        val expenseList = categoryDao.getCategoriesByTypeSync(TransactionType.EXPENSE)
        val incomeList = categoryDao.getCategoriesByTypeSync(TransactionType.INCOME)

        assertEquals(1, expenseList.size)
        assertEquals("Thú cưng", expenseList.first().name)
        assertEquals(1, incomeList.size)
        assertEquals("Lợi nhuận Crypto", incomeList.first().name)
    }

    @Test
    fun queryBudgetCategories() = runBlocking {
        val budgetCat1 = CategoryEntity(
            id = "b1",
            name = "Ăn ngoài",
            type = TransactionType.EXPENSE,
            budgetLimit = 2000000.0
        )
        val budgetCat2 = CategoryEntity(
            id = "b2",
            name = "Du lịch",
            type = TransactionType.EXPENSE,
            budgetLimit = 5000000.0
        )
        val nonBudgetCat = CategoryEntity(
            id = "b3",
            name = "Linh tinh",
            type = TransactionType.EXPENSE,
            budgetLimit = 0.0
        )

        categoryDao.insertAll(listOf(budgetCat1, budgetCat2, nonBudgetCat))

        val budgetCats = categoryDao.getBudgetCategoriesSync()
        assertEquals(2, budgetCats.size)
        // Ordered by budgetLimit DESC
        assertEquals("Du lịch", budgetCats[0].name)
        assertEquals("Ăn ngoài", budgetCats[1].name)
    }

    @Test
    fun updateBudgetLimit() = runBlocking {
        val category = CategoryEntity(
            id = "cat_coffee",
            name = "Cà phê & Trà sữa",
            type = TransactionType.EXPENSE,
            budgetLimit = 500000.0
        )
        categoryDao.insertCategory(category)

        categoryDao.updateBudgetLimit("cat_coffee", 750000.0)

        val updated = categoryDao.getCategoryByIdSync("cat_coffee")
        assertEquals(750000.0, updated?.budgetLimit ?: 0.0, 0.01)
    }

    @Test
    fun deleteCategory() = runBlocking {
        val category = CategoryEntity(
            id = "cat_temp",
            name = "Tạm thời",
            type = TransactionType.EXPENSE
        )
        categoryDao.insertCategory(category)
        assertNotNull(categoryDao.getCategoryByIdSync("cat_temp"))

        categoryDao.deleteCategoryById("cat_temp")
        assertNull(categoryDao.getCategoryByIdSync("cat_temp"))
    }

    @Test
    fun repositorySeedingAndFlow() = runBlocking {
        assertEquals(0, categoryDao.getCount())

        repository.ensureDefaultCategoriesSeeded()
        assertTrue(categoryDao.getCount() > 0)

        val all = repository.allCategories.first()
        assertTrue(all.isNotEmpty())

        val userDefined = repository.userDefinedCategories.first()
        assertEquals(0, userDefined.size)

        repository.saveCategory(
            CategoryEntity(
                id = "my_custom",
                name = "Chi phí học bổng",
                type = TransactionType.INCOME,
                isDefault = false
            )
        )

        val updatedUserDefined = repository.userDefinedCategories.first()
        assertEquals(1, updatedUserDefined.size)
        assertEquals("Chi phí học bổng", updatedUserDefined.first().name)
    }
}
