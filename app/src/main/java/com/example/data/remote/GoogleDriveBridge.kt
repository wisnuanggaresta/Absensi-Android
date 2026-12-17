package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GoogleDriveBridge {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    const val FOLDER_G7KAIH = "Foto_G7KAIH"
    const val FOLDER_IZIN = "Foto_Izin"
    const val FOLDER_KOREKSI = "Dokumen_Koreksi_Nama"

    fun isValidUrl(url: String): Boolean {
        val clean = url.trim()
        return clean.startsWith("https://", ignoreCase = true) && clean.length <= 300
    }

    fun isDriveUrl(value: String): Boolean {
        val clean = value.trim()
        return clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)
    }

    suspend fun testConnection(bridgeUrl: String, secret: String): Result<String> {
        val payload = JSONObject().apply {
            put("action", "ping")
            if (secret.isNotBlank()) put("secret", secret.trim())
        }
        return postJson(bridgeUrl, payload).map { json ->
            json.optString("message").ifBlank { "Terhubung ke Google Drive Sekolah!" }
        }
    }

    suspend fun uploadImage(
        bridgeUrl: String,
        secret: String,
        folderName: String,
        fileName: String,
        base64Jpeg: String
    ): Result<String> {
        if (base64Jpeg.isBlank()) {
            return Result.failure(IllegalArgumentException("Data gambar kosong."))
        }
        if (isDriveUrl(base64Jpeg)) {
            return Result.success(base64Jpeg.trim())
        }
        val payload = JSONObject().apply {
            put("action", "upload_image")
            if (secret.isNotBlank()) put("secret", secret.trim())
            put("folderName", folderName)
            put("fileName", fileName)
            put("mimeType", "image/jpeg")
            put("base64Data", base64Jpeg)
        }
        return postJson(bridgeUrl, payload).mapCatching { json ->
            val viewUrl = json.optString("viewUrl").trim()
            if (viewUrl.isBlank()) {
                throw IllegalStateException("Respons Drive tidak menyertakan URL gambar.")
            }
            viewUrl
        }
    }

    suspend fun uploadArchive(
        bridgeUrl: String,
        secret: String,
        monthKey: String,
        archiveJson: String,
        csvAttendance: String
    ): Result<String> {
        val payload = JSONObject().apply {
            put("action", "upload_archive")
            if (secret.isNotBlank()) put("secret", secret.trim())
            put("monthKey", monthKey)
            put("jsonContent", archiveJson)
            put("csvAttendance", csvAttendance)
        }
        return postJson(bridgeUrl, payload).map { json ->
            json.optString("jsonUrl").ifBlank { "Arsip $monthKey tersimpan di Drive." }
        }
    }

    suspend fun downloadArchive(
        bridgeUrl: String,
        secret: String,
        monthKey: String
    ): Result<String?> {
        val payload = JSONObject().apply {
            put("action", "download_archive")
            if (secret.isNotBlank()) put("secret", secret.trim())
            put("monthKey", monthKey)
        }
        return postJson(bridgeUrl, payload).map { json ->
            if (json.optBoolean("found", false)) {
                json.optString("jsonContent").takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
    }

    private suspend fun postJson(bridgeUrl: String, payload: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            val cleanUrl = bridgeUrl.trim()
            if (!isValidUrl(cleanUrl)) {
                return@withContext Result.failure(IllegalArgumentException("URL Google Apps Script harus diawali https://"))
            }
            try {
                val body = payload.toString().toRequestBody(JSON_MEDIA)
                val req = Request.Builder()
                    .url(cleanUrl)
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("HTTP ${resp.code} dari Google Drive Bridge")
                        )
                    }
                    val trimmed = raw.trim()
                    if (!trimmed.startsWith("{")) {
                        return@withContext Result.failure(
                            IllegalStateException("Respons bukan JSON. Pastikan akses Web App diatur ke 'Anyone' (Siapa saja).")
                        )
                    }
                    val json = JSONObject(trimmed)
                    if (!json.optBoolean("ok", false)) {
                        val errMsg = json.optString("error").ifBlank { "Operasi Google Drive ditolak." }
                        return@withContext Result.failure(IllegalStateException(errMsg))
                    }
                    Result.success(json)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    const val APPS_SCRIPT_TEMPLATE = """// =========================================================================
// JEMBATAN GOOGLE DRIVE - UPT SMPN 3 PONGGOK (Google Apps Script)
// Langkah pasang:
// 1. Buka https://script.google.com memakai akun Google Sekolah
// 2. Buat Project Baru -> hapus isi Code.gs -> tempel seluruh kode ini -> Simpan
// 3. Opsional: isi BRIDGE_SECRET jika ingin memakai token pengaman tambahan
// 4. Klik Deploy -> New deployment -> Type: Web app
//    - Execute as: Me (akun Drive sekolah)
//    - Who has access: Anyone
// 5. Klik Deploy -> Izinkan akses Google Drive -> Salin Web app URL (/exec)
// 6. Tempel URL tersebut ke menu Pengaturan Admin > Integrasi Google Drive
// =========================================================================

const ROOT_FOLDER_NAME = "UPT_SMPN3_Ponggok";
const BRIDGE_SECRET = ""; // Opsional: isi token rahasia yang sama dengan di Pengaturan Admin

function doGet(e) {
  return jsonOut({ ok: true, service: "UPT SMPN 3 Ponggok Drive Bridge", status: "ready" });
}

function doPost(e) {
  try {
    const raw = e && e.postData && e.postData.contents ? e.postData.contents : "{}";
    const data = JSON.parse(raw);

    if (BRIDGE_SECRET && data.secret !== BRIDGE_SECRET) {
      return jsonOut({ ok: false, error: "Token rahasia Drive Bridge tidak cocok." });
    }

    const root = getOrCreateFolder(DriveApp.getRootFolder(), ROOT_FOLDER_NAME);
    const action = String(data.action || "");

    if (action === "ping") {
      getOrCreateFolder(root, "Foto_G7KAIH");
      getOrCreateFolder(root, "Foto_Izin");
      getOrCreateFolder(root, "Dokumen_Koreksi_Nama");
      getOrCreateFolder(root, "Arsip_Bulanan");
      return jsonOut({
        ok: true,
        message: "Terhubung ke Google Drive folder: " + ROOT_FOLDER_NAME,
        rootFolderId: root.getId()
      });
    }

    if (action === "upload_image") {
      const folderName = sanitizeName(data.folderName || "Foto_Lainnya");
      const fileName = sanitizeName(data.fileName || ("foto_" + Date.now() + ".jpg"));
      const mimeType = data.mimeType || "image/jpeg";
      const b64 = String(data.base64Data || "").replace(/^data:image\/\w+;base64,/, "");
      if (!b64) return jsonOut({ ok: false, error: "Data gambar Base64 kosong." });

      const subFolder = getOrCreateFolder(root, folderName);
      const bytes = Utilities.base64Decode(b64);
      const blob = Utilities.newBlob(bytes, mimeType, fileName);
      const file = subFolder.createFile(blob);
      file.setSharing(DriveApp.Access.ANYONE_WITH_LINK, DriveApp.Permission.VIEW);
      const fileId = file.getId();

      return jsonOut({
        ok: true,
        fileId: fileId,
        viewUrl: "https://drive.google.com/thumbnail?id=" + fileId + "&sz=w1200",
        openUrl: file.getUrl()
      });
    }

    if (action === "upload_archive") {
      const monthKey = sanitizeName(data.monthKey || "");
      if (!monthKey) return jsonOut({ ok: false, error: "monthKey wajib diisi." });

      const archiveRoot = getOrCreateFolder(root, "Arsip_Bulanan");
      const monthFolder = getOrCreateFolder(archiveRoot, monthKey);

      const jsonFileName = "month_" + monthKey + ".json";
      const jsonFile = upsertTextFile(monthFolder, jsonFileName, String(data.jsonContent || "{}"), "application/json");

      if (data.csvAttendance && String(data.csvAttendance).trim().length > 0) {
        const csvFileName = "rekap_presensi_" + monthKey + ".csv";
        upsertTextFile(monthFolder, csvFileName, String(data.csvAttendance), "text/csv");
      }

      return jsonOut({
        ok: true,
        monthKey: monthKey,
        jsonFileId: jsonFile.getId(),
        jsonUrl: jsonFile.getUrl()
      });
    }

    if (action === "download_archive") {
      const monthKey = sanitizeName(data.monthKey || "");
      if (!monthKey) return jsonOut({ ok: false, error: "monthKey wajib diisi." });

      const archiveRoot = getOrCreateFolder(root, "Arsip_Bulanan");
      const monthFolders = archiveRoot.getFoldersByName(monthKey);
      if (!monthFolders.hasNext()) {
        return jsonOut({ ok: true, found: false });
      }
      const monthFolder = monthFolders.next();
      const files = monthFolder.getFilesByName("month_" + monthKey + ".json");
      if (!files.hasNext()) {
        return jsonOut({ ok: true, found: false });
      }
      const content = files.next().getBlob().getDataAsString("UTF-8");
      return jsonOut({ ok: true, found: true, jsonContent: content });
    }

    return jsonOut({ ok: false, error: "Aksi tidak dikenal: " + action });
  } catch (err) {
    return jsonOut({ ok: false, error: String(err) });
  }
}

function getOrCreateFolder(parent, name) {
  const it = parent.getFoldersByName(name);
  return it.hasNext() ? it.next() : parent.createFolder(name);
}

function upsertTextFile(folder, fileName, content, mimeType) {
  const existing = folder.getFilesByName(fileName);
  while (existing.hasNext()) {
    existing.next().setTrashed(true);
  }
  return folder.createFile(fileName, content, mimeType);
}

function sanitizeName(str) {
  return String(str).replace(/[^a-zA-Z0-9._\-]/g, "_").slice(0, 120);
}

function jsonOut(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}"""
}
