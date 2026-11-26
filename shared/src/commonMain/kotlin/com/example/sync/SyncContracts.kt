package com.example.sync

import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.util.randomUuid
import kotlinx.coroutines.flow.Flow

const val FIRESTORE_DATABASE_ID = "ai-studio-android-schitiu-08628b11-e5f0-4bf9-9369-03f24f927f62"

data class AuthUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?
)

sealed class GoogleSignInResult {
    data class Success(val user: AuthUser) : GoogleSignInResult()
    data object Cancelled : GoogleSignInResult()
    data class Error(val message: String) : GoogleSignInResult()
}

interface AuthGateway {
    val currentUser: AuthUser?
    fun authStateFlow(): Flow<AuthUser?>
    suspend fun attemptAutoSignIn(): AuthUser?
    suspend fun signInWithGoogle(): GoogleSignInResult
    suspend fun signOut()
}

sealed class SyncState {
    data object Idle : SyncState()
    data object Syncing : SyncState()
    data class Success(val message: String, val timestamp: Long) : SyncState()
    data class Error(val message: String) : SyncState()
}

fun sanitizeFirestoreId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
    return cleaned.ifBlank { "doc_${randomUuid()}" }
}

fun budgetDocumentId(ledgerId: String, categoryId: String, month: Int, year: Int): String {
    return sanitizeFirestoreId("${ledgerId}_${categoryId}_${year}_${month}")
}

interface CloudSyncRemoteStore {
    suspend fun ensureUserProfile(user: AuthUser): Result<Unit>

    fun observeLedgers(userId: String): Flow<List<LedgerEntity>>
    fun observeCategories(userId: String): Flow<List<CategoryEntity>>
    fun observeBudgets(userId: String): Flow<List<CategoryBudgetEntity>>
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>>

    suspend fun fetchLedgers(userId: String): List<LedgerEntity>
    suspend fun fetchCategories(userId: String): List<CategoryEntity>
    suspend fun fetchBudgets(userId: String): List<CategoryBudgetEntity>
    suspend fun fetchTransactions(userId: String): List<TransactionEntity>

    suspend fun pushLedger(userId: String, ledger: LedgerEntity): Result<Unit>
    suspend fun deleteLedgerRemote(userId: String, ledgerId: String): Result<Unit>

    suspend fun pushCategory(userId: String, category: CategoryEntity, updatedAtMs: Long): Result<Unit>
    suspend fun deleteCategoryRemote(userId: String, categoryId: String): Result<Unit>

    suspend fun pushBudget(userId: String, budget: CategoryBudgetEntity): Result<Unit>
    suspend fun deleteBudgetRemote(userId: String, budget: CategoryBudgetEntity): Result<Unit>

    suspend fun pushTransaction(userId: String, tx: TransactionEntity): Result<Unit>
}
