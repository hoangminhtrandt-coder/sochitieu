package com.example.export

import com.example.data.model.TransactionEntity
import com.example.data.model.TransactionType
import com.example.util.TimeUtils

object ReportFormatter {

    data class CategoryAggregate(
        val name: String,
        val count: Int,
        val amount: Double
    )

    const val CONTENT_BOTTOM = 790f

    fun aggregateByCategory(
        transactions: List<TransactionEntity>,
        fallbackName: String = "Khác"
    ): List<CategoryAggregate> {
        return transactions
            .groupBy { it.categoryName.ifBlank { fallbackName } }
            .map { (name, items) ->
                CategoryAggregate(
                    name = name,
                    count = items.size,
                    amount = items.sumOf { it.amount }
                )
            }
            .sortedByDescending { it.amount }
    }

    fun needsPageBreak(
        currentY: Float,
        neededHeight: Float,
        contentBottom: Float = CONTENT_BOTTOM
    ): Boolean = currentY + neededHeight > contentBottom

    fun buildCustomRangeMetadata(startDate: Long, endDate: Long): Pair<String, String> {
        val endStr = TimeUtils.formatDate(endDate)
        val cleanEnd = endStr.replace("/", "")
        return if (startDate <= 0L) {
            Pair(
                "Toàn bộ giao dịch đến ngày $endStr",
                "BaoCao_ToanBo_den_${cleanEnd}.pdf"
            )
        } else {
            val startStr = TimeUtils.formatDate(startDate)
            val cleanStart = startStr.replace("/", "")
            Pair(
                "Từ ngày $startStr đến ngày $endStr",
                "BaoCao_${cleanStart}_den_${cleanEnd}.pdf"
            )
        }
    }

    fun buildCsvContent(
        periodTitle: String,
        transactions: List<TransactionEntity>,
        exportedAt: String = TimeUtils.formatDateTime(TimeUtils.currentTimeMillis())
    ): String {
        val sb = StringBuilder()
        sb.append("\"BÁO CÁO THU CHI CÁ NHÂN\"\n")
        sb.append("\"Kỳ báo cáo: \",\"${escapeCsv(periodTitle)}\"\n")
        sb.append("\"Ngày xuất: \",\"$exportedAt\"\n\n")

        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val net = totalIncome - totalExpense

        sb.append("\"TỔNG HỢP\"\n")
        sb.append("\"Tổng Thu Nhập: \",\"${TimeUtils.formatZeroDecimal(totalIncome)}\",\"${TimeUtils.formatVnd(totalIncome)}\"\n")
        sb.append("\"Tổng Chi Tiêu: \",\"${TimeUtils.formatZeroDecimal(totalExpense)}\",\"${TimeUtils.formatVnd(totalExpense)}\"\n")
        sb.append("\"Số Dư Ròng: \",\"${TimeUtils.formatZeroDecimal(net)}\",\"${TimeUtils.formatVnd(net)}\"\n\n")

        sb.append("\"STT\",\"Ngày\",\"Giờ\",\"Loại\",\"Danh mục\",\"Số tiền (VNĐ)\",\"Tài khoản / Ví\",\"Ghi chú\"\n")

        transactions.forEachIndexed { index, item ->
            val dateStr = TimeUtils.formatDate(item.date)
            val timeStr = TimeUtils.formatTime(item.date)
            val typeStr = if (item.type == TransactionType.INCOME) "Thu nhập" else "Chi tiêu"
            val catEscaped = escapeCsv(item.categoryName)
            val noteEscaped = escapeCsv(item.note)
            val walletEscaped = escapeCsv(item.wallet)

            sb.append(
                "\"${index + 1}\",\"$dateStr\",\"$timeStr\",\"$typeStr\",\"$catEscaped\",\"${TimeUtils.formatZeroDecimal(item.amount)}\",\"$walletEscaped\",\"$noteEscaped\"\n"
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String = value.replace("\"", "\"\"")
}
