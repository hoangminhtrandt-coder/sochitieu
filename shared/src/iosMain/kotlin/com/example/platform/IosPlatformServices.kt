package com.example.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.input.PlatformImeOptions
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.export.ReportFormatter
import com.example.sync.AuthGateway
import com.example.sync.AuthUser
import com.example.sync.CloudSyncRemoteStore
import com.example.sync.GoogleSignInResult
import com.example.sync.budgetDocumentId
import com.example.sync.sanitizeFirestoreId
import com.example.util.TimeUtils
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSSelectorFromString
import platform.Foundation.NSThread
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIApplication
import platform.UIKit.UIBarButtonItem
import platform.UIKit.UIBarButtonItemStyle
import platform.UIKit.UIBarButtonSystemItem
import platform.UIKit.UIToolbar
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.endEditing
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object IosFeedbackBus {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    fun post(message: String) {
        _messages.tryEmit(message)
    }
}

class IosKeyValueStore(private val namespace: String) : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun fullKey(key: String) = "${namespace}.$key"

    override fun getString(key: String, defaultValue: String?): String? {
        return defaults.stringForKey(fullKey(key)) ?: defaultValue
    }

    override fun putString(key: String, value: String?) {
        if (value == null) {
            defaults.removeObjectForKey(fullKey(key))
        } else {
            defaults.setObject(value, forKey = fullKey(key))
        }
    }

    override fun getLong(key: String, defaultValue: Long): Long {
        val obj = defaults.objectForKey(fullKey(key)) as? NSNumber ?: return defaultValue
        return obj.longLongValue
    }

    override fun putLong(key: String, value: Long) {
        defaults.setObject(NSNumber(longLong = value), forKey = fullKey(key))
    }

    override fun getInt(key: String, defaultValue: Int): Int {
        val obj = defaults.objectForKey(fullKey(key)) as? NSNumber ?: return defaultValue
        return obj.intValue
    }

    override fun putInt(key: String, value: Int) {
        defaults.setObject(NSNumber(int = value), forKey = fullKey(key))
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        val obj = defaults.objectForKey(fullKey(key)) as? NSNumber ?: return defaultValue
        return obj.boolValue
    }

    override fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = fullKey(key))
    }
}

class IosKeyValueStoreFactory : KeyValueStoreFactory {
    override fun create(namespace: String): KeyValueStore = IosKeyValueStore(namespace)
}

class IosBiometricAuthenticator : BiometricAuthenticator {
    override fun canAuthenticateWithBiometrics(): Boolean {
        return IosPlatformRegistry.biometricDelegate?.canAuthenticateWithBiometrics() ?: false
    }

    override fun promptBiometric(
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val delegate = IosPlatformRegistry.biometricDelegate
        if (delegate == null) {
            onError("Thiết bị chưa hỗ trợ sinh trắc học.")
            return
        }
        delegate.promptBiometric(title, subtitle, negativeButtonText, onSuccess, onError)
    }
}

@Composable
actual fun rememberBiometricAuthenticator(): BiometricAuthenticator {
    return remember { IosBiometricAuthenticator() }
}

@Composable
actual fun rememberMediaPickerController(
    onImageSaved: (String) -> Unit,
    onError: (String) -> Unit
): MediaPickerController {
    return remember(onImageSaved, onError) {
        object : MediaPickerController {
            override fun launchCamera() {
                val delegate = IosPlatformRegistry.mediaPickerDelegate
                if (delegate == null) {
                    onError("Máy ảnh chưa sẵn sàng trên thiết bị này.")
                } else {
                    delegate.launchCamera(onImageSaved, onError)
                }
            }

            override fun launchGallery() {
                val delegate = IosPlatformRegistry.mediaPickerDelegate
                if (delegate == null) {
                    onError("Thư viện ảnh chưa sẵn sàng trên thiết bị này.")
                } else {
                    delegate.launchGallery(onImageSaved, onError)
                }
            }
        }
    }
}

class IosReminderScheduler : ReminderScheduler {
    override fun scheduleDailyReminder(hour: Int, minute: Int) {
        IosPlatformRegistry.reminderDelegate?.scheduleDailyReminder(hour, minute)
    }

    override fun cancelDailyReminder() {
        IosPlatformRegistry.reminderDelegate?.cancelDailyReminder()
    }
}

