package de.barneytheneufie.iobrokervoice.presentation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var autoStartVoice by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = WearSettingsStore(this)

        handleAutoVoice(intent)

        setContent {
            MaterialTheme {
                WearVoiceScreen(
                    settings = settings,
                    autoStartVoice = autoStartVoice,
                    onAutoStartConsumed = { autoStartVoice = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAutoVoice(intent)
    }

    private fun handleAutoVoice(intent: Intent?) {
        if (intent?.getBooleanExtra("AUTO_START_VOICE", false) == true) {
            intent.removeExtra("AUTO_START_VOICE")
            autoStartVoice = true
        }
    }
}

@Composable
fun WearVoiceScreen(
    settings: WearSettingsStore,
    autoStartVoice: Boolean = false,
    onAutoStartConsumed: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var statusText by remember { mutableStateOf("Bereit") }
    var lastCommand by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf(settings.baseUrl) }
    var currentState by remember { mutableStateOf(settings.stateId) }
    var shouldFinishAfterVoice by remember { mutableStateOf(false) }

    // Holt beim Öffnen der Uhr-App sofort die zuletzt vom Handy gesendete Konfiguration ab
    LaunchedEffect(context) {
        val dataClient = Wearable.getDataClient(context)
        dataClient.getDataItems(Uri.parse("wear://*/iobroker_config"))
            .addOnSuccessListener { dataItems ->
                for (item in dataItems) {
                    val dataMap = DataMapItem.fromDataItem(item).dataMap
                    val newUrl = dataMap.getString("base_url")
                    val newState = dataMap.getString("state_id")

                    if (!newUrl.isNullOrBlank()) {
                        settings.baseUrl = newUrl
                        currentUrl = settings.baseUrl
                    }
                    if (!newState.isNullOrBlank()) {
                        settings.stateId = newState
                        currentState = settings.stateId
                    }
                    statusText = "Config geladen!"
                }
                dataItems.release()
            }
    }

    // Lauscht auf Konfigurations-Updates vom Smartphone
    DisposableEffect(context) {
        val dataClient = Wearable.getDataClient(context)
        val listener = DataClient.OnDataChangedListener { dataEvents ->
            for (event in dataEvents) {
                if (event.dataItem.uri.path == "/iobroker_config") {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    val newUrl = dataMap.getString("base_url")
                    val newState = dataMap.getString("state_id")

                    if (!newUrl.isNullOrBlank()) {
                        settings.baseUrl = newUrl
                        currentUrl = settings.baseUrl
                    }
                    if (!newState.isNullOrBlank()) {
                        settings.stateId = newState
                        currentState = settings.stateId
                    }
                    statusText = "Config aktualisiert!"
                }
            }
        }

        dataClient.addListener(listener)
        onDispose {
            dataClient.removeListener(listener)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull().orEmpty().trim()
            if (spokenText.isNotEmpty()) {
                lastCommand = spokenText
                statusText = "Sende..."
                scope.launch {
                    val sendResult = IoBrokerApiClient.sendCommand(
                        command = spokenText,
                        baseUrl = currentUrl,
                        stateId = currentState
                    )
                    statusText = sendResult.fold(
                        onSuccess = { "Gesendet!" },
                        onFailure = { "Fehler: ${it.message}" }
                    )
                    if (shouldFinishAfterVoice) {
                        delay(1200) // kurze Pause, damit du "Gesendet!" kurz siehst
                        shouldFinishAfterVoice = false
                        (context as? Activity)?.finish()
                    }
                }
            } else {
                statusText = "Nichts erkannt"
                if (shouldFinishAfterVoice) {
                    shouldFinishAfterVoice = false
                    (context as? Activity)?.finish()
                }
            }
        } else {
            statusText = "Abgebrochen"
            if (shouldFinishAfterVoice) {
                shouldFinishAfterVoice = false
                (context as? Activity)?.finish()
            }
        }
    }

    fun startSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Befehl sprechen...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            statusText = "Keine Spracherkennung"
        }
    }

    // Startet die Spracheingabe automatisch, wenn über das Watchface-Logo geöffnet
    LaunchedEffect(autoStartVoice) {
        if (autoStartVoice) {
            shouldFinishAfterVoice = true
            onAutoStartConsumed()
            startSpeechInput()
        }
    }

    AppScaffold {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "ioBroker Voice",
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { startSpeechInput() },
                modifier = Modifier.size(64.dp)
            ) {
                Text(text = "🎤", fontSize = 24.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center
            )

            if (lastCommand.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"$lastCommand\"",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}