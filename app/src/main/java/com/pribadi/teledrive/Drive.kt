package com.pribadi.teledrive

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

// Bot API hanya bisa mengunduh maks. 20 MB, jadi file dipecah per 19 MB
internal const val CHUNK = 19 * 1024 * 1024

data class Part(val fileId: String, val msgId: Long, val mirrorId: String? = null, val mirrorMsg: Long = 0)
data class BotInfo(val id: Long, val username: String, val name: String)
data class ChatInfo(val id: Long, val title: String, val type: String, val username: String?)
data class Entry(val name: String, val folder: String, val size: Long, val parts: List<Part>, val uid: String? = null, val created: Long = 0L, val thumb: Part? = null, val store: Int = 0)

class Drive(private val ctx: Context) {
    companion object {
        @Volatile private var inst: Drive? = null
        fun of(c: Context): Drive = inst ?: synchronized(this) { inst ?: Drive(c.applicationContext).also { inst = it } }
    }

    val prefs = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    private val index = File(ctx.filesDir, "index.json")
    private val http = OkHttpClient.Builder()
        .readTimeout(120, TimeUnit.SECONDS).writeTimeout(120, TimeUnit.SECONDS).build()
    private val token get() = prefs.getString("token", "")!!
    private val chat get() = prefs.getString("chat", "")!!
    private val chat2 get() = prefs.getString("chat2", "") ?: ""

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

    private fun formTo(c: String, vararg p: Pair<String, String>) =
        FormBody.Builder().apply { add("chat_id", c); p.forEach { add(it.first, it.second) } }.build()

    private fun form(vararg p: Pair<String, String>) = formTo(chat, *p)

    private fun send(name: String, bytes: ByteArray, st: Int) = sendTo(chatOf(st), name, bytes)
    private fun chatOf(st: Int) = if (st == 1 && chat2.isNotEmpty()) chat2 else chat

    // Drive tujuan unggahan baru: 0 = Drive 1 (utama), 1 = Drive 2
    var activeStore: Int
        get() = if (prefs.getInt("store", 0) == 1 && chat2.isNotEmpty()) 1 else 0
        set(v) { prefs.edit().putInt("store", v).apply() }

    private fun sendTo(c: String, name: String, bytes: ByteArray): Part {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("chat_id", c)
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

    private fun fetchP(p: Part): ByteArray = try { fetch(p.fileId) } catch (x: Exception) { fetch(p.mirrorId ?: throw x) }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private val key get() = unhex(prefs.getString("key", null) ?: error("Kata sandi belum diatur"))
    val unlocked get() = prefs.contains("key")
    private val magic = "TDE1".toByteArray()

    private fun partFrom(o: JSONObject) = Part(o.getString("id"), o.getLong("msg"), o.optString("mid").ifEmpty { null }, o.optLong("mmsg"))
    private fun partJson(p: Part) = JSONObject().put("id", p.fileId).put("msg", p.msgId).putOpt("mid", p.mirrorId).put("mmsg", p.mirrorMsg)

    fun list(): List<Entry> {
        if (!index.exists()) return emptyList()
        val a = JSONArray(index.readText())
        return List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val p = o.getJSONArray("parts")
            Entry(o.getString("name"), o.getString("folder"), o.getLong("size"), List(p.length()) { partFrom(p.getJSONObject(it)) },
                o.optString("uid").ifEmpty { null }, o.optLong("ts"), o.optJSONObject("th")?.let { partFrom(it) }, o.optInt("st", 0))
        }
    }

    private fun save(files: List<Entry>) {
        val a = JSONArray()
        files.forEach { e ->
            val p = JSONArray()
            e.parts.forEach { p.put(partJson(it)) }
            a.put(JSONObject().put("name", e.name).put("folder", e.folder).put("size", e.size).put("parts", p)
                .putOpt("uid", e.uid).put("ts", e.created).putOpt("th", e.thumb?.let { partJson(it) }).put("st", e.store))
        }
        index.writeText(a.toString())
        backup()
    }

