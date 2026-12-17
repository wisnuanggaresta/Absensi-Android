package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.Account
import com.example.model.AttendanceRecord
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import java.io.File
import java.io.FileOutputStream

object BarcodeAndPdfUtils {
    fun generateCode128Bitmap(content: String, width: Int = 640, height: Int = 180): Bitmap {
        val safeContent = content.ifBlank { "0000000000" }
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val bitMatrix = MultiFormatWriter().encode(
            safeContent,
            BarcodeFormat.CODE_128,
            width,
            height,
            hints
        )
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bmp.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        return bmp
    }

    fun exportBarcodePng(context: Context, nisn: String, studentName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val cleanNisn = nisn.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val outFile = File(dir, "barcode_${cleanNisn}.png")
        val barcode = generateCode128Bitmap(nisn, 720, 200)
        val card = Bitmap.createBitmap(760, 310, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)
        canvas.drawColor(Color.WHITE)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4A5C")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 20f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(studentName.take(36), 380f, 38f, titlePaint)
        canvas.drawBitmap(barcode, 20f, 55f, null)
        canvas.drawText("NISN: $nisn", 380f, 286f, subPaint)
        barcode.recycle()

        FileOutputStream(outFile).use { fos ->
            card.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        card.recycle()
        return outFile
    }

    fun exportStudentCardsPdf(context: Context, students: List<Account>, fileName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)
        val doc = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val cardW = 480f
        val cardH = 290f
        val leftX = (pageWidth - cardW) / 2f

        val chunks = students.chunked(2)
        chunks.forEachIndexed { pageIndex, pair ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            pair.forEachIndexed { slot, student ->
                val topY = if (slot == 0) 60f else 420f
                drawStudentCard(canvas, student, leftX, topY, cardW, cardH)
            }
            doc.finishPage(page)
        }

        if (chunks.isEmpty()) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = doc.startPage(pageInfo)
            val paint = Paint().apply { textSize = 16f; color = Color.BLACK }
            page.canvas.drawText("Tidak ada data siswa untuk dicetak.", 60f, 100f, paint)
            doc.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    private fun drawStudentCard(
        canvas: Canvas,
        student: Account,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F9F8") }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4A5C")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B4A5C") }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F4B942") }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CDEEF7")
            textSize = 11f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A5D62")
            textSize = 11f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111C1F")
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val rect = RectF(left, top, left + width, top + height)
        canvas.drawRoundRect(rect, 16f, 16f, bgPaint)
        canvas.drawRoundRect(rect, 16f, 16f, borderPaint)

        // Header bar
        val headerRect = RectF(left, top, left + width, top + 64f)
        canvas.drawRect(headerRect, headerPaint)
        canvas.drawRect(RectF(left, top + 60f, left + width, top + 65f), accentPaint)
        canvas.drawText("KARTU PELAJAR DIGITAL", left + 20f, top + 28f, whiteBold)
        canvas.drawText("UPT SMPN 3 PONGGOK • KAB. BLITAR", left + 20f, top + 48f, whiteSub)

        // Student info
        canvas.drawText("NAMA LENGKAP", left + 20f, top + 92f, labelPaint)
        canvas.drawText(student.fullName.uppercase().take(34), left + 20f, top + 110f, valuePaint)

        canvas.drawText("NISN", left + 20f, top + 138f, labelPaint)
        canvas.drawText(student.nisnOrNip.ifBlank { "-" }, left + 20f, top + 156f, valuePaint)

        canvas.drawText("KELAS", left + 240f, top + 138f, labelPaint)
        canvas.drawText(student.className.ifBlank { "-" }, left + 240f, top + 156f, valuePaint)

        canvas.drawText("AGAMA", left + 350f, top + 138f, labelPaint)
        canvas.drawText(student.religion.ifBlank { "Islam" }, left + 350f, top + 156f, valuePaint)

        // Barcode
        val code = student.nisnOrNip.ifBlank { student.username }
        val barcodeBmp = generateCode128Bitmap(code, 380, 72)
        canvas.drawBitmap(barcodeBmp, left + (width - 380f) / 2f, top + 178f, null)
        barcodeBmp.recycle()

        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(code, left + width / 2f, top + 268f, codePaint)
    }

    fun exportAttendancePdf(
        context: Context,
        title: String,
        records: List<AttendanceRecord>,
        fileName: String
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)
        val doc = PdfDocument()

        val pageWidth = 595
        val pageHeight = 842
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4A5C")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
        }

        val rowsPerPage = 32
        val chunks = if (records.isEmpty()) listOf(emptyList()) else records.chunked(rowsPerPage)

        chunks.forEachIndexed { idx, chunk ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawText("UPT SMPN 3 PONGGOK - $title", 36f, 45f, headerPaint)
            canvas.drawText("Halaman ${idx + 1} dari ${chunks.size}", 36f, 64f, subPaint)
            canvas.drawText("Tanggal | Nama | Kelas | Datang | Pulang | Dzuhur | Status", 36f, 90f, subPaint)

            var y = 112f
            chunk.forEach { rec ->
                val line = "${rec.dateKey} | ${rec.studentName.take(18)} | ${rec.className} | ${rec.checkInTime.ifBlank { "-" }} | ${rec.checkOutTime.ifBlank { "-" }} | ${rec.dzuhurTime.ifBlank { "-" }} | ${rec.status}"
                canvas.drawText(line, 36f, y, rowPaint)
                y += 21f
            }
            if (chunk.isEmpty()) {
                canvas.drawText("Belum ada riwayat kehadiran.", 36f, y, rowPaint)
            }
            doc.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun exportHistoryTablePdf(
        context: Context,
        title: String,
        subtitle: String,
        headerLine: String,
        rowLines: List<String>,
        emptyMessage: String,
        fileName: String
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)
        val doc = PdfDocument()

        val pageWidth = 842 // A4 Landscape for clearer multi-column history tables
        val pageHeight = 595
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4A5C")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }
        val colHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B4A5C")
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.MONOSPACE
        }

        val rowsPerPage = 23
        val chunks = if (rowLines.isEmpty()) listOf(emptyList()) else rowLines.chunked(rowsPerPage)

        chunks.forEachIndexed { idx, chunk ->
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            canvas.drawText("UPT SMPN 3 PONGGOK - $title", 32f, 40f, headerPaint)
            canvas.drawText("$subtitle • Halaman ${idx + 1} dari ${chunks.size}", 32f, 58f, subPaint)
            canvas.drawText(headerLine, 32f, 84f, colHeaderPaint)
            canvas.drawLine(32f, 90f, pageWidth - 32f, 90f, subPaint)

            var y = 108f
            chunk.forEach { line ->
                canvas.drawText(line, 32f, y, rowPaint)
                y += 19f
            }
            if (chunk.isEmpty()) {
                canvas.drawText(emptyMessage, 32f, y, rowPaint)
            }
            doc.finishPage(page)
        }

        FileOutputStream(outFile).use { fos -> doc.writeTo(fos) }
        doc.close()
        return outFile
    }

    fun saveToDownloads(context: Context, sourceFile: File, mimeType: String): Boolean {
        return try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                    put(android.provider.MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/UPT_SMPN3_Ponggok")
                    put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dlDir = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)?.apply { mkdirs() }
                if (dlDir != null) {
                    sourceFile.copyTo(File(dlDir, sourceFile.name), overwrite = true)
                    true
                } else false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
