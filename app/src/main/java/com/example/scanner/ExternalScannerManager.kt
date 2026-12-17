package com.example.scanner

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.data.repository.SchoolRepository
import com.example.model.AttendanceRecord
import com.example.model.AttendanceStatus
import com.example.model.DeviceScanEvent
import com.example.model.ScannerSource
import com.example.model.SchoolConfig
import com.example.util.FaceRecognitionHelper
import com.example.util.TimeAndLocationUtils
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class FaceToolMethod(val label: String, val endpointHint: String) {
    HTTP_SNAPSHOT("Kamera IP / URL Snapshot HTTP", "http://192.168.1.60/capture"),
    WEBHOOK_LAN("Webhook LAN Server Lokal", "Port 8088 (POST /api/face-enroll)"),
    HTTP_POLL("HTTP Polling LAN", "http://192.168.1.50:8090/face/latest"),
    WEBSOCKET("WebSocket Mesin Wajah", "ws://192.168.1.50:8091/ws/face"),
    USB_HID("USB / OTG / Bluetooth / HID", "Perangkat USB / Scanner Eksternal"),
    CLOUD_BRIDGE("Cloud Bridge / API Eksternal", "device_scan_events"),
    MANUAL_VECTOR("Impor Vektor / Token SDK", "Tempel vektor CSV/JSON")
}

data class CustomFaceTool(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val method: FaceToolMethod,
    val endpoint: String = ""
)

