package com.kael.notenapp.untis

import android.content.Context
import com.google.gson.Gson
import java.io.File

data class UntisSession(val host: String, val loginName: String, val user: String, val secret: String)

object SessionStore {
    private val gson = Gson()

    private fun file(context: Context): File = File(context.filesDir, "untis-session.json")

    fun save(context: Context, session: UntisSession) {
        file(context).writeText(gson.toJson(session))
    }

    fun load(context: Context): UntisSession? {
        val f = file(context)
        if (!f.exists()) return null
        return runCatching { gson.fromJson(f.readText(), UntisSession::class.java) }.getOrNull()
    }

    fun clear(context: Context) {
        file(context).delete()
    }
}