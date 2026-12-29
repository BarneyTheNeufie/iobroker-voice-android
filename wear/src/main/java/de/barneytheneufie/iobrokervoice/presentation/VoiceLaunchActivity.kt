package de.barneytheneufie.iobrokervoice.presentation

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import de.barneytheneufie.iobrokervoice.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Start über das Watchface-Logo oder das App-Symbol: Barney-Logo zeigen, sofort zuhören,
 * bei erkanntem Text grün werden, senden, schließen.
 */
class VoiceLaunchActivity : ComponentActivity() {

    private lateinit var settings: WearSettingsStore
    private lateinit var recognizer: VoiceRecognizer
    private lateinit var logo: ImageView
    private lateinit var ring: View
    private lateinit var statusView: TextView
    private var listening = false
    private var pulse: ValueAnimator? = null

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else finishWith("Mikrofon nicht erlaubt", ok = false)
    }

    /** Ersatzweg mit dem System-Dialog, falls die direkte Erkennung nicht funktioniert. */
    private val dialog = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull().orEmpty().trim()
        if (result.resultCode != Activity.RESULT_OK || spoken.isEmpty()) finish() else recognized(spoken)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = WearSettingsStore(this)
        settings.refreshFromPhone(this)
        recognizer = VoiceRecognizer(this)
        buildView()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (savedInstanceState != null) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            listen()
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    override fun onStop() {
        super.onStop()
        if (listening) {
            stopListening()
            finish()
        }
    }

    override fun onDestroy() {
        recognizer.stop()
        pulse?.cancel()
        super.onDestroy()
    }

    private fun buildView() {
        val size = resources.displayMetrics.widthPixels
        ring = View(this).apply { visibility = View.INVISIBLE }
        logo = ImageView(this).apply { setImageResource(R.drawable.logo_blau) }
        statusView = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 14f
            setTextColor(Color.WHITE)
            setShadowLayer(6f, 0f, 0f, Color.BLACK)
        }
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(ring, FrameLayout.LayoutParams(size * 80 / 100, size * 80 / 100, Gravity.CENTER))
        root.addView(logo, FrameLayout.LayoutParams(size * 68 / 100, size * 68 / 100, Gravity.CENTER))
        root.addView(
            statusView,
            FrameLayout.LayoutParams(size * 70 / 100, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                .apply { bottomMargin = size * 3 / 100 }
        )
        setContentView(root)
    }

    private fun setRing(color: Int) {
        ring.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setStroke((6 * resources.displayMetrics.density).toInt(), color)
        }
        ring.visibility = View.VISIBLE
    }

    private fun listen() {
        if (!recognizer.isAvailable()) {
            useDialog()
            return
        }
        listening = true
        statusView.text = "Ich höre..."
        // Roter, pulsierender Ring = Aufnahme läuft
        setRing(Color.parseColor("#FF5252"))
        pulse = ValueAnimator.ofFloat(1f, 0.3f).apply {
            duration = 600
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { ring.alpha = it.animatedValue as Float }
            start()
        }
        recognizer.start(
            onLevel = { level ->
                logo.scaleX = 1f + level * 0.08f
                logo.scaleY = 1f + level * 0.08f
            },
            onText = { text ->
                stopListening()
                recognized(text)
            },
            onError = { error ->
                stopListening()
                if (VoiceRecognizer.nothingHeard(error)) finishWith("Nichts verstanden", ok = false)
                else useDialog()
            }
        )
    }

    private fun stopListening() {
        listening = false
        recognizer.stop()
        pulse?.cancel()
        ring.alpha = 1f
        ring.visibility = View.INVISIBLE
        logo.scaleX = 1f
        logo.scaleY = 1f
    }

    private fun useDialog() {
        try {
            dialog.launch(VoiceRecognizer.intent())
        } catch (e: ActivityNotFoundException) {
            finishWith("Keine Spracherkennung", ok = false)
        }
    }

    private fun recognized(text: String) {
        logo.setImageResource(R.drawable.logo_gruen)
        setRing(Color.parseColor("#4CAF50"))
        statusView.text = text
        // Erst die aktuellen Einstellungen (Name) vom Handy holen, dann senden
        settings.refreshFromPhone(this) {
            lifecycleScope.launch {
                val reply = IoBrokerApiClient.sendCommand(text, settings.baseUrl, settings.stateId, settings.user)
                finishWith(reply.message, reply.ok)
            }
        }
    }

    /** Ein kurzes Vibrieren bei Erfolg, zwei bei Misserfolg. */
    private fun finishWith(message: String, ok: Boolean) {
        if (!ok) {
            logo.setImageResource(R.drawable.logo_blau)
            setRing(Color.parseColor("#FF5252"))
        }
        statusView.text = message
        val pattern = if (ok) longArrayOf(0, 80) else longArrayOf(0, 120, 100, 120)
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(pattern, -1))
        lifecycleScope.launch {
            delay(if (ok) 1500 else 3000)
            finish()
        }
    }
}
