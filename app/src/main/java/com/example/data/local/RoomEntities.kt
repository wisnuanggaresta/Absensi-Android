package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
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
import org.json.JSONArray

@Entity(tableName = "school_config")
data class SchoolConfigEntity(
    @PrimaryKey val id: String = "main",
    val bootstrapAdminEmail: String = "smpnegeri3ponggok@gmail.com",
    val schoolName: String = "UPT SMPN 3 Ponggok",
    val latitude: Double = -8.0238,
    val longitude: Double = 112.1419,
    val geofenceRadiusMeters: Double = 150.0,
    val checkInStart: String = "06:00",
    val checkInEnd: String = "07:30",
    val checkOutStart: String = "13:00",
    val checkOutEnd: String = "16:00",
    val dzuhurAttendanceEnabled: Boolean = true,
    val prayerRegion: String = "Kab. Blitar / Jawa Timur (WIB)",
    val subuhTime: String = "04:15",
    val dzuhurTime: String = "11:45",
    val asharTime: String = "15:05",
    val maghribTime: String = "17:50",
    val isyaTime: String = "19:00",
    val subuhEndTime: String = "05:30",
    val dzuhurEndTime: String = "14:55",
    val asharEndTime: String = "17:40",
    val maghribEndTime: String = "18:55",
    val isyaEndTime: String = "23:59",
    val ibadahTimeLockEnabled: Boolean = true,
    val nonIslamIbadahStart: String = "05:00",
    val nonIslamIbadahEnd: String = "21:00",
    val nonIslamTimeLockEnabled: Boolean = true,
    val bangunPagiStart: String = "04:00",
    val bangunPagiEnd: String = "06:00",
    val makanPagiStart: String = "05:30",
    val makanPagiEnd: String = "08:30",
    val makanPagiTimeLockEnabled: Boolean = true,
    val makanSiangStart: String = "11:30",
    val makanSiangEnd: String = "14:00",
    val makanSiangTimeLockEnabled: Boolean = true,
    val makanMalamStart: String = "18:00",
    val makanMalamEnd: String = "20:30",
    val makanMalamTimeLockEnabled: Boolean = true,
    val tidurCepatStart: String = "20:30",
    val tidurCepatEnd: String = "22:00",
    val g7kaihTimeLockEnabled: Boolean = true,
    val g7kaihReminderEnabled: Boolean = true,
    val g7kaihMorningAlarmTime: String = "04:30",
    val g7kaihNightAlarmTime: String = "21:00",
    val driveBridgeUrl: String = "",
    val driveBridgeSecret: String = "",
    val healthyMenuJson: String = "[]",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): SchoolConfig {
        val menus = try {
            val arr = JSONArray(healthyMenuJson)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            SchoolConfig().healthyMenuOptions
        }
        return SchoolConfig(
            id = id,
            bootstrapAdminEmail = bootstrapAdminEmail,
            schoolName = schoolName,
            latitude = latitude,
            longitude = longitude,
            geofenceRadiusMeters = geofenceRadiusMeters,
            checkInStart = checkInStart,
            checkInEnd = checkInEnd,
            checkOutStart = checkOutStart,
            checkOutEnd = checkOutEnd,
            dzuhurAttendanceEnabled = dzuhurAttendanceEnabled,
            prayerRegion = prayerRegion,
            subuhTime = subuhTime,
            dzuhurTime = dzuhurTime,
            asharTime = asharTime,
            maghribTime = maghribTime,
            isyaTime = isyaTime,
            subuhEndTime = subuhEndTime,
            dzuhurEndTime = dzuhurEndTime,
            asharEndTime = asharEndTime,
            maghribEndTime = maghribEndTime,
            isyaEndTime = isyaEndTime,
            ibadahTimeLockEnabled = ibadahTimeLockEnabled,
            nonIslamIbadahStart = nonIslamIbadahStart,
            nonIslamIbadahEnd = nonIslamIbadahEnd,
            nonIslamTimeLockEnabled = nonIslamTimeLockEnabled,
            bangunPagiStart = bangunPagiStart,
            bangunPagiEnd = bangunPagiEnd,
            makanPagiStart = makanPagiStart,
            makanPagiEnd = makanPagiEnd,
            makanPagiTimeLockEnabled = makanPagiTimeLockEnabled,
            makanSiangStart = makanSiangStart,
            makanSiangEnd = makanSiangEnd,
            makanSiangTimeLockEnabled = makanSiangTimeLockEnabled,
            makanMalamStart = makanMalamStart,
            makanMalamEnd = makanMalamEnd,
            makanMalamTimeLockEnabled = makanMalamTimeLockEnabled,
            tidurCepatStart = tidurCepatStart,
            tidurCepatEnd = tidurCepatEnd,
            g7kaihTimeLockEnabled = g7kaihTimeLockEnabled,
            g7kaihReminderEnabled = g7kaihReminderEnabled,
            g7kaihMorningAlarmTime = g7kaihMorningAlarmTime,
            g7kaihNightAlarmTime = g7kaihNightAlarmTime,
            driveBridgeUrl = driveBridgeUrl,
            driveBridgeSecret = driveBridgeSecret,
            healthyMenuOptions = menus
        )
    }
}