class IosReportShareExporter : ReportShareExporter {
    override fun exportAndShareMonthlyPdf(
        month: Int,
        year: Int,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean {
        val delegate = IosPlatformRegistry.reportExportDelegate ?: return false
        return delegate.exportAndSharePdf(
            title = "BÁO CÁO THU CHI THÁNG $month/$year",
            periodSubtitle = "Kỳ báo cáo: Tháng $month/$year",
            fileName = "BaoCaoChiTieu_T${month}_${year}.pdf",
            transactions = transactions,
            ledgerName = ledgerName
        )
    }

    override fun exportAndShareCustomRangePdf(
        startDate: Long,
        endDate: Long,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean {
        val delegate = IosPlatformRegistry.reportExportDelegate ?: return false
        val (periodSubtitle, fileName) = ReportFormatter.buildCustomRangeMetadata(startDate, endDate)
        return delegate.exportAndSharePdf(
            title = "BÁO CÁO THU CHI THEO KỲ",
            periodSubtitle = periodSubtitle,
            fileName = fileName,
            transactions = transactions,
            ledgerName = ledgerName
        )
    }

    override fun exportAndShareExcel(
        periodTitle: String,
        transactions: List<TransactionEntity>
    ): Boolean {
        val delegate = IosPlatformRegistry.reportExportDelegate ?: return false
        val csv = ReportFormatter.buildCsvContent(
            periodTitle = periodTitle,
            transactions = transactions
        )
        val fileName = "SoChiTieu_${TimeUtils.currentTimeMillis()}.csv"
        return delegate.exportAndShareCsv(fileName = fileName, csvContent = csv)
    }
}

class IosInvoiceStorage : InvoiceStorage {
    @OptIn(ExperimentalForeignApi::class)
    private fun currentDocumentsPath(): String? {
        return NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = false,
            error = null
        )?.path
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun resolveLocalPath(filePath: String): String {
        val normalized = filePath.removePrefix("file://")
        val fm = NSFileManager.defaultManager
        if (fm.fileExistsAtPath(normalized)) {
            return normalized
        }
        // Handle iOS app container UUID changes across reinstalls/Sideloadly refreshes
        val docsDir = currentDocumentsPath() ?: return normalized
        val documentsMarker = "/Documents/"
        val relativePath = when {
            normalized.contains(documentsMarker) -> normalized.substringAfter(documentsMarker)
            !normalized.startsWith("/") -> normalized
            else -> return normalized
        }
        return "$docsDir/$relativePath"
    }

    @OptIn(ExperimentalForeignApi::class)
    override fun deleteImageFile(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        if (filePath.startsWith("http://") || filePath.startsWith("https://")) return
        val resolved = resolveLocalPath(filePath)
        NSFileManager.defaultManager.removeItemAtPath(resolved, null)
    }

    override fun resolveImageModel(filePath: String): Any {
        if (filePath.startsWith("http://") || filePath.startsWith("https://")) {
            return filePath
        }
        return "file://${resolveLocalPath(filePath)}"
    }
}

class IosMessageFeedback : MessageFeedback {
    override fun showMessage(message: String) {
        IosFeedbackBus.post(message)
    }
}

class IosAuthGateway : AuthGateway {
    override val currentUser: AuthUser?
        get() = IosPlatformRegistry.authDelegate?.getCurrentUser()

    override fun authStateFlow(): Flow<AuthUser?> {
        val delegate = IosPlatformRegistry.authDelegate ?: return flowOf(null)
        return callbackFlow {
            val cancel = delegate.observeAuthState { user ->
                trySend(user)
            }
            awaitClose { cancel() }
        }
    }

    override suspend fun attemptAutoSignIn(): AuthUser? {
        val delegate = IosPlatformRegistry.authDelegate ?: return null
        return suspendCancellableCoroutine { cont ->
            delegate.attemptAutoSignIn { user ->
                if (cont.isActive) cont.resume(user)
            }
        }
    }

    override suspend fun signInWithGoogle(): GoogleSignInResult {
        val delegate = IosPlatformRegistry.authDelegate
            ?: return GoogleSignInResult.Error("Chưa cấu hình Firebase / Google Sign-In cho iOS (thiếu GoogleService-Info.plist).")
        return suspendCancellableCoroutine { cont ->
            delegate.signInWithGoogle(
                onSuccess = { user ->
                    if (cont.isActive) cont.resume(GoogleSignInResult.Success(user))
                },
                onCancelled = {
                    if (cont.isActive) cont.resume(GoogleSignInResult.Cancelled)
                },
                onError = { msg ->
                    if (cont.isActive) cont.resume(GoogleSignInResult.Error(msg))
                }
            )
        }
    }

    override suspend fun signOut() {
        val delegate = IosPlatformRegistry.authDelegate ?: return
        suspendCancellableCoroutine { cont ->
            delegate.signOut {
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }
}

class IosFirestoreRemoteStore : CloudSyncRemoteStore {
    private val delegate: IosFirestoreDelegate?
        get() = IosPlatformRegistry.firestoreDelegate

    private suspend fun awaitUnit(block: ((String?) -> Unit) -> Unit): Result<Unit> =
        suspendCancellableCoroutine { cont ->
            block { errorMessage ->
                if (cont.isActive) {
                    if (errorMessage == null) {
                        cont.resume(Result.success(Unit))
                    } else {
                        cont.resume(Result.failure(IllegalStateException(errorMessage)))
                    }
                }
            }
        }

    private suspend fun <T> awaitList(block: ((List<T>) -> Unit, (String) -> Unit) -> Unit): List<T> =
        suspendCancellableCoroutine { cont ->
            block(
                { items ->
                    if (cont.isActive) cont.resume(items)
                },
                { errorMessage ->
                    if (cont.isActive) cont.resumeWithException(IllegalStateException(errorMessage))
                }
            )
        }

    override suspend fun ensureUserProfile(user: AuthUser): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        return awaitUnit { cb ->
            d.ensureUserProfile(user.uid, user.displayName, user.email, user.photoUrl, cb)
        }
    }

    override fun observeLedgers(userId: String): Flow<List<LedgerEntity>> = callbackFlow {
        val d = delegate
        if (d == null) {
            close(IllegalStateException("Firestore iOS chưa được khởi tạo"))
            return@callbackFlow
        }
        val cancel = d.observeLedgers(
            userId = userId,
            onData = { trySend(it) },
            onError = { close(IllegalStateException(it)) }
        )
        awaitClose { cancel() }
    }

    override fun observeCategories(userId: String): Flow<List<CategoryEntity>> = callbackFlow {
        val d = delegate
        if (d == null) {
            close(IllegalStateException("Firestore iOS chưa được khởi tạo"))
            return@callbackFlow
        }
        val cancel = d.observeCategories(
            userId = userId,
            onData = { trySend(it) },
            onError = { close(IllegalStateException(it)) }
        )
        awaitClose { cancel() }
    }

    override fun observeBudgets(userId: String): Flow<List<CategoryBudgetEntity>> = callbackFlow {
        val d = delegate
        if (d == null) {
            close(IllegalStateException("Firestore iOS chưa được khởi tạo"))
            return@callbackFlow
        }
        val cancel = d.observeBudgets(
            userId = userId,
            onData = { trySend(it) },
            onError = { close(IllegalStateException(it)) }
        )
        awaitClose { cancel() }
    }

    override fun observeTransactions(userId: String): Flow<List<TransactionEntity>> = callbackFlow {
        val d = delegate
        if (d == null) {
            close(IllegalStateException("Firestore iOS chưa được khởi tạo"))
            return@callbackFlow
        }
        val cancel = d.observeTransactions(
            userId = userId,
            onData = { trySend(it) },
            onError = { close(IllegalStateException(it)) }
        )
        awaitClose { cancel() }
    }

    override suspend fun fetchLedgers(userId: String): List<LedgerEntity> {
        val d = delegate ?: throw IllegalStateException("Firestore iOS chưa được khởi tạo")
        return awaitList { ok, err -> d.fetchLedgers(userId, ok, err) }
    }

    override suspend fun fetchCategories(userId: String): List<CategoryEntity> {
        val d = delegate ?: throw IllegalStateException("Firestore iOS chưa được khởi tạo")
        return awaitList { ok, err -> d.fetchCategories(userId, ok, err) }
    }

    override suspend fun fetchBudgets(userId: String): List<CategoryBudgetEntity> {
        val d = delegate ?: throw IllegalStateException("Firestore iOS chưa được khởi tạo")
        return awaitList { ok, err -> d.fetchBudgets(userId, ok, err) }
    }

    override suspend fun fetchTransactions(userId: String): List<TransactionEntity> {
        val d = delegate ?: throw IllegalStateException("Firestore iOS chưa được khởi tạo")
        return awaitList { ok, err -> d.fetchTransactions(userId, ok, err) }
    }

    override suspend fun pushLedger(userId: String, ledger: LedgerEntity): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = sanitizeFirestoreId(ledger.id)
        return awaitUnit { cb -> d.pushLedger(userId, docId, ledger, cb) }
    }

    override suspend fun deleteLedgerRemote(userId: String, ledgerId: String): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = sanitizeFirestoreId(ledgerId)
        return awaitUnit { cb -> d.deleteLedgerRemote(userId, docId, cb) }
    }

    override suspend fun pushCategory(userId: String, category: CategoryEntity, updatedAtMs: Long): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = sanitizeFirestoreId(category.id)
        return awaitUnit { cb -> d.pushCategory(userId, docId, category, updatedAtMs, cb) }
    }

