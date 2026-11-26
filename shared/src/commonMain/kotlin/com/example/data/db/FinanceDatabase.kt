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
import com.example.data.model.TransactionType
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

            val now = TimeUtils.currentTimeMillis()
            val currentYear = TimeUtils.currentYear(now)
            val currentMonth = TimeUtils.currentMonth(now)

            val initialBudgets = listOf(
                CategoryBudgetEntity(
                    categoryId = "food",
                    categoryName = "Ăn uống",
                    monthlyLimit = 4500000.0,
                    month = currentMonth,
                    year = currentYear
                ),
                CategoryBudgetEntity(
                    categoryId = "shopping",
                    categoryName = "Mua sắm",
                    monthlyLimit = 2000000.0,
                    month = currentMonth,
                    year = currentYear
                ),
                CategoryBudgetEntity(
                    categoryId = "bills",
                    categoryName = "Hóa đơn & Tiện ích",
                    monthlyLimit = 1800000.0,
                    month = currentMonth,
                    year = currentYear
                ),
                CategoryBudgetEntity(
                    categoryId = "transport",
                    categoryName = "Di chuyển",
                    monthlyLimit = 1200000.0,
                    month = currentMonth,
                    year = currentYear
                ),
                CategoryBudgetEntity(
                    categoryId = "entertainment",
                    categoryName = "Giải trí",
                    monthlyLimit = 1000000.0,
                    month = currentMonth,
                    year = currentYear
                )
            )
            budgetDao.insertAll(initialBudgets)

            val salaryDate = TimeUtils.dateTimeMillis(currentYear, currentMonth, 5, 9, 0)
            val bonusDate = TimeUtils.dateTimeMillis(currentYear, currentMonth, 15, 9, 0)
            val billDate = TimeUtils.dateTimeMillis(currentYear, currentMonth, 10, 14, 0)
            val todayMorning = TimeUtils.getStartOfDay(now) + 8 * 3_600_000L + 30 * 60_000L
            val todayLunch = TimeUtils.getStartOfDay(now) + 12 * 3_600_000L + 15 * 60_000L
            val yesterdayDinner = TimeUtils.getStartOfDay(TimeUtils.yesterdayTimestamp()) + 19 * 3_600_000L

            val transList = listOf(
                TransactionEntity(
                    type = TransactionType.INCOME,
                    amount = 25000000.0,
                    categoryId = "salary",
                    categoryName = "Tiền lương",
                    categoryIcon = "Payments",
                    categoryColor = 0xFF10B981,
                    date = salaryDate,
                    note = "Lương hàng tháng công ty",
                    wallet = "Tài khoản ngân hàng"
                ),
                TransactionEntity(
                    type = TransactionType.INCOME,
                    amount = 3000000.0,
                    categoryId = "bonus",
                    categoryName = "Thưởng & Phụ cấp",
                    categoryIcon = "CardGiftcard",
                    categoryColor = 0xFF3B82F6,
                    date = bonusDate,
                    note = "Thưởng dự án hoàn thành tốt",
                    wallet = "Tài khoản ngân hàng"
                ),
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amount = 45000.0,
                    categoryId = "food",
                    categoryName = "Ăn uống",
                    categoryIcon = "Restaurant",
                    categoryColor = 0xFFEF4444,
                    date = todayMorning,
                    note = "Cà phê & Bánh mì sáng",
                    wallet = "Tiền mặt"
                ),
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amount = 75000.0,
                    categoryId = "food",
                    categoryName = "Ăn uống",
                    categoryIcon = "Restaurant",
                    categoryColor = 0xFFEF4444,
                    date = todayLunch,
                    note = "Cơm trưa văn phòng",
                    wallet = "Ví điện tử (MoMo/ZaloPay)"
                ),
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amount = 250000.0,
                    categoryId = "shopping",
                    categoryName = "Mua sắm",
                    categoryIcon = "ShoppingBag",
                    categoryColor = 0xFFEC4899,
                    date = yesterdayDinner,
                    note = "Đồ dùng gia đình siêu thị",
                    wallet = "Thẻ tín dụng"
                ),
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amount = 650000.0,
                    categoryId = "bills",
                    categoryName = "Hóa đơn & Tiện ích",
                    categoryIcon = "ReceiptLong",
                    categoryColor = 0xFFF59E0B,
                    date = billDate,
                    note = "Tiền điện nước tháng này",
                    wallet = "Tài khoản ngân hàng"
                ),
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amount = 180000.0,
                    categoryId = "transport",
                    categoryName = "Di chuyển",
                    categoryIcon = "DirectionsCar",
                    categoryColor = 0xFF3B82F6,
                    date = billDate + 86_400_000L,
                    note = "Đổ xăng xe máy",
                    wallet = "Tiền mặt"
                )
            )
            transactionDao.insertAll(transList)
        }
    }
}
