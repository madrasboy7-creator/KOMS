package com.koms.app.feature.grandmaster.cms

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koms.app.core.network.GmMediaItemDto
import com.koms.app.core.network.KomsApiService
import com.koms.app.core.network.MediaSignedUploadRequestDto
import com.koms.app.feature.grandmaster.GmSoftCardBorder
import com.koms.app.ui.theme.KomsAccentCrimson
import com.koms.app.ui.theme.KomsLightCanvas
import com.koms.app.ui.theme.KomsObsidian
import com.koms.app.ui.theme.KomsWarmGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URL

private const val MAX_MEDIA_BYTES = 5 * 1024 * 1024
private val ALLOWED_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

data class PickedImagePayload(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
)

suspend fun readAndValidatePickedImage(context: Context, uri: Uri): Result<PickedImagePayload> =
    withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
            require(mime in ALLOWED_MIMES) {
                "Unsupported image format ($mime). Allowed: JPEG, PNG, WebP."
            }
            var fileName = "koms_upload_${System.currentTimeMillis()}.jpg"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) fileName = cursor.getString(idx) ?: fileName
                }
            }
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected image")
            require(bytes.isNotEmpty() && bytes.size <= MAX_MEDIA_BYTES) {
                "Image size (${bytes.size / 1024} KB) must be between 1 byte and 5 MB."
            }
            PickedImagePayload(
                fileName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_"),
                mimeType = mime,
                bytes = bytes,
            )
        }
    }

suspend fun uploadImageToSupabaseMedia(
    apiService: KomsApiService,
    bucketName: String,
    folder: String,
    payload: PickedImagePayload,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val objectPath = "$folder/${System.currentTimeMillis()}_${payload.fileName}"
        val signed = apiService.createMediaSignedUpload(
            MediaSignedUploadRequestDto(
                bucketName = bucketName,
                objectPath = objectPath,
                mimeType = payload.mimeType,
                byteSize = payload.bytes.size,
                visibility = if (bucketName == "koms-public" || bucketName == "organisation-assets") "PUBLIC" else "PRIVATE",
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
        signed.publicUrl ?: signed.objectPath
    }
}

@Composable
fun GmRemoteImagePreview(
    imageUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(imageUrl) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(imageUrl) {
        bitmap = null
        if (!imageUrl.isNullOrBlank() && (imageUrl.startsWith("http://") || imageUrl.startsWith("https://"))) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    URL(imageUrl).openStream().use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(KomsLightCanvas),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = contentDescription,
                tint = KomsWarmGold,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
fun GmMediaPickerDialog(
    mediaItems: List<GmMediaItemDto>,
    onDismiss: () -> Unit,
    onSelectUrl: (String) -> Unit,
    onUploadUri: suspend (Uri) -> Result<String>,
    onDeleteMedia: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                isUploading = true
                errorMsg = null
                onUploadUri(uri)
                    .onSuccess { url ->
                        isUploading = false
                        onSelectUrl(url)
                    }
                    .onFailure { err ->
                        isUploading = false
                        errorMsg = err.message ?: "Upload failed"
                    }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select or Upload Media") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { launcher.launch("image/*") },
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Text(if (isUploading) " Uploading..." else " Upload Image from Device (≤5 MB)")
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = KomsAccentCrimson, style = MaterialTheme.typography.bodySmall)
                }
                if (mediaItems.isEmpty()) {
                    Text("No uploaded media assets yet.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280))
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(mediaItems, key = { it.id }) { item ->
                            val resolvedUrl = item.publicUrl ?: item.objectPath
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, GmSoftCardBorder),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectUrl(resolvedUrl) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    GmRemoteImagePreview(
                                        imageUrl = resolvedUrl,
                                        contentDescription = item.objectPath,
                                        modifier = Modifier.size(48.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.objectPath.substringAfterLast('/'),
                                            fontWeight = FontWeight.SemiBold,
                                            color = KomsObsidian,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                        )
                                        Text(
                                            "${item.bucketName} • ${item.visibility}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF6B7280),
                                        )
                                    }
                                    if (onDeleteMedia != null) {
                                        IconButton(onClick = { onDeleteMedia(item.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = KomsAccentCrimson)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
