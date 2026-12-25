package com.kael.notenapp.untis

import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Totp {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun base32Decode(s: String): ByteArray {
        var buffer = 0
        var bits = 0
        val out = ArrayList<Byte>()
        for (c in s.uppercase()) {
            if (c == '=') break
            val idx = ALPHABET.indexOf(c)
            if (idx < 0) continue // skip invalid chars
            buffer = (buffer shl 5) or idx
            bits += 5
            if (bits >= 8) {
                out.add(((buffer shr (bits - 8)) and 0xFF).toByte())
                bits -= 8
            }
        }
        return ByteArray(out.size) { out[it] }
    }

    fun otp(secret: String, clientTimeMs: Long): Int {
        val key = base32Decode(secret)
        val counter = ByteBuffer.allocate(8).putLong(clientTimeMs / 30000L).array()
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val digest = mac.doFinal(counter)
        val offset = (digest[digest.size - 1].toInt() and 0xFF) and 0x0F
        val code = ((digest[offset].toInt() and 0xFF shl 24) or
            (digest[offset + 1].toInt() and 0xFF shl 16) or
            (digest[offset + 2].toInt() and 0xFF shl 8) or
            (digest[offset + 3].toInt() and 0xFF)) and 0x7FFFFFFF
        return (code % 1_000_000L).toInt()
    }
}