package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Account
import com.example.model.UserRole
import com.example.ui.MainViewModel
import com.example.ui.components.StaffBottomSyncBar

private enum class AdminTab(val label: String, val icon: ImageVector) {
    BERANDA("Beranda", Icons.Filled.Home),
    PRESENSI("Presensi", Icons.Filled.QrCodeScanner),
    WAJAH("Wajah", Icons.Filled.Face),
    RIWAYAT("Riwayat", Icons.Filled.History),
    G7KAIH("G7KAIH", Icons.AutoMirrored.Filled.FactCheck)
}

private enum class AdminSubScreen {
    NONE,
    ACCOUNTS,
    SETTINGS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    adminAccount: Account,
    viewModel: MainViewModel,
    onLogout: () -> Unit,
    topBanners: @Composable () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var subScreen by remember { mutableStateOf(AdminSubScreen.NONE) }

    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val currentMonthAttendance by viewModel.currentMonthAttendance.collectAsStateWithLifecycle()
    val currentMonthG7kaihLogs by viewModel.currentMonthG7kaihLogs.collectAsStateWithLifecycle()
    val currentMonthLeaveRequests by viewModel.currentMonthLeaveRequests.collectAsStateWithLifecycle()
    val nameCorrections by viewModel.nameCorrections.collectAsStateWithLifecycle()
    val scanEvents by viewModel.deviceScanEvents.collectAsStateWithLifecycle()
    val scannerStatus by viewModel.scannerStatus.collectAsStateWithLifecycle()
    val staffSyncState by viewModel.staffSyncState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val selectedArchiveMonth by viewModel.selectedArchiveMonth.collectAsStateWithLifecycle()
    val selectedHistoryDate by viewModel.selectedHistoryDate.collectAsStateWithLifecycle()
    val archivedMonthData by viewModel.archivedMonthData.collectAsStateWithLifecycle()
    val archiveLoading by viewModel.archiveLoading.collectAsStateWithLifecycle()
    val cachedArchiveMonths by viewModel.cachedArchiveMonths.collectAsStateWithLifecycle()
    val driveActionBusy by viewModel.driveActionBusy.collectAsStateWithLifecycle()

    val displayedAttendance = if (selectedArchiveMonth != null) {
        archivedMonthData?.attendance.orEmpty()
    } else {
        currentMonthAttendance
    }
    val displayedG7kaih = if (selectedArchiveMonth != null) {
        archivedMonthData?.g7kaihLogs.orEmpty()
    } else {
        currentMonthG7kaihLogs
    }
    val displayedLeaves = if (selectedArchiveMonth != null) {
        archivedMonthData?.leaveRequests.orEmpty()
    } else {
        currentMonthLeaveRequests
    }

    val students = remember(accounts) { accounts.filter { it.userRole == UserRole.SISWA && it.active } }

    BackHandler(enabled = subScreen != AdminSubScreen.NONE) {
        subScreen = AdminSubScreen.NONE
    }

    when (subScreen) {
        AdminSubScreen.ACCOUNTS -> {
            AdminAccountsScreen(
                accounts = accounts,
                bootstrapAdminEmail = schoolConfig.bootstrapAdminEmail,
                onSaveAccount = { acc, pass -> viewModel.saveAccount(acc, pass) },
                onBulkImport = { list -> viewModel.bulkSaveAccounts(list) },
                onDeleteAccount = { id -> viewModel.deleteAccount(id) },
                onFeedback = { viewModel.showMessage(it) },
                onBack = { subScreen = AdminSubScreen.NONE }
            )
            return
        }

        AdminSubScreen.SETTINGS -> {
            AdminSettingsScreen(
                adminAccount = adminAccount,
                config = schoolConfig,
                scannerManager = viewModel.scannerManager,
                staffSyncState = staffSyncState,
                cachedArchiveMonthsCount = cachedArchiveMonths.size,
                driveActionBusy = driveActionBusy,
                onSaveStaffSyncSettings = { auto, days -> viewModel.setStaffSyncSettings(auto, days) },
                onSaveConfig = { viewModel.saveSchoolConfig(it) },
                onTestAndSaveDriveBridge = { url, secret -> viewModel.testAndSaveDriveBridge(url, secret) },
                onArchiveMonthsToDrive = { purge -> viewModel.archiveOldMonthsToDrive(purge) },
                onUpdateOwnCredentials = { u, p -> viewModel.updateOwnCredentials(u, p) },
                onClearAttendance = { viewModel.clearAttendanceHistory() },
                onClearG7kaih = { viewModel.clearG7kaihHistory() },
                onResetApp = { viewModel.resetApp() },
                onLogout = onLogout,
                onFeedback = { viewModel.showMessage(it) },
                onBack = { subScreen = AdminSubScreen.NONE }
            )
            return
        }

        AdminSubScreen.NONE -> Unit
    }

