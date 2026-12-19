package com.pribadi.teledrive

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.util.LruCache
import android.webkit.MimeTypeMap
import androidx.compose.foundation.Image
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val thumbMemory = object : LruCache<Long, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / 12).toInt()) {
    override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

// Thumbnail foto/video; file lain atau yang belum punya thumbnail memakai fallback
@Composable
fun Thumb(e: Entry, modifier: Modifier, fallback: @Composable () -> Unit) {
    val kind = kindOf(e.name)
    if (kind != Kind.IMAGE && kind != Kind.VIDEO) { fallback(); return }
    val drive = Drive.of(LocalContext.current)
    var bmp by remember(e.id) { mutableStateOf(thumbMemory.get(e.id)) }
    LaunchedEffect(e.id) {
        if (bmp == null) {
            val r = withContext(Dispatchers.IO) {
                runCatching { drive.thumbFile(e)?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() } }.getOrNull()
            }
            if (r != null) { thumbMemory.put(e.id, r); bmp = r }
        }
    }
    val b = bmp
    if (b != null) Image(b, null, modifier, contentScale = ContentScale.Crop) else fallback()
}

fun mimeOf(name: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "*/*"

// Dipanggil di thread latar: salin terdekripsi ke cache lalu siapkan intent bagikan / buka
fun Drive.externalIntent(ctx: Context, e: Entry, openOnly: Boolean, progress: (String) -> Unit): Intent {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", shareFile(e, progress))
    val mime = mimeOf(e.name)
    return if (openOnly) Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    else Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null,
    )
}
