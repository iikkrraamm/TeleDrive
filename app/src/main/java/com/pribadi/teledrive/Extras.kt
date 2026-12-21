package com.pribadi.teledrive

import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PinMode { SET, UNLOCK, REMOVE, VAULT }
class PinReq(val path: String, val mode: PinMode, val then: String?)

@Composable
fun PinDialog(title: String, body: String, twoFields: Boolean, error: String?, onDismiss: () -> Unit, onOk: (String) -> Unit, busy: Boolean = false) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val valid = pin.length in 4..8 && pin.all { it.isDigit() } && (!twoFields || pin == again)
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column {
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    pin, { pin = it.filter(Char::isDigit).take(8) }, singleLine = true,
                    label = { Text("PIN") }, enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp),
                )
                if (twoFields) OutlinedTextField(
                    again, { again = it.filter(Char::isDigit).take(8) }, singleLine = true,
                    label = { Text("Ulangi PIN") }, enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 8.dp),
                )
                AnimatedVisibility(error != null && !busy) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                }
                AnimatedVisibility(busy) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp)) }
            }
        },
        confirmButton = {
            TextButton(enabled = valid && !busy, onClick = { onOk(pin) }) {
                AnimatedContent(busy, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) }, label = "pinBtn") { b ->
                    if (b) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Lanjut")
                }
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Batal") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
fun NoteDialog(taken: (String) -> Boolean, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("Catatan " + SimpleDateFormat("d MMM HH.mm", Locale("id", "ID")).format(Date()) + ".md") }
    var text by remember { mutableStateOf("") }
    val clean = name.trim().let { if (it.contains('.')) it else "$it.md" }
    val conflict = name.isNotBlank() && taken(clean)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catatan baru") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    name, { name = it.replace("/", "") }, singleLine = true, isError = conflict,
                    label = { Text("Nama file") }, shape = RoundedCornerShape(14.dp),
                    supportingText = { if (conflict) Text("Sudah ada file dengan nama ini") },
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    text, { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                    label = { Text("Tulis catatan") }, shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && text.isNotBlank() && !conflict, onClick = { onSave(clean, text) }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

@Composable
fun MirrorDialog(drive: Drive, onDismiss: () -> Unit, onSaved: (String) -> Unit) {
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val mainId = drive.prefs.getString("chat", "") ?: ""
    val token = drive.prefs.getString("token", "") ?: ""
    var bot by remember { mutableStateOf<BotInfo?>(null) }
    var chats by remember { mutableStateOf<List<ChatInfo>>(emptyList()) }
    var err by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<Long?>(null) }

    // Cari channel otomatis tiap beberapa detik, sama seperti saat pengaturan awal
    LaunchedEffect(Unit) {
        try { bot = withContext(Dispatchers.IO) { drive.checkBot(token) } } catch (x: CancellationException) { throw x } catch (x: Exception) { err = x.message }
        while (true) {
            try {
                chats = withContext(Dispatchers.IO) { drive.findChats(token) }.filter { it.id.toString() != mainId }
            } catch (x: CancellationException) { throw x } catch (_: Exception) { }
            delay(3000)
        }
    }

    fun pick(id: Long) {
        val b = bot ?: return
        if (picking != null) return
        picking = id; err = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { drive.verifyChat(token, b.id, id) }
                drive.setMirrorChat(id.toString())
                onSaved(id.toString())
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                err = x.message ?: "Gagal memeriksa channel"
                picking = null
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Drive 2") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Drive 2 adalah channel terpisah. Pilih channel di bawah, lalu bot akan dijadikan admin.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { bot?.let { uri.openUri("https://t.me/${it.username}?startchannel&admin=post_messages+edit_messages+delete_messages") } },
                    enabled = bot != null, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                ) { Text("Tambahkan bot ke channel") }
                Spacer(Modifier.height(16.dp))
                if (chats.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text("Menunggu channel… kirim satu pesan di channel itu.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text("Channel ditemukan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    chats.forEach { c ->
                        ChatCard(c, loading = picking == c.id, enabled = picking == null) { pick(c.id) }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(enabled = picking == null, onClick = onDismiss) { Text("Tutup") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

private val textExt = setOf("txt", "md", "markdown", "json", "csv", "tsv", "log", "xml", "yml", "yaml", "ini", "conf", "cfg",
    "properties", "sh", "bat", "kt", "kts", "java", "py", "js", "ts", "html", "htm", "css", "sql", "toml", "tex", "srt", "gradle")

fun isTextFile(name: String) = name.substringAfterLast('.', "").lowercase() in textExt
fun opensInApp(name: String) = kindOf(name) != Kind.OTHER || isTextFile(name)

// Ikon ☰ yang berubah menjadi ✕ mengikuti progres panel samping (digambar tanpa recomposition)
@Composable
fun MenuCloseIcon(progress: () -> Float, color: Color = LocalContentColor.current) {
    Canvas(Modifier.size(24.dp)) {
        val p = progress().coerceIn(0f, 1f)
        val cx = size.width / 2
        val cy = size.height / 2
        val half = size.width * 0.42f
        val gap = size.height * 0.26f
        val stroke = 2.dp.toPx()
        fun line(offset: Float, angle: Float, alpha: Float) {
            rotate(angle, Offset(cx, cy)) {
                drawLine(color.copy(alpha = alpha), Offset(cx - half, cy + offset), Offset(cx + half, cy + offset), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
        line(-gap * (1 - p), 45f * p, 1f)
        line(0f, 0f, 1f - p)
        line(gap * (1 - p), -45f * p, 1f)
    }
}

class SheetAction(val label: String, val icon: ImageVector, val destructive: Boolean = false, val onClick: () -> Unit)

// Drawer aksi dari bawah (gaya yang sama dengan opsi simpan gambar)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(title: String, subtitle: String, actions: List<SheetAction>, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val state = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    fun finish(after: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { onDismiss(); after() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = scheme.surface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
            Text(title, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(
                subtitle, Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(scheme.background)) {
                actions.forEachIndexed { i, a ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = scheme.outline.copy(alpha = 0.2f))
                    val tint = if (a.destructive) scheme.error else scheme.onSurface
                    Row(
                        Modifier.fillMaxWidth().clickable { finish(a.onClick) }.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(a.icon, null, tint = tint)
                        Spacer(Modifier.width(14.dp))
                        Text(a.label, style = MaterialTheme.typography.titleMedium, color = tint)
                    }
                }
            }
        }
    }
}

// Editor teks bawaan: buka, ubah, simpan (versi baru menggantikan yang lama)
@Composable
fun TextEditor(drive: Drive, start: Entry, onClose: () -> Unit, onChanged: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var entry by remember { mutableStateOf(start) }
    var original by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var loadError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(start) {
        if (start.size > 1_500_000) { loadError = "File terlalu besar untuk diedit di aplikasi (maks. 1,5 MB). Gunakan Buka dengan…"; return@LaunchedEffect }
        try {
            val s = withContext(Dispatchers.IO) { drive.preview(start) {}.readText() }
            original = s; text = s
        } catch (x: CancellationException) {
            throw x
        } catch (x: Exception) {
            loadError = "Gagal membuka: ${x.message}"
        }
    }
    val modified = original != null && text != original
    BackHandler { if (modified) confirmExit = true else onClose() }

    fun save() {
        if (saving) return
        saving = true; message = null
        scope.launch {
            try {
                val data = text.toByteArray(Charsets.UTF_8)
                entry = withContext(Dispatchers.IO) { drive.replaceText(entry, data) }
                original = text
                message = "Tersimpan"
                onChanged()
            } catch (x: CancellationException) {
                throw x
            } catch (x: Exception) {
                message = "Gagal menyimpan: ${x.message}"
            }
            saving = false
        }
    }

    Surface(Modifier.fillMaxSize(), color = scheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (modified) confirmExit = true else onClose() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                }
                Column(Modifier.weight(1f)) {
                    Text(entry.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        message ?: if (modified) "Belum disimpan" else "Tidak ada perubahan",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                }
                Button(onClick = { save() }, enabled = modified && !saving, shape = RoundedCornerShape(14.dp)) {
                    Text(if (saving) "Menyimpan…" else "Simpan")
                }
                Spacer(Modifier.width(8.dp))
            }
            val err = loadError
            when {
                err != null -> Text(err, Modifier.padding(24.dp), color = scheme.onSurfaceVariant)
                original == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else -> BasicTextField(
                    value = text, onValueChange = { text = it; message = null },
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp).imePadding(),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, lineHeight = 21.sp, color = scheme.onBackground),
                    cursorBrush = SolidColor(scheme.primary),
                )
            }
        }
    }
    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("Buang perubahan?") },
        text = { Text("Perubahan pada “${entry.name}” belum disimpan.") },
        confirmButton = { TextButton(onClick = { confirmExit = false; onClose() }) { Text("Buang") } },
        dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Tetap edit") } },
        containerColor = scheme.surface,
    )
}