data class ExternalCapturedEmbedding(
    val sourceLabel: String,
    val vector: List<Float>,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ScannerConnectionStatus(
    val webhookRunning: Boolean = false,
    val webhookUrl: String = "",
    val pollingRunning: Boolean = false,
    val webSocketConnected: Boolean = false,
    val cloudBridgeActive: Boolean = true,
    val usbDevicesCount: Int = 0,
    val lastMessage: String = "Siap menerima data dari scanner eksternal"
)

class ExternalScannerManager(
    private val context: Context,
    private val repository: SchoolRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences("external_face_tools", Context.MODE_PRIVATE)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val faceDetector by lazy {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .build()
        FaceDetection.getClient(opts)
    }

    private val _status = MutableStateFlow(ScannerConnectionStatus())
    val status: StateFlow<ScannerConnectionStatus> = _status.asStateFlow()

    private val _customFaceTools = MutableStateFlow<List<CustomFaceTool>>(loadCustomTools())
    val customFaceTools: StateFlow<List<CustomFaceTool>> = _customFaceTools.asStateFlow()

    private val _latestExternalEmbedding = MutableStateFlow<ExternalCapturedEmbedding?>(null)
    val latestExternalEmbedding: StateFlow<ExternalCapturedEmbedding?> = _latestExternalEmbedding.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var webhookJob: Job? = null
    private var pollingJob: Job? = null
    private var activeWebSocket: WebSocket? = null

    fun addCustomFaceTool(name: String, method: FaceToolMethod, endpoint: String) {
        val tool = CustomFaceTool(
            name = name.trim(),
            method = method,
            endpoint = endpoint.trim()
        )
        val updated = _customFaceTools.value + tool
        _customFaceTools.value = updated
        saveCustomTools(updated)
    }

    fun removeCustomFaceTool(id: String) {
        val updated = _customFaceTools.value.filterNot { it.id == id }
        _customFaceTools.value = updated
        saveCustomTools(updated)
    }

    private fun loadCustomTools(): List<CustomFaceTool> {
        val raw = prefs.getString("tools_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val method = FaceToolMethod.entries.firstOrNull { it.name == obj.optString("method") }
                        ?: FaceToolMethod.HTTP_SNAPSHOT
                    add(
                        CustomFaceTool(
                            id = obj.optString("id"),
                            name = obj.optString("name"),
                            method = method,
                            endpoint = obj.optString("endpoint")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCustomTools(list: List<CustomFaceTool>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("name", t.name)
                    put("method", t.method.name)
                    put("endpoint", t.endpoint)
                }
            )
        }
        prefs.edit().putString("tools_json", arr.toString()).apply()
    }

    suspend fun extractEmbeddingFromPhotoUri(uri: Uri): Result<List<Float>> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Tidak dapat membuka foto."))
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext Result.failure(IllegalStateException("Format gambar tidak didukung."))
            val res = extractEmbeddingFromBitmap(bmp)
            bmp.recycle()
            res
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun captureEmbeddingFromExternalTool(tool: CustomFaceTool): Result<List<Float>> = withContext(Dispatchers.IO) {
        try {
            when (tool.method) {
                FaceToolMethod.HTTP_SNAPSHOT -> {
                    if (tool.endpoint.isBlank()) {
                        return@withContext Result.failure(IllegalArgumentException("URL snapshot kamera belum diisi."))
                    }
                    val req = Request.Builder().url(tool.endpoint.trim()).get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            return@withContext Result.failure(IllegalStateException("HTTP ${resp.code} dari ${tool.name}"))
                        }
                        val bytes = resp.body?.bytes()
                            ?: return@withContext Result.failure(IllegalStateException("Respon kosong dari kamera."))
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?: return@withContext Result.failure(IllegalStateException("Kamera tidak mengembalikan gambar valid."))
                        val res = extractEmbeddingFromBitmap(bmp)
                        bmp.recycle()
                        res.onSuccess { vec ->
                            _latestExternalEmbedding.value = ExternalCapturedEmbedding(tool.name, vec)
                        }
                        res
                    }
                }

                FaceToolMethod.HTTP_POLL -> {
                    if (tool.endpoint.isBlank()) {
                        return@withContext Result.failure(IllegalArgumentException("URL HTTP Polling belum diisi."))
                    }
                    val req = Request.Builder().url(tool.endpoint.trim()).get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful || body.isBlank()) {
                            return@withContext Result.failure(IllegalStateException("Gagal polling ke ${tool.name}"))
                        }
                        parseEmbeddingFromJsonOrImage(body, tool.name)
                    }
                }

                FaceToolMethod.WEBHOOK_LAN -> {
                    if (!status.value.webhookRunning) {
                        val port = tool.endpoint.filter { it.isDigit() }.toIntOrNull() ?: 8088
                        startWebhookServer(port)
                    }
                    val latest = _latestExternalEmbedding.value
                    if (latest != null) {
                        Result.success(latest.vector)
                    } else {
                        Result.failure(IllegalStateException("Webhook aktif di ${status.value.webhookUrl}. Kirim JSON {embedding / imageBase64} dari alat."))
                    }
                }

                FaceToolMethod.WEBSOCKET -> {
                    if (tool.endpoint.isNotBlank() && !status.value.webSocketConnected) {
                        connectWebSocket(tool.endpoint)
                    }
                    val latest = _latestExternalEmbedding.value
                    if (latest != null) {
                        Result.success(latest.vector)
                    } else {
                        Result.failure(IllegalStateException("WebSocket terhubung. Menunggu kiriman frame/embedding dari ${tool.name}."))
                    }
                }

                FaceToolMethod.USB_HID -> {
                    val usb = refreshUsbDevices()
                    val latest = _latestExternalEmbedding.value
                    if (latest != null) {
                        Result.success(latest.vector)
                    } else {
                        Result.failure(IllegalStateException("USB terdeteksi: ${usb.size} perangkat. Masukkan vektor/token atau kirim melalui bridge USB."))
                    }
                }

                FaceToolMethod.CLOUD_BRIDGE -> {
                    val latest = _latestExternalEmbedding.value
                    if (latest != null) {
                        Result.success(latest.vector)
                    } else {
                        Result.failure(IllegalStateException("Menunggu data biometrik dari Cloud Bridge."))
                    }
                }

                FaceToolMethod.MANUAL_VECTOR -> {
                    val parsed = parseVectorString(tool.endpoint)
                    if (parsed != null) {
                        Result.success(parsed)
                    } else {
                        Result.failure(IllegalArgumentException("Format vektor CSV/JSON tidak valid (minimal 10 angka)."))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseVectorString(raw: String): List<Float>? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val cleaned = trimmed.removePrefix("[").removeSuffix("]")
        return FaceRecognitionHelper.decodeCsv(cleaned)
    }

    private suspend fun parseEmbeddingFromJsonOrImage(rawJson: String, sourceLabel: String): Result<List<Float>> {
        return try {
            val obj = JSONObject(rawJson)
            val embStr = obj.optString("embedding", obj.optString("faceEmbeddingCsv", ""))
            if (embStr.isNotBlank()) {
                val vec = parseVectorString(embStr)
                    ?: return Result.failure(IllegalStateException("Vektor embedding dari $sourceLabel tidak valid."))
                _latestExternalEmbedding.value = ExternalCapturedEmbedding(sourceLabel, vec)
                return Result.success(vec)
            }
            val imgB64 = obj.optString("imageBase64", obj.optString("photoBase64", ""))
            if (imgB64.isNotBlank()) {
                val bytes = Base64.decode(imgB64.substringAfter(","), Base64.DEFAULT)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return Result.failure(IllegalStateException("Gambar Base64 tidak valid."))
                val res = extractEmbeddingFromBitmap(bmp)
                bmp.recycle()
                res.onSuccess { vec ->
                    _latestExternalEmbedding.value = ExternalCapturedEmbedding(sourceLabel, vec)
                }
                return res
            }
            Result.failure(IllegalStateException("Payload dari $sourceLabel tidak berisi 'embedding' atau 'imageBase64'."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun extractEmbeddingFromBitmap(bitmap: Bitmap): Result<List<Float>> {
        val input = InputImage.fromBitmap(bitmap, 0)
        val faces = faceDetector.process(input).await()
        val firstFace = faces.firstOrNull()
            ?: return Result.failure(IllegalStateException("Tidak ada wajah yang terdeteksi pada gambar dari alat ini."))
        val emb = FaceRecognitionHelper.extractEmbedding(firstFace)
            ?: return Result.failure(IllegalStateException("Landmark wajah kurang jelas. Pastikan wajah menghadap kamera dengan cahaya cukup."))
        return Result.success(emb)
    }

    fun refreshUsbDevices(): List<String> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val list = usbManager?.deviceList?.values?.map {
            "${it.productName ?: "USB Device"} (VID:${it.vendorId} PID:${it.productId})"
        }.orEmpty()
        _status.value = _status.value.copy(usbDevicesCount = list.size)
        return list
    }

    fun getLocalIpAddress(): String {
        return try {
            NetworkInterface.getNetworkInterfaces()?.toList()?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
                ?.hostAddress ?: "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    fun startWebhookServer(port: Int = 8088) {
        if (webhookJob?.isActive == true) return
        val ip = getLocalIpAddress()
        webhookJob = scope.launch {
            try {
                val ss = ServerSocket(port)
                serverSocket = ss
                _status.value = _status.value.copy(
                    webhookRunning = true,
                    webhookUrl = "http://$ip:$port/api/scan",
                    lastMessage = "Webhook LAN aktif di http://$ip:$port/api/scan"
                )
                while (isActive && !ss.isClosed) {
                    val client = ss.accept()
                    launch {
                        client.use { sock ->
                            val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                            val writer = PrintWriter(sock.getOutputStream(), true)
                            var contentLength = 0
                            var line = reader.readLine()
                            while (!line.isNullOrEmpty()) {
                                if (line.lowercase().startsWith("content-length:")) {
                                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                                }
                                line = reader.readLine()
                            }
                            val bodyChars = CharArray(contentLength.coerceIn(0, 524288))
                            if (contentLength > 0) {
                                reader.read(bodyChars, 0, bodyChars.size)
                            }
                            val body = String(bodyChars)
                            val ok = processJsonPayload(body, ScannerSource.WEBHOOK_LAN)
                            val respJson = if (ok) """{"status":"ok"}""" else """{"status":"ignored"}"""
                            writer.print("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${respJson.length}\r\n\r\n$respJson")
                            writer.flush()
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _status.value = _status.value.copy(
                        webhookRunning = false,
                        lastMessage = "Webhook berhenti: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun stopWebhookServer() {
        webhookJob?.cancel()
        webhookJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
        _status.value = _status.value.copy(
            webhookRunning = false,
            lastMessage = "Webhook LAN dihentikan"
        )
    }

    fun startHttpPolling(url: String, intervalSeconds: Long = 5L) {
        stopHttpPolling()
        if (url.isBlank()) return
        pollingJob = scope.launch {
            _status.value = _status.value.copy(
                pollingRunning = true,
                lastMessage = "HTTP Polling LAN berjalan ke $url"
            )
            while (isActive) {
                try {
                    val req = Request.Builder().url(url.trim()).get().build()
                    httpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful && body.isNotBlank()) {
                            processJsonPayload(body, ScannerSource.HTTP_POLL)
                        }
                    }
                } catch (e: Exception) {
                    _status.value = _status.value.copy(lastMessage = "Polling error: ${e.localizedMessage}")
                }
                delay(intervalSeconds.coerceAtLeast(2L) * 1000L)
            }
        }
    }

    fun stopHttpPolling() {
        pollingJob?.cancel()
        pollingJob = null
        _status.value = _status.value.copy(pollingRunning = false)
    }

    fun connectWebSocket(wsUrl: String) {
        disconnectWebSocket()
        if (wsUrl.isBlank()) return
        try {
            val req = Request.Builder().url(wsUrl.trim()).build()
            activeWebSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _status.value = _status.value.copy(
                        webSocketConnected = true,
                        lastMessage = "WebSocket terhubung ke $wsUrl"
                    )
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    scope.launch {
                        processJsonPayload(text, ScannerSource.WEBSOCKET)
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    _status.value = _status.value.copy(
                        webSocketConnected = false,
                        lastMessage = "WebSocket terputus: ${t.localizedMessage}"
                    )
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    _status.value = _status.value.copy(webSocketConnected = false)
                }
            })
        } catch (e: Exception) {
            _status.value = _status.value.copy(
                webSocketConnected = false,
                lastMessage = "WebSocket gagal: ${e.localizedMessage}"
            )
        }
    }

    fun disconnectWebSocket() {
        activeWebSocket?.close(1000, "Closed by user")
        activeWebSocket = null
        _status.value = _status.value.copy(webSocketConnected = false)
    }

    suspend fun handleHidScannerInput(rawNisn: String, direction: String = "AUTO"): Result<String> {
        val nisn = rawNisn.trim()
        if (nisn.isBlank()) return Result.failure(IllegalArgumentException("Kode scanner kosong."))
        val processed = processScanForStudent(
            nisn = nisn,
            deviceId = "USB-HID-Terminal",
            source = ScannerSource.USB_HID,
            direction = direction,
            confidence = 1.0
        )
        return if (processed != null) {
            Result.success(processed)
        } else {
            Result.failure(IllegalStateException("Siswa dengan NISN $nisn tidak ditemukan."))
        }
    }

    suspend fun processCloudBridgeEvent(event: DeviceScanEvent): String? {
        if (event.processed) return null
        val msg = processScanForStudent(
            nisn = event.studentNisn,
            deviceId = event.deviceId,
            source = ScannerSource.fromRaw(event.scanSource),
            direction = event.direction,
            confidence = event.confidence
        )
        repository.recordDeviceScanEvent(event.copy(processed = true))
        return msg
    }

    private suspend fun processJsonPayload(rawJson: String, source: ScannerSource): Boolean {
        return try {
            val obj = JSONObject(rawJson)
            // If payload carries embedding or imageBase64 for face enrollment, store it too!
            if (obj.has("embedding") || obj.has("faceEmbeddingCsv") || obj.has("imageBase64") || obj.has("photoBase64")) {
                parseEmbeddingFromJsonOrImage(rawJson, source.label)
            }
            val nisn = obj.optString("nisn", obj.optString("studentNisn", "")).trim()
            if (nisn.isBlank()) {
                return obj.has("embedding") || obj.has("faceEmbeddingCsv") || obj.has("imageBase64")
            }
            val deviceId = obj.optString("deviceId", source.name)
            val direction = obj.optString("direction", "AUTO")
            val confidence = obj.optDouble("confidence", 0.95)
            processScanForStudent(nisn, deviceId, source, direction, confidence) != null
        } catch (e: Exception) {
            Log.w("ScannerMgr", "Invalid JSON payload: ${e.message}")
            false
        }
    }

    suspend fun processScanForStudent(
        nisn: String,
        deviceId: String,
        source: ScannerSource,
        direction: String,
        confidence: Double
    ): String? {
        val student = repository.getAccountByNisn(nisn) ?: return null
        val dateKey = TimeAndLocationUtils.todayDateKey()
        val nowTime = TimeAndLocationUtils.nowTimeHHmm()
        val recordId = "${dateKey}_${student.id}"

        val cfg = repository.schoolConfig.firstOrNull() ?: SchoolConfig()
        val existing = repository.attendance.firstOrNull()
            ?.firstOrNull { it.id == recordId }

        val effectiveDir = when (direction.uppercase()) {
            "DATANG", "IN" -> "DATANG"
            "PULANG", "OUT" -> "PULANG"
            else -> TimeAndLocationUtils.resolveAutoAttendanceDirection(nowTime, cfg)
        }

        val isLate = effectiveDir == "DATANG" &&
            (TimeAndLocationUtils.parseMinutes(nowTime) ?: 0) > (TimeAndLocationUtils.parseMinutes(cfg.checkInEnd) ?: 450)

        val updated = if (effectiveDir == "DATANG") {
            (existing ?: AttendanceRecord(
                id = recordId,
                userId = student.linkedUid.ifBlank { "unlinked" },
                studentAccountId = student.id,
                studentName = student.fullName,
                studentNisn = student.nisnOrNip,
                className = student.className,
                dateKey = dateKey
            )).copy(
                checkInTime = existing?.checkInTime?.ifBlank { nowTime } ?: nowTime,
                checkInMethod = existing?.checkInMethod?.ifBlank { source.name } ?: source.name,
                checkInInGeofence = true,
                status = if (isLate) AttendanceStatus.TERLAMBAT.name else AttendanceStatus.HADIR.name
            )
        } else {
            (existing ?: AttendanceRecord(
                id = recordId,
                userId = student.linkedUid.ifBlank { "unlinked" },
                studentAccountId = student.id,
                studentName = student.fullName,
                studentNisn = student.nisnOrNip,
                className = student.className,
                dateKey = dateKey
            )).copy(
                checkOutTime = nowTime,
                checkOutMethod = source.name,
                status = existing?.status ?: AttendanceStatus.HADIR.name
            )
        }

        repository.saveAttendanceAndSyncDzuhurIfNeeded(updated)
        repository.recordDeviceScanEvent(
            DeviceScanEvent(
                deviceId = deviceId,
                deviceName = source.label,
                scanSource = source.name,
                studentNisn = student.nisnOrNip,
                studentName = student.fullName,
                direction = effectiveDir,
                confidence = confidence,
                processed = true,
                dateKey = dateKey,
                scanTime = nowTime
            )
        )
        val summary = "${student.fullName} (${student.className}) tercatat $effectiveDir pukul $nowTime via ${source.label}"
        _status.value = _status.value.copy(lastMessage = summary)
        return summary
    }
}

class LanWebhookService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channelId = "lan_scanner_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Layanan Scanner LAN", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val notif: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Webhook Scanner LAN Aktif")
            .setContentText("Menerima data presensi & wajah mesin scanner eksternal")
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(9001, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(9001, notif)
        }
        return START_STICKY
    }
}
