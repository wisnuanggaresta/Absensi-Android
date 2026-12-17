package com.example.ui.admin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Account
import com.example.model.DeviceScanEvent
import com.example.model.SchoolConfig
import com.example.model.UserRole
import com.example.scanner.CustomFaceTool
import com.example.scanner.ExternalScannerManager
import com.example.scanner.FaceToolMethod
import com.example.scanner.ScannerConnectionStatus
import com.example.ui.components.CameraScannerBox
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScannerPipelineMode
import com.example.ui.components.StatusBadge
import com.example.util.FaceRecognitionHelper
import com.example.util.TimeAndLocationUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AdminAttendanceTab(
    students: List<Account>,
    schoolConfig: SchoolConfig,
    scannerStatus: ScannerConnectionStatus,
    scanEvents: List<DeviceScanEvent>,
    scannerManager: ExternalScannerManager,
    onRecordAttendance: (student: Account, direction: String, method: String, lat: Double, lng: Double, inGeofence: Boolean) -> Unit,
    onToggleWebhook: (Int) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentTimeHHmm by remember { mutableStateOf(TimeAndLocationUtils.nowTimeHHmm()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeHHmm = TimeAndLocationUtils.nowTimeHHmm()
            delay(10_000L)
        }
    }

    val autoDirection = remember(currentTimeHHmm, schoolConfig) {
        TimeAndLocationUtils.resolveAutoAttendanceDirection(currentTimeHHmm, schoolConfig)
    }
    val isLateNow = remember(currentTimeHHmm, schoolConfig, autoDirection) {
        autoDirection == "DATANG" &&
            (TimeAndLocationUtils.parseMinutes(currentTimeHHmm) ?: 0) >
            (TimeAndLocationUtils.parseMinutes(schoolConfig.checkInEnd) ?: 450)
    }

    var currentLat by remember { mutableStateOf(schoolConfig.latitude) }
    var currentLng by remember { mutableStateOf(schoolConfig.longitude) }
    var distanceMeters by remember { mutableStateOf(0.0) }
    var inGeofence by remember { mutableStateOf(true) }
    var locationChecked by remember { mutableStateOf(false) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val refreshLocation: () -> Unit = {
        scope.launch {
            val loc = TimeAndLocationUtils.getCurrentLocation(context)
            if (loc != null) {
                currentLat = loc.latitude
                currentLng = loc.longitude
                val dist = TimeAndLocationUtils.distanceMeters(
                    loc.latitude, loc.longitude, schoolConfig.latitude, schoolConfig.longitude
                )
                distanceMeters = dist
                inGeofence = dist <= schoolConfig.geofenceRadiusMeters
                locationChecked = true
            }
        }
    }

    val locLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (hasLocationPermission) refreshLocation()
    }

    LaunchedEffect(hasLocationPermission, schoolConfig) {
        if (hasLocationPermission) refreshLocation()
    }

    // External scanner inputs
    var webhookPort by remember { mutableStateOf("8088") }
    var pollingUrl by remember { mutableStateOf("http://192.168.1.50:8090/scan/latest") }
    var wsUrl by remember { mutableStateOf("ws://192.168.1.50:8091/ws/scan") }
    var hidInput by remember { mutableStateOf("") }
    var usbDeviceNames by remember { mutableStateOf(scannerManager.refreshUsbDevices()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.testTag("auto_attendance_time_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Schedule,
                        contentDescription = "Deteksi Waktu Presensi Otomatis",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Deteksi Waktu Otomatis • $currentTimeHHmm WIB",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "Datang: ${schoolConfig.checkInStart}–${schoolConfig.checkInEnd} • Pulang: ${schoolConfig.checkOutStart}–${schoolConfig.checkOutEnd}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    StatusBadge(
                        text = when {
                            autoDirection == "PULANG" -> "WAKTU PULANG"
                            isLateNow -> "DATANG (TELAT)"
                            else -> "WAKTU DATANG"
                        },
                        tone = if (isLateNow) "WARNING" else "SUCCESS"
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = "Lokasi Geofence", tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Verifikasi Geofence Sekolah", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (locationChecked) {
                                "Jarak: ${distanceMeters.toInt()} m (Maks ${schoolConfig.geofenceRadiusMeters.toInt()} m)"
                            } else if (!hasLocationPermission) {
                                "Izin GPS belum diaktifkan"
                            } else {
                                "Mengambil koordinat GPS..."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!hasLocationPermission) {
                        FilledTonalButton(
                            onClick = {
                                locLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        ) { Text("Izin GPS") }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusBadge(
                                text = if (inGeofence) "Dalam Radius" else "Di Luar Radius",
                                tone = if (inGeofence) "SUCCESS" else "WARNING"
                            )
                            IconButton(onClick = refreshLocation) {
                                Icon(Icons.Filled.MyLocation, contentDescription = "Perbarui Lokasi")
                            }
                        }
                    }
                }
            }
        }

        item {
            CameraScannerBox(
                mode = ScannerPipelineMode.FACE_AND_BARCODE,
                enrolledCandidates = students,
                statusHint = "Scan wajah atau barcode NISN — Mode Otomatis ($autoDirection)",
                onFaceMatched = { matchedStudent, _ ->
                    onRecordAttendance(matchedStudent, "AUTO", "FACE", currentLat, currentLng, inGeofence)
                },
                onBarcodeScanned = { code ->
                    val student = students.firstOrNull {
                        it.nisnOrNip.equals(code, ignoreCase = true) ||
                            it.username.equals(code, ignoreCase = true)
                    }
                    if (student != null) {
                        onRecordAttendance(student, "AUTO", "BARCODE", currentLat, currentLng, inGeofence)
                    } else {
                        onFeedback("Barcode '$code' tidak cocok dengan NISN siswa manapun.")
                    }
                }
            )
        }

        // External Scanner Integration Section
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Router, contentDescription = "Scanner Eksternal", tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Integrasi Mesin Scanner Eksternal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(scannerStatus.lastMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // 1. Webhook LAN
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = webhookPort,
                            onValueChange = { webhookPort = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Port Webhook LAN") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onToggleWebhook(webhookPort.toIntOrNull() ?: 8088) },
                            modifier = Modifier.testTag("toggle_webhook_button")
                        ) {
                            Text(if (scannerStatus.webhookRunning) "Stop Webhook" else "Aktifkan LAN")
                        }
                    }
                    if (scannerStatus.webhookRunning) {
                        Text(
                            "Endpoint aktif: ${scannerStatus.webhookUrl}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // 2. HTTP Polling LAN
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pollingUrl,
                            onValueChange = { pollingUrl = it },
                            label = { Text("URL HTTP Polling LAN") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                if (scannerStatus.pollingRunning) {
                                    scannerManager.stopHttpPolling()
                                } else {
                                    scannerManager.startHttpPolling(pollingUrl)
                                }
                            }
                        ) {
                            Text(if (scannerStatus.pollingRunning) "Stop" else "Poll")
                        }
                    }

                    // 3. WebSocket
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = wsUrl,
                            onValueChange = { wsUrl = it },
                            label = { Text("URL WebSocket Mesin") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                if (scannerStatus.webSocketConnected) {
                                    scannerManager.disconnectWebSocket()
                                } else {
                                    scannerManager.connectWebSocket(wsUrl)
                                }
                            }
                        ) {
                            Text(if (scannerStatus.webSocketConnected) "Putus" else "Hubung")
                        }
                    }

                    // 4. USB / HID / Bluetooth Scanner Input (auto DATANG/PULANG)
                    OutlinedTextField(
                        value = hidInput,
                        onValueChange = { hidInput = it },
                        label = { Text("Input Scanner USB / HID / Bluetooth (Tekan Enter)") },
                        leadingIcon = { Icon(Icons.Filled.Usb, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val code = hidInput
                                hidInput = ""
                                scope.launch {
                                    scannerManager.handleHidScannerInput(code, "AUTO")
                                        .onSuccess { onFeedback(it) }
                                        .onFailure { onFeedback(it.message ?: "Scan HID gagal") }
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("hid_scanner_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Cloud Bridge: Aktif • USB Terdeteksi: ${usbDeviceNames.size}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        TextButton(onClick = { usbDeviceNames = scannerManager.refreshUsbDevices() }) {
                            Text("Cek USB")
                        }
                    }
                }
            }
        }

        if (scanEvents.isNotEmpty()) {
            item {
                Text("Log Event Scanner Terbaru", style = MaterialTheme.typography.titleSmall)
            }
            items(scanEvents.take(8), key = { it.id }) { ev ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ev.studentName.ifBlank { ev.studentNisn }} (${ev.direction})", style = MaterialTheme.typography.titleSmall)
                            Text("${ev.scanSource} • ${ev.dateKey} ${ev.scanTime}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusBadge(text = if (ev.processed) "Tercatat" else "Antre", tone = if (ev.processed) "SUCCESS" else "WARNING")
                    }
                }
            }
        }
    }
}

