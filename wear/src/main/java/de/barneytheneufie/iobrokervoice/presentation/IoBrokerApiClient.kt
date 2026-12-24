package de.barneytheneufie.iobrokervoice.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object IoBrokerApiClient {

    private const val DEFAULT_BASE_URL = "http://192.168.1.246:8093"
    private const val TARGET_STATE = "voicecontrol.0.command"

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun sendCommand(
        command: String,
        baseUrl: String = DEFAULT_BASE_URL,
        stateId: String = TARGET_STATE
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanBaseUrl = baseUrl.trim().trimEnd('/')
            val cleanStateId = stateId.trim().trim('"')
            val encodedCommand = URLEncoder.encode(command, "UTF-8").replace("+", "%20")
            val url = "$cleanBaseUrl/v1/state/$cleanStateId?value=$encodedCommand&ack=false"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success(body)
                } else {
                    Result.failure(Exception("HTTP ${response.code} ($url): $body"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}