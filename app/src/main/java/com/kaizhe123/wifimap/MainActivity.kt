package com.kaizhe123.wifimap

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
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
            val context = LocalContext.current
            var headingDegrees by remember { mutableStateOf<Float?>(null) }
            DisposableEffect(context) {
                val sensorManager = context.getSystemService(android.content.Context.SENSOR_SERVICE) as SensorManager
                val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                val listener = object : SensorEventListener {
                    private val rotationMatrix = FloatArray(9)
                    private val orientation = FloatArray(3)
                    override fun onSensorChanged(event: SensorEvent) {
                        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            SensorManager.getOrientation(rotationMatrix, orientation)
                            headingDegrees = ((Math.toDegrees(orientation[0].toDouble()).toFloat() + 360f) % 360f)
                        }
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                if (rotationSensor != null) {
                    sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
                }
                onDispose { sensorManager.unregisterListener(listener) }
            }
            val prefs = remember { context.getSharedPreferences("signal_map_settings", android.content.Context.MODE_PRIVATE) }
            var language by remember { mutableStateOf(prefs.getString("language", "en") ?: "en") }
            var appTheme by remember { mutableStateOf(prefs.getString("theme", "white") ?: "white") }
            var sampleInterval by remember { mutableIntStateOf(prefs.getInt("sample_interval", 5)) }
            var settingsOpen by remember { mutableStateOf(false) }
            val chinese = language == "zh"
            val palette = when (appTheme) {
                "black" -> darkColorScheme()
                "ocean" -> lightColorScheme(primary = Color(0xFF0E7490), secondary = Color(0xFF0F766E), background = Color(0xFFEFF8FB), surface = Color(0xFFF7FCFE))
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = palette) {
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
                var updateDownloading by remember { mutableStateOf(false) }
                var updateProgress by remember { mutableIntStateOf(0) }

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
                            if (recording) delay(sampleInterval * 1_000L)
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
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("WiFiMap", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { settingsOpen = true }) { Text(if (chinese) "⚙ 设置" else "⚙ Settings") }
                        }
                        Text(if (chinese) "四处走动，使用 GPS 定位的信号读数建立俯视信号图。" else "Walk around and build a top-down signal map from GPS-tagged readings.", style = MaterialTheme.typography.bodyLarge)

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(if (chinese) "调查记录" else "Survey capture", style = MaterialTheme.typography.titleLarge)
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
                                ) { Text(if (chinese) "开始调查" else "Start survey") }

                                OutlinedButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = recording,
                                    onClick = {
                                        recording = false
                                        surveyStatus = "Survey stopped. Your points are saved on this phone."
                                    }
                                ) { Text(if (chinese) "停止调查" else "Stop survey") }

                                if (recording || captureBusy) {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                                Text(surveyStatus, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Automatic sampling is about every 5 seconds while this screen is open. Keep WiFiMap open as you walk.",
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
                                        Text(if (chinese) "启用移动网络信号读取" else "Enable mobile signal reading")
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
                                Text(if (chinese) "俯视信号图" else "Top-down signal map", style = MaterialTheme.typography.titleLarge)
                                Text(if (chinese) "显示你的 GPS 行走路线，并用渐变颜色显示沿途信号强度。" else "Your GPS walking route with a soft signal-strength heatmap along the path.")
                                SignalMapCanvas(samples = samples, headingDegrees = headingDegrees)
                                Text(
                                    headingDegrees?.let { "Phone direction · ${it.toInt()}°" } ?: "Phone direction unavailable · compass sensor not detected",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    LegendDot(Color(0xFF16A34A), if (chinese) "强" else "Strong")
                                    LegendDot(Color(0xFFEAB308), if (chinese) "中" else "Medium")
                                    LegendDot(Color(0xFFEA580C), if (chinese) "弱" else "Weak")
                                    LegendDot(Color(0xFFDC2626), if (chinese) "很弱" else "Very weak")
                                }
                                Text(
                                    "Route-based heatmap, not a street/building map. No floor plan, camera, or IP address is used.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(if (chinese) "收集的数据" else "What is collected", style = MaterialTheme.typography.titleMedium)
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
                            Text(if (chinese) "已保存的点" else "Saved points", style = MaterialTheme.typography.titleLarge)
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
                                Text(if (chinese) "应用更新" else "App updates", style = MaterialTheme.typography.titleMedium)
                                Text("Version ${BuildConfig.VERSION_NAME}")
                                Text(updateStatus)
                                if (checkingUpdates) LinearProgressIndicator(Modifier.fillMaxWidth())
                                if (updateDownloading) {
                                    LinearProgressIndicator(progress = { updateProgress / 100f }, modifier = Modifier.fillMaxWidth())
                                    Text("$updateProgress%")
                                }
                                update?.let { available ->
                                    Text(if (available.directApk) "Version ${available.version} is ready to download in WiFiMap." else "A test build is available. Test builds still need the GitHub artifact ZIP.")
                                    Button(
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = !updateDownloading,
                                        onClick = {
                                            if (available.directApk) {
                                                scope.launch {
                                                    updateDownloading = true
                                                    updateProgress = 0
                                                    updateStatus = "Downloading update…"
                                                    runCatching {
                                                        UpdateInstaller.downloadAndPrompt(context, available.apkUrl) { updateProgress = it }
                                                    }.onFailure { error ->
                                                        updateStatus = error.message ?: "Could not install update."
                                                        updateDownloading = false
                                                    }
                                                }
                                            } else {
                                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(available.apkUrl)))
                                            }
                                        }
                                    ) { Text(if (available.directApk) "Download & install" else "Open test build") }
                                }
                                OutlinedButton(
                                    onClick = { scope.launch { checkForUpdates() } },
                                    enabled = !checkingUpdates
                                ) { Text(if (chinese) "检查更新" else "Check for updates") }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }

                if (settingsOpen) {
                    AlertDialog(
                        onDismissRequest = { settingsOpen = false },
                        title = { Text(if (chinese) "设置" else "Settings") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Language / 语言", fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { language = "en"; prefs.edit().putString("language", "en").apply() }) { Text((if (language == "en") "✓ " else "") + "English") }
                                    OutlinedButton(onClick = { language = "zh"; prefs.edit().putString("language", "zh").apply() }) { Text((if (language == "zh") "✓ " else "") + "简体中文") }
                                }
                                Text(if (chinese) "背景颜色" else "Background colour", fontWeight = FontWeight.SemiBold)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("white" to (if (chinese) "白色" else "White"), "black" to (if (chinese) "黑色" else "Black"), "ocean" to (if (chinese) "海洋蓝" else "Ocean blue")).forEach { (key, label) ->
                                        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { appTheme = key; prefs.edit().putString("theme", key).apply() }) { Text((if (appTheme == key) "✓ " else "") + label) }
                                    }
                                }
                                Text(if (chinese) "自动记录间隔" else "Survey sampling interval", fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(3, 5, 10).forEach { seconds ->
                                        OutlinedButton(onClick = { sampleInterval = seconds; prefs.edit().putInt("sample_interval", seconds).apply() }) { Text((if (sampleInterval == seconds) "✓ " else "") + "${seconds}s") }
                                    }
                                }
                                Text(if (chinese) "设置保存在此手机。更改间隔会影响之后的调查。" else "Settings are saved on this phone. Changing the interval affects future surveys.", style = MaterialTheme.typography.bodySmall)
                            }
                        },
                        confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text(if (chinese) "完成" else "Done") } }
                    )
                }

                update?.let { available ->
                    AlertDialog(
                        onDismissRequest = { if (!available.mandatory && !updateDownloading) update = null },
                        title = { Text(if (chinese) "发现新版本" else "Update available") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("WiFiMap ${available.version} is available.")
                                Text(available.notes)
                                if (available.directApk) {
                                    Text(if (chinese) "更新将直接下载到应用内，然后由 Android 确认安装。" else "The APK downloads inside WiFiMap. Android will then ask you to approve installation.")
                                    if (updateDownloading) {
                                        LinearProgressIndicator(progress = { updateProgress / 100f }, modifier = Modifier.fillMaxWidth())
                                        Text("$updateProgress%")
                                    }
                                } else {
                                    Text(if (chinese) "这是测试版构建，需要从 GitHub 下载构建压缩包。" else "This is a test build. Download its GitHub Actions ZIP artifact manually.")
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = !updateDownloading,
                                onClick = {
                                    if (available.directApk) {
                                        scope.launch {
                                            updateDownloading = true
                                            updateProgress = 0
                                            updateStatus = "Downloading update…"
                                            runCatching {
                                                UpdateInstaller.downloadAndPrompt(context, available.apkUrl) { updateProgress = it }
                                            }.onFailure { error ->
                                                updateStatus = error.message ?: "Could not install update."
                                                updateDownloading = false
                                            }
                                        }
                                    } else {
                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(available.apkUrl)))
                                    }
                                }
                            ) { Text(if (chinese) "下载并安装" else if (available.directApk) "Download & install" else "Open test build") }
                        },
                        dismissButton = {
                            if (!available.mandatory) {
                                TextButton(onClick = { update = null }) { Text(if (chinese) "稍后" else "Later") }
                            }
                        }
                    )
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun SignalMapCanvas(samples: List<SignalSample>, headingDegrees: Float?) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp)
            .background(Color(0xFFF1F5F9))
    ) {
        val points = samples.takeLast(80).mapNotNull { sample ->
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

        // Convert GPS coordinates to local metres so the route keeps its real-world proportions.
        val meanLatitude = points.map { it.first.latitude }.average()
        val metresPerDegreeLongitude = 111_320.0 * kotlin.math.cos(Math.toRadians(meanLatitude))
        val projected = points.map { (sample, strength, colour) ->
            Triple(
                Offset(
                    (sample.longitude * metresPerDegreeLongitude).toFloat(),
                    (sample.latitude * 111_320.0).toFloat()
                ),
                strength,
                colour
            )
        }
        val minX = projected.minOf { it.first.x }
        val maxX = projected.maxOf { it.first.x }
        val minY = projected.minOf { it.first.y }
        val maxY = projected.maxOf { it.first.y }
        val rangeX = (maxX - minX).coerceAtLeast(2f)
        val rangeY = (maxY - minY).coerceAtLeast(2f)
        val pad = 38.dp.toPx()
        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
        val usableH = (size.height - pad * 2).coerceAtLeast(1f)
        val scale = minOf(usableW / rangeX, usableH / rangeY)
        val offsetX = (size.width - rangeX * scale) / 2f
        val offsetY = (size.height - rangeY * scale) / 2f
        val screenPoints = projected.map { (point, strength, colour) ->
            Triple(
                Offset(offsetX + (point.x - minX) * scale, size.height - offsetY - (point.y - minY) * scale),
                strength,
                colour
            )
        }

        // Draw the walked route first, then blend signal readings around each sample.
        if (screenPoints.size > 1) {
            val route = Path().apply {
                moveTo(screenPoints.first().first.x, screenPoints.first().first.y)
                screenPoints.drop(1).forEach { lineTo(it.first.x, it.first.y) }
            }
            drawPath(route, Color(0xFF334155).copy(alpha = 0.55f), style = Stroke(width = 3.dp.toPx()))
        }

        val heatRadius = 38.dp.toPx()
        screenPoints.forEach { (center, _, colour) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colour.copy(alpha = 0.58f),
                        colour.copy(alpha = 0.32f),
                        colour.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = heatRadius
                ),
                radius = heatRadius,
                center = center
            )
        }

        screenPoints.forEachIndexed { index, (center, strength, colour) ->
            drawCircle(colour.copy(alpha = 0.98f), radius = 4.dp.toPx(), center = center)
            val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(15, 23, 42)
                textSize = 11.dp.toPx()
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                setShadowLayer(2f, 0f, 1f, android.graphics.Color.WHITE)
            }
            drawContext.canvas.nativeCanvas.drawText(
                "${strength} dBm",
                center.x + 7.dp.toPx(),
                center.y - 7.dp.toPx(),
                labelPaint
            )
            if (index == 0 || index == screenPoints.lastIndex) {
                drawCircle(Color.White, radius = 7.dp.toPx(), center = center, style = Stroke(width = 1.5.dp.toPx()))
            }
        }

        // The latest saved point is the user's current map position. The compass arrow
        // points in the direction the phone is facing (not the direction of travel).
        screenPoints.lastOrNull()?.first?.let { current ->
            drawCircle(Color(0xFF2563EB), radius = 11.dp.toPx(), center = current)
            drawCircle(Color.White, radius = 11.dp.toPx(), center = current, style = Stroke(width = 2.dp.toPx()))
            headingDegrees?.let { heading ->
                rotate(heading, pivot = current) {
                    val arrow = Path().apply {
                        moveTo(current.x, current.y - 25.dp.toPx())
                        lineTo(current.x - 9.dp.toPx(), current.y - 7.dp.toPx())
                        lineTo(current.x + 9.dp.toPx(), current.y - 7.dp.toPx())
                        close()
                    }
                    drawPath(arrow, Color(0xFF1D4ED8))
                    drawCircle(Color.White, radius = 2.5.dp.toPx(), center = current)
                }
            }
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
