package com.liquidglass.camera.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.core.capability.CameraFacing
import com.liquidglass.camera.core.capability.CameraLensCapability
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.AlgorithmDecision
import com.liquidglass.camera.core.policy.ExecutionTarget
import com.liquidglass.camera.core.policy.ProcessingPlan
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.ui.theme.GlassPalette
import java.util.Locale

@Composable
fun CapabilityDashboardScreen(
    report: DeviceCapabilityReport,
    plan: ProcessingPlan,
    preferences: UserProcessingPreferences,
    onCloudToggle: (Boolean) -> Unit,
    onWifiOnlyToggle: (Boolean) -> Unit,
    onQualityChange: (QualityPreference) -> Unit,
    onRefresh: () -> Unit,
    onCopyReport: () -> Unit
) {
    var copiedMessage by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            GlassPalette.DeepNightTop,
                            Color(0xFF0E223D),
                            GlassPalette.DeepNightBottom
                        )
                    )
                )
                .safeDrawingPadding()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    HeaderSection()
                }

                item {
                    DeviceTierCard(report = report, plan = plan)
                }

                item {
                    UserControlCard(
                        preferences = preferences,
                        plan = plan,
                        onCloudToggle = onCloudToggle,
                        onWifiOnlyToggle = onWifiOnlyToggle,
                        onQualityChange = onQualityChange
                    )
                }

                item {
                    SectionTitle(
                        title = "خطة معالجة الصور الذكية",
                        subtitle = "كيف سيشغّل التطبيق كل خوارزمية بناءً على قدرات جهازك واختيارك"
                    )
                }

                items(plan.decisions, key = { it.algorithm.name }) { decision ->
                    DecisionCard(decision = decision)
                }

                item {
                    SectionTitle(
                        title = "الكاميرات المكتشفة (${report.cameras.size})",
                        subtitle = "فحص فعلي لكل عدسة عبر Camera2 API"
                    )
                }

                if (report.probeError != null) {
                    item {
                        GlassCard {
                            Text(
                                text = "تعذر قراءة بيانات الكاميرا: ${report.probeError}",
                                color = GlassPalette.AccentAmber,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else if (report.cameras.isEmpty()) {
                    item {
                        GlassCard {
                            Text(
                                text = "لم يتم العثور على عدسات كاميرا على هذا الجهاز.",
                                color = GlassPalette.TextSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    items(report.cameras, key = { it.cameraId }) { lens ->
                        CameraLensCard(lens = lens)
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                onCopyReport()
                                copiedMessage = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassPalette.AccentCyan,
                                contentColor = Color(0xFF04222D)
                            )
                        ) {
                            Text(
                                text = if (copiedMessage) "تم نسخ التقرير ✓" else "نسخ تقرير الجهاز",
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Button(
                            onClick = {
                                copiedMessage = false
                                onRefresh()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlassPalette.GlassSurface,
                                contentColor = GlassPalette.TextPrimary
                            ),
                            border = BorderStroke(1.dp, GlassPalette.GlassBorder)
                        ) {
                            Text(text = "إعادة الفحص")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderSection() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Liquid Glass Camera",
            color = GlassPalette.AccentCyan,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "فاحص إمكانيات الموبايل ومحرّك قرار المعالجة التكيفية (المرحلة 2)",
            color = GlassPalette.TextSecondary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun DeviceTierCard(
    report: DeviceCapabilityReport,
    plan: ProcessingPlan
) {
    val p = report.processor
    val tierColor = when (plan.tier) {
        DeviceTier.FLAGSHIP -> GlassPalette.AccentEmerald
        DeviceTier.UPPER_MID -> GlassPalette.AccentCyan
        DeviceTier.MID_RANGE -> GlassPalette.AccentBlue
        DeviceTier.ECONOMY -> GlassPalette.AccentAmber
    }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${p.brand.replaceFirstChar { it.titlecase(Locale.ROOT) }} ${p.model}",
                    color = GlassPalette.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Android ${p.androidVersion} • ${p.socModel}",
                    color = GlassPalette.TextSecondary,
                    fontSize = 12.sp
                )
            }
            StatusChip(text = plan.tier.labelAr, color = tierColor)
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = plan.tier.summaryAr,
            color = GlassPalette.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "تقييم القدرة الكلي",
                color = GlassPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${plan.totalScore} / 100",
                color = tierColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { plan.totalScore / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(8.dp)),
            color = tierColor,
            trackColor = Color(0x33FFFFFF)
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = Color(0x22FFFFFF))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            MetricMini("الرام", String.format(Locale.US, "%.1f GB", p.totalRamGb))
            MetricMini("الأنوية", "${p.cpuCores}")
            MetricMini("الكاميرا", report.bestCameraHardwareLevel.name)
            MetricMini(
                "Vulkan",
                when {
                    p.hasVulkan11 -> "1.1+"
                    p.vulkanHardwareLevel >= 0 -> "L${p.vulkanHardwareLevel}"
                    else -> "لا"
                }
            )
        }
    }
}

@Composable
private fun UserControlCard(
    preferences: UserProcessingPreferences,
    plan: ProcessingPlan,
    onCloudToggle: (Boolean) -> Unit,
    onWifiOnlyToggle: (Boolean) -> Unit,
    onQualityChange: (QualityPreference) -> Unit
) {
    GlassCard {
        Text(
            text = "إعدادات المعالجة والخصوصية",
            color = GlassPalette.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "السماح بالمعالجة السحابية (اختياري)",
                    color = GlassPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "لن تُرفع أي صورة عبر الإنترنت إلا عند تفعيل هذا الخيار.",
                    color = GlassPalette.TextMuted,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = preferences.cloudProcessingEnabled,
                onCheckedChange = onCloudToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF04222D),
                    checkedTrackColor = GlassPalette.AccentCyan
                )
            )
        }

        if (preferences.cloudProcessingEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "استخدام Wi-Fi فقط للمعالجة السحابية",
                        color = GlassPalette.TextPrimary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "لحماية باقة بيانات الموبايل.",
                        color = GlassPalette.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = preferences.wifiOnlyForCloud,
                    onCheckedChange = onWifiOnlyToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF04222D),
                        checkedTrackColor = GlassPalette.AccentBlue
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = plan.cloudStatusSummaryAr,
            color = if (plan.cloudAllowedNow) GlassPalette.AccentEmerald else GlassPalette.AccentAmber,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "تفضيل الأداء والجودة",
            color = GlassPalette.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QualityPreference.entries.forEach { option ->
                val selected = preferences.qualityPreference == option
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onQualityChange(option) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) GlassPalette.AccentCyan else Color(0x18FFFFFF),
                    border = BorderStroke(
                        1.dp,
                        if (selected) GlassPalette.AccentCyan else GlassPalette.GlassBorder
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.labelAr,
                            color = if (selected) Color(0xFF04222D) else GlassPalette.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DecisionCard(decision: AlgorithmDecision) {
    val badgeColor = when (decision.target) {
        ExecutionTarget.ON_DEVICE_GPU, ExecutionTarget.ON_DEVICE_CPU -> GlassPalette.AccentEmerald
        ExecutionTarget.CLOUD_OPTIONAL -> GlassPalette.AccentCyan
        ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK -> GlassPalette.AccentBlue
        ExecutionTarget.WAITING_FOR_WIFI, ExecutionTarget.WAITING_FOR_NETWORK -> GlassPalette.AccentAmber
        ExecutionTarget.UNSUPPORTED -> GlassPalette.AccentRose
    }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = decision.algorithm.titleAr,
                color = GlassPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StatusChip(text = decision.target.badgeAr, color = badgeColor)
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = decision.reasonAr,
            color = GlassPalette.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun CameraLensCard(lens: CameraLensCapability) {
    val facingLabel = when (lens.facing) {
        CameraFacing.BACK -> "خلفية"
        CameraFacing.FRONT -> "أمامية"
        CameraFacing.EXTERNAL -> "خارجية"
        CameraFacing.UNKNOWN -> "غير معروفة"
    }
    val mpText = if (lens.maxMegapixels > 0.0) {
        String.format(Locale.US, "%.1f MP", lens.maxMegapixels)
    } else {
        "—"
    }
    val flags = buildList {
        if (lens.supportsRaw) add("RAW")
        if (lens.supportsManualSensor) add("تحكم يدوي")
        if (lens.supportsBurstCapture) add("Burst")
        if (lens.hasOis) add("OIS")
        if (lens.supportsYuvReprocessing) add("YUV Reproc")
        if (lens.isLogicalMultiCamera) add("Logical Multi")
    }.ifEmpty { listOf("أساسية") }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "عدسة ID ${lens.cameraId} • $facingLabel",
                color = GlassPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            StatusChip(
                text = lens.hardwareLevel.name,
                color = if (lens.hardwareLevel.rank >= 3) GlassPalette.AccentEmerald else GlassPalette.AccentAmber
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "الدقة القصوى: $mpText • فتحة العدسة: ${
                lens.apertures.firstOrNull()?.let { String.format(Locale.US, "f/%.2f", it) } ?: "—"
            }",
            color = GlassPalette.TextSecondary,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = flags.joinToString("  •  "),
            color = GlassPalette.AccentCyan,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(top = 4.dp)) {
        Text(
            text = title,
            color = GlassPalette.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            color = GlassPalette.TextMuted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = GlassPalette.GlassCard,
        border = BorderStroke(1.dp, GlassPalette.GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            content = content
        )
    }
}

@Composable
private fun StatusChip(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = GlassPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = GlassPalette.TextMuted, fontSize = 11.sp)
    }
}
