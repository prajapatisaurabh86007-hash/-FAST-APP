package com.fastapp.assistant.reports

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.fastapp.assistant.core.DeviceSnapshot
import com.fastapp.assistant.diagnostics.PerformanceScore
import java.io.OutputStream
import java.text.DateFormat
import java.util.Date

internal fun writeDeviceReport(
    output: OutputStream,
    deviceName: String,
    snapshot: DeviceSnapshot,
    score: PerformanceScore?,
    findings: List<String>,
    privacySummary: List<String>
) {
    val document = PdfDocument()
    val pageWidth = 612
    val pageHeight = 792
    val regular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(40, 45, 54)
        textSize = 11f
    }
    val heading = Paint(regular).apply {
        color = android.graphics.Color.rgb(24, 35, 54)
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subheading = Paint(regular).apply {
        color = android.graphics.Color.rgb(244, 105, 50)
        textSize = 13f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    var pageNumber = 0
    var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, ++pageNumber).create())
    var canvas = page.canvas
    var y = 52f

    fun nextPage() {
        document.finishPage(page)
        page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, ++pageNumber).create())
        canvas = page.canvas
        y = 52f
        canvas.drawText("FAST APP · Device report", 42f, y, subheading)
        y += 28f
    }

    fun line(text: String, paint: Paint = regular, gap: Float = 18f) {
        val maxChars = if (paint.textSize > 18f) 48 else 88
        text.chunked(maxChars).forEach { segment ->
            if (y > pageHeight - 48) nextPage()
            canvas.drawText(segment, 42f, y, paint)
            y += gap
        }
    }

    try {
        canvas.drawColor(android.graphics.Color.WHITE)
        line("FAST APP", heading, 30f)
        line("Device health & performance report", subheading, 24f)
        line("Generated ${DateFormat.getDateTimeInstance().format(Date())}")
        line("Device: $deviceName")
        y += 8f
        line("PERFORMANCE SCORE", subheading)
        line(score?.let { "${it.value}/100 · ${it.grade} · ${it.confidence}" } ?: "Unavailable · fewer than two reliable signals")
        score?.components?.forEach { component ->
            line("${component.name}: ${component.score}/100 — ${component.explanation}")
        }
        y += 8f
        line("DEVICE READINGS", subheading)
        line("RAM: ${if (snapshot.ramTotal > 0) "${snapshot.ramUsedPercent}% used; ${snapshot.ramAvailableReadable} available of ${snapshot.ramTotalReadable}" else "Unavailable"}")
        line("Storage: ${if (snapshot.storageTotal > 0) "${snapshot.storageUsedPercent}% used; ${snapshot.storageAvailableReadable} free of ${snapshot.storageTotalReadable}" else "Unavailable"}")
        line("Battery: ${if (snapshot.batteryAvailable) "${snapshot.batteryPercent}% · ${if (snapshot.charging) "charging" else "not charging"}" else "Unavailable"}")
        line("Battery health: ${snapshot.batteryHealth ?: "Unavailable"}")
        line("Battery temperature: ${snapshot.batteryTemperatureC?.let { "%.1f °C".format(it) } ?: "Unavailable"}")
        line("Thermal status: ${snapshot.thermalLabel}")
        y += 8f
        line("DIAGNOSTIC NOTES", subheading)
        if (findings.isEmpty()) line("No diagnostic findings were saved with this report.")
        findings.forEach { line(it) }
        y += 8f
        line("PRIVACY REVIEW", subheading)
        if (privacySummary.isEmpty()) {
            line("No launchable-app permission results were available for this report.")
        } else {
            privacySummary.forEach { line(it) }
        }
        y += 8f
        line("LIMITATIONS", subheading)
        line("Readings are measured from public Android APIs at report time. FAST APP cannot read other apps' private crash data, universal per-app battery use, storage health, or live permission-use events.")
        line("Recommendations are informational and do not replace device manufacturer support.")
        document.finishPage(page)
        document.writeTo(output)
    } finally {
        document.close()
    }
}