    override suspend fun deleteCategoryRemote(userId: String, categoryId: String): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = sanitizeFirestoreId(categoryId)
        return awaitUnit { cb -> d.deleteCategoryRemote(userId, docId, cb) }
    }

    override suspend fun pushBudget(userId: String, budget: CategoryBudgetEntity): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = budgetDocumentId(budget.ledgerId, budget.categoryId, budget.month, budget.year)
        return awaitUnit { cb -> d.pushBudget(userId, docId, budget, cb) }
    }

    override suspend fun deleteBudgetRemote(userId: String, budget: CategoryBudgetEntity): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = budgetDocumentId(budget.ledgerId, budget.categoryId, budget.month, budget.year)
        return awaitUnit { cb -> d.deleteBudgetRemote(userId, docId, cb) }
    }

    override suspend fun pushTransaction(userId: String, tx: TransactionEntity): Result<Unit> {
        val d = delegate ?: return Result.failure(IllegalStateException("Firestore iOS chưa được khởi tạo"))
        val docId = sanitizeFirestoreId(tx.uuid)
        return awaitUnit { cb -> d.pushTransaction(userId, docId, tx, cb) }
    }
}

class IosPlatformServices : PlatformServices {
    override val storeFactory: KeyValueStoreFactory = IosKeyValueStoreFactory()
    override val reminderScheduler: ReminderScheduler = IosReminderScheduler()
    override val reportExporter: ReportShareExporter = IosReportShareExporter()
    override val invoiceStorage: InvoiceStorage = IosInvoiceStorage()
    override val messageFeedback: MessageFeedback = IosMessageFeedback()
    override val authGateway: AuthGateway = IosAuthGateway()
    override val cloudSyncRemoteStore: CloudSyncRemoteStore = IosFirestoreRemoteStore()