fun SchoolConfig.toEntity(): SchoolConfigEntity = SchoolConfigEntity(
    id = id.ifBlank { "main" },
    bootstrapAdminEmail = bootstrapAdminEmail,
    schoolName = schoolName,
    latitude = latitude,
    longitude = longitude,
    geofenceRadiusMeters = geofenceRadiusMeters,
    checkInStart = checkInStart,
    checkInEnd = checkInEnd,
    checkOutStart = checkOutStart,
    checkOutEnd = checkOutEnd,
    dzuhurAttendanceEnabled = dzuhurAttendanceEnabled,
    prayerRegion = prayerRegion,
    subuhTime = subuhTime,
    dzuhurTime = dzuhurTime,
    asharTime = asharTime,
    maghribTime = maghribTime,
    isyaTime = isyaTime,
    subuhEndTime = subuhEndTime,
    dzuhurEndTime = dzuhurEndTime,
    asharEndTime = asharEndTime,
    maghribEndTime = maghribEndTime,
    isyaEndTime = isyaEndTime,
    ibadahTimeLockEnabled = ibadahTimeLockEnabled,
    nonIslamIbadahStart = nonIslamIbadahStart,
    nonIslamIbadahEnd = nonIslamIbadahEnd,
    nonIslamTimeLockEnabled = nonIslamTimeLockEnabled,
    bangunPagiStart = bangunPagiStart,
    bangunPagiEnd = bangunPagiEnd,
    makanPagiStart = makanPagiStart,
    makanPagiEnd = makanPagiEnd,
    makanPagiTimeLockEnabled = makanPagiTimeLockEnabled,
    makanSiangStart = makanSiangStart,
    makanSiangEnd = makanSiangEnd,
    makanSiangTimeLockEnabled = makanSiangTimeLockEnabled,
    makanMalamStart = makanMalamStart,
    makanMalamEnd = makanMalamEnd,
    makanMalamTimeLockEnabled = makanMalamTimeLockEnabled,
    tidurCepatStart = tidurCepatStart,
    tidurCepatEnd = tidurCepatEnd,
    g7kaihTimeLockEnabled = g7kaihTimeLockEnabled,
    g7kaihReminderEnabled = g7kaihReminderEnabled,
    g7kaihMorningAlarmTime = g7kaihMorningAlarmTime,
    g7kaihNightAlarmTime = g7kaihNightAlarmTime,
    driveBridgeUrl = driveBridgeUrl.trim(),
    driveBridgeSecret = driveBridgeSecret.trim(),
    healthyMenuJson = JSONArray(healthyMenuOptions).toString(),
    updatedAtMillis = System.currentTimeMillis()
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val email: String,
    val username: String,
    val passwordHash: String,
    val passwordSalt: String,
    val fullName: String,
    val role: String,
    val nisnOrNip: String,
    val className: String,
    val religion: String,
    val active: Boolean,
    val mustChangeCredentials: Boolean,
    val googleLinked: Boolean,
    val linkedUid: String,
    val faceEmbeddingCsv: String,
    val faceSampleCount: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): Account = Account(
        id = id,
        email = email,
        username = username,
        passwordHash = passwordHash,
        passwordSalt = passwordSalt,
        fullName = fullName,
        role = role,
        nisnOrNip = nisnOrNip,
        className = className,
        religion = religion,
        active = active,
        mustChangeCredentials = mustChangeCredentials,
        googleLinked = googleLinked,
        linkedUid = linkedUid,
        faceEmbeddingCsv = faceEmbeddingCsv,
        faceSampleCount = faceSampleCount
    )
}

fun Account.toEntity(): AccountEntity = AccountEntity(
    id = id,
    email = email.trim().lowercase(),
    username = username.trim(),
    passwordHash = passwordHash,
    passwordSalt = passwordSalt,
    fullName = fullName.trim(),
    role = role,
    nisnOrNip = nisnOrNip.trim(),
    className = className.trim(),
    religion = religion.trim().ifBlank { "Islam" },
    active = active,
    mustChangeCredentials = mustChangeCredentials,
    googleLinked = googleLinked,
    linkedUid = linkedUid,
    faceEmbeddingCsv = faceEmbeddingCsv,
    faceSampleCount = faceSampleCount
)

