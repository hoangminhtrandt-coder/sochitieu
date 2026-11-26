package com.example

import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.export.ReportFormatter
import com.example.sync.budgetDocumentId
import com.example.sync.sanitizeFirestoreId
import com.example.util.TimeUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharedLogicTest {

    @Test
    fun aggregateByCategoryPreservesAllCategories() {
        val transactions = (1..12).map { idx ->
            TransactionEntity(
                id = idx.toLong(),
                type = TransactionType.EXPENSE,
                amount = idx * 10_000.0,
                categoryId = "cat_$idx",
                categoryName = "Danh mục $idx",
                categoryIcon = "ReceiptLong",
                categoryColor = 0xFF0F766E,
                date = 1_700_000_000_000L + idx * 1_000L,
                note = "Chi tiêu $idx",
                wallet = "Tiền mặt"
            )
        } + TransactionEntity(
            id = 99L,
            type = TransactionType.EXPENSE,
            amount = 50_000.0,
            categoryId = "cat_blank",
            categoryName = "   ",
            categoryIcon = "ReceiptLong",
            categoryColor = 0xFF0F766E,
            date = 1_700_000_100_000L,
            note = "Chi khác",
            wallet = "Tiền mặt"
        )

        val result = ReportFormatter.aggregateByCategory(transactions, fallbackName = "Khác")

        assertEquals(13, result.size)
        assertEquals("Danh mục 12", result.first().name)
        assertEquals(120_000.0, result.first().amount)
        assertEquals(13, result.sumOf { it.count })
        assertEquals(830_000.0, result.sumOf { it.amount })
        assertEquals(1, result.count { it.name == "Khác" && it.amount == 50_000.0 })
    }

    @Test
    fun formatVndFormatsPositiveAndNegativeAmounts() {
        assertEquals("25.000.000 ₫", TimeUtils.formatVnd(25_000_000.0))
        assertEquals("0 ₫", TimeUtils.formatVnd(0.0))
        assertEquals("-150.000 ₫", TimeUtils.formatVnd(-150_000.0))
    }

    @Test
    fun csvReportIncludesVietnameseHeaderAndTotals() {
        val txs = listOf(
            TransactionEntity(
                id = 1L,
                type = TransactionType.INCOME,
                amount = 10_000_000.0,
                categoryId = "salary",
                categoryName = "Tiền lương",
                categoryIcon = "Payments",
                categoryColor = 0xFF10B981,
                date = 1_700_000_000_000L,
                note = "Lương \"T11\"",
                wallet = "Ngân hàng"
            ),
            TransactionEntity(
                id = 2L,
                type = TransactionType.EXPENSE,
                amount = 250_000.0,
                categoryId = "food",
                categoryName = "Ăn uống",
                categoryIcon = "Restaurant",
                categoryColor = 0xFFEF4444,
                date = 1_700_000_100_000L,
                note = "Bữa tối",
                wallet = "Tiền mặt"
            )
        )

        val csv = ReportFormatter.buildCsvContent("Tháng 11/2026", txs, "26/11/2026 15:00")
        assertTrue(csv.contains("BÁO CÁO THU CHI CÁ NHÂN"))
        assertTrue(csv.contains("\"10000000\""))
        assertTrue(csv.contains("\"250000\""))
        assertTrue(csv.contains("Lương \"\"T11\"\""))
    }

    @Test
    fun firestoreIdSanitizationMatchesRules() {
        assertEquals("default_personal", sanitizeFirestoreId("default_personal"))
        assertEquals("a_b_c", sanitizeFirestoreId("a/b.c"))
        assertEquals("default_personal_food_2026_11", budgetDocumentId("default_personal", "food", 11, 2026))
    }
}
