package com.kael.notenapp.untis

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI

class UntisApiException(val code: Int, override val message: String, val is2fa: Boolean = false) : Exception(message)

data class UntisSchool(
    val server: String? = null,
    val loginName: String? = null,
    val schoolId: String? = null,
    val displayName: String? = null,
    val serverUrl: String? = null,
    val mobileServiceUrl: String? = null,
    val useMobileServiceUrlAndroid: Boolean? = null,
)

data class UntisUserData(val elemId: Int? = null, val elemType: String? = null, val displayName: String? = null)

data class UntisMaster(
    val subjects: List<UntisSubject>? = null,
    val teachers: List<UntisTeacher>? = null,
    val klassen: List<UntisKlasse>? = null,
)

data class UntisSubject(val id: Int, val name: String? = null, val longName: String? = null)
data class UntisTeacher(val id: Int, val name: String? = null, val longName: String? = null, val firstName: String? = null, val lastName: String? = null)
data class UntisKlasse(val id: Int, val name: String? = null, val longName: String? = null)

data class UntisPeriod(val id: Int? = null, val startDateTime: String? = null, val elements: List<UntisElement>? = null)
data class UntisElement(val type: String? = null, val id: Int? = null, val orgId: Int? = null)

data class UntisLoginResult(val userData: UntisUserData, val master: UntisMaster)

object UntisApi {
    private val client = OkHttpClient()
    private val jsonGson = com.google.gson.GsonBuilder().setLenient().create()

    private fun post(url: String, body: String): com.google.gson.JsonElement {
        val request = Request.Builder()
            .url(url)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { resp ->
            val text = resp.body?.string() ?: throw UntisApiException(-1, "Empty response")
            return JsonParser.parseString(text)!!
        }
    }

    private fun envelope(method: String, params: Any): String =
        """{"id":"opencode","jsonrpc":"2.0","method":"$method","params":[$params]}"""

    private fun resultOf(root: com.google.gson.JsonElement): com.google.gson.JsonElement {
        val error = root.asJsonObject["error"]
        if (error != null && !error.isJsonNull) {
            val obj = error.asJsonObject
            throw UntisApiException(obj["code"].asInt, obj["message"].asString)
        }
        return root.asJsonObject["result"]
    }

    fun searchSchool(query: String): List<UntisSchool> {
        val body = """{"search":${jsonGson.toJson(query)}}"""
        val result = resultOf(post("https://schoolsearch.webuntis.com/schoolquery2", envelope("searchSchool", body)))
        val schools = result.asJsonObject["schools"] ?: return emptyList()
        val out = ArrayList<UntisSchool>()
        for (el in schools.asJsonArray) out.add(jsonGson.fromJson(el, UntisSchool::class.java))
        return out
    }

    fun hostFor(school: UntisSchool): String {
        if (school.useMobileServiceUrlAndroid == true && !school.mobileServiceUrl.isNullOrBlank())
            return URI(school.mobileServiceUrl).host
        if (!school.serverUrl.isNullOrBlank()) return URI(school.serverUrl).host
        return school.server ?: ""
    }

    fun sharedSecret(host: String, loginName: String, user: String, password: String, token: String? = null): String {
        val body = """{"userName":${jsonGson.toJson(user)},"password":${jsonGson.toJson(password)},${if (token != null) """"token":${jsonGson.toJson(token)},""" else ""}}"""
        val url = "https://$host/WebUntis/jsonrpc_intern.do?school=$loginName"
        val root = post(url, envelope("getAppSharedSecret", body))
        val error = root.asJsonObject["error"]
        if (error != null && !error.isJsonNull) {
            val obj = error.asJsonObject
            val code = obj["code"].asInt
            val message = obj["message"].asString
            if (code == -8519) throw UntisApiException(code, message, is2fa = true)
            throw UntisApiException(code, message) // kein Passwort-Fallback als Secret
        }
        return root.asJsonObject["result"].asString
    }

    fun userData(host: String, loginName: String, user: String, secret: String): UntisLoginResult {
        val clientTime = System.currentTimeMillis()
        val body = """{"elementId":0,"deviceOs":"ANDROID","deviceOsVersion":"14","auth":{"user":${jsonGson.toJson(user)},"otp":${Totp.otp(secret, clientTime)},"clientTime":$clientTime}}"""
        val url = "https://$host/WebUntis/jsonrpc_intern.do?school=$loginName"
        val result = resultOf(post(url, envelope("getUserData2017", body)))
        val userData = jsonGson.fromJson(result.asJsonObject["userData"], UntisUserData::class.java)
        val master = jsonGson.fromJson(result.asJsonObject["masterData"], UntisMaster::class.java)
        return UntisLoginResult(userData, master)
    }

    fun timetable(host: String, loginName: String, user: String, secret: String, elemId: Int, type: String, startDate: String, endDate: String): List<UntisPeriod> {
        val clientTime = System.currentTimeMillis()
        val body = """{"id":$elemId,"type":${jsonGson.toJson(type)},"startDate":${jsonGson.toJson(startDate)},"endDate":${jsonGson.toJson(endDate)},"masterDataTimestamp":0,"timetableTimestamp":0,"auth":{"user":${jsonGson.toJson(user)},"otp":${Totp.otp(secret, clientTime)},"clientTime":$clientTime}}"""
        val url = "https://$host/WebUntis/jsonrpc_intern.do?school=$loginName"
        val result = resultOf(post(url, envelope("getTimetable2017", body)))
        val periods = result.asJsonObject["timetable"]?.asJsonObject?.get("periods") ?: return emptyList()
        val out = ArrayList<UntisPeriod>()
        for (el in periods.asJsonArray) out.add(jsonGson.fromJson(el, UntisPeriod::class.java))
        return out
    }
}