@Entity(tableName = "attendance")
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentAccountId: String,
    val studentName: String,
    val studentNisn: String,
    val className: String,
    val dateKey: String,
    val checkInTime: String,
    val checkInMethod: String,
    val checkInLat: Double,
    val checkInLng: Double,
    val checkInInGeofence: Boolean,
    val checkOutTime: String,
    val checkOutMethod: String,
    val dzuhurTime: String,
    val dzuhurMethod: String,
    val dzuhurRecordedBy: String,
    val status: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): AttendanceRecord = AttendanceRecord(
        id = id,
        userId = userId,
        studentAccountId = studentAccountId,
        studentName = studentName,
        studentNisn = studentNisn,
        className = className,
        dateKey = dateKey,
        checkInTime = checkInTime,
        checkInMethod = checkInMethod,
        checkInLat = checkInLat,
        checkInLng = checkInLng,
        checkInInGeofence = checkInInGeofence,
        checkOutTime = checkOutTime,
        checkOutMethod = checkOutMethod,
        dzuhurTime = dzuhurTime,
        dzuhurMethod = dzuhurMethod,
        dzuhurRecordedBy = dzuhurRecordedBy,
        status = status
    )
}

fun AttendanceRecord.toEntity(): AttendanceEntity = AttendanceEntity(
    id = id,
    userId = userId,
    studentAccountId = studentAccountId,
    studentName = studentName,
    studentNisn = studentNisn,
    className = className,
    dateKey = dateKey,
    checkInTime = checkInTime,
    checkInMethod = checkInMethod,
    checkInLat = checkInLat,
    checkInLng = checkInLng,
    checkInInGeofence = checkInInGeofence,
    checkOutTime = checkOutTime,
    checkOutMethod = checkOutMethod,
    dzuhurTime = dzuhurTime,
    dzuhurMethod = dzuhurMethod,
    dzuhurRecordedBy = dzuhurRecordedBy,
    status = status
)

@Entity(tableName = "g7kaih_logs")
data class G7kaihLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentAccountId: String,
    val studentName: String,
    val className: String,
    val dateKey: String,
    val bangunPagiDone: Boolean,
    val bangunPagiTime: String,
    val beribadahDone: Boolean,
    val religion: String,
    val subuhDone: Boolean,
    val dzuhurDone: Boolean,
    val asharDone: Boolean,
    val maghribDone: Boolean,
    val isyaDone: Boolean,
    val nonIslamNote: String,
    val berolahragaDone: Boolean,
    val olahragaType: String,
    val olahragaTime: String,
    val makanSehatDone: Boolean,
    val sarapanMenu: String,
    val makanSiangMenu: String,
    val makanMalamMenu: String,
    val gemarBelajarDone: Boolean,
    val belajarNote: String,
    val libraryAutoSynced: Boolean,
    val bermasyarakatDone: Boolean,
    val masyarakatNote: String,
    val masyarakatPhotoBase64: String,
    val tidurCepatDone: Boolean,
    val tidurCepatTime: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): G7kaihLog = G7kaihLog(
        id = id,
        userId = userId,
        studentAccountId = studentAccountId,
        studentName = studentName,
        className = className,
        dateKey = dateKey,
        bangunPagiDone = bangunPagiDone,
        bangunPagiTime = bangunPagiTime,
        beribadahDone = beribadahDone,
        religion = religion,
        subuhDone = subuhDone,
        dzuhurDone = dzuhurDone,
        asharDone = asharDone,
        maghribDone = maghribDone,
        isyaDone = isyaDone,
        nonIslamNote = nonIslamNote,
        berolahragaDone = berolahragaDone,
        olahragaType = olahragaType,
        olahragaTime = olahragaTime,
        makanSehatDone = makanSehatDone,
        sarapanMenu = sarapanMenu,
        makanSiangMenu = makanSiangMenu,
        makanMalamMenu = makanMalamMenu,
        gemarBelajarDone = gemarBelajarDone,
        belajarNote = belajarNote,
        libraryAutoSynced = libraryAutoSynced,
        bermasyarakatDone = bermasyarakatDone,
        masyarakatNote = masyarakatNote,
        masyarakatPhotoBase64 = masyarakatPhotoBase64,
        tidurCepatDone = tidurCepatDone,
        tidurCepatTime = tidurCepatTime
    )
}

