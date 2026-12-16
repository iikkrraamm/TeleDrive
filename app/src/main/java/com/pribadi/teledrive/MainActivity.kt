package com.pribadi.teledrive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val drive = Drive(applicationContext)
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { App(drive) } } }
    }

    @Composable
    fun App(drive: Drive) {
        var ready by remember { mutableStateOf(drive.prefs.contains("token")) }
        var files by remember { mutableStateOf(drive.list()) }
        var status by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var folder by remember { mutableStateOf("") }
        var target by remember { mutableStateOf<Entry?>(null) }

        fun run(job: ((String) -> Unit) -> Unit) {
            if (busy) return
            busy = true
            lifecycleScope.launch {
                status = try {
                    withContext(Dispatchers.IO) { job { status = it } }
                    "Selesai"
                } catch (e: Exception) { "Gagal: ${e.message}" }
                files = drive.list()
                busy = false
            }
        }

        val pick = rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null) run { drive.upload(uri, folder, it) }
        }
        val create = rememberLauncherForActivityResult(CreateDocument("*/*")) { uri ->
            val e = target
            if (uri != null && e != null) run { drive.download(e, uri, it) }
        }

        Column(Modifier.safeDrawingPadding().padding(16.dp)) {
            if (!ready) {
                var token by remember { mutableStateOf("") }
                var chat by remember { mutableStateOf("") }
                OutlinedTextField(token, { token = it }, label = { Text("Token bot") })
                OutlinedTextField(chat, { chat = it }, label = { Text("ID channel (-100...)") })
                Button(onClick = {
                    drive.prefs.edit().putString("token", token.trim()).putString("chat", chat.trim()).apply()
                    ready = true
                    run { drive.restore() }
                }) { Text("Simpan") }
                return@Column
            }
            var query by remember { mutableStateOf("") }
            var newFolder by remember { mutableStateOf("") }
            Text("/$folder", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Cari file") })
            Row {
                OutlinedTextField(newFolder, { newFolder = it.replace("/", "") }, Modifier.weight(1f), label = { Text("Folder baru") })
                TextButton(onClick = {
                    if (newFolder.isNotBlank()) folder = listOf(folder, newFolder.trim()).filter { it.isNotEmpty() }.joinToString("/")
                    newFolder = ""
                }) { Text("Buka") }
            }
            Button(onClick = { pick.launch(arrayOf("*/*")) }, enabled = !busy) { Text("Unggah file") }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(status)
            if (folder.isNotEmpty()) TextButton(onClick = { folder = folder.substringBeforeLast('/', "") }) { Text("⬅ Kembali") }

            val prefix = if (folder.isEmpty()) "" else "$folder/"
            val subs = files.map { it.folder }.filter { it != folder && it.startsWith(prefix) }
                .map { it.removePrefix(prefix).substringBefore('/') }.distinct().sorted()
            val shown = if (query.isBlank()) files.filter { it.folder == folder }
                else files.filter { it.name.contains(query, ignoreCase = true) }

            LazyColumn {
                if (query.isBlank()) items(subs) { s ->
                    Text("📁 $s", Modifier.fillMaxWidth().clickable { folder = prefix + s }.padding(12.dp))
                }
                items(shown) { e ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text("📄 ${e.name} (${e.size / 1024} KB)")
                        var confirm by remember(e) { mutableStateOf(false) }
                        Row {
                            TextButton(onClick = { target = e; create.launch(e.name) }, enabled = !busy) { Text("Unduh") }
                            TextButton(onClick = { if (confirm) run { drive.delete(e) } else confirm = true }, enabled = !busy) {
                                Text(if (confirm) "Yakin hapus?" else "Hapus")
                            }
                        }
                    }
                }
            }
        }
    }
}
