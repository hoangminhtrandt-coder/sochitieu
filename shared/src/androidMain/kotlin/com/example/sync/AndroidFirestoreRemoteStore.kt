package com.example.sync

import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AndroidFirestoreRemoteStore(
    private val db: FirebaseFirestore,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) : CloudSyncRemoteStore {

    private val auth: FirebaseAuth by lazy { authProvider() }

    private fun requireSignedInUid(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập bằng Google để đồng bộ dữ liệu.")
        if (uid != expectedUserId) {
            throw IllegalStateException("Tài khoản Google đã thay đổi.")
        }
        return uid
    }

    override suspend fun ensureUserProfile(user: AuthUser): Result<Unit> = withContext(Dispatchers.IO) {
        val uid = user.uid
        val docPath = "users/$uid"
        try {
            requireSignedInUid(uid)
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            val displayName = user.displayName.trim().ifBlank { "Người dùng" }.take(100)
            val email = user.email.trim().take(200)
            val photoUrl = user.photoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            if (snapshot.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) updates["email"] = email
                if (photoUrl != null) updates["photoUrl"] = photoUrl else updates["photoUrl"] = FieldValue.delete()
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) payload["email"] = email
                if (photoUrl != null) payload["photoUrl"] = photoUrl
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override fun observeLedgers(userId: String): Flow<List<LedgerEntity>> = flow {
        requireSignedInUid(userId)
        val path = "users/$userId/ledgers"
        emitAll(
            db.collection("users").document(userId).collection("ledgers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreLedger::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .catch { error ->
                    handleFlowError(error, userId, path)
                    throw error
                }
        )
    }

    override fun observeCategories(userId: String): Flow<List<CategoryEntity>> = flow {
        requireSignedInUid(userId)
        val path = "users/$userId/categories"
        emitAll(
            db.collection("users").document(userId).collection("categories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreCategory::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .catch { error ->
                    handleFlowError(error, userId, path)
                    throw error
                }
        )
    }

    override fun observeBudgets(userId: String): Flow<List<CategoryBudgetEntity>> = flow {
        requireSignedInUid(userId)
        val path = "users/$userId/budgets"
        emitAll(
            db.collection("users").document(userId).collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreBudget::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .catch { error ->
                    handleFlowError(error, userId, path)
                    throw error
                }
        )
    }

    override fun observeTransactions(userId: String): Flow<List<TransactionEntity>> = flow {
        requireSignedInUid(userId)
        val path = "users/$userId/transactions"
        emitAll(
            db.collection("users").document(userId).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toEntity() }
                }
                .catch { error ->
                    handleFlowError(error, userId, path)
                    throw error
                }
        )
    }

    private fun handleFlowError(error: Throwable, userId: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == userId) {
            handleFirestoreError(toLog, OperationType.LIST, path)
        }
    }

    override suspend fun fetchLedgers(userId: String): List<LedgerEntity> = withContext(Dispatchers.IO) {
        requireSignedInUid(userId)
        val snap = db.collection("users").document(userId).collection("ledgers").get().await()
        snap.toObjects(FirestoreLedger::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toEntity() }
    }

    override suspend fun fetchCategories(userId: String): List<CategoryEntity> = withContext(Dispatchers.IO) {
        requireSignedInUid(userId)
        val snap = db.collection("users").document(userId).collection("categories").get().await()
        snap.toObjects(FirestoreCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toEntity() }
    }

    override suspend fun fetchBudgets(userId: String): List<CategoryBudgetEntity> = withContext(Dispatchers.IO) {
        requireSignedInUid(userId)
        val snap = db.collection("users").document(userId).collection("budgets").get().await()
        snap.toObjects(FirestoreBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toEntity() }
    }

    override suspend fun fetchTransactions(userId: String): List<TransactionEntity> = withContext(Dispatchers.IO) {
        requireSignedInUid(userId)
        val snap = db.collection("users").document(userId).collection("transactions").get().await()
        snap.toObjects(FirestoreTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .map { it.toEntity() }
    }

    override suspend fun pushLedger(userId: String, ledger: LedgerEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = sanitizeFirestoreId(ledger.id)
        val path = "users/$userId/ledgers/$docId"
        try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId).collection("ledgers").document(docId)
            if (docRef.get().await().exists()) {
                docRef.update(FirestoreLedger.toUpdateMap(ledger)).await()
            } else {
                docRef.set(FirestoreLedger.toCreateMap(userId, ledger)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteLedgerRemote(userId: String, ledgerId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = sanitizeFirestoreId(ledgerId)
        val path = "users/$userId/ledgers/$docId"
        try {
            requireSignedInUid(userId)
            db.collection("users").document(userId).collection("ledgers").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun pushCategory(userId: String, category: CategoryEntity, updatedAtMs: Long): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = sanitizeFirestoreId(category.id)
        val path = "users/$userId/categories/$docId"
        try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId).collection("categories").document(docId)
            if (docRef.get().await().exists()) {
                docRef.update(FirestoreCategory.toUpdateMap(category, updatedAtMs)).await()
            } else {
                docRef.set(FirestoreCategory.toCreateMap(userId, category, updatedAtMs)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCategoryRemote(userId: String, categoryId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = sanitizeFirestoreId(categoryId)
        val path = "users/$userId/categories/$docId"
        try {
            requireSignedInUid(userId)
            db.collection("users").document(userId).collection("categories").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun pushBudget(userId: String, budget: CategoryBudgetEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = budgetDocumentId(budget.ledgerId, budget.categoryId, budget.month, budget.year)
        val path = "users/$userId/budgets/$docId"
        try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId).collection("budgets").document(docId)
            if (docRef.get().await().exists()) {
                docRef.update(FirestoreBudget.toUpdateMap(budget)).await()
            } else {
                docRef.set(FirestoreBudget.toCreateMap(userId, budget)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteBudgetRemote(userId: String, budget: CategoryBudgetEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = budgetDocumentId(budget.ledgerId, budget.categoryId, budget.month, budget.year)
        val path = "users/$userId/budgets/$docId"
        try {
            requireSignedInUid(userId)
            db.collection("users").document(userId).collection("budgets").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun pushTransaction(userId: String, tx: TransactionEntity): Result<Unit> = withContext(Dispatchers.IO) {
        val docId = sanitizeFirestoreId(tx.uuid)
        val path = "users/$userId/transactions/$docId"
        try {
            requireSignedInUid(userId)
            val docRef = db.collection("users").document(userId).collection("transactions").document(docId)
            if (docRef.get().await().exists()) {
                docRef.update(FirestoreTransaction.toUpdateMap(tx)).await()
            } else {
                docRef.set(FirestoreTransaction.toCreateMap(userId, tx)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
