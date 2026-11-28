package com.example.platform

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.model.TransactionEntity
import com.example.export.ExcelReportExporter
import com.example.export.PdfReportExporter
import com.example.reminder.ReminderPreferences
import com.example.security.BiometricAuthManager
import com.example.sync.AndroidFirebaseAuthGateway
import com.example.sync.AndroidFirestoreRemoteStore
import com.example.sync.AuthGateway
import com.example.sync.CloudSyncRemoteStore
import com.example.util.InvoiceImageHelper
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.lang.ref.WeakReference
import java.util.Calendar

class AndroidKeyValueStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String, defaultValue: String?): String? =
        prefs.getString(key, defaultValue)

    override fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }

    override fun getLong(key: String, defaultValue: Long): Long =
        prefs.getLong(key, defaultValue)

    override fun putLong(key: String, value: Long) {
        prefs.edit().putLong(key, value).apply()
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        prefs.getInt(key, defaultValue)

    override fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}

class AndroidKeyValueStoreFactory(private val appContext: Context) : KeyValueStoreFactory {
    override fun create(namespace: String): KeyValueStore {
        return AndroidKeyValueStore(
            appContext.getSharedPreferences(namespace, Context.MODE_PRIVATE)
        )
    }
}

class AndroidBiometricAuthenticator(
    private val context: Context,
    private val activity: FragmentActivity?
) : BiometricAuthenticator {
    override fun canAuthenticateWithBiometrics(): Boolean =
        BiometricAuthManager.canAuthenticateWithBiometrics(context)

    override fun promptBiometric(
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val host = activity
        if (host == null) {
            onError("Không thể mở xác thực sinh trắc học lúc này.")
            return
        }
        BiometricAuthManager.promptBiometric(
            activity = host,
            title = title,
            subtitle = subtitle,
            negativeButtonText = negativeButtonText,
            onSuccess = onSuccess,
            onError = onError
        )
    }
}

@Composable
actual fun rememberBiometricAuthenticator(): BiometricAuthenticator {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    return remember(context, activity) {
        AndroidBiometricAuthenticator(context, activity)
    }
}

@Composable
actual fun rememberMediaPickerController(
    onImageSaved: (String) -> Unit,
    onError: (String) -> Unit
): MediaPickerController {
    val context = LocalContext.current
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    var tempCameraFilePath by remember { mutableStateOf<String?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val path = tempCameraFilePath
        if (success && path != null) {
            onImageSaved(path)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            val (uri, file) = InvoiceImageHelper.createTempPictureUri(context)
            tempCameraUri = uri
            tempCameraFilePath = file.absolutePath
            try {
                takePictureLauncher.launch(uri)
            } catch (_: Exception) {
                onError("Thiết bị không hỗ trợ mở máy ảnh.")
            }
        } else {
            onError("Cần cấp quyền máy ảnh để chụp hoá đơn")
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = InvoiceImageHelper.copyImageToAppStorage(context, uri)
            if (savedPath != null) {
                onImageSaved(savedPath)
            } else {
                onError("Không thể lưu ảnh từ thư viện")
            }
        }
    }

    return remember(context) {
        object : MediaPickerController {
            override fun launchCamera() {
                val hasPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPermission) {
                    val (uri, file) = InvoiceImageHelper.createTempPictureUri(context)
                    tempCameraUri = uri
                    tempCameraFilePath = file.absolutePath
                    try {
                        takePictureLauncher.launch(uri)
                    } catch (_: Exception) {
                        onError("Thiết bị không hỗ trợ mở máy ảnh.")
                    }
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            override fun launchGallery() {
                try {
                    pickMediaLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: Exception) {
                    onError("Không thể mở thư viện ảnh trên thiết bị này.")
                }
            }
        }
    }
}

class AndroidReminderScheduler(
    private val context: Context,
    private val receiverClass: Class<*>
) : ReminderScheduler {
    override fun scheduleDailyReminder(hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, receiverClass)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        val scheduleFallbackAlarm = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        }

        try {
            val canScheduleExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && canScheduleExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                scheduleFallbackAlarm()
            }
        } catch (_: SecurityException) {
            try {
                scheduleFallbackAlarm()
            } catch (_: Exception) {
                // Ignore if device blocks background alarms completely
            }
        }
    }

    override fun cancelDailyReminder() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, receiverClass)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pendingIntent)
    }

    fun rescheduleIfEnabled() {
        val prefs = ReminderPreferences(
            store = AndroidKeyValueStoreFactory(context).create(ReminderPreferences.PREFS_NAME),
            scheduler = this
        )
        if (!prefs.isReminderEnabled()) return
        val (hour, minute) = prefs.getReminderTime()
        scheduleDailyReminder(hour, minute)
    }

    companion object {
        private const val REQUEST_CODE = 2002
    }
}

