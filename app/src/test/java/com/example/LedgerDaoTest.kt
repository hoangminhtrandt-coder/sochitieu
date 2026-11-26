package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.BudgetDao
import com.example.data.db.CategoryDao
import com.example.data.db.FinanceDatabase
import com.example.data.db.LedgerDao
import com.example.data.db.TransactionDao
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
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
class LedgerDaoTest {

    private lateinit var database: FinanceDatabase
    private lateinit var ledgerDao: LedgerDao
    private lateinit var transactionDao: TransactionDao
    private lateinit var budgetDao: BudgetDao
    private lateinit var categoryDao: CategoryDao
    private lateinit var repository: FinanceRepository

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, FinanceDatabase::class.java)
            .setQueryCoroutineContext(Dispatchers.IO)
            .allowMainThreadQueries()
            .build()
        ledgerDao = database.ledgerDao()
        transactionDao = database.transactionDao()
        budgetDao = database.budgetDao()
        categoryDao = database.categoryDao()
        repository = FinanceRepository(transactionDao, budgetDao, categoryDao, ledgerDao)
    }

    @After
    @Throws(IOException::class)
    fun closeDb() {
        database.close()
    }

    @Test
    fun seedDefaultLedgerAndCreateCustomLedgers() = runBlocking {
        repository.ensureDefaultLedgerSeeded()
        val initial = repository.getAllLedgersSnapshot()
        assertEquals(1, initial.size)
        assertEquals("Sổ cá nhân", initial.first().name)
        assertTrue(initial.first().isDefault)

        val workLedger = LedgerEntity(
            id = "ledger_work",
            name = "Sổ công việc",
            description = "Chi phí công tác và tiếp khách",
            iconName = "Work",
            color = 0xFF2563EBL
        )
        repository.saveLedger(workLedger)

        val allLedgers = repository.getAllLedgersSnapshot()
        assertEquals(2, allLedgers.size)
        assertNotNull(repository.getLedgerById("ledger_work"))
        assertEquals("Sổ công việc", repository.getLedgerById("ledger_work")?.name)
    }

    @Test
    fun transactionsAndBudgetsAreIsolatedPerLedger() = runBlocking {
        repository.ensureDefaultLedgerSeeded()
        val workLedger = LedgerEntity(
            id = "ledger_work",
            name = "Sổ công việc",
            iconName = "Work",
            color = 0xFF2563EBL
        )
        repository.saveLedger(workLedger)

        val now = System.currentTimeMillis()
        // Insert into personal ledger
        repository.insertTransaction(
            TransactionEntity(
                ledgerId = DefaultLedgers.DEFAULT_LEDGER_ID,
                type = TransactionType.EXPENSE,
                amount = 150000.0,
                categoryId = "food",
                categoryName = "Ăn uống",
                categoryIcon = "Restaurant",
                categoryColor = 0xFFEF4444L,
                date = now,
                note = "Ăn trưa cá nhân"
            )
        )

        // Insert into work ledger
        repository.insertTransaction(
            TransactionEntity(
                ledgerId = "ledger_work",
                type = TransactionType.EXPENSE,
                amount = 1200000.0,
                categoryId = "transport",
                categoryName = "Di chuyển",
                categoryIcon = "DirectionsCar",
                categoryColor = 0xFF3B82F6L,
                date = now,
                note = "Vé máy bay công tác"
            )
        )

        val personalTx = repository.getTransactionsForLedger(DefaultLedgers.DEFAULT_LEDGER_ID).first()
        val workTx = repository.getTransactionsForLedger("ledger_work").first()

        assertEquals(1, personalTx.size)
        assertEquals("Ăn trưa cá nhân", personalTx.first().note)
        assertEquals(1, workTx.size)
        assertEquals("Vé máy bay công tác", workTx.first().note)

        // Budgets per ledger
        repository.setBudget("food", "Ăn uống", 3000000.0, 11, 2026, DefaultLedgers.DEFAULT_LEDGER_ID)
        repository.setBudget("food", "Ăn uống", 5000000.0, 11, 2026, "ledger_work")

        val personalBudgets = repository.getBudgetsForMonthAndLedger(DefaultLedgers.DEFAULT_LEDGER_ID, 11, 2026).first()
        val workBudgets = repository.getBudgetsForMonthAndLedger("ledger_work", 11, 2026).first()

        assertEquals(3000000.0, personalBudgets.first().monthlyLimit, 0.01)
        assertEquals(5000000.0, workBudgets.first().monthlyLimit, 0.01)
    }

    @Test
    fun deletingLedgerRemovesItsDataAndProtectsLastLedger() = runBlocking {
        repository.ensureDefaultLedgerSeeded()

        // Cannot delete the only remaining ledger
        val deleteSingleResult = repository.deleteLedger(DefaultLedgers.DEFAULT_LEDGER_ID)
        assertFalse(deleteSingleResult)
        assertEquals(1, repository.getAllLedgersSnapshot().size)

        val travelLedger = LedgerEntity(
            id = "ledger_travel",
            name = "Quỹ du lịch",
            iconName = "Flight",
            color = 0xFFF59E0BL
        )
        repository.saveLedger(travelLedger)
        repository.insertTransaction(
            TransactionEntity(
                ledgerId = "ledger_travel",
                type = TransactionType.EXPENSE,
                amount = 500000.0,
                categoryId = "transport",
                categoryName = "Di chuyển",
                categoryIcon = "DirectionsCar",
                categoryColor = 0xFF3B82F6L,
                date = System.currentTimeMillis()
            )
        )
        repository.setBudget("transport", "Di chuyển", 2000000.0, 11, 2026, "ledger_travel")

        val deleted = repository.deleteLedger("ledger_travel")
        assertTrue(deleted)
        assertNull(repository.getLedgerById("ledger_travel"))
        assertTrue(repository.getTransactionsForLedger("ledger_travel").first().isEmpty())
        assertTrue(repository.getBudgetsForMonthAndLedger("ledger_travel", 11, 2026).first().isEmpty())
    }
}
