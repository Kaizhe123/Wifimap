package com.kaizhe123.wifimap

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val scope = rememberCoroutineScope()
                var update by remember { mutableStateOf<AppUpdate?>(null) }
                var checking by remember { mutableStateOf(true) }
                var status by remember { mutableStateOf("Checking for updates…") }

                suspend fun checkUpdates() {
                    checking = true
                    update = withContext(Dispatchers.IO) {
                        runCatching { UpdateChecker.check(BuildConfig.VERSION_NAME) }.getOrNull()
                    }
                    checking = false
                    status = if (update == null) "No newer release found." else "A new version is available."
                }

                LaunchedEffect(Unit) { checkUpdates() }

                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text("Signal Map", style = MaterialTheme.typography.headlineLarge)
                        Text("GPS-based WiFi and mobile signal survey")
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Version " + BuildConfig.VERSION_NAME, style = MaterialTheme.typography.titleMedium)
                                Text(status)
                                if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                                OutlinedButton(
                                    onClick = { scope.launch { checkUpdates() } },
                                    enabled = !checking
                                ) { Text("Check for updates") }
                            }
                        }
                        Text("Updates are distributed through GitHub Releases.")
                    }
                }

                update?.let { available ->
                    AlertDialog(
                        onDismissRequest = { if (!available.mandatory) update = null },
                        title = { Text("Update available") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Signal Map " + available.version + " is available.")
                                Text(available.notes)
                                if (available.mandatory) Text("This update is marked mandatory.")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(available.apkUrl))
                                startActivity(intent)
                            }) { Text("Download update") }
                        },
                        dismissButton = {
                            if (!available.mandatory) TextButton(onClick = { update = null }) { Text("Later") }
                        }
                    )
                }
            }
        }
    }
}
