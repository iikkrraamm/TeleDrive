package com.pribadi.teledrive

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.CancellationException
import kotlin.math.abs
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class Kind { IMAGE, VIDEO, AUDIO, OTHER }

fun kindOf(name: String): Kind = when (name.substringAfterLast('.', "").lowercase()) {
    "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif" -> Kind.IMAGE
    "mp4", "mkv", "webm", "mov", "m4v", "3gp" -> Kind.VIDEO
    "mp3", "m4a", "aac", "wav", "flac", "ogg", "opus" -> Kind.AUDIO
    else -> Kind.OTHER
}

// Cache memori untuk gambar yang sudah didekode, agar geser bolak-balik instan
private val memory = object : LruCache<Long, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / 6).toInt()) {
    override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaViewer(drive: Drive, start: Entry, gallery: List<Entry>, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        val images = remember { if (kindOf(start.name) == Kind.IMAGE) gallery else listOf(start) }
        val pager = rememberPagerState(images.indexOf(start).coerceAtLeast(0)) { images.size }
        var drag by remember { mutableFloatStateOf(0f) }
        var chrome by remember { mutableStateOf(true) }
        val fade = (1f - drag / 900f).coerceIn(0f, 1f)

        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = fade))) {
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, pageSpacing = 16.dp, key = { images[it].id }) { page ->
                val e = images[page]
                val current = pager.currentPage == page
                var scale by remember { mutableFloatStateOf(1f) }
                var offset by remember { mutableStateOf(Offset.Zero) }
                LaunchedEffect(current) { if (!current) { scale = 1f; offset = Offset.Zero } }
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                var total = Offset.Zero
                                var mode = 0 // 1 zoom, 2 geser gambar, 3 tutup, 4 ganti halaman
                                var cancelled = false
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val fingers = event.changes.count { it.pressed }
                                    val pan = event.calculatePan()
                                    total += pan
                                    if (fingers >= 2 && kindOf(e.name) == Kind.IMAGE) mode = 1
                                    else if (mode == 0 && total.getDistance() > viewConfiguration.touchSlop)
                                        mode = if (scale > 1f) 2 else if (total.y > abs(total.x)) 3 else 4
                                    if (mode == 1 || mode == 2) {
                                        scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                                        val x = size.width * (scale - 1) / 2
                                        val y = size.height * (scale - 1) / 2
                                        offset = Offset((offset.x + pan.x).coerceIn(-x, x), (offset.y + pan.y).coerceIn(-y, y))
                                    }
                                    if (mode == 3) drag = (drag + pan.y).coerceAtLeast(0f)
                                    if (mode in 1..3) event.changes.forEach { it.consume() }
                                    cancelled = event.changes.all { !it.pressed }
                                } while (!cancelled)
                                if (mode == 3) { if (drag > size.height * 0.15f) onClose() else drag = 0f }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { chrome = !chrome },
                                onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f },
                            )
                        },
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        val shrink = 1f - (drag / size.height) * 0.3f
                        scaleX = scale * shrink; scaleY = scale * shrink
                        translationX = offset.x; translationY = offset.y + drag
                    }) {
                        if (kindOf(e.name) == Kind.IMAGE) ImageContent(drive, e) else PlayerContent(drive, e)
                    }
                }
            }
            AnimatedVisibility(chrome && drag == 0f, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent)))
                        .statusBarsPadding().padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = "Tutup", tint = Color.White) }
                    Text(images[pager.currentPage].name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (images.size > 1) Text("${pager.currentPage + 1} / ${images.size}", color = Color.White, modifier = Modifier.padding(horizontal = 12.dp))
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) { content() }
}

private fun decode(f: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
    var bmp: Bitmap = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val deg = try {
        when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (x: Exception) { 0f }
    if (deg != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(deg) }, true)
    return bmp.asImageBitmap()
}

@Composable
private fun ImageContent(drive: Drive, e: Entry) {
    var bmp by remember { mutableStateOf(memory.get(e.id)) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(e.id) {
        if (bmp != null) return@LaunchedEffect
        try {
            val r = withContext(Dispatchers.IO) { decode(drive.preview(e) {}) }
            if (r == null) err = "Format gambar ini tidak didukung. Coba unduh filenya." else { memory.put(e.id, r); bmp = r }
        } catch (x: CancellationException) {
            throw x
        } catch (x: Exception) {
            err = "Gagal memuat: ${x.message}"
        }
    }
    val image = bmp
    when {
        image != null -> Image(image, e.name, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        err != null -> Centered { Text(err ?: "", color = Color.White, textAlign = TextAlign.Center) }
        else -> Centered { CircularProgressIndicator(color = Color.White) }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PlayerContent(drive: Drive, e: Entry) {
    val ctx = LocalContext.current
    var err by remember { mutableStateOf<String?>(null) }
    val player = remember(e) {
        ExoPlayer.Builder(ctx).build().apply {
            val src = ProgressiveMediaSource.Factory(DataSource.Factory { TeleDataSource(drive, e) })
                .createMediaSource(MediaItem.fromUri(Uri.parse("teledrive://f/" + Uri.encode(e.name))))
            setMediaSource(src)
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                err = "Tidak bisa diputar (${error.errorCodeName}). Coba unduh filenya."
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    setPlayer(player)
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                    controllerShowTimeoutMs = 3000
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        err?.let { msg -> Centered { Text(msg, color = Color.White, textAlign = TextAlign.Center) } }
    }
}