@Composable
fun AdminFaceTab(
    students: List<Account>,
    scannerManager: ExternalScannerManager,
    onEnrollFace: (student: Account, embeddingCsv: String, sampleCount: Long) -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var search by remember { mutableStateOf("") }
    var enrollingStudent by remember { mutableStateOf<Account?>(null) }
    val capturedSamples = remember { mutableStateListOf<List<Float>>() }
    var showAddToolDialog by remember { mutableStateOf(false) }

    val customTools by scannerManager.customFaceTools.collectAsStateWithLifecycle()
    val latestExtEmb by scannerManager.latestExternalEmbedding.collectAsStateWithLifecycle()

    val filtered = remember(students, search) {
        students.filter {
            it.userRole == UserRole.SISWA &&
                (search.isBlank() || it.fullName.contains(search, ignoreCase = true) || it.nisnOrNip.contains(search))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Devices, contentDescription = "Alat Perekam Wajah", tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Alat Perekaman Wajah", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Kamera, Galeri Foto, Kamera IP, LAN, WebSocket, USB & SDK", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        FilledTonalButton(
                            onClick = { showAddToolDialog = true },
                            modifier = Modifier.testTag("add_face_tool_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Alat")
                        }
                    }

                    if (customTools.isEmpty()) {
                        Text(
                            "Bawaan aktif: Kamera Perangkat & Unggah Foto Galeri. Tekan '+ Alat' untuk menambah alat eksternal metode apapun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customTools.forEach { tool ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tool.name, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${tool.method.label}${if (tool.endpoint.isNotBlank()) " • ${tool.endpoint.take(36)}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { scannerManager.removeCustomFaceTool(tool.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Hapus Alat", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Cari siswa untuk perekaman wajah...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("face_tab_search")
            )
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Belum Ada Data Siswa",
                    subtitle = "Tambahkan akun siswa di menu Kelola Akun terlebih dahulu."
                )
            }
        } else {
            items(filtered, key = { it.id }) { student ->
                val enrolled = student.faceEmbeddingCsv.isNotBlank()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (enrolled) Icons.Filled.CheckCircle else Icons.Filled.Face,
                            contentDescription = null,
                            tint = if (enrolled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(student.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "NISN: ${student.nisnOrNip} • Kelas ${student.className} • ${student.faceSampleCount} sampel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (enrolled) {
                            IconButton(onClick = { onEnrollFace(student, "", 0L) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus Biometrik", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                capturedSamples.clear()
                                enrollingStudent = student
                            },
                            modifier = Modifier.testTag("enroll_face_${student.id}")
                        ) {
                            Text(if (enrolled) "Rekam Ulang" else "Rekam")
                        }
                    }
                }
            }
        }
    }

    if (showAddToolDialog) {
        AddFaceToolDialog(
            onDismiss = { showAddToolDialog = false },
            onAdd = { name, method, endpoint ->
                scannerManager.addCustomFaceTool(name, method, endpoint)
                onFeedback("Alat perekam wajah '$name' (${method.label}) ditambahkan.")
                showAddToolDialog = false
            }
        )
    }

    enrollingStudent?.let { stu ->
        val targetSamples = 5
        var enrollMethodIdx by remember { mutableIntStateOf(0) } // 0=Kamera, 1=Foto, 2=Alat Eksternal
        var selectedTool by remember(customTools) { mutableStateOf(customTools.firstOrNull()) }
        var manualVectorInput by remember { mutableStateOf("") }
        var busyCapture by remember { mutableStateOf(false) }
        var methodError by remember { mutableStateOf<String?>(null) }

        val photoFacePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            busyCapture = true
            methodError = null
            scope.launch {
                scannerManager.extractEmbeddingFromPhotoUri(uri)
                    .onSuccess { vec ->
                        capturedSamples.add(vec)
                        onFeedback("Wajah terdeteksi dari foto (${capturedSamples.size} sampel).")
                    }
                    .onFailure { err ->
                        methodError = err.message ?: "Wajah tidak terdeteksi di foto."
                    }
                busyCapture = false
            }
        }

        // Listen for incoming embeddings from Webhook/WebSocket/Polling while dialog is open in External mode
        LaunchedEffect(latestExtEmb?.timestampMs, enrollMethodIdx) {
            val incoming = latestExtEmb ?: return@LaunchedEffect
            if (enrollMethodIdx == 2 && capturedSamples.size < targetSamples) {
                capturedSamples.add(incoming.vector)
            }
        }

        AlertDialog(
            onDismissRequest = { enrollingStudent = null },
            title = { Text("Rekam Wajah: ${stu.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = enrollMethodIdx == 0,
                            onClick = { enrollMethodIdx = 0; methodError = null },
                            shape = SegmentedButtonDefaults.itemShape(0, 3)
                        ) { Text("Kamera", maxLines = 1) }
                        SegmentedButton(
                            selected = enrollMethodIdx == 1,
                            onClick = { enrollMethodIdx = 1; methodError = null },
                            shape = SegmentedButtonDefaults.itemShape(1, 3)
                        ) { Text("Foto", maxLines = 1) }
                        SegmentedButton(
                            selected = enrollMethodIdx == 2,
                            onClick = { enrollMethodIdx = 2; methodError = null },
                            shape = SegmentedButtonDefaults.itemShape(2, 3)
                        ) { Text("Alat", maxLines = 1) }
                    }

                    LinearProgressIndicator(
                        progress = { (capturedSamples.size.toFloat() / targetSamples).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Sampel terkumpul: ${capturedSamples.size} / $targetSamples", style = MaterialTheme.typography.labelMedium)

                    when (enrollMethodIdx) {
                        0 -> {
                            CameraScannerBox(
                                mode = ScannerPipelineMode.FACE_ONLY,
                                enrolledCandidates = emptyList(),
                                statusHint = "Posisikan wajah di dalam bingkai",
                                onFaceEmbeddingCaptured = { vec ->
                                    if (capturedSamples.size < targetSamples) {
                                        capturedSamples.add(vec)
                                        if (capturedSamples.size >= targetSamples) {
                                            val avg = FaceRecognitionHelper.averageVectors(capturedSamples.toList())
                                            if (avg != null) {
                                                onEnrollFace(stu, FaceRecognitionHelper.encodeCsv(avg), capturedSamples.size.toLong())
                                                enrollingStudent = null
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        1 -> {
                            OutlinedButton(
                                onClick = {
                                    photoFacePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                enabled = !busyCapture,
                                modifier = Modifier.fillMaxWidth().testTag("pick_face_photo_button")
                            ) {
                                if (busyCapture) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pilih Foto Wajah dari Galeri / File")
                                }
                            }
                            Text(
                                "Pilih 1 atau lebih foto wajah jelas untuk ekstraksi landmark otomatis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        2 -> {
                            if (customTools.isEmpty()) {
                                Text(
                                    "Belum ada alat eksternal terdaftar. Tambahkan melalui tombol '+ Alat' atau tempel vektor biometrik langsung di bawah.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(customTools) { t ->
                                        FilterChip(
                                            selected = selectedTool?.id == t.id,
                                            onClick = { selectedTool = t },
                                            label = { Text(t.name) }
                                        )
                                    }
                                }
                                selectedTool?.let { tool ->
                                    Button(
                                        onClick = {
                                            busyCapture = true
                                            methodError = null
                                            scope.launch {
                                                scannerManager.captureEmbeddingFromExternalTool(tool)
                                                    .onSuccess { vec ->
                                                        capturedSamples.add(vec)
                                                        onFeedback("Sampel wajah diterima dari ${tool.name}")
                                                    }
                                                    .onFailure { err ->
                                                        methodError = err.message ?: "Gagal mengambil data dari ${tool.name}"
                                                    }
                                                busyCapture = false
                                            }
                                        },
                                        enabled = !busyCapture,
                                        modifier = Modifier.fillMaxWidth().testTag("capture_from_external_tool")
                                    ) {
                                        if (busyCapture) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.Filled.CameraAlt, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Ambil Wajah dari ${tool.name}")
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = manualVectorInput,
                                onValueChange = { manualVectorInput = it },
                                label = { Text("Atau tempel vektor/token biometrik (CSV)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    val vec = scannerManager.parseVectorString(manualVectorInput)
                                    if (vec != null) {
                                        capturedSamples.add(vec)
                                        manualVectorInput = ""
                                        methodError = null
                                    } else {
                                        methodError = "Vektor CSV tidak valid (minimal 10 angka)."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Tambah Sampel Vektor") }
                        }
                    }

                    methodError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val avg = FaceRecognitionHelper.averageVectors(capturedSamples.toList())
                        if (avg != null) {
                            onEnrollFace(stu, FaceRecognitionHelper.encodeCsv(avg), capturedSamples.size.toLong())
                            enrollingStudent = null
                        }
                    },
                    enabled = capturedSamples.isNotEmpty(),
                    modifier = Modifier.testTag("save_enrolled_face_button")
                ) { Text("Simpan Sampel") }
            },
            dismissButton = {
                TextButton(onClick = { enrollingStudent = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun AddFaceToolDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, method: FaceToolMethod, endpoint: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(FaceToolMethod.HTTP_SNAPSHOT) }
    var endpoint by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Alat Perekam Wajah") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Alat / Kamera") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("face_tool_name_input")
                )
                Text("Pilih Metode Koneksi:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FaceToolMethod.entries) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it },
                    label = { Text("Alamat / Port / Endpoint (${method.endpointHint})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("face_tool_endpoint_input")
                )
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        errorMsg = "Nama alat wajib diisi."
                    } else {
                        onAdd(name.trim(), method, endpoint.trim())
                    }
                },
                modifier = Modifier.testTag("confirm_add_face_tool")
            ) { Text("Tambahkan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
