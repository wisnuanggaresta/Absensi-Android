package com.example.ui.admin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.GoogleDriveBridge
import com.example.data.sync.StaffSyncState
import com.example.model.Account
import com.example.model.SchoolConfig
import com.example.notifications.G7kaihAlarmScheduler
import com.example.scanner.ExternalScannerManager
import com.example.ui.components.StatusBadge
import com.example.util.BarcodeAndPdfUtils
import com.example.util.TimeAndLocationUtils
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private enum class MaintenanceAction(val title: String, val message: String) {
    CLEAR_ATTENDANCE(
        "Hapus Riwayat Kehadiran?",
        "Seluruh riwayat presensi di perangkat akan dihapus permanen. Lanjutkan?"
    ),
    CLEAR_G7KAIH(
        "Hapus Riwayat G7KAIH?",
        "Seluruh catatan harian 7 Kebiasaan Anak Indonesia Hebat di perangkat akan dihapus permanen. Lanjutkan?"
    ),
    RESET_APP(
        "Reset Data Aplikasi?",
        "Semua data kehadiran, G7KAIH, izin, koreksi, perpustakaan, pesan, dan akun non-Admin utama akan direset. Lanjutkan?"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminSettingsScreen(
    adminAccount: Account,
    config: SchoolConfig,
    scannerManager: ExternalScannerManager,
    staffSyncState: StaffSyncState,
    cachedArchiveMonthsCount: Int,
    driveActionBusy: Boolean,
    onSaveStaffSyncSettings: (autoEnabled: Boolean, windowDays: Int) -> Unit,
    onSaveConfig: (SchoolConfig) -> Unit,
    onTestAndSaveDriveBridge: (url: String, secret: String) -> Unit,
    onArchiveMonthsToDrive: (purgeFirestore: Boolean) -> Unit,
    onUpdateOwnCredentials: (newUsername: String, newPassword: String) -> Unit,
    onClearAttendance: () -> Unit,
    onClearG7kaih: () -> Unit,
    onResetApp: () -> Unit,
    onLogout: () -> Unit,
    onFeedback: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val customFaceTools by scannerManager.customFaceTools.collectAsStateWithLifecycle()
    var syncAutoEnabled by remember(staffSyncState) { mutableStateOf(staffSyncState.autoSyncEnabled) }
    var syncDaysSlider by remember(staffSyncState) { mutableFloatStateOf(staffSyncState.windowDays.toFloat()) }

    var latText by remember(config) { mutableStateOf(config.latitude.toString()) }
    var lngText by remember(config) { mutableStateOf(config.longitude.toString()) }
    var radiusText by remember(config) { mutableStateOf(config.geofenceRadiusMeters.toInt().toString()) }

    var checkInStart by remember(config) { mutableStateOf(config.checkInStart) }
    var checkInEnd by remember(config) { mutableStateOf(config.checkInEnd) }
    var checkOutStart by remember(config) { mutableStateOf(config.checkOutStart) }
    var checkOutEnd by remember(config) { mutableStateOf(config.checkOutEnd) }
    var dzuhurEnabled by remember(config) { mutableStateOf(config.dzuhurAttendanceEnabled) }

    var prayerRegion by remember(config) { mutableStateOf(config.prayerRegion) }
    var subuhTime by remember(config) { mutableStateOf(config.subuhTime) }
    var dzuhurTime by remember(config) { mutableStateOf(config.dzuhurTime) }
    var asharTime by remember(config) { mutableStateOf(config.asharTime) }
    var maghribTime by remember(config) { mutableStateOf(config.maghribTime) }
    var isyaTime by remember(config) { mutableStateOf(config.isyaTime) }
    var subuhEndTime by remember(config) { mutableStateOf(config.subuhEndTime) }
    var dzuhurEndTime by remember(config) { mutableStateOf(config.dzuhurEndTime) }
    var asharEndTime by remember(config) { mutableStateOf(config.asharEndTime) }
    var maghribEndTime by remember(config) { mutableStateOf(config.maghribEndTime) }
    var isyaEndTime by remember(config) { mutableStateOf(config.isyaEndTime) }
    var ibadahTimeLockEnabled by remember(config) { mutableStateOf(config.ibadahTimeLockEnabled) }
    var nonIslamIbadahStart by remember(config) { mutableStateOf(config.nonIslamIbadahStart) }
    var nonIslamIbadahEnd by remember(config) { mutableStateOf(config.nonIslamIbadahEnd) }
    var nonIslamTimeLockEnabled by remember(config) { mutableStateOf(config.nonIslamTimeLockEnabled) }

    var bangunStart by remember(config) { mutableStateOf(config.bangunPagiStart) }
    var bangunEnd by remember(config) { mutableStateOf(config.bangunPagiEnd) }
    var makanPagiStart by remember(config) { mutableStateOf(config.makanPagiStart) }
    var makanPagiEnd by remember(config) { mutableStateOf(config.makanPagiEnd) }
    var makanPagiTimeLockEnabled by remember(config) { mutableStateOf(config.makanPagiTimeLockEnabled) }
    var makanSiangStart by remember(config) { mutableStateOf(config.makanSiangStart) }
    var makanSiangEnd by remember(config) { mutableStateOf(config.makanSiangEnd) }
    var makanSiangTimeLockEnabled by remember(config) { mutableStateOf(config.makanSiangTimeLockEnabled) }
    var makanMalamStart by remember(config) { mutableStateOf(config.makanMalamStart) }
    var makanMalamEnd by remember(config) { mutableStateOf(config.makanMalamEnd) }
    var makanMalamTimeLockEnabled by remember(config) { mutableStateOf(config.makanMalamTimeLockEnabled) }
    var tidurStart by remember(config) { mutableStateOf(config.tidurCepatStart) }
    var tidurEnd by remember(config) { mutableStateOf(config.tidurCepatEnd) }
    var timeLockEnabled by remember(config) { mutableStateOf(config.g7kaihTimeLockEnabled) }
    var reminderEnabled by remember(config) { mutableStateOf(config.g7kaihReminderEnabled) }
    var morningAlarm by remember(config) { mutableStateOf(config.g7kaihMorningAlarmTime) }
    var nightAlarm by remember(config) { mutableStateOf(config.g7kaihNightAlarmTime) }

    val healthyMenus = remember(config) {
        mutableStateListOf<String>().apply { addAll(config.healthyMenuOptions) }
    }
    var newMenuText by remember { mutableStateOf("") }

    var pendingMaintenance by remember { mutableStateOf<MaintenanceAction?>(null) }
    var showCredentialDialog by remember { mutableStateOf(false) }
    var showAddFaceToolDialog by remember { mutableStateOf(false) }

    var driveBridgeUrl by remember(config) { mutableStateOf(config.driveBridgeUrl) }
    var driveBridgeSecret by remember(config) { mutableStateOf(config.driveBridgeSecret) }
    var showAppsScriptDialog by remember { mutableStateOf(false) }
    var confirmPurgeFirestore by remember { mutableStateOf(false) }

    val locPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                val loc = TimeAndLocationUtils.getCurrentLocation(context)
                if (loc != null) {
                    latText = loc.latitude.toString()
                    lngText = loc.longitude.toString()
                    onFeedback("Koordinat sekolah diisi dari GPS saat ini.")
                } else {
                    onFeedback("Gagal mendapatkan koordinat GPS saat ini.")
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profil & Pengaturan Admin") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Admin profile summary + credentials
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(adminAccount.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${adminAccount.email} • @${adminAccount.username}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showCredentialDialog = true },
                                modifier = Modifier.weight(1f).testTag("admin_change_credentials_button")
                            ) { Text("Ubah Sandi") }
                            Button(
                                onClick = onLogout,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f).testTag("admin_logout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Keluar")
                            }
                        }
                    }
                }
            }

            // Geofence settings
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Koordinat & Radius Geofence Sekolah", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = latText,
                                onValueChange = { latText = it },
                                label = { Text("Latitude") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = lngText,
                                onValueChange = { lngText = it },
                                label = { Text("Longitude") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = radiusText,
                                onValueChange = { radiusText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Radius (meter)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        scope.launch {
                                            val loc = TimeAndLocationUtils.getCurrentLocation(context)
                                            if (loc != null) {
                                                latText = loc.latitude.toString()
                                                lngText = loc.longitude.toString()
                                                onFeedback("Koordinat GPS diperbarui.")
                                            } else {
                                                onFeedback("Lokasi GPS belum tersedia.")
                                            }
                                        }
                                    } else {
                                        locPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("use_current_location_button")
                            ) {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Lokasi Saat Ini")
                            }
                        }
                    }
                }
            }

            // Attendance & Dzuhur windows
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Jam Presensi & Shalat Dzuhur", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = checkInStart,
                                onValueChange = { checkInStart = it },
                                label = { Text("Datang Mulai") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = checkInEnd,
                                onValueChange = { checkInEnd = it },
                                label = { Text("Batas Terlambat") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = checkOutStart,
                                onValueChange = { checkOutStart = it },
                                label = { Text("Pulang Mulai") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = checkOutEnd,
                                onValueChange = { checkOutEnd = it },
                                label = { Text("Pulang Selesai") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Presensi Shalat Dzuhur (Senin–Jumat)", style = MaterialTheme.typography.titleSmall)
                                Text("Aktifkan pemindaian wajah Dzuhur oleh Wali Kelas", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = dzuhurEnabled, onCheckedChange = { dzuhurEnabled = it })
                        }
                    }
                }
            }

            // Face Recording Tools (any method)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Devices,
                                    contentDescription = "Alat Perekaman Wajah",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        "Alat Perekaman Wajah",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "Kamera IP, Webhook LAN, HTTP Poll, WebSocket, USB/HID, Cloud & Vektor",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { showAddFaceToolDialog = true },
                                modifier = Modifier.testTag("settings_add_face_tool_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tambah")
                            }
                        }

                        if (customFaceTools.isEmpty()) {
                            Text(
                                "Bawaan aktif: Kamera Perangkat & Unggah Foto Galeri. Tekan '+ Tambah' untuk mendaftarkan alat eksternal menggunakan metode apapun.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            customFaceTools.forEach { tool ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            tool.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            "${tool.method.label}${if (tool.endpoint.isNotBlank()) " • ${tool.endpoint}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            scannerManager.removeCustomFaceTool(tool.id)
                                            onFeedback("Alat '${tool.name}' dihapus.")
                                        },
                                        modifier = Modifier.testTag("settings_remove_face_tool_${tool.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "Hapus Alat ${tool.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // WIB Prayer Presets & Ibadah Time Lock
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Jadwal & Kunci Waktu Ibadah (Islam & Non-Islam)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(TimeAndLocationUtils.WIB_PRAYER_PRESETS) { preset ->
                                FilterChip(
                                    selected = prayerRegion == preset.regionName,
                                    onClick = {
                                        prayerRegion = preset.regionName
                                        subuhTime = preset.subuh
                                        dzuhurTime = preset.dzuhur
                                        asharTime = preset.ashar
                                        maghribTime = preset.maghrib
                                        isyaTime = preset.isya
                                        subuhEndTime = preset.subuhEnd
                                        dzuhurEndTime = preset.dzuhurEnd
                                        asharEndTime = preset.asharEnd
                                        maghribEndTime = preset.maghribEnd
                                        isyaEndTime = preset.isyaEnd
                                    },
                                    label = { Text(preset.regionName) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Kunci Waktu Ibadah (5 Waktu Shalat)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Di luar jam shalat yang ditentukan, siswa tidak bisa mencatat ibadah.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = ibadahTimeLockEnabled,
                                onCheckedChange = { ibadahTimeLockEnabled = it },
                                modifier = Modifier.testTag("toggle_ibadah_time_lock_switch")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = subuhTime, onValueChange = { subuhTime = it }, label = { Text("Subuh Mulai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("subuh_start_input"))
                            OutlinedTextField(value = subuhEndTime, onValueChange = { subuhEndTime = it }, label = { Text("Subuh Selesai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("subuh_end_input"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = dzuhurTime, onValueChange = { dzuhurTime = it }, label = { Text("Dzuhur Mulai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("dzuhur_start_input"))
                            OutlinedTextField(value = dzuhurEndTime, onValueChange = { dzuhurEndTime = it }, label = { Text("Dzuhur Selesai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("dzuhur_end_input"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = asharTime, onValueChange = { asharTime = it }, label = { Text("Ashar Mulai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("ashar_start_input"))
                            OutlinedTextField(value = asharEndTime, onValueChange = { asharEndTime = it }, label = { Text("Ashar Selesai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("ashar_end_input"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = maghribTime, onValueChange = { maghribTime = it }, label = { Text("Maghrib Mulai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("maghrib_start_input"))
                            OutlinedTextField(value = maghribEndTime, onValueChange = { maghribEndTime = it }, label = { Text("Maghrib Selesai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("maghrib_end_input"))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = isyaTime, onValueChange = { isyaTime = it }, label = { Text("Isya Mulai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("isya_start_input"))
                            OutlinedTextField(value = isyaEndTime, onValueChange = { isyaEndTime = it }, label = { Text("Isya Selesai") }, singleLine = true, modifier = Modifier.weight(1f).testTag("isya_end_input"))
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Kunci Waktu Ibadah (Agama Lain / Non-Islam)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Berlaku untuk siswa Kristen, Katolik, Hindu, Buddha & Konghucu di luar jam mulai–selesai.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = nonIslamTimeLockEnabled,
                                onCheckedChange = { nonIslamTimeLockEnabled = it },
                                modifier = Modifier.testTag("toggle_non_islam_time_lock_switch")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = nonIslamIbadahStart,
                                onValueChange = { nonIslamIbadahStart = it },
                                label = { Text("Non-Islam Mulai (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("non_islam_ibadah_start_input")
                            )
                            OutlinedTextField(
                                value = nonIslamIbadahEnd,
                                onValueChange = { nonIslamIbadahEnd = it },
                                label = { Text("Non-Islam Selesai (HH:mm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("non_islam_ibadah_end_input")
                            )
                        }
                    }
                }
            }

            // G7KAIH Schedule, Time Lock, Alarm & Healthy Menu
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Jadwal, Kunci Waktu & Alarm G7KAIH", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = bangunStart, onValueChange = { bangunStart = it }, label = { Text("Bangun Mulai") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = bangunEnd, onValueChange = { bangunEnd = it }, label = { Text("Bangun Maks") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = tidurStart, onValueChange = { tidurStart = it }, label = { Text("Tidur Mulai") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = tidurEnd, onValueChange = { tidurEnd = it }, label = { Text("Tidur Maks") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Kunci Rentang Waktu G7KAIH", modifier = Modifier.weight(1f))
                            Switch(checked = timeLockEnabled, onCheckedChange = { timeLockEnabled = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Notifikasi / Alarm Pengingat Harian", modifier = Modifier.weight(1f))
                            Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = morningAlarm, onValueChange = { morningAlarm = it }, label = { Text("Alarm Pagi") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = nightAlarm, onValueChange = { nightAlarm = it }, label = { Text("Alarm Malam") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedButton(
                            onClick = {
                                G7kaihAlarmScheduler.showNotificationNow(
                                    context,
                                    3199,
                                    "Uji Pengingat G7KAIH",
                                    "Notifikasi & alarm harian UPT SMPN 3 Ponggok aktif."
                                )
                                onFeedback("Notifikasi uji coba dikirim.")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Uji Notifikasi Alarm G7KAIH")
                        }
                    }
                }
            }

            // Dynamic Healthy Menu Options & Time Lock
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Makan Sehat & Bergizi (Menu & Kunci Waktu Per Jadwal)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        MealLockConfigSection(
                            title = "Penguncian Waktu Makan Pagi",
                            subtitle = "Di luar jam mulai & selesai, siswa tidak dapat mencatat Makan Pagi / Sarapan.",
                            enabled = makanPagiTimeLockEnabled,
                            onEnabledChange = { makanPagiTimeLockEnabled = it },
                            startTime = makanPagiStart,
                            onStartTimeChange = { makanPagiStart = it },
                            endTime = makanPagiEnd,
                            onEndTimeChange = { makanPagiEnd = it },
                            switchTag = "toggle_makan_pagi_time_lock_switch",
                            startTag = "makan_pagi_start_input",
                            endTag = "makan_pagi_end_input"
                        )
                        MealLockConfigSection(
                            title = "Penguncian Waktu Makan Siang",
                            subtitle = "Di luar jam mulai & selesai, siswa tidak dapat mencatat Makan Siang.",
                            enabled = makanSiangTimeLockEnabled,
                            onEnabledChange = { makanSiangTimeLockEnabled = it },
                            startTime = makanSiangStart,
                            onStartTimeChange = { makanSiangStart = it },
                            endTime = makanSiangEnd,
                            onEndTimeChange = { makanSiangEnd = it },
                            switchTag = "toggle_makan_siang_time_lock_switch",
                            startTag = "makan_siang_start_input",
                            endTag = "makan_siang_end_input"
                        )
                        MealLockConfigSection(
                            title = "Penguncian Waktu Makan Malam",
                            subtitle = "Di luar jam mulai & selesai, siswa tidak dapat mencatat Makan Malam.",
                            enabled = makanMalamTimeLockEnabled,
                            onEnabledChange = { makanMalamTimeLockEnabled = it },
                            startTime = makanMalamStart,
                            onStartTimeChange = { makanMalamStart = it },
                            endTime = makanMalamEnd,
                            onEndTimeChange = { makanMalamEnd = it },
                            switchTag = "toggle_makan_malam_time_lock_switch",
                            startTag = "makan_malam_start_input",
                            endTag = "makan_malam_end_input"
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newMenuText,
                                onValueChange = { newMenuText = it },
                                label = { Text("Tambah menu sehat baru") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("new_healthy_menu_input")
                            )
                            FilledTonalButton(
                                onClick = {
                                    val clean = newMenuText.trim()
                                    if (clean.isNotEmpty() && !healthyMenus.contains(clean)) {
                                        healthyMenus.add(clean)
                                        newMenuText = ""
                                    }
                                },
                                modifier = Modifier.testTag("add_healthy_menu_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Tambah Menu")
                            }
                        }
                        healthyMenus.forEachIndexed { idx, menu ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("• $menu", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { healthyMenus.removeAt(idx) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus Menu", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val timeFields = listOf(
                            subuhTime, subuhEndTime,
                            dzuhurTime, dzuhurEndTime,
                            asharTime, asharEndTime,
                            maghribTime, maghribEndTime,
                            isyaTime, isyaEndTime,
                            nonIslamIbadahStart, nonIslamIbadahEnd,
                            bangunStart, bangunEnd,
                            makanPagiStart, makanPagiEnd,
                            makanSiangStart, makanSiangEnd,
                            makanMalamStart, makanMalamEnd,
                            tidurStart, tidurEnd
                        )
                        if (timeFields.any { TimeAndLocationUtils.parseMinutes(it) == null }) {
                            onFeedback("Pastikan semua format jam menggunakan HH:mm yang valid (contoh 04:15).")
                            return@Button
                        }
                        val updated = config.copy(
                            latitude = latText.toDoubleOrNull() ?: config.latitude,
                            longitude = lngText.toDoubleOrNull() ?: config.longitude,
                            geofenceRadiusMeters = radiusText.toDoubleOrNull() ?: config.geofenceRadiusMeters,
                            checkInStart = checkInStart.trim(),
                            checkInEnd = checkInEnd.trim(),
                            checkOutStart = checkOutStart.trim(),
                            checkOutEnd = checkOutEnd.trim(),
                            dzuhurAttendanceEnabled = dzuhurEnabled,
                            prayerRegion = prayerRegion,
                            subuhTime = subuhTime.trim(),
                            dzuhurTime = dzuhurTime.trim(),
                            asharTime = asharTime.trim(),
                            maghribTime = maghribTime.trim(),
                            isyaTime = isyaTime.trim(),
                            subuhEndTime = subuhEndTime.trim(),
                            dzuhurEndTime = dzuhurEndTime.trim(),
                            asharEndTime = asharEndTime.trim(),
                            maghribEndTime = maghribEndTime.trim(),
                            isyaEndTime = isyaEndTime.trim(),
                            ibadahTimeLockEnabled = ibadahTimeLockEnabled,
                            nonIslamIbadahStart = nonIslamIbadahStart.trim(),
                            nonIslamIbadahEnd = nonIslamIbadahEnd.trim(),
                            nonIslamTimeLockEnabled = nonIslamTimeLockEnabled,
                            bangunPagiStart = bangunStart.trim(),
                            bangunPagiEnd = bangunEnd.trim(),
                            makanPagiStart = makanPagiStart.trim(),
                            makanPagiEnd = makanPagiEnd.trim(),
                            makanPagiTimeLockEnabled = makanPagiTimeLockEnabled,
                            makanSiangStart = makanSiangStart.trim(),
                            makanSiangEnd = makanSiangEnd.trim(),
                            makanSiangTimeLockEnabled = makanSiangTimeLockEnabled,
                            makanMalamStart = makanMalamStart.trim(),
                            makanMalamEnd = makanMalamEnd.trim(),
                            makanMalamTimeLockEnabled = makanMalamTimeLockEnabled,
                            tidurCepatStart = tidurStart.trim(),
                            tidurCepatEnd = tidurEnd.trim(),
                            g7kaihTimeLockEnabled = timeLockEnabled,
                            g7kaihReminderEnabled = reminderEnabled,
                            g7kaihMorningAlarmTime = morningAlarm.trim(),
                            g7kaihNightAlarmTime = nightAlarm.trim(),
                            healthyMenuOptions = healthyMenus.toList(),
                            driveBridgeUrl = driveBridgeUrl.trim(),
                            driveBridgeSecret = driveBridgeSecret.trim()
                        )
                        onSaveConfig(updated)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_school_config_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Simpan Semua Pengaturan")
                }
            }

            // Staff Sync Quota Optimization (7-30 days) + Archive Cache status
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Optimasi Sinkronisasi Staf & Cache", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sinkron Otomatis Real-Time", style = MaterialTheme.typography.titleSmall)
                                Text("Aktifkan pemantauan otomatis rentang 7–30 hari", style = MaterialTheme.typography.bodySmall)
                            }
                            Switch(checked = syncAutoEnabled, onCheckedChange = { syncAutoEnabled = it })
                        }
                        Text(
                            "Kurun Waktu Sinkronisasi Staf: ${syncDaysSlider.roundToInt()} hari terakhir (7–30 hari)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = syncDaysSlider,
                            onValueChange = { syncDaysSlider = it },
                            valueRange = 7f..30f,
                            steps = 22
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(7, 14, 21, 30).forEach { preset ->
                                FilterChip(
                                    selected = syncDaysSlider.roundToInt() == preset,
                                    onClick = { syncDaysSlider = preset.toFloat() },
                                    label = { Text("${preset} hari") }
                                )
                            }
                        }
                        Text(
                            "Riwayat aktif hanya menampilkan bulan berjalan. Arsip bulan sebelumnya tersimpan di cache lokal ($cachedArchiveMonthsCount bulan terarsip).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = {
                                onSaveStaffSyncSettings(syncAutoEnabled, syncDaysSlider.roundToInt().coerceIn(7, 30))
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_staff_sync_window_button")
                        ) { Text("Terapkan Pengaturan Sinkronisasi Staf") }
                    }
                }
            }

            // Hybrid Storage: Google Drive + Firestore Quota Saver
            item {
                val driveConfigured = GoogleDriveBridge.isValidUrl(config.driveBridgeUrl)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (driveConfigured) Icons.Filled.CloudDone else Icons.Filled.CloudQueue,
                                    contentDescription = "Integrasi Google Drive",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Integrasi Google Drive & Hemat Kuota",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            StatusBadge(
                                text = if (driveConfigured) "Aktif" else "Belum Aktif",
                                tone = if (driveConfigured) "SUCCESS" else "INFO"
                            )
                        }
                        Text(
                            "Foto G7KAIH, surat izin, dokumen koreksi nama, dan arsip bulanan disimpan ke Google Drive sekolah agar Firebase Firestore tetap ringan dan gratis untuk 390+ siswa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = driveBridgeUrl,
                            onValueChange = { driveBridgeUrl = it },
                            label = { Text("URL Web App Google Apps Script (/exec)") },
                            placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("drive_bridge_url_input")
                        )
                        OutlinedTextField(
                            value = driveBridgeSecret,
                            onValueChange = { driveBridgeSecret = it },
                            label = { Text("Token Rahasia Opsional (BRIDGE_SECRET)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("drive_bridge_secret_input")
                        )
                        Button(
                            onClick = { onTestAndSaveDriveBridge(driveBridgeUrl, driveBridgeSecret) },
                            enabled = !driveActionBusy && driveBridgeUrl.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("test_save_drive_bridge_button")
                        ) {
                            if (driveActionBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(if (driveActionBusy) "Memproses..." else "Simpan & Uji Koneksi Drive")
                        }
                        OutlinedButton(
                            onClick = { showAppsScriptDialog = true },
                            modifier = Modifier.fillMaxWidth().testTag("view_apps_script_button")
                        ) {
                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Lihat & Salin Kode Apps Script")
                        }

                        HorizontalDivider()

                        Text(
                            "Arsip Bulanan & Pembersihan Firestore",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Cadangkan riwayat bulan-bulan sebelumnya ke Google Drive (JSON & CSV), lalu bersihkan dokumen lama di Firestore agar kuota tetap lega.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(
                            onClick = { onArchiveMonthsToDrive(false) },
                            enabled = !driveActionBusy,
                            modifier = Modifier.fillMaxWidth().testTag("archive_months_to_drive_button")
                        ) {
                            Text("Arsipkan Bulan Lalu ke Drive")
                        }
                        OutlinedButton(
                            onClick = { confirmPurgeFirestore = true },
                            enabled = !driveActionBusy && driveConfigured,
                            modifier = Modifier.fillMaxWidth().testTag("archive_and_purge_firestore_button")
                        ) {
                            Text("Arsipkan ke Drive & Bersihkan Data Lama Firestore")
                        }
                        if (!driveConfigured) {
                            Text(
                                "Hubungkan & uji URL Google Drive terlebih dahulu untuk mengaktifkan pembersihan dokumen lama Firestore.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Data Maintenance
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text("Pemeliharaan Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { pendingMaintenance = MaintenanceAction.CLEAR_ATTENDANCE },
                            modifier = Modifier.fillMaxWidth().testTag("clear_attendance_history_button")
                        ) { Text("Hapus Riwayat Kehadiran") }
                        OutlinedButton(
                            onClick = { pendingMaintenance = MaintenanceAction.CLEAR_G7KAIH },
                            modifier = Modifier.fillMaxWidth().testTag("clear_g7kaih_history_button")
                        ) { Text("Hapus Riwayat G7KAIH") }
                        Button(
                            onClick = { pendingMaintenance = MaintenanceAction.RESET_APP },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().testTag("reset_app_data_button")
                        ) { Text("Reset Aplikasi") }
                    }
                }
            }
        }
    }

    pendingMaintenance?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingMaintenance = null },
            title = { Text(action.title) },
            text = { Text(action.message) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        when (action) {
                            MaintenanceAction.CLEAR_ATTENDANCE -> onClearAttendance()
                            MaintenanceAction.CLEAR_G7KAIH -> onClearG7kaih()
                            MaintenanceAction.RESET_APP -> onResetApp()
                        }
                        pendingMaintenance = null
                    },
                    modifier = Modifier.testTag("confirm_maintenance_button")
                ) { Text("Ya, Lanjutkan") }
            },
            dismissButton = {
                TextButton(onClick = { pendingMaintenance = null }) { Text("Batal") }
            }
        )
    }

    if (showCredentialDialog) {
        ChangeOwnCredentialsDialog(
            currentUsername = adminAccount.username,
            onDismiss = { showCredentialDialog = false },
            onSave = { u, p ->
                onUpdateOwnCredentials(u, p)
                showCredentialDialog = false
            }
        )
    }

    if (showAddFaceToolDialog) {
        AddFaceToolDialog(
            onDismiss = { showAddFaceToolDialog = false },
            onAdd = { name, method, endpoint ->
                scannerManager.addCustomFaceTool(name, method, endpoint)
                onFeedback("Alat perekam wajah '$name' (${method.label}) ditambahkan.")
                showAddFaceToolDialog = false
            }
        )
    }

    if (showAppsScriptDialog) {
        AlertDialog(
            onDismissRequest = { showAppsScriptDialog = false },
            title = { Text("Kode Google Apps Script (Drive Bridge)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "1. Buka script.google.com dengan akun Google Sekolah.\n" +
                            "2. Buat Project baru, tempel kode di bawah ke Code.gs, lalu Simpan.\n" +
                            "3. Klik Deploy > New deployment > Type: Web app.\n" +
                            "4. Execute as: Me, Who has access: Anyone, lalu klik Deploy.\n" +
                            "5. Salin URL /exec dan tempel ke kolom URL di Pengaturan Admin.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedButton(
                        onClick = {
                            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val file = File(dir, "Code_DriveBridge_SMPN3Ponggok.txt")
                            file.writeText(GoogleDriveBridge.APPS_SCRIPT_TEMPLATE)
                            BarcodeAndPdfUtils.shareFile(
                                context,
                                file,
                                "text/plain",
                                "Bagikan Kode Apps Script"
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bagikan File Kode (.txt)")
                    }
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = GoogleDriveBridge.APPS_SCRIPT_TEMPLATE,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    clipboardManager.setText(AnnotatedString(GoogleDriveBridge.APPS_SCRIPT_TEMPLATE))
                    onFeedback("Kode Apps Script disalin ke clipboard.")
                }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Kode")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAppsScriptDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (confirmPurgeFirestore) {
        AlertDialog(
            onDismissRequest = { confirmPurgeFirestore = false },
            title = { Text("Arsipkan & Bersihkan Data Lama?") },
            text = {
                Text(
                    "Data bulan-bulan sebelum bulan berjalan akan diunggah terlebih dahulu ke folder Arsip_Bulanan di Google Drive. Hanya bulan yang sukses terunggah ke Drive yang dokumen lamanya akan dibersihkan dari Firestore."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmPurgeFirestore = false
                        onArchiveMonthsToDrive(true)
                    }
                ) { Text("Ya, Arsip & Bersihkan") }
            },
            dismissButton = {
                TextButton(onClick = { confirmPurgeFirestore = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun ChangeOwnCredentialsDialog(
    currentUsername: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var username by remember { mutableStateOf(currentUsername) }
    var password by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Username & Kata Sandi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Kata Sandi Baru (min. 6 karakter)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    username.trim().length < 3 -> errorText = "Username minimal 3 karakter."
                    password.length < 6 -> errorText = "Kata sandi minimal 6 karakter."
                    else -> onSave(username.trim(), password)
                }
            }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun MealLockConfigSection(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    startTime: String,
    onStartTimeChange: (String) -> Unit,
    endTime: String,
    onEndTimeChange: (String) -> Unit,
    switchTag: String,
    startTag: String,
    endTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier.testTag(switchTag)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = startTime,
                onValueChange = onStartTimeChange,
                label = { Text("Waktu Mulai (HH:mm)") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag(startTag)
            )
            OutlinedTextField(
                value = endTime,
                onValueChange = onEndTimeChange,
                label = { Text("Waktu Selesai (HH:mm)") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag(endTag)
            )
        }
    }
}

