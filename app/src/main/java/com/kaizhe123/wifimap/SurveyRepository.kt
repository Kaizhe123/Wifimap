package com.kaizhe123.wifimap

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.CancellationSignal
import android.telephony.TelephonyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class SurveyRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = SurveyDatabase(appContext)

    suspend fun recordPoint(): SignalSample {
        val location = currentLocation()
        val wifi = readConnectedWifi()
        val cellular = readCellularSignal()

        val sample = SignalSample(
            capturedAt = System.currentTimeMillis(),
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracy,
            wifiRssiDbm = wifi?.first,
            wifiLinkSpeedMbps = wifi?.second,
            cellularDbm = cellular?.first,
            cellularType = cellular?.second
        )

        val savedId = withContext(Dispatchers.IO) { database.insert(sample) }
        return sample.copy(id = savedId)
    }

    suspend fun loadLatest(): List<SignalSample> =
        withContext(Dispatchers.IO) { database.latest() }

    @SuppressLint("MissingPermission")
    private suspend fun currentLocation(): Location {
        val fineGranted = appContext.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val coarseGranted = appContext.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            throw SecurityException("Allow location permission before recording a point.")
        }

        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }

        if (providers.isEmpty()) {
            throw IllegalStateException("Turn on Location in Android settings, then try again.")
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val recent = providers.mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }.filter { System.currentTimeMillis() - it.time in 0..120_000 }
                .maxByOrNull { it.time }

            return recent ?: throw IllegalStateException(
                "This Android version has no fresh location fix yet. Turn on Location and try again."
            )
        }

        return suspendCancellableCoroutine { continuation ->
            val cancellationSignal = CancellationSignal()
            continuation.invokeOnCancellation { cancellationSignal.cancel() }

            fun tryProvider(index: Int) {
                if (!continuation.isActive) return
                if (index >= providers.size) {
                    continuation.resumeWithException(
                        IllegalStateException("Could not get a location fix. Move to a place with GPS reception and try again.")
                    )
                    return
                }

                try {
                    manager.getCurrentLocation(
                        providers[index],
                        cancellationSignal,
                        appContext.mainExecutor
                    ) { location ->
                        if (!continuation.isActive) return@getCurrentLocation
                        if (location != null) {
                            continuation.resume(location)
                        } else {
                            tryProvider(index + 1)
                        }
                    }
                } catch (error: SecurityException) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                } catch (error: IllegalArgumentException) {
                    tryProvider(index + 1)
                }
            }

            tryProvider(0)
        }
    }

    @SuppressLint("MissingPermission")
    private fun readConnectedWifi(): Pair<Int, Int?>? {
        return try {
            val manager = appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            if (!manager.isWifiEnabled) return null

            @Suppress("DEPRECATION")
            val info = manager.connectionInfo ?: return null
            val rssi = info.rssi
            if (info.networkId == -1 || rssi !in -126..0) return null

            val linkSpeed = info.linkSpeed.takeIf { it > 0 }
            rssi to linkSpeed
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun readCellularSignal(): Pair<Int, String>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        if (appContext.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) return null

        return try {
            val manager = appContext.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            val signal = manager.signalStrength ?: return null
            val bestCell = signal.cellSignalStrengths
                .filter { it.dbm in -160..-20 }
                .maxByOrNull { it.level }
                ?: return null

            val label = when (bestCell.javaClass.simpleName) {
                "CellSignalStrengthNr" -> "5G NR"
                "CellSignalStrengthLte" -> "4G LTE"
                "CellSignalStrengthWcdma" -> "3G WCDMA"
                "CellSignalStrengthGsm" -> "2G GSM"
                "CellSignalStrengthTdscdma" -> "TD-SCDMA"
                else -> "Cellular"
            }
            bestCell.dbm to label
        } catch (_: SecurityException) {
            null
        } catch (_: UnsupportedOperationException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }
}