    @OptIn(ExperimentalForeignApi::class)
    override fun hideSystemKeyboard() {
        val resignAll = {
            val app = UIApplication.sharedApplication
            app.connectedScenes.forEach { scene ->
                val windowScene = scene as? UIWindowScene
                windowScene?.windows?.forEach { win ->
                    (win as? UIWindow)?.endEditing(true)
                }
            }
            @Suppress("DEPRECATION")
            app.windows.forEach { win ->
                (win as? UIWindow)?.endEditing(true)
            }
            @Suppress("DEPRECATION")
            app.keyWindow?.endEditing(true)
            app.sendAction(
                action = NSSelectorFromString("resignFirstResponder"),
                to = null,
                from = null,
                forEvent = null
            )
        }
        if (NSThread.isMainThread) {
            resignAll()
        }
        dispatch_async(dispatch_get_main_queue()) {
            resignAll()
        }
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class KeyboardDoneTarget(
    private val onDone: () -> Unit
) : NSObject() {
    @ObjCAction
    fun onDoneTapped() {
        onDone()
    }
}

@OptIn(ExperimentalForeignApi::class)
private class KeyboardDoneToolbar(
    onDone: () -> Unit
) : UIToolbar(frame = CGRectMake(0.0, 0.0, 320.0, 44.0)) {
    // Strongly retained because UIBarButtonItem.target is unowned in UIKit.
    private val target = KeyboardDoneTarget(onDone)

    init {
        autoresizingMask = UIViewAutoresizingFlexibleWidth
        val flex = UIBarButtonItem(
            barButtonSystemItem = UIBarButtonSystemItem.UIBarButtonSystemItemFlexibleSpace,
            target = null,
            action = null
        )
        val done = UIBarButtonItem(
            title = "Xong",
            style = UIBarButtonItemStyle.UIBarButtonItemStyleDone,
            target = target,
            action = NSSelectorFromString("onDoneTapped")
        )
        setItems(listOf(flex, done), animated = false)
        sizeToFit()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
actual fun createPlatformImeOptions(onDone: () -> Unit): PlatformImeOptions? =
    PlatformImeOptions {
        inputAccessoryView(KeyboardDoneToolbar(onDone))
    }
