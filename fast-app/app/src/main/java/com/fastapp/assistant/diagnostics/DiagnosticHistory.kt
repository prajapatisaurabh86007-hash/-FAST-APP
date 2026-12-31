package com.fastapp.assistant.diagnostics

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.fastapp.assistant.core.AppConfig
import com.fastapp.assistant.core.DeviceSnapshot

data class DiagnosticRecord(
    val capturedAt: Long,
    val score: Int?,
    val ramUsedPercent: Int?,
    val storageUsedPercent: Int?,
    val batteryPercent: Int?,
    val thermalStatus: Int?
)

class DiagnosticHistory(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    "fast_app_history.db",
    null,
    AppConfig.DATABASE_SCHEMA_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE diagnostic_history (
                captured_at INTEGER PRIMARY KEY,
                score INTEGER,
                ram_used_percent INTEGER,
                storage_used_percent INTEGER,
                battery_percent INTEGER,
                thermal_status INTEGER
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE diagnostic_history ADD COLUMN battery_percent INTEGER")
        }
    }

    internal fun record(snapshot: DeviceSnapshot, score: PerformanceScore?) {
        writableDatabase.execSQL(
            """
            INSERT OR REPLACE INTO diagnostic_history (
                captured_at, score, ram_used_percent, storage_used_percent, battery_percent, thermal_status
            ) VALUES (?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf(
                System.currentTimeMillis(),
                score?.value,
                snapshot.ramTotal.takeIf { it > 0 }?.let { snapshot.ramUsedPercent },
                snapshot.storageTotal.takeIf { it > 0 }?.let { snapshot.storageUsedPercent },
                snapshot.batteryAvailable.takeIf { it }?.let { snapshot.batteryPercent },
                snapshot.thermalStatus
            )
        )
        writableDatabase.execSQL(
            """
            DELETE FROM diagnostic_history WHERE captured_at NOT IN (
                SELECT captured_at FROM diagnostic_history ORDER BY captured_at DESC LIMIT ${AppConfig.HISTORY_LIMIT}
            )
            """.trimIndent()
        )
    }

    fun recent(limit: Int = 30): List<DiagnosticRecord> {
        val records = mutableListOf<DiagnosticRecord>()
        readableDatabase.rawQuery(
            "SELECT captured_at, score, ram_used_percent, storage_used_percent, battery_percent, thermal_status FROM diagnostic_history ORDER BY captured_at DESC LIMIT ?",
            arrayOf(limit.coerceIn(1, AppConfig.HISTORY_LIMIT).toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                records += DiagnosticRecord(
                    capturedAt = cursor.getLong(0),
                    score = if (cursor.isNull(1)) null else cursor.getInt(1),
                    ramUsedPercent = if (cursor.isNull(2)) null else cursor.getInt(2),
                    storageUsedPercent = if (cursor.isNull(3)) null else cursor.getInt(3),
                    batteryPercent = if (cursor.isNull(4)) null else cursor.getInt(4),
                    thermalStatus = if (cursor.isNull(5)) null else cursor.getInt(5)
                )
            }
        }
        return records
    }
}
