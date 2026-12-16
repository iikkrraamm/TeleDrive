package com.pribadi.teledrive

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit

// Bot API hanya bisa mengunduh maks. 20 MB, jadi file dipecah per 19 MB
private const val CHUNK = 19 * 1024 * 1024

data class Part(val fileId: String, val msgId: Long)
data class Entry(val name: String, val folder: String, val size: Long, val parts: List<Part>)

class Drive(private val ctx: Context) {
    val prefs = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    private val index = File(ctx.filesDir, "index.json")
    private val http = OkHttpClient.Builder()
        .readTimeout(120, TimeUnit.SECONDS).writeTimeout(120, TimeUnit.SECONDS).build()
    private val token get() = prefs.getString("token", "")!!
    private val chat get() = prefs.getString("chat", "")!!

    private fun call(method: String, body: RequestBody): JSONObject {
        repeat(5) {
            val req = Request.Builder().url("https://api.telegram.org/bot$token/$method").post(body).build()
            val json = http.newCall(req).execute().use { JSONObject(it.body!!.string()) }
            if (json.getBoolean("ok")) return json
            val wait = json.optJSONObject("parameters")?.optLong("retry_after") ?: 0
            if (wait == 0L) error(json.optString("description"))
            Thread.sleep(wait * 1000)
        }
        error("Telegram sedang membatasi, coba lagi nanti")
    }

    private fun form(vararg p: Pair<String, String>) =
        FormBody.Builder().apply { add("chat_id", chat); p.forEach { add(it.first, it.second) } }.build()

    private fun send(name: String, bytes: ByteArray): Part {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", chat)
            .addFormDataPart("disable_content_type_detection", "true")
            .addFormDataPart("document", name, bytes.toRequestBody("application/octet-stream".toMediaType()))
            .build()
        val msg = call("sendDocument", body).getJSONObject("result")
        return Part(msg.getJSONObject("document").getString("file_id"), msg.getLong("message_id"))
    }

    private fun fetch(fileId: String): ByteArray {
        val body = FormBody.Builder().add("file_id", fileId).build()
        val path = call("getFile", body).getJSONObject("result").getString("file_path")
        val req = Request.Builder().url("https://api.telegram.org/file/bot$token/$path").build()
        return http.newCall(req).execute().use {
            check(it.isSuccessful) { "Unduh gagal (${it.code})" }
            it.body!!.bytes()
        }
    }

    fun list(): List<Entry> {
        if (!index.exists()) return emptyList()
        val a = JSONArray(index.readText())
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val p = o.getJSONArray("parts")
            Entry(o.getString("name"), o.getString("folder"), o.getLong("size"), List(p.length()) {
                Part(p.getJSONObject(it).getString("id"), p.getJSONObject(it).getLong("msg"))
            })
        }
    }

    private fun save(files: List<Entry>) {
        val a = JSONArray()
        files.forEach { e ->
            val p = JSONArray()
            e.parts.forEach { p.put(JSONObject().put("id", it.fileId).put("msg", it.msgId)) }
            a.put(JSONObject().put("name", e.name).put("folder", e.folder).put("size", e.size).put("parts", p))
        }
        index.writeText(a.toString())
        backup()
    }

    // Cadangan daftar file disematkan di channel, agar bisa dipulihkan di HP baru
    private fun backup() {
        val old = prefs.getLong("backup", 0)
        val new = send("index.json", index.readBytes())
        call("pinChatMessage", form("message_id" to "${new.msgId}", "disable_notification" to "true"))
        prefs.edit().putLong("backup", new.msgId).apply()
        if (old != 0L) runCatching { call("deleteMessage", form("message_id" to "$old")) }
    }

    fun restore() {
        val pin = call("getChat", form()).getJSONObject("result").optJSONObject("pinned_message")
        val doc = pin?.optJSONObject("document")
        if (doc?.optString("file_name") != "index.json") return
        index.writeBytes(fetch(doc.getString("file_id")))
        prefs.edit().putLong("backup", pin.getLong("message_id")).apply()
    }

    private fun InputStream.chunk(buf: ByteArray): Int {
        var n = 0
        while (n < buf.size) { val r = read(buf, n, buf.size - n); if (r < 0) break; n += r }
        return n
    }

    fun upload(uri: Uri, folder: String, progress: (String) -> Unit) {
        var name = "file"
        ctx.contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        }
        val parts = mutableListOf<Part>()
        var size = 0L
        val buf = ByteArray(CHUNK)
        ctx.contentResolver.openInputStream(uri)!!.use { input ->
            while (true) {
                val n = input.chunk(buf)
                if (n == 0) break
                progress("Mengunggah $name, bagian ${parts.size + 1}")
                parts += send("$name.part${parts.size + 1}", buf.copyOf(n))
                size += n
            }
        }
        check(parts.isNotEmpty()) { "File kosong" }
        save(list() + Entry(name, folder, size, parts))
    }

    fun download(e: Entry, to: Uri, progress: (String) -> Unit) {
        ctx.contentResolver.openOutputStream(to)!!.use { out ->
            e.parts.forEachIndexed { i, p ->
                progress("Mengunduh ${e.name}, bagian ${i + 1}/${e.parts.size}")
                out.write(fetch(p.fileId))
            }
        }
    }

    fun renameFile(e: Entry, newName: String) {
        val name = newName.trim()
        require(name.isNotEmpty()) { "Nama file tidak boleh kosong" }
        require('/' !in name && '\\' !in name) { "Nama file tidak boleh mengandung garis miring" }
        val files = list()
        require(files.any { it == e }) { "File tidak ditemukan" }
        require(files.none { it.folder == e.folder && it.name == name && it != e }) {
            "File dengan nama tersebut sudah ada"
        }
        save(files.map { if (it == e) it.copy(name = name) else it })
    }

    fun renameFolder(path: String, newName: String) {
        val name = newName.trim()
        require(path.isNotEmpty()) { "Folder utama tidak dapat diganti namanya" }
        require(name.isNotEmpty()) { "Nama folder tidak boleh kosong" }
        require('/' !in name && '\\' !in name) { "Nama folder tidak boleh mengandung garis miring" }
        val files = list()
        val parent = path.substringBeforeLast('/', "")
        val newPath = listOf(parent, name).filter { it.isNotEmpty() }.joinToString("/")
        require(files.any { it.folder == path || it.folder.startsWith("$path/") }) {
            "Folder tidak ditemukan"
        }
        require(files.none { it.folder == newPath || it.folder.startsWith("$newPath/") }) {
            "Folder dengan nama tersebut sudah ada"
        }
        save(files.map {
            when {
                it.folder == path -> it.copy(folder = newPath)
                it.folder.startsWith("$path/") -> it.copy(folder = newPath + it.folder.removePrefix(path))
                else -> it
            }
        })
    }

    fun delete(e: Entry) {
        save(list() - e)
        e.parts.forEach { runCatching { call("deleteMessage", form("message_id" to "${it.msgId}")) } }
    }
}
