package com.liquidglass.camera.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.R
import com.liquidglass.camera.core.capability.CameraFacing
import com.liquidglass.camera.core.capability.CameraHardwareLevel
import com.liquidglass.camera.core.capability.CameraLensCapability
import com.liquidglass.camera.core.capability.DeviceCapabilityReport
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.ProcessingPlan
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.ui.i18n.AppLanguage
import java.util.Locale
import kotlin.math.roundToInt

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
            // Subtle ambient liquid glass glow behind cards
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
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: title + Language toggle + Rescan button (NO Copy button)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = if (isArabic) "فحص قدرات الجهاز" else "Device Diagnostics",
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isArabic) {
                                "فحص العتاد والعدسات لأفضل معالجة"
                            } else {
                                "Hardware & lens scan for best quality"
                            },
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 12.sp,
                            maxLines = 1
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

                // Calm, elegant sequential animated test cards (one by one!)
                val steps = ScanStepId.entries
                steps.forEach { step ->
                    val state = scanStates[step] ?: ScanStepState.PENDING
                    AnimatedVisibility(
                        visible = state != ScanStepState.PENDING,
                        enter = fadeIn(tween(600, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(650, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(650, easing = FastOutSlowInEasing)) { it / 4 }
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

                // Final Result Summary Card (appears smoothly after all tests finish)
                AnimatedVisibility(
                    visible = isScanComplete && plan != null,
                    enter = fadeIn(tween(680, easing = FastOutSlowInEasing)) +
                        expandVertically(tween(700, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(700, easing = FastOutSlowInEasing)) { it / 3 }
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
    var expanded by remember { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "arrowRotate"
    )
    val canExpand = state == ScanStepState.DONE || state == ScanStepState.WARNING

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
                val ramGb = proc.totalRamMb / 1024f
                val ramText = "\u2066${String.format(Locale.US, "%.1f GB", ramGb)}\u2069"
                if (isArabic) "${proc.cpuCores} أنوية • الذاكرة: $ramText"
                else "${proc.cpuCores} cores • RAM: $ramText"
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
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(enabled = canExpand) { expanded = !expanded },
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

                // Clean white down arrow to toggle detailed real specs
                if (canExpand) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(12.dp)
                                .rotate(arrowRotation)
                        ) {
                            val path = Path().apply {
                                moveTo(size.width * 0.12f, size.height * 0.30f)
                                lineTo(size.width * 0.50f, size.height * 0.74f)
                                lineTo(size.width * 0.88f, size.height * 0.30f)
                            }
                            drawPath(
                                path = path,
                                color = Color.White,
                                style = Stroke(
                                    width = 2.2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
            }

            // Clean standalone real processor chip artwork beside full chip & device details
            if (step == ScanStepId.PROCESSOR_RAM && report != null && state != ScanStepState.SCANNING) {
                ProcessorChipShowcaseCard(
                    manufacturer = report.processor.socManufacturer,
                    modelName = report.processor.socModel.ifBlank { report.processor.model },
                    deviceName = report.processor.marketName.ifBlank {
                        "${report.processor.brand} ${report.processor.model}".trim()
                    }
                )
            }

            // Expandable real hardware details revealed when user taps the white down arrow
            AnimatedVisibility(
                visible = expanded && canExpand,
                enter = fadeIn(tween(280)) + expandVertically(tween(340, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(200)) + shrinkVertically(tween(260, easing = FastOutSlowInEasing))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.24f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (step) {
                        ScanStepId.PROCESSOR_RAM -> ProcessorDetailsContent(report, isArabic)
                        ScanStepId.CAMERAS -> CameraLensesDetailsContent(report, isArabic)
                        ScanStepId.GPU_GRAPHICS -> GpuDetailsContent(report, isArabic)
                        ScanStepId.NETWORK_PRIVACY -> NetworkDetailsContent(report, isArabic)
                        ScanStepId.SMART_PLAN -> SmartPlanDetailsContent(plan, report, isArabic)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProcessorDetailsContent(report: DeviceCapabilityReport?, isArabic: Boolean) {
    val proc = report?.processor ?: return
    val totalRam = "\u2066${String.format(Locale.US, "%.1f GB", proc.totalRamMb / 1024f)}\u2069"
    val availRam = "\u2066${String.format(Locale.US, "%.1f GB", proc.availableRamMb / 1024f)}\u2069"
    DetailSpecRow(
        label = if (isArabic) "الشركة المصنّعة" else "Manufacturer",
        value = proc.socManufacturer.ifBlank { if (isArabic) "غير محددة" else "Unknown" }
    )
    DetailSpecRow(
        label = if (isArabic) "الطراز الكامل" else "Chipset Model",
        value = "\u2066${proc.socModel.ifBlank { proc.model }}\u2069"
    )
    DetailSpecRow(
        label = if (isArabic) "عدد الأنوية" else "CPU Cores",
        value = "\u2066${proc.cpuCores}\u2069"
    )
    DetailSpecRow(
        label = if (isArabic) "إجمالي الذاكرة" else "Total RAM",
        value = totalRam
    )
    DetailSpecRow(
        label = if (isArabic) "الذاكرة المتاحة حاليًا" else "Available RAM",
        value = availRam
    )
    DetailSpecRow(
        label = if (isArabic) "إصدار النظام" else "Android Version",
        value = "\u2066Android ${proc.androidVersion} (API ${proc.sdkInt})\u2069"
    )
    if (proc.supportedAbis.isNotEmpty()) {
        DetailSpecRow(
            label = if (isArabic) "معمارية المعالج" else "Architecture",
            value = "\u2066${proc.supportedAbis.first()}\u2069"
        )
    }
    Text(
        text = if (isArabic) {
            "يساعد المعالج والذاكرة العشوائية في تسريع معالجة الصور الليلية، وتقليل التشويش، وتشغيل التأثيرات دون تقطيع."
        } else {
            "CPU cores and RAM speed up night denoising, multi-frame merging, and smooth real-time effects."
        },
        color = Color(0xFFBAE6FD),
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun CameraLensesDetailsContent(report: DeviceCapabilityReport?, isArabic: Boolean) {
    val cameras = report?.cameras.orEmpty()
    if (cameras.isEmpty()) {
        Text(
            text = if (isArabic) "لم يُرجِع النظام قائمة العدسات." else "No camera lenses reported by the system.",
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 12.sp
        )
        return
    }
    cameras.forEachIndexed { index, lens ->
        LensSpecCard(lens = lens, index = index, isArabic = isArabic)
    }
}

@Composable
private fun LensSpecCard(
    lens: CameraLensCapability,
    index: Int,
    isArabic: Boolean
) {
    val facingTitle = when (lens.facing) {
        CameraFacing.BACK -> if (isArabic) "عدسة خلفية" else "Rear Lens"
        CameraFacing.FRONT -> if (isArabic) "عدسة أمامية" else "Front Lens"
        CameraFacing.EXTERNAL -> if (isArabic) "عدسة خارجية" else "External Lens"
        CameraFacing.UNKNOWN -> if (isArabic) "عدسة" else "Lens"
    }
    val focalText = lens.focalLengthsMm.firstOrNull()?.let {
        "\u2066${String.format(Locale.US, "%.2f mm", it)}\u2069"
    } ?: if (isArabic) "غير متاح" else "N/A"
    val apertureText = lens.apertures.firstOrNull()?.let {
        "\u2066f/${String.format(Locale.US, "%.2f", it)}\u2069"
    } ?: if (isArabic) "غير متاح" else "N/A"
    val mp = if (lens.maxJpegWidth > 0 && lens.maxJpegHeight > 0) {
        val value = (lens.maxJpegWidth.toLong() * lens.maxJpegHeight.toLong()) / 1_000_000f
        "\u2066${value.roundToInt()} MP (${lens.maxJpegWidth}×${lens.maxJpegHeight})\u2069"
    } else if (isArabic) "غير متاح" else "N/A"
    val hwLevel = when (lens.hardwareLevel) {
        CameraHardwareLevel.LEVEL_3 -> "LEVEL 3"
        CameraHardwareLevel.FULL -> "FULL"
        CameraHardwareLevel.LIMITED -> "LIMITED"
        CameraHardwareLevel.LEGACY -> "LEGACY"
        CameraHardwareLevel.EXTERNAL -> "EXTERNAL"
        CameraHardwareLevel.UNKNOWN -> if (isArabic) "غير معروف" else "UNKNOWN"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$facingTitle ${index + 1} (\u2066ID ${lens.cameraId}\u2069)",
            color = Color(0xFF7DD3FC),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        DetailSpecRow(
            label = if (isArabic) "البعد البؤري" else "Focal Length",
            value = focalText
        )
        DetailSpecRow(
            label = if (isArabic) "فتحة العدسة" else "Aperture",
            value = apertureText
        )
        DetailSpecRow(
            label = if (isArabic) "أقصى دقة" else "Max Resolution",
            value = mp
        )
        DetailSpecRow(
            label = if (isArabic) "مستوى العتاد" else "Hardware Level",
            value = "\u2066$hwLevel\u2069"
        )
        val features = buildList {
            if (lens.hasOis) add(if (isArabic) "تثبيت بصري" else "OIS")
            if (lens.hasFlash) add(if (isArabic) "فلاش" else "Flash")
            if (lens.supportsRaw) add("RAW")
            if (lens.supportsManualSensor) add(if (isArabic) "تحكم يدوي" else "Manual")
            if (lens.supportsBurstCapture) add(if (isArabic) "التقاط متتابع" else "Burst")
            if (lens.isLogicalMultiCamera) add(if (isArabic) "متعددة العدسات" else "Multi-cam")
        }
        if (features.isNotEmpty()) {
            Text(
                text = features.joinToString(" • "),
                color = Color(0xFF6EE7B7),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun GpuDetailsContent(report: DeviceCapabilityReport?, isArabic: Boolean) {
    val proc = report?.processor ?: return
    val yes = if (isArabic) "مدعوم" else "Supported"
    val no = if (isArabic) "غير مدعوم" else "Not Supported"
    DetailSpecRow(
        label = "Vulkan 1.1",
        value = if (proc.hasVulkan11) yes else no
    )
    DetailSpecRow(
        label = if (isArabic) "مستوى Vulkan" else "Vulkan Level",
        value = if (proc.vulkanHardwareLevel >= 0) "\u2066Level ${proc.vulkanHardwareLevel}\u2069" else no
    )
    DetailSpecRow(
        label = "OpenGL ES Ext",
        value = if (proc.hasOpenGlEsExtensionPack) yes else no
    )
    Text(
        text = if (isArabic) {
            "يتيح تسريع الرسوميات عرض تأثيرات الزجاج السائل والانتقالات الضبابية بسلاسة عالية دون استهلاك زائد للبطارية."
        } else {
            "GPU acceleration powers silky liquid-glass overlays and smooth lens blur transitions efficiently."
        },
        color = Color(0xFFBAE6FD),
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun NetworkDetailsContent(report: DeviceCapabilityReport?, isArabic: Boolean) {
    val net = report?.network ?: return
    DetailSpecRow(
        label = if (isArabic) "الاتصال بالإنترنت" else "Internet",
        value = if (net.isConnected) {
            if (isArabic) "متصل" else "Connected"
        } else {
            if (isArabic) "غير متصل" else "Offline"
        }
    )
    DetailSpecRow(
        label = if (isArabic) "نوع الشبكة" else "Network Type",
        value = when {
            net.isUnmeteredWifi -> if (isArabic) "واي فاي غير محدود" else "Unmetered Wi-Fi"
            net.isConnected -> if (isArabic) "بيانات الهاتف" else "Mobile Data"
            else -> if (isArabic) "لا يوجد اتصال" else "None"
        }
    )
    Text(
        text = if (isArabic) {
            "يمكنك التبديل بين المعالجة المحلية والسحابية في أي وقت من أعلى شاشة الكاميرا."
        } else {
            "You can switch between local and cloud processing anytime from the top bar in Camera."
        },
        color = Color(0xFFBAE6FD),
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun SmartPlanDetailsContent(
    plan: ProcessingPlan?,
    report: DeviceCapabilityReport?,
    isArabic: Boolean
) {
    val activePlan = plan ?: return
    val tierName = when (activePlan.tier) {
        DeviceTier.FLAGSHIP -> if (isArabic) "فئة عليا (أداء فائق)" else "Flagship"
        DeviceTier.UPPER_MID -> if (isArabic) "متوسطة عليا" else "Upper Mid-Range"
        DeviceTier.MID_RANGE -> if (isArabic) "متوسطة متوازنة" else "Balanced Mid-Range"
        DeviceTier.ECONOMY -> if (isArabic) "اقتصادية خفيفة" else "Economy"
    }
    DetailSpecRow(
        label = if (isArabic) "التصنيف المحسوب" else "Calculated Tier",
        value = tierName
    )
    report?.let {
        DetailSpecRow(
            label = if (isArabic) "إجمالي العدسات" else "Total Lenses",
            value = "\u2066${it.cameras.size}\u2069"
        )
    }
    Text(
        text = if (isArabic) {
            "يضبط التطبيق قوة المعالجة وتوازن الجودة تلقائيًا بما يناسب قدرات جهازك الفعلية."
        } else {
            "Processing strength and capture tuning are automatically balanced for your hardware."
        },
        color = Color(0xFFBAE6FD),
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun DetailSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 11.5.sp
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End
        )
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
    val key = "$manufacturer $modelName".lowercase(Locale.US)
    val chipDrawableRes: Int? = when {
        key.contains("snapdragon") || key.contains("qualcomm") -> {
            val isEliteOrFlagship = key.contains("elite") ||
                key.contains(" 8 ") ||
                key.contains("8 gen") ||
                key.contains("8+ gen") ||
                key.contains("8s gen") ||
                key.contains("888") ||
                key.contains("sm8")
            if (isEliteOrFlagship) R.drawable.chip_snapdragon_elite else R.drawable.chip_snapdragon_mid
        }
        key.contains("exynos") || key.contains("samsung") -> R.drawable.chip_exynos
        key.contains("mediatek") || key.contains("dimensity") || key.contains("helio") -> R.drawable.chip_mediatek
        key.contains("tensor") || key.contains("google") -> R.drawable.chip_tensor
        key.contains("kirin") || key.contains("hisilicon") -> R.drawable.chip_kirin
        else -> null
    }

    val (brandLabel, accentColor) = when {
        key.contains("snapdragon") || key.contains("qualcomm") -> "Qualcomm Snapdragon" to Color(0xFFF59E0B)
        key.contains("exynos") || key.contains("samsung") -> "Samsung Exynos" to Color(0xFF38BDF8)
        key.contains("mediatek") || key.contains("dimensity") || key.contains("helio") -> "MediaTek" to Color(0xFFFBBF24)
        key.contains("tensor") || key.contains("google") -> "Google Tensor" to Color(0xFFE2E8F0)
        key.contains("kirin") || key.contains("hisilicon") -> "Huawei Kirin" to Color(0xFFFB7185)
        else -> manufacturer.ifBlank { "Processor" } to Color(0xFF94A3B8)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.22f))
            .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Standalone transparent square chip standing cleanly in place (no background clutter!)
        if (chipDrawableRes != null) {
            Image(
                painter = painterResource(id = chipDrawableRes),
                contentDescription = brandLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(72.dp)
            )
        } else {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = Color(0xFF1A2230),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(14f, 14f)
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(accentColor, Color.White.copy(alpha = 0.5f))),
                        topLeft = Offset.Zero,
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(14f, 14f),
                        style = Stroke(width = 2.4f)
                    )
                }
                Text(
                    text = brandLabel.take(1).uppercase(Locale.US),
                    color = accentColor,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "\u2066$brandLabel\u2069",
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "\u2066$modelName\u2069",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (deviceName.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "\u2066$deviceName\u2069",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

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
                val ramText = "\u2066${String.format(Locale.US, "%.1f GB", it.processor.totalRamMb / 1024f)}\u2069"
                val summary = if (isArabic) {
                    "عدد العدسات: ${it.cameras.size} • الذاكرة: $ramText"
                } else {
                    "Lenses: ${it.cameras.size} • RAM: $ramText"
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
