package com.blife_os.bisto.ui.components

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A picture the writer picked or the app stored, drawn sampled and cached.
 *
 * The address may be a content URI (covers, faces, project shots) or an
 * app-relative path such as `images/<name>` (image cells, note/idea covers
 * copied into app storage). Both resolve here; decoding is bounds-first so a
 * full-size photo never lands in memory at native resolution for a thumbnail,
 * and the cache is bounded by bytes, not entry count.
 */
private val uriImageCache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

private const val URI_IMAGE_MAX_PX = 720

private fun sampleFor(width: Int, height: Int, maxPx: Int): Int {
    var sample = 1
    while (width / (sample * 2) >= maxPx || height / (sample * 2) >= maxPx) sample *= 2
    return sample
}

@Composable
fun UriImage(
    uri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    var bitmap by remember(uri) { mutableStateOf<ImageBitmap?>(uri?.let { uriImageCache.get(it) }) }
    LaunchedEffect(uri) {
        if (uri.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        uriImageCache.get(uri)?.let {
            bitmap = it
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val decoded = when {
                    uri.startsWith("content://") -> {
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                            BitmapFactory.decodeStream(it, null, bounds)
                        }
                        if (bounds.outWidth <= 0) null else {
                            val options = BitmapFactory.Options().apply {
                                inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, URI_IMAGE_MAX_PX)
                            }
                            context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                                BitmapFactory.decodeStream(it, null, options)
                            }
                        }
                    }
                    else -> {
                        val file = when {
                            uri.startsWith("file://") -> File(Uri.parse(uri).path.orEmpty())
                            uri.startsWith("/") -> File(uri)
                            else -> File(context.filesDir, uri)
                        }
                        if (!file.isFile) null else {
                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(file.absolutePath, bounds)
                            if (bounds.outWidth <= 0) null else BitmapFactory.decodeFile(
                                file.absolutePath,
                                BitmapFactory.Options().apply {
                                    inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, URI_IMAGE_MAX_PX)
                                }
                            )
                        }
                    }
                }
                decoded?.asImageBitmap()?.also { uriImageCache.put(uri, it) }
            }.getOrNull()
        }
    }
    val image = bitmap
    if (image == null) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text("—", style = MaterialTheme.typography.labelSmall)
        }
    } else {
        Image(
            bitmap = image,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}

/**
 * Picks an image and keeps the permission, so the URI still resolves after a restart.
 * Returns a function to call that opens the picker.
 */
@Composable
fun rememberImagePicker(onPicked: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onPicked(uri.toString())
        }
    }
    return { runCatching { launcher.launch(arrayOf("image/*")) } }
}
