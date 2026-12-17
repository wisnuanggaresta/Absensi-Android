package com.example.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.SchoolApplication
import com.example.data.local.ArchivedMonthData
import com.example.data.remote.GoogleDriveBridge
import com.example.data.repository.SchoolRepository
import com.example.data.sync.StaffSyncState
import com.example.model.Account
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.AuthSession
import com.example.model.CorrectionDocType
import com.example.model.DeviceScanEvent
import com.example.model.G7kaihLog
import com.example.model.LeaveRequest
import com.example.model.LeaveType
import com.example.model.LibraryBook
import com.example.model.LibraryLoan
import com.example.model.LibraryVisit
import com.example.model.LoanStatus
import com.example.model.MessageTargetType
import com.example.model.NameCorrection
import com.example.model.SchoolConfig
import com.example.model.SchoolMessage
import com.example.model.UserRole
import com.example.notifications.G7kaihAlarmScheduler
import com.example.scanner.ExternalScannerManager
import com.example.scanner.LanWebhookService
import com.example.scanner.ScannerConnectionStatus
import com.example.util.TimeAndLocationUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    private val appContext: Application,
    private val repository: SchoolRepository,
    val scannerManager: ExternalScannerManager
) : ViewModel() {

    private val _session = MutableStateFlow<AuthSession?>(null)
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    private val _previewRole = MutableStateFlow<UserRole?>(null)
    val previewRole: StateFlow<UserRole?> = _previewRole.asStateFlow()

    private val _authLoading = MutableStateFlow(false)
    val authLoading: StateFlow<Boolean> = _authLoading.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _snackbar = MutableStateFlow<String?>(null)
    val snackbar: StateFlow<String?> = _snackbar.asStateFlow()

    val isOnline: StateFlow<Boolean> = repository.networkMonitor.isOnline
    val pendingSyncCount: StateFlow<Int> = repository.pendingSync
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val schoolConfig: StateFlow<SchoolConfig> = repository.schoolConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SchoolConfig())

    val accounts: StateFlow<List<Account>> = repository.accounts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendance: StateFlow<List<AttendanceRecord>> = repository.attendance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val g7kaihLogs: StateFlow<List<G7kaihLog>> = repository.g7kaihLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val leaveRequests: StateFlow<List<LeaveRequest>> = repository.leaveRequests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val nameCorrections: StateFlow<List<NameCorrection>> = repository.nameCorrections
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryBooks: StateFlow<List<LibraryBook>> = repository.libraryBooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryLoans: StateFlow<List<LibraryLoan>> = repository.libraryLoans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val libraryVisits: StateFlow<List<LibraryVisit>> = repository.libraryVisits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<SchoolMessage>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deviceScanEvents: StateFlow<List<DeviceScanEvent>> = repository.deviceScanEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scannerStatus: StateFlow<ScannerConnectionStatus> = scannerManager.status
    val staffSyncState: StateFlow<StaffSyncState> = repository.staffSyncState

    val currentMonthAttendance: StateFlow<List<AttendanceRecord>> = attendance
        .map { list ->
            val month = TimeAndLocationUtils.currentMonthKey()
            list.filter { it.dateKey.startsWith(month) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentMonthG7kaihLogs: StateFlow<List<G7kaihLog>> = g7kaihLogs
        .map { list ->
            val month = TimeAndLocationUtils.currentMonthKey()
            list.filter { it.dateKey.startsWith(month) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentMonthLeaveRequests: StateFlow<List<LeaveRequest>> = leaveRequests
        .map { list ->
            val month = TimeAndLocationUtils.currentMonthKey()
            list.filter { it.dateKey.startsWith(month) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedArchiveMonth = MutableStateFlow<String?>(null)
    val selectedArchiveMonth: StateFlow<String?> = _selectedArchiveMonth.asStateFlow()

    private val _selectedHistoryDate = MutableStateFlow<String?>(null)
    val selectedHistoryDate: StateFlow<String?> = _selectedHistoryDate.asStateFlow()

    private val _archivedMonthData = MutableStateFlow<ArchivedMonthData?>(null)
    val archivedMonthData: StateFlow<ArchivedMonthData?> = _archivedMonthData.asStateFlow()

    private val _archiveLoading = MutableStateFlow(false)
    val archiveLoading: StateFlow<Boolean> = _archiveLoading.asStateFlow()

    private val _cachedArchiveMonths = MutableStateFlow<List<String>>(emptyList())
    val cachedArchiveMonths: StateFlow<List<String>> = _cachedArchiveMonths.asStateFlow()

    private val _driveActionBusy = MutableStateFlow(false)
    val driveActionBusy: StateFlow<Boolean> = _driveActionBusy.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.initialize()
            _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
            val restored = repository.restoreLocalSession()
            if (restored != null) {
                val (acc, googleAuth) = restored
                if (!googleAuth || Firebase.auth.currentUser != null) {
                    _session.value = AuthSession(
                        account = acc,
                        isGoogleAuthenticated = googleAuth,
                        firebaseUid = Firebase.auth.currentUser?.uid
                    )
                }
            }
        }
        viewModelScope.launch {
            schoolConfig.collectLatest { cfg ->
                withContext(Dispatchers.IO) {
                    G7kaihAlarmScheduler.scheduleFromConfig(appContext, cfg)
                }
            }
        }
        viewModelScope.launch {
            deviceScanEvents.collectLatest { events ->
                if (_session.value?.account?.userRole == UserRole.ADMIN) {
                    events.filter { !it.processed }.forEach { ev ->
                        scannerManager.processCloudBridgeEvent(ev)
                    }
                }
            }
        }
        viewModelScope.launch {
            accounts.collectLatest { list ->
                val current = _session.value ?: return@collectLatest
                list.firstOrNull { it.id == current.account.id }?.let { updated ->
                    if (updated != current.account) {
                        _session.value = current.copy(account = updated)
                    }
                }
            }
        }
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun setAuthError(msg: String) {
        _authError.value = msg
    }

    fun clearSnackbar() {
        _snackbar.value = null
    }

    fun showMessage(msg: String) {
        _snackbar.value = msg
    }

    fun onGoogleAuthenticated(email: String, uid: String, onRejected: () -> Unit = {}) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val res = repository.verifyGoogleLogin(email, uid)
            _authLoading.value = false
            res.onSuccess { account ->
                _previewRole.value = null
                _session.value = AuthSession(
                    account = account,
                    isGoogleAuthenticated = true,
                    firebaseUid = uid
                )
            }.onFailure { err ->
                _authError.value = err.message ?: "Verifikasi akun Google gagal."
                onRejected()
            }
        }
    }

    fun loginWithUsernamePassword(username: String, password: String) {
        viewModelScope.launch {
            _authLoading.value = true
            _authError.value = null
            val res = repository.loginWithUsernamePassword(username, password)
            _authLoading.value = false
            res.onSuccess { account ->
                _previewRole.value = null
                _session.value = AuthSession(
                    account = account,
                    isGoogleAuthenticated = false,
                    firebaseUid = null
                )
            }.onFailure { err ->
                _authError.value = err.message ?: "Gagal masuk dengan username & kata sandi."
            }
        }
    }

    fun linkGoogleToSession(googleEmail: String, uid: String) {
        val current = _session.value ?: return
        viewModelScope.launch {
            val res = repository.linkGoogleAccount(current.account, googleEmail, uid)
            res.onSuccess { updated ->
                _session.value = AuthSession(updated, isGoogleAuthenticated = true, firebaseUid = uid)
                _snackbar.value = "Akun Google berhasil dihubungkan dan disinkronkan."
            }.onFailure { err ->
                _snackbar.value = err.message ?: "Gagal menghubungkan akun Google."
            }
        }
    }

    fun updateOwnCredentials(newUsername: String, newPassword: String) {
        val current = _session.value ?: return
        viewModelScope.launch {
            repository.updateOwnCredentials(current.account, newUsername, newPassword)
                .onSuccess { updated ->
                    _session.value = current.copy(account = updated)
                    _snackbar.value = "Username dan kata sandi berhasil diperbarui."
                }
        }
    }

    fun setPreviewRole(role: UserRole?) {
        _previewRole.value = role
    }

    fun logout(onFirebaseSignOut: () -> Unit) {
        viewModelScope.launch {
            _previewRole.value = null
            repository.logout()
            _session.value = null
            onFirebaseSignOut()
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val count = repository.syncNow()
            _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
            _snackbar.value = if (count > 0) {
                "$count data antrean berhasil disinkronkan ke server."
            } else if (!isOnline.value) {
                "Perangkat masih offline. Data tetap tersimpan aman di perangkat."
            } else {
                "Semua data sudah sinkron."
            }
        }
    }

    fun setStaffSyncSettings(autoEnabled: Boolean, windowDays: Int) {
        repository.updateStaffSyncSettings(autoEnabled, windowDays, _session.value?.account)
        _snackbar.value = if (autoEnabled) {
            "Sinkron otomatis staf diatur ${windowDays.coerceIn(7, 30)} hari terakhir."
        } else {
            "Sinkron real-time staf dibatasi ke mode manual."
        }
    }

    fun syncStaffDataNow() {
        val acc = _session.value?.account ?: return
        viewModelScope.launch {
            if (!isOnline.value) {
                _snackbar.value = "Perangkat sedang offline. Perubahan lokal tetap tersimpan."
                return@launch
            }
            val pushed = repository.syncStaffWindowNow(acc)
            _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
            val days = staffSyncState.value.windowDays
            _snackbar.value = if (pushed > 0) {
                "$pushed antrean & data $days hari terakhir berhasil disinkronkan."
            } else {
                "Data $days hari terakhir berhasil disinkronkan."
            }
        }
    }

    fun selectHistoryMonth(monthKey: String?, clearMismatchedDate: Boolean = true) {
        val currentMonth = TimeAndLocationUtils.currentMonthKey()
        val targetMonth = if (monthKey.isNullOrBlank() || monthKey == currentMonth) currentMonth else monthKey
        if (clearMismatchedDate && _selectedHistoryDate.value?.startsWith(targetMonth) == false) {
            _selectedHistoryDate.value = null
        }
        if (targetMonth == currentMonth) {
            _selectedArchiveMonth.value = null
            _archivedMonthData.value = null
            _archiveLoading.value = false
            return
        }
        viewModelScope.launch {
            _selectedArchiveMonth.value = targetMonth
            _archiveLoading.value = true
            val loaded = repository.loadArchivedMonth(targetMonth, _session.value?.account)
            if (_selectedArchiveMonth.value == targetMonth) {
                _archivedMonthData.value = loaded
                _archiveLoading.value = false
                _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
            }
        }
    }

    fun selectHistoryDate(dateKey: String?) {
        val clean = dateKey?.trim()?.takeIf { it.isNotBlank() }
        _selectedHistoryDate.value = clean
        if (clean != null && clean.length >= 7) {
            val dateMonth = clean.take(7)
            val currentMonth = TimeAndLocationUtils.currentMonthKey()
            if (dateMonth == currentMonth) {
                if (_selectedArchiveMonth.value != null) {
                    selectHistoryMonth(null, clearMismatchedDate = false)
                }
            } else if (_selectedArchiveMonth.value != dateMonth) {
                selectHistoryMonth(dateMonth, clearMismatchedDate = false)
            }
        }
    }

    fun refreshArchiveMonthsList() {
        viewModelScope.launch {
            repository.archiveOldMonthsNow()
            _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
        }
    }

    suspend fun resolvePhotoForUpload(
        folderName: String,
        fileNamePrefix: String,
        compressedBase64: String
    ): Pair<String, Boolean> {
        val stamp = TimeAndLocationUtils.todayDateKey().replace("-", "")
        val fileName = "${fileNamePrefix}_${stamp}_${System.currentTimeMillis() % 100000}.jpg"
        return repository.uploadPhotoToDriveOrFallback(folderName, fileName, compressedBase64)
    }

    fun testAndSaveDriveBridge(url: String, secret: String) {
        val cleanUrl = url.trim()
        val cleanSecret = secret.trim()
        if (cleanUrl.isBlank()) {
            _snackbar.value = "Masukkan URL Web App Apps Script terlebih dahulu."
            return
        }
        viewModelScope.launch {
            _driveActionBusy.value = true
            val res = repository.testDriveBridge(cleanUrl, cleanSecret)
            _driveActionBusy.value = false
            res.onSuccess { msg ->
                val updated = schoolConfig.value.copy(
                    driveBridgeUrl = cleanUrl,
                    driveBridgeSecret = cleanSecret
                )
                repository.saveSchoolConfig(updated)
                _snackbar.value = "Berhasil: $msg"
            }.onFailure { err ->
                _snackbar.value = "Koneksi Drive gagal: ${err.message ?: "Periksa URL / izin Web App Anyone"}"
            }
        }
    }

    fun archiveOldMonthsToDrive(purgeFirestore: Boolean) {
        viewModelScope.launch {
            _driveActionBusy.value = true
            val res = repository.archiveOldMonthsToDrive(purgeFirestore)
            _driveActionBusy.value = false
            _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
            res.onSuccess { info ->
                _snackbar.value = when {
                    info.archivedMonths.isEmpty() && info.purgedFirestoreDocs == 0 ->
                        "Belum ada data bulan lalu yang perlu diarsipkan."
                    purgeFirestore && info.failedMonths.isEmpty() ->
                        "Arsip ${info.uploadedToDriveCount} bulan tersimpan di Drive & ${info.purgedFirestoreDocs} dokumen lama Firestore dibersihkan."
                    purgeFirestore && info.failedMonths.isNotEmpty() ->
                        "Sebagian gagal ke Drive (${info.failedMonths.joinToString()}); pembersihan Firestore untuk bulan tersebut ditunda demi keamanan data."
                    info.driveUsed ->
                        "Arsip ${info.uploadedToDriveCount}/${info.archivedMonths.size} bulan lalu berhasil dicadangkan ke Google Drive."
                    else ->
                        "Arsip ${info.archivedMonths.size} bulan lalu diperbarui ke cache lokal."
                }
            }.onFailure { err ->
                _snackbar.value = err.message ?: "Gagal mengarsipkan data ke Google Drive."
            }
        }
    }

    fun saveSchoolConfig(config: SchoolConfig) {
        viewModelScope.launch {
            repository.saveSchoolConfig(config)
            _snackbar.value = "Pengaturan sekolah berhasil disimpan."
        }
    }

    fun saveAccount(account: Account, rawPassword: String?) {
        viewModelScope.launch {
            repository.upsertAccount(account, rawPassword)
            _snackbar.value = "Akun ${account.fullName} disimpan."
        }
    }

    fun bulkSaveAccounts(newAccounts: List<Pair<Account, String>>) {
        viewModelScope.launch {
            newAccounts.forEach { (acc, pass) ->
                repository.upsertAccount(acc, pass)
            }
            _snackbar.value = "${newAccounts.size} akun berhasil diimpor."
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            repository.deleteAccount(accountId)
            _snackbar.value = "Akun berhasil dihapus."
        }
    }

    fun enrollStudentFace(student: Account, embeddingCsv: String, sampleCount: Long) {
        viewModelScope.launch {
            repository.upsertAccount(
                student.copy(faceEmbeddingCsv = embeddingCsv, faceSampleCount = sampleCount)
            )
            _snackbar.value = "Biometrik wajah ${student.fullName} tersimpan ($sampleCount sampel)."
        }
    }

    fun recordStudentAttendance(
        student: Account,
        direction: String = "AUTO", // "AUTO" | "DATANG" | "PULANG"
        method: String,
        lat: Double,
        lng: Double,
        inGeofence: Boolean
    ) {
        viewModelScope.launch {
            val dateKey = TimeAndLocationUtils.todayDateKey()
            val nowTime = TimeAndLocationUtils.nowTimeHHmm()
            val docId = "${dateKey}_${student.id}"
            val existing = attendance.value.firstOrNull { it.id == docId }
            val cfg = schoolConfig.value

            val resolvedDirection = when (direction.uppercase()) {
                "DATANG", "IN" -> "DATANG"
                "PULANG", "OUT" -> "PULANG"
                else -> TimeAndLocationUtils.resolveAutoAttendanceDirection(nowTime, cfg)
            }

            if (resolvedDirection == "DATANG" && existing?.checkInTime?.isNotBlank() == true) {
                _snackbar.value = "${student.fullName} sudah presensi Datang pukul ${existing.checkInTime}. Waktu Pulang mulai ${cfg.checkOutStart}."
                return@launch
            }

            val isLate = resolvedDirection == "DATANG" &&
                (TimeAndLocationUtils.parseMinutes(nowTime) ?: 0) > (TimeAndLocationUtils.parseMinutes(cfg.checkInEnd) ?: 450)

            val updated = if (resolvedDirection == "DATANG") {
                (existing ?: AttendanceRecord(
                    id = docId,
                    userId = student.linkedUid.ifBlank { "unlinked" },
                    studentAccountId = student.id,
                    studentName = student.fullName,
                    studentNisn = student.nisnOrNip,
                    className = student.className,
                    dateKey = dateKey
                )).copy(
                    checkInTime = nowTime,
                    checkInMethod = method,
                    checkInLat = lat,
                    checkInLng = lng,
                    checkInInGeofence = inGeofence,
                    status = if (isLate) AttendanceStatus.TERLAMBAT.name else AttendanceStatus.HADIR.name
                )
            } else {
                (existing ?: AttendanceRecord(
                    id = docId,
                    userId = student.linkedUid.ifBlank { "unlinked" },
                    studentAccountId = student.id,
                    studentName = student.fullName,
                    studentNisn = student.nisnOrNip,
                    className = student.className,
                    dateKey = dateKey
                )).copy(
                    checkOutTime = nowTime,
                    checkOutMethod = method,
                    status = existing?.status ?: AttendanceStatus.HADIR.name
                )
            }
            repository.saveAttendanceAndSyncDzuhurIfNeeded(updated)
            val labelStatus = if (isLate) "DATANG (Terlambat)" else resolvedDirection
            _snackbar.value = "${student.fullName} tercatat $labelStatus pukul $nowTime"
        }
    }

    fun recordDzuhurByWaliKelasFace(student: Account, waliName: String) {
        viewModelScope.launch {
            val dateKey = TimeAndLocationUtils.todayDateKey()
            val nowTime = TimeAndLocationUtils.nowTimeHHmm()
            val docId = "${dateKey}_${student.id}"
            val existing = attendance.value.firstOrNull { it.id == docId }
            val updated = (existing ?: AttendanceRecord(
                id = docId,
                userId = student.linkedUid.ifBlank { "unlinked" },
                studentAccountId = student.id,
                studentName = student.fullName,
                studentNisn = student.nisnOrNip,
                className = student.className,
                dateKey = dateKey,
                status = AttendanceStatus.HADIR.name
            )).copy(
                dzuhurTime = nowTime,
                dzuhurMethod = "WALI_KELAS_FACE_CAMERA",
                dzuhurRecordedBy = waliName
            )
            repository.saveAttendanceAndSyncDzuhurIfNeeded(updated, syncDzuhurToG7kaih = true)
            _snackbar.value = "Shalat Dzuhur ${student.fullName} tercatat & tersinkron ke G7KAIH."
        }
    }

    fun saveG7kaihLog(log: G7kaihLog, silent: Boolean = false) {
        viewModelScope.launch {
            repository.saveG7kaihLog(log)
            if (!silent) {
                _snackbar.value = "Catatan G7KAIH tersimpan."
            }
        }
    }

    fun submitLeaveRequest(
        student: Account,
        type: LeaveType,
        dateKey: String,
        reason: String,
        attachmentBase64: String
    ) {
        viewModelScope.launch {
            val resolvedAttachment = if (attachmentBase64.isNotBlank() && !GoogleDriveBridge.isDriveUrl(attachmentBase64)) {
                resolvePhotoForUpload(
                    GoogleDriveBridge.FOLDER_IZIN,
                    "izin_${student.nisnOrNip.ifBlank { student.id }}",
                    attachmentBase64
                ).first
            } else {
                attachmentBase64
            }
            repository.submitLeaveRequest(
                LeaveRequest(
                    userId = student.linkedUid.ifBlank { "unlinked" },
                    studentAccountId = student.id,
                    studentName = student.fullName,
                    studentNisn = student.nisnOrNip,
                    className = student.className,
                    type = type.name,
                    dateKey = dateKey,
                    reason = reason,
                    attachmentBase64 = resolvedAttachment
                )
            )
            _snackbar.value = "Pengajuan ${type.label} dikirim."
        }
    }

    fun reviewLeaveRequest(req: LeaveRequest, approved: Boolean, reviewerName: String, note: String) {
        viewModelScope.launch {
            repository.reviewLeaveRequest(req, approved, reviewerName, note)
            _snackbar.value = if (approved) "Pengajuan disetujui." else "Pengajuan ditolak."
        }
    }

    fun submitNameCorrection(
        student: Account,
        requestedName: String,
        docType: CorrectionDocType,
        attachmentBase64: String,
        reason: String
    ) {
        viewModelScope.launch {
            val resolvedAttachment = if (attachmentBase64.isNotBlank() && !GoogleDriveBridge.isDriveUrl(attachmentBase64)) {
                resolvePhotoForUpload(
                    GoogleDriveBridge.FOLDER_KOREKSI,
                    "koreksi_${student.nisnOrNip.ifBlank { student.id }}",
                    attachmentBase64
                ).first
            } else {
                attachmentBase64
            }
            repository.submitNameCorrection(
                NameCorrection(
                    userId = student.linkedUid.ifBlank { "unlinked" },
                    studentAccountId = student.id,
                    currentName = student.fullName,
                    requestedName = requestedName,
                    studentNisn = student.nisnOrNip,
                    className = student.className,
                    documentType = docType.name,
                    attachmentBase64 = resolvedAttachment,
                    reason = reason
                )
            )
            _snackbar.value = "Pengajuan koreksi nama dikirim ke Admin Sekolah."
        }
    }

    fun reviewNameCorrection(corr: NameCorrection, approved: Boolean, reviewerName: String, note: String) {
        viewModelScope.launch {
            repository.reviewNameCorrection(corr, approved, reviewerName, note)
            _snackbar.value = if (approved) "Nama siswa diperbarui." else "Pengajuan koreksi ditolak."
        }
    }

    fun upsertBook(book: LibraryBook) {
        viewModelScope.launch {
            repository.upsertBook(book)
            _snackbar.value = "Buku '${book.title}' tersimpan."
        }
    }

    fun bulkImportBooks(books: List<LibraryBook>) {
        viewModelScope.launch {
            books.forEach { repository.upsertBook(it) }
            _snackbar.value = "${books.size} buku berhasil diimpor ke katalog."
        }
    }

    fun deleteBook(bookId: String) {
        viewModelScope.launch {
            repository.deleteBook(bookId)
            _snackbar.value = "Buku dihapus dari katalog."
        }
    }

    fun clearAllLibraryBooks() {
        viewModelScope.launch {
            repository.clearAllLibraryBooks()
            _snackbar.value = "Semua daftar buku perpustakaan berhasil dihapus."
        }
    }

    fun deleteLibraryVisit(visit: LibraryVisit) {
        viewModelScope.launch {
            repository.deleteLibraryVisit(visit.id)
            _snackbar.value = "Kunjungan ${visit.studentName} (${visit.dateKey}) dihapus."
        }
    }

    fun deleteLibraryVisitsByStudent(studentAccountId: String, studentName: String) {
        viewModelScope.launch {
            repository.deleteLibraryVisitsByStudent(studentAccountId)
            _snackbar.value = "Semua riwayat kunjungan $studentName berhasil dihapus."
        }
    }

    fun clearAllLibraryVisits() {
        viewModelScope.launch {
            repository.clearAllLibraryVisits()
            _snackbar.value = "Semua riwayat kunjungan perpustakaan berhasil dihapus."
        }
    }

    private suspend fun refreshSelectedArchiveIfActive() {
        val activeArchiveMonth = _selectedArchiveMonth.value
        if (activeArchiveMonth != null) {
            _archivedMonthData.value = repository.loadArchivedMonth(activeArchiveMonth, _session.value?.account)
        }
        _cachedArchiveMonths.value = repository.listCachedArchiveMonths()
    }

    fun deleteAttendanceRecord(record: AttendanceRecord) {
        viewModelScope.launch {
            repository.deleteAttendanceRecord(record)
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Riwayat kehadiran ${record.studentName} (${record.dateKey}) dihapus."
        }
    }

    fun clearDzuhurAttendance(record: AttendanceRecord) {
        viewModelScope.launch {
            repository.clearDzuhurFromAttendance(record)
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Catatan Shalat Dzuhur ${record.studentName} (${record.dateKey}) dihapus."
        }
    }

    fun deleteAttendanceByStudent(studentAccountId: String, studentName: String) {
        viewModelScope.launch {
            repository.deleteAttendanceByStudent(studentAccountId)
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Semua riwayat kehadiran $studentName berhasil dihapus."
        }
    }

    fun deleteG7kaihLog(log: G7kaihLog) {
        viewModelScope.launch {
            repository.deleteG7kaihLog(log)
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Catatan G7KAIH ${log.studentName} (${log.dateKey}) dihapus."
        }
    }

    fun deleteG7kaihByStudent(studentAccountId: String, studentName: String) {
        viewModelScope.launch {
            repository.deleteG7kaihByStudent(studentAccountId)
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Semua catatan G7KAIH $studentName berhasil dihapus."
        }
    }

    fun requestLoan(student: Account, book: LibraryBook) {
        viewModelScope.launch {
            repository.requestBookLoan(
                LibraryLoan(
                    userId = student.linkedUid.ifBlank { "unlinked" },
                    bookId = book.id,
                    bookCode = book.bookCode,
                    bookTitle = book.title,
                    studentAccountId = student.id,
                    studentName = student.fullName,
                    studentNisn = student.nisnOrNip,
                    className = student.className,
                    status = LoanStatus.REQUESTED.name,
                    borrowDateKey = TimeAndLocationUtils.todayDateKey(),
                    dueDateKey = TimeAndLocationUtils.plusDaysDateKey(7)
                )
            )
            _snackbar.value = "Pengajuan pinjam '${book.title}' dikirim."
        }
    }

    fun updateLoanStatus(loan: LibraryLoan, status: LoanStatus, handlerName: String) {
        viewModelScope.launch {
            repository.updateLoanStatus(
                loan = loan,
                newStatus = status,
                handledBy = handlerName,
                todayKey = TimeAndLocationUtils.todayDateKey(),
                dueDateKey = TimeAndLocationUtils.plusDaysDateKey(7)
            )
            _snackbar.value = "Status peminjaman diubah ke ${status.label}."
        }
    }

    fun recordLibraryVisit(student: Account, recordedBy: String, note: String) {
        viewModelScope.launch {
            repository.recordLibraryVisit(
                LibraryVisit(
                    userId = student.linkedUid.ifBlank { "unlinked" },
                    studentAccountId = student.id,
                    studentName = student.fullName,
                    studentNisn = student.nisnOrNip,
                    className = student.className,
                    dateKey = TimeAndLocationUtils.todayDateKey(),
                    visitTime = TimeAndLocationUtils.nowTimeHHmm(),
                    activityNote = note,
                    recordedBy = recordedBy
                )
            )
            _snackbar.value = "Kunjungan ${student.fullName} tercatat & tersinkron ke Gemar Belajar G7KAIH."
        }
    }

    fun sendReminderMessage(
        title: String,
        body: String,
        sender: Account,
        targetType: MessageTargetType,
        targetClassName: String = "",
        targetAccountId: String = ""
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                SchoolMessage(
                    title = title,
                    body = body,
                    senderName = sender.fullName,
                    senderRole = sender.userRole.label,
                    targetType = targetType.name,
                    targetClassName = targetClassName,
                    targetAccountId = targetAccountId
                )
            )
            _snackbar.value = "Pesan pengingat berhasil dikirim."
        }
    }

    fun markMessageRead(message: SchoolMessage, accountId: String) {
        viewModelScope.launch {
            repository.markMessageAsRead(message, accountId)
        }
    }

    fun toggleWebhookServer(port: Int) {
        if (scannerManager.status.value.webhookRunning) {
            scannerManager.stopWebhookServer()
            appContext.stopService(Intent(appContext, LanWebhookService::class.java))
        } else {
            val svcIntent = Intent(appContext, LanWebhookService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(svcIntent)
            } else {
                appContext.startService(svcIntent)
            }
            scannerManager.startWebhookServer(port)
        }
    }

    fun clearAttendanceHistory() {
        viewModelScope.launch {
            repository.clearAttendanceHistory()
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Semua riwayat kehadiran berhasil dihapus."
        }
    }

    fun clearG7kaihHistory() {
        viewModelScope.launch {
            repository.clearG7kaihHistory()
            refreshSelectedArchiveIfActive()
            _snackbar.value = "Semua riwayat G7KAIH berhasil dihapus."
        }
    }

    fun resetApp() {
        viewModelScope.launch {
            repository.resetAllAppData(schoolConfig.value.bootstrapAdminEmail)
            _cachedArchiveMonths.value = emptyList()
            _archivedMonthData.value = null
            _selectedArchiveMonth.value = null
            _selectedHistoryDate.value = null
            _snackbar.value = "Reset data aplikasi selesai."
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as SchoolApplication
                MainViewModel(app, app.repository, app.scannerManager)
            }
        }
    }
}
