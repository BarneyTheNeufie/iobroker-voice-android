package de.barneytheneufie.iobrokervoice.presentation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Vom Watchface-Logo gestartet: sofort zuhören, senden, kurz rückmelden, schließen. */
class VoiceLaunchActivity : ComponentActivity() {

    private lateinit var settings: WearSettingsStore
    private lateinit var statusView: TextView

    private val speech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull().orEmpty().trim()
        if (result.resultCode != Activity.RESULT_OK || spoken.isEmpty()) {
            finish()
        } else {
            send(spoken)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = WearSettingsStore(this)
        settings.refreshFromPhone(this)

        statusView = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            setPadding(32, 32, 32, 32)
        }
        setContentView(statusView)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (savedInstanceState == null) listen()
    }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Befehl sprechen...")
        try {
            speech.launch(intent)
        } catch (e: ActivityNotFoundException) {
            show("Keine Spracherkennung", ok = false)
        }
    }

    private fun send(command: String) {
        statusView.text = "Sende..."
        lifecycleScope.launch {
            val reply = IoBrokerApiClient.sendCommand(command, settings.baseUrl, settings.stateId, settings.user)
            show("$command\n\n${reply.message}", reply.ok)
        }
    }

    /** Ein kurzes Vibrieren bei Erfolg, zwei bei Misserfolg. */
    private fun show(message: String, ok: Boolean) {
        statusView.text = message
        val pattern = if (ok) longArrayOf(0, 80) else longArrayOf(0, 120, 100, 120)
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        lifecycleScope.launch {
            delay(if (ok) 1200 else 3000)
            finish()
        }
    }
}
