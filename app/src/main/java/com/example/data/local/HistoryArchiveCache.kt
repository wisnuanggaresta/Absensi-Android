package com.example.data.local

import android.content.Context
import com.example.model.AttendanceRecord
import com.example.model.G7kaihLog
import com.example.model.LeaveRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class ArchivedMonthData(
    val monthKey: String,
    val attendance: List<AttendanceRecord> = emptyList(),
    val g7kaihLogs: List<G7kaihLog> = emptyList(),
    val leaveRequests: List<LeaveRequest> = emptyList(),
    val cachedAtMillis: Long = 0L
)

/**
 * Compressed disk cache for previous months' attendance, G7KAIH, and leave records.
 * Stored as GZIP-compressed JSON per month under app internal filesDir/history_archive.
 */
class HistoryArchiveCache(context: Context) {
    private val archiveDir = File(context.filesDir, "history_archive").apply { mkdirs() }

    private fun fileForMonth(monthKey: String): File {
        val safe = monthKey.replace(Regex("[^0-9\\-]"), "")
        return File(archiveDir, "month_${safe}.json.gz")
    }

    suspend fun listCachedMonths(): List<String> = withContext(Dispatchers.IO) {
        archiveDir.listFiles()
            ?.mapNotNull { f ->
                val name = f.name
                if (name.startsWith("month_") && name.endsWith(".json.gz")) {
                    name.removePrefix("month_").removeSuffix(".json.gz")
                } else null
            }
            ?.sortedDescending()
            ?: emptyList()
    }

    suspend fun hasMonthCache(monthKey: String): Boolean = withContext(Dispatchers.IO) {
        val f = fileForMonth(monthKey)
        f.exists() && f.length() > 0L
    }

    suspend fun loadMonth(monthKey: String): ArchivedMonthData = withContext(Dispatchers.IO) {
        val file = fileForMonth(monthKey)
        if (!file.exists() || file.length() == 0L) {
            return@withContext ArchivedMonthData(monthKey = monthKey)
        }
        return@withContext try {
            val jsonText = GZIPInputStream(file.inputStream()).bufferedReader(Charsets.UTF_8).use { it.readText() }
            deserializeFromJsonString(monthKey, jsonText, file.lastModified())
        } catch (_: Exception) {
            ArchivedMonthData(monthKey = monthKey)
        }
    }

    fun deserializeFromJsonString(
        monthKey: String,
        jsonText: String,
        fallbackTimestamp: Long = System.currentTimeMillis()
    ): ArchivedMonthData {
        return try {
            val root = JSONObject(jsonText)
            val attArr = root.optJSONArray("attendance") ?: JSONArray()
            val g7Arr = root.optJSONArray("g7kaihLogs") ?: JSONArray()
            val lvArr = root.optJSONArray("leaveRequests") ?: JSONArray()

            val attendance = buildList {
                for (i in 0 until attArr.length()) {
                    add(parseAttendance(attArr.getJSONObject(i)))
                }
            }.sortedByDescending { it.dateKey }

            val g7 = buildList {
                for (i in 0 until g7Arr.length()) {
                    add(parseG7kaih(g7Arr.getJSONObject(i)))
                }
            }.sortedByDescending { it.dateKey }

            val leaves = buildList {
                for (i in 0 until lvArr.length()) {
                    add(parseLeave(lvArr.getJSONObject(i)))
                }
            }.sortedByDescending { it.dateKey }

            ArchivedMonthData(
                monthKey = monthKey,
                attendance = attendance,
                g7kaihLogs = g7,
                leaveRequests = leaves,
                cachedAtMillis = root.optLong("cachedAtMillis", fallbackTimestamp)
            )
        } catch (_: Exception) {
            ArchivedMonthData(monthKey = monthKey)
        }
    }

    fun serializeToJsonString(data: ArchivedMonthData): String {
        val root = JSONObject().apply {
            put("monthKey", data.monthKey)
            put("cachedAtMillis", if (data.cachedAtMillis > 0L) data.cachedAtMillis else System.currentTimeMillis())
            put("attendance", JSONArray().apply { data.attendance.forEach { put(serializeAttendance(it)) } })
            put("g7kaihLogs", JSONArray().apply { data.g7kaihLogs.forEach { put(serializeG7kaih(it)) } })
            put("leaveRequests", JSONArray().apply { data.leaveRequests.forEach { put(serializeLeave(it)) } })
        }
        return root.toString()
    }

