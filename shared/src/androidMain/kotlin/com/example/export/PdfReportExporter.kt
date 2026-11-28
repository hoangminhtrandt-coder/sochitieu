package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.util.TimeUtils
import java.io.File
import java.io.FileOutputStream

object PdfReportExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 30f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f
    private const val CONTENT_TOP_CONTINUATION = 68f
    private const val CONTENT_BOTTOM = ReportFormatter.CONTENT_BOTTOM
    private const val FOOTER_LINE_Y = 804f
    private const val FOOTER_TEXT_Y = 820f

    fun exportMonthlyReport(
        context: Context,
        month: Int,
        year: Int,
        transactions: List<TransactionEntity>,
        ledgerName: String? = null
    ): File? {
        return exportReportInternal(
            context = context,
            title = "BÁO CÁO THU CHI THÁNG $month/$year",
            periodSubtitle = "Kỳ báo cáo: Tháng $month/$year",
            fileName = "BaoCaoChiTieu_T${month}_${year}.pdf",
            transactions = transactions,
            ledgerName = ledgerName
        )
    }

    fun exportCustomRangeReport(
        context: Context,
        startDate: Long,
        endDate: Long,
        transactions: List<TransactionEntity>,
        ledgerName: String? = null
    ): File? {
        val (periodSubtitle, fileName) = ReportFormatter.buildCustomRangeMetadata(startDate, endDate)
        return exportReportInternal(
            context = context,
            title = "BÁO CÁO THU CHI THEO KỲ",
            periodSubtitle = periodSubtitle,
            fileName = fileName,
            transactions = transactions,
            ledgerName = ledgerName
        )
    }

    private fun exportReportInternal(
        context: Context,
        title: String,
        periodSubtitle: String,
        fileName: String,
        transactions: List<TransactionEntity>,
        ledgerName: String?
    ): File? {
        val document = PdfDocument()
        val exportedDate = TimeUtils.formatDateTime(TimeUtils.currentTimeMillis())
        val fullSubtitle = buildString {
            append(periodSubtitle)
            if (!ledgerName.isNullOrBlank()) {
                append(" • Sổ: ")
                append(ledgerName)
            }
            append(" • Xuất: ")
            append(exportedDate)
        }

        val writer = MultiPagePdfWriter(
            document = document,
            headerTitle = title,
            headerSubtitle = fullSubtitle
        )

        writer.startFirstPage()

        val sortedTransactions = transactions.sortedByDescending { it.date }
        val incomeList = sortedTransactions.filter { it.type == TransactionType.INCOME }
        val expenseList = sortedTransactions.filter { it.type == TransactionType.EXPENSE }

        val totalIncome = incomeList.sumOf { it.amount }
        val totalExpense = expenseList.sumOf { it.amount }
        val netSavings = totalIncome - totalExpense

        val cardY = 108f
        val cardHeight = 68f
        val cardGap = 15f
        val cardWidth = (CONTENT_WIDTH - cardGap * 2f) / 3f

        drawKpiCard(
            canvas = writer.canvas,
            x = MARGIN_X,
            y = cardY,
            width = cardWidth,
            height = cardHeight,
            title = "TỔNG THU NHẬP",
            amount = TimeUtils.formatVnd(totalIncome),
            subtitle = "${incomeList.size} khoản thu",
            accentColor = Color.rgb(16, 185, 129)
        )

        drawKpiCard(
            canvas = writer.canvas,
            x = MARGIN_X + cardWidth + cardGap,
            y = cardY,
            width = cardWidth,
            height = cardHeight,
            title = "TỔNG CHI TIÊU",
            amount = TimeUtils.formatVnd(totalExpense),
            subtitle = "${expenseList.size} khoản chi",
            accentColor = Color.rgb(239, 68, 68)
        )

        val balanceColor = if (netSavings >= 0) Color.rgb(37, 99, 235) else Color.rgb(239, 68, 68)
        drawKpiCard(
            canvas = writer.canvas,
            x = MARGIN_X + (cardWidth + cardGap) * 2f,
            y = cardY,
            width = cardWidth,
            height = cardHeight,
            title = "SỐ DƯ RÒNG",
            amount = TimeUtils.formatVnd(netSavings),
            subtitle = "Tổng ${sortedTransactions.size} giao dịch",
            accentColor = balanceColor
        )

        writer.currentY = cardY + cardHeight + 22f

        var sectionIndex = 1

        val expenseByCategory = aggregateByCategory(
            transactions = expenseList,
            fallbackName = "Khác"
        )

        drawCategoryBreakdownSection(
            writer = writer,
            sectionTitle = "$sectionIndex. Phân bổ chi tiêu theo danh mục (${expenseByCategory.size} danh mục)",
            emptyMessage = "Chưa có khoản chi tiêu nào trong kỳ báo cáo này.",
            items = expenseByCategory,
            grandTotal = totalExpense,
            totalLabel = "Tổng chi tiêu",
            amountColor = Color.rgb(220, 38, 38)
        )
        sectionIndex++

        val incomeByCategory = aggregateByCategory(
            transactions = incomeList,
            fallbackName = "Thu nhập"
        )

        if (incomeByCategory.isNotEmpty()) {
            drawCategoryBreakdownSection(
                writer = writer,
                sectionTitle = "$sectionIndex. Phân bổ thu nhập theo danh mục (${incomeByCategory.size} danh mục)",
                emptyMessage = "",
                items = incomeByCategory,
                grandTotal = totalIncome,
                totalLabel = "Tổng thu nhập",
                amountColor = Color.rgb(5, 150, 105)
            )
            sectionIndex++
        }

        drawTransactionsSection(
            writer = writer,
            sectionTitle = "$sectionIndex. Chi tiết toàn bộ giao dịch (${sortedTransactions.size} khoản)",
            transactions = sortedTransactions,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netSavings = netSavings
        )

        writer.finishAllPages()

        val outputDir = context.cacheDir
        val outputFile = File(outputDir, fileName)
        return try {
            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }
            document.close()
            outputFile
        } catch (e: Exception) {
            e.printStackTrace()
            document.close()
            null
        }
    }

    fun aggregateByCategory(
        transactions: List<TransactionEntity>,
        fallbackName: String = "Khác"
    ): List<ReportFormatter.CategoryAggregate> =
        ReportFormatter.aggregateByCategory(transactions, fallbackName)

    fun needsPageBreak(
        currentY: Float,
        neededHeight: Float,
        contentBottom: Float = CONTENT_BOTTOM
    ): Boolean = ReportFormatter.needsPageBreak(currentY, neededHeight, contentBottom)

    private fun drawCategoryBreakdownSection(
        writer: MultiPagePdfWriter,
        sectionTitle: String,
        emptyMessage: String,
        items: List<ReportFormatter.CategoryAggregate>,
        grandTotal: Double,
        totalLabel: String,
        amountColor: Int
    ) {
        writer.ensureSpace(72f)
        drawSectionHeading(writer.canvas, sectionTitle, writer.currentY)
        writer.currentY += 18f

        if (items.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            writer.canvas.drawText(emptyMessage, MARGIN_X + 8f, writer.currentY + 12f, emptyPaint)
            writer.currentY += 28f
            return
        }

        drawCategoryTableHeader(writer.canvas, writer.currentY)
        writer.currentY += 24f

        val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
            textAlign = Paint.Align.CENTER
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = amountColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.8f
        }
        val zebraPaint = Paint().apply {
            color = Color.rgb(248, 250, 252)
        }

        items.forEachIndexed { index, item ->
            val rowHeight = 22f
            writer.ensureSpace(rowHeight) { newCanvas ->
                drawSectionHeading(newCanvas, "$sectionTitle (tiếp theo)", writer.currentY)
                writer.currentY += 18f
                drawCategoryTableHeader(newCanvas, writer.currentY)
                writer.currentY += 24f
            }

            val top = writer.currentY
            if (index % 2 == 1) {
                writer.canvas.drawRect(MARGIN_X, top, MARGIN_X + CONTENT_WIDTH, top + rowHeight, zebraPaint)
            }

            val percent = if (grandTotal > 0) (item.amount / grandTotal) * 100.0 else 0.0
            val baselineY = top + 14.5f

            val fittedName = ellipsizeText(item.name, rowTextPaint, 240f)
            writer.canvas.drawText(fittedName, MARGIN_X + 10f, baselineY, rowTextPaint)
            writer.canvas.drawText("${item.count}", MARGIN_X + 295f, baselineY, countPaint)
            val amountStr = TimeUtils.formatVnd(item.amount)
            rightPaint.textSize = fitTextSize(rightPaint, amountStr, 140f, 9.5f, 7f)
            writer.canvas.drawText(amountStr, MARGIN_X + 465f, baselineY, rightPaint)
            writer.canvas.drawText("${TimeUtils.formatOneDecimal(percent)}%", MARGIN_X + 525f, baselineY, pctPaint)

            writer.canvas.drawLine(MARGIN_X, top + rowHeight, MARGIN_X + CONTENT_WIDTH, top + rowHeight, dividerPaint)
            writer.currentY += rowHeight
        }

        writer.ensureSpace(26f) { newCanvas ->
            drawSectionHeading(newCanvas, "$sectionTitle (tiếp theo)", writer.currentY)
            writer.currentY += 18f
            drawCategoryTableHeader(newCanvas, writer.currentY)
            writer.currentY += 24f
        }
        val totalTop = writer.currentY
        val totalBg = Paint().apply { color = Color.rgb(241, 245, 249) }
        writer.canvas.drawRect(MARGIN_X, totalTop, MARGIN_X + CONTENT_WIDTH, totalTop + 24f, totalBg)

        val boldLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val totalCount = items.sumOf { it.count }
        writer.canvas.drawText(totalLabel, MARGIN_X + 10f, totalTop + 15.5f, boldLeft)
        writer.canvas.drawText("$totalCount", MARGIN_X + 295f, totalTop + 15.5f, countPaint.apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })
        val totalAmountStr = TimeUtils.formatVnd(grandTotal)
        rightPaint.textSize = fitTextSize(rightPaint, totalAmountStr, 140f, 9.5f, 7f)
        writer.canvas.drawText(totalAmountStr, MARGIN_X + 465f, totalTop + 15.5f, rightPaint)
        writer.canvas.drawText("100.0%", MARGIN_X + 525f, totalTop + 15.5f, pctPaint.apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        })

        writer.currentY += 38f
    }

    private fun drawCategoryTableHeader(canvas: Canvas, topY: Float) {
        val bgPaint = Paint().apply { color = Color.rgb(226, 232, 240) }
        canvas.drawRect(MARGIN_X, topY, MARGIN_X + CONTENT_WIDTH, topY + 22f, bgPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerCenter = Paint(headerPaint).apply { textAlign = Paint.Align.CENTER }
        val headerRight = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("Danh mục", MARGIN_X + 10f, topY + 14.5f, headerPaint)
        canvas.drawText("Số GD", MARGIN_X + 295f, topY + 14.5f, headerCenter)
        canvas.drawText("Số tiền", MARGIN_X + 465f, topY + 14.5f, headerRight)
        canvas.drawText("Tỷ lệ", MARGIN_X + 525f, topY + 14.5f, headerRight)
    }

    private fun drawTransactionsSection(
        writer: MultiPagePdfWriter,
        sectionTitle: String,
        transactions: List<TransactionEntity>,
        totalIncome: Double,
        totalExpense: Double,
        netSavings: Double
    ) {
        writer.ensureSpace(115f)
        drawSectionHeading(writer.canvas, sectionTitle, writer.currentY)
        writer.currentY += 18f

        if (transactions.isEmpty()) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            writer.canvas.drawText("Không có giao dịch nào trong khoảng thời gian đã chọn.", MARGIN_X + 8f, writer.currentY + 12f, emptyPaint)
            writer.currentY += 28f
            return
        }

        drawTransactionTableHeader(writer.canvas, writer.currentY)
        writer.currentY += 24f

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
        }
        val timeSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 7.5f
        }
        val categoryTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val noteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8.5f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val dividerPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.7f
        }
        val zebraPaint = Paint().apply {
            color = Color.rgb(248, 250, 252)
        }

        val colDateX = MARGIN_X + 8f
        val colCategoryX = MARGIN_X + 76f
        val colCategoryWidth = 104
        val colNoteX = MARGIN_X + 188f
        val colNoteWidth = 212
        val colAmountRightX = MARGIN_X + CONTENT_WIDTH - 8f

        transactions.forEachIndexed { index, item ->
            val catName = item.categoryName.ifBlank { "Khác" }
            val catLayout = StaticLayout.Builder
                .obtain(catName, 0, catName.length, categoryTextPaint, colCategoryWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1f, 1.05f)
                .setMaxLines(2)
                .build()

            val noteBody = buildString {
                val cleanNote = item.note.trim()
                if (cleanNote.isNotEmpty()) {
                    append(cleanNote)
                    append("\n")
                }
                append("Ví: ")
                append(item.wallet.ifBlank { "Tiền mặt" })
            }
            val noteLayout = StaticLayout.Builder
                .obtain(noteBody, 0, noteBody.length, noteTextPaint, colNoteWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1f, 1.08f)
                .setMaxLines(4)
                .build()

            val textBlockHeight = maxOf(22f, catLayout.height.toFloat(), noteLayout.height.toFloat())
            val rowHeight = textBlockHeight + 10f

            writer.ensureSpace(rowHeight) { newCanvas ->
                drawSectionHeading(newCanvas, "$sectionTitle (tiếp theo)", writer.currentY)
                writer.currentY += 18f
                drawTransactionTableHeader(newCanvas, writer.currentY)
                writer.currentY += 24f
            }

            val topY = writer.currentY
            val canvas = writer.canvas

            if (index % 2 == 1) {
                canvas.drawRect(MARGIN_X, topY, MARGIN_X + CONTENT_WIDTH, topY + rowHeight, zebraPaint)
            }

            val dateStr = TimeUtils.formatDate(item.date)
            val timeStr = TimeUtils.formatTime(item.date)
            canvas.drawText(dateStr, colDateX, topY + 13f, datePaint)
            canvas.drawText(timeStr, colDateX, topY + 23f, timeSubPaint)

            canvas.save()
            canvas.translate(colCategoryX, topY + 5f)
            catLayout.draw(canvas)
            canvas.restore()

            canvas.save()
            canvas.translate(colNoteX, topY + 5f)
            noteLayout.draw(canvas)
            canvas.restore()

            val prefix = if (item.type == TransactionType.INCOME) "+" else "-"
            val amountStr = prefix + TimeUtils.formatVnd(item.amount)
            amountPaint.color = if (item.type == TransactionType.INCOME) {
                Color.rgb(5, 150, 105)
            } else {
                Color.rgb(220, 38, 38)
            }
            amountPaint.textSize = fitTextSize(amountPaint, amountStr, 122f, 9.5f, 7f)
            canvas.drawText(amountStr, colAmountRightX, topY + 15f, amountPaint)

            canvas.drawLine(MARGIN_X, topY + rowHeight, MARGIN_X + CONTENT_WIDTH, topY + rowHeight, dividerPaint)
            writer.currentY += rowHeight
        }

        writer.currentY += 14f
        writer.ensureSpace(64f)
        val boxTop = writer.currentY
        val boxHeight = 56f

        val summaryBg = Paint().apply { color = Color.rgb(240, 253, 250) }
        val summaryBorder = Paint().apply {
            style = Paint.Style.STROKE
            color = Color.rgb(15, 118, 110)
            strokeWidth = 1f
        }
        writer.canvas.drawRoundRect(MARGIN_X, boxTop, MARGIN_X + CONTENT_WIDTH, boxTop + boxHeight, 8f, 8f, summaryBg)
        writer.canvas.drawRoundRect(MARGIN_X, boxTop, MARGIN_X + CONTENT_WIDTH, boxTop + boxHeight, 8f, 8f, summaryBorder)

        val summaryLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val summarySub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f
        }
        val summaryRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }

        writer.canvas.drawText("TỔNG KẾT KỲ BÁO CÁO (${transactions.size} giao dịch)", MARGIN_X + 14f, boxTop + 20f, summaryLabel)
        val incomeExpenseLine = "Thu: ${TimeUtils.formatVnd(totalIncome)}   |   Chi: ${TimeUtils.formatVnd(totalExpense)}"
        val summarySubLeft = Paint(summarySub).apply {
            textSize = fitTextSize(this, incomeExpenseLine, 340f, 8.5f, 6.5f)
        }
        writer.canvas.drawText(incomeExpenseLine, MARGIN_X + 14f, boxTop + 40f, summarySubLeft)

        summaryRight.color = if (netSavings >= 0) Color.rgb(5, 150, 105) else Color.rgb(220, 38, 38)
        writer.canvas.drawText("Số dư ròng", MARGIN_X + CONTENT_WIDTH - 14f, boxTop + 20f, summarySub.apply {
            textAlign = Paint.Align.RIGHT
        })
        val netSavingsText = TimeUtils.formatVnd(netSavings)
        summaryRight.textSize = fitTextSize(summaryRight, netSavingsText, 160f, 10f, 7.5f)
        writer.canvas.drawText(netSavingsText, MARGIN_X + CONTENT_WIDTH - 14f, boxTop + 40f, summaryRight)

        writer.currentY += boxHeight + 10f
    }

    private fun drawTransactionTableHeader(canvas: Canvas, topY: Float) {
        val bgPaint = Paint().apply { color = Color.rgb(226, 232, 240) }
        canvas.drawRect(MARGIN_X, topY, MARGIN_X + CONTENT_WIDTH, topY + 22f, bgPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerRight = Paint(headerPaint).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("Ngày", MARGIN_X + 8f, topY + 14.5f, headerPaint)
        canvas.drawText("Danh mục", MARGIN_X + 76f, topY + 14.5f, headerPaint)
        canvas.drawText("Ghi chú / Ví", MARGIN_X + 188f, topY + 14.5f, headerPaint)
        canvas.drawText("Số tiền", MARGIN_X + CONTENT_WIDTH - 8f, topY + 14.5f, headerRight)
    }

    private fun drawSectionHeading(canvas: Canvas, text: String, baselineY: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(ellipsizeText(text, paint, CONTENT_WIDTH), MARGIN_X, baselineY, paint)
    }

    private fun drawKpiCard(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        title: String,
        amount: String,
        subtitle: String,
        accentColor: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.WHITE
        canvas.drawRoundRect(x, y, x + width, y + height, 8f, 8f, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.rgb(226, 232, 240)
        paint.strokeWidth = 1f
        canvas.drawRoundRect(x, y, x + width, y + height, 8f, 8f, paint)

        paint.style = Paint.Style.FILL
        paint.color = accentColor
        canvas.drawRoundRect(x, y, x + 4f, y + height, 2f, 2f, paint)

        paint.color = Color.rgb(100, 116, 139)
        paint.textSize = 8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(title, x + 11f, y + 18f, paint)

        paint.color = accentColor
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = fitTextSize(paint, amount, width - 20f, 12.5f, 8f)
        canvas.drawText(amount, x + 11f, y + 40f, paint)

        paint.color = Color.rgb(100, 116, 139)
        paint.textSize = 7.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(subtitle, x + 11f, y + 56f, paint)
    }

    private fun fitTextSize(
        paint: Paint,
        text: String,
        maxWidth: Float,
        startSize: Float,
        minSize: Float
    ): Float {
        var size = startSize
        paint.textSize = size
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 0.5f
            paint.textSize = size
        }
        return size
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.isNotEmpty() && paint.measureText("$trimmed...") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return if (trimmed.isEmpty()) "..." else "$trimmed..."
    }

    private class MultiPagePdfWriter(
        private val document: PdfDocument,
        private val headerTitle: String,
        private val headerSubtitle: String
    ) {
        var pageNumber: Int = 0
            private set
        private var currentPage: PdfDocument.Page? = null
        lateinit var canvas: Canvas
            private set
        var currentY: Float = 0f

        fun startFirstPage() {
            pageNumber = 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.rgb(255, 255, 255)
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paint)

            paint.color = Color.rgb(15, 118, 110)
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, paint)

            paint.color = Color.WHITE
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = fitTextSize(paint, headerTitle, CONTENT_WIDTH, 19f, 13f)
            canvas.drawText(headerTitle, MARGIN_X, 42f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = fitTextSize(paint, headerSubtitle, CONTENT_WIDTH, 10.5f, 8f)
            canvas.drawText(headerSubtitle, MARGIN_X, 66f, paint)

            currentY = 108f
        }

        private fun startContinuationPage() {
            finishCurrentPage()
            pageNumber += 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(pageInfo)
            currentPage = page
            canvas = page.canvas

            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = Color.WHITE
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), paint)

            paint.color = Color.rgb(15, 118, 110)
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 44f, paint)

            paint.color = Color.WHITE
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 11f
            canvas.drawText(ellipsizeText(headerTitle, paint, 380f), MARGIN_X, 27f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = 9.5f
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Trang $pageNumber", PAGE_WIDTH - MARGIN_X, 27f, paint)

            currentY = CONTENT_TOP_CONTINUATION
        }

        fun ensureSpace(neededHeight: Float, onPageStarted: ((Canvas) -> Unit)? = null) {
            if (needsPageBreak(currentY, neededHeight)) {
                startContinuationPage()
                onPageStarted?.invoke(canvas)
            }
        }

        private fun finishCurrentPage() {
            val page = currentPage ?: return
            drawPageFooter(page.canvas, pageNumber)
            document.finishPage(page)
            currentPage = null
        }

        fun finishAllPages() {
            finishCurrentPage()
        }

        private fun drawPageFooter(targetCanvas: Canvas, pageNum: Int) {
            val linePaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                strokeWidth = 0.8f
            }
            targetCanvas.drawLine(MARGIN_X, FOOTER_LINE_Y, PAGE_WIDTH - MARGIN_X, FOOTER_LINE_Y, linePaint)

            val footerLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            targetCanvas.drawText(
                "Báo cáo được tạo tự động bởi Sổ Chi Tiêu • Bảo mật tài chính cá nhân",
                MARGIN_X,
                FOOTER_TEXT_Y,
                footerLeft
            )

            val footerRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            targetCanvas.drawText("Trang $pageNum", PAGE_WIDTH - MARGIN_X, FOOTER_TEXT_Y, footerRight)
        }
    }

    fun sharePdf(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Chia sẻ báo cáo PDF")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
