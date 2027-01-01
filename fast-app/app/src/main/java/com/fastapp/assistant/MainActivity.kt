package com.fastapp.assistant

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.os.PowerManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.format.Formatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.fastapp.assistant.assistant.answerDeviceQuestion
import com.fastapp.assistant.assistant.ai.AssistantMode
import com.fastapp.assistant.assistant.ai.AiActionRegistry
import com.fastapp.assistant.assistant.ai.AiRoute
import com.fastapp.assistant.assistant.ai.AiRouteConditions
import com.fastapp.assistant.assistant.ai.evaluateLocalModelReadiness
import com.fastapp.assistant.assistant.ai.selectAiRoute
import com.fastapp.assistant.assistant.memory.AiMemory
import com.fastapp.assistant.assistant.memory.AiMessage
import com.fastapp.assistant.assistant.memory.PrivateAiStore
import com.fastapp.assistant.assistant.memory.findRelevantMemories
import com.fastapp.assistant.appintelligence.hasUsageAccess
import com.fastapp.assistant.appintelligence.readRecentAppActivity
import com.fastapp.assistant.core.AppConfig
import com.fastapp.assistant.core.DeviceSnapshot
import com.fastapp.assistant.core.Feature
import com.fastapp.assistant.core.FeatureRegistry
import com.fastapp.assistant.core.readDeviceModelCapabilities
import com.fastapp.assistant.core.readDeviceSnapshot
import com.fastapp.assistant.core.thermalLabel
import com.fastapp.assistant.diagnostics.DiagnosticHistory
import com.fastapp.assistant.diagnostics.PerformanceScore
import com.fastapp.assistant.diagnostics.calculatePerformanceScore
import com.fastapp.assistant.privacy.PermissionLine
import com.fastapp.assistant.privacy.readAppPermissions
import com.fastapp.assistant.reports.writeDeviceReport
import java.text.DateFormat
import java.util.Date
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

private data class AppPalette(
    val background: Color,
    val card: Color,
    val muted: Color,
    val accent: Color,
    val positive: Color,
    val warning: Color,
    val raised: Color,
    val onBackground: Color
) {
    companion object {
        val Dark = AppPalette(
            Color(0xFF090A0C), Color(0xFF17191D), Color(0xFF9A9DA5),
            Color(0xFFFF702B), Color(0xFF77D69A), Color(0xFFFFC266),
            Color(0xFF202227), Color.White
        )
        val Light = AppPalette(
            Color(0xFFF4F6FA), Color.White, Color(0xFF667085),
            Color(0xFFCB4E12), Color(0xFF16834E), Color(0xFFB36B00),
            Color(0xFFE9EDF4), Color(0xFF17202F)
        )
    }
}

private val LocalPalette = staticCompositionLocalOf { AppPalette.Dark }
private val Ink: Color @Composable get() = LocalPalette.current.background
private val CardColor: Color @Composable get() = LocalPalette.current.card
private val Muted: Color @Composable get() = LocalPalette.current.muted
private val Orange: Color @Composable get() = LocalPalette.current.accent
private val Green: Color @Composable get() = LocalPalette.current.positive
private val Amber: Color @Composable get() = LocalPalette.current.warning
private val Raised: Color @Composable get() = LocalPalette.current.raised
private val OnAppBackground: Color @Composable get() = LocalPalette.current.onBackground
private const val TEST_ADMOB_APP_ID = "ca-app-pub-3940256099942544~3347511713"
private const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"

class MainActivity : ComponentActivity() {
    private val adsReady = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Thread {
            try {
                MobileAds.initialize(
                    this,
                    InitializationConfig.Builder(TEST_ADMOB_APP_ID).build()
                ) {
                    runOnUiThread { adsReady.value = true }
                }
            } catch (_: Exception) {
                runOnUiThread { adsReady.value = false }
            }
        }.start()
        setContent { FastApp(adsReady = adsReady.value) }
    }
}

private enum class Page(val label: String) {
    Home("Home"), Performance("Performance"), Apps("Apps"), Diagnostics("Diagnose"), Privacy("Privacy"), Assistant("Assistant"), Settings("Settings")
}

private data class LaunchableApp(
    val label: String,
    val packageName: String,
    val launchIntent: Intent
)

@Composable
private fun FastApp(adsReady: Boolean) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var started by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf(Page.Home.name) }
    val preferences = remember { context.getSharedPreferences("fast_app", Context.MODE_PRIVATE) }
    var favorites by remember { mutableStateOf(preferences.getStringSet("favorites", emptySet()).orEmpty()) }
    var activeProfile by rememberSaveable { mutableStateOf("Gaming") }
    var customProfile by rememberSaveable { mutableStateOf(false) }
    var monitoringEnabled by rememberSaveable {
        mutableStateOf(preferences.getBoolean("monitoring_enabled", true))
    }
    var darkTheme by rememberSaveable {
        mutableStateOf(preferences.getBoolean("dark_theme", true))
    }
    var professionalMode by rememberSaveable {
        mutableStateOf(preferences.getBoolean("professional_mode", false))
    }
    var snapshot by remember { mutableStateOf(readDeviceSnapshot(context)) }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) started = true
            if (event == Lifecycle.Event.ON_STOP) started = false
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(started, monitoringEnabled) {
        while (started && monitoringEnabled) {
            snapshot = readDeviceSnapshot(context)
            refresh++
            delay(AppConfig.SNAPSHOT_INTERVAL_MS)
        }
    }

    val palette = if (darkTheme) AppPalette.Dark else AppPalette.Light
    CompositionLocalProvider(LocalPalette provides palette) {
    SideEffect {
        val window = (context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = palette.background.toArgb()
            window.navigationBarColor = palette.background.toArgb()
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (darkTheme) 0 else
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }
    MaterialTheme(colorScheme = if (darkTheme) darkColorScheme(
        primary = palette.accent, secondary = palette.accent, background = palette.background, surface = palette.card,
        onPrimary = Color.White, onBackground = palette.onBackground, onSurface = palette.onBackground
    ) else lightColorScheme(
        primary = palette.accent, secondary = palette.accent, background = palette.background, surface = palette.card,
        onPrimary = Color.White, onBackground = palette.onBackground, onSurface = palette.onBackground
    )) {
        Scaffold(
            containerColor = Ink,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                Column {
                    if (page == Page.Home.name) {
                        AdBanner(adsReady)
                    }
                    NavigationBar(
                        containerColor = CardColor
                    ) {
                    listOf(Page.Home, Page.Performance, Page.Apps, Page.Privacy, Page.Settings).forEach { destination ->
                        val icon = when (destination) {
                            Page.Home -> Icons.Filled.Home
                            Page.Performance -> Icons.Filled.Settings
                            Page.Apps -> Icons.Filled.Favorite
                            Page.Diagnostics -> Icons.Filled.Search
                            Page.Assistant -> Icons.Filled.Search
                            Page.Privacy -> Icons.Filled.Favorite
                            Page.Settings -> Icons.Filled.Settings
                        }
                        NavigationBarItem(
                            selected = page == destination.name,
                            onClick = { page = destination.name },
                            icon = { androidx.compose.material3.Icon(icon, destination.label, tint = if (page == destination.name) Orange else Muted) },
                            label = { Text(destination.label, fontSize = 10.sp) }
                        )
                    }
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize()
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
                    .padding(padding)
            ) {
                Crossfade(targetState = page, label = "page-transition") { currentPage ->
                when (Page.valueOf(currentPage)) {
                    Page.Home -> HomeScreen(
                        snapshot = snapshot,
                        refresh = refresh,
                        professionalMode = professionalMode,
                        monitoringEnabled = monitoringEnabled,
                        onBrowseApps = { page = Page.Apps.name },
                        onAssistant = { page = Page.Assistant.name },
                        onDiagnostics = { page = Page.Diagnostics.name }
                    )
                    Page.Performance -> PerformanceScreen(
                        activeProfile = activeProfile,
                        customProfile = customProfile,
                        snapshot = snapshot,
                        professionalMode = professionalMode,
                        onProfile = { activeProfile = it },
                        onCustom = { customProfile = !customProfile },
                        onRefresh = { refresh++ },
                        onOpenDiagnostics = { page = Page.Diagnostics.name }
                    )
                    Page.Apps -> AppsScreen(
                        favorites = favorites,
                        onFavorite = { packageName ->
                            val changed = favorites.toMutableSet().apply {
                                if (!add(packageName)) remove(packageName)
                            }.toSet()
                            favorites = changed
                            preferences.edit().putStringSet("favorites", changed).apply()
                        }
                    )
                    Page.Diagnostics -> DiagnosticsScreen(snapshot)
                    Page.Privacy -> PrivacyScreen()
                    Page.Assistant -> AssistantScreen(snapshot)
                    Page.Settings -> SettingsScreen(
                        snapshot = snapshot,
                        darkTheme = darkTheme,
                        professionalMode = professionalMode,
                        monitoringEnabled = monitoringEnabled,
                        onThemeChange = {
                            darkTheme = it
                            preferences.edit().putBoolean("dark_theme", it).apply()
                        },
                        onModeChange = {
                            professionalMode = it
                            preferences.edit().putBoolean("professional_mode", it).apply()
                        },
                        onMonitoringChange = {
                            monitoringEnabled = it
                            preferences.edit().putBoolean("monitoring_enabled", it).apply()
                        },
                        onOpenDiagnostics = { page = Page.Diagnostics.name },
                        onEmergencyStop = {
                            monitoringEnabled = false
                            preferences.edit().putBoolean("monitoring_enabled", false).apply()
                            page = Page.Home.name
                        }
                    )
                }
                }
            }
        }
    }
}
}

@Composable
private fun AdBanner(adsReady: Boolean) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val adView = remember { AdView(context) }
    val adSize = remember(configuration.screenWidthDp) {
        AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, configuration.screenWidthDp)
    }
    LaunchedEffect(adsReady, adSize) {
        if (adsReady) {
            try {
                val request = BannerAdRequest.Builder(TEST_BANNER_AD_UNIT_ID, adSize).build()
                adView.loadAd(request, object : AdLoadCallback<BannerAd> {
                    override fun onAdLoaded(ad: BannerAd) { }
                    override fun onAdFailedToLoad(adError: LoadAdError) { }
                })
            } catch (_: Exception) { }
        }
    }
    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }
    AndroidView(
        factory = { adView },
        modifier = Modifier.fillMaxWidth().wrapContentHeight()
    )
}

