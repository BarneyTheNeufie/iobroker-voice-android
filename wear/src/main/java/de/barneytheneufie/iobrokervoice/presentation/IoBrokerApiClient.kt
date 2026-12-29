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

    /** Hier landet jede Eingabe mit Benutzer, als Grundlage für das spätere Ticketsystem. */
    private const val REQUEST_STATE = "0_userdata.0.Smartwatch.Anfrage"
    private const val DEVICE = "watch"
    private val ticketPattern = Regex("""^ticket\b""", RegexOption.IGNORE_CASE)

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun sendCommand(command: String, baseUrl: String, stateId: String, user: String): CommandReply =
        withContext(Dispatchers.IO) {
            try {
                val base = baseUrl.trim().trimEnd('/') + "/v1/state/"
                val id = stateId.trim().trim('"')
                val text = command.trim()
                if (user.isBlank()) return@withContext CommandReply(false, "Bitte zuerst den Benutzer wählen")

                val isTicket = ticketPattern.containsMatchIn(text)
                val entry = JSONObject()
                    .put("user", user)
                    .put("device", DEVICE)
                    .put("type", if (isTicket) "ticket" else "befehl")
                    .put("text", text)
                    .put("ts", System.currentTimeMillis())
                val logged = writeState(base + REQUEST_STATE, entry.toString())

                // Tickets gehen nicht an die Sprachsteuerung, damit nichts geschaltet wird
                if (isTicket) {
                    return@withContext if (logged == 200) CommandReply(true, "Ticket übergeben")
                    else CommandReply(false, "Ticket nicht gesendet: HTTP $logged")
                }
                val note = if (logged == 200) "" else " (Benutzer nicht gespeichert)"

                val statusUrl = if (id.endsWith(".command")) base + id.removeSuffix(".command") + ".status" else null
                val before = statusUrl?.let { readState(it) }?.optLong("ts") ?: 0L

                val code = writeState(base + id, text)
                if (code != 200) return@withContext CommandReply(false, "Fehler: HTTP $code")

                if (statusUrl == null) return@withContext CommandReply(true, "Gesendet$note")

                // Auf die Rückmeldung des Adapters warten
                repeat(8) {
                    delay(300)
                    val state = readState(statusUrl)
                    val status = state?.optString("val").orEmpty()
                    if (state != null && state.optLong("ts") != before && status.contains("\"$text\"")) {
                        val reply = toReply(status)
                        return@withContext reply.copy(message = reply.message + note)
                    }
                }
                CommandReply(false, "Gesendet, aber keine Antwort vom Adapter")
            } catch (e: Exception) {
                CommandReply(false, "Fehler: ${e.message}")
            }
        }

    private fun writeState(url: String, value: String): Int {
        val payload = JSONObject().put("val", value).put("ack", false).toString()
        val request = Request.Builder().url(url).patch(payload.toRequestBody(jsonMediaType)).build()
        return client.newCall(request).execute().use { it.code }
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
