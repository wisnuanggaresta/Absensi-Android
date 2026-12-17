package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SchoolDao {
    // School Config
    @Query("SELECT * FROM school_config WHERE id = 'main' LIMIT 1")
    fun observeConfig(): Flow<SchoolConfigEntity?>

    @Query("SELECT * FROM school_config WHERE id = 'main' LIMIT 1")
    suspend fun getConfigOnce(): SchoolConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(entity: SchoolConfigEntity)

    // Accounts
    @Query("SELECT * FROM accounts ORDER BY fullName ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getAccountByEmail(email: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE LOWER(username) = LOWER(:username) LIMIT 1")
    suspend fun getAccountByUsername(username: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE nisnOrNip = :nisn LIMIT 1")
    suspend fun getAccountByNisn(nisn: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccounts(accounts: List<AccountEntity>)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccountById(id: String)

    @Query("DELETE FROM accounts WHERE email != :bootstrapEmail")
    suspend fun deleteAllAccountsExceptBootstrap(bootstrapEmail: String)

    // Attendance
    @Query("SELECT * FROM attendance ORDER BY dateKey DESC, checkInTime DESC")
    fun observeAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE id = :id LIMIT 1")
    suspend fun getAttendanceById(id: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendances(records: List<AttendanceEntity>)

    @Query("SELECT * FROM attendance WHERE dateKey < :beforeDateKey")
    suspend fun getAttendanceBefore(beforeDateKey: String): List<AttendanceEntity>

    @Query("DELETE FROM attendance WHERE dateKey < :beforeDateKey AND ('attendance:' || id) NOT IN (SELECT `key` FROM pending_sync)")
    suspend fun pruneAttendanceBefore(beforeDateKey: String)

    @Query("DELETE FROM attendance WHERE id = :id")
    suspend fun deleteAttendanceById(id: String)

    @Query("DELETE FROM attendance WHERE studentAccountId = :studentId")
    suspend fun deleteAttendanceByStudentId(studentId: String)

    @Query("SELECT id FROM attendance WHERE studentAccountId = :studentId")
    suspend fun getAttendanceIdsByStudentId(studentId: String): List<String>

    @Query("SELECT id FROM attendance")
    suspend fun getAllAttendanceIds(): List<String>

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    // G7KAIH
    @Query("SELECT * FROM g7kaih_logs ORDER BY dateKey DESC")
    fun observeG7kaihLogs(): Flow<List<G7kaihLogEntity>>

    @Query("SELECT * FROM g7kaih_logs WHERE id = :id LIMIT 1")
    suspend fun getG7kaihLogById(id: String): G7kaihLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertG7kaihLog(log: G7kaihLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertG7kaihLogs(logs: List<G7kaihLogEntity>)

    @Query("SELECT * FROM g7kaih_logs WHERE dateKey < :beforeDateKey")
    suspend fun getG7kaihLogsBefore(beforeDateKey: String): List<G7kaihLogEntity>

    @Query("DELETE FROM g7kaih_logs WHERE dateKey < :beforeDateKey AND ('g7kaih_logs:' || id) NOT IN (SELECT `key` FROM pending_sync)")
    suspend fun pruneG7kaihLogsBefore(beforeDateKey: String)

    @Query("DELETE FROM g7kaih_logs WHERE id = :id")
    suspend fun deleteG7kaihLogById(id: String)

    @Query("DELETE FROM g7kaih_logs WHERE studentAccountId = :studentId")
    suspend fun deleteG7kaihLogsByStudentId(studentId: String)

    @Query("SELECT id FROM g7kaih_logs WHERE studentAccountId = :studentId")
    suspend fun getG7kaihLogIdsByStudentId(studentId: String): List<String>

    @Query("SELECT id FROM g7kaih_logs")
    suspend fun getAllG7kaihLogIds(): List<String>

    @Query("DELETE FROM g7kaih_logs")
    suspend fun clearG7kaihLogs()

    // Leave Requests
    @Query("SELECT * FROM leave_requests ORDER BY dateKey DESC, updatedAtMillis DESC")
    fun observeLeaveRequests(): Flow<List<LeaveRequestEntity>>

    @Query("SELECT * FROM leave_requests WHERE id = :id LIMIT 1")
    suspend fun getLeaveRequestById(id: String): LeaveRequestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaveRequest(item: LeaveRequestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaveRequests(items: List<LeaveRequestEntity>)

    @Query("SELECT * FROM leave_requests WHERE dateKey < :beforeDateKey")
    suspend fun getLeaveRequestsBefore(beforeDateKey: String): List<LeaveRequestEntity>

    @Query("DELETE FROM leave_requests WHERE dateKey < :beforeDateKey AND ('leave_requests:' || id) NOT IN (SELECT `key` FROM pending_sync)")
    suspend fun pruneLeaveRequestsBefore(beforeDateKey: String)

    @Query("DELETE FROM leave_requests")
    suspend fun clearLeaveRequests()

    // Name Corrections
    @Query("SELECT * FROM name_corrections ORDER BY updatedAtMillis DESC")
    fun observeNameCorrections(): Flow<List<NameCorrectionEntity>>

    @Query("SELECT * FROM name_corrections WHERE id = :id LIMIT 1")
    suspend fun getNameCorrectionById(id: String): NameCorrectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNameCorrection(item: NameCorrectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNameCorrections(items: List<NameCorrectionEntity>)

    @Query("DELETE FROM name_corrections")
    suspend fun clearNameCorrections()

    // Library Books
    @Query("SELECT * FROM library_books ORDER BY title ASC")
    fun observeLibraryBooks(): Flow<List<LibraryBookEntity>>

    @Query("SELECT * FROM library_books WHERE id = :id LIMIT 1")
    suspend fun getLibraryBookById(id: String): LibraryBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryBook(item: LibraryBookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryBooks(items: List<LibraryBookEntity>)

    @Query("DELETE FROM library_books WHERE id = :id")
    suspend fun deleteLibraryBookById(id: String)

    @Query("SELECT id FROM library_books")
    suspend fun getAllLibraryBookIds(): List<String>

    @Query("DELETE FROM library_books")
    suspend fun clearLibraryBooks()

    // Library Loans
    @Query("SELECT * FROM library_loans ORDER BY updatedAtMillis DESC")
    fun observeLibraryLoans(): Flow<List<LibraryLoanEntity>>

    @Query("SELECT * FROM library_loans WHERE id = :id LIMIT 1")
    suspend fun getLibraryLoanById(id: String): LibraryLoanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryLoan(item: LibraryLoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryLoans(items: List<LibraryLoanEntity>)

    @Query("DELETE FROM library_loans")
    suspend fun clearLibraryLoans()

    // Library Visits
    @Query("SELECT * FROM library_visits ORDER BY dateKey DESC, visitTime DESC")
    fun observeLibraryVisits(): Flow<List<LibraryVisitEntity>>

    @Query("SELECT * FROM library_visits WHERE id = :id LIMIT 1")
    suspend fun getLibraryVisitById(id: String): LibraryVisitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryVisit(item: LibraryVisitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibraryVisits(items: List<LibraryVisitEntity>)

    @Query("DELETE FROM library_visits WHERE id = :id")
    suspend fun deleteLibraryVisitById(id: String)

    @Query("DELETE FROM library_visits WHERE studentAccountId = :studentId")
    suspend fun deleteLibraryVisitsByStudentId(studentId: String)

    @Query("SELECT id FROM library_visits WHERE studentAccountId = :studentId")
    suspend fun getLibraryVisitIdsByStudentId(studentId: String): List<String>

    @Query("SELECT id FROM library_visits")
    suspend fun getAllLibraryVisitIds(): List<String>

    @Query("DELETE FROM library_visits")
    suspend fun clearLibraryVisits()

    // Messages
    @Query("SELECT * FROM messages ORDER BY updatedAtMillis DESC")
    fun observeMessages(): Flow<List<SchoolMessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id LIMIT 1")
    suspend fun getMessageById(id: String): SchoolMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(item: SchoolMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(items: List<SchoolMessageEntity>)

    @Query("DELETE FROM messages")
    suspend fun clearMessages()

    // Device Scan Events
    @Query("SELECT * FROM device_scan_events ORDER BY updatedAtMillis DESC")
    fun observeDeviceScanEvents(): Flow<List<DeviceScanEventEntity>>

    @Query("SELECT * FROM device_scan_events WHERE id = :id LIMIT 1")
    suspend fun getDeviceScanEventById(id: String): DeviceScanEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceScanEvent(item: DeviceScanEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceScanEvents(items: List<DeviceScanEventEntity>)

    @Query("DELETE FROM device_scan_events")
    suspend fun clearDeviceScanEvents()

    // Pending Sync Queue
    @Query("SELECT * FROM pending_sync ORDER BY createdAtMillis ASC")
    fun observePendingSync(): Flow<List<PendingSyncEntity>>

    @Query("SELECT * FROM pending_sync ORDER BY createdAtMillis ASC")
    suspend fun getPendingSyncOnce(): List<PendingSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueSync(item: PendingSyncEntity)

    @Query("DELETE FROM pending_sync WHERE `key` = :key")
    suspend fun deleteSyncByKey(key: String)

    @Query("DELETE FROM pending_sync")
    suspend fun clearPendingSync()

    // Local Session
    @Query("SELECT * FROM local_session WHERE id = 1 LIMIT 1")
    suspend fun getLocalSession(): LocalSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLocalSession(session: LocalSessionEntity)

    @Query("DELETE FROM local_session")
    suspend fun clearLocalSession()
}
