package com.kaizhe123.wifimap

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class SignalSample(
    val id: Long = 0,
    val capturedAt: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val wifiRssiDbm: Int?,
    val wifiLinkSpeedMbps: Int?,
    val cellularDbm: Int?,
    val cellularType: String?
)

/**
 * Keeps survey points on this device only. No location or signal data is uploaded.
 */
class SurveyDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SAMPLES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                captured_at INTEGER NOT NULL,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                accuracy_m REAL NOT NULL,
                wifi_rssi_dbm INTEGER,
                wifi_link_speed_mbps INTEGER,
                cellular_dbm INTEGER,
                cellular_type TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Keep this method for future schema migrations. Existing survey points are preserved.
    }

    fun insert(sample: SignalSample): Long {
        val values = ContentValues().apply {
            put("captured_at", sample.capturedAt)
            put("latitude", sample.latitude)
            put("longitude", sample.longitude)
            put("accuracy_m", sample.accuracyMeters)
            put("wifi_rssi_dbm", sample.wifiRssiDbm)
            put("wifi_link_speed_mbps", sample.wifiLinkSpeedMbps)
            put("cellular_dbm", sample.cellularDbm)
            put("cellular_type", sample.cellularType)
        }
        return writableDatabase.insertOrThrow(TABLE_SAMPLES, null, values)
    }

    fun latest(limit: Int = 100): List<SignalSample> {
        val safeLimit = limit.coerceIn(1, 500)
        val result = mutableListOf<SignalSample>()
        readableDatabase.rawQuery(
            """
            SELECT id, captured_at, latitude, longitude, accuracy_m,
                   wifi_rssi_dbm, wifi_link_speed_mbps, cellular_dbm, cellular_type
            FROM $TABLE_SAMPLES
            ORDER BY captured_at DESC
            LIMIT $safeLimit
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += SignalSample(
                    id = cursor.getLong(0),
                    capturedAt = cursor.getLong(1),
                    latitude = cursor.getDouble(2),
                    longitude = cursor.getDouble(3),
                    accuracyMeters = cursor.getFloat(4),
                    wifiRssiDbm = if (cursor.isNull(5)) null else cursor.getInt(5),
                    wifiLinkSpeedMbps = if (cursor.isNull(6)) null else cursor.getInt(6),
                    cellularDbm = if (cursor.isNull(7)) null else cursor.getInt(7),
                    cellularType = if (cursor.isNull(8)) null else cursor.getString(8)
                )
            }
        }
        return result
    }

    companion object {
        private const val DATABASE_NAME = "signal_map_surveys.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_SAMPLES = "survey_samples"
    }
}
