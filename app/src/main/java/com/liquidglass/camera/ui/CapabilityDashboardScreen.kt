package com.liquidglass.camera.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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

enum class ScanStepId(
    val titleAr: String,
    val scanningSubtitleAr: String,
    val benefitTitleAr: String,
    val benefitDescriptionAr: String
) {
    PROCESSOR_RAM(
        titleAr = "المعالج والذاكرة",
        scanningSubtitleAr = "بنفحص سرعة المعالج وحجم الرام...",
        benefitTitleAr = "فايدة العنصر ده إيه؟",
        benefitDescriptionAr = "بيحدد قدرة موبايلك على معالجة الصور محلياً بسرعة ومن غير ما يهنّج أو يسخن."
    ),
    CAMERAS(
        titleAr = "الكاميرا والعدسات",
        scanningSubtitleAr = "بنفحص العدسات المتاحة عبر Camera2...",
        benefitTitleAr = "فايدة العنصر ده إيه؟",
        benefitDescriptionAr = "بيوضح قد إيه النظام بيسمح للتطبيق يتحكم في الحساس (زي RAW والتحكم اليدوي والتثبيت البصري OIS)."
    ),
    GPU_GRAPHICS(
        titleAr = "معالج الرسوميات (Vulkan)",
        scanningSubtitleAr = "بنفحص دعم تسريع معالجة الصور...",
        benefitTitleAr = "فايدة العنصر ده إيه؟",
        benefitDescriptionAr = "الاعتماد على كارت الرسوميات بيخلّي تقليل التشويش وتحسين الوضوح والألوان أسرع بكتير ويوفّر في البطارية."
    ),
    NETWORK_PRIVACY(
        titleAr = "الاتصال والخصوصية",
        scanningSubtitleAr = "بنراجع نوع الشبكة وإعدادات السحابة...",
        benefitTitleAr = "فايدة العنصر ده إيه؟",
        benefitDescriptionAr = "عشان التطبيق يحمي خصوصيتك وباقتك: المعالجة السحابية مقفولة تلقائياً ومش بتشتغل غير بموافقتك."
    ),
    SMART_PLAN(
        titleAr = "خطة معالجة الصور",
        scanningSubtitleAr = "بنحدد أنسب تشغيل لكل خوارزمية...",
        benefitTitleAr = "فايدة العنصر ده إيه؟",
        benefitDescriptionAr = "بيحوّل نتيجة الفحص لخطة عملية: إيه اللي يشتغل محلياً على موبايلك وإيه اللي ممكن يستفيد من السحابة."
    )
}

enum class ScanStepState {
    PENDING,
    SCANNING,
    DONE,
    WARNING
}

