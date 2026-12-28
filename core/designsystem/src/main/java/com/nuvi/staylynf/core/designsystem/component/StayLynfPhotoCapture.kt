package com.nuvi.staylynf.core.designsystem.component

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PhotoCaptureController(
    val openChooser: () -> Unit,
    val launchCamera: () -> Unit,
    val launchGallery: () -> Unit,
)

/**
 * Privacy-first Camera + Photo Picker controller shared across :app-owner and :app-tenant.
 * - Uses system Camera via FileProvider (`TakePicture` — zero intrusive CAMERA permission needed).
 * - Uses Android Photo Picker (`PickVisualMedia` — zero storage permission needed).
 */
@Composable
fun rememberStayLynfPhotoCapture(
    title: String = "Attach Photo",
    onPhotoSelected: (Uri) -> Unit,
    onError: (String) -> Unit = {},
): PhotoCaptureController {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showChooserDialog by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            onPhotoSelected(uri)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri)
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val uri = createTempCaptureUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Unable to open camera on this device")
        }
    }

    val launchGallery: () -> Unit = {
        runCatching {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Unable to open photo picker")
        }
    }

    if (showChooserDialog) {
        AlertDialog(
            onDismissRequest = { showChooserDialog = false },
            title = { Text(title, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StayLynfPrimaryButton(
                        text = "Take Photo with Camera",
                        leadingIcon = Icons.Outlined.CameraAlt,
                        onClick = {
                            showChooserDialog = false
                            launchCamera()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    StayLynfOutlinedButton(
                        text = "Choose from Gallery",
                        leadingIcon = Icons.Outlined.Image,
                        onClick = {
                            showChooserDialog = false
                            launchGallery()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showChooserDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    return remember(launchCamera, launchGallery) {
        PhotoCaptureController(
            openChooser = { showChooserDialog = true },
            launchCamera = launchCamera,
            launchGallery = launchGallery,
        )
    }
}

private fun createTempCaptureUri(context: Context): Uri {
    val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
    val photoFile = File(capturesDir, "staylynf_${UUID.randomUUID()}.jpg")
    val authority = "${context.packageName}.fileprovider"
    return FileProvider.getUriForFile(context, authority, photoFile)
}

/**
 * Safely decodes a downsampled preview thumbnail from a local content:// Uri on Dispatchers.IO.
 */
@Composable
fun CapturedPhotoThumbnail(
    uri: Uri,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = "Captured photo preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
