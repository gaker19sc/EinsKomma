package com.kael.notenapp.untis

import java.net.URI

data class QrCredentials(val school: String, val user: String, val key: String?)

object QrLogin {
    fun parse(raw: String): QrCredentials? {
        return runCatching {
            val qIdx = raw.indexOf('?')
            if (qIdx < 0) return null
            var school: String? = null
            var user: String? = null
            var key: String? = null
            for (part in raw.substring(qIdx + 1).split("&")) {
                val idx = part.indexOf('=')
                if (idx < 0) continue
                val name = part.substring(0, idx).lowercase()
                val value = java.net.URLDecoder.decode(part.substring(idx + 1), "UTF-8")
                when (name) {
                    "school" -> school = value
                    "user" -> user = value
                    "key" -> key = value.ifBlank { null }
                }
            }
            if (school.isNullOrBlank() || user.isNullOrBlank()) null
            else QrCredentials(school, user, key)
        }.getOrNull()
    }
}