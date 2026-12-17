package com.example.ui.siswa

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.GoogleDriveBridge
import com.example.model.Account
import com.example.model.MessageTargetType
import com.example.ui.MainViewModel
import com.example.util.TimeAndLocationUtils

private enum class SiswaTab(val label: String, val icon: ImageVector) {
    G7KAIH("G7KAIH", Icons.AutoMirrored.Filled.FactCheck),
    KEHADIRAN("Hadir", Icons.Filled.Today),
    IZIN("Izin", Icons.AutoMirrored.Filled.Assignment),
    PERPUS("Perpus", Icons.AutoMirrored.Filled.LibraryBooks),
    PESAN("Pesan", Icons.AutoMirrored.Filled.Message),
    PROFIL("Profil", Icons.Filled.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiswaShell(
    account: Account,
    isGoogleLinked: Boolean,
    viewModel: MainViewModel,
    onLogout: () -> Unit,
    topBanners: @Composable () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val currentMonthAttendance by viewModel.currentMonthAttendance.collectAsStateWithLifecycle()
    val g7kaihLogs by viewModel.g7kaihLogs.collectAsStateWithLifecycle()
    val currentMonthLeaveRequests by viewModel.currentMonthLeaveRequests.collectAsStateWithLifecycle()
    val nameCorrections by viewModel.nameCorrections.collectAsStateWithLifecycle()
    val libraryBooks by viewModel.libraryBooks.collectAsStateWithLifecycle()
    val libraryLoans by viewModel.libraryLoans.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val selectedArchiveMonth by viewModel.selectedArchiveMonth.collectAsStateWithLifecycle()
    val selectedHistoryDate by viewModel.selectedHistoryDate.collectAsStateWithLifecycle()
    val archivedMonthData by viewModel.archivedMonthData.collectAsStateWithLifecycle()
    val archiveLoading by viewModel.archiveLoading.collectAsStateWithLifecycle()
    val cachedArchiveMonths by viewModel.cachedArchiveMonths.collectAsStateWithLifecycle()

    val todayKey = remember { TimeAndLocationUtils.todayDateKey() }
    val ownTodayG7kaih = remember(g7kaihLogs, account.id, todayKey) {
        g7kaihLogs.firstOrNull { it.studentAccountId == account.id && it.dateKey == todayKey }
    }
    val rawAttendance = if (selectedArchiveMonth != null) archivedMonthData?.attendance.orEmpty() else currentMonthAttendance
    val rawLeaves = if (selectedArchiveMonth != null) archivedMonthData?.leaveRequests.orEmpty() else currentMonthLeaveRequests

    val ownAttendance = remember(rawAttendance, account.id) {
        rawAttendance.filter { it.studentAccountId == account.id }
    }
    val ownLeaves = remember(rawLeaves, account.id) {
        rawLeaves.filter { it.studentAccountId == account.id }
    }
    val ownLoans = remember(libraryLoans, account.id) {
        libraryLoans.filter { it.studentAccountId == account.id }
    }
    val ownCorrections = remember(nameCorrections, account.id) {
        nameCorrections.filter { it.studentAccountId == account.id }
    }
    val targetedMessages = remember(messages, account) {
        messages.filter { msg ->
            when (MessageTargetType.fromRaw(msg.targetType)) {
                MessageTargetType.ALL -> true
                MessageTargetType.CLASS -> msg.targetClassName.equals(account.className, ignoreCase = true)
                MessageTargetType.STUDENT -> msg.targetAccountId == account.id
            }
        }
    }

    val tabs = SiswaTab.entries

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("UPT SMPN 3 Ponggok", style = MaterialTheme.typography.titleMedium)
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
                                modifier = Modifier.testTag("siswa_nav_${tab.name.lowercase()}")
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
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (tabs[selectedTab]) {
                            SiswaTab.G7KAIH -> SiswaG7kaihTab(
                                student = account,
                                existingTodayLog = ownTodayG7kaih,
                                schoolConfig = schoolConfig,
                                onUploadPhoto = { b64 ->
                                    viewModel.resolvePhotoForUpload(
                                        GoogleDriveBridge.FOLDER_G7KAIH,
                                        "g7_${account.nisnOrNip.ifBlank { account.id }}",
                                        b64
                                    )
                                },
                                onSaveLog = { viewModel.saveG7kaihLog(it, silent = true) },
                                onFeedback = { viewModel.showMessage(it) }
                            )

                            SiswaTab.KEHADIRAN -> SiswaAttendanceTab(
                                student = account,
                                records = ownAttendance,
                                selectedArchiveMonth = selectedArchiveMonth,
                                selectedDateKey = selectedHistoryDate,
                                cachedMonths = cachedArchiveMonths,
                                archiveLoading = archiveLoading,
                                onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                onSelectDate = { viewModel.selectHistoryDate(it) },
                                onFeedback = { viewModel.showMessage(it) }
                            )

                            SiswaTab.IZIN -> SiswaLeaveTab(
                                leaveRequests = ownLeaves,
                                selectedArchiveMonth = selectedArchiveMonth,
                                selectedDateKey = selectedHistoryDate,
                                cachedMonths = cachedArchiveMonths,
                                archiveLoading = archiveLoading,
                                onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                onSelectDate = { viewModel.selectHistoryDate(it) },
                                onUploadPhoto = { b64 ->
                                    viewModel.resolvePhotoForUpload(
                                        GoogleDriveBridge.FOLDER_IZIN,
                                        "izin_${account.nisnOrNip.ifBlank { account.id }}",
                                        b64
                                    )
                                },
                                onSubmitLeave = { type, date, reason, b64 ->
                                    viewModel.submitLeaveRequest(account, type, date, reason, b64)
                                },
                                onFeedback = { viewModel.showMessage(it) }
                            )

                            SiswaTab.PERPUS -> SiswaLibraryTab(
                                books = libraryBooks,
                                ownLoans = ownLoans,
                                onRequestLoan = { book -> viewModel.requestLoan(account, book) }
                            )

                            SiswaTab.PESAN -> SiswaMessagesTab(
                                studentId = account.id,
                                messages = targetedMessages,
                                onMarkRead = { msg -> viewModel.markMessageRead(msg, account.id) }
                            )

                            SiswaTab.PROFIL -> SiswaProfileTab(
                                student = account,
                                isGoogleLinked = isGoogleLinked,
                                ownNameCorrections = ownCorrections,
                                onUpdateCredentials = { u, p -> viewModel.updateOwnCredentials(u, p) },
                                onGoogleLinked = { email, uid -> viewModel.linkGoogleToSession(email, uid) },
                                onUploadCorrectionPhoto = { b64 ->
                                    viewModel.resolvePhotoForUpload(
                                        GoogleDriveBridge.FOLDER_KOREKSI,
                                        "koreksi_${account.nisnOrNip.ifBlank { account.id }}",
                                        b64
                                    )
                                },
                                onSubmitNameCorrection = { reqName, docType, b64, reason ->
                                    viewModel.submitNameCorrection(account, reqName, docType, b64, reason)
                                },
                                onLogout = onLogout,
                                onFeedback = { viewModel.showMessage(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
