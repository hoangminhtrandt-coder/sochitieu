package com.example.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object InvoiceImageHelper {

    private const val INVOICE_FOLDER = "invoices"

    fun getInvoiceDirectory(context: Context): File {
        val dir = File(context.filesDir, INVOICE_FOLDER)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createTempPictureUri(context: Context): Pair<Uri, File> {
        val dir = getInvoiceDirectory(context)
        val timeStamp = TimeUtils.formatFileTimestamp()
        val tempFile = File(dir, "INV_CAM_${timeStamp}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return Pair(uri, tempFile)
    }

    fun copyImageToAppStorage(context: Context, sourceUri: Uri): String? {
        return try {
            val dir = getInvoiceDirectory(context)
            val timeStamp = TimeUtils.formatFileTimestamp()
            val targetFile = File(dir, "INV_PICK_${timeStamp}.jpg")

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            }
            targetFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun deleteImageFile(filePath: String?) {
        if (!filePath.isNullOrBlank()) {
            try {
                val file = File(filePath)
                if (file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
