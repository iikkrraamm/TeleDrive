package com.pribadi.teledrive

import android.graphics.Bitmap
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import android.view.View
import android.view.WindowManager
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.width
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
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
val memory = object : LruCache<Long, ImageBitmap>((Runtime.getRuntime().maxMemory() / 1024 / 6).toInt()) {
    override fun sizeOf(key: Long, value: ImageBitmap) = value.width * value.height * 4 / 1024
}

// Ikon unduh (panah ke baki), tanpa dependensi icons-extended
val DownloadIcon: ImageVector by lazy {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(PathParser().parsePathString("M5,20h14v-2H5V20z M19,9h-4V3H9v6H5l7,7L19,9z").toNodes(), fill = SolidColor(Color.Black))
        .build()
}

// Posisi item di daftar, sebagai titik asal animasi buka/tutup
val tileBounds = HashMap<Long, Rect>()

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MediaViewer(drive: Drive, start: Entry, gallery: List<Entry>, onClose: () -> Unit) {
    val images = remember { if (kindOf(start.name) == Kind.IMAGE) gallery else listOf(start) }
    val pager = rememberPagerState(images.indexOf(start).coerceAtLeast(0)) { images.size }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val p = remember { Animatable(0f) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var chrome by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    fun close() {
        if (closing) return
        closing = true
        scope.launch { p.animateTo(0f, tween(260, easing = FastOutSlowInEasing)); onClose() }
    }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
    BackHandler { close() }

    // Imersif: status bar dan navigasi tersembunyi sampai layar diketuk; dikembalikan saat ditutup
    val view = LocalView.current
    val window = (view.context as Activity).window
    val bars = remember { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(Unit) {
        val status = bars.isAppearanceLightStatusBars
        val nav = bars.isAppearanceLightNavigationBars
        val behavior = bars.systemBarsBehavior
        val cutout = if (Build.VERSION.SDK_INT >= 28) window.attributes.layoutInDisplayCutoutMode else 0
        bars.isAppearanceLightStatusBars = false
        bars.isAppearanceLightNavigationBars = false
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = nav
            bars.systemBarsBehavior = behavior
            if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply { layoutInDisplayCutoutMode = cutout }
        }
    }
    LaunchedEffect(chrome) {
        if (chrome) bars.show(WindowInsetsCompat.Type.systemBars()) else bars.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun save(e: Entry) {
        scope.launch {
            val message = try {
                withContext(Dispatchers.IO) { saveToGallery(context, drive, e) }
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                "Gagal menyimpan: ${x.message}"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(Color.Black, alpha = p.value * (1f - abs(drag.y) / (size.height * 0.5f)).coerceIn(0f, 1f))
    }) {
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
                                if (mode == 3) drag += pan
                                if (mode in 1..3) event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            if (mode == 3) {
                                if (drag.y > size.height * 0.12f) close() else scope.launch {
                                    animate(Offset.VectorConverter, drag, Offset.Zero, animationSpec = spring(0.8f, 400f)) { v, _ -> drag = v }
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { if (kindOf(e.name) == Kind.IMAGE) chrome = !chrome },
                            onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f },
                        )
                    },
            ) {
                Box(Modifier.fillMaxSize().graphicsLayer {
                    val t = p.value
                    val from = tileBounds[e.id]
                    val small = if (from != null) from.height / size.width else 0.85f
                    val dx = if (from != null) from.left + from.height / 2 - size.width / 2 else 0f
                    val dy = if (from != null) from.center.y - size.height / 2 else 0f
                    val shrink = 1f - (abs(drag.y) / size.height).coerceAtMost(1f) * 0.4f
                    val k = small + (scale * shrink - small) * t
                    scaleX = k; scaleY = k
                    translationX = dx * (1 - t) + (offset.x + drag.x) * t
                    translationY = dy * (1 - t) + (offset.y + drag.y) * t
                    alpha = (t * 2f).coerceAtMost(1f)
                }) {
                    if (kindOf(e.name) == Kind.IMAGE) ImageContent(drive, e) else PlayerContent(drive, e) { chrome = it }
                }
            }
        }
        // Tombol melayang di bawah, mudah dijangkau ibu jari
        AnimatedVisibility(
            chrome && !closing && drag == Offset.Zero,
            Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            val video = kindOf(images[pager.currentPage].name) != Kind.IMAGE
            Row(
                Modifier.navigationBarsPadding().padding(bottom = if (video) 88.dp else 24.dp)
                    .clip(RoundedCornerShape(32.dp)).background(Color(0xCC262626)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(32.dp)).clickable { save(images[pager.currentPage]) }
                        .padding(start = 18.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(DownloadIcon, null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan", color = Color.White, style = MaterialTheme.typography.titleSmall)
                }
                Box(Modifier.width(1.dp).height(22.dp).background(Color(0x33FFFFFF)))
                Box(Modifier.size(52.dp).clip(CircleShape).clickable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MoreVert, "Opsi", tint = Color.White)
                }
            }
        }
    }

    if (menu) ModalBottomSheet(onDismissRequest = { menu = false }, containerColor = Color(0xFF181818)) {
        val e = images[pager.currentPage]
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Text(e.name, Modifier.padding(horizontal = 4.dp), color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(formatSize(e.size), formatDateTime(e.created)).joinToString(" · "),
                Modifier.padding(horizontal = 4.dp, vertical = 4.dp), color = Color(0xB3FFFFFF), style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(12.dp))
            SheetRow("Simpan ke perangkat", DownloadIcon) { menu = false; save(e) }
            Spacer(Modifier.height(8.dp))
            SheetRow("Bagikan", Icons.Default.Share) {
                menu = false
                scope.launch {
                    try {
                        val i = withContext(Dispatchers.IO) { Drive.of(context).externalIntent(context, e, false) {} }
                        context.startActivity(i)
                    } catch (x: CancellationException) {
                        throw x
                    } catch (x: Exception) {
                        Toast.makeText(context, "Gagal: ${x.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF262626)).clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White)
        Spacer(Modifier.width(14.dp))
        Text(label, Modifier.weight(1f), color = Color.White, style = MaterialTheme.typography.titleMedium)
    }
}

// Android 10+: Pictures/Movies/Music; versi lama: folder Download milik aplikasi
private fun saveToGallery(context: Context, drive: Drive, e: Entry): String {
    val file = drive.preview(e) {}
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(e.name.substringAfterLast('.').lowercase()) ?: "application/octet-stream"
    if (Build.VERSION.SDK_INT < 29) {
        val out = java.io.File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), e.name)
        file.copyTo(out, overwrite = true)
        return "Disimpan di ${out.path}"
    }
    val (collection, dir) = when (mime.substringBefore('/')) {
        "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "Pictures"
        "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "Movies"
        "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI to "Music"
        else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI to "Download"
    }
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, e.name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/TeleDrive")
    }
    val uri = context.contentResolver.insert(collection, values) ?: error("Tidak bisa membuat file")
    try {
        context.contentResolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
    } catch (x: Exception) {
        context.contentResolver.delete(uri, null, null)
        throw x
    }
    return "Disimpan di $dir/TeleDrive"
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
            if (r == null) err = "Format gambar ini tidak didukung. Coba unduh filenya." else {
                memory.put(e.id, r); bmp = r
                withContext(Dispatchers.IO) { drive.cacheThumb(e, r.asAndroidBitmap()) }
            }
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
private fun PlayerContent(drive: Drive, e: Entry, onController: (Boolean) -> Unit) {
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
                    controllerShowTimeoutMs = 3500
                    controllerAutoShow = false
                    hideController()
                    setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v -> onController(v == View.VISIBLE) })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
        err?.let { msg -> Centered { Text(msg, color = Color.White, textAlign = TextAlign.Center) } }
    }
}
