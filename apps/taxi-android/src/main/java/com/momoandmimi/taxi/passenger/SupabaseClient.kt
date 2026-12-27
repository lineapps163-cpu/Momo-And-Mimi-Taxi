package com.momoandmimi.taxi.passenger

import com.momoandmimi.taxi.BuildConfig
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Supabase Auth and Edge Function client. Never embed a service-role key here. */
object SupabaseClient {
    private val baseUrl get() = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey get() = BuildConfig.SUPABASE_ANON_KEY
    val isConfigured get() = baseUrl.startsWith("https://") && anonKey.isNotBlank()

    data class Session(val accessToken: String, val refreshToken: String?, val userId: String, val phone: String?)
    sealed class Result<out T> {
        data class Success<T>(val value: T) : Result<T>()
        data class Failure(val message: String, val statusCode: Int? = null) : Result<Nothing>()
    }
    private data class HttpResult(val statusCode: Int, val body: String)

    suspend fun sendPhoneOtp(phone: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.Failure("Supabase URL နှင့် Anon Key မသတ်မှတ်ရသေးပါ။")
        if (!phone.matches(Regex("^\\+[1-9]\\d{7,14}$"))) return@withContext Result.Failure("ဖုန်းနံပါတ်ကို နိုင်ငံကုဒ်ပါသော +959… ပုံစံဖြင့် ထည့်ပါ။")
        val response = request("/auth/v1/otp", JSONObject().put("phone", phone).put("channel", "sms"), null)
        if (response.statusCode in 200..299) Result.Success(Unit) else Result.Failure(response.body, response.statusCode)
    }

    suspend fun verifyPhoneOtp(phone: String, code: String): Result<Session> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.Failure("Supabase ကို မသတ်မှတ်ရသေးပါ။")
        if (code.length !in 4..8 || !code.all { it.isDigit() }) return@withContext Result.Failure("OTP ကုဒ်ကို မှန်ကန်စွာ ထည့်ပါ။")
        val response = request("/auth/v1/verify?type=sms", JSONObject().put("phone", phone).put("token", code).put("type", "sms"), null)
        if (response.statusCode !in 200..299) return@withContext Result.Failure(response.body, response.statusCode)
        try {
            val json = JSONObject(response.body)
            val user = json.optJSONObject("user") ?: JSONObject()
            val token = json.optString("access_token")
            val id = user.optString("id")
            if (token.isBlank() || id.isBlank()) Result.Failure("Server မှ Login Session မပြည့်စုံပါ။")
            else Result.Success(Session(token, json.optString("refresh_token").takeIf { it.isNotBlank() }, id, user.optString("phone").ifBlank { phone }))
        } catch (_: Exception) { Result.Failure("Server response ကို ဖတ်မရပါ။") }
    }

    suspend fun registerDevicePushToken(accessToken: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val token = withTimeout(7_000) { FirebaseMessaging.getInstance().token.await() }
            if (token.isBlank()) return@withContext false
            val response = request("/functions/v1/register-device-token", JSONObject().put("token", token), accessToken)
            response.statusCode in 200..299
        } catch (_: Exception) {
            // Firebase config or notification permission may not be ready on this device yet.
            false
        }
    }

    suspend fun invokeFunction(name: String, accessToken: String, payload: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext Result.Failure("Supabase ကို မသတ်မှတ်ရသေးပါ။")
        if (!name.matches(Regex("^[a-z0-9-]+$"))) return@withContext Result.Failure("Function name မမှန်ပါ။")
        val response = request("/functions/v1/$name", payload, accessToken)
        if (response.statusCode !in 200..299) return@withContext Result.Failure(response.body, response.statusCode)
        try { Result.Success(JSONObject(response.body)) } catch (_: Exception) { Result.Failure("Function response ကို ဖတ်မရပါ။", response.statusCode) }
    }

    private fun request(path: String, body: JSONObject, accessToken: String?): HttpResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("apikey", anonKey)
                setRequestProperty("Authorization", "Bearer ${accessToken ?: anonKey}")
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            HttpResult(status, text.ifBlank { if (status in 200..299) "{}" else "Request failed ($status)" })
        } catch (error: IOException) {
            HttpResult(-1, error.localizedMessage ?: "Network connection failed")
        } finally { connection?.disconnect() }
    }
}
