package com.pribadi.teledrive

import androidx.compose.foundation.layout.*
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
fun PinDialog(title: String, body: String, twoFields: Boolean, error: String?, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val valid = pin.length in 4..8 && pin.all { it.isDigit() } && (!twoFields || pin == again)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    pin, { pin = it.filter(Char::isDigit).take(8) }, singleLine = true,
                    label = { Text("PIN") }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp),
                )
                if (twoFields) OutlinedTextField(
                    again, { again = it.filter(Char::isDigit).take(8) }, singleLine = true,
                    label = { Text("Ulangi PIN") }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 8.dp),
                )
                if (error != null) Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onOk(pin) }) { Text("Lanjut") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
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
