package com.pribadi.teledrive

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import java.io.IOException
import java.io.InputStream

// Sumber data untuk ExoPlayer: membaca file multi-bagian dari Telegram per byte-range,
// sehingga video bisa diputar dan di-seek tanpa mengunduh seluruh file.
@UnstableApi
class TeleDataSource(private val drive: Drive, private val e: Entry) : BaseDataSource(true) {
    private var stream: InputStream? = null
    private var pos = 0L
    private var remaining = 0L
    private var opened = false

    private fun openAt(p: Long) {
        stream?.close()
        val idx = (p / CHUNK).toInt()
        stream = try {
            drive.openPart(e.parts[idx].fileId, p - idx.toLong() * CHUNK)
        } catch (x: IOException) {
            throw x
        } catch (x: Exception) {
            throw IOException(x.message, x)
        }
    }

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        pos = dataSpec.position
        if (pos >= e.size) throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) e.size - pos
        else minOf(dataSpec.length, e.size - pos)
        openAt(pos)
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val want = minOf(length.toLong(), remaining).toInt()
        var n = stream!!.read(buffer, offset, want)
        if (n == -1) { // bagian habis, lanjut ke bagian berikutnya
            if (pos >= e.size) return C.RESULT_END_OF_INPUT
            openAt(pos)
            n = stream!!.read(buffer, offset, want)
            if (n == -1) return C.RESULT_END_OF_INPUT
        }
        pos += n
        remaining -= n
        bytesTransferred(n)
        return n
    }

    override fun getUri(): Uri? = Uri.parse("teledrive://f/" + Uri.encode(e.name))

    override fun close() {
        try { stream?.close() } finally {
            stream = null
            if (opened) { opened = false; transferEnded() }
        }
    }
}
