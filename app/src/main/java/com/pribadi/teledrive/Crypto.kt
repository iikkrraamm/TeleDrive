package com.pribadi.teledrive

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

// AES-256-GCM per segmen 64 KB (nonce 12 + data + tag 16), agar video tetap bisa di-seek
object Crypto {
    const val SEG = 64 * 1024
    const val SEALED = SEG + 28
    fun random(n: Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }

    fun derive(password: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, 600_000, 256)).encoded

    private fun cipher(mode: Int, key: ByteArray, nonce: ByteArray, aad: String) =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            updateAAD(aad.toByteArray())
        }

    fun seal(key: ByteArray, data: ByteArray, id: String): ByteArray {
        val out = ByteArrayOutputStream()
        for (i in 0 until (data.size + SEG - 1) / SEG) {
            val nonce = random(12)
            out.write(nonce)
            out.write(cipher(Cipher.ENCRYPT_MODE, key, nonce, "$id:$i").doFinal(data, i * SEG, minOf(SEG, data.size - i * SEG)))
        }
        return out.toByteArray()
    }

    fun open(key: ByteArray, src: InputStream, id: String, first: Int = 0): InputStream = object : InputStream() {
        private var plain = ByteArray(0)
        private var pos = 0
        private var seg = first
        private val buf = ByteArray(SEALED)

        private fun fill(): Boolean {
            if (pos < plain.size) return true
            var n = 0
            while (n < SEALED) { val r = src.read(buf, n, SEALED - n); if (r < 0) break; n += r }
            if (n == 0) return false
            plain = cipher(Cipher.DECRYPT_MODE, key, buf.copyOf(12), "$id:${seg++}").doFinal(buf, 12, n - 12)
            pos = 0
            return true
        }
        override fun read(): Int = if (fill()) plain[pos++].toInt() and 255 else -1
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (!fill()) return -1
            val n = minOf(len, plain.size - pos)
            plain.copyInto(b, off, pos, pos + n)
            pos += n
            return n
        }
        override fun close() = src.close()
    }
}
