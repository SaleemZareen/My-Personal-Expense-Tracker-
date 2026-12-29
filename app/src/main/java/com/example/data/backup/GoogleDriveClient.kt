package com.example.data.backup

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DriveBackupItem(
    val fileId: String,
    val name: String,
    val createdTimeMillis: Long,
    val sizeBytes: Long,
    val backupVersion: Int,
    val appVersion: String,
    val ownerAccountHash: String,
    val recordSummary: String,
    val encryptionMode: String = BackupEncryptionMode.LEGACY_KEYSTORE_V1.id
)

sealed class DriveError(override val message: String, cause: Throwable? = null) : IOException(message, cause) {
    class AuthExpired(msg: String = "Google Drive authorization expired. Please sign in again.") : DriveError(msg)
    class InsufficientStorage(msg: String = "Not enough Google Drive storage space for this backup.") : DriveError(msg)
    class NetworkFailure(msg: String = "Network connection unavailable. Please check your internet connection.", cause: Throwable? = null) : DriveError(msg, cause)
    class InterruptedUpload(msg: String = "Backup upload was interrupted. Existing Drive backups remain safe.", cause: Throwable? = null) : DriveError(msg, cause)
    class NotFound(msg: String = "Selected backup file was not found in Google Drive.") : DriveError(msg)
    class ApiError(val statusCode: Int, msg: String) : DriveError(msg)
}

interface DriveTransport {
    fun execute(request: DriveHttpRequest): DriveHttpResponse
}

data class DriveHttpRequest(
    val method: String,
    val url: String,
    val accessToken: String,
    val contentType: String? = null,
    val body: ByteArray? = null
)

data class DriveHttpResponse(
    val code: Int,
    val body: ByteArray
) {
    val bodyText: String get() = String(body, Charsets.UTF_8)
}

/**
 * Default OkHttp transport targeting official Google Drive REST API v3 over HTTPS only.
 * Never logs Authorization headers or payload contents.
 */
class OkHttpDriveTransport(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) : DriveTransport {
    override fun execute(request: DriveHttpRequest): DriveHttpResponse {
        require(request.url.startsWith("https://www.googleapis.com/")) {
            "Refusing non-Google Drive HTTPS endpoint."
        }
        val reqBody = request.body?.let { bytes ->
            bytes.toRequestBody((request.contentType ?: "application/octet-stream").toMediaType())
        }
        val built = Request.Builder()
            .url(request.url)
            .header("Authorization", "Bearer ${request.accessToken}")
            .method(request.method, reqBody)
            .build()
        return try {
            client.newCall(built).execute().use { resp ->
                DriveHttpResponse(code = resp.code, body = resp.body?.bytes() ?: ByteArray(0))
            }
        } catch (e: IOException) {
            throw DriveError.NetworkFailure(cause = e)
        }
    }
}

/**
 * Official Google Drive REST API v3 client scoped strictly to drive.file.
 * Creates/uses the "My Finance Manager" folder, uploads new timestamped backups without
 * overwriting or deleting older backups on failure, and filters listings by account hash.
 */