    // Cadangan daftar file disematkan di channel (dan channel kedua bila ada)
    private fun backup() {
        val bytes = magic + unhex(prefs.getString("salt", "")!!) + Crypto.seal(key, index.readBytes(), "index")
        for (c in listOfNotNull(chat, chat2.ifEmpty { null })) {
            val k = if (c == chat) "backup" else "backup2"
            val step = {
                val old = prefs.getLong(k, 0)
                val msg = sendTo(c, "index.tde", bytes)
                call("pinChatMessage", formTo(c, "message_id" to "${msg.msgId}", "disable_notification" to "true"))
                prefs.edit().putLong(k, msg.msgId).apply()
                if (old != 0L) runCatching { call("deleteMessage", formTo(c, "message_id" to "$old")) }
            }
            if (c == chat) step() else runCatching { step() }
        }
    }

    private fun pinnedMsg(c: String): JSONObject? = runCatching {
        call("getChat", formTo(c)).getJSONObject("result").optJSONObject("pinned_message")
    }.getOrNull()

    // Pulihkan cadangan dari channel utama, atau channel kedua bila tidak ada, lalu siapkan kunci
    fun unlock(password: String) {
        var source: String? = null
        var pinId = 0L
        var data: ByteArray? = null
        var tde = false
        for (c in listOfNotNull(chat, chat2.ifEmpty { null })) {
            val pin = pinnedMsg(c) ?: continue
            val doc = pin.optJSONObject("document") ?: continue
            val name = doc.optString("file_name")
            if (name != "index.tde" && name != "index.json") continue
            source = c; pinId = pin.getLong("message_id"); tde = name == "index.tde"
            data = fetch(doc.getString("file_id"))
            break
        }
        val salt = if (tde) data!!.copyOfRange(4, 20) else Crypto.random(16)
        val k = Crypto.derive(password, salt)
        if (tde) {
            val d = data!!
            val plain = try {
                Crypto.open(k, d.inputStream(20, d.size - 20), "index").readBytes()
            } catch (e: IOException) {
                error("Kata sandi salah atau cadangan rusak")
            } catch (e: java.security.GeneralSecurityException) {
                error("Kata sandi salah atau cadangan rusak")
            }
            index.writeBytes(plain)
        } else if (data != null) index.writeBytes(data)
        if (source != null) prefs.edit().putLong(if (source == chat) "backup" else "backup2", pinId).apply()
        prefs.edit().putString("salt", hex(salt)).putString("key", hex(k)).apply()
        if (!tde && index.exists()) backup()
    }

    private fun partBytes(e: Entry, i: Int): ByteArray {
        val raw = fetchP(e.parts[i])
        return if (e.uid == null) raw else Crypto.open(key, raw.inputStream(), "${e.uid}:$i").readBytes()
    }

    // Baca bagian ke-i mulai byte tertentu (posisi file asli)
    fun openAt(e: Entry, i: Int, offset: Long): InputStream {
        val p = e.parts[i]
        fun src(off: Long): InputStream = try { openPart(p.fileId, off) } catch (x: Exception) { openPart(p.mirrorId ?: throw x, off) }
        if (e.uid == null) return src(offset)
        val seg = (offset / Crypto.SEG).toInt()
        val s = Crypto.open(key, src(seg.toLong() * Crypto.SEALED), "${e.uid}:$i", seg)
        var left = offset % Crypto.SEG
        val tmp = ByteArray(8192)
        while (left > 0) { val n = s.read(tmp, 0, minOf(left, 8192L).toInt()); if (n < 0) break; left -= n }
        return s
    }

    private fun InputStream.chunk(buf: ByteArray): Int {
        var n = 0
        while (n < buf.size) { val r = read(buf, n, buf.size - n); if (r < 0) break; n += r }
        return n
    }

    // Ulangi saat jaringan putus (mis. sinyal hilang), dengan jeda bertahap
    private fun <T> retry(block: () -> T): T {
        var wait = 2000L
        repeat(3) { try { return block() } catch (e: IOException) { Thread.sleep(wait); wait *= 2 } }
        return block()
    }

