package com.example.data.db

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

object IosDatabaseProvider {
    private var instance: FinanceDatabase? = null

    fun getDatabase(scope: CoroutineScope): FinanceDatabase {
        val existing = instance
        if (existing != null) return existing
        val dbFilePath = documentDirectory() + "/" + FinanceDatabase.DATABASE_NAME
        val builder: RoomDatabase.Builder<FinanceDatabase> = Room.databaseBuilder(
            name = dbFilePath
        )
        return FinanceDatabase.buildDatabase(builder, scope, BundledSQLiteDriver()).also { instance = it }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun documentDirectory(): String {
        val documentDirectory = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null
        )
        return requireNotNull(documentDirectory?.path)
    }
}
