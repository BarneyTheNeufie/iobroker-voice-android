package de.barneytheneufie.iobrokervoice.presentation

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable

class WearSettingsStore(context: Context) {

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

    /** Übernimmt die zuletzt vom Handy gesendete Konfiguration. */
    fun refreshFromPhone(context: Context, onDone: () -> Unit = {}) {
        Wearable.getDataClient(context)
            .getDataItems(Uri.parse("wear://*/iobroker_config"))
            .addOnSuccessListener { items ->
                for (item in items) {
                    val map = DataMapItem.fromDataItem(item).dataMap
                    map.getString("base_url")?.takeIf { it.isNotBlank() }?.let { baseUrl = it }
                    map.getString("state_id")?.takeIf { it.isNotBlank() }?.let { stateId = it }
                    map.getString("user")?.takeIf { it.isNotBlank() }?.let { user = it }
                }
                items.release()
            }
            .addOnCompleteListener { onDone() }
    }

    /** Wer spricht. Wird ausschließlich vom Handy übernommen. */
    var user: String
        get() = prefs.getString("user", "") ?: ""
        set(value) {
            prefs.edit().putString("user", value).apply()
        }

    companion object {
        private const val PREFS_NAME = "iobroker_wear_prefs"
        private const val KEY_BASE_URL = "base_url"
        private const val KEY_STATE_ID = "state_id"

        // Übergangs-Defaults, bis das Handy erstmals synchronisiert
        const val DEFAULT_BASE_URL = "http://192.168.1.246:8093"
        const val DEFAULT_STATE_ID = "0_userdata.0.Smartwatch.Anfrage"
        private val OLD_STATE_IDS = listOf(
            "voicecontrol.0.command",
            "0_userdata.0.Smartwatch.Sprachbefehl_Watch"
        )
    }
}