fun G7kaihLog.toEntity(): G7kaihLogEntity = G7kaihLogEntity(
    id = id,
    userId = userId,
    studentAccountId = studentAccountId,
    studentName = studentName,
    className = className,
    dateKey = dateKey,
    bangunPagiDone = bangunPagiDone,
    bangunPagiTime = bangunPagiTime,
    beribadahDone = beribadahDone,
    religion = religion,
    subuhDone = subuhDone,
    dzuhurDone = dzuhurDone,
    asharDone = asharDone,
    maghribDone = maghribDone,
    isyaDone = isyaDone,
    nonIslamNote = nonIslamNote,
    berolahragaDone = berolahragaDone,
    olahragaType = olahragaType,
    olahragaTime = olahragaTime,
    makanSehatDone = makanSehatDone,
    sarapanMenu = sarapanMenu,
    makanSiangMenu = makanSiangMenu,
    makanMalamMenu = makanMalamMenu,
    gemarBelajarDone = gemarBelajarDone,
    belajarNote = belajarNote,
    libraryAutoSynced = libraryAutoSynced,
    bermasyarakatDone = bermasyarakatDone,
    masyarakatNote = masyarakatNote,
    masyarakatPhotoBase64 = masyarakatPhotoBase64,
    tidurCepatDone = tidurCepatDone,
    tidurCepatTime = tidurCepatTime
)

@Entity(tableName = "leave_requests")
data class LeaveRequestEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentAccountId: String,
    val studentName: String,
    val studentNisn: String,
    val className: String,
    val type: String,
    val dateKey: String,
    val reason: String,
    val attachmentBase64: String,
    val status: String,
    val reviewedBy: String,
    val reviewNote: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): LeaveRequest = LeaveRequest(
        id = id,
        userId = userId,
        studentAccountId = studentAccountId,
        studentName = studentName,
        studentNisn = studentNisn,
        className = className,
        type = type,
        dateKey = dateKey,
        reason = reason,
        attachmentBase64 = attachmentBase64,
        status = status,
        reviewedBy = reviewedBy,
        reviewNote = reviewNote
    )
}

fun LeaveRequest.toEntity(): LeaveRequestEntity = LeaveRequestEntity(
    id = id,
    userId = userId,
    studentAccountId = studentAccountId,
    studentName = studentName,
    studentNisn = studentNisn,
    className = className,
    type = type,
    dateKey = dateKey,
    reason = reason,
    attachmentBase64 = attachmentBase64,
    status = status,
    reviewedBy = reviewedBy,
    reviewNote = reviewNote
)

@Entity(tableName = "name_corrections")
data class NameCorrectionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentAccountId: String,
    val currentName: String,
    val requestedName: String,
    val studentNisn: String,
    val className: String,
    val documentType: String,
    val attachmentBase64: String,
    val reason: String,
    val status: String,
    val reviewedBy: String,
    val reviewNote: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): NameCorrection = NameCorrection(
        id = id,
        userId = userId,
        studentAccountId = studentAccountId,
        currentName = currentName,
        requestedName = requestedName,
        studentNisn = studentNisn,
        className = className,
        documentType = documentType,
        attachmentBase64 = attachmentBase64,
        reason = reason,
        status = status,
        reviewedBy = reviewedBy,
        reviewNote = reviewNote
    )
}

fun NameCorrection.toEntity(): NameCorrectionEntity = NameCorrectionEntity(
    id = id,
    userId = userId,
    studentAccountId = studentAccountId,
    currentName = currentName,
    requestedName = requestedName,
    studentNisn = studentNisn,
    className = className,
    documentType = documentType,
    attachmentBase64 = attachmentBase64,
    reason = reason,
    status = status,
    reviewedBy = reviewedBy,
    reviewNote = reviewNote
)

@Entity(tableName = "library_books")
data class LibraryBookEntity(
    @PrimaryKey val id: String,
    val bookCode: String,
    val title: String,
    val publisher: String,
    val category: String,
    val totalStock: Long,
    val availableStock: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): LibraryBook = LibraryBook(
        id = id,
        bookCode = bookCode,
        title = title,
        publisher = publisher,
        category = category,
        totalStock = totalStock,
        availableStock = availableStock
    )
}

fun LibraryBook.toEntity(): LibraryBookEntity = LibraryBookEntity(
    id = id,
    bookCode = bookCode,
    title = title,
    publisher = publisher,
    category = category,
    totalStock = totalStock,
    availableStock = availableStock
)

