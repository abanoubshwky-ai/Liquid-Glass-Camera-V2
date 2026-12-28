package com.liquidglass.camera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.liquidglass.camera.core.capability.DeviceCapabilityProfiler
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.policy.AdaptiveProcessingEngine
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.core.preferences.ProcessingPreferencesStore
import com.liquidglass.camera.ui.CapabilityDashboardScreen
import com.liquidglass.camera.ui.ScanStepId
import com.liquidglass.camera.ui.ScanStepState
import com.liquidglass.camera.ui.i18n.AppLanguage
import com.liquidglass.camera.ui.theme.LiquidGlassTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val profiler = DeviceCapabilityProfiler(applicationContext)
        val engine = AdaptiveProcessingEngine()
        val preferencesStore = ProcessingPreferencesStore(applicationContext)

        setContent {
            LiquidGlassTheme {
                val scope = rememberCoroutineScope()
                val preferences by preferencesStore.preferencesFlow.collectAsState(
                    initial = UserProcessingPreferences()
                )
                val language by preferencesStore.languageFlow.collectAsState(
                    initial = AppLanguage.ARABIC
                )

                var scanRunId by remember { mutableIntStateOf(0) }
                var report by remember { mutableStateOf<DeviceCapabilityReport?>(null) }
                var scanStates by remember {
                    mutableStateOf(ScanStepId.entries.associateWith { ScanStepState.PENDING })
                }
                var isScanComplete by remember { mutableStateOf(false) }

                LaunchedEffect(scanRunId) {
                    isScanComplete = false
                    report = null
                    val freshStates = ScanStepId.entries.associateWith { ScanStepState.PENDING }.toMutableMap()
                    scanStates = freshStates.toMap()

                    var collected: DeviceCapabilityReport? = null
                    val probeJob = launch {
                        collected = withContext(Dispatchers.Default) {
                            profiler.collectReport()
                        }
                    }

                    for (step in ScanStepId.entries) {
                        freshStates[step] = ScanStepState.SCANNING
                        scanStates = freshStates.toMap()
                        delay(480L)

                        if (step == ScanStepId.CAMERAS) {
                            probeJob.join()
                        }

                        val currentReport = collected
                        val stepState = when {
                            step == ScanStepId.CAMERAS &&
                                (currentReport?.probeError != null || currentReport?.cameras.isNullOrEmpty()) ->
                                ScanStepState.WARNING
                            else -> ScanStepState.DONE
                        }
                        freshStates[step] = stepState
                        scanStates = freshStates.toMap()
                        delay(180L)
                    }

                    probeJob.join()
                    report = collected
                    delay(220L)
                    isScanComplete = true
                }

                val plan = remember(report, preferences) {
                    report?.let { engine.buildPlan(report = it, preferences = preferences) }
                }

                CapabilityDashboardScreen(
                    language = language,
                    onLanguageChange = { newLanguage ->
                        scope.launch { preferencesStore.setLanguage(newLanguage) }
                    },
                    scanStates = scanStates,
                    isScanComplete = isScanComplete,
                    report = report,
                    plan = plan,
                    preferences = preferences,
                    onCloudToggle = { enabled ->
                        scope.launch { preferencesStore.setCloudProcessingEnabled(enabled) }
                    },
                    onWifiOnlyToggle = { wifiOnly ->
                        scope.launch { preferencesStore.setWifiOnlyForCloud(wifiOnly) }
                    },
                    onQualityChange = { quality ->
                        scope.launch { preferencesStore.setQualityPreference(quality) }
                    },
                    onRescan = {
                        scanRunId += 1
                    },
                    onCopyReport = {
                        val currentReport = report
                        val currentPlan = plan
                        if (currentReport != null && currentPlan != null) {
                            val text = engine.formatShareableReport(currentReport, currentPlan, preferences)
                            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Liquid Glass Report", text))
                        }
                    }
                )
            }
        }
    }
}
