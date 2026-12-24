package de.barneytheneufie.iobrokervoice

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
                    MobileConfigScreen(settings)
                }
            }
        }
    }
}

@Composable
fun MobileConfigScreen(settings: SettingsStore) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var baseUrl by remember { mutableStateOf(settings.baseUrl) }
    var stateId by remember { mutableStateOf(settings.stateId) }
    var testCommand by remember { mutableStateOf("Test vom Smartphone") }
    var statusText by remember { mutableStateOf("Bereit") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "ioBroker Voice",
            style = MaterialTheme.typography.headlineSmall
        )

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

                val request = PutDataMapRequest.create("/iobroker_config").apply {
                    dataMap.putString("base_url", settings.baseUrl)
                    dataMap.putString("state_id", settings.stateId)
                    dataMap.putLong("updated_at", System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()

                statusText = "Speichere & sende an Uhr..."
                Wearable.getDataClient(context).putDataItem(request)
                    .addOnSuccessListener {
                        statusText = "Gespeichert & an Uhr gesendet."
                    }
                    .addOnFailureListener {
                        statusText = "Gespeichert (Sync-Fehler: ${it.message})"
                    }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Speichern & mit Uhr syncen")
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        OutlinedTextField(
            value = testCommand,
            onValueChange = { testCommand = it },
            label = { Text("Test-Sprachbefehl") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                statusText = "Sende..."
                scope.launch {
                    val result = IoBrokerApiClient.sendCommand(
                        command = testCommand,
                        baseUrl = settings.baseUrl,
                        stateId = settings.stateId
                    )
                    statusText = result.fold(
                        onSuccess = { "Erfolgreich gesendet!" },
                        onFailure = { "Fehler: ${it.message}" }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Test an ioBroker senden")
        }

        Text(
            text = "Status: $statusText",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}