@Composable
fun CapabilityDashboardScreen(
    scanStates: Map<ScanStepId, ScanStepState>,
    isScanComplete: Boolean,
    report: DeviceCapabilityReport?,
    plan: ProcessingPlan?,
    preferences: UserProcessingPreferences,
    onCloudToggle: (Boolean) -> Unit,
    onWifiOnlyToggle: (Boolean) -> Unit,
    onQualityChange: (QualityPreference) -> Unit,
    onRescan: () -> Unit,
    onCopyReport: () -> Unit
) {
    var expandedStep by remember { mutableStateOf<ScanStepId?>(null) }
    var copiedMessage by remember { mutableStateOf(false) }

    val completedCount = scanStates.values.count {
        it == ScanStepState.DONE || it == ScanStepState.WARNING
    }
    val progressTarget = completedCount / ScanStepId.entries.size.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 380),
        label = "scanProgress"
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            GlassPalette.BackgroundTop,
                            GlassPalette.BackgroundMid,
                            GlassPalette.BackgroundBottom
                        )
                    )
                )
        ) {
            // Very subtle ambient Liquid Glass glow orbs for soft depth on white
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x28BAE6FD), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.15f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x22A7F3D0), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.85f),
                        radius = size.width * 0.6f
                    ),
                    radius = size.width * 0.6f,
                    center = Offset(size.width * 0.9f, size.height * 0.85f)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    HeaderSection(
                        isScanComplete = isScanComplete,
                        completedCount = completedCount,
                        totalSteps = ScanStepId.entries.size,
                        progress = animatedProgress
                    )
                }

                // Final Result Hero Summary (appears smoothly once scan finishes)
                item {
                    AnimatedVisibility(
                        visible = isScanComplete && report != null && plan != null,
                        enter = fadeIn(tween(380)) + expandVertically(tween(420))
                    ) {
                        if (report != null && plan != null) {
                            FinalResultSummaryCard(report = report, plan = plan)
                        }
                    }
                }

                // Section label after scan completes
                item {
                    AnimatedVisibility(
                        visible = isScanComplete,
                        enter = fadeIn(tween(320))
                    ) {
                        Text(
                            text = "نتائج الفحص (اضغط على أي عنصر للتفاصيل)",
                            color = GlassPalette.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                        )
                    }
                }

                // Interactive step-by-step cards: minimal while scanning, expandable after completion
                items(
                    count = ScanStepId.entries.size,
                    key = { index -> ScanStepId.entries[index].name }
                ) { index ->
                    val step = ScanStepId.entries[index]
                    val state = scanStates[step] ?: ScanStepState.PENDING
                    val isExpanded = isScanComplete && expandedStep == step

                    ScanStepCard(
                        step = step,
                        state = state,
                        isScanComplete = isScanComplete,
                        isExpanded = isExpanded,
                        shortResult = if (isScanComplete && report != null && plan != null) {
                            shortResultFor(step, report, plan, preferences)
                        } else {
                            null
                        },
                        onClick = {
                            if (isScanComplete) {
                                expandedStep = if (expandedStep == step) null else step
                            }
                        },
                        expandedContent = {
                            if (report != null && plan != null) {
                                ExpandedStepDetails(
                                    step = step,
                                    report = report,
                                    plan = plan,
                                    preferences = preferences
                                )
                            }
                        }
                    )
                }

                // Privacy & Cloud opt-in controls (revealed cleanly after scan)
                item {
                    AnimatedVisibility(
                        visible = isScanComplete && plan != null,
                        enter = fadeIn(tween(400)) + expandVertically(tween(420))
                    ) {
                        if (plan != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Spacer(modifier = Modifier.height(2.dp))
                                UserControlCard(
                                    preferences = preferences,
                                    plan = plan,
                                    onCloudToggle = onCloudToggle,
                                    onWifiOnlyToggle = onWifiOnlyToggle,
                                    onQualityChange = onQualityChange
                                )
                                BottomActionsRow(
                                    copiedMessage = copiedMessage,
                                    onCopyReport = {
                                        onCopyReport()
                                        copiedMessage = true
                                    },
                                    onRescan = {
                                        copiedMessage = false
                                        expandedStep = null
                                        onRescan()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderSection(
    isScanComplete: Boolean,
    completedCount: Int,
    totalSteps: Int,
    progress: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Liquid Glass Camera",
                    color = GlassPalette.TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isScanComplete) {
                        "اكتمل فحص إمكانيات هاتفك بنجاح"
                    } else {
                        "جاري فحص إمكانيات هاتفك..."
                    },
                    color = if (isScanComplete) GlassPalette.AccentSuccess else GlassPalette.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isScanComplete) GlassPalette.AccentSuccessSoft else GlassPalette.AccentPrimarySoft,
                border = BorderStroke(
                    1.dp,
                    if (isScanComplete) Color(0xFFA7F3D0) else Color(0xFFBAE6FD)
                )
            ) {
                Text(
                    text = "$completedCount / $totalSteps",
                    color = if (isScanComplete) GlassPalette.AccentSuccess else GlassPalette.AccentPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        if (!isScanComplete) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = GlassPalette.AccentPrimary,
                trackColor = Color(0xFFE2ECF5)
            )
        }
    }
}

@Composable
private fun FinalResultSummaryCard(
    report: DeviceCapabilityReport,
    plan: ProcessingPlan
) {
    val p = report.processor
    val tierColor = when (plan.tier) {
        DeviceTier.FLAGSHIP, DeviceTier.UPPER_MID -> GlassPalette.AccentSuccess
        DeviceTier.MID_RANGE -> GlassPalette.AccentPrimary
        DeviceTier.ECONOMY -> GlassPalette.AccentWarning
    }
    val tierSoftBg = when (plan.tier) {
        DeviceTier.FLAGSHIP, DeviceTier.UPPER_MID -> GlassPalette.AccentSuccessSoft
        DeviceTier.MID_RANGE -> GlassPalette.AccentPrimarySoft
        DeviceTier.ECONOMY -> GlassPalette.AccentWarningSoft
    }
    val animatedScore by animateFloatAsState(
        targetValue = plan.totalScore / 100f,
        animationSpec = tween(durationMillis = 800),
        label = "scoreRing"
    )

    GlassCard(borderColor = GlassPalette.GlassBorderStrong) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Crisp Score Ring
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 7.dp.toPx()
                    val inset = strokeWidth / 2f
                    drawArc(
                        color = Color(0xFFE6EEF6),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - strokeWidth, size.height - strokeWidth),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = tierColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedScore,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - strokeWidth, size.height - strokeWidth),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${plan.totalScore}",
                        color = GlassPalette.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "من 100",
                        color = GlassPalette.TextMuted,
                        fontSize = 10.sp
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                StatusPill(
                    text = plan.tier.labelAr,
                    textColor = tierColor,
                    bgColor = tierSoftBg
                )
                Text(
                    text = "${p.brand.replaceFirstChar { it.titlecase(Locale.ROOT) }} ${p.model}",
                    color = GlassPalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = plan.tier.summaryAr,
                    color = GlassPalette.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun ScanStepCard(
    step: ScanStepId,
    state: ScanStepState,
    isScanComplete: Boolean,
    isExpanded: Boolean,
    shortResult: String?,
    onClick: () -> Unit,
    expandedContent: @Composable () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            isExpanded -> GlassPalette.AccentPrimary.copy(alpha = 0.55f)
            state == ScanStepState.SCANNING -> Color(0xFF93D5FA)
            state == ScanStepState.DONE -> Color(0xFFD2ECE3)
            state == ScanStepState.WARNING -> Color(0xFFFCD9A8)
            else -> GlassPalette.GlassBorder
        },
        animationSpec = tween(250),
        label = "stepBorder"
    )

    GlassCard(
        borderColor = borderColor,
        modifier = Modifier
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .then(
                if (isScanComplete) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StepStatusIndicator(state = state)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = step.titleAr,
                    color = if (state == ScanStepState.PENDING) {
                        GlassPalette.TextMuted
                    } else {
                        GlassPalette.TextPrimary
                    },
                    fontSize = 15.sp,
                    fontWeight = if (state == ScanStepState.SCANNING || isScanComplete) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Medium
                    }
                )

                val subtitle = when {
                    isScanComplete && shortResult != null -> shortResult
                    state == ScanStepState.SCANNING -> step.scanningSubtitleAr
                    state == ScanStepState.DONE -> "تم الفحص بنجاح"
                    state == ScanStepState.WARNING -> "يحتاج مراجعة"
                    else -> "في انتظار الدور..."
                }
                Text(
                    text = subtitle,
                    color = when {
                        state == ScanStepState.SCANNING -> GlassPalette.AccentPrimary
                        state == ScanStepState.WARNING -> GlassPalette.AccentWarning
                        isScanComplete -> GlassPalette.TextSecondary
                        else -> GlassPalette.TextMuted
                    },
                    fontSize = 12.sp
                )
            }

            if (isScanComplete) {
                ChevronIcon(
                    expanded = isExpanded,
                    color = GlassPalette.TextMuted
                )
            }
        }

        if (isExpanded) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = GlassPalette.Divider)
            Spacer(modifier = Modifier.height(12.dp))

            // Benefit explanation
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = GlassPalette.GlassCardSubtle,
                border = BorderStroke(1.dp, GlassPalette.Divider)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = step.benefitTitleAr,
                        color = GlassPalette.AccentPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = step.benefitDescriptionAr,
                        color = GlassPalette.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "نتيجة الفحص على جهازك:",
                color = GlassPalette.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            expandedContent()
        }
    }
}

