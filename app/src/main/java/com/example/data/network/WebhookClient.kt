package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class WebhookResult {
    data class Success(
        val httpCode: Int,
        val latencyMs: Long,
        val responseSnippet: String
    ) : WebhookResult()

    data class HttpError(
        val httpCode: Int,
        val latencyMs: Long,
        val message: String
    ) : WebhookResult()

    data class NetworkError(
        val message: String
    ) : WebhookResult()
}

class WebhookClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()

    suspend fun sendSmsPayload(
        webhookUrl: String,
        secretKey: String,
        sender: String,
        body: String
    ): WebhookResult = withContext(Dispatchers.IO) {
        val trimmedUrl = webhookUrl.trim()
        if (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://")) {
            return@withContext WebhookResult.NetworkError("نشانی وب‌هوک باید با https:// یا http:// شروع شود.")
        }

        val startTime = System.currentTimeMillis()
        try {
            val payload = JSONObject().apply {
                put("sender", sender)
                put("body", body)
            }

            val requestBody = payload.toString().toRequestBody(jsonMediaType)
            val request = Request.Builder()
                .url(trimmedUrl)
                .post(requestBody)
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("X-Secret-Key", secretKey.trim())
                .build()

            client.newCall(request).execute().use { response ->
                val latency = System.currentTimeMillis() - startTime
                val responseText = response.body?.string().orEmpty().take(180)
                if (response.isSuccessful) {
                    WebhookResult.Success(
                        httpCode = response.code,
                        latencyMs = latency,
                        responseSnippet = responseText
                    )
                } else {
                    WebhookResult.HttpError(
                        httpCode = response.code,
                        latencyMs = latency,
                        message = responseText.ifBlank { "خطای سرور (${response.code})" }
                    )
                }
            }
        } catch (e: Exception) {
            WebhookResult.NetworkError(
                message = e.localizedMessage ?: "عدم دسترسی به سرور وب‌هوک"
            )
        }
    }
}