    fun buildAttendanceCsv(data: ArchivedMonthData): String {
        if (data.attendance.isEmpty()) return ""
        val sb = StringBuilder()
        sb.appendLine("Tanggal,NISN,Nama Siswa,Kelas,Jam Datang,Metode Datang,Jam Pulang,Shalat Dzuhur,Status")
        data.attendance.forEach { rec ->
            fun csv(v: String): String = "\"${v.replace("\"", "\"\"")}\""
            sb.appendLine(
                listOf(
                    csv(rec.dateKey),
                    csv(rec.studentNisn),
                    csv(rec.studentName),
                    csv(rec.className),
                    csv(rec.checkInTime.ifBlank { "-" }),
                    csv(rec.checkInMethod.ifBlank { "-" }),
                    csv(rec.checkOutTime.ifBlank { "-" }),
                    csv(rec.dzuhurTime.ifBlank { "-" }),
                    csv(rec.status)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun saveMonth(data: ArchivedMonthData) = withContext(Dispatchers.IO) {
        val jsonText = serializeToJsonString(data)
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gzip ->
            gzip.write(jsonText.toByteArray(Charsets.UTF_8))
        }
        fileForMonth(data.monthKey).writeBytes(baos.toByteArray())
    }

    suspend fun mergeRecords(
        attendance: List<AttendanceRecord>,
        g7kaihLogs: List<G7kaihLog>,
        leaveRequests: List<LeaveRequest>
    ) = withContext(Dispatchers.IO) {
        val monthKeys = (
            attendance.mapNotNull { it.dateKey.take(7).takeIf { m -> m.length == 7 } } +
                g7kaihLogs.mapNotNull { it.dateKey.take(7).takeIf { m -> m.length == 7 } } +
                leaveRequests.mapNotNull { it.dateKey.take(7).takeIf { m -> m.length == 7 } }
            ).distinct()

        for (month in monthKeys) {
            val existing = loadMonth(month)
            val attMap = existing.attendance.associateBy { it.id }.toMutableMap()
            attendance.filter { it.dateKey.startsWith(month) }.forEach { attMap[it.id] = it }

            val g7Map = existing.g7kaihLogs.associateBy { it.id }.toMutableMap()
            g7kaihLogs.filter { it.dateKey.startsWith(month) }.forEach { g7Map[it.id] = it }

            val lvMap = existing.leaveRequests.associateBy { it.id }.toMutableMap()
            leaveRequests.filter { it.dateKey.startsWith(month) }.forEach { lvMap[it.id] = it }

            saveMonth(
                ArchivedMonthData(
                    monthKey = month,
                    attendance = attMap.values.sortedByDescending { it.dateKey },
                    g7kaihLogs = g7Map.values.sortedByDescending { it.dateKey },
                    leaveRequests = lvMap.values.sortedByDescending { it.dateKey },
                    cachedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun removeAttendanceRecord(id: String, dateKey: String) = withContext(Dispatchers.IO) {
        val monthKey = dateKey.take(7)
        val targets = if (monthKey.length == 7 && hasMonthCache(monthKey)) listOf(monthKey) else listCachedMonths()
        for (m in targets) {
            val data = loadMonth(m)
            val filtered = data.attendance.filterNot { it.id == id }
            if (filtered.size != data.attendance.size) {
                saveMonth(data.copy(attendance = filtered, cachedAtMillis = System.currentTimeMillis()))
            }
        }
    }

    suspend fun updateAttendanceInArchiveIfExists(record: AttendanceRecord) = withContext(Dispatchers.IO) {
        val monthKey = record.dateKey.take(7)
        if (monthKey.length != 7 || !hasMonthCache(monthKey)) return@withContext
        val data = loadMonth(monthKey)
        val idx = data.attendance.indexOfFirst { it.id == record.id }
        if (idx >= 0) {
            val updated = data.attendance.toMutableList().apply { set(idx, record) }
            saveMonth(data.copy(attendance = updated, cachedAtMillis = System.currentTimeMillis()))
        }
    }

    suspend fun removeG7kaihLog(id: String, dateKey: String) = withContext(Dispatchers.IO) {
        val monthKey = dateKey.take(7)
        val targets = if (monthKey.length == 7 && hasMonthCache(monthKey)) listOf(monthKey) else listCachedMonths()
        for (m in targets) {
            val data = loadMonth(m)
            val filtered = data.g7kaihLogs.filterNot { it.id == id }
            if (filtered.size != data.g7kaihLogs.size) {
                saveMonth(data.copy(g7kaihLogs = filtered, cachedAtMillis = System.currentTimeMillis()))
            }
        }
    }

    suspend fun removeStudentRecords(
        studentAccountId: String,
        removeAttendance: Boolean,
        removeG7kaih: Boolean
    ) = withContext(Dispatchers.IO) {
        for (m in listCachedMonths()) {
            val data = loadMonth(m)
            val nextAtt = if (removeAttendance) {
                data.attendance.filterNot { it.studentAccountId == studentAccountId }
            } else data.attendance
            val nextG7 = if (removeG7kaih) {
                data.g7kaihLogs.filterNot { it.studentAccountId == studentAccountId }
            } else data.g7kaihLogs
            if (nextAtt.size != data.attendance.size || nextG7.size != data.g7kaihLogs.size) {
                saveMonth(
                    data.copy(
                        attendance = nextAtt,
                        g7kaihLogs = nextG7,
                        cachedAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    suspend fun clearAttendanceInAllArchives() = withContext(Dispatchers.IO) {
        for (m in listCachedMonths()) {
            val data = loadMonth(m)
            if (data.attendance.isNotEmpty()) {
                saveMonth(data.copy(attendance = emptyList(), cachedAtMillis = System.currentTimeMillis()))
            }
        }
    }

    suspend fun clearG7kaihInAllArchives() = withContext(Dispatchers.IO) {
        for (m in listCachedMonths()) {
            val data = loadMonth(m)
            if (data.g7kaihLogs.isNotEmpty()) {
                saveMonth(data.copy(g7kaihLogs = emptyList(), cachedAtMillis = System.currentTimeMillis()))
            }
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        archiveDir.listFiles()?.forEach { it.delete() }
    }

    private fun serializeAttendance(r: AttendanceRecord): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("userId", r.userId)
        put("studentAccountId", r.studentAccountId)
        put("studentName", r.studentName)
        put("studentNisn", r.studentNisn)
        put("className", r.className)
        put("dateKey", r.dateKey)
        put("checkInTime", r.checkInTime)
        put("checkInMethod", r.checkInMethod)
        put("checkInLat", r.checkInLat)
        put("checkInLng", r.checkInLng)
        put("checkInInGeofence", r.checkInInGeofence)
        put("checkOutTime", r.checkOutTime)
        put("checkOutMethod", r.checkOutMethod)
        put("dzuhurTime", r.dzuhurTime)
        put("dzuhurMethod", r.dzuhurMethod)
        put("dzuhurRecordedBy", r.dzuhurRecordedBy)
        put("status", r.status)
    }

    private fun parseAttendance(o: JSONObject): AttendanceRecord = AttendanceRecord(
        id = o.optString("id"),
        userId = o.optString("userId"),
        studentAccountId = o.optString("studentAccountId"),
        studentName = o.optString("studentName"),
        studentNisn = o.optString("studentNisn"),
        className = o.optString("className"),
        dateKey = o.optString("dateKey"),
        checkInTime = o.optString("checkInTime"),
        checkInMethod = o.optString("checkInMethod"),
        checkInLat = o.optDouble("checkInLat", 0.0),
        checkInLng = o.optDouble("checkInLng", 0.0),
        checkInInGeofence = o.optBoolean("checkInInGeofence", false),
        checkOutTime = o.optString("checkOutTime"),
        checkOutMethod = o.optString("checkOutMethod"),
        dzuhurTime = o.optString("dzuhurTime"),
        dzuhurMethod = o.optString("dzuhurMethod"),
        dzuhurRecordedBy = o.optString("dzuhurRecordedBy"),
        status = o.optString("status", "HADIR")
    )

    private fun serializeG7kaih(l: G7kaihLog): JSONObject = JSONObject().apply {
        put("id", l.id)
        put("userId", l.userId)
        put("studentAccountId", l.studentAccountId)
        put("studentName", l.studentName)
        put("className", l.className)
        put("dateKey", l.dateKey)
        put("bangunPagiDone", l.bangunPagiDone)
        put("bangunPagiTime", l.bangunPagiTime)
        put("beribadahDone", l.beribadahDone)
        put("religion", l.religion)
        put("subuhDone", l.subuhDone)
        put("dzuhurDone", l.dzuhurDone)
        put("asharDone", l.asharDone)
        put("maghribDone", l.maghribDone)
        put("isyaDone", l.isyaDone)
        put("nonIslamNote", l.nonIslamNote)
        put("berolahragaDone", l.berolahragaDone)
        put("olahragaType", l.olahragaType)
        put("olahragaTime", l.olahragaTime)
        put("makanSehatDone", l.makanSehatDone)
        put("sarapanMenu", l.sarapanMenu)
        put("makanSiangMenu", l.makanSiangMenu)
        put("makanMalamMenu", l.makanMalamMenu)
        put("gemarBelajarDone", l.gemarBelajarDone)
        put("belajarNote", l.belajarNote)
        put("libraryAutoSynced", l.libraryAutoSynced)
        put("bermasyarakatDone", l.bermasyarakatDone)
        put("masyarakatNote", l.masyarakatNote)
        put("masyarakatPhotoBase64", l.masyarakatPhotoBase64)
        put("tidurCepatDone", l.tidurCepatDone)
        put("tidurCepatTime", l.tidurCepatTime)
    }

    private fun parseG7kaih(o: JSONObject): G7kaihLog = G7kaihLog(
        id = o.optString("id"),
        userId = o.optString("userId"),
        studentAccountId = o.optString("studentAccountId"),
        studentName = o.optString("studentName"),
        className = o.optString("className"),
        dateKey = o.optString("dateKey"),
        bangunPagiDone = o.optBoolean("bangunPagiDone", false),
        bangunPagiTime = o.optString("bangunPagiTime"),
        beribadahDone = o.optBoolean("beribadahDone", false),
        religion = o.optString("religion", "Islam"),
        subuhDone = o.optBoolean("subuhDone", false),
        dzuhurDone = o.optBoolean("dzuhurDone", false),
        asharDone = o.optBoolean("asharDone", false),
        maghribDone = o.optBoolean("maghribDone", false),
        isyaDone = o.optBoolean("isyaDone", false),
        nonIslamNote = o.optString("nonIslamNote"),
        berolahragaDone = o.optBoolean("berolahragaDone", false),
        olahragaType = o.optString("olahragaType"),
        olahragaTime = o.optString("olahragaTime"),
        makanSehatDone = o.optBoolean("makanSehatDone", false),
        sarapanMenu = o.optString("sarapanMenu"),
        makanSiangMenu = o.optString("makanSiangMenu"),
        makanMalamMenu = o.optString("makanMalamMenu"),
        gemarBelajarDone = o.optBoolean("gemarBelajarDone", false),
        belajarNote = o.optString("belajarNote"),
        libraryAutoSynced = o.optBoolean("libraryAutoSynced", false),
        bermasyarakatDone = o.optBoolean("bermasyarakatDone", false),
        masyarakatNote = o.optString("masyarakatNote"),
        masyarakatPhotoBase64 = o.optString("masyarakatPhotoBase64"),
        tidurCepatDone = o.optBoolean("tidurCepatDone", false),
        tidurCepatTime = o.optString("tidurCepatTime")
    )

    private fun serializeLeave(r: LeaveRequest): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("userId", r.userId)
        put("studentAccountId", r.studentAccountId)
        put("studentName", r.studentName)
        put("studentNisn", r.studentNisn)
        put("className", r.className)
        put("type", r.type)
        put("dateKey", r.dateKey)
        put("reason", r.reason)
        put("attachmentBase64", r.attachmentBase64)
        put("status", r.status)
        put("reviewedBy", r.reviewedBy)
        put("reviewNote", r.reviewNote)
    }

    private fun parseLeave(o: JSONObject): LeaveRequest = LeaveRequest(
        id = o.optString("id"),
        userId = o.optString("userId"),
        studentAccountId = o.optString("studentAccountId"),
        studentName = o.optString("studentName"),
        studentNisn = o.optString("studentNisn"),
        className = o.optString("className"),
        type = o.optString("type"),
        dateKey = o.optString("dateKey"),
        reason = o.optString("reason"),
        attachmentBase64 = o.optString("attachmentBase64"),
        status = o.optString("status", "PENDING"),
        reviewedBy = o.optString("reviewedBy"),
        reviewNote = o.optString("reviewNote")
    )
}
