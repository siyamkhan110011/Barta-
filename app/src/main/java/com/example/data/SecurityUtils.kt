package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object SecurityUtils {
    private const val HEX = "0123456789abcdef"

    fun generateSalt(byteLength: Int = 16): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun sha256Salted(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$password".toByteArray(Charsets.UTF_8)
        return digest.digest(input).toHex()
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    fun generateBartaId(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        val num = abs(((digest[0].toInt() and 0xFF) shl 16) or ((digest[1].toInt() and 0xFF) shl 8) or (digest[2].toInt() and 0xFF))
        val suffix = (100000 + (num % 900000)).toString()
        return "BRT-$suffix"
    }

    fun generateServerCode(): String {
        val num = 100000 + SecureRandom().nextInt(900000)
        return "SRV-$num"
    }

    fun generateInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return (1..8).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    fun isMinorFromBirthDate(isoDate: String): Boolean {
        if (isoDate.isBlank()) return false
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            sdf.isLenient = false
            val dob = sdf.parse(isoDate) ?: return false
            val dobCal = Calendar.getInstance().apply { time = dob }
            val now = Calendar.getInstance()
            var age = now.get(Calendar.YEAR) - dobCal.get(Calendar.YEAR)
            if (now.get(Calendar.DAY_OF_YEAR) < dobCal.get(Calendar.DAY_OF_YEAR)) {
                age--
            }
            age < 18
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "item" }

    fun conversationIdFor(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "dm_${sanitizeId(sorted[0])}_${sanitizeId(sorted[1])}".take(120)
    }

    fun extractHashtags(text: String): List<String> =
        Regex("#([a-zA-Z0-9_]{2,30})").findAll(text).map { it.groupValues[1].lowercase(Locale.US) }.distinct().take(10).toList()

    fun extractMentions(text: String): List<String> =
        Regex("@([a-zA-Z0-9_]{2,30})").findAll(text).map { it.groupValues[1].lowercase(Locale.US) }.distinct().take(10).toList()

    fun formatRelativeTime(epochMs: Long): String {
        if (epochMs <= 0L) return "Just now"
        val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60 -> "Just now"
            diffSec < 3600 -> "${diffSec / 60}m"
            diffSec < 86400 -> "${diffSec / 3600}h"
            diffSec < 604800 -> "${diffSec / 86400}d"
            else -> SimpleDateFormat("MMM d", Locale.US).format(Date(epochMs))
        }
    }

    fun formatCountdown(expiresAtEpochMs: Long): String {
        val remainMs = expiresAtEpochMs - System.currentTimeMillis()
        if (remainMs <= 0L) return "Expired"
        val mins = remainMs / 60000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            days > 0 -> "${days}d ${hours % 24}h left"
            hours > 0 -> "${hours}h ${mins % 60}m left"
            else -> "${mins.coerceAtLeast(1)}m left"
        }
    }

    private fun ByteArray.toHex(): String {
        val chars = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = HEX[v ushr 4]
            chars[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(chars)
    }
}
