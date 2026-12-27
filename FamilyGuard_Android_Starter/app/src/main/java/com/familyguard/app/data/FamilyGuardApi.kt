package com.familyguard.app.data

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object FamilyGuardApi {
    private const val BASE = "https://zwsudiggyfmqgtpiecep.supabase.co"
    private const val KEY = "sb_publishable_9rThvDEPLFKu76t3XiPbAQ_BXjP2IJ1"
    private const val PREFS = "family_guard_session"
    private const val TOKEN = "access_token"
    private const val REFRESH = "refresh_token"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun accessToken(context: Context): String? = prefs(context).getString(TOKEN, null)
    fun signOut(context: Context) { prefs(context).edit().clear().apply() }

    private suspend fun request(path: String, method: String, body: JSONObject?, token: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val connection = (URL("$BASE$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("apikey", KEY)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
                }
            }
            try {
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = if (text.isBlank()) JSONObject() else JSONObject(text)
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException(json.optString("msg", json.optString("message", json.optString("error_description", json.optString("error", "خطای ارتباط با سرور")))))
                }
                json
            } finally { connection.disconnect() }
        }

    suspend fun signUp(context: Context, email: String, password: String, displayName: String): String {
        val result = request("/auth/v1/signup", "POST", JSONObject()
            .put("email", email).put("password", password)
            .put("data", JSONObject().put("display_name", displayName)))
        saveSession(context, result)
        return if (result.has("access_token")) "ثبت‌نام انجام شد و وارد حساب شدید."
        else "ثبت‌نام انجام شد. اگر تأیید ایمیل فعال باشد، ایمیل خود را تأیید کنید و سپس وارد شوید."
    }

    suspend fun signIn(context: Context, email: String, password: String) {
        val result = request("/auth/v1/token?grant_type=password", "POST",
            JSONObject().put("email", email).put("password", password))
        saveSession(context, result)
    }

    private fun saveSession(context: Context, json: JSONObject) {
        val access = json.optString("access_token")
        if (access.isNotBlank()) prefs(context).edit()
            .putString(TOKEN, access).putString(REFRESH, json.optString("refresh_token")).apply()
    }

    suspend fun familyAction(context: Context, payload: JSONObject): JSONObject {
        val token = accessToken(context) ?: throw IllegalStateException("ابتدا وارد حساب شوید.")
        return request("/functions/v1/family-api", "POST", payload, token)
    }

    suspend fun dashboard(context: Context) = familyAction(context, JSONObject().put("action", "dashboard"))
    suspend fun createFamily(context: Context, name: String, displayName: String) =
        familyAction(context, JSONObject().put("action", "create_family").put("name", name).put("display_name", displayName))
    suspend fun createPairingCode(context: Context, familyId: String) =
        familyAction(context, JSONObject().put("action", "create_pairing_code").put("family_id", familyId))
    suspend fun redeemPairingCode(context: Context, code: String, childName: String, consent: Boolean) =
        familyAction(context, JSONObject().put("action", "redeem_pairing_code").put("code", code)
            .put("child_name", childName).put("device_name", android.os.Build.MODEL).put("consent", consent))
    suspend fun revokeDevice(context: Context, deviceId: String) =
        familyAction(context, JSONObject().put("action", "revoke_device").put("device_id", deviceId))
    suspend fun setSharing(context: Context, deviceId: String, location: Boolean, usage: Boolean) =
        familyAction(context, JSONObject().put("action", "set_sharing").put("device_id", deviceId)
            .put("location_enabled", location).put("usage_enabled", usage))
}
