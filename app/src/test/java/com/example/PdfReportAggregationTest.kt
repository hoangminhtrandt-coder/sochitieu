package com.example

import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.export.PdfReportExporter
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfReportAggregationTest {

    @Test
    fun `aggregateByCategory preserves all categories and totals without truncation`() {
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

        val result = PdfReportExporter.aggregateByCategory(transactions, fallbackName = "Khác")

        assertEquals(13, result.size)
        assertEquals("Danh mục 12", result.first().name)
        assertEquals(120_000.0, result.first().amount, 0.01)
        assertEquals(13, result.sumOf { it.count })
        assertEquals(830_000.0, result.sumOf { it.amount }, 0.01)
        assertEquals(1, result.count { it.name == "Khác" && it.amount == 50_000.0 })
    }

    @Test
    fun `needsPageBreak triggers new page when row exceeds page content bottom`() {
        var currentY = 110f
        var pageCount = 1
        val rowHeights = List(60) { 36f }

        rowHeights.forEach { rowHeight ->
            if (PdfReportExporter.needsPageBreak(currentY, rowHeight, contentBottom = 790f)) {
                pageCount += 1
                currentY = 110f
            }
            currentY += rowHeight
        }

        org.junit.Assert.assertTrue("60 rows should span multiple pages", pageCount >= 3)
    }
}
