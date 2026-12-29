package de.barneytheneufie.iobrokervoice

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settings = SettingsStore(this)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MobileScreen(settings)
                }
            }
        }
    }
}

@Composable
fun MobileScreen(settings: SettingsStore) {
    val scope = rememberCoroutineScope()

    var statusText by rememberSaveable { mutableStateOf("Antippen und sprechen") }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var typedText by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf(settings.user) }
    val context = LocalContext.current

    fun send(command: String) {
        statusText = "Sende..."
        scope.launch {
            val reply = IoBrokerApiClient.sendCommand(command, settings.baseUrl, settings.stateId, user)
            statusText = "\"$command\"\n${reply.message}"
        }
    }

    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull().orEmpty().trim()
        if (result.resultCode == Activity.RESULT_OK && spoken.isNotEmpty()) send(spoken)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("ioBroker Voice", style = MaterialTheme.typography.headlineSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsStore.USERS.forEach { name ->
                FilterChip(
                    selected = user == name,
                    onClick = {
                        user = name
                        settings.user = name
                        syncToWatch(context, settings) {}
                    },
                    label = { Text(name) }
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        Button(
            onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Befehl sprechen...")
                try {
                    speech.launch(intent)
                } catch (e: ActivityNotFoundException) {
                    statusText = "Keine Spracherkennung installiert"
                }
            },
            shape = CircleShape,
            modifier = Modifier.size(180.dp)
        ) {
            Text("🎤", fontSize = 64.sp)
        }

        Text(statusText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)

        OutlinedTextField(
            value = typedText,
            onValueChange = { typedText = it },
            label = { Text("Oder als Text eingeben") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                send(typedText.trim())
                typedText = ""
            },
            enabled = typedText.isNotBlank() && user.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Text senden")
        }

        TextButton(onClick = { showSettings = !showSettings }) {
            Text(if (showSettings) "Einstellungen ausblenden" else "Einstellungen")
        }

        if (showSettings) SettingsSection(settings)
    }
}

@Composable
private fun SettingsSection(settings: SettingsStore) {
    val context = LocalContext.current

    var baseUrl by remember { mutableStateOf(settings.baseUrl) }
    var stateId by remember { mutableStateOf(settings.stateId) }
    var syncText by remember { mutableStateOf("") }

    OutlinedTextField(
        value = baseUrl,
        onValueChange = { baseUrl = it },
        label = { Text("ioBroker URL (rest-api)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    OutlinedTextField(
        value = stateId,
        onValueChange = { stateId = it },
        label = { Text("Ziel-Datenpunkt") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    Button(
        onClick = {
            settings.baseUrl = baseUrl
            settings.stateId = stateId
            baseUrl = settings.baseUrl
            stateId = settings.stateId

            syncText = "Speichere & sende an Uhr..."
            syncToWatch(context, settings) { syncText = it }
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Speichern & mit Uhr syncen")
    }

    if (syncText.isNotEmpty()) Text(syncText)
}

private fun syncToWatch(context: Context, settings: SettingsStore, onResult: (String) -> Unit) {
    val request = PutDataMapRequest.create("/iobroker_config").apply {
        dataMap.putString("base_url", settings.baseUrl)
        dataMap.putString("state_id", settings.stateId)
        dataMap.putString("user", settings.user)
        dataMap.putLong("updated_at", System.currentTimeMillis())
    }.asPutDataRequest().setUrgent()

    Wearable.getDataClient(context).putDataItem(request)
        .addOnSuccessListener { onResult("Gespeichert & an Uhr gesendet.") }
        .addOnFailureListener { onResult("Gespeichert (Sync-Fehler: ${it.message})") }
}
