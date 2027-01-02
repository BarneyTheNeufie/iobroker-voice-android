package de.barneytheneufie.iobrokervoice.tablet

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Spracheingabe als Overlay über Fully: Logo antippen in der VIS, sprechen, Ergebnis sehen, fertig.
 * Keine Einstellungen. Der Benutzer ist immer "Tablet".
 */
class OverlayActivity : Activity() {

    private companion object {
        const val BASE_URL = "http://192.168.1.246:8093"
        const val STATE_ID = "0_userdata.0.Smartwatch.Anfrage"
        const val USER = "Tablet"
        const val REQUEST_MIC = 1
        const val REQUEST_DIALOG = 2
        val ROT = Color.parseColor("#FF5252")
        val GRUEN = Color.parseColor("#4CAF50")
    }

    private val scope = MainScope()
    private val handler = Handler(Looper.getMainLooper())
    private val recognizer by lazy { VoiceRecognizer(this) }
    private lateinit var ring: View
    private lateinit var logo: ImageView
    private lateinit var status: TextView

    private var listening = false
    private var sending = false
    private var dialogOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(buildView())
        begin()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!listening && !sending && !dialogOpen) begin()
    }

    override fun onStop() {
        super.onStop()
        // Wird das Overlay verdeckt, nicht unsichtbar weiter zuhören. Senden läuft noch zu Ende.
        if (!sending && !dialogOpen && !isChangingConfigurations) finishAndRemoveTask()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        recognizer.stop()
        scope.cancel()
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun buildView(): View {
        val metrics = resources.displayMetrics
        val size = (minOf(metrics.widthPixels, metrics.heightPixels) * 0.55f).toInt()

        ring = View(this)
        logo = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        status = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 30f
            gravity = Gravity.CENTER
            setPadding(dp(32), dp(24), dp(32), 0)
        }

        val circle = FrameLayout(this).apply {
            addView(ring, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
            addView(logo, FrameLayout.LayoutParams(size - dp(36), size - dp(36), Gravity.CENTER))
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#CC000000"))
            // Platz, damit der pulsierende Ring nicht abgeschnitten wird
            addView(circle, LinearLayout.LayoutParams((size * 1.15f).toInt(), (size * 1.15f).toInt()))
            addView(status, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            // Antippen neben oder auf dem Logo bricht ab
            setOnClickListener { finishAndRemoveTask() }
        }
    }

    private fun show(text: String, color: Int, done: Boolean = false) {
        status.text = text
        ring.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(dp(10), color)
        }
        ring.scaleX = 1f
        ring.scaleY = 1f
        logo.setImageResource(if (done) R.drawable.logo_gruen else R.drawable.logo_blau)
    }

    private fun closeAfter(millis: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ finishAndRemoveTask() }, millis)
    }

    private fun begin() {
        handler.removeCallbacksAndMessages(null)
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else {
            show("Bitte das Mikrofon erlauben", Color.TRANSPARENT)
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode != REQUEST_MIC) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) listen()
        else {
            show("Mikrofon nicht erlaubt", ROT)
            closeAfter(4000)
        }
    }

    private fun listen() {
        if (!recognizer.isAvailable()) {
            useDialog()
            return
        }
        listening = true
        show("Ich höre...", ROT)
        recognizer.start(
            onLevel = {
                ring.scaleX = 1f + it * 0.12f
                ring.scaleY = 1f + it * 0.12f
            },
            onText = {
                listening = false
                send(it)
            },
            onError = { error ->
                listening = false
                if (VoiceRecognizer.nothingHeard(error)) {
                    show("Nichts verstanden", Color.TRANSPARENT)
                    closeAfter(3000)
                } else useDialog()
            }
        )
    }

    /** Ersatzweg, wenn die Erkennung ohne Google-Fenster nicht geht. */
    private fun useDialog() {
        try {
            dialogOpen = true
            startActivityForResult(VoiceRecognizer.intent(), REQUEST_DIALOG)
        } catch (e: ActivityNotFoundException) {
            dialogOpen = false
            show("Keine Spracherkennung installiert", ROT)
            closeAfter(5000)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_DIALOG) return
        dialogOpen = false
        val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty().trim()
        if (resultCode == RESULT_OK && text.isNotEmpty()) send(text) else finishAndRemoveTask()
    }

    private fun send(text: String) {
        sending = true
        show("„$text“\nSende...", GRUEN, done = true)
        scope.launch {
            val reply = IoBrokerApiClient.sendCommand(text, BASE_URL, STATE_ID, USER)
            sending = false
            show("„$text“\n${reply.message}", if (reply.ok) GRUEN else ROT, done = reply.ok)
            closeAfter(if (reply.ok) 3000 else 5000)
        }
    }
}
