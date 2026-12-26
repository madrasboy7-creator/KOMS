package com.koms.app.core.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.MediaSignedUploadRequestDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private const val MAX_MEDIA_BYTES = 5 * 1024 * 1024
private val ALLOWED_IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
private val ALLOWED_DOC_MIMES = ALLOWED_IMAGE_MIMES + "application/pdf"

data class PickedMediaPayload(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
)

data class UploadedMediaRef(
    val mediaId: String,
    val resolvedUrl: String,
    val objectPath: String,
)

object KomsMediaUploadHelper {
    suspend fun readAndValidatePickedMedia(
        context: Context,
        uri: Uri,
        allowPdf: Boolean = false,
    ): Result<PickedMediaPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
            val allowed = if (allowPdf) ALLOWED_DOC_MIMES else ALLOWED_IMAGE_MIMES
            require(mime in allowed) {
                if (allowPdf) {
                    "Unsupported file type ($mime). Allowed: JPEG, PNG, WebP, or PDF."
                } else {
                    "Unsupported image format ($mime). Allowed: JPEG, PNG, WebP."
                }
            }
            var fileName = if (mime == "application/pdf") {
                "koms_doc_${System.currentTimeMillis()}.pdf"
            } else {
                "koms_photo_${System.currentTimeMillis()}.jpg"
            }
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected file")
            require(bytes.isNotEmpty() && bytes.size <= MAX_MEDIA_BYTES) {
                "File size (${bytes.size / 1024} KB) must be between 1 byte and 5 MB."
            }
            PickedMediaPayload(
                fileName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_"),
                mimeType = mime,
                bytes = bytes,
            )
        }
    }

    suspend fun uploadToSupabaseMedia(
        apiService: KomsApiService,
        bucketName: String,
        folder: String,
        dojoId: String?,
        visibility: String = "PRIVATE",
        payload: PickedMediaPayload,
    ): Result<UploadedMediaRef> = withContext(Dispatchers.IO) {
        runCatching {
            val objectPath = "$folder/${System.currentTimeMillis()}_${payload.fileName}"
            val signed = apiService.createMediaSignedUpload(
                MediaSignedUploadRequestDto(
                    bucketName = bucketName,
                    objectPath = objectPath,
                    mimeType = payload.mimeType,
                    byteSize = payload.bytes.size,
                    visibility = visibility,
                    dojoId = dojoId,
                ),
            )
            val uploadUrl = signed.signedUploadUrl
            if (!uploadUrl.isNullOrBlank()) {
                val client = OkHttpClient()
                val req = Request.Builder()
                    .url(uploadUrl)
                    .put(payload.bytes.toRequestBody(payload.mimeType.toMediaType()))
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("Storage upload failed with HTTP ${resp.code}")
                    }
                }
            }
            UploadedMediaRef(
                mediaId = signed.mediaId,
                resolvedUrl = signed.publicUrl ?: signed.objectPath,
                objectPath = signed.objectPath,
            )
        }
    }
}
