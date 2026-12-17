package com.example.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Account
import com.example.model.ApprovalStatus
import com.example.model.AttendanceRecord
import com.example.model.CorrectionDocType
import com.example.model.G7kaihLog
import com.example.model.LeaveRequest
import com.example.model.MessageTargetType
import com.example.model.NameCorrection
import com.example.model.UserRole
import com.example.ui.components.AttachmentImagePreview
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthHistoryArchiveBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.StudentDeleteOption
import com.example.ui.components.StudentDeletePickerDialog
import com.example.util.HistoryExportHelper

@Composable
fun AdminHistoryTab(
    attendance: List<AttendanceRecord>,
    leaveRequests: List<LeaveRequest>,
    nameCorrections: List<NameCorrection>,
    accounts: List<Account>,
    reviewerName: String,
    selectedArchiveMonth: String?,
    selectedDateKey: String?,
    cachedMonths: List<String>,
    archiveLoading: Boolean,
    onSelectMonth: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onReviewLeave: (LeaveRequest, Boolean, String) -> Unit,
    onReviewNameCorrection: (NameCorrection, Boolean, String) -> Unit,
    onDeleteAttendanceRecord: (AttendanceRecord) -> Unit,
    onClearDzuhurRecord: (AttendanceRecord) -> Unit,
    onDeleteAttendanceByStudent: (studentAccountId: String, studentName: String) -> Unit,
    onClearAllAttendance: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var sectionIdx by remember { mutableIntStateOf(0) } // 0 = Kehadiran, 1 = Shalat Dzuhur, 2 = Izin/Sakit, 3 = Koreksi
    var selectedClass by remember { mutableStateOf("SEMUA") }
    var inspectingPhotoBase64 by remember { mutableStateOf<String?>(null) }

    var confirmDeleteAttendance by remember { mutableStateOf<AttendanceRecord?>(null) }
    var confirmClearDzuhur by remember { mutableStateOf<AttendanceRecord?>(null) }
    var showDeleteAttendancePerStudent by remember { mutableStateOf(false) }
    var confirmDeleteAllAttendance by remember { mutableStateOf(false) }

    val classes = remember(attendance) {
        listOf("SEMUA") + attendance.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filteredAttendance = remember(attendance, selectedClass, selectedDateKey) {
        attendance.filter {
            (selectedClass == "SEMUA" || it.className == selectedClass) &&
                (selectedDateKey == null || it.dateKey == selectedDateKey)
        }
    }
    val dzuhurRecords = remember(attendance, selectedClass, selectedDateKey) {
        attendance.filter {
            it.dzuhurTime.isNotBlank() &&
                (selectedClass == "SEMUA" || it.className == selectedClass) &&
                (selectedDateKey == null || it.dateKey == selectedDateKey)
        }
    }
    val filteredLeaves = remember(leaveRequests, selectedDateKey) {
        leaveRequests.filter { selectedDateKey == null || it.dateKey == selectedDateKey }
    }
    val attendanceStudentOptions = remember(attendance, accounts) {
        val grouped = attendance.groupBy { it.studentAccountId }
        val byId = LinkedHashMap<String, StudentDeleteOption>()
        grouped.forEach { (id, recs) ->
            val first = recs.first()
            byId[id] = StudentDeleteOption(
                accountId = id,
                studentName = first.studentName,
                className = first.className,
                nisn = first.studentNisn,
                recordCount = recs.size
            )
        }
        accounts.filter { it.userRole == UserRole.SISWA }.forEach { stu ->
            if (!byId.containsKey(stu.id)) {
                byId[stu.id] = StudentDeleteOption(
                    accountId = stu.id,
                    studentName = stu.fullName,
                    className = stu.className,
                    nisn = stu.nisnOrNip,
                    recordCount = 0
                )
            }
        }
        byId.values.sortedWith(
            compareByDescending<StudentDeleteOption> { it.recordCount > 0 }.thenBy { it.studentName }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = sectionIdx == 0,
                onClick = { sectionIdx = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 4),
                modifier = Modifier.testTag("history_tab_kehadiran")
            ) { Text("Hadir", maxLines = 1) }
            SegmentedButton(
                selected = sectionIdx == 1,
                onClick = { sectionIdx = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 4),
                modifier = Modifier.testTag("history_tab_dzuhur")
            ) { Text("Dzuhur", maxLines = 1) }
            SegmentedButton(
                selected = sectionIdx == 2,
                onClick = { sectionIdx = 2 },
                shape = SegmentedButtonDefaults.itemShape(2, 4),
                modifier = Modifier.testTag("history_tab_izin")
            ) { Text("Izin", maxLines = 1) }
            SegmentedButton(
                selected = sectionIdx == 3,
                onClick = { sectionIdx = 3 },
                shape = SegmentedButtonDefaults.itemShape(3, 4),
                modifier = Modifier.testTag("history_tab_koreksi")
            ) { Text("Koreksi", maxLines = 1) }
        }

        if (sectionIdx in 0..2) {
            MonthHistoryArchiveBar(
                selectedArchiveMonth = selectedArchiveMonth,
                selectedDateKey = selectedDateKey,
                cachedMonths = cachedMonths,
                isLoading = archiveLoading,
                onSelectMonth = onSelectMonth,
                onSelectDate = onSelectDate,
                onExportExcel = {
                    when (sectionIdx) {
                        0 -> HistoryExportHelper.exportAttendanceExcel(context, filteredAttendance, selectedArchiveMonth, selectedDateKey, onFeedback)
                        1 -> HistoryExportHelper.exportDzuhurExcel(context, dzuhurRecords, selectedArchiveMonth, selectedDateKey, onFeedback)
                        2 -> HistoryExportHelper.exportLeavesExcel(context, filteredLeaves, selectedArchiveMonth, selectedDateKey, onFeedback)
                    }
                },
                onExportPdf = {
                    when (sectionIdx) {
                        0 -> HistoryExportHelper.exportAttendancePdf(context, filteredAttendance, selectedArchiveMonth, selectedDateKey, onFeedback)
                        1 -> HistoryExportHelper.exportDzuhurPdf(context, dzuhurRecords, selectedArchiveMonth, selectedDateKey, onFeedback)
                        2 -> HistoryExportHelper.exportLeavesPdf(context, filteredLeaves, selectedArchiveMonth, selectedDateKey, onFeedback)
                    }
                }
            )
        }

        when (sectionIdx) {
            0 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDeleteAttendancePerStudent = true },
                        modifier = Modifier.weight(1f).testTag("delete_attendance_per_student_button")
                    ) {
                        Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Per Siswa", color = MaterialTheme.colorScheme.error, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { confirmDeleteAllAttendance = true },
                        modifier = Modifier.weight(1f).testTag("delete_all_attendance_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Semua", color = MaterialTheme.colorScheme.error, maxLines = 1)
                    }
                }
                if (classes.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(classes) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text(if (cls == "SEMUA") "Semua" else cls) }
                            )
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredAttendance.isEmpty()) {
                        item { EmptyStateCard("Belum Ada Riwayat Presensi", "Hasil scan wajah, barcode, dan mesin eksternal muncul di sini.") }
                    } else {
                        items(filteredAttendance, key = { it.id }) { rec ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${rec.studentName} (${rec.className})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusBadge(rec.status, rec.status)
                                        IconButton(
                                            onClick = { confirmDeleteAttendance = rec },
                                            modifier = Modifier.testTag("delete_attendance_${rec.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Hapus riwayat kehadiran ${rec.studentName}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Text("Tanggal: ${rec.dateKey} • NISN: ${rec.studentNisn}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Datang: ${rec.checkInTime.ifBlank { "-" }} (${rec.checkInMethod.ifBlank { "-" }}) • Pulang: ${rec.checkOutTime.ifBlank { "-" }} • Dzuhur: ${rec.dzuhurTime.ifBlank { "-" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDeleteAttendancePerStudent = true },
                        modifier = Modifier.weight(1f).testTag("delete_dzuhur_per_student_button")
                    ) {
                        Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Per Siswa", color = MaterialTheme.colorScheme.error, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { confirmDeleteAllAttendance = true },
                        modifier = Modifier.weight(1f).testTag("delete_all_dzuhur_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus Semua", color = MaterialTheme.colorScheme.error, maxLines = 1)
                    }
                }
                if (classes.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(classes) { cls ->
                            FilterChip(
                                selected = selectedClass == cls,
                                onClick = { selectedClass = cls },
                                label = { Text(if (cls == "SEMUA") "Semua" else cls) }
                            )
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (dzuhurRecords.isEmpty()) {
                        item {
                            EmptyStateCard(
                                "Belum Ada Riwayat Shalat Dzuhur",
                                "Hasil pemindaian wajah Shalat Dzuhur oleh Wali Kelas (Senin–Jumat) tampil di sini."
                            )
                        }
                    } else {
                        items(dzuhurRecords, key = { "dz_${it.id}" }) { rec ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${rec.studentName} (${rec.className})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusBadge("Dzuhur ${rec.dzuhurTime}", "SUCCESS")
                                        IconButton(
                                            onClick = { confirmClearDzuhur = rec },
                                            modifier = Modifier.testTag("delete_dzuhur_${rec.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "Hapus catatan Dzuhur ${rec.studentName}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Text("Tanggal: ${rec.dateKey} • NISN: ${rec.studentNisn}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Dicatat oleh: ${rec.dzuhurRecordedBy.ifBlank { "Wali Kelas" }} • Tersinkron ke G7KAIH",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (filteredLeaves.isEmpty()) {
                        item { EmptyStateCard("Belum Ada Pengajuan Izin/Sakit", "Pengajuan dari siswa akan muncul untuk disetujui.") }
                    } else {
                        items(filteredLeaves, key = { it.id }) { req ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("${req.studentName} (${req.className})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text("${req.type} • ${req.dateKey}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        StatusBadge(ApprovalStatus.fromRaw(req.status).label, req.status)
                                    }
                                    Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                                    if (req.attachmentBase64.isNotBlank()) {
                                        TextButton(onClick = { inspectingPhotoBase64 = req.attachmentBase64 }) {
                                            Text("Lihat Lampiran Foto")
                                        }
                                    }
                                    if (req.status == ApprovalStatus.PENDING.name) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onReviewLeave(req, false, "Ditolak oleh $reviewerName") },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Close, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Tolak")
                                            }
                                            Button(
                                                onClick = { onReviewLeave(req, true, "Disetujui oleh $reviewerName") },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Check, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Setujui")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (nameCorrections.isEmpty()) {
                        item { EmptyStateCard("Belum Ada Koreksi Nama", "Pengajuan perbaikan nama siswa (lampiran KK/Akte) muncul di sini.") }
                    } else {
                        items(nameCorrections, key = { it.id }) { corr ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Dari: ${corr.currentName}", style = MaterialTheme.typography.bodySmall)
                                            Text("Menjadi: ${corr.requestedName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("Dokumen: ${CorrectionDocType.fromRaw(corr.documentType).label}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        StatusBadge(ApprovalStatus.fromRaw(corr.status).label, corr.status)
                                    }
                                    if (corr.attachmentBase64.isNotBlank()) {
                                        TextButton(onClick = { inspectingPhotoBase64 = corr.attachmentBase64 }) {
                                            Text("Periksa Foto KK / Akte")
                                        }
                                    }
                                    if (corr.status == ApprovalStatus.PENDING.name) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onReviewNameCorrection(corr, false, "Dokumen kurang jelas") },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Tolak") }
                                            Button(
                                                onClick = { onReviewNameCorrection(corr, true, "Terverifikasi sesuai KK/Akte") },
                                                modifier = Modifier.weight(1f)
                                            ) { Text("Verifikasi & Ubah") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDeleteAttendance?.let { rec ->
        ConfirmDeleteDialog(
            title = "Hapus Riwayat Kehadiran?",
            message = "Hapus data presensi ${rec.studentName} (${rec.className}) tanggal ${rec.dateKey} dari perangkat dan server?",
            onConfirm = {
                confirmDeleteAttendance = null
                onDeleteAttendanceRecord(rec)
            },
            onDismiss = { confirmDeleteAttendance = null }
        )
    }

    confirmClearDzuhur?.let { rec ->
        ConfirmDeleteDialog(
            title = "Hapus Catatan Shalat Dzuhur?",
            message = if (rec.checkInTime.isNotBlank() || rec.checkOutTime.isNotBlank()) {
                "Hapus catatan Shalat Dzuhur ${rec.studentName} tanggal ${rec.dateKey}? Presensi datang/pulang pada tanggal tersebut tetap disimpan."
            } else {
                "Hapus catatan Shalat Dzuhur ${rec.studentName} tanggal ${rec.dateKey}?"
            },
            onConfirm = {
                confirmClearDzuhur = null
                onClearDzuhurRecord(rec)
            },
            onDismiss = { confirmClearDzuhur = null }
        )
    }

    if (showDeleteAttendancePerStudent) {
        StudentDeletePickerDialog(
            title = "Hapus Riwayat Kehadiran Per Siswa",
            subtitle = "Pilih siswa untuk menghapus seluruh riwayat presensinya (aktif & arsip cache).",
            options = attendanceStudentOptions,
            onConfirmDeleteStudent = { stu ->
                onDeleteAttendanceByStudent(stu.accountId, stu.studentName)
            },
            onDismiss = { showDeleteAttendancePerStudent = false }
        )
    }

    if (confirmDeleteAllAttendance) {
        ConfirmDeleteDialog(
            title = "Hapus Semua Riwayat Kehadiran?",
            message = "Semua riwayat presensi siswa di perangkat, arsip cache, dan server Firestore akan dihapus permanen.",
            confirmLabel = "Hapus Semua",
            onConfirm = {
                confirmDeleteAllAttendance = false
                onClearAllAttendance()
            },
            onDismiss = { confirmDeleteAllAttendance = false }
        )
    }

    inspectingPhotoBase64?.let { photoSource ->
        AlertDialog(
            onDismissRequest = { inspectingPhotoBase64 = null },
            title = { Text("Lampiran Dokumen") },
            text = {
                AttachmentImagePreview(
                    source = photoSource,
                    contentDescription = "Foto Lampiran",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentScale = ContentScale.Fit
                )
            },
            confirmButton = {
                TextButton(onClick = { inspectingPhotoBase64 = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
fun AdminG7kaihTab(
    g7kaihLogs: List<G7kaihLog>,
    accounts: List<Account>,
    selectedArchiveMonth: String?,
    selectedDateKey: String?,
    cachedMonths: List<String>,
    archiveLoading: Boolean,
    onSelectMonth: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onSendReminder: (title: String, body: String, targetType: MessageTargetType, targetClass: String, targetStudentId: String) -> Unit,
    onDeleteG7kaihLog: (G7kaihLog) -> Unit,
    onDeleteG7kaihByStudent: (studentAccountId: String, studentName: String) -> Unit,
    onClearAllG7kaih: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var showSendDialog by remember { mutableStateOf(false) }
    var inspectingG7Photo by remember { mutableStateOf<String?>(null) }
    var confirmDeleteLog by remember { mutableStateOf<G7kaihLog?>(null) }
    var showDeleteG7PerStudent by remember { mutableStateOf(false) }
    var confirmDeleteAllG7 by remember { mutableStateOf(false) }

    val students = remember(accounts) { accounts.filter { it.userRole == UserRole.SISWA } }
    val filteredLogs = remember(g7kaihLogs, selectedDateKey) {
        g7kaihLogs.filter { selectedDateKey == null || it.dateKey == selectedDateKey }
    }
    val g7StudentOptions = remember(g7kaihLogs, students) {
        val grouped = g7kaihLogs.groupBy { it.studentAccountId }
        val byId = LinkedHashMap<String, StudentDeleteOption>()
        grouped.forEach { (id, logs) ->
            val first = logs.first()
            val matchedAcc = students.firstOrNull { it.id == id }
            byId[id] = StudentDeleteOption(
                accountId = id,
                studentName = first.studentName,
                className = first.className,
                nisn = matchedAcc?.nisnOrNip.orEmpty(),
                recordCount = logs.size
            )
        }
        students.forEach { stu ->
            if (!byId.containsKey(stu.id)) {
                byId[stu.id] = StudentDeleteOption(
                    accountId = stu.id,
                    studentName = stu.fullName,
                    className = stu.className,
                    nisn = stu.nisnOrNip,
                    recordCount = 0
                )
            }
        }
        byId.values.sortedWith(
            compareByDescending<StudentDeleteOption> { it.recordCount > 0 }.thenBy { it.studentName }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = { showSendDialog = true },
                modifier = Modifier.fillMaxWidth().testTag("send_g7kaih_reminder_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Kirim Pesan Pengingat G7KAIH")
            }
        }

        item {
            MonthHistoryArchiveBar(
                selectedArchiveMonth = selectedArchiveMonth,
                selectedDateKey = selectedDateKey,
                cachedMonths = cachedMonths,
                isLoading = archiveLoading,
                onSelectMonth = onSelectMonth,
                onSelectDate = onSelectDate,
                onExportExcel = {
                    HistoryExportHelper.exportG7kaihExcel(context, filteredLogs, selectedArchiveMonth, selectedDateKey, onFeedback)
                },
                onExportPdf = {
                    HistoryExportHelper.exportG7kaihPdf(context, filteredLogs, selectedArchiveMonth, selectedDateKey, onFeedback)
                },
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showDeleteG7PerStudent = true },
                    modifier = Modifier.weight(1f).testTag("delete_g7kaih_per_student_button")
                ) {
                    Icon(Icons.Filled.PersonRemove, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Hapus Per Siswa", color = MaterialTheme.colorScheme.error, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { confirmDeleteAllG7 = true },
                    modifier = Modifier.weight(1f).testTag("delete_all_g7kaih_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(6.dp))
                    Text("Hapus Semua", color = MaterialTheme.colorScheme.error, maxLines = 1)
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum Ada Catatan G7KAIH",
                    subtitle = "Log 7 Kebiasaan Anak Indonesia Hebat siswa akan tampil di sini."
                )
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${log.studentName} (${log.className})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusBadge("${log.completedHabitsCount}/7 Kebiasaan", if (log.completedHabitsCount >= 5) "SUCCESS" else "INFO")
                            IconButton(
                                onClick = { confirmDeleteLog = log },
                                modifier = Modifier.testTag("delete_g7kaih_${log.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Hapus catatan G7KAIH ${log.studentName}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Text("Tanggal: ${log.dateKey} • Agama: ${log.religion}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            buildString {
                                if (log.bangunPagiDone) append("✓ Bangun (${log.bangunPagiTime}) ")
                                if (log.beribadahDone) append("✓ Ibadah ")
                                if (log.berolahragaDone) append("✓ Olahraga ")
                                if (log.makanSehatDone) append("✓ Makan Sehat ")
                                if (log.gemarBelajarDone) append("✓ Belajar ")
                                if (log.bermasyarakatDone) append("✓ Bermasyarakat ")
                                if (log.tidurCepatDone) append("✓ Tidur (${log.tidurCepatTime})")
                            }.ifBlank { "Belum ada kebiasaan dicentang." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (log.masyarakatPhotoBase64.isNotBlank()) {
                            TextButton(onClick = { inspectingG7Photo = log.masyarakatPhotoBase64 }) {
                                Text("Lihat Foto Bermasyarakat")
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDeleteLog?.let { log ->
        ConfirmDeleteDialog(
            title = "Hapus Catatan G7KAIH?",
            message = "Hapus catatan G7KAIH ${log.studentName} (${log.className}) tanggal ${log.dateKey} dari perangkat dan server?",
            onConfirm = {
                confirmDeleteLog = null
                onDeleteG7kaihLog(log)
            },
            onDismiss = { confirmDeleteLog = null }
        )
    }

    if (showDeleteG7PerStudent) {
        StudentDeletePickerDialog(
            title = "Hapus G7KAIH Per Siswa",
            subtitle = "Pilih siswa untuk menghapus seluruh catatan G7KAIH miliknya (aktif & arsip cache).",
            options = g7StudentOptions,
            onConfirmDeleteStudent = { stu ->
                onDeleteG7kaihByStudent(stu.accountId, stu.studentName)
            },
            onDismiss = { showDeleteG7PerStudent = false }
        )
    }

    if (confirmDeleteAllG7) {
        ConfirmDeleteDialog(
            title = "Hapus Semua Catatan G7KAIH?",
            message = "Semua catatan G7KAIH siswa di perangkat, arsip cache, dan server Firestore akan dihapus permanen.",
            confirmLabel = "Hapus Semua",
            onConfirm = {
                confirmDeleteAllG7 = false
                onClearAllG7kaih()
            },
            onDismiss = { confirmDeleteAllG7 = false }
        )
    }

    inspectingG7Photo?.let { photoSource ->
        AlertDialog(
            onDismissRequest = { inspectingG7Photo = null },
            title = { Text("Foto Kegiatan Bermasyarakat") },
            text = {
                AttachmentImagePreview(
                    source = photoSource,
                    contentDescription = "Foto Bermasyarakat G7KAIH",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentScale = ContentScale.Fit
                )
            },
            confirmButton = {
                TextButton(onClick = { inspectingG7Photo = null }) { Text("Tutup") }
            }
        )
    }

    if (showSendDialog) {
        SendReminderDialog(
            students = students,
            onDismiss = { showSendDialog = false },
            onSend = { title, body, target, cls, stuId ->
                onSendReminder(title, body, target, cls, stuId)
                showSendDialog = false
            }
        )
    }
}

@Composable
fun SendReminderDialog(
    students: List<Account>,
    fixedClassFilter: String? = null,
    onDismiss: () -> Unit,
    onSend: (title: String, body: String, targetType: MessageTargetType, targetClass: String, targetStudentId: String) -> Unit
) {
    var title by remember { mutableStateOf("Pengingat G7KAIH Harian") }
    var body by remember { mutableStateOf("Jangan lupa mengisi 7 Kebiasaan Anak Indonesia Hebat hari ini ya!") }
    var targetType by remember {
        mutableStateOf(if (fixedClassFilter != null) MessageTargetType.CLASS else MessageTargetType.ALL)
    }
    var targetClass by remember { mutableStateOf(fixedClassFilter ?: "") }
    var selectedStudent by remember { mutableStateOf<Account?>(null) }

    val availableClasses = remember(students) {
        students.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kirim Pesan Pengingat G7KAIH") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul Pesan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Isi Pengingat") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Tujuan:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val allowedTargets = if (fixedClassFilter != null) {
                        listOf(MessageTargetType.CLASS, MessageTargetType.STUDENT)
                    } else {
                        MessageTargetType.entries
                    }
                    items(allowedTargets) { t ->
                        FilterChip(
                            selected = targetType == t,
                            onClick = { targetType = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                if (targetType == MessageTargetType.CLASS) {
                    if (fixedClassFilter != null) {
                        Text("Kelas tujuan: $fixedClassFilter", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(availableClasses) { cls ->
                                FilterChip(
                                    selected = targetClass == cls,
                                    onClick = { targetClass = cls },
                                    label = { Text(cls) }
                                )
                            }
                        }
                    }
                } else if (targetType == MessageTargetType.STUDENT) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(students.take(30)) { stu ->
                            FilterChip(
                                selected = selectedStudent?.id == stu.id,
                                onClick = { selectedStudent = stu },
                                label = { Text("${stu.fullName} (${stu.className})") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSend(
                        title.trim(),
                        body.trim(),
                        targetType,
                        if (targetType == MessageTargetType.CLASS) targetClass else "",
                        if (targetType == MessageTargetType.STUDENT) selectedStudent?.id.orEmpty() else ""
                    )
                },
                enabled = title.isNotBlank() && body.isNotBlank()
            ) { Text("Kirim") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
