package com.example.ui.gurubk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Account
import com.example.model.ApprovalStatus
import com.example.model.UserRole
import com.example.ui.MainViewModel
import com.example.ui.admin.ChangeOwnCredentialsDialog
import com.example.ui.admin.SendReminderDialog
import com.example.ui.components.AttachmentImagePreview
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthHistoryArchiveBar
import com.example.ui.components.StaffBottomSyncBar
import com.example.ui.components.StatusBadge
import com.example.util.HistoryExportHelper

private enum class BkTab(val label: String, val icon: ImageVector) {
    KEHADIRAN("Kehadiran", Icons.Filled.Today),
    G7KAIH("G7KAIH", Icons.AutoMirrored.Filled.FactCheck),
    IZIN("Izin/Sakit", Icons.AutoMirrored.Filled.Assignment),
    PESAN("Pesan", Icons.AutoMirrored.Filled.Message),
    PROFIL("Profil", Icons.Filled.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuruBkShell(
    account: Account,
    viewModel: MainViewModel,
    onLogout: () -> Unit,
    topBanners: @Composable () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedClass by remember { mutableStateOf("SEMUA") }
    var inspectingPhoto by remember { mutableStateOf<String?>(null) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showCredentialDialog by remember { mutableStateOf(false) }

    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val currentMonthAttendance by viewModel.currentMonthAttendance.collectAsStateWithLifecycle()
    val currentMonthG7kaihLogs by viewModel.currentMonthG7kaihLogs.collectAsStateWithLifecycle()
    val currentMonthLeaveRequests by viewModel.currentMonthLeaveRequests.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val staffSyncState by viewModel.staffSyncState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val selectedArchiveMonth by viewModel.selectedArchiveMonth.collectAsStateWithLifecycle()
    val selectedHistoryDate by viewModel.selectedHistoryDate.collectAsStateWithLifecycle()
    val archivedMonthData by viewModel.archivedMonthData.collectAsStateWithLifecycle()
    val archiveLoading by viewModel.archiveLoading.collectAsStateWithLifecycle()
    val cachedArchiveMonths by viewModel.cachedArchiveMonths.collectAsStateWithLifecycle()

    val students = remember(accounts) { accounts.filter { it.userRole == UserRole.SISWA && it.active } }
    val classes = remember(students) {
        listOf("SEMUA") + students.map { it.className }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val rawAttendance = if (selectedArchiveMonth != null) archivedMonthData?.attendance.orEmpty() else currentMonthAttendance
    val rawG7kaih = if (selectedArchiveMonth != null) archivedMonthData?.g7kaihLogs.orEmpty() else currentMonthG7kaihLogs
    val rawLeaves = if (selectedArchiveMonth != null) archivedMonthData?.leaveRequests.orEmpty() else currentMonthLeaveRequests

    val filteredAttendance = remember(rawAttendance, selectedClass, selectedHistoryDate) {
        rawAttendance.filter {
            (selectedClass == "SEMUA" || it.className.equals(selectedClass, ignoreCase = true)) &&
                (selectedHistoryDate == null || it.dateKey == selectedHistoryDate)
        }
    }
    val filteredG7kaih = remember(rawG7kaih, selectedClass, selectedHistoryDate) {
        rawG7kaih.filter {
            (selectedClass == "SEMUA" || it.className.equals(selectedClass, ignoreCase = true)) &&
                (selectedHistoryDate == null || it.dateKey == selectedHistoryDate)
        }
    }
    val filteredLeaves = remember(rawLeaves, selectedClass, selectedHistoryDate) {
        rawLeaves.filter {
            (selectedClass == "SEMUA" || it.className.equals(selectedClass, ignoreCase = true)) &&
                (selectedHistoryDate == null || it.dateKey == selectedHistoryDate)
        }
    }

    val tabs = BkTab.entries

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Bimbingan Konseling (Guru BK)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${account.fullName} • ${tabs[selectedTab].label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("bk_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail {
                        tabs.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    topBanners()
                    if (selectedTab in 0..2 && classes.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(classes) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text(if (cls == "SEMUA") "Semua Kelas" else "Kelas $cls") }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (tabs[selectedTab]) {
                            BkTab.KEHADIRAN -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        MonthHistoryArchiveBar(
                                            selectedArchiveMonth = selectedArchiveMonth,
                                            selectedDateKey = selectedHistoryDate,
                                            cachedMonths = cachedArchiveMonths,
                                            isLoading = archiveLoading,
                                            onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                            onSelectDate = { viewModel.selectHistoryDate(it) },
                                            onExportExcel = {
                                                HistoryExportHelper.exportAttendanceExcel(context, filteredAttendance, selectedArchiveMonth, selectedHistoryDate) {
                                                    viewModel.showMessage(it)
                                                }
                                            },
                                            onExportPdf = {
                                                HistoryExportHelper.exportAttendancePdf(context, filteredAttendance, selectedArchiveMonth, selectedHistoryDate) {
                                                    viewModel.showMessage(it)
                                                }
                                            },
                                            modifier = Modifier.padding(horizontal = 0.dp)
                                        )
                                    }
                                    if (filteredAttendance.isEmpty()) {
                                        item {
                                            EmptyStateCard("Belum Ada Data Kehadiran", "Pantau kehadiran seluruh kelas di sini.")
                                        }
                                    } else {
                                        items(filteredAttendance, key = { it.id }) { rec ->
                                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("${rec.studentName} (${rec.className})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                        StatusBadge(rec.status, rec.status)
                                                    }
                                                    Text("Tanggal: ${rec.dateKey} • Datang: ${rec.checkInTime.ifBlank { "-" }} • Pulang: ${rec.checkOutTime.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            BkTab.G7KAIH -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        MonthHistoryArchiveBar(
                                            selectedArchiveMonth = selectedArchiveMonth,
                                            selectedDateKey = selectedHistoryDate,
                                            cachedMonths = cachedArchiveMonths,
                                            isLoading = archiveLoading,
                                            onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                            onSelectDate = { viewModel.selectHistoryDate(it) },
                                            onExportExcel = {
                                                HistoryExportHelper.exportG7kaihExcel(context, filteredG7kaih, selectedArchiveMonth, selectedHistoryDate) {
                                                    viewModel.showMessage(it)
                                                }
                                            },
                                            onExportPdf = {
                                                HistoryExportHelper.exportG7kaihPdf(context, filteredG7kaih, selectedArchiveMonth, selectedHistoryDate) {
                                                    viewModel.showMessage(it)
                                                }
                                            },
                                            modifier = Modifier.padding(horizontal = 0.dp)
                                        )
                                    }
                                    if (filteredG7kaih.isEmpty()) {
                                        item { EmptyStateCard("Belum Ada Catatan G7KAIH", "Catatan kebiasaan harian siswa seluruh kelas tampil di sini.") }
                                    } else {
                                        items(filteredG7kaih, key = { it.id }) { log ->
                                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                        Text("${log.studentName} (${log.className})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                        StatusBadge("${log.completedHabitsCount}/7 Kebiasaan", if (log.completedHabitsCount >= 5) "SUCCESS" else "INFO")
                                                    }
                                                    Text("Tanggal: ${log.dateKey} • Agama: ${log.religion}", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            BkTab.IZIN -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        MonthHistoryArchiveBar(
                                            selectedArchiveMonth = selectedArchiveMonth,
                                            selectedDateKey = selectedHistoryDate,
                                            cachedMonths = cachedArchiveMonths,
                                            isLoading = archiveLoading,
                                            onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                            onSelectDate = { viewModel.selectHistoryDate(it) },
                                            onExportExcel = {
                                                HistoryExportHelper.exportLeavesExcel(context, filteredLeaves, selectedArchiveMonth, selectedHistoryDate) {
                                                    viewModel.showMessage(it)
                                                }
                                            },
                                            onExportPdf = {
                                                HistoryExportHelper.exportLeavesPdf(context, filteredLeaves, selectedArchiveMonth, selectedHistoryDate) {
                                                    viewModel.showMessage(it)
                                                }
                                            },
                                            modifier = Modifier.padding(horizontal = 0.dp)
                                        )
                                    }
                                    if (filteredLeaves.isEmpty()) {
                                        item { EmptyStateCard("Belum Ada Pengajuan Izin/Sakit", "Pengajuan izin/sakit/dispensasi seluruh kelas muncul di sini.") }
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
                                                        TextButton(onClick = { inspectingPhoto = req.attachmentBase64 }) {
                                                            Text("Lihat Lampiran")
                                                        }
                                                    }
                                                    if (req.status == ApprovalStatus.PENDING.name) {
                                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                            OutlinedButton(
                                                                onClick = { viewModel.reviewLeaveRequest(req, false, account.fullName, "Ditolak Guru BK") },
                                                                modifier = Modifier.weight(1f)
                                                            ) {
                                                                Icon(Icons.Filled.Close, contentDescription = null)
                                                                Spacer(Modifier.width(4.dp))
                                                                Text("Tolak")
                                                            }
                                                            Button(
                                                                onClick = { viewModel.reviewLeaveRequest(req, true, account.fullName, "Disetujui Guru BK") },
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

                            BkTab.PESAN -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        Button(
                                            onClick = { showReminderDialog = true },
                                            modifier = Modifier.fillMaxWidth().testTag("bk_send_reminder_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Kirim Pengingat G7KAIH")
                                        }
                                    }
                                    items(messages, key = { it.id }) { msg ->
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(msg.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                                                Text("${msg.senderName} • Target: ${msg.targetClassName.ifBlank { msg.targetType }}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }

                            BkTab.PROFIL -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(account.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                                Text("Peran: Guru BK", style = MaterialTheme.typography.bodyMedium)
                                                Text("${account.email} • @${account.username}", style = MaterialTheme.typography.bodySmall)
                                                OutlinedButton(
                                                    onClick = { showCredentialDialog = true },
                                                    modifier = Modifier.fillMaxWidth()
                                                ) { Text("Ubah Username & Kata Sandi") }
                                                Button(
                                                    onClick = onLogout,
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier.fillMaxWidth().testTag("bk_logout_button")
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Keluar")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StaffBottomSyncBar(
                        syncState = staffSyncState,
                        pendingCount = pendingSyncCount,
                        isOnline = isOnline,
                        onSyncNow = { viewModel.syncStaffDataNow() },
                        onUpdateSettings = { auto, days -> viewModel.setStaffSyncSettings(auto, days) }
                    )
                }
            }
        }
    }

    inspectingPhoto?.let { photoSource ->
        AlertDialog(
            onDismissRequest = { inspectingPhoto = null },
            title = { Text("Lampiran Izin/Sakit") },
            text = {
                AttachmentImagePreview(
                    source = photoSource,
                    contentDescription = "Foto Lampiran",
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    contentScale = ContentScale.Fit
                )
            },
            confirmButton = { TextButton(onClick = { inspectingPhoto = null }) { Text("Tutup") } }
        )
    }

    if (showReminderDialog) {
        SendReminderDialog(
            students = students,
            onDismiss = { showReminderDialog = false },
            onSend = { title, body, target, cls, stuId ->
                viewModel.sendReminderMessage(
                    title = title,
                    body = body,
                    sender = account,
                    targetType = target,
                    targetClassName = cls,
                    targetAccountId = stuId
                )
                showReminderDialog = false
            }
        )
    }

    if (showCredentialDialog) {
        ChangeOwnCredentialsDialog(
            currentUsername = account.username,
            onDismiss = { showCredentialDialog = false },
            onSave = { u, p ->
                viewModel.updateOwnCredentials(u, p)
                showCredentialDialog = false
            }
        )
    }
}
