package com.pribadi.teledrive

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDate(ms: Long): String? =
    if (ms <= 0) null else SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(Date(ms))

fun formatDateTime(ms: Long): String =
    if (ms <= 0) "Tidak diketahui" else SimpleDateFormat("d MMMM yyyy, HH.mm", Locale("id", "ID")).format(Date(ms))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onBack)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), content = content)
        }
    }
}

private typealias Color = androidx.compose.ui.graphics.Color

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
}

@Composable
private fun Field(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun SettingsPage(drive: Drive, mode: String, onMode: (String) -> Unit, onBack: () -> Unit, onReset: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    var cache by remember { mutableLongStateOf(drive.cacheSize()) }
    val token = drive.prefs.getString("token", "") ?: ""
    val masked = if (token.length > 12) token.take(6) + "••••••••" + token.takeLast(4) else "••••••••"
    Page("Pengaturan", onBack) {
        Section("Tampilan") { ThemePicker(mode, onMode) }
        val stats = remember { drive.list().groupBy { kindOf(it.name) } }
        Section("Penyimpanan di Telegram") {
            listOf(Kind.IMAGE to "Foto", Kind.VIDEO to "Video", Kind.AUDIO to "Audio", Kind.OTHER to "Lainnya").forEach { (k, label) ->
                val v = stats[k].orEmpty()
                Field(label, "${v.size} file · ${formatSize(v.sumOf { it.size })}")
            }
            val all = stats.values.flatten()
            Field("Total", "${all.size} file · ${formatSize(all.sumOf { it.size })}")
        }
        var mirror by remember { mutableStateOf(drive.mirrorChat()) }
        var askMirror by remember { mutableStateOf(false) }
        Section("Drive kedua") {
            Field("Channel kedua", if (mirror.isEmpty()) "Belum diatur" else mirror)
            Text(
                "Drive kedua adalah penyimpanan terpisah di channel lain. Pilih tujuan unggahan lewat tombol Drive 1 / Drive 2 di layar utama. " +
                    "Bot harus admin di channel kedua. Mematikan drive kedua tidak menghapus isinya.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { askMirror = true }, Modifier.fillMaxWidth()) { Text(if (mirror.isEmpty()) "Atur channel kedua" else "Ganti channel kedua") }
            if (mirror.isNotEmpty()) OutlinedButton(onClick = { drive.setMirrorChat(""); mirror = "" }, Modifier.fillMaxWidth()) { Text("Lepas drive kedua") }
        }
        if (askMirror) MirrorDialog(drive, { askMirror = false }) { mirror = it; askMirror = false }
        Section("Bot Telegram") {
            Field("Token bot", masked)
            Field("ID channel", drive.prefs.getString("chat", "") ?: "-")
            Button(onClick = { confirm = true }, Modifier.fillMaxWidth()) { Text("Ganti token & channel") }
        }
        Section("Penyimpanan di perangkat") {
            Field("Cache pratinjau", formatSize(cache))
            OutlinedButton(onClick = { drive.clearCache(); cache = drive.cacheSize() }, Modifier.fillMaxWidth()) { Text("Bersihkan cache") }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Ganti token & channel?") },
        text = {
            Text("Token, kata sandi, daftar file, dan cache di perangkat ini akan dihapus. File di channel tidak dihapus. " +
                "Hubungkan kembali bot dan channel yang sama dengan kata sandi yang sama untuk memulihkannya.")
        },
        confirmButton = { TextButton(onClick = { confirm = false; onReset() }) { Text("Lanjutkan") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal") } },
    )
}

@Composable
fun AboutPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "-" }
    Page("Tentang", onBack) {
        Image(painterResource(R.drawable.logo), null, Modifier.padding(top = 8.dp).size(96.dp))
        Text("TeleDrive", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
        Text("Versi $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Section("Tentang aplikasi") {
            Text("Penyimpanan pribadi seperti Google Drive, memakai channel Telegram Anda sebagai tempat file.")
        }
        Section("Keamanan") {
            Text("File, nama file, dan daftar file dienkripsi AES-256-GCM di perangkat sebelum diunggah. Telegram hanya menyimpan data acak, dan kata sandi tidak pernah dikirim ke mana pun.")
            Text("Jika kata sandi hilang, file tidak dapat dipulihkan.")
        }
        Section("Kode sumber") {
            OutlinedButton(
                onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/iikkrraamm/TeleDrive"))) },
                Modifier.fillMaxWidth(),
            ) { Text("Buka di GitHub") }
        }
        Spacer(Modifier.height(24.dp))
    }
}
