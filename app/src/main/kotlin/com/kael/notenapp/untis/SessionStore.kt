package com.kael.notenapp.untis

import android.content.Context
import com.google.gson.Gson
import java.io.File

data class UntisSession(val host: String, val loginName: String, val user: String, val secret: String)

object SessionStore {
    private val gson = Gson()

    // Session (inkl. Secret) liegt jetzt in noBackupFilesDir: nicht in Cloud-/adb-Backups,
    // app-intern. Alte Datei aus filesDir wird beim ersten Load migriert und gelöscht.
    private fun file(context: Context): File = File(context.noBackupFilesDir, "untis-session.json")

    private fun legacyFile(context: Context): File = File(context.filesDir, "untis-session.json")

    fun save(context: Context, session: UntisSession) {
        file(context).writeText(gson.toJson(session))
        legacyFile(context).delete()
    }

    fun load(context: Context): UntisSession? {
        val f = file(context)
        if (f.exists()) return runCatching { gson.fromJson(f.readText(), UntisSession::class.java) }.getOrNull()
        val legacy = legacyFile(context)
        if (!legacy.exists()) return null
        val session = runCatching { gson.fromJson(legacy.readText(), UntisSession::class.java) }.getOrNull()
        if (session != null) {
            runCatching {
                file(context).writeText(gson.toJson(session))
                legacy.delete()
            }
        }
        return session
    }

    fun clear(context: Context) {
        file(context).delete()
        legacyFile(context).delete()
    }
}