package com.kaizhe123.wifimap

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
                var captureBusy by remember { mutableStateOf(false) }
                var surveyStatus by remember { mutableStateOf("Start a survey, then walk around. A point is sampled about every 5 seconds.") }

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
                        "Permission ready. Tap Start survey."
                    } else {
                        "Location permission is needed to save survey points."
                    }
                }

                suspend fun checkForUpdates() {
                    checkingUpdates = true
                    val result = withContext(Dispatchers.IO) {
                        runCatching { UpdateChecker.check(BuildConfig.VERSION_NAME, BuildConfig.BUILD_RUN_NUMBER) }.getOrNull()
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

                LaunchedEffect(recording) {
                    if (recording) {
                        while (isActive && recording) {
                            captureBusy = true
                            try {
                                val saved = repository.recordPoint()
                                samples = listOf(saved) + samples
                                surveyStatus = "Survey running · saved point #${saved.id}"
                            } catch (error: Exception) {
                                surveyStatus = error.message ?: "Could not capture this point."
                                recording = false
                            } finally {
                                captureBusy = false
                            }
                            if (recording) delay(5_000)
                        }
                    }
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
                            "Walk around and build a top-down signal map from GPS-tagged readings.",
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
                                        "Approximate location is enabled. Map points may be less accurate."
                                    } else {
                                        "Allow location while using the app so each signal reading can be placed on the map."
                                    }
                                )

                                Button(
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = !recording && !captureBusy,
                                    onClick = {
                                        if (!hasLocationPermission) {
                                            permissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        } else {
                                            recording = true
                                            surveyStatus = "Starting survey and getting the first GPS fix…"
                                        }
                                    }
                                ) { Text("Start survey") }

                                OutlinedButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = recording,
                                    onClick = {
                                        recording = false
                                        surveyStatus = "Survey stopped. Your points are saved on this phone."
                                    }
                                ) { Text("Stop survey") }

                                if (recording || captureBusy) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                                Text(surveyStatus, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Automatic sampling is about every 5 seconds while this screen is open. Keep Signal Map open as you walk.",
                                    style = MaterialTheme.typography.bodySmall
                                )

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
                                        "Mobile reading is optional. GPS mapping works without it.",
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
                                Text("Top-down signal map", style = MaterialTheme.typography.titleLarge)
                                Text("Each dot is a saved GPS sample. Colours show signal strength.")
                                SignalMapCanvas(samples = samples)
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LegendDot(Color(0xFF16A34A), "Strong")
                                    LegendDot(Color(0xFFEAB308), "Medium")
                                    LegendDot(Color(0xFFEA580C), "Weak")
                                    LegendDot(Color(0xFFDC2626), "Very weak")
                                }
                                Text(
                                    "This is a relative plot of your recorded path, not a street/building map. No camera, floor-plan upload, or IP address is used.",
                                    style = MaterialTheme.typography.bodySmall
                                )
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
                                Text("• Available cellular signal in dBm and radio type")
                                Text(
                                    "No IP address, WiFi name, BSSID, or password is recorded. Survey data stays in local app storage.",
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
                                    "No points yet. Tap Start survey and walk around to collect readings.",
                                    Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            samples.take(50).forEach { sample -> SampleCard(sample) }
                            if (samples.size > 50) Text("Showing the latest 50 points.")
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("App updates", style = MaterialTheme.typography.titleMedium)
                                Text("Version ${BuildConfig.VERSION_NAME}")
                                Text(updateStatus)
                                if (checkingUpdates) LinearProgressIndicator(Modifier.fillMaxWidth())
                                OutlinedButton(
                                    onClick = { scope.launch { checkForUpdates() } },
                                    enabled = !checkingUpdates
                                ) { Text("Check for updates") }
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
                                if (available.mandatory) Text("This update is marked mandatory.")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(available.apkUrl)))
                            }) { Text("Download update") }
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
private fun SignalMapCanvas(samples: List<SignalSample>) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(Color(0xFFF1F5F9))
    ) {
        val points = samples.take(200).mapNotNull { sample ->
            val strength = sample.wifiRssiDbm ?: sample.cellularDbm ?: return@mapNotNull null
            Triple(sample, strength, signalColour(strength))
        }
        for (i in 1..4) {
            val x = size.width * i / 5f
            val y = size.height * i / 5f
            drawLine(Color(0xFFCBD5E1), Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            drawLine(Color(0xFFCBD5E1), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
        if (points.isEmpty()) return@Canvas

        val minLat = points.minOf { it.first.latitude }
        val maxLat = points.maxOf { it.first.latitude }
        val minLon = points.minOf { it.first.longitude }
        val maxLon = points.maxOf { it.first.longitude }
        val latRange = (maxLat - minLat).coerceAtLeast(0.00005)
        val lonRange = (maxLon - minLon).coerceAtLeast(0.00005)
        val pad = 24.dp.toPx()
        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
        val usableH = (size.height - pad * 2).coerceAtLeast(1f)

        points.asReversed().forEach { (sample, _, colour) ->
            val x = pad + ((sample.longitude - minLon) / lonRange).toFloat() * usableW
            val y = pad + ((maxLat - sample.latitude) / latRange).toFloat() * usableH
            drawCircle(colour.copy(alpha = 0.22f), radius = 15.dp.toPx(), center = Offset(x, y))
            drawCircle(colour, radius = 6.dp.toPx(), center = Offset(x, y))
        }
    }
}

private fun signalColour(dbm: Int): Color = when {
    dbm >= -85 -> Color(0xFF16A34A)
    dbm >= -100 -> Color(0xFFEAB308)
    dbm >= -110 -> Color(0xFFEA580C)
    else -> Color(0xFFDC2626)
}

@androidx.compose.runtime.Composable
private fun LegendDot(colour: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.height(10.dp).fillMaxWidth(0.04f)) {
            drawCircle(colour, radius = size.minDimension / 2)
        }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@androidx.compose.runtime.Composable
private fun SampleCard(sample: SignalSample) {
    val capturedAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(sample.capturedAt))
    val coordinates = String.format(Locale.US, "%.5f, %.5f", sample.latitude, sample.longitude)
    val accuracy = "±${sample.accuracyMeters.toInt()} m"

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Point #${sample.id}", style = MaterialTheme.typography.titleMedium)
            Text(capturedAt, style = MaterialTheme.typography.bodySmall)
            Text(coordinates, style = MaterialTheme.typography.bodyMedium)
            Text("Location accuracy: $accuracy", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
