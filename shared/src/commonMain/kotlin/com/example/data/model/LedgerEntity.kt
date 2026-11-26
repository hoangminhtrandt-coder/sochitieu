package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.util.TimeUtils
import com.example.util.randomUuid

@Entity(tableName = "ledgers")
data class LedgerEntity(
    @PrimaryKey
    val id: String = randomUuid(),
    val name: String,
    val description: String = "",
    val iconName: String = "AccountBalanceWallet",
    val color: Long = 0xFF059669L,
    val isDefault: Boolean = false,
    val createdAt: Long = TimeUtils.currentTimeMillis(),
    val updatedAt: Long = TimeUtils.currentTimeMillis()
)

data class LedgerSummary(
    val ledgerId: String,
    val transactionCount: Int = 0,
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0
) {
    val netBalance: Double get() = totalIncome - totalExpense
}

data class LedgerTemplate(
    val name: String,
    val description: String,
    val iconName: String,
    val color: Long
)

object DefaultLedgers {
    const val DEFAULT_LEDGER_ID = "default_personal"

    fun getDefaultLedger(): LedgerEntity {
        return LedgerEntity(
            id = DEFAULT_LEDGER_ID,
            name = "Sổ cá nhân",
            description = "Chi tiêu sinh hoạt & tài chính cá nhân",
            iconName = "Person",
            color = 0xFF059669L,
            isDefault = true
        )
    }

    val templates = listOf(
        LedgerTemplate(
            name = "Sổ công việc",
            description = "Công tác phí, tiếp khách, thiết bị làm việc",
            iconName = "Work",
            color = 0xFF2563EBL
        ),
        LedgerTemplate(
            name = "Sổ gia đình",
            description = "Chi tiêu chung, điện nước, con cái",
            iconName = "Home",
            color = 0xFF0D9488L
        ),
        LedgerTemplate(
            name = "Quỹ du lịch",
            description = "Vé máy bay, khách sạn, ăn uống du lịch",
            iconName = "Flight",
            color = 0xFFF59E0BL
        ),
        LedgerTemplate(
            name = "Kinh doanh",
            description = "Doanh thu, nhập hàng & chi phí vận hành",
            iconName = "Store",
            color = 0xFF8B5CF6L
        ),
        LedgerTemplate(
            name = "Quỹ tiết kiệm",
            description = "Tích lũy dài hạn & đầu tư",
            iconName = "Savings",
            color = 0xFFE11D48L
        )
    )
}
