package de.barneytheneufie.iobrokervoice.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** ok = der Adapter hat den Befehl ausgeführt bzw. er wurde erfolgreich übergeben. */
data class CommandReply(val ok: Boolean, val message: String)

object IoBrokerApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendCommand(command: String, baseUrl: String, stateId: String): CommandReply =
        withContext(Dispatchers.IO) {
            try {
                val base = baseUrl.trim().trimEnd('/') + "/v1/state/"
                val id = stateId.trim().trim('"')
                val text = command.trim()
                val statusUrl = if (id.endsWith(".command")) base + id.removeSuffix(".command") + ".status" else null
                val before = statusUrl?.let { readState(it) }?.optLong("ts") ?: 0L

                val payload = JSONObject().put("val", text).put("ack", false).toString()
                val request = Request.Builder()
                    .url(base + id)
                    .patch(payload.toRequestBody(jsonMediaType))
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext CommandReply(false, "Fehler: HTTP ${response.code}")
                    }
                }

                if (statusUrl == null) return@withContext CommandReply(true, "Gesendet")

                // Auf die Rückmeldung des Adapters warten
                repeat(8) {
                    delay(300)
                    val state = readState(statusUrl)
                    val status = state?.optString("val").orEmpty()
                    if (state != null && state.optLong("ts") != before && status.contains("\"$text\"")) {
                        return@withContext toReply(status)
                    }
                }
                CommandReply(false, "Gesendet, aber keine Antwort vom Adapter")
            } catch (e: Exception) {
                CommandReply(false, "Fehler: ${e.message}")
            }
        }

    private fun readState(url: String): JSONObject? = try {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (response.isSuccessful) JSONObject(response.body?.string().orEmpty()) else null
        }
    } catch (e: Exception) {
        null
    }

    private fun toReply(status: String): CommandReply = when {
        status.firstOrNull()?.isDigit() == true -> CommandReply(true, "Ausgeführt")
        status.startsWith("Keine") -> CommandReply(false, "Keine passende Regel")
        status.startsWith("Nicht") -> CommandReply(false, "Nicht ausgeführt (Verneinung)")
        else -> CommandReply(false, "Fehler beim Ausführen")
    }
}
