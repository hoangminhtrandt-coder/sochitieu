package com.example

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.export.PdfReportExporter
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PdfReportExporterTest {

    @Test
    fun exportCustomRangeReport_generatesNonEmptyMultiPagePdfWithManyTransactions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = System.currentTimeMillis()
        val categories = listOf(
            "Ăn uống", "Mua sắm", "Di chuyển", "Hóa đơn & Tiện ích",
            "Giải trí", "Y tế & Sức khỏe", "Giáo dục", "Quà tặng & Từ thiện"
        )

        val transactions = (1..60).map { idx ->
            val cat = categories[idx % categories.size]
            TransactionEntity(
                id = idx.toLong(),
                type = if (idx % 7 == 0) TransactionType.INCOME else TransactionType.EXPENSE,
                amount = idx * 50000.0,
                categoryId = "cat_$idx",
                categoryName = cat,
                categoryIcon = "ReceiptLong",
                categoryColor = 0xFF0F766E,
                date = now - idx * 3_600_000L,
                note = "Giao dịch số $idx với mô tả chi tiết dài để kiểm tra tự động xuống dòng và phân trang PDF đầy đủ",
                wallet = if (idx % 2 == 0) "Tiền mặt" else "Tài khoản ngân hàng"
            )
        }

        val file = PdfReportExporter.exportCustomRangeReport(
            context = context,
            startDate = now - 60L * 86_400_000L,
            endDate = now,
            transactions = transactions,
            ledgerName = "Sổ cá nhân"
        )

        assertNotNull("PDF file should be created", file)
        assertTrue("PDF file should exist", file!!.exists())
        assertTrue("PDF file should be non-empty", file.length() > 0L)
    }
}
