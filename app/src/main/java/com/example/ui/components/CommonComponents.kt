package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.data.remote.GoogleDriveBridge
import com.example.data.sync.StaffSyncState
import com.example.model.Account
import com.example.model.UserRole
import com.example.security.onGoogleSignInClicked
import com.example.util.ImageCompressionUtils
import com.example.util.TimeAndLocationUtils
import kotlin.math.roundToInt
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldTeal
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.util.BarcodeAndPdfUtils

@Composable
fun OfflineSyncBanner(
    isOnline: Boolean,
    pendingCount: Int,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(visible = !isOnline || pendingCount > 0) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (!isOnline) StatusWarningBg else StatusInfoBg
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (!isOnline) Icons.Filled.CloudOff else Icons.Filled.CloudSync,
                    contentDescription = "Status Sinkronisasi",
                    tint = if (!isOnline) StatusWarning else StatusInfo
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!isOnline) "Mode Offline Aktif" else "$pendingCount Data Siap Disinkronkan",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (!isOnline) StatusWarning else StatusInfo
                    )
                    Text(
                        text = if (!isOnline) {
                            "Perubahan disimpan di perangkat ($pendingCount antrean)."
                        } else {
                            "Koneksi tersedia. Tekan Sinkronkan untuk unggah antrean."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (isOnline && pendingCount > 0) {
                    FilledTonalButton(
                        onClick = onSyncClick,
                        modifier = Modifier.testTag("manual_sync_button")
                    ) {
                        Text("Sinkronkan")
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleLinkReminderBanner(
    accountEmail: String,
    onGoogleLinked: (email: String, uid: String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var linking by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Link,
                contentDescription = "Hubungkan Google",
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hubungkan Akun Google",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Masuk memakai $accountEmail agar sinkronisasi cloud aktif otomatis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    linking = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = { email, uid ->
                            linking = false
                            onGoogleLinked(email, uid)
                        },
                        onAuthError = { msg ->
                            linking = false
                            onError(msg)
                        },
                        onAuthCancelled = { linking = false }
                    )
                },
                enabled = !linking,
                modifier = Modifier.testTag("link_google_button")
            ) {
                Text(if (linking) "..." else "Hubungkan")
            }
        }
    }
}

@Composable
fun RolePreviewBanner(
    previewRole: UserRole,
    onExitPreview: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = "Pratinjau Peran",
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Mode Pratinjau: ${previewRole.label}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onExitPreview,
                modifier = Modifier.testTag("exit_preview_button")
            ) {
                Text("Kembali ke Admin")
            }
        }
    }
}

@Composable
fun MandatoryCredentialChangeDialog(
    currentUsername: String,
    onSave: (newUsername: String, newPassword: String) -> Unit
) {
    var username by remember { mutableStateOf(currentUsername) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { /* wajib diganti untuk akun baru */ },
        icon = {
            Icon(Icons.Filled.LockReset, contentDescription = "Ganti Kredensial")
        },
        title = { Text("Wajib Ganti Username & Kata Sandi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Untuk keamanan akun baru Anda, silakan ubah username dan buat kata sandi baru minimal 6 karakter.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username Baru") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("force_new_username_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Kata Sandi Baru") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("force_new_password_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Ulangi Kata Sandi") },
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
            Button(
                onClick = {
                    when {
                        username.trim().length < 3 -> errorText = "Username minimal 3 karakter."
                        password.length < 6 -> errorText = "Kata sandi minimal 6 karakter."
                        password != confirmPassword -> errorText = "Konfirmasi kata sandi tidak cocok."
                        else -> onSave(username.trim(), password)
                    }
                },
                modifier = Modifier.testTag("force_save_credentials_button")
            ) {
                Text("Simpan & Lanjutkan")
            }
        }
    )
}

