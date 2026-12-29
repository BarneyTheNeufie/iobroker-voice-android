package de.barneytheneufie.iobrokervoice

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Zählt die Aufrufe über iobrokervoice://sprechen, jeder startet eine Aufnahme. */
    private var recordRequest by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isRecordLink(intent)) recordRequest++
    }

    private fun isRecordLink(intent: Intent?) = intent?.data?.scheme == "iobrokervoice"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settings = SettingsStore(this)
        // Beim Drehen des Handys nicht erneut aufnehmen
        if (savedInstanceState == null && isRecordLink(intent)) recordRequest++

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MobileScreen(settings, recordRequest)
                }
            }
        }
    }
}

@Composable
fun MobileScreen(settings: SettingsStore, recordRequest: Int) {
    val scope = rememberCoroutineScope()

    var statusText by rememberSaveable { mutableStateOf("Antippen und sprechen") }
    var showSettings by rememberSaveable { mutableStateOf(settings.user.isBlank()) }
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

    val recognizer = remember { VoiceRecognizer(context) }
    var listening by remember { mutableStateOf(false) }
    var recognized by remember { mutableStateOf(false) }
    var level by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) {
        // Beim Start an die Uhr übertragen, damit sie den Namen sicher kennt
        if (settings.user.isNotBlank()) syncToWatch(context, settings) {}
        onDispose { recognizer.stop() }
    }

    fun onSpoken(text: String) {
        recognized = true
        send(text)
    }

    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull().orEmpty().trim()
        if (result.resultCode == Activity.RESULT_OK && spoken.isNotEmpty()) onSpoken(spoken)
    }

    fun useDialog() {
        try {
            dialog.launch(VoiceRecognizer.intent())
        } catch (e: ActivityNotFoundException) {
            statusText = "Keine Spracherkennung installiert"
        }
    }

    fun listen() {
        recognized = false
        if (!recognizer.isAvailable()) {
            useDialog()
            return
        }
        listening = true
        statusText = "Ich höre..."
        recognizer.start(
            onLevel = { level = it },
            onText = {
                listening = false
                onSpoken(it)
            },
            onError = { error ->
                listening = false
                if (VoiceRecognizer.nothingHeard(error)) statusText = "Nichts verstanden"
                else useDialog()
            }
        )
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else statusText = "Mikrofon nicht erlaubt"
    }

    fun onLogoTap() {
        if (listening) {
            listening = false
            recognizer.stop()
            statusText = "Abgebrochen"
        } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            listen()
        } else {
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(recordRequest) {
        if (recordRequest > 0 && !listening) onLogoTap()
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

        Text(
            user.ifBlank { "Bitte unten den Namen wählen" },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(32.dp))

        val ringColor = when {
            listening -> Color(0xFFFF5252)
            recognized -> Color(0xFF4CAF50)
            else -> Color.Transparent
        }
        Box(
            modifier = Modifier
                .size(260.dp)
                .scale(1f + if (listening) level * 0.08f else 0f)
                .border(6.dp, ringColor, CircleShape)
                .padding(8.dp)
                .clip(CircleShape)
                .clickable(onClickLabel = "Sprechen") { onLogoTap() },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(if (recognized) R.drawable.logo_gruen else R.drawable.logo_blau),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .background(Color(0x99000000), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_mic),
                    contentDescription = "Sprechen",
                    tint = Color.White,
                    modifier = Modifier.size(64.dp)
                )
            }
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

        if (showSettings) {
            Text("Wer benutzt dieses Handy?", style = MaterialTheme.typography.titleMedium)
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
            SettingsSection(settings)
        }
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