    val tabs = AdminTab.entries

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("UPT SMPN 3 Ponggok", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Admin • ${tabs[selectedTab].label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { subScreen = AdminSubScreen.ACCOUNTS },
                            modifier = Modifier.testTag("topbar_accounts_button")
                        ) {
                            Icon(Icons.Filled.ManageAccounts, contentDescription = "Kelola Akun")
                        }
                        IconButton(
                            onClick = { subScreen = AdminSubScreen.SETTINGS },
                            modifier = Modifier.testTag("topbar_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Profil & Pengaturan Admin")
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
                                modifier = Modifier.testTag("admin_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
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
                            AdminTab.BERANDA -> AdminHomeTab(
                                adminAccount = adminAccount,
                                onOpenAccounts = { subScreen = AdminSubScreen.ACCOUNTS },
                                onOpenAttendance = { selectedTab = 1 },
                                onOpenFaceEnroll = { selectedTab = 2 },
                                onOpenHistory = { selectedTab = 3 },
                                onOpenG7kaih = { selectedTab = 4 },
                                onOpenSettings = { subScreen = AdminSubScreen.SETTINGS },
                                onPreviewRole = { role -> viewModel.setPreviewRole(role) }
                            )

                            AdminTab.PRESENSI -> AdminAttendanceTab(
                                students = students,
                                schoolConfig = schoolConfig,
                                scannerStatus = scannerStatus,
                                scanEvents = scanEvents,
                                scannerManager = viewModel.scannerManager,
                                onRecordAttendance = { stu, dir, method, lat, lng, inGeo ->
                                    viewModel.recordStudentAttendance(stu, dir, method, lat, lng, inGeo)
                                },
                                onToggleWebhook = { port -> viewModel.toggleWebhookServer(port) },
                                onFeedback = { viewModel.showMessage(it) }
                            )

                            AdminTab.WAJAH -> AdminFaceTab(
                                students = accounts,
                                scannerManager = viewModel.scannerManager,
                                onEnrollFace = { stu, csv, count ->
                                    viewModel.enrollStudentFace(stu, csv, count)
                                },
                                onFeedback = { viewModel.showMessage(it) }
                            )

                            AdminTab.RIWAYAT -> AdminHistoryTab(
                                attendance = displayedAttendance,
                                leaveRequests = displayedLeaves,
                                nameCorrections = nameCorrections,
                                accounts = accounts,
                                reviewerName = adminAccount.fullName,
                                selectedArchiveMonth = selectedArchiveMonth,
                                selectedDateKey = selectedHistoryDate,
                                cachedMonths = cachedArchiveMonths,
                                archiveLoading = archiveLoading,
                                onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                onSelectDate = { viewModel.selectHistoryDate(it) },
                                onReviewLeave = { req, ok, note ->
                                    viewModel.reviewLeaveRequest(req, ok, adminAccount.fullName, note)
                                },
                                onReviewNameCorrection = { corr, ok, note ->
                                    viewModel.reviewNameCorrection(corr, ok, adminAccount.fullName, note)
                                },
                                onDeleteAttendanceRecord = { viewModel.deleteAttendanceRecord(it) },
                                onClearDzuhurRecord = { viewModel.clearDzuhurAttendance(it) },
                                onDeleteAttendanceByStudent = { id, name ->
                                    viewModel.deleteAttendanceByStudent(id, name)
                                },
                                onClearAllAttendance = { viewModel.clearAttendanceHistory() },
                                onFeedback = { viewModel.showMessage(it) }
                            )

                            AdminTab.G7KAIH -> AdminG7kaihTab(
                                g7kaihLogs = displayedG7kaih,
                                accounts = accounts,
                                selectedArchiveMonth = selectedArchiveMonth,
                                selectedDateKey = selectedHistoryDate,
                                cachedMonths = cachedArchiveMonths,
                                archiveLoading = archiveLoading,
                                onSelectMonth = { viewModel.selectHistoryMonth(it) },
                                onSelectDate = { viewModel.selectHistoryDate(it) },
                                onSendReminder = { title, body, targetType, cls, stuId ->
                                    viewModel.sendReminderMessage(
                                        title = title,
                                        body = body,
                                        sender = adminAccount,
                                        targetType = targetType,
                                        targetClassName = cls,
                                        targetAccountId = stuId
                                    )
                                },
                                onDeleteG7kaihLog = { viewModel.deleteG7kaihLog(it) },
                                onDeleteG7kaihByStudent = { id, name ->
                                    viewModel.deleteG7kaihByStudent(id, name)
                                },
                                onClearAllG7kaih = { viewModel.clearG7kaihHistory() },
                                onFeedback = { viewModel.showMessage(it) }
                            )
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
}
