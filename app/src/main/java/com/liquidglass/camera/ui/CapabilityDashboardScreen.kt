package com.liquidglass.camera.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.ProcessingPlan
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.ui.i18n.AppLanguage

enum class ScanStepId {
    PROCESSOR_RAM,
    CAMERAS,
    GPU_GRAPHICS,
    NETWORK_PRIVACY,
    SMART_PLAN
}

enum class ScanStepState {
    PENDING,
    SCANNING,
    DONE,
    WARNING
}

@Composable
fun CapabilityDashboardScreen(
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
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
    val isArabic = language == AppLanguage.ARABIC
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF070C14),
                            Color(0xFF0D1726),
                            Color(0xFF090D16)
                        )
                    )
                )
        ) {
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .align(Alignment.TopEnd)
                    .padding(top = 20.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF38BDF8).copy(alpha = 0.20f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .align(Alignment.CenterStart)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFFE11D48).copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "فحص قدرات الجهاز" else "Device Diagnostics",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isArabic) {
                                "يختبر العتاد والعدسات لتحديد أفضل مستوى معالجة"
                            } else {
                                "Checks hardware & lenses for optimal processing"
                            },
                            color = Color.White.copy(alpha = 0.68f),
                            fontSize = 12.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardGlassPill(
                            label = if (isArabic) "EN" else "عربي",
                            accent = Color.White,
                            onClick = {
                                onLanguageChange(
                                    if (isArabic) AppLanguage.ENGLISH else AppLanguage.ARABIC
                                )
                            }
                        )
                        DashboardGlassPill(
                            label = if (isArabic) "إعادة الفحص" else "Rescan",
                            accent = Color(0xFF38BDF8),
                            onClick = onRescan
                        )
                    }
                }

                ScanStepId.entries.forEach { step ->
                    val state = scanStates[step] ?: ScanStepState.PENDING
                    AnimatedVisibility(
                        visible = state != ScanStepState.PENDING,
                        enter = fadeIn(tween(340)) +
                            expandVertically(tween(360)) +
                            slideInVertically(tween(360)) { it / 3 }
                    ) {
                        ScanStepGlassCard(
                            step = step,
                            state = state,
                            isArabic = isArabic,
                            report = report,
                            plan = plan
                        )
                    }
                }

                AnimatedVisibility(
                    visible = isScanComplete && plan != null,
                    enter = fadeIn(tween(420)) +
                        expandVertically(tween(420)) +
                        slideInVertically(tween(420)) { it / 2 }
                ) {
                    plan?.let { activePlan ->
                        FinalResultGlassCard(
                            plan = activePlan,
                            report = report,
                            isArabic = isArabic
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanStepGlassCard(
    step: ScanStepId,
    state: ScanStepState,
    isArabic: Boolean,
    report: DeviceCapabilityReport?,
    plan: ProcessingPlan?
) {
    val title = when (step) {
        ScanStepId.PROCESSOR_RAM -> if (isArabic) "المعالج والذاكرة العشوائية" else "Processor & Memory"
        ScanStepId.CAMERAS -> if (isArabic) "العدسات ومستشعرات الكاميرا" else "Cameras & Lenses"
        ScanStepId.GPU_GRAPHICS -> if (isArabic) "معالج الرسوميات" else "Graphics Processor"
        ScanStepId.NETWORK_PRIVACY -> if (isArabic) "حالة الاتصال والشبكة" else "Network Status"
        ScanStepId.SMART_PLAN -> if (isArabic) "تقييم القدرة النهائي" else "Final Capability Score"
    }

    val subtitle = when (step) {
        ScanStepId.PROCESSOR_RAM -> {
            val proc = report?.processor
            if (proc != null) {
                val ramGb = (proc.totalRamMb / 1024f)
                val ramText = String.format(java.util.Locale.US, "%.1f GB", ramGb)
                val socName = proc.socModel.ifBlank { proc.model }
                if (isArabic) "$socName • ${proc.cpuCores} أنوية • الذاكرة: $ramText"
                else "$socName • ${proc.cpuCores} cores • RAM: $ramText"
            } else if (isArabic) "جارٍ قراءة بيانات المعالج..." else "Reading processor details..."
        }
        ScanStepId.CAMERAS -> {
            val count = report?.cameras?.size ?: 0
            if (report != null) {
                if (count > 0) {
                    if (isArabic) "تم رصد $count عدسات متاحة للتصوير." else "Detected $count available camera lenses."
                } else {
                    if (isArabic) "تعذّر الوصول إلى قائمة العدسات." else "No camera lenses reported."
                }
            } else if (isArabic) "جارٍ فحص العدسات..." else "Scanning camera lenses..."
        }
        ScanStepId.GPU_GRAPHICS -> {
            val proc = report?.processor
            if (proc != null) {
                when {
                    proc.hasVulkan11 -> if (isArabic) "يدعم تسريع الرسوميات الحديث" else "Modern GPU acceleration supported"
                    proc.vulkanHardwareLevel >= 0 -> if (isArabic) "يدعم تسريع الرسوميات الأساسي" else "Basic GPU acceleration supported"
                    else -> if (isArabic) "المعالجة الرسومية القياسية" else "Standard graphics pipeline"
                }
            } else if (isArabic) "جارٍ التحقق من معالج الرسوميات..." else "Checking GPU support..."
        }
        ScanStepId.NETWORK_PRIVACY -> {
            val net = report?.network
            if (net != null) {
                when {
                    net.isUnmeteredWifi -> if (isArabic) "متصل بشبكة واي فاي" else "Connected via Wi-Fi"
                    net.isConnected -> if (isArabic) "متصل ببيانات الهاتف" else "Connected via mobile data"
                    else -> if (isArabic) "غير متصل بالإنترنت حاليًا" else "Currently offline"
                }
            } else if (isArabic) "جارٍ فحص الشبكة..." else "Checking connectivity..."
        }
        ScanStepId.SMART_PLAN -> {
            if (plan != null) {
                if (isArabic) "تم تحديد المستوى المناسب لقدرات جهازك." else "Optimal processing tier calculated."
            } else if (isArabic) "جارٍ احتساب النتيجة..." else "Calculating final score..."
        }
    }

    val borderAccent = when (state) {
        ScanStepState.DONE -> Color(0xFF34D399).copy(alpha = 0.55f)
        ScanStepState.WARNING -> Color(0xFFFBBF24).copy(alpha = 0.55f)
        else -> Color(0xFF38BDF8).copy(alpha = 0.55f)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.09f),
        border = BorderStroke(
            1.1.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.45f),
                    borderAccent,
                    Color.White.copy(alpha = 0.14f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScanStateIndicator(state = state)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.74f),
                        fontSize = 12.sp
                    )
                }
            }

            if (step == ScanStepId.PROCESSOR_RAM && report != null && state != ScanStepState.SCANNING) {
                ProcessorChipShowcaseCard(
                    manufacturer = report.processor.socManufacturer,
                    modelName = report.processor.socModel.ifBlank { report.processor.model },
                    deviceName = report.processor.marketName.ifBlank { "${report.processor.brand} ${report.processor.model}".trim() }
                )
            }
        }
    }
}

