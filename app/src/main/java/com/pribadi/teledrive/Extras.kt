package com.pribadi.teledrive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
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
    var id by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Channel kedua") },
        text = {
            Column {
                Text("Masukkan ID channel kedua (diawali -100). Bot harus sudah menjadi admin di sana.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(id, { id = it.trim() }, singleLine = true, label = { Text("ID channel") },
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 8.dp))
                if (err != null) Text(err ?: "", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && id.toLongOrNull() != null, onClick = {
                busy = true; err = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            val token = drive.prefs.getString("token", "")!!
                            val me = drive.checkBot(token)
                            val chatId = id.toLong()
                            if (chatId.toString() == drive.prefs.getString("chat", "")) error("Itu channel utama. Pilih channel lain.")
                            drive.verifyChat(token, me.id, chatId)
                        }
                        drive.setMirrorChat(id)
                        onSaved(id)
                    } catch (x: CancellationException) {
                        throw x
                    } catch (x: Exception) {
                        err = x.message ?: "Gagal memeriksa channel"
                        busy = false
                    }
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Batal") } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
