package com.example.util

import android.content.Context
import com.example.model.ApprovalStatus
import com.example.model.AttendanceRecord
import com.example.model.G7kaihLog
import com.example.model.LeaveRequest

object HistoryExportHelper {
    private const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    private const val MIME_PDF = "application/pdf"

    private fun periodTag(monthKey: String?, dateKey: String?): String = when {
        !dateKey.isNullOrBlank() -> dateKey
        !monthKey.isNullOrBlank() -> monthKey
        else -> TimeAndLocationUtils.currentMonthKey()
    }

    private fun periodSubtitle(monthKey: String?, dateKey: String?): String {
        val mLabel = TimeAndLocationUtils.formatMonthLabel(monthKey ?: TimeAndLocationUtils.currentMonthKey())
        return if (!dateKey.isNullOrBlank()) "Periode: $mLabel (Tanggal $dateKey)" else "Periode: $mLabel"
    }

    private fun finalizeDownload(
        context: Context,
        file: java.io.File,
        mimeType: String,
        chooserTitle: String,
        onFeedback: (String) -> Unit
    ) {
        val savedToDownloads = BarcodeAndPdfUtils.saveToDownloads(context, file, mimeType)
        BarcodeAndPdfUtils.shareFile(context, file, mimeType, chooserTitle)
        onFeedback(
            if (savedToDownloads) "Berhasil diunduh ke folder Download: ${file.name}"
            else "File siap dibagikan/disimpan: ${file.name}"
        )
    }

    fun exportAttendanceExcel(
        context: Context,
        records: List<AttendanceRecord>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val headers = listOf("Tanggal", "NISN", "Nama Siswa", "Kelas", "Datang", "Metode Datang", "Pulang", "Dzuhur", "Status")
        val rows = records.map {
            listOf(
                it.dateKey,
                it.studentNisn,
                it.studentName,
                it.className,
                it.checkInTime.ifBlank { "-" },
                it.checkInMethod.ifBlank { "-" },
                it.checkOutTime.ifBlank { "-" },
                it.dzuhurTime.ifBlank { "-" },
                it.status
            )
        }
        val file = SpreadsheetHelper.exportXlsx(context, "riwayat_presensi_$tag.xlsx", "Presensi", headers, rows)
        finalizeDownload(context, file, MIME_XLSX, "Unduh Riwayat Presensi (.xlsx)", onFeedback)
    }

    fun exportAttendancePdf(
        context: Context,
        records: List<AttendanceRecord>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val lines = records.map { rec ->
            "${rec.dateKey} | ${rec.studentNisn.take(12).padEnd(12)} | ${rec.studentName.take(22).padEnd(22)} | ${rec.className.take(5).padEnd(5)} | ${rec.checkInTime.ifBlank { "-" }.padEnd(5)} | ${rec.checkOutTime.ifBlank { "-" }.padEnd(5)} | ${rec.dzuhurTime.ifBlank { "-" }.padEnd(5)} | ${rec.status}"
        }
        val file = BarcodeAndPdfUtils.exportHistoryTablePdf(
            context = context,
            title = "Riwayat Kehadiran Siswa",
            subtitle = periodSubtitle(monthKey, dateKey),
            headerLine = "Tanggal    | NISN         | Nama Siswa             | Kelas | Dtg   | Plg   | Dzh   | Status",
            rowLines = lines,
            emptyMessage = "Tidak ada riwayat kehadiran pada periode ini.",
            fileName = "riwayat_presensi_$tag.pdf"
        )
        finalizeDownload(context, file, MIME_PDF, "Unduh Riwayat Presensi (.pdf)", onFeedback)
    }

    fun exportDzuhurExcel(
        context: Context,
        records: List<AttendanceRecord>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val headers = listOf("Tanggal", "NISN", "Nama Siswa", "Kelas", "Jam Dzuhur", "Dicatat Oleh", "G7KAIH")
        val rows = records.map {
            listOf(
                it.dateKey,
                it.studentNisn,
                it.studentName,
                it.className,
                it.dzuhurTime,
                it.dzuhurRecordedBy.ifBlank { "Wali Kelas" },
                "Tersinkron"
            )
        }
        val file = SpreadsheetHelper.exportXlsx(context, "riwayat_dzuhur_$tag.xlsx", "ShalatDzuhur", headers, rows)
        finalizeDownload(context, file, MIME_XLSX, "Unduh Riwayat Shalat Dzuhur (.xlsx)", onFeedback)
    }

    fun exportDzuhurPdf(
        context: Context,
        records: List<AttendanceRecord>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val lines = records.map { rec ->
            "${rec.dateKey} | ${rec.studentNisn.take(12).padEnd(12)} | ${rec.studentName.take(24).padEnd(24)} | ${rec.className.take(5).padEnd(5)} | ${rec.dzuhurTime.padEnd(5)} | ${rec.dzuhurRecordedBy.ifBlank { "Wali Kelas" }.take(20)}"
        }
        val file = BarcodeAndPdfUtils.exportHistoryTablePdf(
            context = context,
            title = "Riwayat Shalat Dzuhur Siswa",
            subtitle = periodSubtitle(monthKey, dateKey),
            headerLine = "Tanggal    | NISN         | Nama Siswa               | Kelas | Jam   | Dicatat Oleh",
            rowLines = lines,
            emptyMessage = "Tidak ada riwayat Shalat Dzuhur pada periode ini.",
            fileName = "riwayat_dzuhur_$tag.pdf"
        )
        finalizeDownload(context, file, MIME_PDF, "Unduh Riwayat Shalat Dzuhur (.pdf)", onFeedback)
    }

