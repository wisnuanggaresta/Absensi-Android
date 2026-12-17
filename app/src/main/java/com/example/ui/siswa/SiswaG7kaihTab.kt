package com.example.ui.siswa

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.Account
import com.example.model.G7kaihLog
import com.example.model.SchoolConfig
import com.example.notifications.G7kaihAlarmScheduler
import com.example.ui.components.AttachmentImagePreview
import com.example.ui.components.StatusBadge
import com.example.util.ImageCompressionUtils
import com.example.util.TimeAndLocationUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SiswaG7kaihTab(
    student: Account,
    existingTodayLog: G7kaihLog?,
    schoolConfig: SchoolConfig,
    onUploadPhoto: suspend (String) -> Pair<String, Boolean>,
    onSaveLog: (G7kaihLog) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val todayKey = remember { TimeAndLocationUtils.todayDateKey() }

    val initialLog = remember(student.id, todayKey) {
        existingTodayLog ?: G7kaihLog(
            id = "${todayKey}_${student.id}",
            userId = student.linkedUid.ifBlank { "unlinked" },
            studentAccountId = student.id,
            studentName = student.fullName,
            className = student.className,
            dateKey = todayKey,
            religion = student.religion.ifBlank { "Islam" }
        )
    }

    var bangunDone by remember(student.id, todayKey) { mutableStateOf(initialLog.bangunPagiDone) }
    var bangunTime by remember(student.id, todayKey) {
        mutableStateOf(initialLog.bangunPagiTime.ifBlank { TimeAndLocationUtils.nowTimeHHmm() })
    }

    var subuhDone by remember(student.id, todayKey) { mutableStateOf(initialLog.subuhDone) }
    var dzuhurDone by remember(student.id, todayKey) { mutableStateOf(initialLog.dzuhurDone) }
    var asharDone by remember(student.id, todayKey) { mutableStateOf(initialLog.asharDone) }
    var maghribDone by remember(student.id, todayKey) { mutableStateOf(initialLog.maghribDone) }
    var isyaDone by remember(student.id, todayKey) { mutableStateOf(initialLog.isyaDone) }
    var nonIslamNote by remember(student.id, todayKey) { mutableStateOf(initialLog.nonIslamNote) }
    var nonIslamDone by remember(student.id, todayKey) { mutableStateOf(initialLog.beribadahDone) }

    var olahragaDone by remember(student.id, todayKey) { mutableStateOf(initialLog.berolahragaDone) }
    var olahragaType by remember(student.id, todayKey) { mutableStateOf(initialLog.olahragaType) }
    var olahragaTime by remember(student.id, todayKey) { mutableStateOf(initialLog.olahragaTime.ifBlank { "06:15" }) }

    var makanDone by remember(student.id, todayKey) { mutableStateOf(initialLog.makanSehatDone) }
    var sarapanMenu by remember(student.id, todayKey) { mutableStateOf(initialLog.sarapanMenu) }
    var makanSiangMenu by remember(student.id, todayKey) { mutableStateOf(initialLog.makanSiangMenu) }
    var makanMalamMenu by remember(student.id, todayKey) { mutableStateOf(initialLog.makanMalamMenu) }

    var belajarDone by remember(student.id, todayKey) { mutableStateOf(initialLog.gemarBelajarDone || initialLog.libraryAutoSynced) }
    var belajarNote by remember(student.id, todayKey) { mutableStateOf(initialLog.belajarNote) }

    var masyarakatDone by remember(student.id, todayKey) { mutableStateOf(initialLog.bermasyarakatDone) }
    var masyarakatNote by remember(student.id, todayKey) { mutableStateOf(initialLog.masyarakatNote) }
    var masyarakatPhotoB64 by remember(student.id, todayKey) { mutableStateOf(initialLog.masyarakatPhotoBase64) }

    var tidurDone by remember(student.id, todayKey) { mutableStateOf(initialLog.tidurCepatDone) }
    var tidurTime by remember(student.id, todayKey) { mutableStateOf(initialLog.tidurCepatTime.ifBlank { "21:00" }) }

    var timeLockError by remember { mutableStateOf<String?>(null) }
    var hasUserEdited by remember(student.id, todayKey) { mutableStateOf(false) }
    var hasPendingFlush by remember(student.id, todayKey) { mutableStateOf(false) }
    var lastRealtimeSavedAt by remember { mutableStateOf<String?>(null) }

    var nowHHmm by remember { mutableStateOf(TimeAndLocationUtils.nowTimeHHmm()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowHHmm = TimeAndLocationUtils.nowTimeHHmm()
            delay(20_000)
        }
    }

    val isSubuhOpen = !schoolConfig.ibadahTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.subuhTime, schoolConfig.subuhEndTime)
    val isDzuhurOpen = !schoolConfig.ibadahTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.dzuhurTime, schoolConfig.dzuhurEndTime)
    val isAsharOpen = !schoolConfig.ibadahTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.asharTime, schoolConfig.asharEndTime)
    val isMaghribOpen = !schoolConfig.ibadahTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.maghribTime, schoolConfig.maghribEndTime)
    val isIsyaOpen = !schoolConfig.ibadahTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.isyaTime, schoolConfig.isyaEndTime)
    val isNonIslamIbadahOpen = !schoolConfig.nonIslamTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.nonIslamIbadahStart, schoolConfig.nonIslamIbadahEnd)
    val isMakanPagiOpen = !schoolConfig.makanPagiTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.makanPagiStart, schoolConfig.makanPagiEnd)
    val isMakanSiangOpen = !schoolConfig.makanSiangTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.makanSiangStart, schoolConfig.makanSiangEnd)
    val isMakanMalamOpen = !schoolConfig.makanMalamTimeLockEnabled ||
        TimeAndLocationUtils.isTimeInRange(nowHHmm, schoolConfig.makanMalamStart, schoolConfig.makanMalamEnd)
    val isAnyMakanOpen = isMakanPagiOpen || isMakanSiangOpen || isMakanMalamOpen

    fun notifyTimeLocked(message: String) {
        timeLockError = message
        onFeedback(message)
    }

    // Merge server-side updates (e.g. Wali Kelas Dzuhur scan or Perpustakaan auto-sync)
    LaunchedEffect(existingTodayLog) {
        val srv = existingTodayLog ?: return@LaunchedEffect
        if (!hasUserEdited) {
            bangunDone = srv.bangunPagiDone
            if (srv.bangunPagiTime.isNotBlank()) bangunTime = srv.bangunPagiTime
            subuhDone = srv.subuhDone
            dzuhurDone = srv.dzuhurDone
            asharDone = srv.asharDone
            maghribDone = srv.maghribDone
            isyaDone = srv.isyaDone
            nonIslamNote = srv.nonIslamNote
            nonIslamDone = srv.beribadahDone
            olahragaDone = srv.berolahragaDone
            olahragaType = srv.olahragaType
            if (srv.olahragaTime.isNotBlank()) olahragaTime = srv.olahragaTime
            makanDone = srv.makanSehatDone
            sarapanMenu = srv.sarapanMenu
            makanSiangMenu = srv.makanSiangMenu
            makanMalamMenu = srv.makanMalamMenu
            belajarDone = srv.gemarBelajarDone || srv.libraryAutoSynced
            belajarNote = srv.belajarNote
            masyarakatDone = srv.bermasyarakatDone
            masyarakatNote = srv.masyarakatNote
            masyarakatPhotoB64 = srv.masyarakatPhotoBase64
            tidurDone = srv.tidurCepatDone
            if (srv.tidurCepatTime.isNotBlank()) tidurTime = srv.tidurCepatTime
        } else {
            if (srv.dzuhurDone) dzuhurDone = true
            if (srv.libraryAutoSynced) {
                belajarDone = true
                if (belajarNote.isBlank() && srv.belajarNote.isNotBlank()) {
                    belajarNote = srv.belajarNote
                }
            }
        }
    }

    val isIslam = student.religion.equals("Islam", ignoreCase = true)
    val computedIbadahDone = if (isIslam) {
        subuhDone || dzuhurDone || asharDone || maghribDone || isyaDone
    } else {
        nonIslamDone
    }

    val completedCount = listOf(
        bangunDone,
        computedIbadahDone,
        olahragaDone,
        makanDone,
        belajarDone,
        masyarakatDone,
        tidurDone
    ).count { it }

    fun buildUpdatedLog(): G7kaihLog = (existingTodayLog ?: initialLog).copy(
        id = "${todayKey}_${student.id}",
        userId = student.linkedUid.ifBlank { "unlinked" },
        studentAccountId = student.id,
        studentName = student.fullName,
        className = student.className,
        dateKey = todayKey,
        bangunPagiDone = bangunDone,
        bangunPagiTime = bangunTime.trim(),
        beribadahDone = computedIbadahDone,
        religion = student.religion.ifBlank { "Islam" },
        subuhDone = subuhDone,
        dzuhurDone = dzuhurDone,
        asharDone = asharDone,
        maghribDone = maghribDone,
        isyaDone = isyaDone,
        nonIslamNote = nonIslamNote.trim(),
        berolahragaDone = olahragaDone,
        olahragaType = olahragaType.trim(),
        olahragaTime = olahragaTime.trim(),
        makanSehatDone = makanDone,
        sarapanMenu = sarapanMenu.trim(),
        makanSiangMenu = makanSiangMenu.trim(),
        makanMalamMenu = makanMalamMenu.trim(),
        gemarBelajarDone = belajarDone,
        belajarNote = belajarNote.trim(),
        bermasyarakatDone = masyarakatDone,
        masyarakatNote = masyarakatNote.trim(),
        masyarakatPhotoBase64 = masyarakatPhotoB64,
        tidurCepatDone = tidurDone,
        tidurCepatTime = tidurTime.trim()
    )

    // Real-time automatic sync to Room + Firestore with 1.6s debounce to protect Firestore quota
    LaunchedEffect(
        hasUserEdited,
        bangunDone, bangunTime,
        subuhDone, dzuhurDone, asharDone, maghribDone, isyaDone, nonIslamDone, nonIslamNote,
        olahragaDone, olahragaType, olahragaTime,
        makanDone, sarapanMenu, makanSiangMenu, makanMalamMenu,
        belajarDone, belajarNote,
        masyarakatDone, masyarakatNote, masyarakatPhotoB64,
        tidurDone, tidurTime
    ) {
        if (!hasUserEdited) return@LaunchedEffect
        hasPendingFlush = true
        delay(1600)
        if (schoolConfig.g7kaihTimeLockEnabled) {
            if (bangunDone && !TimeAndLocationUtils.isTimeInRange(bangunTime, schoolConfig.bangunPagiStart, schoolConfig.bangunPagiEnd)) {
                timeLockError = "Jam bangun ($bangunTime) harus berada di rentang ${schoolConfig.bangunPagiStart}–${schoolConfig.bangunPagiEnd}."
                bangunDone = false
                hasPendingFlush = false
                return@LaunchedEffect
            }
            if (tidurDone && !TimeAndLocationUtils.isTimeInRange(tidurTime, schoolConfig.tidurCepatStart, schoolConfig.tidurCepatEnd)) {
                timeLockError = "Jam tidur ($tidurTime) harus di rentang ${schoolConfig.tidurCepatStart}–${schoolConfig.tidurCepatEnd}."
                tidurDone = false
                hasPendingFlush = false
                return@LaunchedEffect
            }
        }
        timeLockError = null
        onSaveLog(buildUpdatedLog())
        hasPendingFlush = false
        lastRealtimeSavedAt = TimeAndLocationUtils.nowTimeHHmm()
    }

    val latestPendingLog by rememberUpdatedState(buildUpdatedLog())
    val latestPendingFlag by rememberUpdatedState(hasPendingFlush)
    val latestOnSave by rememberUpdatedState(onSaveLog)
    val latestTimeLockValid by rememberUpdatedState(
        !schoolConfig.g7kaihTimeLockEnabled || (
            (!bangunDone || TimeAndLocationUtils.isTimeInRange(bangunTime, schoolConfig.bangunPagiStart, schoolConfig.bangunPagiEnd)) &&
                (!tidurDone || TimeAndLocationUtils.isTimeInRange(tidurTime, schoolConfig.tidurCepatStart, schoolConfig.tidurCepatEnd))
            )
    )
    DisposableEffect(student.id, todayKey) {
        onDispose {
            if (latestPendingFlag && latestTimeLockValid) {
                latestOnSave(latestPendingLog)
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            ImageCompressionUtils.compressUriToBase64(context, uri)
                .onSuccess { b64 ->
                    val (finalRef, uploadedToDrive) = onUploadPhoto(b64)
                    hasUserEdited = true
                    masyarakatPhotoB64 = finalRef
                    onFeedback(
                        if (uploadedToDrive) "Foto kegiatan disimpan ke Google Drive & dikirim otomatis."
                        else "Foto kegiatan dikompresi (<= 100 KB) & dikirim otomatis."
                    )
                }
                .onFailure { err ->
                    onFeedback(err.message ?: "Gagal memproses foto kegiatan.")
                }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            G7kaihAlarmScheduler.scheduleFromConfig(context, schoolConfig)
            onFeedback("Pengingat & alarm harian G7KAIH diaktifkan.")
        } else {
            onFeedback("Izin notifikasi ditolak; pengingat hanya tampil di aplikasi.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("7 Kebiasaan Anak Indonesia Hebat", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            Text("Tanggal: $todayKey • ${student.fullName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primaryContainer)
                        }
                        StatusBadge("$completedCount / 7", if (completedCount >= 6) "SUCCESS" else "INFO")
                    }
                    LinearProgressIndicator(
                        progress = { completedCount / 7f },
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.CloudDone,
                            contentDescription = "Sinkronisasi Realtime",
                            tint = Color(0xFFCDEEF7),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (lastRealtimeSavedAt != null) {
                                "Terkirim real-time ke database pukul $lastRealtimeSavedAt"
                            } else {
                                "Pencatatan otomatis terkirim real-time ke database"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFCDEEF7)
                        )
                    }
                }
            }
        }

        // 1. Bangun Pagi
        item {
            HabitCard(
                number = 1,
                title = "Bangun Pagi",
                subtitle = "Rentang waktu: ${schoolConfig.bangunPagiStart} – ${schoolConfig.bangunPagiEnd}" +
                    if (schoolConfig.g7kaihTimeLockEnabled) " (Terkunci)" else "",
                icon = Icons.Filled.WbSunny,
                checked = bangunDone,
                onCheckedChange = { wantCheck ->
                    if (wantCheck && schoolConfig.g7kaihTimeLockEnabled &&
                        !TimeAndLocationUtils.isTimeInRange(bangunTime, schoolConfig.bangunPagiStart, schoolConfig.bangunPagiEnd)
                    ) {
                        timeLockError = "Jam bangun ($bangunTime) harus berada di rentang ${schoolConfig.bangunPagiStart}–${schoolConfig.bangunPagiEnd}."
                    } else {
                        timeLockError = null
                        hasUserEdited = true
                        bangunDone = wantCheck
                    }
                }
            ) {
                OutlinedTextField(
                    value = bangunTime,
                    onValueChange = {
                        hasUserEdited = true
                        bangunTime = it
                    },
                    label = { Text("Jam Bangun (HH:mm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("g7_bangun_time_input")
                )
            }
        }

        // 2. Beribadah
        item {
            HabitCard(
                number = 2,
                title = "Beribadah (${student.religion})",
                subtitle = if (isIslam) {
                    "Jadwal: ${schoolConfig.prayerRegion}" +
                        if (schoolConfig.ibadahTimeLockEnabled) " • Terkunci di luar jam shalat ($nowHHmm)" else ""
                } else {
                    "Rentang waktu: ${schoolConfig.nonIslamIbadahStart}–${schoolConfig.nonIslamIbadahEnd}" +
                        if (schoolConfig.nonIslamTimeLockEnabled) " • Terkunci di luar jadwal ($nowHHmm)" else ""
                },
                icon = Icons.Filled.Mosque,
                checked = computedIbadahDone,
                checkboxEnabled = if (isIslam) false else isNonIslamIbadahOpen,
                onLockedAttempt = if (!isIslam) {
                    {
                        notifyTimeLocked("Pencatatan ibadah ${student.religion} terkunci. Hanya dapat diisi pukul ${schoolConfig.nonIslamIbadahStart}–${schoolConfig.nonIslamIbadahEnd}.")
                    }
                } else null,
                onCheckedChange = { checked ->
                    if (!isIslam) {
                        if (!isNonIslamIbadahOpen) {
                            notifyTimeLocked("Pencatatan ibadah ${student.religion} terkunci. Hanya dapat diisi pukul ${schoolConfig.nonIslamIbadahStart}–${schoolConfig.nonIslamIbadahEnd}.")
                        } else {
                            timeLockError = null
                            hasUserEdited = true
                            nonIslamDone = checked
                        }
                    }
                }
            ) {
                if (isIslam) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        PrayerRow(
                            label = "Subuh (${schoolConfig.subuhTime}–${schoolConfig.subuhEndTime})",
                            checked = subuhDone,
                            enabled = isSubuhOpen,
                            showLockStatus = schoolConfig.ibadahTimeLockEnabled,
                            testTag = "g7_prayer_subuh",
                            onLockedTap = {
                                notifyTimeLocked("Pencatatan Shalat Subuh terkunci. Hanya dapat diisi pukul ${schoolConfig.subuhTime}–${schoolConfig.subuhEndTime}.")
                            }
                        ) {
                            timeLockError = null
                            hasUserEdited = true
                            subuhDone = it
                        }
                        PrayerRow(
                            label = "Dzuhur (${schoolConfig.dzuhurTime}–${schoolConfig.dzuhurEndTime})",
                            checked = dzuhurDone,
                            enabled = isDzuhurOpen,
                            showLockStatus = schoolConfig.ibadahTimeLockEnabled,
                            extraBadge = if (existingTodayLog?.dzuhurDone == true) "Scan Wali Kelas" else null,
                            testTag = "g7_prayer_dzuhur",
                            onLockedTap = {
                                notifyTimeLocked("Pencatatan Shalat Dzuhur terkunci. Hanya dapat diisi pukul ${schoolConfig.dzuhurTime}–${schoolConfig.dzuhurEndTime}.")
                            }
                        ) {
                            timeLockError = null
                            hasUserEdited = true
                            dzuhurDone = it
                        }
                        PrayerRow(
                            label = "Ashar (${schoolConfig.asharTime}–${schoolConfig.asharEndTime})",
                            checked = asharDone,
                            enabled = isAsharOpen,
                            showLockStatus = schoolConfig.ibadahTimeLockEnabled,
                            testTag = "g7_prayer_ashar",
                            onLockedTap = {
                                notifyTimeLocked("Pencatatan Shalat Ashar terkunci. Hanya dapat diisi pukul ${schoolConfig.asharTime}–${schoolConfig.asharEndTime}.")
                            }
                        ) {
                            timeLockError = null
                            hasUserEdited = true
                            asharDone = it
                        }
                        PrayerRow(
                            label = "Maghrib (${schoolConfig.maghribTime}–${schoolConfig.maghribEndTime})",
                            checked = maghribDone,
                            enabled = isMaghribOpen,
                            showLockStatus = schoolConfig.ibadahTimeLockEnabled,
                            testTag = "g7_prayer_maghrib",
                            onLockedTap = {
                                notifyTimeLocked("Pencatatan Shalat Maghrib terkunci. Hanya dapat diisi pukul ${schoolConfig.maghribTime}–${schoolConfig.maghribEndTime}.")
                            }
                        ) {
                            timeLockError = null
                            hasUserEdited = true
                            maghribDone = it
                        }
                        PrayerRow(
                            label = "Isya (${schoolConfig.isyaTime}–${schoolConfig.isyaEndTime})",
                            checked = isyaDone,
                            enabled = isIsyaOpen,
                            showLockStatus = schoolConfig.ibadahTimeLockEnabled,
                            testTag = "g7_prayer_isya",
                            onLockedTap = {
                                notifyTimeLocked("Pencatatan Shalat Isya terkunci. Hanya dapat diisi pukul ${schoolConfig.isyaTime}–${schoolConfig.isyaEndTime}.")
                            }
                        ) {
                            timeLockError = null
                            hasUserEdited = true
                            isyaDone = it
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .then(
                                    if (!isNonIslamIbadahOpen) {
                                        Modifier.clickable {
                                            notifyTimeLocked("Pencatatan ibadah ${student.religion} terkunci. Hanya dapat diisi pukul ${schoolConfig.nonIslamIbadahStart}–${schoolConfig.nonIslamIbadahEnd}.")
                                        }
                                    } else {
                                        Modifier
                                    }
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jadwal Ibadah ${student.religion}: ${schoolConfig.nonIslamIbadahStart}–${schoolConfig.nonIslamIbadahEnd}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (schoolConfig.nonIslamTimeLockEnabled) {
                                StatusBadge(
                                    text = if (isNonIslamIbadahOpen) "Buka" else "Terkunci",
                                    tone = if (isNonIslamIbadahOpen) "INFO" else "WARNING"
                                )
                            }
                        }
                        OutlinedTextField(
                            value = nonIslamNote,
                            enabled = isNonIslamIbadahOpen,
                            onValueChange = {
                                if (isNonIslamIbadahOpen) {
                                    timeLockError = null
                                    hasUserEdited = true
                                    nonIslamNote = it
                                }
                            },
                            label = { Text("Catatan Ibadah / Doa Harian") },
                            modifier = Modifier.fillMaxWidth().testTag("g7_non_islam_note_input")
                        )
                    }
                }
            }
        }

        // 3. Berolahraga
        item {
            HabitCard(
                number = 3,
                title = "Berolahraga",
                subtitle = "Catat jenis olahraga dan waktunya",
                icon = Icons.AutoMirrored.Filled.DirectionsRun,
                checked = olahragaDone,
                onCheckedChange = {
                    hasUserEdited = true
                    olahragaDone = it
                }
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = olahragaType,
                        onValueChange = {
                            hasUserEdited = true
                            olahragaType = it
                        },
                        label = { Text("Jenis Olahraga") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = olahragaTime,
                        onValueChange = {
                            hasUserEdited = true
                            olahragaTime = it
                        },
                        label = { Text("Jam / Durasi") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Makan Sehat & Bergizi
        item {
            HabitCard(
                number = 4,
                title = "Makan Sehat & Bergizi",
                subtitle = "Jadwal per makan • Pagi ${schoolConfig.makanPagiStart}–${schoolConfig.makanPagiEnd} • Siang ${schoolConfig.makanSiangStart}–${schoolConfig.makanSiangEnd} • Malam ${schoolConfig.makanMalamStart}–${schoolConfig.makanMalamEnd}",
                icon = Icons.Filled.Restaurant,
                checked = makanDone,
                checkboxEnabled = isAnyMakanOpen,
                onLockedAttempt = {
                    notifyTimeLocked("Semua jadwal Makan Sehat & Bergizi sedang terkunci di luar jam makan (sekarang $nowHHmm).")
                },
                onCheckedChange = { wantCheck ->
                    if (!isAnyMakanOpen) {
                        notifyTimeLocked("Semua jadwal Makan Sehat & Bergizi sedang terkunci di luar jam makan (sekarang $nowHHmm).")
                    } else {
                        timeLockError = null
                        hasUserEdited = true
                        makanDone = wantCheck
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MealSelector(
                        mealTitle = "Makan Pagi (Sarapan)",
                        timeRangeLabel = "${schoolConfig.makanPagiStart}–${schoolConfig.makanPagiEnd}",
                        showLockStatus = schoolConfig.makanPagiTimeLockEnabled,
                        selectedValue = sarapanMenu,
                        options = schoolConfig.healthyMenuOptions,
                        enabled = isMakanPagiOpen,
                        onLockedTap = {
                            notifyTimeLocked("Pencatatan Makan Pagi terkunci. Hanya dapat diisi pukul ${schoolConfig.makanPagiStart}–${schoolConfig.makanPagiEnd}.")
                        }
                    ) {
                        timeLockError = null
                        hasUserEdited = true
                        sarapanMenu = it
                    }
                    MealSelector(
                        mealTitle = "Makan Siang",
                        timeRangeLabel = "${schoolConfig.makanSiangStart}–${schoolConfig.makanSiangEnd}",
                        showLockStatus = schoolConfig.makanSiangTimeLockEnabled,
                        selectedValue = makanSiangMenu,
                        options = schoolConfig.healthyMenuOptions,
                        enabled = isMakanSiangOpen,
                        onLockedTap = {
                            notifyTimeLocked("Pencatatan Makan Siang terkunci. Hanya dapat diisi pukul ${schoolConfig.makanSiangStart}–${schoolConfig.makanSiangEnd}.")
                        }
                    ) {
                        timeLockError = null
                        hasUserEdited = true
                        makanSiangMenu = it
                    }
                    MealSelector(
                        mealTitle = "Makan Malam",
                        timeRangeLabel = "${schoolConfig.makanMalamStart}–${schoolConfig.makanMalamEnd}",
                        showLockStatus = schoolConfig.makanMalamTimeLockEnabled,
                        selectedValue = makanMalamMenu,
                        options = schoolConfig.healthyMenuOptions,
                        enabled = isMakanMalamOpen,
                        onLockedTap = {
                            notifyTimeLocked("Pencatatan Makan Malam terkunci. Hanya dapat diisi pukul ${schoolConfig.makanMalamStart}–${schoolConfig.makanMalamEnd}.")
                        }
                    ) {
                        timeLockError = null
                        hasUserEdited = true
                        makanMalamMenu = it
                    }
                }
            }
        }

        // 5. Gemar Belajar
        item {
            HabitCard(
                number = 5,
                title = "Gemar Belajar",
                subtitle = if (existingTodayLog?.libraryAutoSynced == true) {
                    "Tersinkron otomatis dari Perpustakaan"
                } else {
                    "Catatan belajar atau kunjungan perpus"
                },
                icon = Icons.Filled.AutoStories,
                checked = belajarDone,
                onCheckedChange = {
                    hasUserEdited = true
                    belajarDone = it
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (existingTodayLog?.libraryAutoSynced == true) {
                        StatusBadge("Sinkron Perpustakaan Aktif", "SUCCESS")
                    }
                    OutlinedTextField(
                        value = belajarNote,
                        onValueChange = {
                            hasUserEdited = true
                            belajarNote = it
                        },
                        label = { Text("Materi / Buku yang Dipelajari") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 6. Bermasyarakat
        item {
            HabitCard(
                number = 6,
                title = "Bermasyarakat",
                subtitle = "Aktivitas sosial & foto terkompresi maks. 100 KB",
                icon = Icons.Filled.Diversity3,
                checked = masyarakatDone,
                onCheckedChange = {
                    hasUserEdited = true
                    masyarakatDone = it
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = masyarakatNote,
                        onValueChange = {
                            hasUserEdited = true
                            masyarakatNote = it
                        },
                        label = { Text("Kegiatan Sosial / Gotong Royong") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("g7_pick_social_photo")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (masyarakatPhotoB64.isBlank()) "Unggah Foto Kegiatan (<=100 KB)" else "Ganti Foto Kegiatan")
                    }
                    if (masyarakatPhotoB64.isNotBlank()) {
                        AttachmentImagePreview(
                            source = masyarakatPhotoB64,
                            contentDescription = "Foto Kegiatan Bermasyarakat",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        // 7. Tidur Cepat + Alarm
        item {
            HabitCard(
                number = 7,
                title = "Tidur Cepat",
                subtitle = "Rentang waktu: ${schoolConfig.tidurCepatStart} – ${schoolConfig.tidurCepatEnd}" +
                    if (schoolConfig.g7kaihTimeLockEnabled) " (Terkunci)" else "",
                icon = Icons.Filled.Bedtime,
                checked = tidurDone,
                onCheckedChange = { wantCheck ->
                    if (wantCheck && schoolConfig.g7kaihTimeLockEnabled &&
                        !TimeAndLocationUtils.isTimeInRange(tidurTime, schoolConfig.tidurCepatStart, schoolConfig.tidurCepatEnd)
                    ) {
                        timeLockError = "Jam tidur ($tidurTime) harus di rentang ${schoolConfig.tidurCepatStart}–${schoolConfig.tidurCepatEnd}."
                    } else {
                        timeLockError = null
                        hasUserEdited = true
                        tidurDone = wantCheck
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tidurTime,
                        onValueChange = {
                            hasUserEdited = true
                            tidurTime = it
                        },
                        label = { Text("Jam Tidur Malam (HH:mm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("g7_tidur_time_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Alarm Pagi ${schoolConfig.g7kaihMorningAlarmTime} • Malam ${schoolConfig.g7kaihNightAlarmTime}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    G7kaihAlarmScheduler.scheduleFromConfig(context, schoolConfig)
                                    onFeedback("Jadwal alarm pengingat G7KAIH diperbarui.")
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Alarm")
                        }
                    }
                }
            }
        }

        timeLockError?.let { err ->
            item {
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HabitCard(
    number: Int,
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    checkboxEnabled: Boolean = true,
    onLockedAttempt: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (!checkboxEnabled && onLockedAttempt != null) {
                            Modifier.clickable(onClick = onLockedAttempt)
                        } else {
                            Modifier
                        }
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("$number. $title", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Checkbox(
                    checked = checked,
                    enabled = checkboxEnabled,
                    onCheckedChange = onCheckedChange
                )
            }
            content()
        }
    }
}

@Composable
private fun PrayerRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    showLockStatus: Boolean = false,
    extraBadge: String? = null,
    testTag: String? = null,
    onLockedTap: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (!enabled && onLockedTap != null) {
                    Modifier.clickable(onClick = onLockedTap)
                } else {
                    Modifier
                }
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (extraBadge != null) {
                StatusBadge(extraBadge, "SUCCESS")
            }
            if (showLockStatus) {
                if (enabled) {
                    StatusBadge("Buka", "INFO")
                } else {
                    StatusBadge("Terkunci", "WARNING")
                }
            }
        }
    }
}

@Composable
private fun MealSelector(
    mealTitle: String,
    timeRangeLabel: String,
    showLockStatus: Boolean,
    selectedValue: String,
    options: List<String>,
    enabled: Boolean = true,
    onLockedTap: (() -> Unit)? = null,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .then(
                    if (!enabled && onLockedTap != null) {
                        Modifier.clickable(onClick = onLockedTap)
                    } else {
                        Modifier
                    }
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    mealTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Waktu: $timeRangeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showLockStatus) {
                StatusBadge(
                    text = if (enabled) "Buka" else "Terkunci",
                    tone = if (enabled) "INFO" else "WARNING"
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(options) { opt ->
                FilterChip(
                    selected = selectedValue == opt,
                    enabled = enabled,
                    onClick = {
                        if (enabled) onSelect(opt) else onLockedTap?.invoke()
                    },
                    label = { Text(opt) }
                )
            }
        }
        OutlinedTextField(
            value = selectedValue,
            enabled = enabled,
            onValueChange = {
                if (enabled) onSelect(it)
            },
            label = { Text("Menu $mealTitle") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
