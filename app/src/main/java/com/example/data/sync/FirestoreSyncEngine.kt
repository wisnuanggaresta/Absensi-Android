package com.example.data.sync

import android.content.Context
import android.util.Log
import com.example.data.local.ArchivedMonthData
import com.example.data.local.HistoryArchiveCache
import com.example.data.local.PendingSyncEntity
import com.example.data.local.SchoolDao
import com.example.data.local.toEntity
import com.example.data.remote.GoogleDriveBridge
import com.example.model.Account
import com.example.model.AttendanceRecord
import com.example.model.DeviceScanEvent
import com.example.model.G7kaihLog
import com.example.model.LeaveRequest
import com.example.model.LibraryBook
import com.example.model.LibraryLoan
import com.example.model.LibraryVisit
import com.example.model.NameCorrection
import com.example.model.SchoolConfig
import com.example.model.SchoolMessage
import com.example.model.UserRole
import com.example.security.OperationType
import com.example.security.PasswordHasher
import com.example.security.handleFirestoreError
import com.example.util.TimeAndLocationUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

data class StaffSyncState(
    val autoSyncEnabled: Boolean = true,
    val windowDays: Int = 14,
    val isSyncing: Boolean = false,
    val lastSyncTimeLabel: String = "-"
)

data class DriveArchiveResult(
    val archivedMonths: List<String>,
    val uploadedToDriveCount: Int,
    val purgedFirestoreDocs: Int,
    val driveUsed: Boolean,
    val failedMonths: List<String> = emptyList()
)

