package com.example.data.db

import android.content.Context
import android.os.Build
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineScope
import kotlin.concurrent.Volatile

object AndroidDatabaseProvider {
    @Volatile
    private var INSTANCE: FinanceDatabase? = null

    fun getDatabase(context: Context, scope: CoroutineScope): FinanceDatabase {
        return INSTANCE ?: synchronized(this) {
            INSTANCE ?: run {
                val appContext = context.applicationContext
                val dbFile = appContext.getDatabasePath(FinanceDatabase.DATABASE_NAME)
                val builder: RoomDatabase.Builder<FinanceDatabase> = Room.databaseBuilder(
                    context = appContext,
                    name = dbFile.absolutePath
                )
                val driver = if ("robolectric".equals(Build.FINGERPRINT, ignoreCase = true)) {
                    null
                } else {
                    BundledSQLiteDriver()
                }
                FinanceDatabase.buildDatabase(builder, scope, driver).also { INSTANCE = it }
            }
        }
    }
}
