package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.data.db.AndroidDatabaseProvider
import com.example.data.repository.CategoryRepository
import com.example.data.repository.FinanceRepository
import com.example.platform.AndroidPlatformServices
import com.example.reminder.DailyReminderReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FinanceApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { AndroidDatabaseProvider.getDatabase(this, applicationScope) }
    val categoryRepository by lazy { CategoryRepository(database.categoryDao()) }
    val repository by lazy {
        FinanceRepository(
            database.transactionDao(),
            database.budgetDao(),
            database.categoryDao(),
            database.ledgerDao()
        )
    }

    val platformServices by lazy {
        val webClientId = resolveStringResource("default_web_client_id")
        val firestoreDbId = resolveStringResource("firestore_database_id")
        AndroidPlatformServices(
            application = this,
            webClientId = webClientId,
            firestoreDatabaseId = firestoreDbId,
            reminderReceiverClass = DailyReminderReceiver::class.java
        )
    }

    private fun resolveStringResource(resName: String): String {
        val resId = resources.getIdentifier(resName, "string", packageName)
        return if (resId != 0) getString(resId) else ""
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
        // Ensure platformServices initializes its ActivityLifecycleCallbacks early
        platformServices
        applicationScope.launch {
            repository.ensureDefaultLedgerSeeded()
            repository.ensureDefaultCategoriesSeeded()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Nhắc nhở chi tiêu"
            val descriptionText = "Kênh thông báo nhắc nhở ghi chép chi tiêu hàng ngày"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_REMINDER_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_REMINDER_ID = "daily_spending_reminder_channel"
        lateinit var instance: FinanceApplication
            private set
    }
}
