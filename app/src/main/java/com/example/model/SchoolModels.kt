package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    ADMIN("Admin Sekolah"),
    WALI_KELAS("Wali Kelas"),
    GURU_BK("Guru BK"),
    PERPUSTAKAAN("Perpustakaan"),
    SISWA("Siswa");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: SISWA
    }
}

enum class AttendanceStatus(val label: String) {
    HADIR("Hadir"),
    TERLAMBAT("Terlambat"),
    IZIN("Izin"),
    SAKIT("Sakit"),
    DISPENSASI("Dispensasi"),
    ALPHA("Alpha");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: HADIR
    }
}

enum class LeaveType(val label: String) {
    IZIN("Izin"),
    SAKIT("Sakit"),
    DISPENSASI("Dispensasi");

    companion object {
        fun fromRaw(raw: String?): LeaveType =
            entries.firstOrNull { it.name == raw } ?: IZIN
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING("Menunggu"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class LoanStatus(val label: String) {
    REQUESTED("Diajukan"),
    APPROVED("Disetujui"),
    BORROWED("Dipinjam"),
    RETURNED("Dikembalikan"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): LoanStatus =
            entries.firstOrNull { it.name == raw } ?: REQUESTED
    }
}

enum class ScannerSource(val label: String) {
    CLOUD_BRIDGE("Cloud Bridge"),
    WEBHOOK_LAN("Webhook LAN"),
    HTTP_POLL("HTTP Polling LAN"),
    WEBSOCKET("WebSocket"),
    USB_HID("USB / HID / Bluetooth");

    companion object {
        fun fromRaw(raw: String?): ScannerSource =
            entries.firstOrNull { it.name == raw } ?: CLOUD_BRIDGE
    }
}

enum class MessageTargetType(val label: String) {
    ALL("Semua Siswa"),
    CLASS("Per Kelas"),
    STUDENT("Siswa Tertentu");

    companion object {
        fun fromRaw(raw: String?): MessageTargetType =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

enum class CorrectionDocType(val label: String) {
    KK("Kartu Keluarga (KK)"),
    AKTE_KELAHIRAN("Akte Kelahiran");

    companion object {
        fun fromRaw(raw: String?): CorrectionDocType =
            entries.firstOrNull { it.name == raw } ?: KK
    }
}

@Keep
@IgnoreExtraProperties
data class SchoolConfig(
    @DocumentId val id: String = "main",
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
    val healthyMenuOptions: List<String> = listOf(
        "Nasi + Sayur Bayam + Tempe Goreng",
        "Nasi + Ikan Goreng + Tumis Kangkung",
        "Nasi + Telur Dadar + Sup Wortel",
        "Buah Pisang / Pepaya Segar",
        "Susu Putih / Air Mineral"
    ),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "bootstrapAdminEmail" to bootstrapAdminEmail,
            "schoolName" to schoolName,
            "latitude" to latitude,
            "longitude" to longitude,
            "geofenceRadiusMeters" to geofenceRadiusMeters,
            "checkInStart" to checkInStart,
            "checkInEnd" to checkInEnd,
            "checkOutStart" to checkOutStart,
            "checkOutEnd" to checkOutEnd,
            "dzuhurAttendanceEnabled" to dzuhurAttendanceEnabled,
            "prayerRegion" to prayerRegion,
            "subuhTime" to subuhTime,
            "dzuhurTime" to dzuhurTime,
            "asharTime" to asharTime,
            "maghribTime" to maghribTime,
            "isyaTime" to isyaTime,
            "subuhEndTime" to subuhEndTime,
            "dzuhurEndTime" to dzuhurEndTime,
            "asharEndTime" to asharEndTime,
            "maghribEndTime" to maghribEndTime,
            "isyaEndTime" to isyaEndTime,
            "ibadahTimeLockEnabled" to ibadahTimeLockEnabled,
            "nonIslamIbadahStart" to nonIslamIbadahStart,
            "nonIslamIbadahEnd" to nonIslamIbadahEnd,
            "nonIslamTimeLockEnabled" to nonIslamTimeLockEnabled,
            "bangunPagiStart" to bangunPagiStart,
            "bangunPagiEnd" to bangunPagiEnd,
            "makanPagiStart" to makanPagiStart,
            "makanPagiEnd" to makanPagiEnd,
            "makanPagiTimeLockEnabled" to makanPagiTimeLockEnabled,
            "makanSiangStart" to makanSiangStart,
            "makanSiangEnd" to makanSiangEnd,
            "makanSiangTimeLockEnabled" to makanSiangTimeLockEnabled,
            "makanMalamStart" to makanMalamStart,
            "makanMalamEnd" to makanMalamEnd,
            "makanMalamTimeLockEnabled" to makanMalamTimeLockEnabled,
            "tidurCepatStart" to tidurCepatStart,
            "tidurCepatEnd" to tidurCepatEnd,
            "g7kaihTimeLockEnabled" to g7kaihTimeLockEnabled,
            "g7kaihReminderEnabled" to g7kaihReminderEnabled,
            "g7kaihMorningAlarmTime" to g7kaihMorningAlarmTime,
            "g7kaihNightAlarmTime" to g7kaihNightAlarmTime,
            "driveBridgeUrl" to driveBridgeUrl.trim().take(300),
            "driveBridgeSecret" to driveBridgeSecret.trim().take(128),
            "healthyMenuOptions" to healthyMenuOptions.take(40),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class Account(
    @DocumentId val id: String = "",
    val email: String = "",
    val username: String = "",
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val fullName: String = "",
    val role: String = UserRole.SISWA.name,
    val nisnOrNip: String = "",
    val className: String = "",
    val religion: String = "Islam",
    val active: Boolean = true,
    val mustChangeCredentials: Boolean = false,
    val googleLinked: Boolean = false,
    val linkedUid: String = "",
    val faceEmbeddingCsv: String = "",
    val faceSampleCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole get() = UserRole.fromRaw(role)

    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "email" to email.trim().lowercase(),
            "username" to username.trim(),
            "passwordHash" to passwordHash,
            "passwordSalt" to passwordSalt,
            "fullName" to fullName.trim(),
            "role" to role,
            "nisnOrNip" to nisnOrNip.trim(),
            "className" to className.trim(),
            "religion" to religion.trim().ifBlank { "Islam" },
            "active" to active,
            "mustChangeCredentials" to mustChangeCredentials,
            "googleLinked" to googleLinked,
            "linkedUid" to linkedUid,
            "faceEmbeddingCsv" to faceEmbeddingCsv,
            "faceSampleCount" to faceSampleCount,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentAccountId: String = "",
    val studentName: String = "",
    val studentNisn: String = "",
    val className: String = "",
    val dateKey: String = "",
    val checkInTime: String = "",
    val checkInMethod: String = "",
    val checkInLat: Double = 0.0,
    val checkInLng: Double = 0.0,
    val checkInInGeofence: Boolean = false,
    val checkOutTime: String = "",
    val checkOutMethod: String = "",
    val dzuhurTime: String = "",
    val dzuhurMethod: String = "",
    val dzuhurRecordedBy: String = "",
    val status: String = AttendanceStatus.HADIR.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId.ifBlank { "unlinked" },
            "studentAccountId" to studentAccountId,
            "studentName" to studentName,
            "studentNisn" to studentNisn,
            "className" to className,
            "dateKey" to dateKey,
            "checkInTime" to checkInTime,
            "checkInMethod" to checkInMethod,
            "checkInLat" to checkInLat,
            "checkInLng" to checkInLng,
            "checkInInGeofence" to checkInInGeofence,
            "checkOutTime" to checkOutTime,
            "checkOutMethod" to checkOutMethod,
            "dzuhurTime" to dzuhurTime,
            "dzuhurMethod" to dzuhurMethod,
            "dzuhurRecordedBy" to dzuhurRecordedBy,
            "status" to status,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class G7kaihLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentAccountId: String = "",
    val studentName: String = "",
    val className: String = "",
    val dateKey: String = "",
    val bangunPagiDone: Boolean = false,
    val bangunPagiTime: String = "",
    val beribadahDone: Boolean = false,
    val religion: String = "Islam",
    val subuhDone: Boolean = false,
    val dzuhurDone: Boolean = false,
    val asharDone: Boolean = false,
    val maghribDone: Boolean = false,
    val isyaDone: Boolean = false,
    val nonIslamNote: String = "",
    val berolahragaDone: Boolean = false,
    val olahragaType: String = "",
    val olahragaTime: String = "",
    val makanSehatDone: Boolean = false,
    val sarapanMenu: String = "",
    val makanSiangMenu: String = "",
    val makanMalamMenu: String = "",
    val gemarBelajarDone: Boolean = false,
    val belajarNote: String = "",
    val libraryAutoSynced: Boolean = false,
    val bermasyarakatDone: Boolean = false,
    val masyarakatNote: String = "",
    val masyarakatPhotoBase64: String = "",
    val tidurCepatDone: Boolean = false,
    val tidurCepatTime: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val completedHabitsCount: Int
        get() = listOf(
            bangunPagiDone,
            beribadahDone,
            berolahragaDone,
            makanSehatDone,
            gemarBelajarDone,
            bermasyarakatDone,
            tidurCepatDone
        ).count { it }

    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId.ifBlank { "unlinked" },
            "studentAccountId" to studentAccountId,
            "studentName" to studentName,
            "className" to className,
            "dateKey" to dateKey,
            "bangunPagiDone" to bangunPagiDone,
            "bangunPagiTime" to bangunPagiTime,
            "beribadahDone" to beribadahDone,
            "religion" to religion,
            "subuhDone" to subuhDone,
            "dzuhurDone" to dzuhurDone,
            "asharDone" to asharDone,
            "maghribDone" to maghribDone,
            "isyaDone" to isyaDone,
            "nonIslamNote" to nonIslamNote,
            "berolahragaDone" to berolahragaDone,
            "olahragaType" to olahragaType,
            "olahragaTime" to olahragaTime,
            "makanSehatDone" to makanSehatDone,
            "sarapanMenu" to sarapanMenu,
            "makanSiangMenu" to makanSiangMenu,
            "makanMalamMenu" to makanMalamMenu,
            "gemarBelajarDone" to gemarBelajarDone,
            "belajarNote" to belajarNote,
            "libraryAutoSynced" to libraryAutoSynced,
            "bermasyarakatDone" to bermasyarakatDone,
            "masyarakatNote" to masyarakatNote,
            "masyarakatPhotoBase64" to masyarakatPhotoBase64,
            "tidurCepatDone" to tidurCepatDone,
            "tidurCepatTime" to tidurCepatTime,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class LeaveRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentAccountId: String = "",
    val studentName: String = "",
    val studentNisn: String = "",
    val className: String = "",
    val type: String = LeaveType.IZIN.name,
    val dateKey: String = "",
    val reason: String = "",
    val attachmentBase64: String = "",
    val status: String = ApprovalStatus.PENDING.name,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId.ifBlank { "unlinked" },
            "studentAccountId" to studentAccountId,
            "studentName" to studentName,
            "studentNisn" to studentNisn,
            "className" to className,
            "type" to type,
            "dateKey" to dateKey,
            "reason" to reason,
            "attachmentBase64" to attachmentBase64,
            "status" to status,
            "reviewedBy" to reviewedBy,
            "reviewNote" to reviewNote,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class NameCorrection(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentAccountId: String = "",
    val currentName: String = "",
    val requestedName: String = "",
    val studentNisn: String = "",
    val className: String = "",
    val documentType: String = CorrectionDocType.KK.name,
    val attachmentBase64: String = "",
    val reason: String = "",
    val status: String = ApprovalStatus.PENDING.name,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId.ifBlank { "unlinked" },
            "studentAccountId" to studentAccountId,
            "currentName" to currentName,
            "requestedName" to requestedName,
            "studentNisn" to studentNisn,
            "className" to className,
            "documentType" to documentType,
            "attachmentBase64" to attachmentBase64,
            "reason" to reason,
            "status" to status,
            "reviewedBy" to reviewedBy,
            "reviewNote" to reviewNote,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryBook(
    @DocumentId val id: String = "",
    val bookCode: String = "",
    val title: String = "",
    val publisher: String = "",
    val category: String = "Umum",
    val totalStock: Long = 1L,
    val availableStock: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "bookCode" to bookCode.trim(),
            "title" to title.trim(),
            "publisher" to publisher.trim(),
            "category" to category.trim(),
            "totalStock" to totalStock,
            "availableStock" to availableStock,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryLoan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookId: String = "",
    val bookCode: String = "",
    val bookTitle: String = "",
    val studentAccountId: String = "",
    val studentName: String = "",
    val studentNisn: String = "",
    val className: String = "",
    val status: String = LoanStatus.REQUESTED.name,
    val borrowDateKey: String = "",
    val dueDateKey: String = "",
    val returnDateKey: String = "",
    val handledBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId.ifBlank { "unlinked" },
            "bookId" to bookId,
            "bookCode" to bookCode,
            "bookTitle" to bookTitle,
            "studentAccountId" to studentAccountId,
            "studentName" to studentName,
            "studentNisn" to studentNisn,
            "className" to className,
            "status" to status,
            "borrowDateKey" to borrowDateKey,
            "dueDateKey" to dueDateKey,
            "returnDateKey" to returnDateKey,
            "handledBy" to handledBy,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class LibraryVisit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentAccountId: String = "",
    val studentName: String = "",
    val studentNisn: String = "",
    val className: String = "",
    val dateKey: String = "",
    val visitTime: String = "",
    val activityNote: String = "",
    val recordedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to userId.ifBlank { "unlinked" },
            "studentAccountId" to studentAccountId,
            "studentName" to studentName,
            "studentNisn" to studentNisn,
            "className" to className,
            "dateKey" to dateKey,
            "visitTime" to visitTime,
            "activityNote" to activityNote,
            "recordedBy" to recordedBy,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class SchoolMessage(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val senderName: String = "",
    val senderRole: String = "",
    val targetType: String = MessageTargetType.ALL.name,
    val targetAccountId: String = "",
    val targetClassName: String = "",
    val readByAccountIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "title" to title,
            "body" to body,
            "senderName" to senderName,
            "senderRole" to senderRole,
            "targetType" to targetType,
            "targetAccountId" to targetAccountId,
            "targetClassName" to targetClassName,
            "readByAccountIds" to readByAccountIds.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class DeviceScanEvent(
    @DocumentId val id: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val scanSource: String = ScannerSource.CLOUD_BRIDGE.name,
    val studentNisn: String = "",
    val studentName: String = "",
    val direction: String = "AUTO",
    val confidence: Double = 0.0,
    val processed: Boolean = false,
    val dateKey: String = "",
    val scanTime: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "deviceId" to deviceId,
            "deviceName" to deviceName,
            "scanSource" to scanSource,
            "studentNisn" to studentNisn,
            "studentName" to studentName,
            "direction" to direction,
            "confidence" to confidence,
            "processed" to processed,
            "dateKey" to dateKey,
            "scanTime" to scanTime,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) {
            map["createdAt"] = createdAt ?: FieldValue.serverTimestamp()
        }
        return map
    }
}
