package de.barneytheneufie.iobrokervoice

import android.content.Context

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString(KEY_BASE_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
        set(value) {
            prefs.edit().putString(KEY_BASE_URL, value.trim().trimEnd('/')).apply()
        }

    var stateId: String
        get() = prefs.getString(KEY_STATE_ID, DEFAULT_STATE_ID)
            ?.takeUnless { it in OLD_STATE_IDS } ?: DEFAULT_STATE_ID
        set(value) {
            prefs.edit().putString(KEY_STATE_ID, value.trim()).apply()
        }

    /** Wer spricht: "Bettina" oder "Rüdiger", leer solange nicht gewählt. */
    var user: String
        get() = prefs.getString("user", "") ?: ""
        set(value) {
            prefs.edit().putString("user", value).apply()
        }

    companion object {
        val USERS = listOf("Bettina", "Rüdiger")
        private const val PREFS_NAME = "iobroker_voice_prefs"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_STATE_ID = "state_id"

        // Vorbelegung für deinen Test – später für eine Public-Version einfach leer lassen
        const val DEFAULT_BASE_URL = "http://192.168.1.246:8093"
        const val DEFAULT_STATE_ID = "0_userdata.0.Smartwatch.Anfrage"
        private val OLD_STATE_IDS = listOf(
            "voicecontrol.0.command",
            "0_userdata.0.Smartwatch.Sprachbefehl_Watch"
        )
    }
}