class GoogleDriveClient(
    private val transport: DriveTransport = OkHttpDriveTransport()
) {
    companion object {
        const val APP_FOLDER_NAME = "My Finance Manager"
        const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
        const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,size,createdTime,appProperties"
        const val BACKUP_MIME = "application/octet-stream"
        const val FOLDER_MIME = "application/vnd.google-apps.folder"
    }

    fun ensureAppFolder(accessToken: String): String {
        val query = "name = '$APP_FOLDER_NAME' and mimeType = '$FOLDER_MIME' and trashed = false"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val listUrl = "$DRIVE_FILES_URL?q=$encodedQuery&spaces=drive&fields=files(id,name)&pageSize=5"
        val listResp = executeOrThrow(
            DriveHttpRequest(method = "GET", url = listUrl, accessToken = accessToken)
        )
        val existingFiles = JSONObject(listResp.bodyText).optJSONArray("files")
        if (existingFiles != null && existingFiles.length() > 0) {
            return existingFiles.getJSONObject(0).getString("id")
        }

        val createMeta = JSONObject().apply {
            put("name", APP_FOLDER_NAME)
            put("mimeType", FOLDER_MIME)
        }.toString().toByteArray(Charsets.UTF_8)

        val createResp = executeOrThrow(
            DriveHttpRequest(
                method = "POST",
                url = "$DRIVE_FILES_URL?fields=id",
                accessToken = accessToken,
                contentType = "application/json; charset=UTF-8",
                body = createMeta
            )
        )
        return JSONObject(createResp.bodyText).getString("id")
    }

    /**
     * Uploads a NEW timestamped encrypted backup file into "My Finance Manager".
     * Existing backups are never overwritten or deleted if this upload fails.
     */
    fun uploadEncryptedBackup(
        accessToken: String,
        folderId: String,
        fileName: String,
        encryptedBytes: ByteArray,
        metadata: EncryptedBackupMetadata
    ): DriveBackupItem {
        val boundary = "mfm_drive_boundary_${System.nanoTime()}"
        val metaJson = JSONObject().apply {
            put("name", fileName)
            put("parents", org.json.JSONArray().put(folderId))
            put("mimeType", BACKUP_MIME)
            put("appProperties", JSONObject().apply {
                put("mfmBackup", "true")
                put("mfmVersion", metadata.backupVersion.toString())
                put("mfmAppVersion", metadata.appVersion.take(24))
                put("mfmOwnerHash", metadata.ownerAccountHash)
                put("mfmCreatedAt", metadata.createdAtMillis.toString())
                put("mfmSummary", metadata.recordSummary.take(100))
                put("mfmEncMode", metadata.encryptionMode.id)
            })
        }.toString()

        val multipartBody = buildMultipartBody(boundary, metaJson, encryptedBytes)
        val resp = try {
            executeOrThrow(
                DriveHttpRequest(
                    method = "POST",
                    url = DRIVE_UPLOAD_URL,
                    accessToken = accessToken,
                    contentType = "multipart/related; boundary=$boundary",
                    body = multipartBody
                )
            )
        } catch (e: DriveError.NetworkFailure) {
            throw DriveError.InterruptedUpload(cause = e)
        }

        val obj = JSONObject(resp.bodyText)
        return DriveBackupItem(
            fileId = obj.getString("id"),
            name = obj.optString("name", fileName),
            createdTimeMillis = metadata.createdAtMillis,
            sizeBytes = obj.optString("size").toLongOrNull() ?: encryptedBytes.size.toLong(),
            backupVersion = metadata.backupVersion,
            appVersion = metadata.appVersion,
            ownerAccountHash = metadata.ownerAccountHash,
            recordSummary = metadata.recordSummary,
            encryptionMode = metadata.encryptionMode.id
        )
    }

    /**
     * Replaces an existing backup file's encrypted bytes in-place (used solely when the user
     * explicitly changes their recovery password and chooses to re-encrypt existing Drive backups).
     */
    fun updateBackupFile(
        accessToken: String,
        fileId: String,
        fileName: String,
        encryptedBytes: ByteArray,
        metadata: EncryptedBackupMetadata
    ): DriveBackupItem {
        val safeId = URLEncoder.encode(fileId, "UTF-8")
        val boundary = "mfm_drive_boundary_${System.nanoTime()}"
        val metaJson = JSONObject().apply {
            put("name", fileName)
            put("appProperties", JSONObject().apply {
                put("mfmBackup", "true")
                put("mfmVersion", metadata.backupVersion.toString())
                put("mfmAppVersion", metadata.appVersion.take(24))
                put("mfmOwnerHash", metadata.ownerAccountHash)
                put("mfmCreatedAt", metadata.createdAtMillis.toString())
                put("mfmSummary", metadata.recordSummary.take(100))
                put("mfmEncMode", metadata.encryptionMode.id)
            })
        }.toString()
        val multipartBody = buildMultipartBody(boundary, metaJson, encryptedBytes)
        val url = "https://www.googleapis.com/upload/drive/v3/files/$safeId?uploadType=multipart&fields=id,name,size,appProperties"
        val resp = try {
            executeOrThrow(
                DriveHttpRequest(
                    method = "PATCH",
                    url = url,
                    accessToken = accessToken,
                    contentType = "multipart/related; boundary=$boundary",
                    body = multipartBody
                )
            )
        } catch (e: DriveError.NetworkFailure) {
            throw DriveError.InterruptedUpload(cause = e)
        }
        val obj = JSONObject(resp.bodyText)
        return DriveBackupItem(
            fileId = obj.optString("id", fileId),
            name = obj.optString("name", fileName),
            createdTimeMillis = metadata.createdAtMillis,
            sizeBytes = obj.optString("size").toLongOrNull() ?: encryptedBytes.size.toLong(),
            backupVersion = metadata.backupVersion,
            appVersion = metadata.appVersion,
            ownerAccountHash = metadata.ownerAccountHash,
            recordSummary = metadata.recordSummary,
            encryptionMode = metadata.encryptionMode.id
        )
    }

    /**
     * Lists available backups inside "My Finance Manager", strictly filtered to the signed-in account hash
     * so switching Google accounts never mixes backups.
     */
    fun listBackupsForAccount(
        accessToken: String,
        folderId: String,
        ownerAccountId: String
    ): List<DriveBackupItem> {
        val expectedHash = BackupEnvelopeCodec.hashAccountId(ownerAccountId)
        val query = "'$folderId' in parents and trashed = false and appProperties has { key='mfmBackup' and value='true' }"
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
        val url = "$DRIVE_FILES_URL?q=$encodedQuery&spaces=drive&orderBy=createdTime%20desc&fields=files(id,name,size,createdTime,appProperties)&pageSize=50"
        val resp = executeOrThrow(DriveHttpRequest(method = "GET", url = url, accessToken = accessToken))
        val arr = JSONObject(resp.bodyText).optJSONArray("files") ?: return emptyList()

        val items = mutableListOf<DriveBackupItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val props = obj.optJSONObject("appProperties") ?: JSONObject()
            val ownerHash = props.optString("mfmOwnerHash", "")
            // Strictly isolate backups per Google account
            if (ownerHash.isNotBlank() && ownerHash != expectedHash) continue
            val rawVersion = props.optString("mfmVersion").toIntOrNull() ?: 1
            val encMode = props.optString("mfmEncMode").takeIf { it.isNotBlank() }
                ?: if (rawVersion >= BackupEnvelopeCodec.PORTABLE_BACKUP_VERSION) {
                    BackupEncryptionMode.PORTABLE_V2.id
                } else {
                    BackupEncryptionMode.LEGACY_KEYSTORE_V1.id
                }
            items.add(
                DriveBackupItem(
                    fileId = obj.getString("id"),
                    name = obj.optString("name", "backup.mfm"),
                    createdTimeMillis = props.optString("mfmCreatedAt").toLongOrNull() ?: 0L,
                    sizeBytes = obj.optString("size").toLongOrNull() ?: 0L,
                    backupVersion = rawVersion,
                    appVersion = props.optString("mfmAppVersion", "1.0"),
                    ownerAccountHash = ownerHash,
                    recordSummary = props.optString("mfmSummary", ""),
                    encryptionMode = encMode
                )
            )
        }
        return items.sortedByDescending { it.createdTimeMillis }
    }

    fun downloadBackup(accessToken: String, fileId: String): ByteArray {
        val safeId = URLEncoder.encode(fileId, "UTF-8")
        val url = "$DRIVE_FILES_URL/$safeId?alt=media"
        return executeOrThrow(DriveHttpRequest(method = "GET", url = url, accessToken = accessToken)).body
    }

    private fun executeOrThrow(request: DriveHttpRequest): DriveHttpResponse {
        val resp = try {
            transport.execute(request)
        } catch (e: DriveError) {
            throw e
        } catch (e: IOException) {
            throw DriveError.NetworkFailure(cause = e)
        }
        if (resp.code in 200..299) return resp
        val bodyText = resp.bodyText
        when (resp.code) {
            401 -> throw DriveError.AuthExpired()
            404 -> throw DriveError.NotFound()
            507 -> throw DriveError.InsufficientStorage()
            403 -> {
                if (bodyText.contains("storageQuotaExceeded", ignoreCase = true) ||
                    bodyText.contains("quota", ignoreCase = true)
                ) {
                    throw DriveError.InsufficientStorage()
                }
                throw DriveError.AuthExpired("Access denied to Google Drive folder. Please re-authorize Drive access.")
            }
            else -> throw DriveError.ApiError(
                statusCode = resp.code,
                msg = "Google Drive request failed (HTTP ${resp.code}). Please try again."
            )
        }
    }

    private fun buildMultipartBody(boundary: String, metadataJson: String, fileBytes: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val head = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadataJson)
            append("\r\n--$boundary\r\n")
            append("Content-Type: $BACKUP_MIME\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        val tail = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
        out.write(head)
        out.write(fileBytes)
        out.write(tail)
        return out.toByteArray()
    }
}