class FirestoreSyncEngine(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val dao: SchoolDao,
    val archiveCache: HistoryArchiveCache
) {
    private val auth = Firebase.auth
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeListeners = mutableListOf<ListenerRegistration>()
    private val prefs = context.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)

    private val _staffSyncState = MutableStateFlow(loadStaffSyncState())
    val staffSyncState: StateFlow<StaffSyncState> = _staffSyncState.asStateFlow()

    companion object {
        private const val TAG = "FirestoreSyncEngine"
        const val DEFAULT_BOOTSTRAP_EMAIL = "smpnegeri3ponggok@gmail.com"
        const val BOOTSTRAP_ADMIN_DOC_ID = "acc_bootstrap_admin"
        const val MIN_STAFF_SYNC_DAYS = 7
        const val MAX_STAFF_SYNC_DAYS = 30
    }

    private fun loadStaffSyncState(): StaffSyncState {
        val autoEnabled = prefs.getBoolean("staff_auto_sync_enabled", true)
        val days = prefs.getInt("staff_sync_window_days", 14)
            .coerceIn(MIN_STAFF_SYNC_DAYS, MAX_STAFF_SYNC_DAYS)
        val last = prefs.getString("staff_last_sync_label", "-") ?: "-"
        return StaffSyncState(
            autoSyncEnabled = autoEnabled,
            windowDays = days,
            isSyncing = false,
            lastSyncTimeLabel = last
        )
    }

    fun updateStaffSyncSettings(autoEnabled: Boolean, windowDays: Int, currentAccount: Account?) {
        val clamped = windowDays.coerceIn(MIN_STAFF_SYNC_DAYS, MAX_STAFF_SYNC_DAYS)
        prefs.edit()
            .putBoolean("staff_auto_sync_enabled", autoEnabled)
            .putInt("staff_sync_window_days", clamped)
            .apply()
        _staffSyncState.value = _staffSyncState.value.copy(
            autoSyncEnabled = autoEnabled,
            windowDays = clamped
        )
        if (currentAccount != null && auth.currentUser != null) {
            startRealtimeSync(currentAccount)
        }
    }

    suspend fun ensureLocalSeed() = withContext(Dispatchers.IO) {
        if (dao.getConfigOnce() == null) {
            dao.upsertConfig(SchoolConfig().toEntity())
        }
        val existingAdmin = dao.getAccountByEmail(DEFAULT_BOOTSTRAP_EMAIL)
        if (existingAdmin == null) {
            val hash = PasswordHasher.hashPassword(UUID.randomUUID().toString())
            dao.upsertAccount(
                Account(
                    id = BOOTSTRAP_ADMIN_DOC_ID,
                    email = DEFAULT_BOOTSTRAP_EMAIL,
                    username = "admin_smpn3",
                    passwordHash = hash.hashBase64,
                    passwordSalt = hash.saltBase64,
                    fullName = "Admin UPT SMPN 3 Ponggok",
                    role = UserRole.ADMIN.name,
                    nisnOrNip = "ADMIN-SMPN3",
                    className = "",
                    religion = "Islam",
                    active = true,
                    mustChangeCredentials = false,
                    googleLinked = false,
                    linkedUid = ""
                ).toEntity()
            )
        }
        archiveAndPruneOldMonths()
    }

    suspend fun verifyAndBindGoogleAccount(emailRaw: String, uid: String): Result<Account> {
        val email = emailRaw.trim().lowercase()
        if (email.isBlank()) {
            return Result.failure(IllegalArgumentException("Email Google tidak terbaca."))
        }
        return try {
            val configSnap = db.collection("school_config").document("main").get().await()
            val config = if (configSnap.exists()) {
                configSnap.toObject(SchoolConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: SchoolConfig()
            } else {
                SchoolConfig()
            }
            dao.upsertConfig(config.toEntity())

            val bootstrapEmail = config.bootstrapAdminEmail.trim().lowercase().ifBlank { DEFAULT_BOOTSTRAP_EMAIL }
            val querySnap = db.collection("accounts")
                .whereEqualTo("email", email)
                .get()
                .await()

            var account = querySnap.documents.firstOrNull()
                ?.toObject(Account::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            if (account == null && email == bootstrapEmail) {
                val hash = PasswordHasher.hashPassword(UUID.randomUUID().toString())
                val newAdmin = Account(
                    id = BOOTSTRAP_ADMIN_DOC_ID,
                    email = email,
                    username = "admin_smpn3",
                    passwordHash = hash.hashBase64,
                    passwordSalt = hash.saltBase64,
                    fullName = "Admin UPT SMPN 3 Ponggok",
                    role = UserRole.ADMIN.name,
                    nisnOrNip = "ADMIN-SMPN3",
                    active = true,
                    mustChangeCredentials = false,
                    googleLinked = true,
                    linkedUid = uid
                )
                if (!configSnap.exists()) {
                    db.collection("school_config").document("main")
                        .set(config.toFirestoreMap(isCreate = true))
                        .await()
                }
                db.collection("accounts").document(BOOTSTRAP_ADMIN_DOC_ID)
                    .set(newAdmin.toFirestoreMap(isCreate = true))
                    .await()
                account = newAdmin
            }

            if (account == null) {
                return Result.failure(
                    IllegalStateException("Email Google ($email) belum terdaftar di UPT SMPN 3 Ponggok. Hubungi Admin Sekolah.")
                )
            }
            if (!account.active) {
                return Result.failure(
                    IllegalStateException("Akun Anda ($email) sedang dinonaktifkan oleh Admin Sekolah.")
                )
            }

            if (account.linkedUid != uid || !account.googleLinked) {
                db.collection("accounts").document(account.id).update(
                    mapOf(
                        "linkedUid" to uid,
                        "googleLinked" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                account = account.copy(linkedUid = uid, googleLinked = true)
            }

            db.collection("user_bindings").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "accountId" to account.id,
                    "email" to account.email.lowercase(),
                    "role" to account.role,
                    "className" to account.className,
                    "active" to account.active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            dao.upsertAccount(account.toEntity())
            Result.success(account)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "accounts?email=$email")
            val cached = dao.getAccountByEmail(email)
            if (cached != null && cached.active) {
                Result.success(cached.toDomain())
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun linkGoogleToCurrentAccount(account: Account, googleEmailRaw: String, uid: String): Result<Account> {
        val googleEmail = googleEmailRaw.trim().lowercase()
        if (account.email.lowercase() != googleEmail) {
            return Result.failure(
                IllegalArgumentException("Email Google ($googleEmail) harus sama dengan email akun terdaftar (${account.email}).")
            )
        }
        return verifyAndBindGoogleAccount(googleEmail, uid)
    }

    fun startRealtimeSync(account: Account) {
        stopRealtimeSync()
        val currentUser = auth.currentUser ?: return
        val uid = currentUser.uid
        val role = account.userRole
        val syncCfg = _staffSyncState.value

        // 1. School config (1 document)
        activeListeners += db.collection("school_config").document("main")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleListenerError(err, "school_config/main")
                    return@addSnapshotListener
                }
                val cfg = snap?.toObject(SchoolConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (cfg != null) scope.launch { dao.upsertConfig(cfg.toEntity()) }
            }

        // For non-student staff: fetch accounts once at startup & on manual sync;
        // real-time listeners only run when autoSyncEnabled is true AND strictly bounded by 7..30 day window.
        if (role != UserRole.SISWA) {
            scope.launch {
                fetchAccountsOneShot()
                fetchLibraryBooksOneShot()
                if (!syncCfg.autoSyncEnabled) {
                    return@launch
                }
            }
            if (!syncCfg.autoSyncEnabled) {
                return
            }
        }

        val staffCutoffDateKey = TimeAndLocationUtils.plusDaysDateKey(-syncCfg.windowDays)

        // 2. Accounts (Admin listens live; Siswa listens only to own email; other staff use one-shot fetch)
        if (role == UserRole.SISWA) {
            activeListeners += db.collection("accounts")
                .whereEqualTo("email", account.email.lowercase())
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleListenerError(err, "accounts")
                        return@addSnapshotListener
                    }
                    val list = snap?.toObjects(Account::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                    if (list.isNotEmpty()) scope.launch { dao.upsertAccounts(list.map { it.toEntity() }) }
                }
        } else if (role == UserRole.ADMIN) {
            activeListeners += db.collection("accounts")
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleListenerError(err, "accounts")
                        return@addSnapshotListener
                    }
                    val list = snap?.toObjects(Account::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                    if (list.isNotEmpty()) scope.launch { dao.upsertAccounts(list.map { it.toEntity() }) }
                }
        }

        // 3. Attendance (bounded 7-30 days for staff!)
        val attQuery = if (role == UserRole.SISWA) {
            db.collection("attendance").whereEqualTo("userId", uid)
        } else {
            db.collection("attendance").whereGreaterThanOrEqualTo("dateKey", staffCutoffDateKey)
        }
        activeListeners += attQuery.addSnapshotListener { snap, err ->
            if (err != null) {
                handleListenerError(err, "attendance")
                return@addSnapshotListener
            }
            val list = snap?.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
            scope.launch {
                dao.upsertAttendances(list.map { it.toEntity() })
                archivePreviousMonthSubset(attendance = list)
            }
        }

        // 4. G7KAIH (bounded 7-30 days for staff!)
        val g7Query = if (role == UserRole.SISWA) {
            db.collection("g7kaih_logs").whereEqualTo("userId", uid)
        } else {
            db.collection("g7kaih_logs").whereGreaterThanOrEqualTo("dateKey", staffCutoffDateKey)
        }
        activeListeners += g7Query.addSnapshotListener { snap, err ->
            if (err != null) {
                handleListenerError(err, "g7kaih_logs")
                return@addSnapshotListener
            }
            val list = snap?.toObjects(G7kaihLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
            scope.launch {
                dao.upsertG7kaihLogs(list.map { it.toEntity() })
                archivePreviousMonthSubset(g7kaihLogs = list)
            }
        }

        // 5. Leave Requests (bounded 7-30 days for staff!)
        val leaveQuery = if (role == UserRole.SISWA) {
            db.collection("leave_requests").whereEqualTo("userId", uid)
        } else {
            db.collection("leave_requests").whereGreaterThanOrEqualTo("dateKey", staffCutoffDateKey)
        }
        activeListeners += leaveQuery.addSnapshotListener { snap, err ->
            if (err != null) {
                handleListenerError(err, "leave_requests")
                return@addSnapshotListener
            }
            val list = snap?.toObjects(LeaveRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
            scope.launch {
                dao.upsertLeaveRequests(list.map { it.toEntity() })
                archivePreviousMonthSubset(leaveRequests = list)
            }
        }

        // 6. Name Corrections
        if (role == UserRole.ADMIN || role == UserRole.SISWA) {
            val corrQuery = if (role == UserRole.SISWA) {
                db.collection("name_corrections").whereEqualTo("userId", uid)
            } else {
                db.collection("name_corrections")
            }
            activeListeners += corrQuery.addSnapshotListener { snap, err ->
                if (err != null) {
                    handleListenerError(err, "name_corrections")
                    return@addSnapshotListener
                }
                val list = snap?.toObjects(NameCorrection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                scope.launch { dao.upsertNameCorrections(list.map { it.toEntity() }) }
            }
        }

        // 7. Library Books (one-shot for staff, live for Siswa/Perpus)
        if (role == UserRole.SISWA || role == UserRole.PERPUSTAKAAN) {
            activeListeners += db.collection("library_books").addSnapshotListener { snap, err ->
                if (err != null) {
                    handleListenerError(err, "library_books")
                    return@addSnapshotListener
                }
                val list = snap?.toObjects(LibraryBook::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                scope.launch { dao.upsertLibraryBooks(list.map { it.toEntity() }) }
            }
        }

        // 8. Library Loans
        if (role == UserRole.ADMIN || role == UserRole.PERPUSTAKAAN || role == UserRole.SISWA) {
            val loansQuery = if (role == UserRole.SISWA) {
                db.collection("library_loans").whereEqualTo("userId", uid)
            } else {
                db.collection("library_loans").whereGreaterThanOrEqualTo("borrowDateKey", staffCutoffDateKey)
            }
            activeListeners += loansQuery.addSnapshotListener { snap, err ->
                if (err != null) {
                    handleListenerError(err, "library_loans")
                    return@addSnapshotListener
                }
                val list = snap?.toObjects(LibraryLoan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                scope.launch { dao.upsertLibraryLoans(list.map { it.toEntity() }) }
            }
        }

        // 9. Library Visits
        if (role == UserRole.ADMIN || role == UserRole.PERPUSTAKAAN || role == UserRole.SISWA) {
            val visitsQuery = if (role == UserRole.SISWA) {
                db.collection("library_visits").whereEqualTo("userId", uid)
            } else {
                db.collection("library_visits").whereGreaterThanOrEqualTo("dateKey", staffCutoffDateKey)
            }
            activeListeners += visitsQuery.addSnapshotListener { snap, err ->
                if (err != null) {
                    handleListenerError(err, "library_visits")
                    return@addSnapshotListener
                }
                val list = snap?.toObjects(LibraryVisit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                scope.launch { dao.upsertLibraryVisits(list.map { it.toEntity() }) }
            }
        }

        // 10. Messages
        val msgQuery = if (role == UserRole.SISWA) {
            db.collection("messages").whereEqualTo("targetType", "ALL")
        } else {
            db.collection("messages")
        }
        activeListeners += msgQuery.addSnapshotListener { snap, err ->
            if (err != null) {
                handleListenerError(err, "messages")
                return@addSnapshotListener
            }
            val list = snap?.toObjects(SchoolMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
            scope.launch { dao.upsertMessages(list.map { it.toEntity() }) }
        }

        if (role == UserRole.SISWA) {
            if (account.className.isNotBlank()) {
                activeListeners += db.collection("messages")
                    .whereEqualTo("targetClassName", account.className)
                    .addSnapshotListener { snap, err ->
                        if (err != null) return@addSnapshotListener
                        val list = snap?.toObjects(SchoolMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                        scope.launch { dao.upsertMessages(list.map { it.toEntity() }) }
                    }
            }
            activeListeners += db.collection("messages")
                .whereEqualTo("targetAccountId", account.id)
                .addSnapshotListener { snap, err ->
                    if (err != null) return@addSnapshotListener
                    val list = snap?.toObjects(SchoolMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                    scope.launch { dao.upsertMessages(list.map { it.toEntity() }) }
                }
        }

        // 11. Device Scan Events (Admin Cloud Bridge, bounded window)
        if (role == UserRole.ADMIN) {
            activeListeners += db.collection("device_scan_events")
                .whereGreaterThanOrEqualTo("dateKey", staffCutoffDateKey)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        handleListenerError(err, "device_scan_events")
                        return@addSnapshotListener
                    }
                    val list = snap?.toObjects(DeviceScanEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).orEmpty()
                    scope.launch { dao.upsertDeviceScanEvents(list.map { it.toEntity() }) }
                }
        }

        val nowLabel = TimeAndLocationUtils.nowTimeHHmm()
        prefs.edit().putString("staff_last_sync_label", nowLabel).apply()
        _staffSyncState.value = _staffSyncState.value.copy(lastSyncTimeLabel = nowLabel)
    }

    private suspend fun fetchAccountsOneShot() {
        try {
            val snap = db.collection("accounts").get().await()
            val list = snap.toObjects(Account::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (list.isNotEmpty()) dao.upsertAccounts(list.map { it.toEntity() })
        } catch (_: Exception) {
        }
    }

    private suspend fun fetchLibraryBooksOneShot() {
        try {
            val snap = db.collection("library_books").get().await()
            val list = snap.toObjects(LibraryBook::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            if (list.isNotEmpty()) dao.upsertLibraryBooks(list.map { it.toEntity() })
        } catch (_: Exception) {
        }
    }

    suspend fun syncStaffWindowNow(account: Account): Int = withContext(Dispatchers.IO) {
        _staffSyncState.value = _staffSyncState.value.copy(isSyncing = true)
        var pushed = 0
        try {
            pushed = flushPendingQueue()
            if (auth.currentUser != null) {
                val windowDays = _staffSyncState.value.windowDays
                val cutoff = TimeAndLocationUtils.plusDaysDateKey(-windowDays)

                val cfgSnap = db.collection("school_config").document("main").get().await()
                cfgSnap.toObject(SchoolConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?.let { dao.upsertConfig(it.toEntity()) }

                fetchAccountsOneShot()
                fetchLibraryBooksOneShot()

                val attList = db.collection("attendance")
                    .whereGreaterThanOrEqualTo("dateKey", cutoff)
                    .get().await()
                    .toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                dao.upsertAttendances(attList.map { it.toEntity() })

                val g7List = db.collection("g7kaih_logs")
                    .whereGreaterThanOrEqualTo("dateKey", cutoff)
                    .get().await()
                    .toObjects(G7kaihLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                dao.upsertG7kaihLogs(g7List.map { it.toEntity() })

                val lvList = db.collection("leave_requests")
                    .whereGreaterThanOrEqualTo("dateKey", cutoff)
                    .get().await()
                    .toObjects(LeaveRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                dao.upsertLeaveRequests(lvList.map { it.toEntity() })

                if (account.userRole == UserRole.ADMIN || account.userRole == UserRole.PERPUSTAKAAN) {
                    val loans = db.collection("library_loans")
                        .whereGreaterThanOrEqualTo("borrowDateKey", cutoff)
                        .get().await()
                        .toObjects(LibraryLoan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    dao.upsertLibraryLoans(loans.map { it.toEntity() })

                    val visits = db.collection("library_visits")
                        .whereGreaterThanOrEqualTo("dateKey", cutoff)
                        .get().await()
                        .toObjects(LibraryVisit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    dao.upsertLibraryVisits(visits.map { it.toEntity() })
                }

                val msgs = db.collection("messages").get().await()
                    .toObjects(SchoolMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                dao.upsertMessages(msgs.map { it.toEntity() })

                if (account.userRole == UserRole.ADMIN) {
                    val corrs = db.collection("name_corrections").get().await()
                        .toObjects(NameCorrection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    dao.upsertNameCorrections(corrs.map { it.toEntity() })
                }

                archivePreviousMonthSubset(attList, g7List, lvList)
                archiveAndPruneOldMonths()
            }
            val nowLabel = TimeAndLocationUtils.nowTimeHHmm()
            prefs.edit().putString("staff_last_sync_label", nowLabel).apply()
            _staffSyncState.value = _staffSyncState.value.copy(
                isSyncing = false,
                lastSyncTimeLabel = nowLabel
            )
        } catch (e: CancellationException) {
            _staffSyncState.value = _staffSyncState.value.copy(isSyncing = false)
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Staff sync failed: ${e.message}")
            _staffSyncState.value = _staffSyncState.value.copy(isSyncing = false)
        }
        pushed
    }

    private suspend fun archivePreviousMonthSubset(
        attendance: List<AttendanceRecord> = emptyList(),
        g7kaihLogs: List<G7kaihLog> = emptyList(),
        leaveRequests: List<LeaveRequest> = emptyList()
    ) {
        val currentMonthPrefix = "${TimeAndLocationUtils.currentMonthKey()}-01"
        val oldAtt = attendance.filter { it.dateKey.isNotBlank() && it.dateKey < currentMonthPrefix }
        val oldG7 = g7kaihLogs.filter { it.dateKey.isNotBlank() && it.dateKey < currentMonthPrefix }
        val oldLv = leaveRequests.filter { it.dateKey.isNotBlank() && it.dateKey < currentMonthPrefix }
        if (oldAtt.isNotEmpty() || oldG7.isNotEmpty() || oldLv.isNotEmpty()) {
            archiveCache.mergeRecords(oldAtt, oldG7, oldLv)
        }
    }

    suspend fun archiveAndPruneOldMonths() = withContext(Dispatchers.IO) {
        val currentMonthStart = "${TimeAndLocationUtils.currentMonthKey()}-01"
        val oldAtt = dao.getAttendanceBefore(currentMonthStart).map { it.toDomain() }
        val oldG7 = dao.getG7kaihLogsBefore(currentMonthStart).map { it.toDomain() }
        val oldLv = dao.getLeaveRequestsBefore(currentMonthStart).map { it.toDomain() }
        if (oldAtt.isNotEmpty() || oldG7.isNotEmpty() || oldLv.isNotEmpty()) {
            archiveCache.mergeRecords(oldAtt, oldG7, oldLv)
        }
        // Keep Room clean by pruning items strictly older than both current month and max 31-day rolling window
        val minKeepDate = minOf(currentMonthStart, TimeAndLocationUtils.plusDaysDateKey(-31))
        dao.pruneAttendanceBefore(minKeepDate)
        dao.pruneG7kaihLogsBefore(minKeepDate)
        dao.pruneLeaveRequestsBefore(minKeepDate)
    }

    /**
     * Loads a previous month from compressed disk archive cache.
     * Deliberately reads/decompresses from disk (and fetches once from Firestore if not yet cached)
     * so older months do not consume everyday real-time quota.
     */
    suspend fun loadArchivedMonth(monthKey: String, account: Account?): ArchivedMonthData = withContext(Dispatchers.IO) {
        archiveAndPruneOldMonths()
        val hasLocal = archiveCache.hasMonthCache(monthKey)
        if (hasLocal) {
            // Brief decompression/cache access latency so cache retrieval state is clearly perceptible
            delay(650)
            return@withContext archiveCache.loadMonth(monthKey)
        }

        val currentUid = auth.currentUser?.uid
        if (currentUid != null && account != null) {
            try {
                val startKey = "$monthKey-01"
                val endKey = "$monthKey-31"
                val role = account.userRole

                val attList = if (role == UserRole.SISWA) {
                    db.collection("attendance").whereEqualTo("userId", currentUid).get().await()
                        .toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.dateKey.startsWith(monthKey) }
                } else {
                    db.collection("attendance")
                        .whereGreaterThanOrEqualTo("dateKey", startKey)
                        .whereLessThanOrEqualTo("dateKey", endKey)
                        .get().await()
                        .toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }

                val g7List = if (role == UserRole.SISWA) {
                    db.collection("g7kaih_logs").whereEqualTo("userId", currentUid).get().await()
                        .toObjects(G7kaihLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.dateKey.startsWith(monthKey) }
                } else {
                    db.collection("g7kaih_logs")
                        .whereGreaterThanOrEqualTo("dateKey", startKey)
                        .whereLessThanOrEqualTo("dateKey", endKey)
                        .get().await()
                        .toObjects(G7kaihLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }

                val lvList = if (role == UserRole.SISWA) {
                    db.collection("leave_requests").whereEqualTo("userId", currentUid).get().await()
                        .toObjects(LeaveRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.dateKey.startsWith(monthKey) }
                } else {
                    db.collection("leave_requests")
                        .whereGreaterThanOrEqualTo("dateKey", startKey)
                        .whereLessThanOrEqualTo("dateKey", endKey)
                        .get().await()
                        .toObjects(LeaveRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }

                if (attList.isNotEmpty() || g7List.isNotEmpty() || lvList.isNotEmpty()) {
                    val packed = ArchivedMonthData(
                        monthKey = monthKey,
                        attendance = attList.sortedByDescending { it.dateKey },
                        g7kaihLogs = g7List.sortedByDescending { it.dateKey },
                        leaveRequests = lvList.sortedByDescending { it.dateKey },
                        cachedAtMillis = System.currentTimeMillis()
                    )
                    archiveCache.saveMonth(packed)
                    return@withContext packed
                }

                // Firestore empty for this month (e.g. already purged to Drive): try Google Drive Bridge
                val cfg = dao.getConfigOnce()?.toDomain()
                if (cfg != null && GoogleDriveBridge.isValidUrl(cfg.driveBridgeUrl)) {
                    val driveJson = GoogleDriveBridge.downloadArchive(
                        bridgeUrl = cfg.driveBridgeUrl,
                        secret = cfg.driveBridgeSecret,
                        monthKey = monthKey
                    ).getOrNull()
                    if (!driveJson.isNullOrBlank()) {
                        val parsed = archiveCache.deserializeFromJsonString(monthKey, driveJson)
                        val scoped = if (role == UserRole.SISWA) {
                            parsed.copy(
                                attendance = parsed.attendance.filter { it.studentAccountId == account.id },
                                g7kaihLogs = parsed.g7kaihLogs.filter { it.studentAccountId == account.id },
                                leaveRequests = parsed.leaveRequests.filter { it.studentAccountId == account.id }
                            )
                        } else {
                            parsed
                        }
                        if (scoped.attendance.isNotEmpty() || scoped.g7kaihLogs.isNotEmpty() || scoped.leaveRequests.isNotEmpty()) {
                            archiveCache.saveMonth(scoped)
                        }
                        return@withContext scoped
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Archive fetch for $monthKey failed: ${e.message}")
            }
        }
        delay(500)
        archiveCache.loadMonth(monthKey)
    }

    suspend fun archivePastMonthsToDriveAndOptionallyPurge(purgeFirestore: Boolean): Result<DriveArchiveResult> =
        withContext(Dispatchers.IO) {
            if (auth.currentUser == null) {
                return@withContext Result.failure(IllegalStateException("Masuk dengan akun Google Admin terlebih dahulu."))
            }
            val cfg = dao.getConfigOnce()?.toDomain() ?: SchoolConfig()
            val hasDrive = GoogleDriveBridge.isValidUrl(cfg.driveBridgeUrl)
            if (purgeFirestore && !hasDrive) {
                return@withContext Result.failure(
                    IllegalStateException("Hubungkan & simpan URL Google Apps Script Drive terlebih dahulu sebelum membersihkan data lama Firestore.")
                )
            }
            try {
                archiveAndPruneOldMonths()
                val currentMonthKey = TimeAndLocationUtils.currentMonthKey()
                val currentMonthStart = "$currentMonthKey-01"

                val attSnap = db.collection("attendance").whereLessThan("dateKey", currentMonthStart).get().await()
                val g7Snap = db.collection("g7kaih_logs").whereLessThan("dateKey", currentMonthStart).get().await()
                val lvSnap = db.collection("leave_requests").whereLessThan("dateKey", currentMonthStart).get().await()

                val attOld = attSnap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val g7Old = g7Snap.toObjects(G7kaihLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val lvOld = lvSnap.toObjects(LeaveRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

                if (attOld.isNotEmpty() || g7Old.isNotEmpty() || lvOld.isNotEmpty()) {
                    archiveCache.mergeRecords(attOld, g7Old, lvOld)
                }

                val pastMonths = archiveCache.listCachedMonths().filter { it < currentMonthKey }
                val uploadedMonths = mutableSetOf<String>()
                val failedMonths = mutableListOf<String>()

                if (hasDrive) {
                    for (monthKey in pastMonths) {
                        val packed = archiveCache.loadMonth(monthKey)
                        val json = archiveCache.serializeToJsonString(packed)
                        val csv = archiveCache.buildAttendanceCsv(packed)
                        val upRes = GoogleDriveBridge.uploadArchive(
                            bridgeUrl = cfg.driveBridgeUrl,
                            secret = cfg.driveBridgeSecret,
                            monthKey = monthKey,
                            archiveJson = json,
                            csvAttendance = csv
                        )
                        if (upRes.isSuccess) {
                            uploadedMonths.add(monthKey)
                        } else {
                            failedMonths.add(monthKey)
                        }
                    }
                }

                var purgedCount = 0
                if (purgeFirestore) {
                    val refsToDelete = mutableListOf<DocumentReference>()
                    attSnap.documents.forEach { doc ->
                        val m = doc.getString("dateKey")?.take(7) ?: ""
                        if (m in uploadedMonths) refsToDelete.add(doc.reference)
                    }
                    g7Snap.documents.forEach { doc ->
                        val m = doc.getString("dateKey")?.take(7) ?: ""
                        if (m in uploadedMonths) refsToDelete.add(doc.reference)
                    }
                    lvSnap.documents.forEach { doc ->
                        val m = doc.getString("dateKey")?.take(7) ?: ""
                        if (m in uploadedMonths) refsToDelete.add(doc.reference)
                    }
                    if (failedMonths.isEmpty()) {
                        val visitsSnap = db.collection("library_visits").whereLessThan("dateKey", currentMonthStart).get().await()
                        visitsSnap.documents.forEach { refsToDelete.add(it.reference) }
                        val scansSnap = db.collection("device_scan_events").whereLessThan("dateKey", currentMonthStart).get().await()
                        scansSnap.documents.forEach { refsToDelete.add(it.reference) }
                    }
                    for (chunk in refsToDelete.chunked(400)) {
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it) }
                        batch.commit().await()
                        purgedCount += chunk.size
                    }
                }

                Result.success(
                    DriveArchiveResult(
                        archivedMonths = pastMonths,
                        uploadedToDriveCount = uploadedMonths.size,
                        purgedFirestoreDocs = purgedCount,
                        driveUsed = hasDrive,
                        failedMonths = failedMonths
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Archive to Drive/purge failed: ${e.message}")
                Result.failure(e)
            }
        }

    fun stopRealtimeSync() {
        activeListeners.forEach { reg ->
            try {
                reg.remove()
            } catch (_: Exception) {
            }
        }
        activeListeners.clear()
    }

    private fun handleListenerError(err: FirebaseFirestoreException, path: String) {
        if (auth.currentUser != null) {
            handleFirestoreError(err, OperationType.LIST, path)
        }
    }

    suspend fun pushDocument(collection: String, docId: String, mapForCreate: Map<String, Any>, mapForUpdate: Map<String, Any>): Result<Unit> {
        if (auth.currentUser == null) {
            enqueue(collection, docId, "UPSERT")
            return Result.success(Unit)
        }
        val docRef = db.collection(collection).document(docId)
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(mapForUpdate).await()
            } else {
                docRef.set(mapForCreate).await()
            }
            dao.deleteSyncByKey("$collection:$docId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$collection/$docId")
            enqueue(collection, docId, "UPSERT", e.localizedMessage ?: "Sync error")
            Result.failure(e)
        }
    }

    suspend fun deleteDocument(collection: String, docId: String): Result<Unit> {
        if (auth.currentUser == null) {
            enqueue(collection, docId, "DELETE")
            return Result.success(Unit)
        }
        return try {
            db.collection(collection).document(docId).delete().await()
            dao.deleteSyncByKey("$collection:$docId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$collection/$docId")
            enqueue(collection, docId, "DELETE", e.localizedMessage ?: "Delete sync error")
            Result.failure(e)
        }
    }

    suspend fun deleteDocumentsWhere(
        collection: String,
        field: String,
        value: String,
        fallbackLocalIds: List<String>
    ): Result<Int> {
        if (auth.currentUser == null) {
            fallbackLocalIds.distinct().forEach { enqueue(collection, it, "DELETE") }
            return Result.success(0)
        }
        return try {
            val snap = db.collection(collection).whereEqualTo(field, value).get().await()
            val refs = LinkedHashMap<String, DocumentReference>()
            snap.documents.forEach { refs[it.id] = it.reference }
            fallbackLocalIds.forEach { id ->
                if (id.isNotBlank() && !refs.containsKey(id)) {
                    refs[id] = db.collection(collection).document(id)
                }
            }
            var deleted = 0
            for (chunk in refs.values.toList().chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
                deleted += chunk.size
            }
            refs.keys.forEach { id -> dao.deleteSyncByKey("$collection:$id") }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$collection?$field=$value")
            fallbackLocalIds.distinct().forEach {
                enqueue(collection, it, "DELETE", e.localizedMessage ?: "Delete batch error")
            }
            Result.failure(e)
        }
    }

    suspend fun deleteAllDocumentsInCollection(
        collection: String,
        fallbackLocalIds: List<String>
    ): Result<Int> {
        if (auth.currentUser == null) {
            fallbackLocalIds.distinct().forEach { enqueue(collection, it, "DELETE") }
            return Result.success(0)
        }
        return try {
            val snap = db.collection(collection).get().await()
            val refs = LinkedHashMap<String, DocumentReference>()
            snap.documents.forEach { refs[it.id] = it.reference }
            fallbackLocalIds.forEach { id ->
                if (id.isNotBlank() && !refs.containsKey(id)) {
                    refs[id] = db.collection(collection).document(id)
                }
            }
            var deleted = 0
            for (chunk in refs.values.toList().chunked(400)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
                deleted += chunk.size
            }
            refs.keys.forEach { id -> dao.deleteSyncByKey("$collection:$id") }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, collection)
            fallbackLocalIds.distinct().forEach {
                enqueue(collection, it, "DELETE", e.localizedMessage ?: "Delete all error")
            }
            Result.failure(e)
        }
    }

    private suspend fun enqueue(collection: String, docId: String, op: String, errorMsg: String = "") {
        dao.enqueueSync(
            PendingSyncEntity(
                key = "$collection:$docId",
                collectionName = collection,
                documentId = docId,
                operation = op,
                lastError = errorMsg
            )
        )
    }

    suspend fun flushPendingQueue(): Int {
        if (auth.currentUser == null) return 0
        val pending = dao.getPendingSyncOnce()
        var syncedCount = 0
        for (item in pending) {
            val col = item.collectionName
            val id = item.documentId
            try {
                if (item.operation == "DELETE") {
                    db.collection(col).document(id).delete().await()
                    dao.deleteSyncByKey(item.key)
                    syncedCount++
                    continue
                }
                val createMap: Map<String, Any>?
                val updateMap: Map<String, Any>?
                when (col) {
                    "school_config" -> {
                        val m = dao.getConfigOnce()?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "accounts" -> {
                        val m = dao.getAccountById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "attendance" -> {
                        val m = dao.getAttendanceById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "g7kaih_logs" -> {
                        val m = dao.getG7kaihLogById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "leave_requests" -> {
                        val m = dao.getLeaveRequestById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "name_corrections" -> {
                        val m = dao.getNameCorrectionById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "library_books" -> {
                        val m = dao.getLibraryBookById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "library_loans" -> {
                        val m = dao.getLibraryLoanById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "library_visits" -> {
                        val m = dao.getLibraryVisitById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "messages" -> {
                        val m = dao.getMessageById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    "device_scan_events" -> {
                        val m = dao.getDeviceScanEventById(id)?.toDomain()
                        createMap = m?.toFirestoreMap(true)
                        updateMap = m?.toFirestoreMap(false)
                    }
                    else -> {
                        createMap = null
                        updateMap = null
                    }
                }
                if (createMap == null || updateMap == null) {
                    dao.deleteSyncByKey(item.key)
                    continue
                }
                val ref = db.collection(col).document(id)
                val snap = ref.get().await()
                if (snap.exists()) ref.update(updateMap).await() else ref.set(createMap).await()
                dao.deleteSyncByKey(item.key)
                syncedCount++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to flush ${item.key}: ${e.message}")
            }
        }
        return syncedCount
    }
}
