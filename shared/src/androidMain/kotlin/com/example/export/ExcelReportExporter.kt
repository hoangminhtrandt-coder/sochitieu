package com.example.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.TransactionEntity
import com.example.util.TimeUtils
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

object ExcelReportExporter {

    fun exportToExcel(
        context: Context,
        periodTitle: String,
        transactions: List<TransactionEntity>
    ): File? {
        val fileName = "SoChiTieu_${TimeUtils.currentTimeMillis()}.csv"
        val outputFile = File(context.cacheDir, fileName)

        return try {
            val csvBody = ReportFormatter.buildCsvContent(
                periodTitle = periodTitle,
                transactions = transactions
            )
            FileOutputStream(outputFile).use { fos ->
                // Write UTF-8 BOM so Excel opens Vietnamese diacritics correctly
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                    writer.write(csvBody)
                    writer.flush()
                }
            }
            outputFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun shareExcel(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Chia sẻ file Excel / CSV")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
