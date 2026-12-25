package com.liquidglass.camera

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.liquidglass.camera.core.capability.DeviceCapabilityProfiler
import com.liquidglass.camera.core.policy.AdaptiveProcessingEngine
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.core.preferences.ProcessingPreferencesStore
import com.liquidglass.camera.ui.CapabilityDashboardScreen
import com.liquidglass.camera.ui.theme.LiquidGlassTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val profiler = DeviceCapabilityProfiler(applicationContext)
        val engine = AdaptiveProcessingEngine()
        val preferencesStore = ProcessingPreferencesStore(applicationContext)

        setContent {
            LiquidGlassTheme {
                val scope = rememberCoroutineScope()
                val preferences by preferencesStore.preferencesFlow.collectAsState(
                    initial = UserProcessingPreferences()
                )
                var report by remember { mutableStateOf(profiler.collectReport()) }
                val plan = remember(report, preferences) {
                    engine.buildPlan(report = report, preferences = preferences)
                }

                CapabilityDashboardScreen(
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
                    onRefresh = {
                        report = profiler.collectReport()
                    },
                    onCopyReport = {
                        val text = engine.formatShareableReport(report, plan, preferences)
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Liquid Glass Report", text))
                    }
                )
            }
        }
    }
}
