package com.example.platform

import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.sync.AuthUser

interface IosAuthDelegate {
    fun getCurrentUser(): AuthUser?
    fun observeAuthState(onChange: (AuthUser?) -> Unit): () -> Unit
    fun attemptAutoSignIn(onComplete: (AuthUser?) -> Unit)
    fun signInWithGoogle(
        onSuccess: (AuthUser) -> Unit,
        onCancelled: () -> Unit,
        onError: (String) -> Unit
    )
    fun signOut(onComplete: () -> Unit)
}

interface IosFirestoreDelegate {
    fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?,
        onComplete: (String?) -> Unit
    )

    fun observeLedgers(
        userId: String,
        onData: (List<LedgerEntity>) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit

    fun observeCategories(
        userId: String,
        onData: (List<CategoryEntity>) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit

    fun observeBudgets(
        userId: String,
        onData: (List<CategoryBudgetEntity>) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit

    fun observeTransactions(
        userId: String,
        onData: (List<TransactionEntity>) -> Unit,
        onError: (String) -> Unit
    ): () -> Unit

    fun fetchLedgers(
        userId: String,
        onSuccess: (List<LedgerEntity>) -> Unit,
        onError: (String) -> Unit
    )

    fun fetchCategories(
        userId: String,
        onSuccess: (List<CategoryEntity>) -> Unit,
        onError: (String) -> Unit
    )

    fun fetchBudgets(
        userId: String,
        onSuccess: (List<CategoryBudgetEntity>) -> Unit,
        onError: (String) -> Unit
    )

    fun fetchTransactions(
        userId: String,
        onSuccess: (List<TransactionEntity>) -> Unit,
        onError: (String) -> Unit
    )

    fun pushLedger(userId: String, docId: String, ledger: LedgerEntity, onComplete: (String?) -> Unit)
    fun deleteLedgerRemote(userId: String, docId: String, onComplete: (String?) -> Unit)

    fun pushCategory(userId: String, docId: String, category: CategoryEntity, updatedAtMs: Long, onComplete: (String?) -> Unit)
    fun deleteCategoryRemote(userId: String, docId: String, onComplete: (String?) -> Unit)

    fun pushBudget(userId: String, docId: String, budget: CategoryBudgetEntity, onComplete: (String?) -> Unit)
    fun deleteBudgetRemote(userId: String, docId: String, onComplete: (String?) -> Unit)

    fun pushTransaction(userId: String, docId: String, tx: TransactionEntity, onComplete: (String?) -> Unit)
}

interface IosBiometricDelegate {
    fun canAuthenticateWithBiometrics(): Boolean
    fun promptBiometric(
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    )
}

interface IosReminderDelegate {
    fun scheduleDailyReminder(hour: Int, minute: Int)
    fun cancelDailyReminder()
}

interface IosMediaPickerDelegate {
    fun launchCamera(onImageSaved: (String) -> Unit, onError: (String) -> Unit)
    fun launchGallery(onImageSaved: (String) -> Unit, onError: (String) -> Unit)
}

interface IosReportExportDelegate {
    fun exportAndSharePdf(
        title: String,
        periodSubtitle: String,
        fileName: String,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean

    fun exportAndShareCsv(
        fileName: String,
        csvContent: String
    ): Boolean
}

object IosPlatformRegistry {
    var authDelegate: IosAuthDelegate? = null
    var firestoreDelegate: IosFirestoreDelegate? = null
    var biometricDelegate: IosBiometricDelegate? = null
    var reminderDelegate: IosReminderDelegate? = null
    var mediaPickerDelegate: IosMediaPickerDelegate? = null
    var reportExportDelegate: IosReportExportDelegate? = null

    fun register(
        authDelegate: IosAuthDelegate,
        firestoreDelegate: IosFirestoreDelegate,
        biometricDelegate: IosBiometricDelegate,
        reminderDelegate: IosReminderDelegate,
        mediaPickerDelegate: IosMediaPickerDelegate,
        reportExportDelegate: IosReportExportDelegate
    ) {
        this.authDelegate = authDelegate
        this.firestoreDelegate = firestoreDelegate
        this.biometricDelegate = biometricDelegate
        this.reminderDelegate = reminderDelegate
        this.mediaPickerDelegate = mediaPickerDelegate
        this.reportExportDelegate = reportExportDelegate
    }
}
