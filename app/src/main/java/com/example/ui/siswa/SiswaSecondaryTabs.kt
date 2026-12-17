package com.example.ui.siswa

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.model.Account
import com.example.model.ApprovalStatus
import com.example.model.AttendanceRecord
import com.example.model.CorrectionDocType
import com.example.model.LeaveRequest
import com.example.model.LeaveType
import com.example.model.LibraryBook
import com.example.model.LibraryLoan
import com.example.model.LoanStatus
import com.example.model.NameCorrection
import com.example.model.SchoolMessage
import com.example.security.onGoogleSignInClicked
import com.example.ui.admin.ChangeOwnCredentialsDialog
import com.example.ui.components.AttachmentImagePreview
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthHistoryArchiveBar
import com.example.ui.components.StatusBadge
import com.example.ui.components.StudentCardDialog
import com.example.util.BarcodeAndPdfUtils
import com.example.util.HistoryExportHelper
import com.example.util.ImageCompressionUtils
import com.example.util.TimeAndLocationUtils
import kotlinx.coroutines.launch

@Composable
fun SiswaAttendanceTab(
    student: Account,
    records: List<AttendanceRecord>,
    selectedArchiveMonth: String?,
    selectedDateKey: String?,
    cachedMonths: List<String>,
    archiveLoading: Boolean,
    onSelectMonth: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val filteredRecords = remember(records, selectedDateKey) {
        records.filter { selectedDateKey == null || it.dateKey == selectedDateKey }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MonthHistoryArchiveBar(
                selectedArchiveMonth = selectedArchiveMonth,
                selectedDateKey = selectedDateKey,
                cachedMonths = cachedMonths,
                isLoading = archiveLoading,
                onSelectMonth = onSelectMonth,
                onSelectDate = onSelectDate,
                onExportExcel = {
                    HistoryExportHelper.exportAttendanceExcel(
                        context = context,
                        records = filteredRecords,
                        monthKey = selectedArchiveMonth,
                        dateKey = selectedDateKey,
                        onFeedback = onFeedback
                    )
                },
                onExportPdf = {
                    HistoryExportHelper.exportAttendancePdf(
                        context = context,
                        records = filteredRecords,
                        monthKey = selectedArchiveMonth,
                        dateKey = selectedDateKey,
                        onFeedback = onFeedback
                    )
                },
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    "Belum Ada Riwayat Kehadiran",
                    "Presensi datang, pulang, dan Shalat Dzuhur Anda akan tercatat di sini."
                )
            }
        } else {
            items(filteredRecords, key = { it.id }) { rec ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(rec.dateKey, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadge(rec.status, rec.status)
                        }
                        Text(
                            "Datang: ${rec.checkInTime.ifBlank { "-" }} • Pulang: ${rec.checkOutTime.ifBlank { "-" }} • Dzuhur: ${rec.dzuhurTime.ifBlank { "-" }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SiswaLeaveTab(
    leaveRequests: List<LeaveRequest>,
    selectedArchiveMonth: String?,
    selectedDateKey: String?,
    cachedMonths: List<String>,
    archiveLoading: Boolean,
    onSelectMonth: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onUploadPhoto: suspend (String) -> Pair<String, Boolean>,
    onSubmitLeave: (LeaveType, String, String, String) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showForm by remember { mutableStateOf(false) }

    var leaveType by remember { mutableStateOf(LeaveType.IZIN) }
    var dateKey by remember { mutableStateOf(TimeAndLocationUtils.todayDateKey()) }
    var reason by remember { mutableStateOf("") }
    var photoB64 by remember { mutableStateOf("") }

    val filteredLeaves = remember(leaveRequests, selectedDateKey) {
        leaveRequests.filter { selectedDateKey == null || it.dateKey == selectedDateKey }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            ImageCompressionUtils.compressUriToBase64(context, uri)
                .onSuccess { b64 ->
                    val (finalRef, uploadedToDrive) = onUploadPhoto(b64)
                    photoB64 = finalRef
                    onFeedback(
                        if (uploadedToDrive) "Foto surat lampiran tersimpan di Google Drive ✓"
                        else "Foto surat lampiran dikompresi <= 100 KB."
                    )
                }
                .onFailure { onFeedback(it.message ?: "Gagal membaca foto.") }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = { showForm = true },
                modifier = Modifier.fillMaxWidth().testTag("open_leave_form_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Ajukan Izin / Sakit / Dispensasi")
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
                    HistoryExportHelper.exportLeavesExcel(
                        context = context,
                        requests = filteredLeaves,
                        monthKey = selectedArchiveMonth,
                        dateKey = selectedDateKey,
                        onFeedback = onFeedback
                    )
                },
                onExportPdf = {
                    HistoryExportHelper.exportLeavesPdf(
                        context = context,
                        requests = filteredLeaves,
                        monthKey = selectedArchiveMonth,
                        dateKey = selectedDateKey,
                        onFeedback = onFeedback
                    )
                },
                modifier = Modifier.padding(horizontal = 0.dp)
            )
        }

        if (filteredLeaves.isEmpty()) {
            item {
                EmptyStateCard(
                    "Belum Ada Pengajuan Izin",
                    "Tekan tombol di atas bila Anda berhalangan hadir atau mengajukan dispensasi."
                )
            }
        } else {
            items(filteredLeaves, key = { it.id }) { req ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${req.type} • ${req.dateKey}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadge(ApprovalStatus.fromRaw(req.status).label, req.status)
                        }
                        Text(req.reason, style = MaterialTheme.typography.bodyMedium)
                        if (req.reviewedBy.isNotBlank()) {
                            Text("Ditinjau oleh ${req.reviewedBy}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text("Pengajuan Izin / Sakit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LeaveType.entries) { t ->
                            FilterChip(selected = leaveType == t, onClick = { leaveType = t }, label = { Text(t.label) })
                        }
                    }
                    OutlinedTextField(value = dateKey, onValueChange = { dateKey = it }, label = { Text("Tanggal (yyyy-MM-dd)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Alasan Lengkap") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (photoB64.isBlank()) "Lampirkan Foto Surat (<=100 KB)" else "Foto Terlampir ✓")
                    }
                    if (photoB64.isNotBlank()) {
                        AttachmentImagePreview(
                            source = photoB64,
                            contentDescription = "Lampiran Surat Izin",
                            modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitLeave(leaveType, dateKey.trim(), reason.trim(), photoB64)
                        reason = ""
                        photoB64 = ""
                        showForm = false
                    },
                    enabled = reason.isNotBlank()
                ) { Text("Kirim") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun SiswaLibraryTab(
    books: List<LibraryBook>,
    ownLoans: List<LibraryLoan>,
    onRequestLoan: (LibraryBook) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filteredBooks = remember(books, search) {
        books.filter {
            search.isBlank() ||
                it.title.contains(search, ignoreCase = true) ||
                it.bookCode.contains(search, ignoreCase = true) ||
                it.publisher.contains(search, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (ownLoans.isNotEmpty()) {
            item {
                Text("Status Peminjaman Saya", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(ownLoans, key = { it.id }) { loan ->
                val st = LoanStatus.fromRaw(loan.status)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loan.bookTitle, style = MaterialTheme.typography.titleSmall)
                            Text("Pinjam: ${loan.borrowDateKey} • Tempo: ${loan.dueDateKey}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusBadge(st.label, st.name)
                    }
                }
            }
        }

        item {
            Text("Katalog Buku Perpustakaan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Cari judul atau kode buku...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredBooks.isEmpty()) {
            item {
                EmptyStateCard("Katalog Buku Belum Tersedia", "Petugas perpustakaan belum menambahkan buku.")
            }
        } else {
            items(filteredBooks, key = { it.id }) { book ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(book.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${book.bookCode} • ${book.publisher}", style = MaterialTheme.typography.bodySmall)
                            Text("Tersedia: ${book.availableStock}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Button(
                            onClick = { onRequestLoan(book) },
                            enabled = book.availableStock > 0
                        ) { Text("Pinjam") }
                    }
                }
            }
        }
    }
}

@Composable
fun SiswaMessagesTab(
    studentId: String,
    messages: List<SchoolMessage>,
    onMarkRead: (SchoolMessage) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (messages.isEmpty()) {
            item {
                EmptyStateCard("Kotak Pesan Kosong", "Pesan pengingat G7KAIH dari Wali Kelas, Guru BK, atau Admin tampil di sini.")
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                val isRead = msg.readByAccountIds.contains(studentId)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(msg.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            StatusBadge(if (isRead) "Dibaca" else "Baru", if (isRead) "INFO" else "WARNING")
                        }
                        Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${msg.senderName} (${msg.senderRole})", style = MaterialTheme.typography.labelSmall)
                            if (!isRead) {
                                TextButton(onClick = { onMarkRead(msg) }) { Text("Tandai Dibaca") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SiswaProfileTab(
    student: Account,
    isGoogleLinked: Boolean,
    ownNameCorrections: List<NameCorrection>,
    onUpdateCredentials: (String, String) -> Unit,
    onGoogleLinked: (String, String) -> Unit,
    onUploadCorrectionPhoto: suspend (String) -> Pair<String, Boolean>,
    onSubmitNameCorrection: (String, CorrectionDocType, String, String) -> Unit,
    onLogout: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var showCardDialog by remember { mutableStateOf(false) }
    var showCredentialDialog by remember { mutableStateOf(false) }
    var showCorrectionDialog by remember { mutableStateOf(false) }

    val nisnCode = student.nisnOrNip.ifBlank { student.username }
    val barcodeBmp: Bitmap = remember(nisnCode) {
        BarcodeAndPdfUtils.generateCode128Bitmap(nisnCode, 560, 120)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(student.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("NISN: $nisnCode • Kelas ${student.className.ifBlank { "-" }} • Agama ${student.religion}", style = MaterialTheme.typography.bodySmall)
                    Text("${student.email} • @${student.username}", style = MaterialTheme.typography.bodySmall)
                    Image(
                        bitmap = barcodeBmp.asImageBitmap(),
                        contentDescription = "Kode Balok NISN $nisnCode",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(4.dp),
                        contentScale = ContentScale.FillBounds
                    )
                    Button(
                        onClick = { showCardDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("open_student_card_dialog")
                    ) {
                        Icon(Icons.Filled.Badge, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Kartu Pelajar Digital & Unduh PNG/PDF")
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Koreksi Nama (Lampiran KK / Akte)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(
                        onClick = { showCorrectionDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("open_name_correction_dialog")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Ajukan Koreksi Nama")
                    }
                    ownNameCorrections.forEach { corr ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("-> ${corr.requestedName} (${corr.documentType})", style = MaterialTheme.typography.bodySmall)
                            StatusBadge(ApprovalStatus.fromRaw(corr.status).label, corr.status)
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showCredentialDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Ubah Username & Kata Sandi") }

                    if (!isGoogleLinked) {
                        OutlinedButton(
                            onClick = {
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onAuthSuccess = onGoogleLinked,
                                    onAuthError = onFeedback
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Hubungkan Akun Google")
                        }
                    }

                    Button(
                        onClick = onLogout,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("siswa_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Keluar")
                    }
                }
            }
        }
    }

    if (showCardDialog) {
        StudentCardDialog(
            student = student,
            onDismiss = { showCardDialog = false },
            onFeedback = onFeedback
        )
    }

    if (showCredentialDialog) {
        ChangeOwnCredentialsDialog(
            currentUsername = student.username,
            onDismiss = { showCredentialDialog = false },
            onSave = { u, p ->
                onUpdateCredentials(u, p)
                showCredentialDialog = false
            }
        )
    }

    if (showCorrectionDialog) {
        var newName by remember { mutableStateOf(student.fullName) }
        var docType by remember { mutableStateOf(CorrectionDocType.KK) }
        var reason by remember { mutableStateOf("") }
        var docPhotoB64 by remember { mutableStateOf("") }

        val docPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                ImageCompressionUtils.compressUriToBase64(context, uri)
                    .onSuccess { b64 ->
                        val (finalRef, uploadedToDrive) = onUploadCorrectionPhoto(b64)
                        docPhotoB64 = finalRef
                        onFeedback(
                            if (uploadedToDrive) "Foto dokumen KK/Akte tersimpan di Google Drive ✓"
                            else "Foto dokumen KK/Akte dikompresi <= 100 KB."
                        )
                    }
                    .onFailure { onFeedback(it.message ?: "Gagal membaca foto.") }
            }
        }

        AlertDialog(
            onDismissRequest = { showCorrectionDialog = false },
            title = { Text("Pengajuan Koreksi Nama") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Nama Sesuai KK / Akte") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CorrectionDocType.entries.forEach { t ->
                            FilterChip(selected = docType == t, onClick = { docType = t }, label = { Text(t.name) })
                        }
                    }
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Catatan") }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(
                        onClick = { docPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (docPhotoB64.isBlank()) "Unggah Foto KK/Akte (<=100 KB)" else "Dokumen Terlampir ✓")
                    }
                    if (docPhotoB64.isNotBlank()) {
                        AttachmentImagePreview(
                            source = docPhotoB64,
                            contentDescription = "Lampiran Dokumen KK/Akte",
                            modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitNameCorrection(newName.trim(), docType, docPhotoB64, reason.trim())
                        showCorrectionDialog = false
                    },
                    enabled = newName.isNotBlank() && docPhotoB64.isNotBlank()
                ) { Text("Kirim ke Admin") }
            },
            dismissButton = { TextButton(onClick = { showCorrectionDialog = false }) { Text("Batal") } }
        )
    }
}
