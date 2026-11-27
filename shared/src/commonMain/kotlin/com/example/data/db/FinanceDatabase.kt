package com.example.data.db

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import com.example.data.model.CategoryBudgetEntity
import com.example.data.model.CategoryEntity
import com.example.data.model.DefaultCategories
import com.example.data.model.DefaultLedgers
import com.example.data.model.LedgerEntity
import com.example.data.model.TransactionEntity
import com.example.util.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch

@Suppress("KotlinNoActualForExpect")
expect object FinanceDatabaseConstructor : RoomDatabaseConstructor<FinanceDatabase> {
    override fun initialize(): FinanceDatabase
}

@Database(
    entities = [
        TransactionEntity::class,
        CategoryBudgetEntity::class,
        CategoryEntity::class,
        LedgerEntity::class
    ],
    version = 4,
    exportSchema = true
)
@ConstructedBy(FinanceDatabaseConstructor::class)
abstract class FinanceDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun categoryDao(): CategoryDao
    abstract fun ledgerDao(): LedgerDao

    companion object {
        const val DATABASE_NAME = "finance_database.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE transactions ADD COLUMN invoiceUri TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        iconName TEXT NOT NULL,
                        color INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        budgetLimit REAL NOT NULL DEFAULT 0.0,
                        isDefault INTEGER NOT NULL DEFAULT 0,
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ledgers (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL DEFAULT '',
                        iconName TEXT NOT NULL DEFAULT 'AccountBalanceWallet',
                        color INTEGER NOT NULL DEFAULT 4278556265,
                        isDefault INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                val now = TimeUtils.currentTimeMillis()
                connection.execSQL(
                    """
                    INSERT OR IGNORE INTO ledgers (id, name, description, iconName, color, isDefault, createdAt, updatedAt)
                    VALUES ('${DefaultLedgers.DEFAULT_LEDGER_ID}', 'Sổ cá nhân', 'Chi tiêu sinh hoạt & tài chính cá nhân', 'Person', 4278556265, 1, $now, $now)
                    """.trimIndent()
                )
                connection.execSQL("ALTER TABLE transactions ADD COLUMN ledgerId TEXT NOT NULL DEFAULT '${DefaultLedgers.DEFAULT_LEDGER_ID}'")
                connection.execSQL("ALTER TABLE category_budgets ADD COLUMN ledgerId TEXT NOT NULL DEFAULT '${DefaultLedgers.DEFAULT_LEDGER_ID}'")
            }
        }

        fun buildDatabase(
            builder: Builder<FinanceDatabase>,
            scope: CoroutineScope,
            driver: SQLiteDriver? = null
        ): FinanceDatabase {
            lateinit var database: FinanceDatabase
            if (driver != null) {
                builder.setDriver(driver)
            }
            database = builder
                .setQueryCoroutineContext(Dispatchers.IO)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(object : Callback() {
                    override fun onCreate(connection: SQLiteConnection) {
                        super.onCreate(connection)
                        scope.launch(Dispatchers.IO) {
                            populateInitialData(
                                database.transactionDao(),
                                database.budgetDao(),
                                database.categoryDao(),
                                database.ledgerDao()
                            )
                        }
                    }
                })
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
            return database
        }

        suspend fun populateInitialData(
            transactionDao: TransactionDao,
            budgetDao: BudgetDao,
            categoryDao: CategoryDao,
            ledgerDao: LedgerDao? = null
        ) {
            ledgerDao?.insertLedger(DefaultLedgers.getDefaultLedger())

            val defaultCategories = DefaultCategories.getDefaultEntities()
            categoryDao.insertAll(defaultCategories)
        }
    }
}