    private fun jpeg(b: Bitmap): ByteArray {
        val s = 320f / maxOf(b.width, b.height)
        val r = if (s < 1f) Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true) else b
        return java.io.ByteArrayOutputStream().also { r.compress(Bitmap.CompressFormat.JPEG, 82, it) }.toByteArray()
    }

    private fun makeThumb(uri: Uri, name: String): ByteArray? = runCatching {
        val cr = ctx.contentResolver
        val bmp: Bitmap? = when (kindOf(name)) {
            Kind.IMAGE -> {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                var s = 1
                while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 640) s *= 2
                val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }
                val rot = cr.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) } ?: 1
                val deg = when (rot) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
                if (raw != null && deg != 0f) Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(deg) }, true) else raw
            }
            Kind.VIDEO -> MediaMetadataRetriever().let { r ->
                try { r.setDataSource(ctx, uri); r.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) } finally { r.release() }
            }
            else -> null
        }
        bmp?.let { jpeg(it) }
    }.getOrNull()

    fun upload(uri: Uri, folder: String, progress: (String) -> Unit) {
        var name = "file"
        ctx.contentResolver.query(uri, null, null, null, null)?.use {
            if (it.moveToFirst()) name = it.getString(it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        }
        val parts = mutableListOf<Part>()
        var thumb: Part? = null
        var size = 0L
        val uid = hex(Crypto.random(16))
        val st = activeStore
        val buf = ByteArray(CHUNK)
        try {
            progress("Menyiapkan $name")
            val th = makeThumb(uri, name)
            ctx.contentResolver.openInputStream(uri)!!.use { input ->
                while (true) {
                    val n = input.chunk(buf)
                    if (n == 0) break
                    progress("Mengunggah $name, bagian ${parts.size + 1}")
                    val sealed = Crypto.seal(key, buf.copyOf(n), "$uid:${parts.size}")
                    val num = parts.size + 1
                    parts += retry { send("$uid.$num", sealed, st) }
                    size += n
                }
            }
            check(parts.isNotEmpty()) { "File kosong" }
            thumb = th?.let { t -> runCatching { retry { send("$uid.t", Crypto.seal(key, t, "$uid:t"), st) } }.getOrNull() }
        } catch (e: Throwable) {
            // batal atau gagal: bersihkan bagian yang sudah terkirim
            (parts + listOfNotNull(thumb)).forEach { runCatching { deleteMsg(it, st) } }
            throw e
        }
        synchronized(this) { save(list() + Entry(name, folder, size, parts.toList(), uid, System.currentTimeMillis(), thumb, st)) }
    }

    // ---- Thumbnail (terenkripsi di channel, di-cache di perangkat) ----
    private val thumbs get() = File(ctx.cacheDir, "thumbs")
    private val thumbGate = java.util.concurrent.Semaphore(3)

    fun thumbFile(e: Entry): File? {
        val f = File(thumbs, "${e.id}.jpg")
        if (f.exists()) return f
        val t = e.thumb ?: return null
        if (e.uid == null) return null
        thumbGate.acquire()
        try {
            if (f.exists()) return f
            thumbs.mkdirs()
            f.writeBytes(Crypto.open(key, fetchP(t).inputStream(), "${e.uid}:t").readBytes())
            return f
        } finally { thumbGate.release() }
    }

    // File lama tanpa thumbnail: dibuat lokal saat gambarnya pertama kali dibuka
    fun cacheThumb(e: Entry, bmp: Bitmap) {
        val f = File(thumbs, "${e.id}.jpg")
        if (f.exists()) return
        thumbs.mkdirs()
        runCatching { f.writeBytes(jpeg(bmp)) }
    }

    // Salinan sementara (terdekripsi) untuk dibagikan atau dibuka di aplikasi lain
    fun shareFile(e: Entry, progress: (String) -> Unit): File {
        val src = preview(e, progress)
        val dir = File(ctx.cacheDir, "share").apply { deleteRecursively(); mkdirs() }
        return File(dir, e.name).also { src.copyTo(it, overwrite = true) }
    }

    fun uploadBytes(name: String, data: ByteArray, folder: String, st: Int = activeStore) {
        check(data.isNotEmpty()) { "Catatan kosong" }
        val uid = hex(Crypto.random(16))
        val parts = mutableListOf<Part>()
        try {
            var off = 0
            while (off < data.size) {
                val n = minOf(CHUNK, data.size - off)
                val sealed = Crypto.seal(key, data.copyOfRange(off, off + n), "$uid:${parts.size}")
                val num = parts.size + 1
                parts += retry { send("$uid.$num", sealed, st) }
                off += n
            }
        } catch (e: Throwable) {
            parts.forEach { deleteMsg(it, st) }
            throw e
        }
        synchronized(this) { save(list() + Entry(name, folder, data.size.toLong(), parts.toList(), uid, System.currentTimeMillis(), null, st)) }
    }

    // Simpan perubahan file teks: unggah versi baru di drive yang sama, lalu hapus versi lama
    fun replaceText(old: Entry, data: ByteArray): Entry {
        check(data.isNotEmpty()) { "File tidak boleh kosong" }
        uploadBytes(old.name, data, old.folder, old.store)
        delete(old)
        return list().last { it.name == old.name && it.folder == old.folder }
    }

    // ---- Channel kedua (salinan) ----
    fun mirrorChat(): String = chat2
    fun setMirrorChat(c: String) { prefs.edit().putString("chat2", c).apply() }

    // Salin bagian ke channel kedua tanpa unggah ulang: cukup kirim file_id yang sudah ada
    private fun mirror(p: Part): Part {
        if (chat2.isEmpty()) return p
        val msg = retry { call("sendDocument", formTo(chat2, "document" to p.fileId)).getJSONObject("result") }
        return p.copy(mirrorId = msg.getJSONObject("document").getString("file_id"), mirrorMsg = msg.getLong("message_id"))
    }

    private fun deleteMsg(p: Part, st: Int = 0) {
        runCatching { call("deleteMessage", formTo(chatOf(st), "message_id" to "${p.msgId}")) }
        if (p.mirrorMsg != 0L && chat2.isNotEmpty()) runCatching { call("deleteMessage", formTo(chat2, "message_id" to "${p.mirrorMsg}")) }
    }

    // ---- Folder terkunci: PIN disimpan sebagai hash PBKDF2 di perangkat ini ----
    private fun lockMap(): JSONObject = JSONObject(prefs.getString("locks", "{}")!!)
    private fun saveLocks(l: JSONObject) { prefs.edit().putString("locks", l.toString()).apply() }
    fun lockedPaths(): Set<String> = lockMap().keys().asSequence().toSet()

    // Folder terkunci yang berada di jalur path (termasuk path itu sendiri)
    fun lockOnPath(folder: String): List<String> {
        val l = lockMap()
        val out = mutableListOf<String>()
        var cur = folder
        while (cur.isNotEmpty()) { if (l.has(cur)) out += cur; cur = cur.substringBeforeLast('/', "") }
        return out
    }

    fun setLock(path: String, pin: String) {
        val salt = Crypto.random(16)
        saveLocks(lockMap().put(path, hex(salt) + ":" + hex(Crypto.derive(pin, salt))))
    }

    fun checkLock(path: String, pin: String): Boolean {
        val v = lockMap().optString(path)
        if (v.isEmpty()) return true
        val (s, h) = v.split(":")
        return MessageDigest.isEqual(Crypto.derive(pin, unhex(s)), unhex(h))
    }

    fun removeLock(path: String) { val l = lockMap(); l.remove(path); saveLocks(l) }

    private fun moveLocks(from: String, to: String) {
        val l = lockMap()
        val out = JSONObject()
        l.keys().forEach { k ->
            val nk = when { k == from -> to; k.startsWith("$from/") -> to + k.removePrefix(from); else -> k }
            out.put(nk, l.getString(k))
        }
        saveLocks(out)
    }

    fun download(e: Entry, to: Uri, progress: (String) -> Unit) {
        ctx.contentResolver.openOutputStream(to)!!.use { out ->
            e.parts.indices.forEach { i ->
                progress("Mengunduh ${e.name}, bagian ${i + 1}/${e.parts.size}")
                out.write(partBytes(e, i))
            }
        }
    }

    // Panggilan API dengan token eksplisit (dipakai saat setup, sebelum token disimpan)
    private fun api(token: String, method: String, vararg p: Pair<String, String>): JSONObject {
        val body = FormBody.Builder().apply { p.forEach { add(it.first, it.second) } }.build()
        val req = Request.Builder().url("https://api.telegram.org/bot$token/$method").post(body).build()
        val json = http.newCall(req).execute().use { JSONObject(it.body!!.string()) }
        if (!json.getBoolean("ok")) error(json.optString("description"))
        return json
    }

    fun checkBot(token: String): BotInfo {
        val r = api(token, "getMe").getJSONObject("result")
        return BotInfo(r.getLong("id"), r.getString("username"), r.optString("first_name"))
    }

    // Channel/grup tempat bot baru saja ditambahkan atau tempat ada pesan baru (update 24 jam terakhir)
    fun findChats(token: String): List<ChatInfo> {
        val res = api(
            token, "getUpdates", "timeout" to "0", "limit" to "100",
            "allowed_updates" to "[\"my_chat_member\",\"channel_post\"]",
        ).getJSONArray("result")
        val found = LinkedHashMap<Long, ChatInfo>()
        for (i in 0 until res.length()) {
            val u = res.getJSONObject(i)
            val m = u.optJSONObject("my_chat_member")
            val chat = m?.optJSONObject("chat") ?: u.optJSONObject("channel_post")?.optJSONObject("chat") ?: continue
            val type = chat.optString("type")
            if (type != "channel" && type != "supergroup" && type != "group") continue
            val id = chat.getLong("id")
            val status = m?.optJSONObject("new_chat_member")?.optString("status")
            if (status == "left" || status == "kicked") { found.remove(id); continue }
            found[id] = ChatInfo(id, chat.optString("title", "Tanpa nama"), type, chat.optString("username").ifEmpty { null })
        }
        return found.values.toList().asReversed()
    }

    fun verifyChat(token: String, botId: Long, chatId: Long) {
        val m = api(token, "getChatMember", "chat_id" to "$chatId", "user_id" to "$botId").getJSONObject("result")
        val st = m.optString("status")
        if (st != "administrator" && st != "creator") error("Bot belum menjadi admin di channel ini.")
        if (st == "administrator") {
            fun lacks(k: String) = m.has(k) && !m.getBoolean(k)
            if (lacks("can_post_messages")) error("Beri bot izin Posting pesan.")
            if (lacks("can_edit_messages") || lacks("can_delete_messages"))
                error("Beri bot izin Edit pesan dan Hapus pesan.")
        }
    }

    private val paths = java.util.concurrent.ConcurrentHashMap<String, String>()

    // Buka satu bagian file dari byte tertentu (dipakai untuk streaming video)
    fun openPart(fileId: String, offset: Long): InputStream {
        val path = paths.getOrPut(fileId) {
            call("getFile", FormBody.Builder().add("file_id", fileId).build())
                .getJSONObject("result").getString("file_path")
        }
        val req = Request.Builder().url("https://api.telegram.org/file/bot$token/$path")
            .apply { if (offset > 0) header("Range", "bytes=$offset-") }.build()
        val res = http.newCall(req).execute()
        if (!res.isSuccessful) { res.close(); throw IOException("Gagal memuat (${res.code})") }
        val s = res.body!!.byteStream()
        if (offset > 0 && res.code == 200) { // server mengabaikan Range, lewati manual
            var left = offset
            while (left > 0) { val k = s.skip(left); if (k <= 0) break; left -= k }
        }
        return s
    }

    // Unduh ke cache untuk pratinjau gambar; dipakai ulang kalau sudah ada
    private val locks = java.util.concurrent.ConcurrentHashMap<Long, Any>()

    fun preview(e: Entry, progress: (String) -> Unit): File = synchronized(locks.getOrPut(e.id) { Any() }) { cached(e, progress) }

    private fun cached(e: Entry, progress: (String) -> Unit): File {
        val dir = File(ctx.cacheDir, "preview").apply { mkdirs() }
        val f = File(dir, "${e.parts.first().msgId}_${e.size}")
        if (f.exists() && f.length() == e.size) { f.setLastModified(System.currentTimeMillis()); return f }
        val tmp = File(dir, f.name + ".tmp")
        tmp.outputStream().use { out ->
            e.parts.indices.forEach { i ->
                progress("Memuat bagian ${i + 1}/${e.parts.size}")
                out.write(partBytes(e, i))
            }
        }
        tmp.renameTo(f)
        var total = 0L
        val old = (dir.listFiles() ?: emptyArray()).filter { !it.name.endsWith(".tmp") && it != f }.sortedBy { it.lastModified() }
        total = old.sumOf { it.length() } + f.length()
        for (x in old) { if (total <= 300L * 1024 * 1024) break; total -= x.length(); x.delete() }
        return f
    }

    private val previews get() = File(ctx.cacheDir, "preview")
    fun cacheSize(): Long = (previews.listFiles().orEmpty().toList() + thumbs.listFiles().orEmpty().toList()).sumOf { it.length() }
    fun clearCache() {
        previews.listFiles()?.forEach { it.delete() }
        thumbs.listFiles()?.forEach { it.delete() }
        File(ctx.cacheDir, "share").deleteRecursively()
        memory.evictAll(); thumbMemory.evictAll()
    }

    // Hapus konfigurasi lokal; file di channel tidak disentuh dan bisa dipulihkan dengan kata sandi yang sama
    fun resetConfig() {
        val theme = prefs.getString("theme", null)
        prefs.edit().clear().apply()
        theme?.let { prefs.edit().putString("theme", it).apply() }
        index.delete()
        clearCache()
    }

    @Synchronized
    fun move(items: List<Entry>, to: String) {
        val all = list()
        val moving = items.filter { it.folder != to }
        if (moving.isEmpty()) return
        val names = all.filter { it.folder == to }.map { it.name } + moving.map { it.name }
        val dup = names.groupBy { it }.filter { it.value.size > 1 }.keys
        check(dup.isEmpty()) { "Nama bentrok di folder tujuan: ${dup.first()}" }
        save(all.map { if (it in moving) it.copy(folder = to) else it })
    }

    @Synchronized
    fun delete(items: List<Entry>) {
        save(list() - items.toSet())
        items.forEach { e -> (e.parts + listOfNotNull(e.thumb)).forEach { runCatching { deleteMsg(it, e.store) } } }
    }

    @Synchronized
    fun rename(e: Entry, newName: String) {
        save(list().map { if (it == e) it.copy(name = newName) else it })
    }

    @Synchronized
    fun renameFolder(path: String, newName: String) {
        val np = path.substringBeforeLast('/', "").let { if (it.isEmpty()) newName else "$it/$newName" }
        moveLocks(path, np)
        val parent = path.substringBeforeLast('/', "")
        val target = if (parent.isEmpty()) newName else "$parent/$newName"
        save(list().map {
            when {
                it.folder == path -> it.copy(folder = target)
                it.folder.startsWith("$path/") -> it.copy(folder = target + it.folder.removePrefix(path))
                else -> it
            }
        })
    }

    @Synchronized
    fun delete(e: Entry) {
        save(list() - e)
        (e.parts + listOfNotNull(e.thumb)).forEach { runCatching { deleteMsg(it, e.store) } }
    }
}
