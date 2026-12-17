package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class PrayerPreset(
    val regionName: String,
    val subuh: String,
    val dzuhur: String,
    val ashar: String,
    val maghrib: String,
    val isya: String,
    val subuhEnd: String = "05:30",
    val dzuhurEnd: String = "14:55",
    val asharEnd: String = "17:40",
    val maghribEnd: String = "18:55",
    val isyaEnd: String = "23:59"
)

object TimeAndLocationUtils {
    val WIB_PRAYER_PRESETS = listOf(
        PrayerPreset("Kab. Blitar / Jawa Timur (WIB)", "04:15", "11:45", "15:05", "17:50", "19:00", "05:30", "14:55", "17:40", "18:55", "23:59"),
        PrayerPreset("Kota Malang / Batu (WIB)", "04:14", "11:43", "15:03", "17:48", "18:59", "05:29", "14:53", "17:38", "18:54", "23:59"),
        PrayerPreset("Kota Surabaya (WIB)", "04:12", "11:41", "15:01", "17:46", "18:57", "05:27", "14:51", "17:36", "18:52", "23:59"),
        PrayerPreset("DI Yogyakarta / Solo (WIB)", "04:20", "11:50", "15:10", "17:55", "19:05", "05:35", "15:00", "17:45", "19:00", "23:59"),
        PrayerPreset("DKI Jakarta / Jawa Barat (WIB)", "04:35", "12:00", "15:20", "18:02", "19:12", "05:50", "15:10", "17:52", "19:07", "23:59")
    )

    fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).let {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }

    fun currentMonthKey(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun previousMonthKeys(count: Int = 6): List<String> {
        val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
        return (1..count).map { offset ->
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, -offset)
            fmt.format(cal.time)
        }
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val year = parts[0]
        val monthName = when (parts[1].toIntOrNull()) {
            1 -> "Januari"
            2 -> "Februari"
            3 -> "Maret"
            4 -> "April"
            5 -> "Mei"
            6 -> "Juni"
            7 -> "Juli"
            8 -> "Agustus"
            9 -> "September"
            10 -> "Oktober"
            11 -> "November"
            12 -> "Desember"
            else -> parts[1]
        }
        return "$monthName $year"
    }

    fun isInCurrentMonth(dateKey: String, monthKey: String = currentMonthKey()): Boolean =
        dateKey.startsWith(monthKey)

    fun nowTimeHHmm(): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date())

    fun plusDaysDateKey(days: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun isMondayToFriday(): Boolean {
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return dow in Calendar.MONDAY..Calendar.FRIDAY
    }

    fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun isTimeInRange(nowHHmm: String, startHHmm: String, endHHmm: String): Boolean {
        val now = parseMinutes(nowHHmm) ?: return true
        val start = parseMinutes(startHHmm) ?: return true
        val end = parseMinutes(endHHmm) ?: return true
        return if (start <= end) {
            now in start..end
        } else {
            now >= start || now <= end
        }
    }

    fun resolveAutoAttendanceDirection(nowHHmm: String, config: com.example.model.SchoolConfig): String {
        val now = parseMinutes(nowHHmm) ?: return "DATANG"
        val checkOutStart = parseMinutes(config.checkOutStart) ?: (13 * 60)
        return if (now >= checkOutStart) "PULANG" else "DATANG"
    }

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Location? {
        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val tokenSource = CancellationTokenSource()
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token).await()
                ?: client.lastLocation.await()
        } catch (_: Exception) {
            null
        }
    }
}
