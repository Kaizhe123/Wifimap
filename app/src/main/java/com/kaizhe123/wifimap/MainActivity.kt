package com.kaizhe123.wifimap

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val repository = remember { SurveyRepository(context) }

                var permissionRevision by remember { mutableIntStateOf(0) }
                val hasFineLocation = remember(permissionRevision) {
                    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                val hasCoarseLocation = remember(permissionRevision) {
                    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                }
                val hasLocationPermission = hasFineLocation || hasCoarseLocation
                val hasPhonePermission = remember(permissionRevision) {
                    context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                }

                var samples by remember { mutableStateOf<List<SignalSample>>(emptyList()) }
                var recording by remember { mutableStateOf(false) }
                var surveyStatus by remember { mutableStateOf("Your survey points stay on this device.") }

                var update by remember { mutableStateOf<AppUpdate?>(null) }
                var checkingUpdates by remember { mutableStateOf(true) }
                var updateStatus by remember { mutableStateOf("Checking for updates…") }

                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    permissionRevision += 1
                    surveyStatus = if (
                        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED ||
                        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                    ) {
                        "Permission ready. Tap Record point to capture a reading."
                    } else {
                        "Location permission is needed to save a survey point."
                    }
                }

                suspend fun checkForUpdates() {
                    checkingUpdates = true
                    val result = withContext(Dispatchers.IO) {
                        runCatching { UpdateChecker.check(BuildConfig.VERSION_NAME) }.getOrNull()
                    }
                    update = result
                    checkingUpdates = false
                    updateStatus = if (result == null) {
                        "You are using the latest available version."
                    } else {
                        "A newer version is available."
                    }
                }

                LaunchedEffect(Unit) {
                    samples = repository.loadLatest()
                    checkForUpdates()
                }

                Surface(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            "Signal Map",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Collect WiFi and mobile signal readings at GPS points.",
                            style = MaterialTheme.typography.bodyLarge
                        )

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Survey capture", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    if (hasFineLocation) {
                                        "Precise location permission is enabled."
                                    } else if (hasCoarseLocation) {
                                        "Approximate location is enabled. Points may be less accurate."
                                    } else {
                                        "Allow location while using the app to record where each reading was taken."
                                    }
                                )

                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !recording,
                                    onClick = {
                                        if (!hasLocationPermission) {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        } else {
                                            scope.launch {
                                                recording = true
                                                surveyStatus = "Getting a fresh location and reading signals…"
                                                try {
                                                    val saved = repository.recordPoint()
                                                    samples = listOf(saved) + samples
                                                    surveyStatus = "Point saved on this phone."
                                                } catch (error: Exception) {
                                                    surveyStatus = error.message
                                                        ?: "Could not record this point. Please try again."
                                                } finally {
                                                    recording = false
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Text(
                                        when {
                                            recording -> "Recording…"
                                            !hasLocationPermission -> "Allow location permission"
                                            else -> "Record point"
                                        }
                                    )
                                }

                                if (recording) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                                Text(surveyStatus, style = MaterialTheme.typography.bodyMedium)

                                if (!hasPhonePermission) {
                                    OutlinedButton(
                                        onClick = {
                                            permissionLauncher.launch(
                                                arrayOf(Manifest.permission.READ_PHONE_STATE)
                                            )
                                        }
                                    ) {
                                        Text("Enable mobile signal reading")
                                    }
                                    Text(
                                        "Mobile reading is optional. WiFi and GPS capture can work without it.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("What is collected", style = MaterialTheme.typography.titleMedium)
                                Text("• GPS coordinates and location accuracy")
                                Text("• Connected WiFi signal in dBm and link speed")
                                Text("• Available cellular signal in dBm and its radio type")
                                Text(
                                    "The app does not save your WiFi name or password. Survey data stays in local app storage.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Saved points", style = MaterialTheme.typography.titleLarge)
                            Text("${samples.size}", style = MaterialTheme.typography.titleMedium)
                        }

                        if (samples.isEmpty()) {
                            Card(Modifier.fillMaxWidth()) {
                                Text(
                                    "No points yet. Go somewhere you want to measure and tap Record point.",
                                    Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            samples.take(50).forEach { sample ->
                                SampleCard(sample)
                            }
                            if (samples.size > 50) {
                                Text("Showing the latest 50 points.")
                            }
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("App updates", style = MaterialTheme.typography.titleMedium)
                                Text("Version ${BuildConfig.VERSION_NAME}")
                                Text(updateStatus)
                                if (checkingUpdates) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                                OutlinedButton(
                                    onClick = { scope.launch { checkForUpdates() } },
                                    enabled = !checkingUpdates
                                ) {
                                    Text("Check for updates")
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                    }
                }

                update?.let { available ->
                    AlertDialog(
                        onDismissRequest = { if (!available.mandatory) update = null },
                        title = { Text("Update available") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Signal Map ${available.version} is available.")
                                Text(available.notes)
                                if (available.mandatory) {
                                    Text("This update is marked mandatory.")
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(available.apkUrl))
                                startActivity(intent)
                            }) {
                                Text("Download update")
                            }
                        },
                        dismissButton = {
                            if (!available.mandatory) {
                                TextButton(onClick = { update = null }) { Text("Later") }
                            }
                        }
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun SampleCard(sample: SignalSample) {
    val capturedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(sample.capturedAt))
    val coordinates = String.format(
        Locale.US,
        "%.5f, %.5f",
        sample.latitude,
        sample.longitude
    )
    val accuracy = "±${sample.accuracyMeters.toInt()} m"

    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Point #${sample.id}", style = MaterialTheme.typography.titleMedium)
            Text(capturedAt, style = MaterialTheme.typography.bodySmall)
            Text(coordinates, style = MaterialTheme.typography.bodyMedium)
            Text("Location accuracy: $accuracy", style = MaterialTheme.typography.bodySmall)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("WiFi", fontWeight = FontWeight.SemiBold)
                    Text(sample.wifiRssiDbm?.let { "$it dBm" } ?: "Unavailable")
                    sample.wifiLinkSpeedMbps?.let { Text("$it Mbps", style = MaterialTheme.typography.bodySmall) }
                }
                Column(Modifier.weight(1f)) {
                    Text("Mobile", fontWeight = FontWeight.SemiBold)
                    Text(sample.cellularDbm?.let { "$it dBm" } ?: "Unavailable")
                    sample.cellularType?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
    }
}