@Entity(tableName = "library_loans")
data class LibraryLoanEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val bookId: String,
    val bookCode: String,
    val bookTitle: String,
    val studentAccountId: String,
    val studentName: String,
    val studentNisn: String,
    val className: String,
    val status: String,
    val borrowDateKey: String,
    val dueDateKey: String,
    val returnDateKey: String,
    val handledBy: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): LibraryLoan = LibraryLoan(
        id = id,
        userId = userId,
        bookId = bookId,
        bookCode = bookCode,
        bookTitle = bookTitle,
        studentAccountId = studentAccountId,
        studentName = studentName,
        studentNisn = studentNisn,
        className = className,
        status = status,
        borrowDateKey = borrowDateKey,
        dueDateKey = dueDateKey,
        returnDateKey = returnDateKey,
        handledBy = handledBy
    )
}

fun LibraryLoan.toEntity(): LibraryLoanEntity = LibraryLoanEntity(
    id = id,
    userId = userId,
    bookId = bookId,
    bookCode = bookCode,
    bookTitle = bookTitle,
    studentAccountId = studentAccountId,
    studentName = studentName,
    studentNisn = studentNisn,
    className = className,
    status = status,
    borrowDateKey = borrowDateKey,
    dueDateKey = dueDateKey,
    returnDateKey = returnDateKey,
    handledBy = handledBy
)

@Entity(tableName = "library_visits")
data class LibraryVisitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val studentAccountId: String,
    val studentName: String,
    val studentNisn: String,
    val className: String,
    val dateKey: String,
    val visitTime: String,
    val activityNote: String,
    val recordedBy: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): LibraryVisit = LibraryVisit(
        id = id,
        userId = userId,
        studentAccountId = studentAccountId,
        studentName = studentName,
        studentNisn = studentNisn,
        className = className,
        dateKey = dateKey,
        visitTime = visitTime,
        activityNote = activityNote,
        recordedBy = recordedBy
    )
}

fun LibraryVisit.toEntity(): LibraryVisitEntity = LibraryVisitEntity(
    id = id,
    userId = userId,
    studentAccountId = studentAccountId,
    studentName = studentName,
    studentNisn = studentNisn,
    className = className,
    dateKey = dateKey,
    visitTime = visitTime,
    activityNote = activityNote,
    recordedBy = recordedBy
)

@Entity(tableName = "messages")
data class SchoolMessageEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val senderName: String,
    val senderRole: String,
    val targetType: String,
    val targetAccountId: String,
    val targetClassName: String,
    val readByJson: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): SchoolMessage {
        val readers = try {
            val arr = JSONArray(readByJson)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
        return SchoolMessage(
            id = id,
            title = title,
            body = body,
            senderName = senderName,
            senderRole = senderRole,
            targetType = targetType,
            targetAccountId = targetAccountId,
            targetClassName = targetClassName,
            readByAccountIds = readers
        )
    }
}

fun SchoolMessage.toEntity(): SchoolMessageEntity = SchoolMessageEntity(
    id = id,
    title = title,
    body = body,
    senderName = senderName,
    senderRole = senderRole,
    targetType = targetType,
    targetAccountId = targetAccountId,
    targetClassName = targetClassName,
    readByJson = JSONArray(readByAccountIds).toString()
)

@Entity(tableName = "device_scan_events")
data class DeviceScanEventEntity(
    @PrimaryKey val id: String,
    val deviceId: String,
    val deviceName: String,
    val scanSource: String,
    val studentNisn: String,
    val studentName: String,
    val direction: String,
    val confidence: Double,
    val processed: Boolean,
    val dateKey: String,
    val scanTime: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun toDomain(): DeviceScanEvent = DeviceScanEvent(
        id = id,
        deviceId = deviceId,
        deviceName = deviceName,
        scanSource = scanSource,
        studentNisn = studentNisn,
        studentName = studentName,
        direction = direction,
        confidence = confidence,
        processed = processed,
        dateKey = dateKey,
        scanTime = scanTime
    )
}

fun DeviceScanEvent.toEntity(): DeviceScanEventEntity = DeviceScanEventEntity(
    id = id,
    deviceId = deviceId,
    deviceName = deviceName,
    scanSource = scanSource,
    studentNisn = studentNisn,
    studentName = studentName,
    direction = direction,
    confidence = confidence,
    processed = processed,
    dateKey = dateKey,
    scanTime = scanTime
)

@Entity(tableName = "pending_sync")
data class PendingSyncEntity(
    @PrimaryKey val key: String, // "${collectionName}:${documentId}"
    val collectionName: String,
    val documentId: String,
    val operation: String, // "UPSERT" | "DELETE"
    val createdAtMillis: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String = ""
)

@Entity(tableName = "local_session")
data class LocalSessionEntity(
    @PrimaryKey val id: Int = 1,
    val accountId: String,
    val isGoogleAuthenticated: Boolean
)