@Composable
private fun HomeScreen(
    snapshot: DeviceSnapshot,
    refresh: Int,
    professionalMode: Boolean,
    monitoringEnabled: Boolean,
    onBrowseApps: () -> Unit,
    onAssistant: () -> Unit,
    onDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val recommendations = remember(snapshot, refresh) { recommendations(context, snapshot) }
    val score = remember(snapshot) { calculatePerformanceScore(snapshot) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("FAST APP", color = Orange, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(if (professionalMode) "Professional overview" else "Device overview", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.size(46.dp).clip(CircleShape).background(Raised), Alignment.Center) {
                    Text("⚡", color = Orange, fontSize = 23.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (monitoringEnabled) "Measured device status · refreshes while FAST APP is open"
                        else "Monitoring paused · readings are from the last refresh",
                        color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            "MEMORY",
                            if (snapshot.ramTotal > 0) "${snapshot.ramUsedPercent}%" else "N/A",
                            if (snapshot.ramTotal > 0) "${formatSize(context, snapshot.ramAvailable)} available" else "Reading unavailable",
                            Modifier.weight(1f),
                            snapshot.ramUsedPercent.takeIf { snapshot.ramTotal > 0 },
                            if (snapshot.ramUsedPercent >= 85) Amber else Orange
                        )
                        MetricTile(
                            "BATTERY",
                            if (snapshot.batteryAvailable) "${snapshot.batteryPercent}%" else "N/A",
                            if (!snapshot.batteryAvailable) "Reading unavailable" else if (snapshot.charging) "Charging" else "On battery",
                            Modifier.weight(1f),
                            snapshot.batteryPercent.takeIf { snapshot.batteryAvailable },
                            Green
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (snapshot.ramTotal > 0) snapshot.ramUsedPercent / 100f else 0f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = if (snapshot.ramUsedPercent >= 85) Amber else Orange,
                        trackColor = Raised
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("INTERNAL STORAGE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(
                            if (snapshot.storageTotal > 0) "${snapshot.storageUsedPercent}% used" else "Unavailable",
                            color = OnAppBackground,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (snapshot.storageTotal > 0) snapshot.storageUsedPercent / 100f else 0f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                        color = if (snapshot.storageAvailablePercent < 10) Amber else Green,
                        trackColor = Raised
                    )
                    if (snapshot.storageTotal > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${formatSize(context, snapshot.storageTotal - snapshot.storageAvailable)} used · ${formatSize(context, snapshot.storageAvailable)} free",
                            color = Muted,
                            fontSize = 10.sp
                        )
                    }
                    Spacer(Modifier.height(15.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Thermal · ${snapshot.thermalLabel}", color = thermalColor(snapshot.thermalStatus), fontSize = 12.sp)
                        Text("Storage · ${if (snapshot.storageTotal > 0) "${formatSize(context, snapshot.storageAvailable)} free" else "Unavailable"}", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardColor),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (score != null) {
                        ScoreGauge(score.value, Modifier.size(100.dp))
                        Column(Modifier.weight(1f)) {
                            Text("QUICK PERFORMANCE SCORE", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("${score.value} · ${score.grade}", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = OnAppBackground)
                            Text(score.confidence, color = Muted, fontSize = 11.sp)
                            Text("Memory, free storage and Android thermal state; equal-weight average.", color = Muted, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                        }
                    } else {
                        Column {
                            Text("Performance score unavailable", fontWeight = FontWeight.Bold)
                            Text("At least two reliable device readings are needed. ${score?.confidence.orEmpty()}",
                                color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("QUICK ACCESS", "Open a favorite app")
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onBrowseApps,
                colors = ButtonDefaults.buttonColors(containerColor = Orange),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Choose an app to launch", fontWeight = FontWeight.Bold) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(
                    onClick = onAssistant,
                    colors = ButtonDefaults.buttonColors(containerColor = Raised, contentColor = OnAppBackground),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Ask assistant", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
                Button(
                    onClick = onDiagnostics,
                    colors = ButtonDefaults.buttonColors(containerColor = Raised, contentColor = OnAppBackground),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Run diagnostics", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
            }
        }
        item { SectionTitle("SMART RECOMMENDATIONS", "Based on current device readings") }
        items(recommendations) { tip ->
            InfoCard(title = tip.first, detail = tip.second, icon = "›")
        }
        item {
            Text(
                "FAST APP monitors and advises. It does not kill apps, boost RAM or overclock your device.",
                color = Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ScoreGauge(score: Int, modifier: Modifier = Modifier) {
    val animatedProgress by animateFloatAsState(
        targetValue = score.coerceIn(0, 100) / 100f,
        label = "performance-score"
    )
    val trackColor = Raised
    val progressColor = Orange
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round)
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round)
            )
        }
        Text("$score", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = OnAppBackground)
    }
}

@Composable
private fun PercentGauge(percent: Int, color: Color, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(percent.coerceIn(0, 100) / 100f, label = "metric-gauge")
    val trackColor = CardColor
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                style = Stroke(width = size.minDimension * 0.1f, cap = StrokeCap.Round)
            )
        }
        Text("$percent%", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = OnAppBackground)
    }
}

@Composable
private fun TrendChart(title: String, subtitle: String, values: List<Int>, color: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text(title, color = Orange, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(subtitle, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
            Canvas(Modifier.fillMaxWidth().height(94.dp).padding(top = 10.dp)) {
                val minimum = (values.minOrNull() ?: 0).toFloat()
                val maximum = (values.maxOrNull() ?: 100).toFloat()
                val range = (maximum - minimum).coerceAtLeast(1f)
                val stepX = if (values.size > 1) size.width / (values.size - 1) else 0f
                val points = values.mapIndexed { index, value ->
                    androidx.compose.ui.geometry.Offset(
                        x = index * stepX,
                        y = size.height - ((value - minimum) / range * (size.height * 0.8f) + size.height * 0.1f)
                    )
                }
                points.zipWithNext().forEach { (start, end) ->
                    drawLine(color, start, end, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                }
                points.forEach { point -> drawCircle(color, radius = 4.dp.toPx(), center = point) }
            }
            Text("Based on manually saved device snapshots; not continuous monitoring.", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
    percentage: Int?,
    tint: Color
) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Raised).padding(14.dp)) {
        Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = OnAppBackground, modifier = Modifier.padding(top = 4.dp))
                Text(detail, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            percentage?.let { PercentGauge(it, tint, Modifier.size(42.dp)) }
        }
    }
}

@Composable
private fun AssistantScreen(snapshot: DeviceSnapshot) {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("fast_ai_settings", Context.MODE_PRIVATE)
    }
    val scope = rememberCoroutineScope()
    val store = remember(context) { PrivateAiStore(context) }
    var question by remember { mutableStateOf("") }
    var lastPrompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<com.fastapp.assistant.assistant.AssistantAnswer?>(null) }
    var messages by remember { mutableStateOf<List<AiMessage>>(emptyList()) }
    var conversationId by rememberSaveable { mutableStateOf<String?>(null) }
    var memories by remember { mutableStateOf<List<AiMemory>>(emptyList()) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var mode by rememberSaveable {
        mutableStateOf(preferences.getString("assistant_mode", AssistantMode.OFFLINE.name) ?: AssistantMode.OFFLINE.name)
    }
    var memoryDraft by remember { mutableStateOf("") }
    var editingMemory by remember { mutableStateOf<AiMemory?>(null) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var showSaveMemory by remember { mutableStateOf(false) }
    var confirmDeleteConversation by remember { mutableStateOf(false) }
    var showVoiceDisclosure by remember { mutableStateOf(false) }
    var speechOutputReady by remember { mutableStateOf(false) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val speechOutput = remember(context) {
        TextToSpeech(context) { status ->
            mainHandler.post { speechOutputReady = status == TextToSpeech.SUCCESS }
        }
    }
    DisposableEffect(speechOutput) {
        speechOutput.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                mainHandler.post { speakingMessageId = utteranceId }
            }

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    if (speakingMessageId == utteranceId) speakingMessageId = null
                }
            }

            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    if (speakingMessageId == utteranceId) speakingMessageId = null
                }
            }
        })
        onDispose { speechOutput.setOnUtteranceProgressListener(null) }
    }
    val speechRecognizer = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val recognized = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (recognized.isNullOrBlank()) {
                aiError = "The speech service returned no transcript. You can type your question instead."
            } else {
                question = recognized
            }
        }
    }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            try {
                speechRecognizer.launch(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "FAST APP uses the installed Android speech service.")
                )
            } catch (_: android.content.ActivityNotFoundException) {
                aiError = "No speech recognition service is available. You can type your question instead."
            }
        } else {
            aiError = "Microphone permission was not granted. Typing remains available."
        }
    }
    val selectedMode = AssistantMode.entries.firstOrNull { it.name == mode } ?: AssistantMode.OFFLINE
    val modelDevice = remember(context, snapshot) { readDeviceModelCapabilities(context) }
    val modelReadiness = remember(modelDevice) {
        evaluateLocalModelReadiness(
            manifest = null,
            artifact = null,
            device = modelDevice,
            runtime = null
        )
    }
    val route = selectAiRoute(
        selectedMode,
        AiRouteConditions(
            internetAvailable = readNetworkStatus(context).second == "Normal",
            cloudConsentGranted = preferences.getBoolean("cloud_consent", false),
            cloudProviderConfigured = false
        )
    )
    val relevantMemories = remember(lastPrompt, memories) {
        findRelevantMemories(lastPrompt, memories)
    }

    DisposableEffect(store) {
        onDispose {
            speechOutput.stop()
            speechOutput.shutdown()
            store.close()
        }
    }
    LaunchedEffect(store) {
        try {
            val existing = store.conversations()
            val selectedId = existing.firstOrNull()?.id ?: store.createConversation()
            conversationId = selectedId
            messages = store.messages(selectedId)
            memories = store.memories()
        } catch (error: Exception) {
            aiError = "Could not open private AI history: ${error.message ?: "storage unavailable"}"
        }
    }

    fun submitQuestion(prompt: String) {
        if (prompt.isBlank()) return
        question = prompt
        lastPrompt = prompt.trim()
        aiError = null
        scope.launch {
            try {
                val activeConversation = conversationId ?: store.createConversation().also {
                    conversationId = it
                }
                store.appendMessage(activeConversation, "user", prompt.trim())
                messages = store.messages(activeConversation)
                val localAnswer = answerDeviceQuestion(prompt, snapshot)
                answer = localAnswer
                val relevantMemory = findRelevantMemories(prompt, memories)
                val savedReply = buildString {
                    append(localAnswer.message)
                    localAnswer.measuredFacts.forEach { append("\nMeasured: ").append(it) }
                    localAnswer.unavailable?.let { append("\nUnavailable: ").append(it) }
                    relevantMemory.forEach { append("\nRelevant memory saved by you: ").append(it.memory.content) }
                }
                store.appendMessage(activeConversation, "assistant", savedReply)
                messages = store.messages(activeConversation)
                question = ""
            } catch (error: Exception) {
                aiError = "Could not save this conversation: ${error.message ?: "private storage unavailable"}"
            }
        }
    }

    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ScreenHeader(
                "FAST AI",
                "Private on-device assistant · responses use available Android readings."
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Assistant mode", color = OnAppBackground, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AssistantMode.OFFLINE, AssistantMode.HYBRID).forEach { option ->
                            Button(
                                onClick = {
                                    mode = option.name
                                    preferences.edit().putString("assistant_mode", option.name).apply()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedMode == option) Orange else Raised,
                                    contentColor = if (selectedMode == option) Color.White else OnAppBackground
                                ),
                                modifier = Modifier.weight(1f)
                            ) { Text(if (option == AssistantMode.OFFLINE) "Offline" else "Hybrid") }
                        }
                    }
                    val routeText = when (route) {
                        AiRoute.Local -> "On-device rules active. No conversation data leaves this device."
                        is AiRoute.LocalFallback -> "${route.reason} No data was sent."
                        is AiRoute.Cloud -> "Cloud route selected."
                        is AiRoute.Unavailable -> route.reason
                    }
                    Text(routeText, color = Muted, fontSize = 12.sp)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("EXPERIMENTAL ON-DEVICE MODEL · DISABLED", color = Orange, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                    val blockedReason = (modelReadiness as? com.fastapp.assistant.assistant.ai.LocalModelReadiness.Blocked)?.reason
                        ?: "Model is not activated."
                    Text(blockedReason, color = OnAppBackground, fontSize = 12.sp)
                    Text(
                        "Device report: Android API ${modelDevice.apiLevel}; ABI ${modelDevice.supportedAbis.joinToString().ifBlank { "unavailable" }}; ${modelDevice.logicalProcessorCount} logical processors; RAM ${Formatter.formatFileSize(context, modelDevice.availableRamBytes)} available of ${Formatter.formatFileSize(context, modelDevice.totalRamBytes)}; storage ${Formatter.formatFileSize(context, modelDevice.freeStorageBytes)} free; thermal ${modelDevice.thermalStatus?.let(::thermalLabel) ?: "unavailable"}.",
                        color = Muted,
                        fontSize = 11.sp
                    )
                    Text(
                        "No model is installed or downloadable yet. CPU acceleration and real inference performance have not been verified on this device.",
                        color = Muted,
                        fontSize = 10.sp
                    )
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Ask about your device", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, color = OnAppBackground)
                        TextButton(onClick = {
                            scope.launch {
                                try {
                                    val id = store.createConversation()
                                    conversationId = id
                                    messages = emptyList()
                                    answer = null
                                } catch (error: Exception) {
                                    aiError = "Could not start a conversation: ${error.message ?: "storage unavailable"}"
                                }
                            }
                        }) { Text("New chat") }
                    }
                    TextButton(onClick = { confirmDeleteConversation = true }) {
                        Text("Delete this conversation")
                    }
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Slow phone, battery, storage…") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp)
                    )
                    TextButton(onClick = { showVoiceDisclosure = true }) {
                        Text("🎙 Speak a question")
                    }
                    Button(
                        onClick = { submitQuestion(question) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Get an answer", fontWeight = FontWeight.Bold) }
                }
            }
        }
        item { SectionTitle("QUICK QUESTIONS", "Answered from current available device readings.") }
        items(listOf("Why is my phone slow?", "How can I free storage?", "Which app uses battery?")) { prompt ->
            ActionCard(prompt, "Ask FAST AI using current local readings.") {
                submitQuestion(prompt)
            }
        }
        if (aiError != null) {
            item { InfoCard("FAST AI issue", aiError!!, "⚠") }
        }
        if (messages.isNotEmpty()) {
            item { SectionTitle("CONVERSATION", "Encrypted locally on this device") }
            items(messages, key = { it.id }) { message ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (message.role == "user") Raised else CardColor
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            if (message.role == "user") "YOU" else "FAST AI · OFFLINE",
                            color = if (message.role == "user") Muted else Orange,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(message.text, color = OnAppBackground, fontSize = 13.sp)
                        if (message.role == "assistant") {
                            TextButton(onClick = {
                                if (speakingMessageId == message.id) {
                                    speechOutput.stop()
                                    speakingMessageId = null
                                } else if (speechOutputReady) {
                                    val result = speechOutput.speak(
                                        message.text,
                                        TextToSpeech.QUEUE_FLUSH,
                                        null,
                                        message.id
                                    )
                                    if (result == TextToSpeech.ERROR) {
                                        aiError = "Speech playback could not start on this device."
                                    } else {
                                        speakingMessageId = message.id
                                    }
                                } else {
                                    aiError = "Text-to-speech is not ready or is unavailable on this device."
                                }
                            }) { Text(if (speakingMessageId == message.id) "Stop speaking" else "Read aloud") }
                        }
                    }
                }
            }
        }
        answer?.let { result ->
            if (result.measuredFacts.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("MEASURED ON DEVICE", color = Green, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                            result.measuredFacts.forEach { fact ->
                                Text("• $fact", color = OnAppBackground, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            result.unavailable?.let { limitation ->
                item { InfoCard("Unavailable", limitation, "i") }
            }
            if (relevantMemories.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("RELEVANT MEMORY · LOCAL ONLY", color = Orange, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                            relevantMemories.forEach { match ->
                                Text(match.memory.content, color = OnAppBackground, fontSize = 12.sp)
                            }
                            Text("These are memories you chose to save. They are used only for this on-device conversation.", color = Muted, fontSize = 10.sp)
                        }
                    }
                }
            }
            val suggestedActionId = when {
                lastPrompt.contains("storage", ignoreCase = true) ||
                    lastPrompt.contains("space", ignoreCase = true) ->
                    AiActionRegistry.OPEN_STORAGE_SETTINGS
                lastPrompt.contains("battery", ignoreCase = true) ||
                    lastPrompt.contains("power", ignoreCase = true) ->
                    AiActionRegistry.OPEN_BATTERY_SETTINGS
                lastPrompt.contains("privacy", ignoreCase = true) ||
                    lastPrompt.contains("permission", ignoreCase = true) ->
                    AiActionRegistry.OPEN_PRIVACY_SETTINGS
                else -> null
            }
            if (suggestedActionId != null && AiActionRegistry.isAllowed(suggestedActionId)) {
                item {
                    ActionCard(
                        "Open related Android settings",
                        "This opens the system settings screen. FAST AI will not change settings or clear data."
                    ) {
                        pendingAction = suggestedActionId
                    }
                }
            }
            item {
                ActionCard("Save a memory", "Save only information you choose. It stays encrypted on this device.") {
                    memoryDraft = lastPrompt.ifBlank { result.message }
                    showSaveMemory = true
                }
            }
        }
        item {
            SectionTitle("PRIVATE MEMORY", "${memories.size} saved · stored locally")
        }
        if (memories.isEmpty()) {
            item { Text("Nothing saved yet. Use “Save a memory” to choose what FAST AI may remember.", color = Muted, fontSize = 12.sp) }
        } else {
            items(memories, key = { "memory-${it.id}" }) { memory ->
                Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(memory.content, color = OnAppBackground, fontSize = 13.sp)
                        Text("Saved by you · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(memory.updatedAt))}", color = Muted, fontSize = 10.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                editingMemory = memory
                                memoryDraft = memory.content
                            }) { Text("Edit") }
                            TextButton(onClick = {
                                scope.launch {
                                    try {
                                        store.deleteMemory(memory.id)
                                        memories = store.memories()
                                    } catch (error: Exception) {
                                        aiError = "Could not delete memory: ${error.message ?: "storage unavailable"}"
                                    }
                                }
                            }) { Text("Delete") }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "The offline assistant uses local rules, not a generative model. Cloud AI is not configured; speech uses the installed Android service. Android does not expose private data from other apps.",
                color = Muted, fontSize = 11.sp
            )
        }
    }
    if (showVoiceDisclosure) {
        AlertDialog(
            onDismissRequest = { showVoiceDisclosure = false },
            title = { Text("Use Android speech recognition?") },
            text = {
                Text(
                    "FAST APP will request microphone access only after you continue. Audio is handled by the speech service installed on your device; its offline behavior and data handling depend on that service. FAST APP does not record in the background. Review the transcript before sending it."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showVoiceDisclosure = false
                    microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showVoiceDisclosure = false }) { Text("Cancel") }
            }
        )
    }
    if (showSaveMemory) {
        AlertDialog(
            onDismissRequest = { showSaveMemory = false },
            title = { Text("Save private memory?") },
            text = {
                OutlinedTextField(
                    value = memoryDraft,
                    onValueChange = { memoryDraft = it },
                    label = { Text("Memory") },
                    maxLines = 4
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSaveMemory = false
                    scope.launch {
                        try {
                            store.saveMemory(memoryDraft, "user_approved_suggestion")
                            memories = store.memories()
                            memoryDraft = ""
                        } catch (error: Exception) {
                            aiError = "Could not save memory: ${error.message ?: "storage unavailable"}"
                        }
                    }
                }, enabled = memoryDraft.isNotBlank()) { Text("Save on device") }
            },
            dismissButton = { TextButton(onClick = { showSaveMemory = false }) { Text("Cancel") } }
        )
    }
    if (confirmDeleteConversation) {
        AlertDialog(
            onDismissRequest = { confirmDeleteConversation = false },
            title = { Text("Delete this conversation?") },
            text = { Text("This permanently deletes its encrypted messages from this device. Saved memories are not deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteConversation = false
                    scope.launch {
                        try {
                            conversationId?.let { store.deleteConversation(it) }
                            val newId = store.createConversation()
                            conversationId = newId
                            messages = emptyList()
                            answer = null
                            lastPrompt = ""
                        } catch (error: Exception) {
                            aiError = "Could not delete the conversation: ${error.message ?: "storage unavailable"}"
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteConversation = false }) { Text("Cancel") }
            }
        )
    }
    editingMemory?.let { memory ->
        AlertDialog(
            onDismissRequest = { editingMemory = null },
            title = { Text("Edit memory") },
            text = {
                OutlinedTextField(
                    value = memoryDraft,
                    onValueChange = { memoryDraft = it },
                    label = { Text("Memory") },
                    maxLines = 4
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    editingMemory = null
                    scope.launch {
                        try {
                            store.updateMemory(memory.id, memoryDraft)
                            memories = store.memories()
                        } catch (error: Exception) {
                            aiError = "Could not update memory: ${error.message ?: "storage unavailable"}"
                        }
                    }
                }, enabled = memoryDraft.isNotBlank()) { Text("Save changes") }
            },
            dismissButton = { TextButton(onClick = { editingMemory = null }) { Text("Cancel") } }
        )
    }
    pendingAction?.let { actionId ->
        val actionName = when (actionId) {
            AiActionRegistry.OPEN_STORAGE_SETTINGS -> "Open Android storage settings"
            AiActionRegistry.OPEN_BATTERY_SETTINGS -> "Open Android battery settings"
            else -> "Open Android privacy settings"
        }
        AlertDialog(
            onDismissRequest = { pendingAction = null },
            title = { Text("Confirm action") },
            text = { Text("$actionName? FAST AI will open Android settings. It will not change settings or clear data.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingAction = null
                    val setting = when (actionId) {
                        AiActionRegistry.OPEN_STORAGE_SETTINGS -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
                        AiActionRegistry.OPEN_BATTERY_SETTINGS -> Settings.ACTION_BATTERY_SAVER_SETTINGS
                        AiActionRegistry.OPEN_PRIVACY_SETTINGS -> Settings.ACTION_PRIVACY_SETTINGS
                        else -> {
                            aiError = "This action is not in the approved FAST AI action list."
                            return@TextButton
                        }
                    }
                    openSystemSettings(context, setting)
                }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { pendingAction = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PerformanceScreen(
    activeProfile: String,
    customProfile: Boolean,
    snapshot: DeviceSnapshot,
    professionalMode: Boolean,
    onProfile: (String) -> Unit,
    onCustom: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val score = remember(snapshot) { calculatePerformanceScore(snapshot) }
    val historyStore = remember(context, professionalMode) {
        if (professionalMode) DiagnosticHistory(context) else null
    }
    var history by remember(historyStore) { mutableStateOf(historyStore?.recent().orEmpty()) }
    DisposableEffect(historyStore) {
        onDispose { historyStore?.close() }
    }
    val notifications = remember { context.getSystemService<NotificationManager>() }
    var dndEnabled by remember { mutableStateOf(notifications?.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        dndEnabled = notifications?.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
        onRefresh()
    }
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item { ScreenHeader("Performance", "Choose a profile for your next session.") }
        item {
            if (score == null) {
                InfoCard(
                    "Score unavailable",
                    "A score needs at least two measured signals. Current data: RAM ${if (snapshot.ramTotal > 0) "available" else "unavailable"}, storage ${if (snapshot.storageTotal > 0) "available" else "unavailable"}, thermal ${if (snapshot.thermalStatus != null) "available" else "unavailable"}.",
                    "i"
                )
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(22.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ScoreGauge(score.value, Modifier.size(104.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (professionalMode) "DETAILED PERFORMANCE REPORT" else "PERFORMANCE OVERVIEW", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("${score.value}/100 · ${score.grade}", color = OnAppBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Text(score.confidence, color = Muted, fontSize = 11.sp)
                            Text("Equal-weight mean of available RAM headroom, storage headroom, and Android thermal signals.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
            }
        }
        if (professionalMode && score != null) {
            items(score.components, key = { "score-${it.name}" }) { component ->
                InfoCard("${component.name} · ${component.score}/100", component.explanation, "•")
            }
        }
        if (professionalMode) item {
            ActionCard("Save comparison point", "Store this measured snapshot locally to compare a later reading.") {
                historyStore?.record(snapshot, score)
                history = historyStore?.recent().orEmpty()
                onRefresh()
            }
        }
        if (professionalMode && history.isNotEmpty()) item {
            val latest = history.first()
            val previous = history.getOrNull(1)
            val delta = if (latest.score != null && previous?.score != null) latest.score - previous.score else null
            InfoCard(
                "Local history · ${history.size} snapshots",
                if (delta == null) "Latest saved score: ${latest.score?.let { "$it/100" } ?: "unavailable"}. Save another comparison point to measure a change."
                else "Latest score ${latest.score}/100; ${if (delta >= 0) "+" else ""}$delta points since the previous saved snapshot.",
                "↗"
            )
        }
        if (professionalMode) {
            val savedScores = history.take(10).mapNotNull { it.score }.reversed()
            val savedBattery = history.take(10).mapNotNull { it.batteryPercent }.reversed()
            if (savedScores.size >= 2) {
                item { TrendChart("PERFORMANCE HISTORY", "Saved score · 0–100", savedScores, Orange) }
            }
            if (savedBattery.size >= 2) {
                item { TrendChart("BATTERY HISTORY", "Battery level at saved snapshots · 0–100%", savedBattery, Green) }
            }
        }
        if (professionalMode) item {
            InfoCard(
                "CPU and app-level data",
                "CPU model: ${Build.HARDWARE} · ${Runtime.getRuntime().availableProcessors()} logical processors. System-wide CPU load and per-app battery, storage, and activity are restricted or device-specific and are not inferred.",
                "⌁"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                listOf("Gaming", "Heavy app").forEach { profile ->
                    ProfileChip(profile, activeProfile == profile, Modifier.weight(1f)) { onProfile(profile) }
                }
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                listOf("Focus", "Custom").forEach { profile ->
                    ProfileChip(profile, activeProfile == profile, Modifier.weight(1f)) {
                        onProfile(profile)
                        if (profile == "Custom") onCustom()
                    }
                }
            }
        }
        item {
            InfoCard(
                "Profile: $activeProfile",
                when (activeProfile) {
                    "Gaming" -> "Keep the phone cool, close work you do not need, and open your game from Apps."
                    "Heavy app" -> "Leave enough free storage and avoid switching between memory-heavy apps."
                    "Focus" -> "Optionally enable Do Not Disturb below. FAST APP never changes it without your action."
                    else -> if (customProfile) "Custom profile selected. Supported controls remain under your control." else "Select Custom again to toggle your local custom setting."
                },
                "◈"
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(18.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Do Not Disturb", fontWeight = FontWeight.SemiBold)
                        Text(if (dndEnabled) "Priority interruptions enabled" else "Optional · requires system access", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = dndEnabled, onCheckedChange = { enabled ->
                        if (notifications?.isNotificationPolicyAccessGranted != true) {
                            settingsLauncher.launch(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        } else {
                            notifications?.setInterruptionFilter(
                                if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                                else NotificationManager.INTERRUPTION_FILTER_ALL
                            )
                            dndEnabled = enabled
                        }
                    })
                }
            }
        }
        item {
            val warning = snapshot.thermalStatus != null && snapshot.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE
            InfoCard(
                if (warning) "Device is hot" else "Thermal status: ${snapshot.thermalLabel}",
                if (warning) "Pause intensive use and let the phone cool in a shaded, ventilated place." else "Android reports a thermal state, not an exact CPU temperature.",
                if (warning) "!" else "°"
            )
        }
        item {
            ActionCard("Open detailed diagnostics", "Review measured device conditions and unavailable Android data.") {
                onOpenDiagnostics()
            }
        }
        item {
            ActionCard("Vivo / system settings", "Open Android settings for vendor-specific performance controls.") {
                openSystemSettings(context, Settings.ACTION_SETTINGS)
            }
        }
    }
}

@Composable
private fun ProfileChip(name: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(48.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Orange else CardColor,
        contentColor = if (selected) Color.White else OnAppBackground
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AppsScreen(favorites: Set<String>, onFavorite: (String) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var appActivity by remember { mutableStateOf<List<com.fastapp.assistant.appintelligence.AppActivity>>(emptyList()) }
    var usageAccess by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val (discovered, access, activity) = withContext(Dispatchers.IO) {
            val visibleApps = loadLaunchableApps(context)
            val hasAccess = hasUsageAccess(context)
            Triple(
                visibleApps,
                hasAccess,
                readRecentAppActivity(context, visibleApps.map { it.packageName }.toSet())
            )
        }
        apps = discovered
        usageAccess = access
        appActivity = activity
        loaded = true
    }
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item { ScreenHeader("Your apps", "Favorite apps stay saved on this device.") }
        if (!loaded) item { Text("Loading installed apps…", color = Muted) }
        if (loaded && apps.isEmpty()) item { InfoCard("No launchable apps found", "Install an app with a launcher icon, then return here.", "·") }
        item { SectionTitle("APP INTELLIGENCE", "Launcher-visible apps · Android-supported details") }
        if (!usageAccess) {
            item {
                ActionCard(
                    "Optional app activity timeline",
                    "Grant Usage Access in Android settings to see last-24-hour foreground time and last-used timestamps. FAST APP cannot read background task internals.",
                    { openSystemSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS) }
                )
            }
        } else if (appActivity.isEmpty()) {
            item {
                InfoCard(
                    "No recent app activity available",
                    "Android returned no foreground-use records for these launcher-visible apps in the last 24 hours.",
                    "◷"
                )
            }
        } else {
            item { SectionTitle("LAST 24 HOURS", "Foreground-use aggregates reported by Android") }
            items(appActivity, key = { "activity-${it.packageName}" }) { activity ->
                val appName = apps.firstOrNull { it.packageName == activity.packageName }?.label ?: activity.packageName
                val lastUsed = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(activity.lastUsedMillis))
                InfoCard(
                    appName,
                    "Foreground ${formatDuration(activity.foregroundMillis)} · last used $lastUsed. Not a battery or background-activity measurement.",
                    "◷"
                )
            }
        }
        item {
            InfoCard(
                "Per-app battery, cache, storage and force stop",
                "Open an app's Android settings for available system information and user-controlled actions. Android does not expose a universal third-party usage breakdown.",
                "i"
            )
        }
        items(apps, key = { it.packageName }) { app ->
            AppRow(
                app = app,
                favorite = app.packageName in favorites,
                onToggleFavorite = { onFavorite(app.packageName) },
                onLaunch = {
                    try {
                        context.startActivity(app.launchIntent)
                    } catch (_: android.content.ActivityNotFoundException) {
                        android.widget.Toast.makeText(context, "This app is not available to launch.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                onShortcut = { createPinnedShortcut(context, app) }
            )
        }
    }
}

@Composable
private fun AppRow(
    app: LaunchableApp,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onLaunch: () -> Unit,
    onShortcut: () -> Unit
) {
    val context = LocalContext.current
    val icon = remember(app.packageName) { appIconBitmap(context, app.packageName) }
    Card(
        colors = CardDefaults.cardColors(containerColor = CardColor),
        shape = RoundedCornerShape(17.dp),
        modifier = Modifier.animateContentSize()
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Image(icon, app.label, Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
            else Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Raised), Alignment.Center) {
                Text(app.label.take(1).uppercase(), color = Orange, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f).clickable(onClick = onLaunch)) {
                Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                Text("Tap to launch", color = Muted, fontSize = 11.sp)
            }
            Text(if (favorite) "★" else "☆", color = if (favorite) Orange else Muted, fontSize = 24.sp,
                modifier = Modifier.clickable(onClick = onToggleFavorite).padding(horizontal = 8.dp))
            Text("＋", color = Muted, fontSize = 21.sp,
                modifier = Modifier.clickable(onClick = onShortcut).padding(horizontal = 3.dp))
            Text("⋮", color = Orange, fontSize = 24.sp,
                modifier = Modifier.clickable {
                    openAppDetails(context, app.packageName)
                }.padding(start = 7.dp, end = 2.dp))
        }
    }
}

@Composable
private fun PrivacyScreen() {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var selectedPackage by rememberSaveable { mutableStateOf("") }
    val prefs = remember { context.getSharedPreferences("fast_app_strict", Context.MODE_PRIVATE) }
    var strictPackages by remember { mutableStateOf(prefs.getStringSet("enabled", emptySet()).orEmpty()) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
        if (selectedPackage.isBlank()) selectedPackage = apps.firstOrNull()?.packageName.orEmpty()
    }
    val selected = apps.firstOrNull { it.packageName == selectedPackage }
    val permissionLines = remember(selectedPackage, apps) {
        if (selectedPackage.isBlank()) emptyList() else readAppPermissions(context, selectedPackage)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { ScreenHeader("Privacy Center", "Review app permissions and control access using Android settings.") }
        item {
            InfoCard("Android Privacy Dashboard", "See recent camera, microphone and location access recorded by Android.", "◉")
        }
        item {
            ActionCard("Open Privacy Dashboard", "View Android's system privacy access history.") {
                openSystemSettings(context, Settings.ACTION_PRIVACY_SETTINGS)
            }
        }
        item {
            ActionCard("Open Usage Access settings", "Optional: allow usage access if you later enable supported app-usage reporting.") {
                openSystemSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS)
            }
        }
        item { SectionTitle("SELECT AN APP", "FAST APP can review permissions declared by launchable apps.") }
        items(apps, key = { "privacy-${it.packageName}" }) { app ->
            val active = app.packageName == selectedPackage
            Card(
                colors = CardDefaults.cardColors(containerColor = if (active) Orange.copy(alpha = 0.14f) else CardColor),
                modifier = Modifier.fillMaxWidth().clickable { selectedPackage = app.packageName },
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, fontWeight = FontWeight.SemiBold)
                        Text(app.packageName, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(if (active) "Selected ✓" else "Review", color = if (active) Orange else Muted, fontSize = 12.sp)
                }
            }
        }
        if (selected != null) {
            item { SectionTitle("PERMISSION REVIEW", selected.label) }
            item {
                val sensitive = permissionLines.filter { it.sensitivity == "Sensitive" }
                val granted = sensitive.count { it.granted }
                Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(17.dp)) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            "$granted of ${sensitive.size} sensitive declared permissions granted",
                            color = OnAppBackground,
                            fontWeight = FontWeight.SemiBold
                        )
                        LinearProgressIndicator(
                            progress = { if (sensitive.isEmpty()) 0f else granted.toFloat() / sensitive.size },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            color = if (granted > 0) Amber else Green,
                            trackColor = Raised
                        )
                        Text("Counts only sensitive permissions shown here. This is not a safety score or evidence of current use.", color = Muted, fontSize = 10.sp)
                    }
                }
            }
            item {
                val enabled = selected.packageName in strictPackages
                Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Strict Review", fontWeight = FontWeight.Bold)
                                Text("Save this app in your privacy watch list", color = Muted, fontSize = 11.sp)
                            }
                            Switch(checked = enabled, onCheckedChange = { checked ->
                                val changed = strictPackages.toMutableSet().apply {
                                    if (checked) add(selected.packageName) else remove(selected.packageName)
                                }.toSet()
                                strictPackages = changed
                                prefs.edit().putStringSet("enabled", changed).apply()
                            })
                        }
                        Text("Important: this watch-list switch does not give FAST APP hidden or continuous access to another app. Android controls which live access events can be observed. Use the Android Privacy Dashboard for system-recorded recent access.", color = Muted, fontSize = 11.sp)
                    }
                }
            }
            if (permissionLines.isEmpty()) {
                item { InfoCard("Permission details unavailable", "Android did not provide a permission list for this app.", "i") }
            } else {
                items(permissionLines, key = { it.label }) { line ->
                    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(13.dp)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(line.label, modifier = Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${line.sensitivity} · ${if (line.granted) "Granted" else "Not granted"}",
                                    color = if (line.granted && line.sensitivity == "Sensitive") Amber else Muted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(line.explanation, color = Muted, fontSize = 11.sp)
                            if (line.granted) {
                                Text("Review whether this access is needed for the app's features. Permission status does not show current use.", color = Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
            item { ActionCard("Manage permissions", "Open Android app settings to revoke permissions.") { openAppDetails(context, selected.packageName) } }
            item { ActionCard("Battery and storage details", "Open Android app settings. Per-app readings and storage tools vary by Android version and device.") { openAppDetails(context, selected.packageName) } }
            item { ActionCard("Clear app cache", "Open Android app settings and use Clear cache if your device provides that control. FAST APP does not clear another app's data.") { openAppDetails(context, selected.packageName) } }
            item { ActionCard("Force stop through Android", "Open the system app-info screen. If offered, use its Force stop control; FAST APP cannot force-stop apps directly.") { openAppDetails(context, selected.packageName) } }
            item { ActionCard("Uninstall app", "Open Android's uninstall confirmation for this app.") { uninstallApp(context, selected.packageName) } }
        }
        item {
            Text("Accuracy: permission granted means the app has permission, not that it is currently using the resource. FAST APP cannot inspect another app's private files or block all of its network traffic on standard Android.", color = Muted, fontSize = 11.sp)
        }
    }
}

private fun openAppDetails(context: Context, packageName: String) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        openSystemSettings(context, Settings.ACTION_SETTINGS)
    }
}

private fun uninstallApp(context: Context, packageName: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        openAppDetails(context, packageName)
    }
}

private enum class DiagnosticMode { MANUAL, AUTOMATIC }

private data class DiagnosticFinding(
    val title: String,
    val detail: String,
    val level: String
)

@Composable
private fun DiagnosticsScreen(snapshot: DeviceSnapshot) {
    val context = LocalContext.current
    val historyStore = remember(context) { DiagnosticHistory(context) }
    val score = remember(snapshot) { calculatePerformanceScore(snapshot) }
    var history by remember { mutableStateOf(historyStore.recent()) }
    DisposableEffect(historyStore) {
        onDispose { historyStore.close() }
    }
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var selectedPackage by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(DiagnosticMode.MANUAL) }
    var scanned by rememberSaveable { mutableStateOf(false) }
    var scanRefresh by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
        if (selectedPackage.isBlank()) selectedPackage = apps.firstOrNull()?.packageName.orEmpty()
    }
    val selectedApp = apps.firstOrNull { it.packageName == selectedPackage }
    val findings = remember(snapshot, scanRefresh, scanned) {
        if (scanned) buildDeviceFindings(context, snapshot) else emptyList()
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader("Find App Obstacles", "Find phone-side reasons that may stop apps from running smoothly.")
        }
        item {
            val sensors = context.getSystemService<android.hardware.SensorManager>()
                ?.getSensorList(android.hardware.Sensor.TYPE_ALL)
                .orEmpty()
            InfoCard(
                "Device information",
                "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.HARDWARE} · ${Runtime.getRuntime().availableProcessors()} logical CPU cores · ${sensors.size} sensors listed",
                "▣"
            )
            InfoCard(
                "Available sensors",
                if (sensors.isEmpty()) "No sensor list was returned by Android."
                else sensors.take(8).joinToString { it.name } + if (sensors.size > 8) " · +${sensors.size - 8} more" else "",
                "⌁"
            )
        }
        item {
            InfoCard(
                "Diagnostic availability",
                "RAM, internal storage capacity/use, battery level and Android thermal status are read where supported. CPU load, storage health, per-app background activity and private app crash details are restricted or unavailable.",
                "i"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { mode = DiagnosticMode.MANUAL; scanned = false }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = if (mode == DiagnosticMode.MANUAL) Orange else CardColor, contentColor = if (mode == DiagnosticMode.MANUAL) Color.White else OnAppBackground)) {
                    Text("A · Choose app", fontSize = 12.sp)
                }
                Button(onClick = { mode = DiagnosticMode.AUTOMATIC; scanned = false }, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = if (mode == DiagnosticMode.AUTOMATIC) Orange else CardColor, contentColor = if (mode == DiagnosticMode.AUTOMATIC) Color.White else OnAppBackground)) {
                    Text("B · Scan all", fontSize = 12.sp)
                }
            }
        }
        if (mode == DiagnosticMode.MANUAL) {
            item { SectionTitle("MANUAL CHECK", "Choose the app that is slow, lagging or not opening.") }
            items(apps, key = { "diag-${it.packageName}" }) { app ->
                val selected = selectedPackage == app.packageName
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (selected) Orange.copy(alpha = 0.14f) else CardColor),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { selectedPackage = app.packageName; scanned = false }
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.SemiBold)
                            Text(app.packageName, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (selected) "Selected ✓" else "Select", color = if (selected) Orange else Muted, fontSize = 12.sp)
                    }
                }
            }
            item {
                Button(onClick = {
                    scanned = true
                    scanRefresh++
                    historyStore.record(snapshot, score)
                    history = historyStore.recent()
                }, enabled = selectedApp != null, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Color.White)) {
                    Text("Run diagnosis")
                }
            }
            if (scanned && selectedApp != null) {
                item { SectionTitle("DIAGNOSIS REPORT", "${selectedApp.label} · ${selectedApp.packageName}") }
                item { InfoCard("App launch availability", "Android lists this app as launchable. This does not prove its internal health.", "✓") }
                items(findings) { finding -> FindingCard(finding) }
                item { InfoCard("App-internal details", "Android does not expose another app's private crash logs or internal performance data to FAST APP. Ask the app to share a report or use its own support tools for deeper diagnosis.", "i") }
            }
        } else {
            item { SectionTitle("AUTOMATIC CHECK", "Scan the launchable apps visible to FAST APP and check shared phone conditions.") }
            item {
                InfoCard("Apps detected", "${apps.size} launchable apps found on this phone. The scan checks common device-side obstacles; it cannot measure each app's private internal performance.", "▦")
            }
            item {
                Button(onClick = {
                    scanned = true
                    scanRefresh++
                    historyStore.record(snapshot, score)
                    history = historyStore.recent()
                }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Orange, contentColor = Color.White)) {
                    Text("Scan all available apps")
                }
            }
            if (scanned) {
                item { SectionTitle("AUTOMATIC RESULTS", "Shared phone conditions that may affect multiple apps.") }
                items(findings) { finding -> FindingCard(finding) }
                item {
                    Text("Apps included in this scan", color = Orange, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                items(apps, key = { "auto-${it.packageName}" }) { app ->
                    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(13.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(app.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Text("Launchable", color = Green, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        if (history.isNotEmpty()) {
            item {
                SectionTitle("DIAGNOSTIC HISTORY", "Saved locally on this device · ${history.size} recent snapshots")
            }
            items(history.take(5), key = { "history-${it.capturedAt}" }) { record ->
                val captured = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(record.capturedAt))
                InfoCard(
                    captured,
                    "Score ${record.score?.let { "$it/100" } ?: "unavailable"} · RAM ${record.ramUsedPercent?.let { "$it% used" } ?: "unavailable"} · Storage ${record.storageUsedPercent?.let { "$it% used" } ?: "unavailable"} · Battery ${record.batteryPercent?.let { "$it%" } ?: "unavailable"}",
                    "◷"
                )
            }
        }
        item {
            Text("Accuracy note: Confirmed means the phone reading directly shows the condition. Possible means it may contribute to the app problem; it is not proof. FAST APP will not claim a cause it cannot measure.", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun FindingCard(finding: DiagnosticFinding) {
    val color = when (finding.level) {
        "Attention" -> Amber
        "Confirmed" -> Green
        else -> Muted
    }
    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(finding.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(finding.level, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Text(finding.detail, color = Muted, fontSize = 12.sp)
        }
    }
}

private suspend fun writeReportToUri(
    context: Context,
    uri: Uri,
    snapshot: DeviceSnapshot,
    score: PerformanceScore?
) = withContext(Dispatchers.IO) {
    val privacySummary = loadLaunchableApps(context).flatMap { app ->
        readAppPermissions(context, app.packageName)
            .filter { it.sensitivity == "Sensitive" }
            .map { permission ->
                "${app.label}: ${permission.label} — ${if (permission.granted) "granted" else "not granted"}"
            }
    }
    val output = context.contentResolver.openOutputStream(uri)
        ?: throw java.io.IOException("Could not open the selected report destination.")
    output.use {
        writeDeviceReport(
            output = it,
            deviceName = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.HARDWARE} · ${Runtime.getRuntime().availableProcessors()} logical CPU cores",
            snapshot = snapshot,
            score = score,
            findings = buildDeviceFindings(context, snapshot).map { "${it.level}: ${it.title} — ${it.detail}" },
            privacySummary = privacySummary
        )
    }
}

private fun buildDeviceFindings(context: Context, snapshot: DeviceSnapshot): List<DiagnosticFinding> {
    val results = mutableListOf<DiagnosticFinding>()
    if (snapshot.ramTotal <= 0) {
        results += DiagnosticFinding("Memory reading unavailable", "Android did not return a valid system memory reading.", "Unknown")
    } else {
        val ramLow = snapshot.ramAvailable < 400L * 1024 * 1024 || snapshot.ramUsedPercent >= 90
        results += if (ramLow) DiagnosticFinding(
            "Low available memory", "${formatSize(context, snapshot.ramAvailable)} RAM is available (${snapshot.ramUsedPercent}% in use). This can contribute to reloads or slow switching between apps.", "Attention"
        ) else DiagnosticFinding(
            "Memory pressure", "${formatSize(context, snapshot.ramAvailable)} RAM is currently available. No strong low-memory warning was detected at this scan.", "Normal"
        )
    }
    if (snapshot.storageTotal <= 0) {
        results += DiagnosticFinding("Storage reading unavailable", "Android did not return valid internal storage capacity data.", "Unknown")
    } else {
        val storageLow = snapshot.storageAvailable.toDouble() / snapshot.storageTotal < 0.10
        results += if (storageLow) DiagnosticFinding(
            "Low internal storage", "Only ${formatSize(context, snapshot.storageAvailable)} is free. Low storage can interfere with downloads, updates and app data.", "Attention"
        ) else DiagnosticFinding(
            "Internal storage", "${formatSize(context, snapshot.storageAvailable)} is free. No critical low-storage threshold was detected.", "Normal"
        )
    }
    val thermal = snapshot.thermalStatus
    results += when {
        thermal == null -> DiagnosticFinding("Thermal status unavailable", "This Android version or device does not report thermal status to FAST APP.", "Unknown")
        thermal >= PowerManager.THERMAL_STATUS_SEVERE -> DiagnosticFinding(
            "Device thermal throttling risk", "Android reports thermal status ${snapshot.thermalLabel}. The phone may reduce CPU speed to cool down, affecting performance.", "Attention"
        )
        else -> DiagnosticFinding(
            "Thermal status", "${snapshot.thermalLabel}. No severe thermal status is currently reported by Android.", "Normal"
        )
    }
    results += when {
        !snapshot.batteryAvailable -> DiagnosticFinding("Battery reading unavailable", "Android did not return battery status.", "Unknown")
        !snapshot.charging && snapshot.batteryPercent <= 15 -> DiagnosticFinding(
            "Very low battery", "Battery is ${snapshot.batteryPercent}%. Power saving or low-power behavior may reduce performance on some devices.", "Attention"
        )
        else -> DiagnosticFinding(
            "Battery level", "Battery is ${snapshot.batteryPercent}%${if (snapshot.charging) " and charging" else ""}. This reading alone does not prove a performance restriction.", "Normal"
        )
    }
    val network = readNetworkStatus(context)
    results += DiagnosticFinding("Network connectivity", network.first, network.second)
    return results
}

private fun readNetworkStatus(context: Context): Pair<String, String> {
    val manager = context.getSystemService<ConnectivityManager>()
        ?: return "Network status service is unavailable." to "Unknown"
    val network = manager.activeNetwork ?: return "No active network is connected. Internet-based apps may fail to load." to "Attention"
    val capabilities = manager.getNetworkCapabilities(network)
        ?: return "Android could not provide network capability details." to "Unknown"
    val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    val validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    return when {
        !hasInternet -> "Connected network does not report Internet capability." to "Attention"
        !validated -> "A network is connected, but Android has not confirmed working Internet access. Captive portal, DNS or provider issues may be involved." to "Attention"
        else -> "Android reports a validated Internet connection. This does not measure speed, latency or packet loss." to "Normal"
    }
}

@Composable
private fun SettingsScreen(
    snapshot: DeviceSnapshot,
    darkTheme: Boolean,
    professionalMode: Boolean,
    monitoringEnabled: Boolean,
    onThemeChange: (Boolean) -> Unit,
    onModeChange: (Boolean) -> Unit,
    onMonitoringChange: (Boolean) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onEmergencyStop: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val score = remember(snapshot) { calculatePerformanceScore(snapshot) }
    var confirmEmergencyStop by remember { mutableStateOf(false) }
    val reportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            try {
                writeReportToUri(context, uri, snapshot, score)
                android.widget.Toast.makeText(context, "PDF report saved.", android.widget.Toast.LENGTH_SHORT).show()
            } catch (error: Exception) {
                android.util.Log.e("FastApp", "Could not write PDF report", error)
                android.widget.Toast.makeText(context, "Could not save the PDF report. Choose another location and try again.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item { ScreenHeader("Settings", "Device details and system shortcuts.") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(17.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Appearance", fontWeight = FontWeight.SemiBold)
                        Text(if (darkTheme) "Dark theme" else "Light theme", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = darkTheme, onCheckedChange = onThemeChange)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(17.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Professional mode", fontWeight = FontWeight.SemiBold)
                        Text(if (professionalMode) "Detailed reports and technical readings" else "Personal · clear summaries and recommendations", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = professionalMode, onCheckedChange = onModeChange)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(17.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Live device monitoring", fontWeight = FontWeight.SemiBold)
                        Text(if (monitoringEnabled) "Refreshes only while FAST APP is open" else "Paused · no background service is running", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = monitoringEnabled, onCheckedChange = onMonitoringChange)
                }
            }
        }
        item {
            ActionCard("Emergency Stop", "Pause FAST APP refreshes and return to the dashboard. No app-control or background service runs.") {
                confirmEmergencyStop = true
            }
        }
        if (AppConfig.isFeatureEnabled(context, Feature.PDF_REPORTS)) item {
            ActionCard("Generate PDF report", "Create a shareable report from measured readings on this device.") {
                reportLauncher.launch("FAST-APP-report.pdf")
            }
        }
        if (professionalMode) {
            item {
                ActionCard("Detailed diagnostics", "View device-level checks and their measurement limits.") {
                    onOpenDiagnostics()
                }
            }
        }
        item {
            InfoCard(
                "Battery",
                if (!snapshot.batteryAvailable) "Battery reading unavailable"
                else "${snapshot.batteryPercent}% · ${if (snapshot.charging) "Charging" else "Not charging"}${snapshot.batteryHealth?.let { " · health $it" } ?: ""}${snapshot.batteryTemperatureC?.let { " · ${String.format(Locale.getDefault(), "%.1f", it)}°C battery" } ?: ""}",
                "▰"
            )
        }
        item {
            InfoCard("Internal storage", "${formatSize(context, snapshot.storageTotal - snapshot.storageAvailable)} used of ${formatSize(context, snapshot.storageTotal)} · ${snapshot.storageUsedPercent}%", "▤")
        }
        item {
            InfoCard("Memory", "${formatSize(context, snapshot.ramAvailable)} available of ${formatSize(context, snapshot.ramTotal)} · ${snapshot.ramUsedPercent}% in use", "▦")
        }
        item {
            Text("Settings shortcuts", color = Orange, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
        }
        item { ActionCard("Battery settings", "Review Android battery usage and saver options.") { openSystemSettings(context, Settings.ACTION_BATTERY_SAVER_SETTINGS) } }
        item { ActionCard("Storage settings", "Manage storage using Android system tools.") { openSystemSettings(context, Settings.ACTION_INTERNAL_STORAGE_SETTINGS) } }
        item { ActionCard("Display settings", "Adjust display brightness and refresh settings.") { openSystemSettings(context, Settings.ACTION_DISPLAY_SETTINGS) } }
        item { ActionCard("App notification access", "Configure notification interruption access for optional DND control.") { openSystemSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) } }
        item { ActionCard("Mobile data usage", "Review Android's mobile and Wi-Fi data usage controls.") { openSystemSettings(context, Settings.ACTION_DATA_USAGE_SETTINGS) } }
        item { ActionCard("Android Privacy Dashboard", "Review recent system-recorded camera, microphone and location access.") { openSystemSettings(context, Settings.ACTION_PRIVACY_SETTINGS) } }
        item {
            InfoCard("Advertising setup", "FAST APP is planned to stay free and use clearly labelled ads. This build uses Google demo test ads only; they do not earn revenue. Before publishing, add your own AdMob App ID and ad unit IDs, consent setup and required privacy disclosures.", "AD")
        }
        item {
            InfoCard(
                "FAST APP ${AppConfig.VERSION_NAME}",
                "${FeatureRegistry.features.size} registered feature areas · internal API ${FeatureRegistry.API_VERSION}",
                "✦"
            )
        }
        item {
            Text(
                "Core phone readings and privacy review stay on this device. FAST APP does not claim to inspect other apps' private data or force-stop them silently.",
                color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp)
            )
        }
    }
    if (confirmEmergencyStop) {
        AlertDialog(
            onDismissRequest = { confirmEmergencyStop = false },
            title = { Text("Pause FAST APP monitoring?") },
            text = { Text("This stops automatic device refreshes. FAST APP has no always-on scan or background monitoring service. You can resume monitoring here at any time.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmergencyStop = false
                    onEmergencyStop()
                }) { Text("Pause monitoring") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmergencyStop = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column(Modifier.padding(bottom = 6.dp)) {
        Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, color = Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        Text(subtitle, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun InfoCard(title: String, detail: String, icon: String) {
    Card(colors = CardDefaults.cardColors(containerColor = CardColor), shape = RoundedCornerShape(17.dp)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Raised), Alignment.Center) {
                Text(icon, color = Orange, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(detail, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

@Composable
private fun ActionCard(title: String, detail: String, action: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardColor),
        shape = RoundedCornerShape(17.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = action)
    ) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
            Text("›", color = Orange, fontSize = 24.sp)
        }
    }
}

private fun recommendations(context: Context, snapshot: DeviceSnapshot): List<Pair<String, String>> {
    val advice = mutableListOf<Pair<String, String>>()
    if (snapshot.ramTotal <= 0) {
        advice += "Memory data unavailable" to "Android did not return a system memory reading for this snapshot."
    } else if (snapshot.ramUsedPercent >= 85 || snapshot.ramAvailable < 400L * 1024 * 1024) {
        advice += "Memory pressure is high" to "Close apps you are not using. Android manages app memory; FAST APP will not kill apps."
    } else {
        advice += "Memory looks comfortable" to "Available RAM is ${formatSize(context, snapshot.ramAvailable)}. Keep only the apps you need open."
    }
    if (snapshot.thermalStatus != null && snapshot.thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) {
        advice += "Reduce workload now" to "Thermal status is severe. Pause intensive apps and let the device cool."
    } else {
        advice += "Keep sessions comfortable" to "Use a ventilated surface and avoid direct sunlight during long gaming sessions."
    }
    if (snapshot.storageTotal > 0 && snapshot.storageAvailable.toDouble() / snapshot.storageTotal < 0.1) {
        advice += "Storage is running low" to "Review large files in Android Storage settings; low free storage can affect app updates."
    }
    if (snapshot.batteryAvailable && !snapshot.charging && snapshot.batteryPercent <= 20) {
        advice += "Battery is low" to "Reduce screen brightness or enable Android Battery Saver."
    }
    return advice
}

private fun formatSize(context: Context, bytes: Long): String = Formatter.formatFileSize(context, bytes)

private fun formatDuration(milliseconds: Long): String {
    val minutes = (milliseconds / 60_000).coerceAtLeast(0)
    val hours = minutes / 60
    val remainder = minutes % 60
    return when {
        hours > 0 -> "${hours}h ${remainder}m"
        minutes > 0 -> "${minutes}m"
        else -> "<1m"
    }
}

@Composable
private fun thermalColor(status: Int?): Color =
    if (status != null && status >= PowerManager.THERMAL_STATUS_SEVERE) Amber else Green

private fun openSystemSettings(context: Context, action: String) {
    try {
        context.startActivity(Intent(action))
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, "This settings screen is not available on this device.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun loadLaunchableApps(context: Context): List<LaunchableApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent, 0)
        .mapNotNull { info ->
            val launchIntent = context.packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)
                ?: return@mapNotNull null
            LaunchableApp(
                label = info.loadLabel(context.packageManager).toString(),
                packageName = info.activityInfo.packageName,
                launchIntent = launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

private fun appIconBitmap(context: Context, packageName: String): ImageBitmap? = try {
    val drawable = context.packageManager.getApplicationIcon(packageName)
    val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    bitmap.asImageBitmap()
} catch (_: Exception) {
    null
}

private fun createPinnedShortcut(context: Context, app: LaunchableApp) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
        android.widget.Toast.makeText(context, "Pinned shortcuts require Android 8 or later.", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    val manager = context.getSystemService<android.content.pm.ShortcutManager>()
    if (manager?.isRequestPinShortcutSupported != true) {
        android.widget.Toast.makeText(context, "This launcher does not support pinned shortcuts.", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    val shortcut = ShortcutInfo.Builder(context, "app-${app.packageName}")
        .setShortLabel(app.label.take(10))
        .setLongLabel(app.label)
        .setIntent(app.launchIntent)
        .setIcon(android.graphics.drawable.Icon.createWithResource(context, R.drawable.ic_launcher))
        .build()
    manager.requestPinShortcut(shortcut, null)
}
