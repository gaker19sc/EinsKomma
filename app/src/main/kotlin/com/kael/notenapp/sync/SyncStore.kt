package com.kael.notenapp.sync

import android.content.Context

/** Persisted sync session + sync timestamps (SharedPreferences). Never stores the password. */
object SyncStore {
    private const val PREF = "sync_store"

    private fun p(context: Context) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun saveSession(context: Context, session: SupaSession) {
        p(context).edit()
            .putString("userId", session.userId)
            .putString("email", session.email)
            .putString("accessToken", session.accessToken)
            .putString("refreshToken", session.refreshToken)
            .apply()
    }

    fun load(context: Context): SupaSession? {
        val s = p(context)
        val userId = s.getString("userId", null) ?: return null
        return SupaSession(
            accessToken = s.getString("accessToken", null) ?: "",
            refreshToken = s.getString("refreshToken", null) ?: "",
            userId = userId,
            email = s.getString("email", null) ?: "",
        )
    }

    fun clear(context: Context) = p(context).edit().clear().apply()

    fun setLocalUpdatedAt(context: Context, ms: Long) = p(context).edit().putLong("localUpdatedAt", ms).apply()
    fun localUpdatedAt(context: Context): Long = p(context).getLong("localUpdatedAt", 0)

    fun setLastPush(context: Context, ms: Long) = p(context).edit().putLong("lastPush", ms).apply()
    fun lastPush(context: Context): Long = p(context).getLong("lastPush", 0)
}