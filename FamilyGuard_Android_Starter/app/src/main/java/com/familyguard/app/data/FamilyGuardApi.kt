package com.familyguard.app.data

import android.content.Context
import com.familyguard.app.BuildConfig
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object FamilyGuardApi {
    private const val PREFS = "family_guard_session"
    private const val TOKEN = "access_token"
    private const val REFRESH = "refresh_token"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun accessToken(context: Context): String? = prefs(context).getString(TOKEN, null)?.takeIf { it.isNotBlank() }
    fun signOut(context: Context) { prefs(context).edit().clear().apply() }

    private fun config(): Pair<String, String> {
        val base = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
        val key = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()
        require(base.startsWith("https://") && key.isNotBlank()) {
            "تنظیمات اتصال سرور کامل نیست. SUPABASE_URL و SUPABASE_PUBLISHABLE_KEY را در local.properties یا Secrets گیت‌هاب تنظیم کنید."
        }
        return base to key
    }

    private class ServerException(val status: Int, message: String) : IllegalStateException(message)

    private suspend fun request(path: String, method: String, body: JSONObject?, token: String? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val (base, key) = config()
            val connection = (URL("$base$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("apikey", key)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    doOutput = true
                    outputStream.use { it.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
                }
            }
            try {
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = if (text.isBlank()) JSONObject() else JSONObject(text)
                if (status !in 200..299) {
                    val message = json.optString("msg",
                        json.optString("message", json.optString("error_description",
                            json.optString("error", "خطای ارتباط با سرور (HTTP $status)"))))
                    throw ServerException(status, message)
                }
                json
            } finally {
                connection.disconnect()
            }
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
        if (access.isNotBlank()) {
            prefs(context).edit()
                .putString(TOKEN, access)
                .putString(REFRESH, json.optString("refresh_token"))
                .apply()
        }
    }

    private suspend fun refreshSession(context: Context): String {
        val refresh = prefs(context).getString(REFRESH, null)
            ?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("نشست شما منقضی شده است؛ دوباره وارد شوید.")
        return try {
            val result = request("/auth/v1/token?grant_type=refresh_token", "POST",
                JSONObject().put("refresh_token", refresh))
            saveSession(context, result)
            result.optString("access_token").takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("سرور نشست تازه‌ای برنگرداند؛ دوباره وارد شوید.")
        } catch (error: Exception) {
            signOut(context)
            throw IllegalStateException("نشست شما معتبر نیست؛ لطفاً دوباره وارد شوید.")
        }
    }

    suspend fun familyAction(context: Context, payload: JSONObject): JSONObject {
        val token = accessToken(context) ?: throw IllegalStateException("ابتدا وارد حساب شوید.")
        return try {
            request("/functions/v1/family-api", "POST", payload, token)
        } catch (error: ServerException) {
            if (error.status != 401) throw error
            val newToken = refreshSession(context)
            request("/functions/v1/family-api", "POST", payload, newToken)
        }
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