    fun exportLeavesExcel(
        context: Context,
        requests: List<LeaveRequest>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val headers = listOf("Tanggal", "NISN", "Nama Siswa", "Kelas", "Jenis", "Alasan", "Status", "Peninjau")
        val rows = requests.map {
            listOf(
                it.dateKey,
                it.studentNisn,
                it.studentName,
                it.className,
                it.type,
                it.reason,
                ApprovalStatus.fromRaw(it.status).label,
                it.reviewedBy.ifBlank { "-" }
            )
        }
        val file = SpreadsheetHelper.exportXlsx(context, "riwayat_izin_$tag.xlsx", "IzinSakit", headers, rows)
        finalizeDownload(context, file, MIME_XLSX, "Unduh Riwayat Izin/Sakit (.xlsx)", onFeedback)
    }

    fun exportLeavesPdf(
        context: Context,
        requests: List<LeaveRequest>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val lines = requests.map { req ->
            "${req.dateKey} | ${req.studentName.take(20).padEnd(20)} | ${req.className.take(5).padEnd(5)} | ${req.type.take(10).padEnd(10)} | ${ApprovalStatus.fromRaw(req.status).label.take(10).padEnd(10)} | ${req.reason.take(28)}"
        }
        val file = BarcodeAndPdfUtils.exportHistoryTablePdf(
            context = context,
            title = "Riwayat Izin & Sakit Siswa",
            subtitle = periodSubtitle(monthKey, dateKey),
            headerLine = "Tanggal    | Nama Siswa           | Kelas | Jenis      | Status     | Alasan",
            rowLines = lines,
            emptyMessage = "Tidak ada pengajuan izin/sakit pada periode ini.",
            fileName = "riwayat_izin_$tag.pdf"
        )
        finalizeDownload(context, file, MIME_PDF, "Unduh Riwayat Izin/Sakit (.pdf)", onFeedback)
    }

    fun exportG7kaihExcel(
        context: Context,
        logs: List<G7kaihLog>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val headers = listOf(
            "Tanggal", "Nama Siswa", "Kelas", "Agama",
            "Bangun Pagi", "Beribadah", "Olahraga", "Makan Sehat",
            "Gemar Belajar", "Bermasyarakat", "Tidur Cepat", "Skor"
        )
        val rows = logs.map { l ->
            listOf(
                l.dateKey,
                l.studentName,
                l.className,
                l.religion,
                if (l.bangunPagiDone) "Ya (${l.bangunPagiTime})" else "Belum",
                if (l.beribadahDone) "Ya" else "Belum",
                if (l.berolahragaDone) "Ya (${l.olahragaType.ifBlank { "-" }})" else "Belum",
                if (l.makanSehatDone) "Ya" else "Belum",
                if (l.gemarBelajarDone) "Ya" else "Belum",
                if (l.bermasyarakatDone) "Ya" else "Belum",
                if (l.tidurCepatDone) "Ya (${l.tidurCepatTime})" else "Belum",
                "${l.completedHabitsCount}/7"
            )
        }
        val file = SpreadsheetHelper.exportXlsx(context, "riwayat_g7kaih_$tag.xlsx", "G7KAIH", headers, rows)
        finalizeDownload(context, file, MIME_XLSX, "Unduh Riwayat G7KAIH (.xlsx)", onFeedback)
    }

    fun exportG7kaihPdf(
        context: Context,
        logs: List<G7kaihLog>,
        monthKey: String?,
        dateKey: String?,
        onFeedback: (String) -> Unit
    ) {
        val tag = periodTag(monthKey, dateKey)
        val lines = logs.map { l ->
            fun yn(b: Boolean) = if (b) "V" else "-"
            "${l.dateKey} | ${l.studentName.take(20).padEnd(20)} | ${l.className.take(5).padEnd(5)} | B:${yn(l.bangunPagiDone)} I:${yn(l.beribadahDone)} O:${yn(l.berolahragaDone)} M:${yn(l.makanSehatDone)} Bl:${yn(l.gemarBelajarDone)} Ms:${yn(l.bermasyarakatDone)} T:${yn(l.tidurCepatDone)} | ${l.completedHabitsCount}/7"
        }
        val file = BarcodeAndPdfUtils.exportHistoryTablePdf(
            context = context,
            title = "Riwayat G7KAIH Siswa",
            subtitle = periodSubtitle(monthKey, dateKey),
            headerLine = "Tanggal    | Nama Siswa           | Kelas | Bgn Ibd Olh Mkn Blj Msy Tdr    | Skor",
            rowLines = lines,
            emptyMessage = "Tidak ada catatan G7KAIH pada periode ini.",
            fileName = "riwayat_g7kaih_$tag.pdf"
        )
        finalizeDownload(context, file, MIME_PDF, "Unduh Riwayat G7KAIH (.pdf)", onFeedback)
    }
}