@Composable
private fun ScanStateIndicator(state: ScanStepState) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(
                when (state) {
                    ScanStepState.DONE -> Color(0x3310B981)
                    ScanStepState.WARNING -> Color(0x33F59E0B)
                    else -> Color(0x2838BDF8)
                }
            )
            .border(
                1.dp,
                when (state) {
                    ScanStepState.DONE -> Color(0xFF34D399)
                    ScanStepState.WARNING -> Color(0xFFFBBF24)
                    else -> Color(0xFF38BDF8)
                },
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        when (state) {
            ScanStepState.SCANNING -> CircularProgressIndicator(
                color = Color(0xFF7DD3FC),
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
            )
            ScanStepState.DONE -> Text(
                text = "✓",
                color = Color(0xFF6EE7B7),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            ScanStepState.WARNING -> Text(
                text = "!",
                color = Color(0xFFFCD34D),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            ScanStepState.PENDING -> Unit
        }
    }
}

@Composable
private fun ProcessorChipShowcaseCard(
    manufacturer: String,
    modelName: String,
    deviceName: String
) {
    val key = "$manufacturer $modelName".lowercase()
    val brandStyle = when {
        key.contains("snapdragon") || key.contains("qualcomm") -> ChipVisualStyle(
            primary = Color(0xFFDC2626),
            secondary = Color(0xFFF59E0B),
            body = Color(0xFF1F1215),
            emblem = "S",
            brandLabel = "Snapdragon"
        )
        key.contains("exynos") || key.contains("samsung") -> ChipVisualStyle(
            primary = Color(0xFF2563EB),
            secondary = Color(0xFF38BDF8),
            body = Color(0xFF0A1428),
            emblem = "E",
            brandLabel = "Exynos",
            isGridPattern = true
        )
        key.contains("mediatek") || key.contains("dimensity") || key.contains("helio") -> ChipVisualStyle(
            primary = Color(0xFFF59E0B),
            secondary = Color(0xFFFDE68A),
            body = Color(0xFF19191E),
            emblem = "M",
            brandLabel = "MediaTek"
        )
        key.contains("tensor") || key.contains("google") -> ChipVisualStyle(
            primary = Color(0xFF38BDF8),
            secondary = Color(0xFFA78BFA),
            body = Color(0xFF111827),
            emblem = "G",
            brandLabel = "Tensor"
        )
        key.contains("kirin") || key.contains("hisilicon") -> ChipVisualStyle(
            primary = Color(0xFFFB7185),
            secondary = Color(0xFFE11D48),
            body = Color(0xFF1D1015),
            emblem = "K",
            brandLabel = "Kirin"
        )
        else -> ChipVisualStyle(
            primary = Color(0xFF94A3B8),
            secondary = Color(0xFFE2E8F0),
            body = Color(0xFF161D28),
            emblem = "C",
            brandLabel = manufacturer.ifBlank { "Processor" }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.25f))
            .border(1.dp, brandStyle.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier.size(62.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pinCount = 5
                val pinLen = 6.dp.toPx()
                val pinThick = 2.5.dp.toPx()
                val bodyInset = pinLen
                val bodySize = size.width - bodyInset * 2f

                for (i in 0 until pinCount) {
                    val pos = bodyInset + (bodySize / (pinCount + 1)) * (i + 1) - pinThick / 2f
                    drawRoundRect(
                        color = brandStyle.secondary.copy(alpha = 0.78f),
                        topLeft = Offset(pos, 0f),
                        size = Size(pinThick, pinLen),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = brandStyle.secondary.copy(alpha = 0.78f),
                        topLeft = Offset(pos, size.height - pinLen),
                        size = Size(pinThick, pinLen),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = brandStyle.secondary.copy(alpha = 0.78f),
                        topLeft = Offset(0f, pos),
                        size = Size(pinLen, pinThick),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = brandStyle.secondary.copy(alpha = 0.78f),
                        topLeft = Offset(size.width - pinLen, pos),
                        size = Size(pinLen, pinThick),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }

                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(brandStyle.body, Color(0xFF05070B))
                    ),
                    topLeft = Offset(bodyInset, bodyInset),
                    size = Size(bodySize, bodySize),
                    cornerRadius = CornerRadius(12f, 12f)
                )

                if (brandStyle.isGridPattern) {
                    val cell = bodySize / 4f
                    for (r in 0 until 4) {
                        for (c in 0 until 4) {
                            if ((r + c) % 2 == 0) {
                                drawRect(
                                    color = brandStyle.primary.copy(alpha = 0.32f),
                                    topLeft = Offset(bodyInset + c * cell, bodyInset + r * cell),
                                    size = Size(cell - 1.5f, cell - 1.5f)
                                )
                            }
                        }
                    }
                }

                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(brandStyle.primary, brandStyle.secondary)
                    ),
                    topLeft = Offset(bodyInset, bodyInset),
                    size = Size(bodySize, bodySize),
                    cornerRadius = CornerRadius(12f, 12f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4f)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = brandStyle.emblem,
                    color = brandStyle.secondary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = brandStyle.brandLabel.take(6).uppercase(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 6.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = brandStyle.brandLabel,
                color = brandStyle.secondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = modelName,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (deviceName.isNotBlank()) {
                Text(
                    text = deviceName,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

private data class ChipVisualStyle(
    val primary: Color,
    val secondary: Color,
    val body: Color,
    val emblem: String,
    val brandLabel: String,
    val isGridPattern: Boolean = false
)

@Composable
private fun FinalResultGlassCard(
    plan: ProcessingPlan,
    report: DeviceCapabilityReport?,
    isArabic: Boolean
) {
    val tierTitle = when (plan.tier) {
        DeviceTier.FLAGSHIP -> if (isArabic) "أداء فائق" else "Flagship Performance"
        DeviceTier.UPPER_MID -> if (isArabic) "أداء متقدم" else "Enhanced Performance"
        DeviceTier.MID_RANGE -> if (isArabic) "أداء متوازن" else "Balanced Performance"
        DeviceTier.ECONOMY -> if (isArabic) "أداء اقتصادي" else "Light Performance"
    }
    val tierDescription = when (plan.tier) {
        DeviceTier.FLAGSHIP -> if (isArabic) {
            "جهازك يمتلك قدرات عالية تتيح تشغيل جميع أوضاع التصوير والمعالجة المتقدمة بسلاسة."
        } else {
            "Your device handles all shooting modes and advanced processing smoothly."
        }
        DeviceTier.UPPER_MID -> if (isArabic) {
            "جهازك قوي ومناسب لتصوير صور واضحة وتشغيل المعالجة المتقدمة بكفاءة."
        } else {
            "Your device is well suited for crisp captures and enhanced processing."
        }
        DeviceTier.MID_RANGE -> if (isArabic) {
            "جهازك متوازن، وسيعتمد التطبيق إعدادات تمنحك أفضل جودة مع سرعة استجابة جيدة."
        } else {
            "Balanced hardware; the app tunes quality and responsiveness automatically."
        }
        DeviceTier.ECONOMY -> if (isArabic) {
            "سيعتمد التطبيق معالجة خفيفة وسريعة للحفاظ على سلاسة التصوير على جهازك."
        } else {
            "Lightweight processing is selected to keep capture smooth and responsive."
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color(0x2838BDF8),
        border = BorderStroke(
            1.4.dp,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.72f),
                    Color(0xFF34D399).copy(alpha = 0.60f),
                    Color(0xFF38BDF8).copy(alpha = 0.60f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0x3334D399),
                border = BorderStroke(1.dp, Color(0xFF6EE7B7).copy(alpha = 0.65f))
            ) {
                Text(
                    text = if (isArabic) "اكتمل الفحص بنجاح" else "Scan Complete",
                    color = Color(0xFF6EE7B7),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
            Text(
                text = tierTitle,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = tierDescription,
                color = Color.White.copy(alpha = 0.84f),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )
            report?.let {
                val ramGb = (it.processor.totalRamMb / 1024f)
                val summary = if (isArabic) {
                    "عدد العدسات: ${it.cameras.size} • الذاكرة: ${String.format(java.util.Locale.US, "%.1f GB", ramGb)}"
                } else {
                    "Lenses: ${it.cameras.size} • RAM: ${String.format(java.util.Locale.US, "%.1f GB", ramGb)}"
                }
                Text(
                    text = summary,
                    color = Color(0xFFBAE6FD),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DashboardGlassPill(
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "dashPillScale"
    )
    Surface(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = if (pressed) 0.34f else 0.18f),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.72f), accent.copy(alpha = 0.45f))
            )
        )
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}
