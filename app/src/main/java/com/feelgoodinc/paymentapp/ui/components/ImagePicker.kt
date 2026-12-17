package com.feelgoodinc.paymentapp.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import java.io.File
import java.util.UUID

/** Tap to pick an image from the gallery. */
@Composable
fun ImagePickerBox(
    imageUri: Uri?,
    onImagePicked: (Uri) -> Unit,
    label: String = "+ Add image (optional)",
    height: Dp = 100.dp,
    shape: Shape = RoundedCornerShape(12.dp),
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) onImagePicked(uri)
    }
    ImageBox(imageUri, label, height, shape, modifier) {
        launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    }
}

/** Tap to open the camera; the photo is saved straight into app storage. */
@Composable
fun CameraCaptureBox(
    imageUri: Uri?,
    onPhotoTaken: (Uri) -> Unit,
    label: String = "+ Take photo",
    height: Dp = 100.dp,
    shape: Shape = RoundedCornerShape(12.dp),
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    val context = LocalContext.current
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(TakePicture()) { success ->
        val path = pendingPath
        if (success && path != null) onPhotoTaken(Uri.fromFile(File(path)))
        else path?.let { File(it).delete() }   // cancelled: remove the empty file
        pendingPath = null
    }

    ImageBox(imageUri, label, height, shape, modifier) {
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        pendingPath = file.absolutePath
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        launcher.launch(uri)
    }
}

/** Shared look: grey box with a label, or the chosen image cropped to fit. */
@Composable
private fun ImageBox(
    imageUri: Uri?,
    label: String,
    height: Dp,
    shape: Shape,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUri != null) {
            AsyncImage(
                model = imageUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(label)
        }
    }
}
/** Returns a function that opens the camera; the photo is saved in app storage. */
@Composable
fun rememberTakePhoto(onPhotoTaken: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(TakePicture()) { success ->
        val path = pendingPath
        if (success && path != null) onPhotoTaken(Uri.fromFile(File(path)))
        else path?.let { File(it).delete() }
        pendingPath = null
    }

    return {
        val dir = File(context.filesDir, "images").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        pendingPath = file.absolutePath
        launcher.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
    }
}

/** Returns a function that opens the gallery; the picked image is copied into app storage. */
@Composable
fun rememberPickPhoto(onPhotoPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        uri?.let { copyToAppStorage(context, it) }?.let(onPhotoPicked)
    }
    return { launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
}
/** Gallery URIs are only readable temporarily, so keep our own copy. */
fun copyToAppStorage(context: Context, uri: Uri, folder: String = "images"): Uri? = runCatching {
    val dir = File(context.filesDir, folder).apply { mkdirs() }
    val file = File(dir, "${UUID.randomUUID()}.jpg")
    context.contentResolver.openInputStream(uri)!!.use { input ->
        file.outputStream().use { input.copyTo(it) }
    }
    Uri.fromFile(file)
}.getOrNull()