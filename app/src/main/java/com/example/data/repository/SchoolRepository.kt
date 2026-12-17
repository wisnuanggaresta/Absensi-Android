package com.example.data.repository

import com.example.data.local.ArchivedMonthData
import com.example.data.local.LocalSessionEntity
import com.example.data.local.PendingSyncEntity
import com.example.data.local.SchoolDao
import com.example.data.local.toEntity
import com.example.data.remote.GoogleDriveBridge
import com.example.data.sync.DriveArchiveResult
import com.example.data.sync.FirestoreSyncEngine
import com.example.data.sync.NetworkMonitor
import com.example.data.sync.StaffSyncState
import com.example.model.Account
import com.example.model.ApprovalStatus
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.DeviceScanEvent
import com.example.model.G7kaihLog
import com.example.model.LeaveRequest
import com.example.model.LibraryBook
import com.example.model.LibraryLoan
import com.example.model.LibraryVisit
import com.example.model.LoanStatus
import com.example.model.NameCorrection
import com.example.model.SchoolConfig
import com.example.model.SchoolMessage
import com.example.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

class SchoolRepository(
    private val dao: SchoolDao,
    private val syncEngine: FirestoreSyncEngine,
    val networkMonitor: NetworkMonitor
) {
    val schoolConfig: Flow<SchoolConfig> = dao.observeConfig().map { it?.toDomain() ?: SchoolConfig() }
    val accounts: Flow<List<Account>> = dao.observeAccounts().map { list -> list.map { it.toDomain() } }
    val attendance: Flow<List<AttendanceRecord>> = dao.observeAttendance().map { list -> list.map { it.toDomain() } }
    val g7kaihLogs: Flow<List<G7kaihLog>> = dao.observeG7kaihLogs().map { list -> list.map { it.toDomain() } }
    val leaveRequests: Flow<List<LeaveRequest>> = dao.observeLeaveRequests().map { list -> list.map { it.toDomain() } }
    val nameCorrections: Flow<List<NameCorrection>> = dao.observeNameCorrections().map { list -> list.map { it.toDomain() } }
    val libraryBooks: Flow<List<LibraryBook>> = dao.observeLibraryBooks().map { list -> list.map { it.toDomain() } }
    val libraryLoans: Flow<List<LibraryLoan>> = dao.observeLibraryLoans().map { list -> list.map { it.toDomain() } }
    val libraryVisits: Flow<List<LibraryVisit>> = dao.observeLibraryVisits().map { list -> list.map { it.toDomain() } }
    val messages: Flow<List<SchoolMessage>> = dao.observeMessages().map { list -> list.map { it.toDomain() } }
    val deviceScanEvents: Flow<List<DeviceScanEvent>> = dao.observeDeviceScanEvents().map { list -> list.map { it.toDomain() } }
    val pendingSync: Flow<List<PendingSyncEntity>> = dao.observePendingSync()
    val staffSyncState: kotlinx.coroutines.flow.StateFlow<StaffSyncState> = syncEngine.staffSyncState

    fun updateStaffSyncSettings(autoEnabled: Boolean, windowDays: Int, currentAccount: Account?) {
        syncEngine.updateStaffSyncSettings(autoEnabled, windowDays, currentAccount)
    }

    suspend fun syncStaffWindowNow(account: Account): Int =
        syncEngine.syncStaffWindowNow(account)

    suspend fun loadArchivedMonth(monthKey: String, account: Account?): ArchivedMonthData =
        syncEngine.loadArchivedMonth(monthKey, account)

    suspend fun listCachedArchiveMonths(): List<String> =
        syncEngine.archiveCache.listCachedMonths()

    suspend fun archiveOldMonthsNow() =
        syncEngine.archiveAndPruneOldMonths()

    suspend fun testDriveBridge(url: String, secret: String): Result<String> =
        GoogleDriveBridge.testConnection(url, secret)

    suspend fun uploadPhotoToDriveOrFallback(
        folderName: String,
        fileName: String,
        compressedBase64: String
    ): Pair<String, Boolean> {
        if (compressedBase64.isBlank()) return "" to false
        if (GoogleDriveBridge.isDriveUrl(compressedBase64)) return compressedBase64 to true
        val cfg = dao.getConfigOnce()?.toDomain()
        if (cfg == null || !GoogleDriveBridge.isValidUrl(cfg.driveBridgeUrl) || !networkMonitor.isOnline.value) {
            return compressedBase64 to false
        }
        val uploaded = GoogleDriveBridge.uploadImage(
            bridgeUrl = cfg.driveBridgeUrl,
            secret = cfg.driveBridgeSecret,
            folderName = folderName,
            fileName = fileName,
            base64Jpeg = compressedBase64
        ).getOrNull()
        return if (!uploaded.isNullOrBlank()) {
            uploaded to true
        } else {
            compressedBase64 to false
        }
    }

    suspend fun archiveOldMonthsToDrive(purgeFirestore: Boolean): Result<DriveArchiveResult> =
        syncEngine.archivePastMonthsToDriveAndOptionallyPurge(purgeFirestore)

    suspend fun initialize() {
        syncEngine.ensureLocalSeed()
    }

    suspend fun verifyGoogleLogin(email: String, uid: String): Result<Account> {
        val result = syncEngine.verifyAndBindGoogleAccount(email, uid)
        result.getOrNull()?.let { acc ->
            dao.saveLocalSession(LocalSessionEntity(accountId = acc.id, isGoogleAuthenticated = true))
            syncEngine.startRealtimeSync(acc)
            syncEngine.flushPendingQueue()
        }
        return result
    }

    suspend fun loginWithUsernamePassword(usernameInput: String, passwordInput: String): Result<Account> =
        withContext(Dispatchers.IO) {
            val username = usernameInput.trim()
            if (username.isBlank() || passwordInput.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Username dan kata sandi wajib diisi."))
            }
            val entity = dao.getAccountByUsername(username)
                ?: dao.getAccountByEmail(username)
                ?: return@withContext Result.failure(
                    IllegalStateException("Username '$username' tidak ditemukan di cache lokal perangkat. Masuk dengan Google terlebih dahulu untuk menyinkronkan data akun.")
                )
            val account = entity.toDomain()
            if (!account.active) {
                return@withContext Result.failure(IllegalStateException("Akun '${account.username}' sedang dinonaktifkan."))
            }
            if (!PasswordHasher.verifyPassword(passwordInput, account.passwordHash, account.passwordSalt)) {
                return@withContext Result.failure(IllegalArgumentException("Kata sandi tidak sesuai."))
            }
            dao.saveLocalSession(LocalSessionEntity(accountId = account.id, isGoogleAuthenticated = false))
            Result.success(account)
        }

    suspend fun restoreLocalSession(): Pair<Account, Boolean>? {
        val session = dao.getLocalSession() ?: return null
        val acc = dao.getAccountById(session.accountId)?.toDomain() ?: return null
        if (!acc.active) return null
        if (session.isGoogleAuthenticated) {
            syncEngine.startRealtimeSync(acc)
        }
        return acc to session.isGoogleAuthenticated
    }

    suspend fun linkGoogleAccount(currentAccount: Account, googleEmail: String, uid: String): Result<Account> {
        val res = syncEngine.linkGoogleToCurrentAccount(currentAccount, googleEmail, uid)
        res.getOrNull()?.let { updated ->
            dao.saveLocalSession(LocalSessionEntity(accountId = updated.id, isGoogleAuthenticated = true))
            syncEngine.startRealtimeSync(updated)
            syncEngine.flushPendingQueue()
        }
        return res
    }

    suspend fun logout() {
        syncEngine.stopRealtimeSync()
        dao.clearLocalSession()
    }

    suspend fun syncNow(): Int = syncEngine.flushPendingQueue()

    suspend fun saveSchoolConfig(config: SchoolConfig): Result<Unit> {
        dao.upsertConfig(config.toEntity())
        return syncEngine.pushDocument(
            "school_config",
            "main",
            config.toFirestoreMap(true),
            config.toFirestoreMap(false)
        )
    }

    suspend fun upsertAccount(account: Account, rawPasswordIfChanged: String? = null): Result<Account> =
        withContext(Dispatchers.IO) {
            val id = account.id.ifBlank { "acc_${UUID.randomUUID().toString().take(12)}" }
            val finalAccount = if (!rawPasswordIfChanged.isNullOrBlank()) {
                val hashed = PasswordHasher.hashPassword(rawPasswordIfChanged)
                account.copy(id = id, passwordHash = hashed.hashBase64, passwordSalt = hashed.saltBase64)
            } else {
                account.copy(id = id)
            }
            dao.upsertAccount(finalAccount.toEntity())
            syncEngine.pushDocument(
                "accounts",
                id,
                finalAccount.toFirestoreMap(true),
                finalAccount.toFirestoreMap(false)
            )
            Result.success(finalAccount)
        }

    suspend fun updateOwnCredentials(account: Account, newUsername: String, newPassword: String): Result<Account> =
        withContext(Dispatchers.IO) {
            val hashed = PasswordHasher.hashPassword(newPassword)
            val updated = account.copy(
                username = newUsername.trim(),
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64,
                mustChangeCredentials = false
            )
            dao.upsertAccount(updated.toEntity())
            syncEngine.pushDocument("accounts", updated.id, updated.toFirestoreMap(true), updated.toFirestoreMap(false))
            Result.success(updated)
        }

    suspend fun deleteAccount(accountId: String): Result<Unit> {
        dao.deleteAccountById(accountId)
        return syncEngine.deleteDocument("accounts", accountId)
    }

    suspend fun getAccountByNisn(nisn: String): Account? =
        dao.getAccountByNisn(nisn.trim())?.toDomain()

    suspend fun saveAttendanceAndSyncDzuhurIfNeeded(
        record: AttendanceRecord,
        syncDzuhurToG7kaih: Boolean = false
    ): Result<AttendanceRecord> {
        val docId = record.id.ifBlank { "${record.dateKey}_${record.studentAccountId}" }
        val finalRec = record.copy(id = docId)
        dao.upsertAttendance(finalRec.toEntity())
        syncEngine.pushDocument(
            "attendance",
            docId,
            finalRec.toFirestoreMap(true),
            finalRec.toFirestoreMap(false)
        )
        if (syncDzuhurToG7kaih) {
            val existingLog = dao.getG7kaihLogById(docId)?.toDomain() ?: G7kaihLog(
                id = docId,
                userId = finalRec.userId,
                studentAccountId = finalRec.studentAccountId,
                studentName = finalRec.studentName,
                className = finalRec.className,
                dateKey = finalRec.dateKey,
                religion = "Islam"
            )
            val updatedLog = existingLog.copy(
                dzuhurDone = true,
                beribadahDone = true
            )
            saveG7kaihLog(updatedLog)
        }
        return Result.success(finalRec)
    }

    suspend fun saveG7kaihLog(log: G7kaihLog): Result<G7kaihLog> {
        val docId = log.id.ifBlank { "${log.dateKey}_${log.studentAccountId}" }
        val finalLog = log.copy(id = docId)
        dao.upsertG7kaihLog(finalLog.toEntity())
        syncEngine.pushDocument(
            "g7kaih_logs",
            docId,
            finalLog.toFirestoreMap(true),
            finalLog.toFirestoreMap(false)
        )
        return Result.success(finalLog)
    }

    suspend fun deleteAttendanceRecord(record: AttendanceRecord): Result<Unit> {
        dao.deleteAttendanceById(record.id)
        syncEngine.archiveCache.removeAttendanceRecord(record.id, record.dateKey)
        return syncEngine.deleteDocument("attendance", record.id)
    }

    suspend fun clearDzuhurFromAttendance(record: AttendanceRecord): Result<Unit> {
        return if (record.checkInTime.isBlank() && record.checkOutTime.isBlank()) {
            deleteAttendanceRecord(record)
        } else {
            val cleared = record.copy(
                dzuhurTime = "",
                dzuhurMethod = "",
                dzuhurRecordedBy = ""
            )
            dao.upsertAttendance(cleared.toEntity())
            syncEngine.archiveCache.updateAttendanceInArchiveIfExists(cleared)
            syncEngine.pushDocument(
                "attendance",
                cleared.id,
                cleared.toFirestoreMap(true),
                cleared.toFirestoreMap(false)
            )
        }
    }

    suspend fun deleteAttendanceByStudent(studentAccountId: String): Result<Int> {
        val localIds = dao.getAttendanceIdsByStudentId(studentAccountId)
        dao.deleteAttendanceByStudentId(studentAccountId)
        syncEngine.archiveCache.removeStudentRecords(
            studentAccountId = studentAccountId,
            removeAttendance = true,
            removeG7kaih = false
        )
        return syncEngine.deleteDocumentsWhere(
            collection = "attendance",
            field = "studentAccountId",
            value = studentAccountId,
            fallbackLocalIds = localIds
        )
    }

    suspend fun deleteG7kaihLog(log: G7kaihLog): Result<Unit> {
        dao.deleteG7kaihLogById(log.id)
        syncEngine.archiveCache.removeG7kaihLog(log.id, log.dateKey)
        return syncEngine.deleteDocument("g7kaih_logs", log.id)
    }

    suspend fun deleteG7kaihByStudent(studentAccountId: String): Result<Int> {
        val localIds = dao.getG7kaihLogIdsByStudentId(studentAccountId)
        dao.deleteG7kaihLogsByStudentId(studentAccountId)
        syncEngine.archiveCache.removeStudentRecords(
            studentAccountId = studentAccountId,
            removeAttendance = false,
            removeG7kaih = true
        )
        return syncEngine.deleteDocumentsWhere(
            collection = "g7kaih_logs",
            field = "studentAccountId",
            value = studentAccountId,
            fallbackLocalIds = localIds
        )
    }

    suspend fun submitLeaveRequest(request: LeaveRequest): Result<LeaveRequest> {
        val docId = request.id.ifBlank { "lv_${UUID.randomUUID().toString().take(12)}" }
        val finalReq = request.copy(id = docId)
        dao.upsertLeaveRequest(finalReq.toEntity())
        syncEngine.pushDocument(
            "leave_requests",
            docId,
            finalReq.toFirestoreMap(true),
            finalReq.toFirestoreMap(false)
        )
        return Result.success(finalReq)
    }

    suspend fun reviewLeaveRequest(
        request: LeaveRequest,
        approved: Boolean,
        reviewerName: String,
        reviewNote: String
    ): Result<Unit> {
        val status = if (approved) ApprovalStatus.APPROVED else ApprovalStatus.REJECTED
        val updated = request.copy(
            status = status.name,
            reviewedBy = reviewerName,
            reviewNote = reviewNote
        )
        dao.upsertLeaveRequest(updated.toEntity())
        syncEngine.pushDocument(
            "leave_requests",
            updated.id,
            updated.toFirestoreMap(true),
            updated.toFirestoreMap(false)
        )
        if (approved) {
            val attId = "${request.dateKey}_${request.studentAccountId}"
            val existingAtt = dao.getAttendanceById(attId)?.toDomain()
            val mappedStatus = when (request.type) {
                "SAKIT" -> AttendanceStatus.SAKIT.name
                "DISPENSASI" -> AttendanceStatus.DISPENSASI.name
                else -> AttendanceStatus.IZIN.name
            }
            val att = (existingAtt ?: AttendanceRecord(
                id = attId,
                userId = request.userId,
                studentAccountId = request.studentAccountId,
                studentName = request.studentName,
                studentNisn = request.studentNisn,
                className = request.className,
                dateKey = request.dateKey
            )).copy(status = mappedStatus)
            saveAttendanceAndSyncDzuhurIfNeeded(att)
        }
        return Result.success(Unit)
    }

    suspend fun submitNameCorrection(correction: NameCorrection): Result<NameCorrection> {
        val docId = correction.id.ifBlank { "nc_${UUID.randomUUID().toString().take(12)}" }
        val finalCorr = correction.copy(id = docId)
        dao.upsertNameCorrection(finalCorr.toEntity())
        syncEngine.pushDocument(
            "name_corrections",
            docId,
            finalCorr.toFirestoreMap(true),
            finalCorr.toFirestoreMap(false)
        )
        return Result.success(finalCorr)
    }

    suspend fun reviewNameCorrection(
        correction: NameCorrection,
        approved: Boolean,
        reviewerName: String,
        reviewNote: String
    ): Result<Unit> {
        val updated = correction.copy(
            status = if (approved) ApprovalStatus.APPROVED.name else ApprovalStatus.REJECTED.name,
            reviewedBy = reviewerName,
            reviewNote = reviewNote
        )
        dao.upsertNameCorrection(updated.toEntity())
        syncEngine.pushDocument(
            "name_corrections",
            updated.id,
            updated.toFirestoreMap(true),
            updated.toFirestoreMap(false)
        )
        if (approved) {
            dao.getAccountById(correction.studentAccountId)?.toDomain()?.let { student ->
                upsertAccount(student.copy(fullName = correction.requestedName))
            }
        }
        return Result.success(Unit)
    }

    suspend fun upsertBook(book: LibraryBook): Result<LibraryBook> {
        val docId = book.id.ifBlank { "bk_${UUID.randomUUID().toString().take(12)}" }
        val finalBook = book.copy(id = docId)
        dao.upsertLibraryBook(finalBook.toEntity())
        syncEngine.pushDocument(
            "library_books",
            docId,
            finalBook.toFirestoreMap(true),
            finalBook.toFirestoreMap(false)
        )
        return Result.success(finalBook)
    }

    suspend fun deleteBook(bookId: String): Result<Unit> {
        dao.deleteLibraryBookById(bookId)
        return syncEngine.deleteDocument("library_books", bookId)
    }

    suspend fun clearAllLibraryBooks(): Result<Int> {
        val localIds = dao.getAllLibraryBookIds()
        dao.clearLibraryBooks()
        return syncEngine.deleteAllDocumentsInCollection("library_books", localIds)
    }

    suspend fun requestBookLoan(loan: LibraryLoan): Result<LibraryLoan> {
        val docId = loan.id.ifBlank { "ln_${UUID.randomUUID().toString().take(12)}" }
        val finalLoan = loan.copy(id = docId)
        dao.upsertLibraryLoan(finalLoan.toEntity())
        syncEngine.pushDocument(
            "library_loans",
            docId,
            finalLoan.toFirestoreMap(true),
            finalLoan.toFirestoreMap(false)
        )
        return Result.success(finalLoan)
    }

    suspend fun updateLoanStatus(
        loan: LibraryLoan,
        newStatus: LoanStatus,
        handledBy: String,
        todayKey: String,
        dueDateKey: String = ""
    ): Result<Unit> {
        val prevStatus = LoanStatus.fromRaw(loan.status)
        val updated = loan.copy(
            status = newStatus.name,
            handledBy = handledBy,
            borrowDateKey = if (newStatus == LoanStatus.BORROWED) todayKey else loan.borrowDateKey,
            dueDateKey = dueDateKey.ifBlank { loan.dueDateKey },
            returnDateKey = if (newStatus == LoanStatus.RETURNED) todayKey else loan.returnDateKey
        )
        dao.upsertLibraryLoan(updated.toEntity())
        syncEngine.pushDocument(
            "library_loans",
            updated.id,
            updated.toFirestoreMap(true),
            updated.toFirestoreMap(false)
        )

        // Update stock cleanly
        dao.getLibraryBookById(loan.bookId)?.toDomain()?.let { book ->
            val newAvail = when {
                newStatus == LoanStatus.BORROWED && prevStatus != LoanStatus.BORROWED ->
                    (book.availableStock - 1).coerceAtLeast(0L)
                newStatus == LoanStatus.RETURNED && prevStatus == LoanStatus.BORROWED ->
                    (book.availableStock + 1).coerceAtMost(book.totalStock)
                else -> book.availableStock
            }
            if (newAvail != book.availableStock) {
                upsertBook(book.copy(availableStock = newAvail))
            }
        }

        // Sync to student's G7KAIH Gemar Belajar when borrowed!
        if (newStatus == LoanStatus.BORROWED) {
            syncLibraryActivityToG7kaih(
                studentAccountId = loan.studentAccountId,
                userId = loan.userId,
                studentName = loan.studentName,
                className = loan.className,
                dateKey = todayKey,
                note = "Meminjam buku perpustakaan: ${loan.bookTitle}"
            )
        }
        return Result.success(Unit)
    }

    suspend fun recordLibraryVisit(visit: LibraryVisit): Result<LibraryVisit> {
        val docId = visit.id.ifBlank { "lv_${UUID.randomUUID().toString().take(12)}" }
        val finalVisit = visit.copy(id = docId)
        dao.upsertLibraryVisit(finalVisit.toEntity())
        syncEngine.pushDocument(
            "library_visits",
            docId,
            finalVisit.toFirestoreMap(true),
            finalVisit.toFirestoreMap(false)
        )
        syncLibraryActivityToG7kaih(
            studentAccountId = finalVisit.studentAccountId,
            userId = finalVisit.userId,
            studentName = finalVisit.studentName,
            className = finalVisit.className,
            dateKey = finalVisit.dateKey,
            note = finalVisit.activityNote.ifBlank { "Kunjungan perpustakaan sekolah (${finalVisit.visitTime})" }
        )
        return Result.success(finalVisit)
    }

    suspend fun deleteLibraryVisit(visitId: String): Result<Unit> {
        dao.deleteLibraryVisitById(visitId)
        return syncEngine.deleteDocument("library_visits", visitId)
    }

    suspend fun deleteLibraryVisitsByStudent(studentAccountId: String): Result<Int> {
        val localIds = dao.getLibraryVisitIdsByStudentId(studentAccountId)
        dao.deleteLibraryVisitsByStudentId(studentAccountId)
        return syncEngine.deleteDocumentsWhere(
            collection = "library_visits",
            field = "studentAccountId",
            value = studentAccountId,
            fallbackLocalIds = localIds
        )
    }

    suspend fun clearAllLibraryVisits(): Result<Int> {
        val localIds = dao.getAllLibraryVisitIds()
        dao.clearLibraryVisits()
        return syncEngine.deleteAllDocumentsInCollection("library_visits", localIds)
    }

    private suspend fun syncLibraryActivityToG7kaih(
        studentAccountId: String,
        userId: String,
        studentName: String,
        className: String,
        dateKey: String,
        note: String
    ) {
        val logId = "${dateKey}_${studentAccountId}"
        val existing = dao.getG7kaihLogById(logId)?.toDomain() ?: G7kaihLog(
            id = logId,
            userId = userId,
            studentAccountId = studentAccountId,
            studentName = studentName,
            className = className,
            dateKey = dateKey
        )
        val mergedNote = if (existing.belajarNote.isBlank()) note else "${existing.belajarNote}; $note"
        saveG7kaihLog(
            existing.copy(
                gemarBelajarDone = true,
                libraryAutoSynced = true,
                belajarNote = mergedNote.take(380)
            )
        )
    }

    suspend fun sendMessage(message: SchoolMessage): Result<SchoolMessage> {
        val docId = message.id.ifBlank { "msg_${UUID.randomUUID().toString().take(12)}" }
        val finalMsg = message.copy(id = docId)
        dao.upsertMessage(finalMsg.toEntity())
        syncEngine.pushDocument(
            "messages",
            docId,
            finalMsg.toFirestoreMap(true),
            finalMsg.toFirestoreMap(false)
        )
        return Result.success(finalMsg)
    }

    suspend fun markMessageAsRead(message: SchoolMessage, accountId: String): Result<Unit> {
        if (message.readByAccountIds.contains(accountId)) return Result.success(Unit)
        val updated = message.copy(readByAccountIds = (message.readByAccountIds + accountId).distinct().take(500))
        dao.upsertMessage(updated.toEntity())
        return syncEngine.pushDocument(
            "messages",
            updated.id,
            updated.toFirestoreMap(true),
            updated.toFirestoreMap(false)
        )
    }

    suspend fun recordDeviceScanEvent(event: DeviceScanEvent): Result<DeviceScanEvent> {
        val docId = event.id.ifBlank { "sc_${UUID.randomUUID().toString().take(12)}" }
        val finalEvent = event.copy(id = docId)
        dao.upsertDeviceScanEvent(finalEvent.toEntity())
        syncEngine.pushDocument(
            "device_scan_events",
            docId,
            finalEvent.toFirestoreMap(true),
            finalEvent.toFirestoreMap(false)
        )
        return Result.success(finalEvent)
    }

    suspend fun clearAttendanceHistory() {
        val localIds = dao.getAllAttendanceIds()
        dao.clearAttendance()
        syncEngine.archiveCache.clearAttendanceInAllArchives()
        syncEngine.deleteAllDocumentsInCollection("attendance", localIds)
    }

    suspend fun clearG7kaihHistory() {
        val localIds = dao.getAllG7kaihLogIds()
        dao.clearG7kaihLogs()
        syncEngine.archiveCache.clearG7kaihInAllArchives()
        syncEngine.deleteAllDocumentsInCollection("g7kaih_logs", localIds)
    }

    suspend fun resetAllAppData(bootstrapEmail: String) {
        dao.clearAttendance()
        dao.clearG7kaihLogs()
        dao.clearLeaveRequests()
        dao.clearNameCorrections()
        dao.clearLibraryBooks()
        dao.clearLibraryLoans()
        dao.clearLibraryVisits()
        dao.clearMessages()
        dao.clearDeviceScanEvents()
        dao.clearPendingSync()
        syncEngine.archiveCache.clearAll()
        dao.deleteAllAccountsExceptBootstrap(bootstrapEmail)
        dao.upsertConfig(SchoolConfig(bootstrapAdminEmail = bootstrapEmail).toEntity())
    }
}
