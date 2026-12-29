package de.barneytheneufie.iobrokervoice.presentation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Spracherkennung ohne eigenes Google-Fenster. Alle Aufrufe auf dem Haupt-Thread. */
class VoiceRecognizer(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(onLevel: (Float) -> Unit, onText: (String) -> Unit, onError: (Int) -> Unit) {
        stop()
        val speech = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = speech

        fun fail(error: Int) {
            stop()
            onError(error)
        }
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) = onLevel((rmsdB / 10f).coerceIn(0f, 1f))
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) = fail(error)
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty().trim()
                if (text.isEmpty()) {
                    fail(SpeechRecognizer.ERROR_NO_MATCH)
                } else {
                    stop()
                    onText(text)
                }
            }
        })
        speech.startListening(intent())
        // Falls der Dienst gar nicht antwortet
        handler.postDelayed({ fail(SpeechRecognizer.ERROR_SPEECH_TIMEOUT) }, 15_000)
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
    }

    companion object {
        fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Bitte sprechen...")

        /** Nichts gehört oder nichts verstanden: kein Grund für den Ersatzweg. */
        fun nothingHeard(error: Int): Boolean =
            error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
    }
}