class AndroidReportShareExporter(private val context: Context) : ReportShareExporter {
    override fun exportAndShareMonthlyPdf(
        month: Int,
        year: Int,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean {
        val file = PdfReportExporter.exportMonthlyReport(context, month, year, transactions, ledgerName)
            ?: return false
        return PdfReportExporter.sharePdf(context, file)
    }

    override fun exportAndShareCustomRangePdf(
        startDate: Long,
        endDate: Long,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): Boolean {
        val file = PdfReportExporter.exportCustomRangeReport(context, startDate, endDate, transactions, ledgerName)
            ?: return false
        return PdfReportExporter.sharePdf(context, file)
    }

    override fun exportAndShareExcel(
        periodTitle: String,
        transactions: List<TransactionEntity>
    ): Boolean {
        val file = ExcelReportExporter.exportToExcel(context, periodTitle, transactions)
            ?: return false
        return ExcelReportExporter.shareExcel(context, file)
    }
}

class AndroidInvoiceStorage : InvoiceStorage {
    override fun deleteImageFile(filePath: String?) {
        InvoiceImageHelper.deleteImageFile(filePath)
    }

    override fun resolveImageModel(filePath: String): Any {
        return File(filePath)
    }
}

class AndroidMessageFeedback(private val context: Context) : MessageFeedback {
    override fun showMessage(message: String) {
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}

class ActivityTracker : Application.ActivityLifecycleCallbacks {
    private var currentActivityRef: WeakReference<Activity>? = null

    val currentActivity: Activity?
        get() = currentActivityRef?.get()

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        currentActivityRef = WeakReference(activity)
    }

    override fun onActivityStarted(activity: Activity) {
        currentActivityRef = WeakReference(activity)
    }

    override fun onActivityResumed(activity: Activity) {
        currentActivityRef = WeakReference(activity)
    }

    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) {
        if (currentActivityRef?.get() === activity) {
            currentActivityRef = null
        }
    }
}

class AndroidPlatformServices(
    application: Application,
    webClientId: String,
    firestoreDatabaseId: String,
    reminderReceiverClass: Class<*>
) : PlatformServices {

    private val activityTracker = ActivityTracker().also {
        application.registerActivityLifecycleCallbacks(it)
    }

    override val storeFactory: KeyValueStoreFactory = AndroidKeyValueStoreFactory(application.applicationContext)
    override val reminderScheduler: ReminderScheduler = AndroidReminderScheduler(application.applicationContext, reminderReceiverClass)
    override val reportExporter: ReportShareExporter = AndroidReportShareExporter(application.applicationContext)
    override val invoiceStorage: InvoiceStorage = AndroidInvoiceStorage()
    override val messageFeedback: MessageFeedback = AndroidMessageFeedback(application.applicationContext)

    override val authGateway: AuthGateway by lazy {
        AndroidFirebaseAuthGateway(
            appContext = application.applicationContext,
            webClientId = webClientId,
            currentActivityProvider = { activityTracker.currentActivity }
        )
    }

    override val cloudSyncRemoteStore: CloudSyncRemoteStore by lazy {
        val db = if (firestoreDatabaseId.isNotBlank()) {
            FirebaseFirestore.getInstance(firestoreDatabaseId)
        } else {
            FirebaseFirestore.getInstance()
        }
        AndroidFirestoreRemoteStore(db = db)
    }
}

actual fun createPlatformImeOptions(onDone: () -> Unit): PlatformImeOptions? = null
