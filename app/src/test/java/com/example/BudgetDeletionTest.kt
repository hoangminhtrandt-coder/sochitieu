package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.BudgetDao
import com.example.data.db.CategoryDao
import com.example.data.db.FinanceDatabase
import com.example.data.db.LedgerDao
import com.example.data.db.TransactionDao
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.data.repository.FinanceRepository
import com.example.platform.KeyValueStore
import com.example.platform.ReportShareExporter
import com.example.security.SecurityPreferences
import com.example.sync.AuthGateway
import com.example.sync.AuthUser
import com.example.sync.CloudSyncManager
import com.example.sync.CloudSyncRemoteStore
import com.example.sync.GoogleSignInResult
import com.example.sync.SyncState
import com.example.sync.budgetDocumentId
import com.example.sync.sanitizeFirestoreId
import com.example.ui.viewmodel.FinanceViewModel
import com.example.util.TimeUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BudgetDeletionTest {

    private lateinit var database: FinanceDatabase
    private lateinit var ledgerDao: LedgerDao
    private lateinit var transactionDao: TransactionDao
    private lateinit var budgetDao: BudgetDao
    private lateinit var categoryDao: CategoryDao
    private lateinit var repository: FinanceRepository
    private lateinit var remoteStore: FakeRemoteStore
    private lateinit var viewModel: FinanceViewModel

    private val testUser = AuthUser(
        uid = "user_test_1",
        displayName = "Test User",
        email = "test@example.com",
        photoUrl = null
    )

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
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

        runBlocking {
            repository.ensureDefaultLedgerSeeded()
            repository.ensureDefaultCategoriesSeeded()
        }

        remoteStore = FakeRemoteStore()
        val authGateway = FakeAuthGateway(testUser)
        val cloudSyncManager = CloudSyncManager(
            authGateway = authGateway,
            remoteStore = remoteStore,
            repository = repository,
            prefs = InMemoryKeyValueStore()
        )
        viewModel = FinanceViewModel(
            repository = repository,
            cloudSyncManager = cloudSyncManager,
            authGateway = authGateway,
            securityPreferences = SecurityPreferences(InMemoryKeyValueStore()),
            ledgerPrefs = InMemoryKeyValueStore(),
            reportExporter = NoOpExporter(),
            currentUserId = testUser.uid
        )
    }

    @After
    @Throws(IOException::class)
    fun tearDown() {
        viewModel.detachCloudListeners()
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun deletingBudgetRemovesEntityAndResetsLegacyCategoryBudgetLimit() = runBlocking {
        val collector = launch { viewModel.uiState.collect {} }
        awaitCondition { viewModel.uiState.value.syncState is SyncState.Success }

        viewModel.saveCategoryBudget("food", "Ăn uống", 2_000_000.0)
        // Simulate legacy CategoryEntity.budgetLimit populated by earlier app versions
        repository.updateCategoryBudgetLimit("food", 2_000_000.0)

        awaitCondition {
            viewModel.uiState.value.budgetProgressList.any { it.categoryId == "food" && it.budgetId > 0L }
        }
        val item = viewModel.uiState.value.budgetProgressList.first { it.categoryId == "food" }

        viewModel.deleteBudget(item.budgetId, item.categoryId)

        awaitCondition {
            viewModel.uiState.value.budgetProgressList.none { it.categoryId == "food" } &&
                remoteStore.deletedBudgetDocIds.contains(
                    budgetDocumentId(
                        DefaultLedgers.DEFAULT_LEDGER_ID,
                        "food",
                        TimeUtils.currentMonth(),
                        TimeUtils.currentYear()
                    )
                )
        }

        // Brief wait to verify it never resurrects with budgetId == 0L
        delay(80)
        assertFalse(viewModel.uiState.value.budgetProgressList.any { it.categoryId == "food" })
        assertTrue(repository.getAllBudgetsSnapshot().none { it.categoryId == "food" })
        assertEquals(0.0, repository.getCategoryById("food")?.budgetLimit ?: -1.0, 0.01)

        collector.cancel()
    }

    @Test
    fun deletingLegacyBudgetWithZeroBudgetIdClearsCategoryLimitAndDeletesRemote() = runBlocking {
        val collector = launch { viewModel.uiState.collect {} }
        awaitCondition { viewModel.uiState.value.syncState is SyncState.Success }

        repository.updateCategoryBudgetLimit("transport", 1_500_000.0)
        awaitCondition {
            viewModel.uiState.value.budgetProgressList.any { it.categoryId == "transport" && it.budgetId == 0L }
        }

        viewModel.deleteBudget(0L, "transport")

        val expectedDocId = budgetDocumentId(
            DefaultLedgers.DEFAULT_LEDGER_ID,
            "transport",
            TimeUtils.currentMonth(),
            TimeUtils.currentYear()
        )
        awaitCondition {
            viewModel.uiState.value.budgetProgressList.none { it.categoryId == "transport" } &&
                remoteStore.deletedBudgetDocIds.contains(expectedDocId)
        }

        assertEquals(0.0, repository.getCategoryById("transport")?.budgetLimit ?: -1.0, 0.01)
        collector.cancel()
    }

    @Test
    fun deletingCustomCategoryRemovesAssociatedBudgetsAndBlocksStaleSnapshots() = runBlocking {
        val collector = launch { viewModel.uiState.collect {} }
        awaitCondition { viewModel.uiState.value.syncState is SyncState.Success }

        viewModel.saveCategory(
            name = "Thú cưng",
            type = TransactionType.EXPENSE,
            iconName = "Pets",
            color = 0xFF10B981L,
            budgetLimit = 900_000.0
        )

        awaitCondition {
            viewModel.uiState.value.userDefinedCategories.any { it.name == "Thú cưng" } &&
                viewModel.uiState.value.budgetProgressList.any { it.categoryName == "Thú cưng" }
        }

        val customCat = viewModel.uiState.value.userDefinedCategories.first { it.name == "Thú cưng" }
        val expectedBudgetDocId = budgetDocumentId(
            DefaultLedgers.DEFAULT_LEDGER_ID,
            customCat.id,
            TimeUtils.currentMonth(),
            TimeUtils.currentYear()
        )
        awaitCondition {
            remoteStore.pushedBudgetDocIds.contains(expectedBudgetDocId)
        }

        remoteStore.emitStaleSnapshotDuringDelete = true
        viewModel.deleteCategory(customCat.id)

        awaitCondition {
            viewModel.uiState.value.userDefinedCategories.none { it.id == customCat.id } &&
                viewModel.uiState.value.budgetProgressList.none { it.categoryId == customCat.id } &&
                remoteStore.deletedCategoryDocIds.contains(sanitizeFirestoreId(customCat.id)) &&
                remoteStore.deletedBudgetDocIds.contains(expectedBudgetDocId)
        }

        delay(80)
        assertFalse(viewModel.uiState.value.userDefinedCategories.any { it.id == customCat.id })
        assertFalse(viewModel.uiState.value.budgetProgressList.any { it.categoryId == customCat.id })
        assertTrue(repository.getAllBudgetsSnapshot().none { it.categoryId == customCat.id })

        collector.cancel()
    }

    private suspend fun awaitCondition(timeoutMs: Long = 5_000L, condition: suspend () -> Boolean) {
        withTimeout(timeoutMs) {
            while (!condition()) {
                delay(15)
            }
        }
    }

    private class FakeAuthGateway(private val user: AuthUser) : AuthGateway {
        override val currentUser: AuthUser = user
        override fun authStateFlow(): Flow<AuthUser?> = MutableStateFlow(user)
        override suspend fun attemptAutoSignIn(): AuthUser = user
        override suspend fun signInWithGoogle(): GoogleSignInResult = GoogleSignInResult.Success(user)
        override suspend fun signOut() {}
    }

    private class InMemoryKeyValueStore : KeyValueStore {
        private val map = mutableMapOf<String, Any?>()
        override fun getString(key: String, defaultValue: String?): String? = map[key] as? String ?: defaultValue
        override fun putString(key: String, value: String?) { map[key] = value }
        override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
        override fun putLong(key: String, value: Long) { map[key] = value }
        override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
        override fun putInt(key: String, value: Int) { map[key] = value }
        override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
        override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    }

    private class NoOpExporter : ReportShareExporter {
        override fun exportAndShareMonthlyPdf(month: Int, year: Int, transactions: List<TransactionEntity>, ledgerName: String?): Boolean = false
        override fun exportAndShareCustomRangePdf(startDate: Long, endDate: Long, transactions: List<TransactionEntity>, ledgerName: String?): Boolean = false
        override fun exportAndShareExcel(periodTitle: String, transactions: List<TransactionEntity>): Boolean = false
    }

    private class FakeRemoteStore : CloudSyncRemoteStore {
        private val ledgersMap = LinkedHashMap<String, LedgerEntity>()
        private val categoriesMap = LinkedHashMap<String, CategoryEntity>()
        private val budgetsMap = LinkedHashMap<String, CategoryBudgetEntity>()
        private val txMap = LinkedHashMap<String, TransactionEntity>()

        private val ledgersFlow = MutableStateFlow<List<LedgerEntity>>(emptyList())
        private val categoriesFlow = MutableSharedFlow<List<CategoryEntity>>(
            replay = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        ).apply { tryEmit(emptyList()) }
        private val budgetsFlow = MutableSharedFlow<List<CategoryBudgetEntity>>(
            replay = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        ).apply { tryEmit(emptyList()) }
        private val txFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())

        val pushedBudgetDocIds = mutableSetOf<String>()
        val deletedBudgetDocIds = mutableSetOf<String>()
        val deletedCategoryDocIds = mutableSetOf<String>()
        var emitStaleSnapshotDuringDelete: Boolean = false

        override suspend fun ensureUserProfile(user: AuthUser): Result<Unit> = Result.success(Unit)
        override fun observeLedgers(userId: String): Flow<List<LedgerEntity>> = ledgersFlow
        override fun observeCategories(userId: String): Flow<List<CategoryEntity>> = categoriesFlow
        override fun observeBudgets(userId: String): Flow<List<CategoryBudgetEntity>> = budgetsFlow
        override fun observeTransactions(userId: String): Flow<List<TransactionEntity>> = txFlow

        override suspend fun fetchLedgers(userId: String): List<LedgerEntity> = ledgersMap.values.toList()
        override suspend fun fetchCategories(userId: String): List<CategoryEntity> = categoriesMap.values.toList()
        override suspend fun fetchBudgets(userId: String): List<CategoryBudgetEntity> = budgetsMap.values.toList()
        override suspend fun fetchTransactions(userId: String): List<TransactionEntity> = txMap.values.toList()

        override suspend fun pushLedger(userId: String, ledger: LedgerEntity): Result<Unit> {
            ledgersMap[sanitizeFirestoreId(ledger.id)] = ledger
            ledgersFlow.value = ledgersMap.values.toList()
            return Result.success(Unit)
        }

        override suspend fun deleteLedgerRemote(userId: String, ledgerId: String): Result<Unit> {
            ledgersMap.remove(sanitizeFirestoreId(ledgerId))
            ledgersFlow.value = ledgersMap.values.toList()
            return Result.success(Unit)
        }

        override suspend fun pushCategory(userId: String, category: CategoryEntity, updatedAtMs: Long): Result<Unit> {
            categoriesMap[sanitizeFirestoreId(category.id)] = category
            categoriesFlow.tryEmit(categoriesMap.values.toList())
            return Result.success(Unit)
        }

        override suspend fun deleteCategoryRemote(userId: String, categoryId: String): Result<Unit> {
            val docId = sanitizeFirestoreId(categoryId)
            if (emitStaleSnapshotDuringDelete) {
                categoriesFlow.tryEmit(categoriesMap.values.toList())
                delay(20)
            }
            categoriesMap.remove(docId)
            deletedCategoryDocIds.add(docId)
            categoriesFlow.tryEmit(categoriesMap.values.toList())
            return Result.success(Unit)
        }

        override suspend fun pushBudget(userId: String, budget: CategoryBudgetEntity): Result<Unit> {
            val docId = budgetDocumentId(budget.ledgerId, budget.categoryId, budget.month, budget.year)
            budgetsMap[docId] = budget
            pushedBudgetDocIds.add(docId)
            budgetsFlow.tryEmit(budgetsMap.values.toList())
            return Result.success(Unit)
        }

        override suspend fun deleteBudgetRemote(userId: String, budget: CategoryBudgetEntity): Result<Unit> {
            val docId = budgetDocumentId(budget.ledgerId, budget.categoryId, budget.month, budget.year)
            if (emitStaleSnapshotDuringDelete) {
                budgetsFlow.tryEmit(budgetsMap.values.toList())
                delay(20)
            }
            budgetsMap.remove(docId)
            deletedBudgetDocIds.add(docId)
            budgetsFlow.tryEmit(budgetsMap.values.toList())
            return Result.success(Unit)
        }

        override suspend fun pushTransaction(userId: String, tx: TransactionEntity): Result<Unit> {
            txMap[sanitizeFirestoreId(tx.uuid)] = tx
            txFlow.value = txMap.values.toList()
            return Result.success(Unit)
        }
    }
}
