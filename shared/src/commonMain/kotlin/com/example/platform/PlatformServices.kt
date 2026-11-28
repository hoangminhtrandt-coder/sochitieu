package com.example.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.input.PlatformImeOptions
import com.example.data.model.TransactionEntity

interface KeyValueStore {
    fun getString(key: String, defaultValue: String? = null): String?
    fun putString(key: String, value: String?)
    fun getLong(key: String, defaultValue: Long = 0L): Long
    fun putLong(key: String, value: Long)
    fun getInt(key: String, defaultValue: Int = 0): Int
    fun putInt(key: String, value: Int)
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean)
}

interface KeyValueStoreFactory {
    fun create(namespace: String): KeyValueStore
}

interface BiometricAuthenticator {
    fun canAuthenticateWithBiometrics(): Boolean
    fun promptBiometric(
        title: String = "Xác thực sinh trắc học",
        subtitle: String = "Dùng vân tay hoặc khuôn mặt để mở khóa Sổ Chi Tiêu",
        negativeButtonText: String = "Dùng mã PIN",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    )
}

interface ReminderScheduler {
    fun scheduleDailyReminder(hour: Int, minute: Int)
    fun cancelDailyReminder()
}

interface ReportShareExporter {
    fun exportAndShareMonthlyPdf(
        month: Int,
        year: Int,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean

    fun exportAndShareCustomRangePdf(
        startDate: Long,
        endDate: Long,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean

    fun exportAndShareExcel(
        periodTitle: String,
        transactions: List<TransactionEntity>
    ): Boolean
}

interface InvoiceStorage {
    fun deleteImageFile(filePath: String?)
    fun resolveImageModel(filePath: String): Any = filePath
}

interface MediaPickerController {
    fun launchCamera()
    fun launchGallery()
}

interface MessageFeedback {
    fun showMessage(message: String)
}

@Composable
expect fun rememberMediaPickerController(
    onImageSaved: (String) -> Unit,
    onError: (String) -> Unit
): MediaPickerController

@Composable
expect fun rememberBiometricAuthenticator(): BiometricAuthenticator

interface PlatformServices {
    val storeFactory: KeyValueStoreFactory
    val reminderScheduler: ReminderScheduler
    val reportExporter: ReportShareExporter
    val invoiceStorage: InvoiceStorage
    val messageFeedback: MessageFeedback
    val authGateway: com.example.sync.AuthGateway
    val cloudSyncRemoteStore: com.example.sync.CloudSyncRemoteStore
    fun hideSystemKeyboard() {}
}

val LocalPlatformServices = staticCompositionLocalOf<PlatformServices> {
    error("PlatformServices not provided")
}

expect fun createPlatformImeOptions(onDone: () -> Unit): PlatformImeOptions?