@Composable
fun StudentCardDialog(
    student: Account,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val nisnCode = student.nisnOrNip.ifBlank { student.username }
    val barcodeBitmap: Bitmap = remember(nisnCode) {
        BarcodeAndPdfUtils.generateCode128Bitmap(nisnCode, 640, 150)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kartu Pelajar Digital") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, EmeraldTeal, RoundedCornerShape(18.dp))
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EmeraldTeal)
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(
                                    "UPT SMPN 3 PONGGOK",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Kartu Identitas & Presensi Siswa",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCDEEF7)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(AmberGold)
                        )
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(student.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("NISN: $nisnCode", style = MaterialTheme.typography.labelSmall)
                                Text("Kelas: ${student.className.ifBlank { "-" }}", style = MaterialTheme.typography.labelMedium)
                            }
                            Text("Agama: ${student.religion}", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(4.dp))
                            Image(
                                bitmap = barcodeBitmap.asImageBitmap(),
                                contentDescription = "Kode Balok NISN $nisnCode",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .padding(4.dp),
                                contentScale = ContentScale.FillBounds
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val file = BarcodeAndPdfUtils.exportBarcodePng(context, nisnCode, student.fullName)
                            BarcodeAndPdfUtils.shareFile(context, file, "image/png", "Simpan Kode Balok PNG")
                            onFeedback("PNG kode balok dibuat: ${file.name}")
                        },
                        modifier = Modifier.weight(1f).testTag("export_barcode_png_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PNG")
                    }
                    Button(
                        onClick = {
                            val file = BarcodeAndPdfUtils.exportStudentCardsPdf(
                                context,
                                listOf(student),
                                "kartu_${nisnCode}.pdf"
                            )
                            BarcodeAndPdfUtils.shareFile(context, file, "application/pdf", "Simpan Kartu Siswa PDF")
                            onFeedback("PDF kartu siswa dibuat: ${file.name}")
                        },
                        modifier = Modifier.weight(1f).testTag("export_student_card_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
fun StatusBadge(text: String, tone: String = "INFO") {
    val (bg, fg) = when (tone.uppercase()) {
        "SUCCESS", "HADIR", "APPROVED", "RETURNED" -> StatusSuccessBg to StatusSuccess
        "WARNING", "TERLAMBAT", "PENDING", "REQUESTED", "BORROWED" -> StatusWarningBg to StatusWarning
        "ERROR", "ALPHA", "REJECTED" -> StatusErrorBg to StatusError
        else -> StatusInfoBg to StatusInfo
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Inbox,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StaffBottomSyncBar(
    syncState: StaffSyncState,
    pendingCount: Int,
    isOnline: Boolean,
    onSyncNow: () -> Unit,
    onUpdateSettings: (autoEnabled: Boolean, windowDays: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfigDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { showConfigDialog = true },
                modifier = Modifier.testTag("staff_sync_window_config_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Atur Sinkron 7–30 Hari",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (syncState.autoSyncEnabled) {
                        "Auto-Sinkron ${syncState.windowDays} hari"
                    } else {
                        "Sinkron Manual Staf"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = buildString {
                        append("Terakhir: ${syncState.lastSyncTimeLabel}")
                        if (pendingCount > 0) append(" • $pendingCount antrean")
                        if (!isOnline) append(" • Offline")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onSyncNow,
                enabled = !syncState.isSyncing,
                modifier = Modifier.testTag("staff_bottom_sync_button")
            ) {
                if (syncState.isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("Sinkron...")
                } else {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sinkron")
                }
            }
        }
    }

    if (showConfigDialog) {
        var autoEnabled by remember(syncState) { mutableStateOf(syncState.autoSyncEnabled) }
        var daysSlider by remember(syncState) { mutableFloatStateOf(syncState.windowDays.toFloat()) }

        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = { Text("Pengaturan Sinkronisasi Staf") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Membatasi sinkronisasi real-time agar kuota baca harian tetap hemat untuk 390+ siswa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sinkron Otomatis Real-Time", style = MaterialTheme.typography.titleSmall)
                            Text("Hanya pantau data ${daysSlider.roundToInt()} hari terakhir", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = autoEnabled, onCheckedChange = { autoEnabled = it })
                    }
                    Text(
                        "Rentang Sinkron Otomatis: ${daysSlider.roundToInt()} hari (7–30 hari)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = daysSlider,
                        onValueChange = { daysSlider = it },
                        valueRange = 7f..30f,
                        steps = 22
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 14, 21, 30).forEach { preset ->
                            FilterChip(
                                selected = daysSlider.roundToInt() == preset,
                                onClick = { daysSlider = preset.toFloat() },
                                label = { Text("${preset}h") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSettings(autoEnabled, daysSlider.roundToInt().coerceIn(7, 30))
                        showConfigDialog = false
                    },
                    modifier = Modifier.testTag("confirm_staff_sync_settings")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthHistoryArchiveBar(
    selectedArchiveMonth: String?,
    selectedDateKey: String?,
    cachedMonths: List<String>,
    isLoading: Boolean,
    onSelectMonth: (String?) -> Unit,
    onSelectDate: (String?) -> Unit,
    onExportExcel: (() -> Unit)? = null,
    onExportPdf: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val currentMonth = remember { TimeAndLocationUtils.currentMonthKey() }
    val pastOptions = remember(cachedMonths, currentMonth) {
        (cachedMonths + TimeAndLocationUtils.previousMonthKeys(11))
            .filter { it.length == 7 && it < currentMonth }
            .distinct()
            .sortedDescending()
    }
    var monthDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val selectedMonthLabel = remember(selectedArchiveMonth, currentMonth, cachedMonths) {
        if (selectedArchiveMonth == null) {
            TimeAndLocationUtils.formatMonthLabel(currentMonth)
        } else {
            val base = TimeAndLocationUtils.formatMonthLabel(selectedArchiveMonth)
            if (cachedMonths.contains(selectedArchiveMonth)) "$base • Cache" else base
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = Icons.Filled.Inventory2,
                        contentDescription = "Arsip Riwayat Bulanan",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (selectedArchiveMonth == null) {
                                "Riwayat Aktif: ${TimeAndLocationUtils.formatMonthLabel(currentMonth)}"
                            } else {
                                "Arsip Cache: ${TimeAndLocationUtils.formatMonthLabel(selectedArchiveMonth)}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when {
                                selectedDateKey != null -> "Filter tanggal: $selectedDateKey"
                                selectedArchiveMonth == null -> "Bulan berjalan aktif; bulan lalu tersimpan di cache."
                                else -> "Menampilkan arsip cache terkompresi."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selectedArchiveMonth != null || selectedDateKey != null) {
                    TextButton(
                        onClick = {
                            onSelectDate(null)
                            onSelectMonth(null)
                        },
                        modifier = Modifier.testTag("back_to_current_month_button")
                    ) {
                        Text("Reset")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { monthDropdownExpanded = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_month_dropdown_button")
                    ) {
                        Text(
                            text = selectedMonthLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Pilih Bulan",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = monthDropdownExpanded,
                        onDismissRequest = { monthDropdownExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Bulan Berjalan (${TimeAndLocationUtils.formatMonthLabel(currentMonth)})",
                                    fontWeight = if (selectedArchiveMonth == null) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                monthDropdownExpanded = false
                                onSelectMonth(null)
                            }
                        )
                        pastOptions.forEach { monthKey ->
                            val isCached = cachedMonths.contains(monthKey)
                            val label = TimeAndLocationUtils.formatMonthLabel(monthKey)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (isCached) "$label • Cache" else label,
                                        fontWeight = if (selectedArchiveMonth == monthKey) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    monthDropdownExpanded = false
                                    onSelectMonth(monthKey)
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("history_date_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = "Pilih Tanggal",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = selectedDateKey ?: "Semua Tanggal",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (selectedDateKey != null) {
                        IconButton(
                            onClick = { onSelectDate(null) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("clear_history_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = "Hapus Filter Tanggal",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (onExportExcel != null || onExportPdf != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onExportExcel != null) {
                        OutlinedButton(
                            onClick = onExportExcel,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("history_download_excel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Unduh Excel", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                    if (onExportPdf != null) {
                        OutlinedButton(
                            onClick = onExportPdf,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("history_download_pdf_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureAsPdf,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Unduh PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    "Membuka arsip cache bulan ${TimeAndLocationUtils.formatMonthLabel(selectedArchiveMonth ?: "")}...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDateKey) {
            if (selectedDateKey.isNullOrBlank()) {
                null
            } else {
                try {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                    }.parse(selectedDateKey)?.time
                } catch (_: Exception) {
                    null
                }
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatted = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }.format(Date(millis))
                            onSelectDate(formatted)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("confirm_history_date_button")
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                Row {
                    if (selectedDateKey != null) {
                        TextButton(
                            onClick = {
                                onSelectDate(null)
                                showDatePicker = false
                            }
                        ) {
                            Text("Semua Tanggal")
                        }
                    }
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Batal")
                    }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
fun AttachmentImagePreview(
    source: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val uriHandler = LocalUriHandler.current
    val trimmed = source.trim()
    if (trimmed.isBlank()) return

    if (GoogleDriveBridge.isDriveUrl(trimmed)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AsyncImage(
                model = trimmed,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
            OutlinedButton(
                onClick = {
                    try {
                        uriHandler.openUri(trimmed)
                    } catch (_: Exception) {
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Buka di Google Drive")
            }
        }
    } else {
        val bmp = remember(trimmed) { ImageCompressionUtils.decodeBase64ToBitmap(trimmed) }
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        } else {
            Text(
                "Gagal memuat gambar lampiran.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

data class StudentDeleteOption(
    val accountId: String,
    val studentName: String,
    val className: String,
    val nisn: String,
    val recordCount: Int
)

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Hapus",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_delete_dialog_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun StudentDeletePickerDialog(
    title: String,
    subtitle: String,
    options: List<StudentDeleteOption>,
    onConfirmDeleteStudent: (StudentDeleteOption) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedForConfirm by remember { mutableStateOf<StudentDeleteOption?>(null) }

    val filtered = remember(options, searchQuery) {
        val q = searchQuery.trim()
        options.filter {
            q.isBlank() ||
                it.studentName.contains(q, ignoreCase = true) ||
                it.className.contains(q, ignoreCase = true) ||
                it.nisn.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Cari nama, kelas, atau NISN...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("delete_student_search_input")
                )
                if (filtered.isEmpty()) {
                    Text(
                        "Tidak ada data siswa yang cocok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered.size) { idx ->
                            val item = filtered[idx]
                            Card(
                                onClick = { selectedForConfirm = item },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                modifier = Modifier.fillMaxWidth().testTag("delete_pick_student_${item.accountId}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.studentName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            listOfNotNull(
                                                item.className.takeIf { it.isNotBlank() },
                                                item.nisn.takeIf { it.isNotBlank() }?.let { "NISN: $it" }
                                            ).joinToString(" • ").ifBlank { "Siswa" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    StatusBadge(
                                        text = if (item.recordCount > 0) "${item.recordCount} data" else "Siswa",
                                        tone = if (item.recordCount > 0) "WARNING" else "INFO"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )

    selectedForConfirm?.let { stu ->
        ConfirmDeleteDialog(
            title = "Hapus Data ${stu.studentName}?",
            message = "Semua catatan terkait untuk ${stu.studentName} (${stu.className.ifBlank { "Siswa" }}) akan dihapus dari perangkat dan server.",
            confirmLabel = "Hapus Siswa Ini",
            onConfirm = {
                selectedForConfirm = null
                onConfirmDeleteStudent(stu)
                onDismiss()
            },
            onDismiss = { selectedForConfirm = null }
        )
    }
}



