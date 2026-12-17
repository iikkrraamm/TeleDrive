package com.pribadi.teledrive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private val TOKEN_REGEX = Regex("\\d{6,}:[A-Za-z0-9_-]{30,}")

private fun tokenError(x: Exception) =
    if (x is IOException) "Tidak ada koneksi internet. Coba lagi."
    else "Token tidak valid. Pastikan disalin lengkap dari @BotFather."

@Composable
fun Onboarding(pad: PaddingValues, drive: Drive, onDone: (token: String, chatId: String) -> Unit) {
    var token by remember { mutableStateOf("") }
    var bot by remember { mutableStateOf<BotInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (loading || token.isBlank()) return
        loading = true; error = null
        scope.launch {
            try { bot = withContext(Dispatchers.IO) { drive.checkBot(token.trim()) } }
            catch (x: Exception) { error = tokenError(x) }
            loading = false
        }
    }

    AnimatedContent(
        targetState = bot,
        transitionSpec = {
            val fwd = targetState != null
            (slideInHorizontally(tween(300)) { if (fwd) it / 4 else -it / 4 } + fadeIn(tween(260))) togetherWith
                (slideOutHorizontally(tween(200)) { if (fwd) -it / 4 else it / 4 } + fadeOut(tween(140)))
        },
        modifier = Modifier.fillMaxSize().padding(pad),
        label = "onboarding",
    ) { b ->
        if (b == null) {
            TokenStep(
                token = token, onToken = { token = it.trim(); error = null },
                error = error, loading = loading, onSubmit = ::submit,
            )
        } else {
            ChannelStep(bot = b, token = token.trim(), drive = drive, onBack = { bot = null }, onPick = { onDone(token.trim(), it) })
        }
    }
}

@Composable
private fun StepDots(current: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..2) {
            Box(
                Modifier.height(6.dp).width(if (i == current) 22.dp else 6.dp).clip(CircleShape)
                    .background(if (i == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text("Langkah $current dari 2", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StepLine(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 5.dp)) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { Text("$n", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary) }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(16.dp)) { content() } }
}

@Composable
private fun TokenStep(token: String, onToken: (String) -> Unit, error: String?, loading: Boolean, onSubmit: () -> Unit) {
    val uri = LocalUriHandler.current
    val clip = LocalClipboardManager.current
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        StepDots(1)
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) { FolderGlyph(MaterialTheme.colorScheme.primary, Modifier.size(28.dp)) }
        Spacer(Modifier.height(20.dp))
        Text("Selamat datang di TeleDrive", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Simpan file di Telegram milikmu sendiri. Cukup butuh satu hal: token bot.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        InfoCard {
            Text("Belum punya bot?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            StepLine(1, "Buka @BotFather di Telegram")
            StepLine(2, "Kirim /newbot dan ikuti langkahnya")
            StepLine(3, "Salin token yang diberikan, lalu tempel di bawah")
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { uri.openUri("https://t.me/BotFather") }, shape = RoundedCornerShape(14.dp)) {
                Text("Buka @BotFather")
            }
        }
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = token, onValueChange = onToken, label = { Text("Token bot") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            isError = error != null,
            supportingText = { if (error != null) Text(error) },
            trailingIcon = {
                TextButton(onClick = {
                    val m = TOKEN_REGEX.find(clip.getText()?.text ?: "")
                    if (m != null) onToken(m.value)
                }) { Text("Tempel") }
            },
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onSubmit, enabled = token.isNotBlank() && !loading,
            shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            else Text("Lanjut", fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ChannelStep(bot: BotInfo, token: String, drive: Drive, onBack: () -> Unit, onPick: (String) -> Unit) {
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var chats by remember { mutableStateOf<List<ChatInfo>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf<Long?>(null) }
    var manual by remember { mutableStateOf(false) }

    // Cari channel secara otomatis tiap beberapa detik
    LaunchedEffect(token) {
        while (true) {
            try { chats = withContext(Dispatchers.IO) { drive.findChats(token) } }
            catch (x: Exception) { if (chats.isEmpty() && x !is IOException) error = x.message }
            delay(3000)
        }
    }

    fun pick(id: Long) {
        if (picking != null) return
        picking = id; error = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) { drive.verifyChat(token, bot.id, id) }
                onPick(id.toString())
            } catch (x: Exception) {
                error = if (x is IOException) "Tidak ada koneksi internet. Coba lagi." else x.message
                picking = null
            }
        }
    }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        StepDots(2)
        Spacer(Modifier.height(28.dp))
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Text(
                "✓  Bot @${bot.username} terhubung",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("Pilih channel penyimpanan", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "File akan disimpan di channel pribadimu. Buat channel baru (disarankan privat), lalu tambahkan bot ini sebagai admin.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        InfoCard {
            StepLine(1, "Ketuk tombol di bawah, pilih channelmu, lalu setujui bot jadi admin")
            StepLine(2, "Kirim satu pesan apa saja di channel itu")
            StepLine(3, "Channel muncul di sini otomatis, tinggal ketuk")
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { uri.openUri("https://t.me/${bot.username}?startchannel&admin=post_messages+edit_messages+delete_messages") },
                shape = RoundedCornerShape(14.dp),
            ) { Text("Tambahkan bot ke channel") }
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.animateContentSize()) {
            if (chats.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("Menunggu channel…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text("Channel ditemukan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                chats.forEach { c ->
                    ChatCard(c, loading = picking == c.id, enabled = picking == null) { pick(c.id) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(12.dp))
        Row {
            TextButton(onClick = onBack) { Text("Ganti token") }
            TextButton(onClick = { manual = true }) { Text("Masukkan ID manual") }
        }
    }

    if (manual) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { manual = false },
            title = { Text("ID channel manual") },
            text = {
                OutlinedTextField(
                    value = text, onValueChange = { text = it.trim() }, singleLine = true,
                    label = { Text("Contoh: -1001234567890") }, shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(enabled = text.toLongOrNull() != null, onClick = { manual = false; pick(text.toLong()) }) { Text("Pakai") }
            },
            dismissButton = { TextButton(onClick = { manual = false }) { Text("Batal") } },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun ChatCard(c: ChatInfo, loading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val kind = when (c.type) { "channel" -> "Channel"; "supergroup" -> "Grup super"; else -> "Grup" }
    Surface(
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    c.title.firstOrNull()?.uppercase() ?: "#", fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp, color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    kind + (c.username?.let { ", @$it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
            else Text("Pilih", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
        }
    }
}