@Composable
private fun StepStatusIndicator(state: ScanStepState) {
    Box(
        modifier = Modifier.size(30.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(initialScale = 0.7f, animationSpec = tween(260))) togetherWith
                    fadeOut(tween(150))
            },
            label = "stepStatus"
        ) { current ->
            when (current) {
                ScanStepState.PENDING -> {
                    Canvas(modifier = Modifier.size(22.dp)) {
                        drawCircle(
                            color = Color(0xFFCBD5E1),
                            radius = size.minDimension / 2f - 1.5.dp.toPx(),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                ScanStepState.SCANNING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = GlassPalette.AccentPrimary,
                        trackColor = GlassPalette.AccentPrimarySoft,
                        strokeWidth = 2.6.dp
                    )
                }

                ScanStepState.DONE -> {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(GlassPalette.AccentSuccess, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(13.dp)) {
                            val path = Path().apply {
                                moveTo(size.width * 0.16f, size.height * 0.54f)
                                lineTo(size.width * 0.42f, size.height * 0.78f)
                                lineTo(size.width * 0.86f, size.height * 0.24f)
                            }
                            drawPath(
                                path = path,
                                color = Color.White,
                                style = Stroke(
                                    width = 2.3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                ScanStepState.WARNING -> {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(GlassPalette.AccentWarning, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "!",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChevronIcon(expanded: Boolean, color: Color) {
    val flip by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(220),
        label = "chevronFlip"
    )
    Canvas(
        modifier = Modifier
            .size(18.dp)
            .padding(2.dp)
    ) {
        val topY = size.height * (0.34f + 0.34f * flip)
        val midY = size.height * (0.68f - 0.34f * flip)
        val path = Path().apply {
            moveTo(size.width * 0.15f, topY)
            lineTo(size.width * 0.5f, midY)
            lineTo(size.width * 0.85f, topY)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

private fun shortResultFor(
    step: ScanStepId,
    report: DeviceCapabilityReport,
    plan: ProcessingPlan,
    preferences: UserProcessingPreferences
): String = when (step) {
    ScanStepId.PROCESSOR_RAM ->
        "${String.format(Locale.US, "%.1f GB", report.processor.totalRamGb)} رام • ${report.processor.cpuCores} أنوية"
    ScanStepId.CAMERAS ->
        if (report.cameras.isEmpty()) "لم يتم العثور على عدسات"
        else "${report.cameras.size} عدسات • أعلى مستوى ${report.bestCameraHardwareLevel.name}"
    ScanStepId.GPU_GRAPHICS ->
        when {
            report.processor.hasVulkan11 -> "يدعم Vulkan 1.1+ (ممتاز)"
            report.processor.vulkanHardwareLevel >= 0 -> "يدعم Vulkan L${report.processor.vulkanHardwareLevel}"
            report.processor.hasOpenGlEsExtensionPack -> "يدعم OpenGL ES المتقدم"
            else -> "يعتمد على المعالج (CPU)"
        }
    ScanStepId.NETWORK_PRIVACY ->
        when {
            !preferences.cloudProcessingEnabled -> "المعالجة السحابية مغلقة (خصوصية كاملة)"
            plan.cloudAllowedNow -> "السحابة جاهزة بموافقتك"
            else -> "السحابة مؤجّلة (تنتظر اتصال مناسب)"
        }
    ScanStepId.SMART_PLAN -> {
        val localCount = plan.decisions.count {
            it.target == ExecutionTarget.ON_DEVICE_GPU ||
                it.target == ExecutionTarget.ON_DEVICE_CPU ||
                it.target == ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK
        }
        "$localCount من ${plan.decisions.size} خوارزميات تعمل محلياً"
    }
}

@Composable
private fun ExpandedStepDetails(
    step: ScanStepId,
    report: DeviceCapabilityReport,
    plan: ProcessingPlan,
    preferences: UserProcessingPreferences
) {
    val p = report.processor
    when (step) {
        ScanStepId.PROCESSOR_RAM -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailRow("الموديل", "${p.brand} ${p.model} (${p.device})")
                DetailRow("المعالج (SoC)", "${p.socManufacturer} ${p.socModel}")
                DetailRow("نظام أندرويد", "Android ${p.androidVersion} (SDK ${p.sdkInt})")
                DetailRow("الأنوية", "${p.cpuCores} أنوية")
                DetailRow("إجمالي الرام", String.format(Locale.US, "%.1f GB (%d MB)", p.totalRamGb, p.totalRamMb))
                DetailRow("المتاح حالياً", String.format(Locale.US, "%.1f GB", p.availableRamMb / 1024.0))
                DetailRow("معمارية المعالج", p.supportedAbis.joinToString(", "))
            }
        }

        ScanStepId.CAMERAS -> {
            if (report.probeError != null) {
                Text(
                    text = "تعذر قراءة بيانات الكاميرا: ${report.probeError}",
                    color = GlassPalette.AccentWarning,
                    fontSize = 12.sp
                )
            } else if (report.cameras.isEmpty()) {
                Text(
                    text = "لم يتم اكتشاف أي عدسة كاميرا على هذا الجهاز.",
                    color = GlassPalette.TextSecondary,
                    fontSize = 12.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.cameras.forEach { lens ->
                        CameraLensDetailBox(lens)
                    }
                }
            }
        }

        ScanStepId.GPU_GRAPHICS -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailRow(
                    "دعم Vulkan",
                    if (p.vulkanHardwareLevel >= 0) "متاح (Level ${p.vulkanHardwareLevel})" else "غير مدعوم"
                )
                DetailRow("إصدار Vulkan 1.1+", if (p.hasVulkan11) "نعم ✓" else "لا")
                DetailRow("OpenGL ES Ext Pack", if (p.hasOpenGlEsExtensionPack) "نعم ✓" else "لا")
                DetailRow("تقييم الأداء والعتاد", "${plan.computeScore} / 50")
            }
        }

        ScanStepId.NETWORK_PRIVACY -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailRow("حالة الإنترنت", if (report.network.isConnected) "متصل" else "غير متصل")
                DetailRow("نوع الاتصال", if (report.network.isUnmeteredWifi) "Wi-Fi (غير محدود)" else "بيانات موبايل / غير متصل")
                DetailRow(
                    "المعالجة السحابية",
                    if (preferences.cloudProcessingEnabled) "مفعّلة بموافقتك" else "مغلقة افتراضياً"
                )
                DetailRow("حماية الباقة (Wi-Fi فقط)", if (preferences.wifiOnlyForCloud) "مفعّلة ✓" else "غير مفعّلة")
            }
        }

        ScanStepId.SMART_PLAN -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                plan.decisions.forEach { decision ->
                    DecisionDetailRow(decision)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            color = GlassPalette.TextMuted,
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = GlassPalette.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CameraLensDetailBox(lens: CameraLensCapability) {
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
    val apertureText = lens.apertures.firstOrNull()?.let {
        String.format(Locale.US, "f/%.2f", it)
    } ?: "—"

    val flags = buildList {
        if (lens.supportsRaw) add("RAW")
        if (lens.supportsManualSensor) add("تحكم يدوي")
        if (lens.supportsBurstCapture) add("Burst")
        if (lens.hasOis) add("OIS")
        if (lens.supportsYuvReprocessing) add("YUV Reproc")
        if (lens.isLogicalMultiCamera) add("Logical")
    }.ifEmpty { listOf("أساسية") }

    val goodLevel = lens.hardwareLevel.rank >= 3

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = GlassPalette.GlassCardSubtle,
        border = BorderStroke(1.dp, GlassPalette.Divider)
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "عدسة ID ${lens.cameraId} • $facingLabel",
                    color = GlassPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                StatusPill(
                    text = lens.hardwareLevel.name,
                    textColor = if (goodLevel) GlassPalette.AccentSuccess else GlassPalette.AccentWarning,
                    bgColor = if (goodLevel) GlassPalette.AccentSuccessSoft else GlassPalette.AccentWarningSoft
                )
            }
            Text(
                text = "الدقة القصوى: $mpText • فتحة العدسة: $apertureText",
                color = GlassPalette.TextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = flags.joinToString("  •  "),
                color = GlassPalette.AccentPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DecisionDetailRow(decision: AlgorithmDecision) {
    val (textColor, bgColor) = when (decision.target) {
        ExecutionTarget.ON_DEVICE_GPU, ExecutionTarget.ON_DEVICE_CPU ->
            GlassPalette.AccentSuccess to GlassPalette.AccentSuccessSoft
        ExecutionTarget.CLOUD_OPTIONAL ->
            GlassPalette.AccentPrimary to GlassPalette.AccentPrimarySoft
        ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK ->
            GlassPalette.AccentPrimary to Color(0xFFF0F9FF)
        ExecutionTarget.WAITING_FOR_WIFI, ExecutionTarget.WAITING_FOR_NETWORK ->
            GlassPalette.AccentWarning to GlassPalette.AccentWarningSoft
        ExecutionTarget.UNSUPPORTED ->
            GlassPalette.AccentNeutral to GlassPalette.AccentNeutralSoft
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = GlassPalette.GlassCardSubtle,
        border = BorderStroke(1.dp, GlassPalette.Divider)
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = decision.algorithm.titleAr,
                    color = GlassPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                StatusPill(
                    text = decision.target.badgeAr,
                    textColor = textColor,
                    bgColor = bgColor
                )
            }
            Text(
                text = decision.reasonAr,
                color = GlassPalette.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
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
            text = "إعدادات الخصوصية والمعالجة",
            color = GlassPalette.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "السماح بالمعالجة السحابية (اختياري)",
                    color = GlassPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "لن تُرفع أي صورة للإنترنت إلا عند تفعيلك للخيار.",
                    color = GlassPalette.TextMuted,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = preferences.cloudProcessingEnabled,
                onCheckedChange = onCloudToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = GlassPalette.AccentPrimary,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFCBD5E1)
                )
            )
        }

        AnimatedVisibility(visible = preferences.cloudProcessingEnabled) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "استخدام Wi-Fi فقط",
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
                            checkedThumbColor = Color.White,
                            checkedTrackColor = GlassPalette.AccentSuccess,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFCBD5E1)
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = plan.cloudStatusSummaryAr,
            color = if (plan.cloudAllowedNow) GlassPalette.AccentSuccess else GlassPalette.TextSecondary,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "الأسلوب المفضّل",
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
                    color = if (selected) GlassPalette.AccentPrimary else GlassPalette.GlassCardSubtle,
                    border = BorderStroke(
                        1.dp,
                        if (selected) GlassPalette.AccentPrimary else GlassPalette.GlassBorder
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.labelAr,
                            color = if (selected) Color.White else GlassPalette.TextSecondary,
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
private fun BottomActionsRow(
    copiedMessage: Boolean,
    onCopyReport: () -> Unit,
    onRescan: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onCopyReport,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GlassPalette.AccentPrimary,
                contentColor = Color.White
            )
        ) {
            Text(
                text = if (copiedMessage) "تم نسخ التقرير ✓" else "نسخ تقرير الجهاز",
                fontWeight = FontWeight.SemiBold
            )
        }

        OutlinedButton(
            onClick = onRescan,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GlassPalette.GlassBorderStrong),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color.White,
                contentColor = GlassPalette.TextPrimary
            )
        ) {
            Text(text = "إعادة الفحص")
        }
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassPalette.GlassBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = Color(0x140F172A),
                spotColor = Color(0x140F172A)
            ),
        shape = RoundedCornerShape(22.dp),
        color = GlassPalette.GlassCard,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
private fun StatusPill(
    text: String,
    textColor: Color,
    bgColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
