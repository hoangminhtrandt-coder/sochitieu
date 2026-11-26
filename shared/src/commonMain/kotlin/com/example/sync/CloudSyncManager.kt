package com.example.sync

import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.data.repository.FinanceRepository
import com.example.platform.KeyValueStore
import com.example.util.TimeUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CloudSyncManager(
    private val authGateway: AuthGateway,
    private val remoteStore: CloudSyncRemoteStore,
    private val repository: FinanceRepository,
    private val prefs: KeyValueStore
) {
    companion object {
        const val PREFS_NAME = "finance_cloud_sync_prefs"
        private const val KEY_LAST_SIGNED_IN_UID = "last_signed_in_uid"
        private const val KEY_LAST_SYNC_PREFIX = "last_sync_timestamp_"
    }

    private fun requireSignedInUser(expectedUserId: String? = null): AuthUser {
        val user = authGateway.currentUser
            ?: throw IllegalStateException("Vui lòng đăng nhập bằng Google để đồng bộ dữ liệu.")
        if (expectedUserId != null && user.uid != expectedUserId) {
            throw IllegalStateException("Tài khoản Google đã thay đổi.")
        }
        return user
    }

    fun getLastSyncTime(userId: String): Long {
        if (userId.isBlank()) return 0L
        return prefs.getLong("$KEY_LAST_SYNC_PREFIX$userId", 0L)
    }

    private fun updateLastSyncTime(userId: String) {
        prefs.putLong("$KEY_LAST_SYNC_PREFIX$userId", TimeUtils.currentTimeMillis())
    }

    suspend fun prepareAccountSession(userId: String) = withContext(Dispatchers.IO) {
        val previousUid = prefs.getString(KEY_LAST_SIGNED_IN_UID, null)
        if (!previousUid.isNullOrBlank() && previousUid != userId) {
            repository.clearAllUserDataForAccountSwitch()
        }
        prefs.putString(KEY_LAST_SIGNED_IN_UID, userId)
    }

    fun observeLedgers(userId: String): Flow<List<LedgerEntity>> = remoteStore.observeLedgers(userId)

    fun observeCategories(userId: String): Flow<List<CategoryEntity>> = remoteStore.observeCategories(userId)

    fun observeBudgets(userId: String): Flow<List<CategoryBudgetEntity>> = remoteStore.observeBudgets(userId)

    fun observeTransactions(userId: String): Flow<List<TransactionEntity>> = remoteStore.observeTransactions(userId)

    suspend fun pushLedger(userId: String, ledger: LedgerEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.pushLedger(userId, ledger)
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun deleteLedgerRemote(userId: String, ledgerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.deleteLedgerRemote(userId, ledgerId)
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun pushCategory(userId: String, category: CategoryEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.pushCategory(userId, category, TimeUtils.currentTimeMillis())
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun deleteCategoryRemote(userId: String, categoryId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.deleteCategoryRemote(userId, categoryId)
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun pushBudget(userId: String, budget: CategoryBudgetEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.pushBudget(userId, budget)
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun deleteBudgetRemote(userId: String, budget: CategoryBudgetEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.deleteBudgetRemote(userId, budget)
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun pushTransaction(userId: String, tx: TransactionEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val result = remoteStore.pushTransaction(userId, tx)
        if (result.isSuccess) updateLastSyncTime(userId)
        result
    }

    suspend fun syncWithCloud(expectedUserId: String): SyncState = withContext(Dispatchers.IO) {
        val currentUser = try {
            requireSignedInUser(expectedUserId)
        } catch (e: Exception) {
            return@withContext SyncState.Error(e.message ?: "Chưa đăng nhập Google")
        }

        val uid = currentUser.uid
        try {
            prepareAccountSession(uid)
            remoteStore.ensureUserProfile(currentUser).getOrThrow()

            // 1. Sync Ledgers
            val remoteLedgers = remoteStore.fetchLedgers(uid)
            val remoteLedgersMap = remoteLedgers.associateBy { sanitizeFirestoreId(it.id) }
            if (remoteLedgers.isNotEmpty()) {
                repository.mergeRemoteLedgers(remoteLedgers)
            }
            for (local in repository.getAllLedgersSnapshot()) {
                val docId = sanitizeFirestoreId(local.id)
                val remote = remoteLedgersMap[docId]
                if (remote == null || local.updatedAt > remote.updatedAt) {
                    remoteStore.pushLedger(uid, local).getOrThrow()
                }
            }

            // 2. Sync Categories
            val remoteCategories = remoteStore.fetchCategories(uid)
            val remoteCatsMap = remoteCategories.associateBy { sanitizeFirestoreId(it.id) }
            if (remoteCategories.isNotEmpty()) {
                repository.mergeRemoteCategories(remoteCategories)
            }
            for (local in repository.getAllCategoriesSnapshot()) {
                val docId = sanitizeFirestoreId(local.id)
                if (remoteCatsMap[docId] == null) {
                    remoteStore.pushCategory(uid, local, local.createdAt).getOrThrow()
                }
            }

            // 3. Sync Budgets
            val remoteBudgets = remoteStore.fetchBudgets(uid)
            val remoteBudgetsMap = remoteBudgets.associateBy {
                budgetDocumentId(it.ledgerId, it.categoryId, it.month, it.year)
            }
            if (remoteBudgets.isNotEmpty()) {
                repository.mergeRemoteBudgets(remoteBudgets)
            }
            for (local in repository.getAllBudgetsSnapshot()) {
                val docId = budgetDocumentId(local.ledgerId, local.categoryId, local.month, local.year)
                val remote = remoteBudgetsMap[docId]
                if (remote == null || local.updatedAt > remote.updatedAt) {
                    remoteStore.pushBudget(uid, local).getOrThrow()
                }
            }

            // 4. Sync Transactions (including soft-delete tombstones)
            val remoteTransactions = remoteStore.fetchTransactions(uid)
            val remoteTxMap = remoteTransactions.associateBy { sanitizeFirestoreId(it.uuid) }
            if (remoteTransactions.isNotEmpty()) {
                repository.mergeRemoteTransactions(remoteTransactions)
            }
            for (local in repository.getAllTransactionsForSyncSnapshot()) {
                val docId = sanitizeFirestoreId(local.uuid)
                val remote = remoteTxMap[docId]
                if (remote == null || local.updatedAt > remote.updatedAt) {
                    remoteStore.pushTransaction(uid, local).getOrThrow()
                }
            }

            updateLastSyncTime(uid)
            val totalCount = repository.getAllTransactionsSnapshot().size
            SyncState.Success(
                message = "Đã đồng bộ $totalCount giao dịch với tài khoản Google.",
                timestamp = TimeUtils.currentTimeMillis()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SyncState.Error(
                "Lỗi đồng bộ đám mây: ${e.message ?: "Vui lòng kiểm tra kết nối mạng"}"
            )
        }
    }
}
