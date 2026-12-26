package com.kael.notenapp.sync

import com.google.gson.Gson
import com.google.gson.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.OffsetDateTime

data class SupaSession(val accessToken: String, val refreshToken: String, val userId: String, val email: String)
data class RemoteDoc(val dataJson: String, val updatedMs: Long)

class SupaException(message: String) : Exception(message)

/** Minimal Supabase client (GoTrue + PostgREST) over OkHttp+Gson. Publishable key is RLS-protected, safe to embed. */
object SupabaseApi {
    private const val BASE = "https://yhveimuirbohlnqyljvg.supabase.co"
    private const val KEY = "sb_publishable_IYhjY7n78Wp6zfCizur_sg_OoPh3SzX"
    private val http = OkHttpClient()
    private val gson = Gson()
    private val jsonType = "application/json".toMediaType()

    private fun post(url: String, body: String, bearer: String? = null, prefer: String? = null): JsonObject {
        val b = Request.Builder().url(url).addHeader("apikey", KEY).post(body.toRequestBody(jsonType))
        if (bearer != null) b.addHeader("Authorization", "Bearer $bearer")
        if (prefer != null) b.addHeader("Prefer", prefer)
        val resp = http.newCall(b.build()).execute()
        val text = resp.body?.string() ?: ""
        if (!resp.isSuccessful) throw SupaException(errorText(text, resp.code))
        return gson.fromJson(text, JsonObject::class.java) ?: JsonObject()
    }

    private fun errorText(text: String, code: Int): String {
        val o = runCatching { gson.fromJson(text, JsonObject::class.java) }.getOrNull()
        val msg = o?.get("message")?.asString ?: o?.get("msg")?.asString ?: o?.get("error_description")?.asString
        return msg ?: "HTTP $code"
    }

    private fun sessionFrom(o: JsonObject): SupaSession {
        val at = o.get("access_token")?.asString
        val rt = o.get("refresh_token")?.asString
        val user = o.getAsJsonObject("user")
        if (at == null || user == null) throw SupaException("Registrierung ok - bitte E-Mail bestaetigen")
        return SupaSession(at, rt ?: "", user.get("id").asString, user.get("email")?.asString ?: "")
    }

    fun login(email: String, password: String): SupaSession {
        val body = JsonObject().apply {
            addProperty("email", email)
            addProperty("password", password)
        }
        return sessionFrom(post("$BASE/auth/v1/token?grant_type=password", gson.toJson(body)))
    }

    fun signup(email: String, password: String): SupaSession {
        val body = JsonObject().apply {
            addProperty("email", email)
            addProperty("password", password)
        }
        return sessionFrom(post("$BASE/auth/v1/signup", gson.toJson(body)))
    }

    fun refresh(refreshToken: String): SupaSession {
        val body = JsonObject().apply { addProperty("refresh_token", refreshToken) }
        return sessionFrom(post("$BASE/auth/v1/token?grant_type=refresh_token", gson.toJson(body)))
    }

    /** Checks the access token; refreshes once if expired. Throws SupaException if refresh fails. */
    fun ensureValid(s: SupaSession): SupaSession {
        val b = Request.Builder().url("$BASE/auth/v1/user").addHeader("apikey", KEY)
            .addHeader("Authorization", "Bearer " + s.accessToken)
        val resp = http.newCall(b.build()).execute()
        resp.close()
        if (resp.isSuccessful) return s
        return refresh(s.refreshToken)
    }

    fun read(userId: String, accessToken: String): RemoteDoc? {
        val b = Request.Builder().url("$BASE/rest/v1/grade_store?select=data,updated_at&user_id=eq.$userId")
            .addHeader("apikey", KEY).addHeader("Authorization", "Bearer $accessToken")
        val resp = http.newCall(b.build()).execute()
        val text = resp.body?.string() ?: ""
        if (!resp.isSuccessful) throw SupaException(errorText(text, resp.code))
        val arr = runCatching { gson.fromJson(text, com.google.gson.JsonArray::class.java) }.getOrNull()
        val first = arr?.takeIf { it.size() > 0 }?.get(0)?.asJsonObject ?: return null
        val data = first.get("data") ?: return null
        val updated = first.get("updated_at")?.asString
        val ms = if (updated != null) runCatching { OffsetDateTime.parse(updated).toInstant().toEpochMilli() }.getOrDefault(0) else 0
        return RemoteDoc(gson.toJson(data), ms)
    }

    fun upsert(userId: String, accessToken: String, data: JsonObject, updatedMs: Long) {
        val row = JsonObject().apply {
            addProperty("user_id", userId)
            add("data", data)
            addProperty("updated_at", java.time.Instant.ofEpochMilli(updatedMs).toString())
        }
        val arr = com.google.gson.JsonArray().apply { add(row) }
        post("$BASE/rest/v1/grade_store?on_conflict=user_id", gson.toJson(arr), bearer = accessToken, prefer = "resolution=merge-duplicates")
    }
}