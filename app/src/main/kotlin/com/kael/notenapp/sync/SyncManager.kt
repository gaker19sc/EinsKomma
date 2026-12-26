package com.kael.notenapp.sync

import android.content.Context
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.File

/** Root-JSON helpers and push/pull against the local noten.json file. */
object SyncManager {
    private val gson = Gson()

    fun localRoot(context: Context): JsonObject? {
        val f = File(context.filesDir, "noten.json")
        if (!f.exists()) return null
        return runCatching { gson.fromJson(f.readText(), JsonObject::class.java) }.getOrNull()
    }

    fun countSubjects(root: JsonObject?): Int {
        if (root == null) return 0
        val years = root.getAsJsonObject("years") ?: return 0
        var n = 0
        for (e in years.entrySet()) {
            val s = if (e.value.isJsonObject) e.value.asJsonObject.getAsJsonArray("subjects") else null
            if (s != null) n += s.size()
        }
        return n
    }

    /** Strips syncMeta so local and cloud compare on {activeYear, years} only. */
    fun normalizedRoot(root: JsonObject): JsonObject {
        val out = JsonObject()
        root.getAsJsonPrimitive("activeYear")?.let { out.add("activeYear", it) }
        root.getAsJsonObject("years")?.let { out.add("years", it) }
        return out
    }

    fun rootJson(context: Context): String {
        val root = localRoot(context) ?: return gson.toJson(JsonObject())
        return gson.toJson(normalizedRoot(root))
    }

    fun push(context: Context, session: SupaSession) {
        val root = localRoot(context) ?: JsonObject()
        val now = System.currentTimeMillis()
        val meta = JsonObject().apply {
            addProperty("localUpdatedAt", SyncStore.localUpdatedAt(context))
            addProperty("lastPush", now)
        }
        root.add("syncMeta", meta)
        SupabaseApi.upsert(session.userId, session.accessToken, root, now)
        SyncStore.setLastPush(context, now)
    }

    fun pull(context: Context, remote: RemoteDoc) {
        val remoteRoot = gson.fromJson(remote.dataJson, JsonObject::class.java)
        val localRoot = localRoot(context)
        // View state (active year + half) stays local; sync only carries grade data.
        val keepYear = localRoot?.get("activeYear")?.asInt
            ?: remoteRoot.get("activeYear")?.asInt ?: 13
        val years = remoteRoot.getAsJsonObject("years") ?: JsonObject()
        val localYear = localRoot?.getAsJsonObject("years")?.get(keepYear.toString())?.asJsonObject
        val remoteYear = years.get(keepYear.toString())?.asJsonObject
        if (remoteYear != null && localYear != null) {
            localYear.get("entryHalf")?.let { remoteYear.add("entryHalf", it) }
            years.add(keepYear.toString(), remoteYear)
        }
        val out = JsonObject()
        out.addProperty("activeYear", keepYear)
        out.add("years", years)
        File(context.filesDir, "noten.json").writeText(gson.toJson(out))
        SyncStore.setLocalUpdatedAt(context, remote.updatedMs)
    }
}