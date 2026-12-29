package com.liquidglass.camera.ui.i18n

import com.liquidglass.camera.core.capability.CameraFacing
import com.liquidglass.camera.core.capability.CameraHardwareLevel
import com.liquidglass.camera.core.capability.CameraProbeError
import com.liquidglass.camera.core.capability.DeviceTier
import com.liquidglass.camera.core.policy.AlgorithmId
import com.liquidglass.camera.core.policy.CloudStatusKey
import com.liquidglass.camera.core.policy.DecisionReasonKey
import com.liquidglass.camera.core.policy.ExecutionTarget
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.core.processing.EnhancementPreset
import com.liquidglass.camera.core.processing.SceneCategory
import com.liquidglass.camera.ui.ScanStepId

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val isRtl: Boolean
) {
    ARABIC(code = "ar", nativeLabel = "العربية", isRtl = true),
    ENGLISH(code = "en", nativeLabel = "English", isRtl = false);

    fun toggled(): AppLanguage = when (this) {
        ARABIC -> ENGLISH
        ENGLISH -> ARABIC
    }

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ARABIC
    }
}

interface AppStrings {
    val language: AppLanguage
    val appTitle: String
    val switchLanguageButtonLabel: String
    val scanningHeaderSubtitle: String
    val scanCompleteHeaderSubtitle: String
    val resultsSectionTitle: String
    val benefitTitle: String
    val deviceResultTitle: String
    val pendingStatus: String
    val doneStatus: String
    val warningStatus: String
    val outOfHundred: String
    val unavailable: String
    val yesCheck: String
    val no: String
    val basicOnly: String

    // Privacy & Controls
    val privacyCardTitle: String
    val cloudToggleTitle: String
    val cloudToggleSubtitle: String
    val wifiOnlyTitle: String
    val wifiOnlySubtitle: String
    val qualityPreferenceTitle: String

    // Actions
    val copyReport: String
    val reportCopied: String
    val rescan: String

    // Detail labels
    val labelOfficialName: String
    val labelModelCode: String
    val labelManufacturer: String
    val labelBrand: String
    val labelCodename: String
    val labelSoc: String
    val labelAndroidVersion: String
    val labelCpuCores: String
    val labelTotalRam: String
    val labelAvailableRam: String
    val labelAbi: String
    val labelVulkanSupport: String
    val labelVulkan11: String
    val labelGlesExtPack: String
    val labelComputeScore: String
    val labelInternetStatus: String
    val labelConnectionType: String
    val labelCloudProcessing: String
    val labelWifiGuard: String

    // Values
    val connected: String
    val disconnected: String
    val wifiUnmetered: String
    val mobileOrOffline: String
    val cloudEnabledByUser: String
    val cloudDisabledDefault: String
    val enabledCheck: String
    val disabled: String
    val vulkanUnsupported: String
    val cameraNoLenses: String
    val cameraManagerUnavailable: String
    val cameraAccessFailedPrefix: String
    val manualControlFlag: String

    fun stepTitle(step: ScanStepId): String
    fun stepScanningSubtitle(step: ScanStepId): String
    fun stepBenefitDescription(step: ScanStepId): String
    fun tierLabel(tier: DeviceTier): String
    fun tierSummary(tier: DeviceTier): String
    fun hardwareLevelLabel(level: CameraHardwareLevel): String
    fun facingLabel(facing: CameraFacing): String
    fun algorithmTitle(id: AlgorithmId): String
    fun executionTargetBadge(target: ExecutionTarget): String
    fun qualityLabel(preference: QualityPreference): String
    fun cloudStatusMessage(key: CloudStatusKey): String
    fun decisionReason(key: DecisionReasonKey): String

    fun coresCount(count: Int): String
    fun ramAndCoresSummary(ramGbFormatted: String, cores: Int): String
    fun camerasSummary(count: Int, highestLevel: String): String
    fun vulkanLevelValue(level: Int): String
    fun vulkan11SupportedSummary(): String
    fun vulkanLevelSummary(level: Int): String
    val glesSummary: String
    val cpuFallbackSummary: String
    val networkOffPrivacySummary: String
    val networkReadySummary: String
    val networkDeferredSummary: String
    fun localAlgorithmsSummary(localCount: Int, totalCount: Int): String
    fun lensTitle(cameraId: String, facing: CameraFacing): String
    fun lensMetrics(maxMp: String, aperture: String): String
    fun probeErrorText(error: CameraProbeError, detail: String?): String

    // Navigation & Image Lab
    val tabDeviceScan: String
    val tabImageLab: String
    val labTitle: String
    val labSubtitle: String
    val labEmptyTitle: String
    val labEmptyDescription: String
    val labPickPhoto: String
    val labAnotherPhoto: String
    val labDragHint: String
    val labBeforeLabel: String
    val labAfterLabel: String
    val labProcessing: String
    val labMetricsTitle: String
    val labSceneLabel: String
    val labNoiseReductionLabel: String
    val labDurationLabel: String
    val labBrightnessLabel: String
    val labTuningTitle: String
    val sliderChromaDenoise: String
    val sliderLumaDenoise: String
    val sliderClarity: String
    val sliderShadowLift: String
    val sliderVibrance: String
    val labApplyChanges: String
    val labSavePhoto: String
    val labSavedSuccess: String
    val labSavedError: String
    val labLoadingImage: String
    val labPickFromFiles: String
    val labNoImageSelected: String
    val labLoadErrorPrefix: String
    val labProcessErrorPrefix: String
    fun presetLabel(preset: EnhancementPreset): String
    fun sceneCategoryLabel(category: SceneCategory): String
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ARABIC -> ArabicFushaStrings
    AppLanguage.ENGLISH -> EnglishStrings
}

object ArabicFushaStrings : AppStrings {
    override val language = AppLanguage.ARABIC
    override val appTitle = "Liquid Glass Camera"
    override val switchLanguageButtonLabel = "English"
    override val scanningHeaderSubtitle = "جارٍ فحص إمكانيات جهازك..."
    override val scanCompleteHeaderSubtitle = "اكتمل فحص إمكانيات جهازك بنجاح"
    override val resultsSectionTitle = "نتائج الفحص (اضغط على أي عنصر لعرض التفاصيل)"
    override val benefitTitle = "ما فائدة هذا العنصر؟"
    override val deviceResultTitle = "نتيجة الفحص على جهازك:"
    override val pendingStatus = "في انتظار الفحص..."
    override val doneStatus = "تم الفحص بنجاح"
    override val warningStatus = "يحتاج إلى مراجعة"
    override val outOfHundred = "من 100"
    override val unavailable = "غير متوفر"
    override val yesCheck = "نعم ✓"
    override val no = "لا"
    override val basicOnly = "أساسية"

    override val privacyCardTitle = "إعدادات الخصوصية والمعالجة"
    override val cloudToggleTitle = "السماح بالمعالجة السحابية (اختياري)"
    override val cloudToggleSubtitle = "لن تُرفع أي صورة عبر الإنترنت إلا عند تفعيل هذا الخيار."
    override val wifiOnlyTitle = "استخدام شبكة Wi-Fi فقط"
    override val wifiOnlySubtitle = "لحماية حزمة بيانات الهاتف."
    override val qualityPreferenceTitle = "الأسلوب المفضل"

    override val copyReport = "نسخ تقرير الجهاز"
    override val reportCopied = "تم نسخ التقرير ✓"
    override val rescan = "إعادة الفحص"

    override val labelOfficialName = "الطراز الرسمي"
    override val labelModelCode = "رمز الطراز (Model)"
    override val labelManufacturer = "الشركة المصنعة"
    override val labelBrand = "العلامة التجارية"
    override val labelCodename = "الاسم الرمزي للجهاز"
    override val labelSoc = "المعالج (SoC)"
    override val labelAndroidVersion = "إصدار أندرويد"
    override val labelCpuCores = "عدد الأنوية"
    override val labelTotalRam = "إجمالي الذاكرة (RAM)"
    override val labelAvailableRam = "الذاكرة المتاحة حالياً"
    override val labelAbi = "معمارية المعالج"
    override val labelVulkanSupport = "دعم Vulkan"
    override val labelVulkan11 = "إصدار Vulkan 1.1+"
    override val labelGlesExtPack = "حزمة OpenGL ES المتقدمة"
    override val labelComputeScore = "تقييم الأداء والعتاد"
    override val labelInternetStatus = "حالة الاتصال بالإنترنت"
    override val labelConnectionType = "نوع الاتصال"
    override val labelCloudProcessing = "المعالجة السحابية"
    override val labelWifiGuard = "حماية البيانات (Wi-Fi فقط)"

    override val connected = "متصل"
    override val disconnected = "غير متصل"
    override val wifiUnmetered = "Wi-Fi (غير محدود)"
    override val mobileOrOffline = "بيانات الهاتف / غير متصل"
    override val cloudEnabledByUser = "مفعّلة بموافقتك"
    override val cloudDisabledDefault = "معطّلة افتراضياً"
    override val enabledCheck = "مفعّلة ✓"
    override val disabled = "غير مفعّلة"
    override val vulkanUnsupported = "غير مدعوم"
    override val cameraNoLenses = "لم يتم العثور على عدسات كاميرا في هذا الجهاز."
    override val cameraManagerUnavailable = "خدمة CameraManager غير متاحة على هذا الجهاز."
    override val cameraAccessFailedPrefix = "تعذرت قراءة خصائص الكاميرا"
    override val manualControlFlag = "تحكم يدوي"

    override fun stepTitle(step: ScanStepId): String = when (step) {
        ScanStepId.PROCESSOR_RAM -> "المعالج والذاكرة"
        ScanStepId.CAMERAS -> "الكاميرا والعدسات"
        ScanStepId.GPU_GRAPHICS -> "معالج الرسوميات (Vulkan)"
        ScanStepId.NETWORK_PRIVACY -> "الاتصال والخصوصية"
        ScanStepId.SMART_PLAN -> "خطة معالجة الصور"
    }

    override fun stepScanningSubtitle(step: ScanStepId): String = when (step) {
        ScanStepId.PROCESSOR_RAM -> "جارٍ فحص سرعة المعالج وسعة الذاكرة..."
        ScanStepId.CAMERAS -> "جارٍ فحص العدسات المتاحة عبر واجهة Camera2..."
        ScanStepId.GPU_GRAPHICS -> "جارٍ فحص دعم تسريع معالجة الصور..."
        ScanStepId.NETWORK_PRIVACY -> "جارٍ مراجعة نوع الشبكة وإعدادات الخصوصية..."
        ScanStepId.SMART_PLAN -> "جارٍ تحديد أنسب مسار لتشغيل كل خوارزمية..."
    }

    override fun stepBenefitDescription(step: ScanStepId): String = when (step) {
        ScanStepId.PROCESSOR_RAM ->
            "يُحدد قدرة الجهاز على معالجة الصور محلياً بسرعة واستقرار دون تباطؤ أو ارتفاع غير مرغوب في الحرارة."
        ScanStepId.CAMERAS ->
            "يُبيّن مدى سماح النظام للتطبيق بالتحكم المتقدم في المستشعر، مثل التصوير الخام (RAW) والتحكم اليدوي والتثبيت البصري (OIS)."
        ScanStepId.GPU_GRAPHICS ->
            "يساهم استخدام معالج الرسوميات في تسريع تقليل التشويش وتحسين الوضوح وتوازن الألوان بكفاءة أعلى في استهلاك الطاقة."
        ScanStepId.NETWORK_PRIVACY ->
            "لحماية خصوصيتك وحزمة البيانات: تبقى المعالجة السحابية معطّلة تلقائياً، ولا تعمل إلا بموافقتك الصريحة."
        ScanStepId.SMART_PLAN ->
            "يحوّل نتائج الفحص إلى خطة عملية واضحة تحدد الخوارزميات التي تعمل محلياً وتلك التي يمكن دعمها سحابياً."
    }

    override fun tierLabel(tier: DeviceTier): String = when (tier) {
        DeviceTier.ECONOMY -> "فئة اقتصادية"
        DeviceTier.MID_RANGE -> "فئة متوسطة"
        DeviceTier.UPPER_MID -> "فئة متوسطة عليا"
        DeviceTier.FLAGSHIP -> "فئة رائدة"
    }

    override fun tierSummary(tier: DeviceTier): String = when (tier) {
        DeviceTier.ECONOMY ->
            "تُشغَّل معالجة محلية خفيفة للحفاظ على السرعة، مع اقتراح المعالجة السحابية اختيارياً للصور الصعبة."
        DeviceTier.MID_RANGE ->
            "تُشغَّل معالجة ذكية متوازنة محلياً، مع خيار سحابي اختياري لتحسين الإضاءة المنخفضة والتنقية العميقة."
        DeviceTier.UPPER_MID ->
            "تعمل معظم خوارزميات التنقية والوضوح وتوازن الألوان محلياً بكفاءة عالية."
        DeviceTier.FLAGSHIP ->
            "يعمل خط المعالجة المتقدم محلياً بأعلى جودة وسرعة دون الحاجة غالباً إلى الإنترنت."
    }

    override fun hardwareLevelLabel(level: CameraHardwareLevel): String = when (level) {
        CameraHardwareLevel.UNKNOWN -> "غير معروف"
        CameraHardwareLevel.LEGACY -> "Legacy (أساسي)"
        CameraHardwareLevel.LIMITED -> "Limited (محدود)"
        CameraHardwareLevel.FULL -> "Full (كامل)"
        CameraHardwareLevel.LEVEL_3 -> "Level 3 (احترافي)"
        CameraHardwareLevel.EXTERNAL -> "External (خارجي)"
    }

    override fun facingLabel(facing: CameraFacing): String = when (facing) {
        CameraFacing.BACK -> "خلفية"
        CameraFacing.FRONT -> "أمامية"
        CameraFacing.EXTERNAL -> "خارجية"
        CameraFacing.UNKNOWN -> "غير معروفة"
    }

    override fun algorithmTitle(id: AlgorithmId): String = when (id) {
        AlgorithmId.LUMA_CHROMA_DENOISE -> "تقليل التشويش الذكي"
        AlgorithmId.EDGE_PRESERVING_CLARITY -> "تحسين الوضوح الطبيعي"
        AlgorithmId.ADAPTIVE_TONE_BALANCE -> "توازن الإضاءة والظلال"
        AlgorithmId.NATURAL_COLOR_CONTRAST -> "تعزيز تباين الألوان"
        AlgorithmId.MULTI_FRAME_LOW_LIGHT -> "دمج الإطارات الليلية (HDR/Night)"
        AlgorithmId.RAW_COMPUTATIONAL_PIPELINE -> "معالجة ملفات RAW الخام"
        AlgorithmId.DEEP_AI_DENOISE -> "التنقية العميقة بالذكاء الاصطناعي"
    }

    override fun executionTargetBadge(target: ExecutionTarget): String = when (target) {
        ExecutionTarget.ON_DEVICE_CPU -> "محلي • المعالج (CPU)"
        ExecutionTarget.ON_DEVICE_GPU -> "محلي • الرسوميات (GPU)"
        ExecutionTarget.CLOUD_OPTIONAL -> "سحابي • بموافقتك"
        ExecutionTarget.WAITING_FOR_WIFI -> "مؤجّل • ينتظر Wi-Fi"
        ExecutionTarget.WAITING_FOR_NETWORK -> "مؤجّل • لا يوجد اتصال"
        ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK -> "محلي بديل (السحابة معطّلة)"
        ExecutionTarget.UNSUPPORTED -> "غير مدعوم بالعتاد"
    }

    override fun qualityLabel(preference: QualityPreference): String = when (preference) {
        QualityPreference.FAST -> "سريع"
        QualityPreference.BALANCED -> "متوازن"
        QualityPreference.MAX_QUALITY -> "أعلى جودة"
    }

    override fun cloudStatusMessage(key: CloudStatusKey): String = when (key) {
        CloudStatusKey.DISABLED_BY_USER ->
            "المعالجة السحابية معطّلة (خصوصية كاملة دون استهلاك للإنترنت)."
        CloudStatusKey.NO_NETWORK ->
            "المعالجة السحابية مفعّلة، لكن لا يوجد اتصال حالياً — سيعتمد التطبيق على المعالجة المحلية."
        CloudStatusKey.WAITING_FOR_WIFI ->
            "المعالجة السحابية تنتظر اتصال Wi-Fi لحماية حزمة البيانات."
        CloudStatusKey.READY ->
            "المعالجة السحابية جاهزة للخوارزميات الثقيلة عند الحاجة."
    }

    override fun decisionReason(key: DecisionReasonKey): String = when (key) {
        DecisionReasonKey.DENOISE_GPU_LOCAL ->
            "يعمل محلياً عبر معالج الرسوميات لتقليل التشويش بسرعة دون استهلاك الإنترنت."
        DecisionReasonKey.DENOISE_CPU_LOCAL ->
            "يعمل محلياً بنسخة خفيفة على المعالج للحفاظ على سرعة الالتقاط."
        DecisionReasonKey.CLARITY_LOCAL ->
            "يعزز وضوح الحواف الحقيقية فقط دون هالات مزعجة وبشكل محلي بالكامل."
        DecisionReasonKey.TONE_BALANCE_LOCAL ->
            "يوازن الإضاءة والظلال محلياً لإخراج صورة نقية ومريحة للعين."
        DecisionReasonKey.COLOR_CONTRAST_LOCAL ->
            "يضبط تباين الألوان والتشبع الطبيعي لحظياً على الجهاز."
        DecisionReasonKey.MULTI_FRAME_LOCAL ->
            "يدعم جهازك دمج الإطارات محلياً لرفع جودة الإضاءة المنخفضة وتقليل التشويش."
        DecisionReasonKey.MULTI_FRAME_CLOUD_RECOMMENDED ->
            "لا تدعم الكاميرا الالتقاط المتتابع القوي — يمكن تحسين اللقطات الليلية سحابياً بموافقتك."
        DecisionReasonKey.MULTI_FRAME_OPTED_OUT ->
            "بناءً على اختيار المعالجة المحلية: سيُستخدم تحسين إضاءة فردي دون دمج ثقيل."
        DecisionReasonKey.RAW_UNSUPPORTED ->
            "لا يتيح النظام التصوير بصيغة RAW لتطبيقات الطرف الثالث — سيعتمد التطبيق على YUV/JPEG."
        DecisionReasonKey.RAW_LOCAL ->
            "يتيح المستشعر صيغة RAW عبر Camera2 لتحقيق تدرج لوني وتفاصيل أعلى محلياً."
        DecisionReasonKey.DEEP_AI_LOCAL ->
            "قدرة المعالج والذاكرة كافية لتشغيل نموذج تنقية ذكاء اصطناعي خفيف محلياً دون إنترنت."
        DecisionReasonKey.DEEP_AI_CLOUD_UPPER_MID_MAX ->
            "في وضع «أعلى جودة» يمكنك الاستعانة بالمعالجة السحابية لنموذج تنقية أعمق."
        DecisionReasonKey.DEEP_AI_CLOUD_RECOMMENDED ->
            "تُعد التنقية العميقة بالذكاء الاصطناعي عبئاً مرتفعاً على العتاد — يُفضّل تشغيلها سحابياً بموافقتك."
        DecisionReasonKey.DEEP_AI_OPTED_OUT ->
            "نظراً إلى تعطيل المعالجة السحابية، سيستخدم التطبيق تنقية محلية متوازنة."
        DecisionReasonKey.CLOUD_WAITING_FOR_NETWORK ->
            "لا يوجد اتصال بالإنترنت حالياً — سيعمل التطبيق محلياً إلى حين توفر اتصال."
        DecisionReasonKey.CLOUD_WAITING_FOR_WIFI ->
            "خيار «Wi-Fi فقط» مفعّل لحماية حزمة البيانات — سيعمل التطبيق محلياً مؤقتاً."
    }

    override fun coresCount(count: Int) = "$count أنوية"
    override fun ramAndCoresSummary(ramGbFormatted: String, cores: Int) =
        "$ramGbFormatted رام • $cores أنوية"
    override fun camerasSummary(count: Int, highestLevel: String) =
        if (count == 0) cameraNoLenses else "$count عدسات • أعلى مستوى $highestLevel"
    override fun vulkanLevelValue(level: Int) = "متاح (Level $level)"
    override fun vulkan11SupportedSummary() = "يدعم Vulkan 1.1+ (ممتاز)"
    override fun vulkanLevelSummary(level: Int) = "يدعم Vulkan L$level"
    override val glesSummary = "يدعم OpenGL ES المتقدم"
    override val cpuFallbackSummary = "يعتمد على المعالج (CPU)"
    override val networkOffPrivacySummary = "المعالجة السحابية معطّلة (خصوصية كاملة)"
    override val networkReadySummary = "المعالجة السحابية جاهزة بموافقتك"
    override val networkDeferredSummary = "المعالجة السحابية مؤجّلة بانتظار اتصال مناسب"
    override fun localAlgorithmsSummary(localCount: Int, totalCount: Int) =
        "$localCount من $totalCount خوارزميات تعمل محلياً"
    override fun lensTitle(cameraId: String, facing: CameraFacing) =
        "عدسة ID $cameraId • ${facingLabel(facing)}"
    override fun lensMetrics(maxMp: String, aperture: String) =
        "الدقة القصوى: $maxMp • فتحة العدسة: $aperture"
    override fun probeErrorText(error: CameraProbeError, detail: String?): String {
        val base = when (error) {
            CameraProbeError.MANAGER_UNAVAILABLE -> cameraManagerUnavailable
            CameraProbeError.ACCESS_FAILED -> cameraAccessFailedPrefix
        }
        return if (!detail.isNullOrBlank()) "$base: $detail" else base
    }

    override val tabDeviceScan = "فحص الجهاز"
    override val tabImageLab = "مختبر الصور"
    override val labTitle = "مختبر معالجة الصور"
    override val labSubtitle = "اختبر خوارزميات التنقية والوضوح وتوازن الألوان على صورك"
    override val labEmptyTitle = "اختر صورة للتجربة"
    override val labEmptyDescription = "لا يحتاج التطبيق إلى إذن تخزين؛ تُفتح الصورة مباشرة عبر منتقي الصور الآمن في أندرويد وتُعالج محلياً بالكامل على جهازك."
    override val labPickPhoto = "اختيار صورة من المعرض"
    override val labAnotherPhoto = "صورة أخرى"
    override val labDragHint = "اسحب الخط الأبيض يميناً ويساراً للمقارنة بين الأصل والمعالجة"
    override val labBeforeLabel = "قبل"
    override val labAfterLabel = "بعد"
    override val labProcessing = "جارٍ معالجة الصورة محلياً..."
    override val labMetricsTitle = "ملخص نتيجة المعالجة"
    override val labSceneLabel = "نوع المشهد"
    override val labNoiseReductionLabel = "تقليل التشويش"
    override val labDurationLabel = "زمن المعالجة"
    override val labBrightnessLabel = "متوسط الإضاءة (قبل ← بعد)"
    override val labTuningTitle = "ضبط دقيق للخوارزميات"
    override val sliderChromaDenoise = "تقليل التشويش اللوني"
    override val sliderLumaDenoise = "تقليل التشويش الضوئي"
    override val sliderClarity = "تحسين الوضوح الطبيعي"
    override val sliderShadowLift = "إبراز الظلال برفق"
    override val sliderVibrance = "تباين الألوان الطبيعي (مع حماية البشرة)"
    override val labApplyChanges = "تطبيق التعديلات"
    override val labSavePhoto = "حفظ الصورة المحسّنة"
    override val labSavedSuccess = "تم حفظ الصورة في المعرض (Pictures/LiquidGlassCamera) ✓"
    override val labSavedError = "تعذر حفظ الصورة، يرجى المحاولة مرة أخرى."
    override val labLoadingImage = "جارٍ تحميل الصورة وتهيئتها للمعالجة..."
    override val labPickFromFiles = "الاختيار من مدير الملفات"
    override val labNoImageSelected = "لم يتم استلام أي صورة من المعرض، يمكنك المحاولة عبر مدير الملفات."
    override val labLoadErrorPrefix = "تعذر تحميل الصورة"
    override val labProcessErrorPrefix = "تعذر إتمام معالجة الصورة"

    override fun presetLabel(preset: EnhancementPreset): String = when (preset) {
        EnhancementPreset.AUTO_ADAPTIVE -> "تلقائي ذكي"
        EnhancementPreset.NATURAL_BALANCED -> "طبيعي متوازن"
        EnhancementPreset.LOW_LIGHT_CLEAN -> "إضاءة منخفضة"
        EnhancementPreset.HIGH_CLARITY -> "وضوح عالٍ"
        EnhancementPreset.CUSTOM -> "مخصّص"
    }

    override fun sceneCategoryLabel(category: SceneCategory): String = when (category) {
        SceneCategory.LOW_LIGHT -> "إضاءة منخفضة"
        SceneCategory.BACKLIT_HIGH_CONTRAST -> "تباين عالٍ"
        SceneCategory.FLAT_HAZY -> "إضاءة باهتة"
        SceneCategory.BALANCED_DAYLIGHT -> "متوازن"
    }
}

object EnglishStrings : AppStrings {
    override val language = AppLanguage.ENGLISH
    override val appTitle = "Liquid Glass Camera"
    override val switchLanguageButtonLabel = "العربية"
    override val scanningHeaderSubtitle = "Inspecting your device capabilities..."
    override val scanCompleteHeaderSubtitle = "Device capability scan complete"
    override val resultsSectionTitle = "Scan results (tap any item for details)"
    override val benefitTitle = "Why does this matter?"
    override val deviceResultTitle = "Scan result on your device:"
    override val pendingStatus = "Waiting..."
    override val doneStatus = "Completed"
    override val warningStatus = "Needs review"
    override val outOfHundred = "of 100"
    override val unavailable = "Unavailable"
    override val yesCheck = "Yes ✓"
    override val no = "No"
    override val basicOnly = "Basic"

    override val privacyCardTitle = "Privacy & Processing Settings"
    override val cloudToggleTitle = "Allow cloud processing (optional)"
    override val cloudToggleSubtitle = "No photo is ever uploaded unless you explicitly enable this option."
    override val wifiOnlyTitle = "Wi-Fi only"
    override val wifiOnlySubtitle = "Protects your mobile data plan."
    override val qualityPreferenceTitle = "Preferred mode"

    override val copyReport = "Copy Device Report"
    override val reportCopied = "Report Copied ✓"
    override val rescan = "Rescan"

    override val labelOfficialName = "Official Model Name"
    override val labelModelCode = "Model Code (Build.MODEL)"
    override val labelManufacturer = "Manufacturer"
    override val labelBrand = "Brand"
    override val labelCodename = "Device Codename"
    override val labelSoc = "Processor (SoC)"
    override val labelAndroidVersion = "Android Version"
    override val labelCpuCores = "CPU Cores"
    override val labelTotalRam = "Total RAM"
    override val labelAvailableRam = "Available RAM"
    override val labelAbi = "CPU Architecture"
    override val labelVulkanSupport = "Vulkan Support"
    override val labelVulkan11 = "Vulkan 1.1+"
    override val labelGlesExtPack = "OpenGL ES Ext Pack"
    override val labelComputeScore = "Hardware Compute Score"
    override val labelInternetStatus = "Internet Status"
    override val labelConnectionType = "Connection Type"
    override val labelCloudProcessing = "Cloud Processing"
    override val labelWifiGuard = "Data Guard (Wi-Fi Only)"

    override val connected = "Connected"
    override val disconnected = "Disconnected"
    override val wifiUnmetered = "Wi-Fi (Unmetered)"
    override val mobileOrOffline = "Mobile Data / Offline"
    override val cloudEnabledByUser = "Enabled by you"
    override val cloudDisabledDefault = "Disabled by default"
    override val enabledCheck = "Enabled ✓"
    override val disabled = "Disabled"
    override val vulkanUnsupported = "Not supported"
    override val cameraNoLenses = "No camera lenses were detected on this device."
    override val cameraManagerUnavailable = "CameraManager is unavailable on this device."
    override val cameraAccessFailedPrefix = "Failed to read camera characteristics"
    override val manualControlFlag = "Manual"

    override fun stepTitle(step: ScanStepId): String = when (step) {
        ScanStepId.PROCESSOR_RAM -> "Processor & Memory"
        ScanStepId.CAMERAS -> "Cameras & Lenses"
        ScanStepId.GPU_GRAPHICS -> "Graphics (Vulkan)"
        ScanStepId.NETWORK_PRIVACY -> "Network & Privacy"
        ScanStepId.SMART_PLAN -> "Processing Plan"
    }

    override fun stepScanningSubtitle(step: ScanStepId): String = when (step) {
        ScanStepId.PROCESSOR_RAM -> "Checking processor speed and memory capacity..."
        ScanStepId.CAMERAS -> "Inspecting available lenses via Camera2..."
        ScanStepId.GPU_GRAPHICS -> "Checking GPU acceleration support..."
        ScanStepId.NETWORK_PRIVACY -> "Reviewing network status and privacy controls..."
        ScanStepId.SMART_PLAN -> "Building the optimal plan for each algorithm..."
    }

    override fun stepBenefitDescription(step: ScanStepId): String = when (step) {
        ScanStepId.PROCESSOR_RAM ->
            "Determines how quickly and smoothly your phone can process photos locally without lag or excessive heat."
        ScanStepId.CAMERAS ->
            "Shows how much advanced sensor access the system exposes, such as RAW capture, manual controls, and optical stabilization (OIS)."
        ScanStepId.GPU_GRAPHICS ->
            "GPU acceleration speeds up noise reduction, clarity, and color balancing while improving battery efficiency."
        ScanStepId.NETWORK_PRIVACY ->
            "To protect your privacy and mobile data, cloud processing stays off by default and only runs with your explicit permission."
        ScanStepId.SMART_PLAN ->
            "Translates hardware results into a clear plan showing which algorithms run on-device and which can optionally use the cloud."
    }

    override fun tierLabel(tier: DeviceTier): String = when (tier) {
        DeviceTier.ECONOMY -> "Economy Tier"
        DeviceTier.MID_RANGE -> "Mid-Range Tier"
        DeviceTier.UPPER_MID -> "Upper Mid-Range"
        DeviceTier.FLAGSHIP -> "Flagship Tier"
    }

    override fun tierSummary(tier: DeviceTier): String = when (tier) {
        DeviceTier.ECONOMY ->
            "Lightweight on-device processing keeps capture fast, with optional cloud enhancement for challenging shots."
        DeviceTier.MID_RANGE ->
            "Balanced on-device processing, with optional cloud support for low-light and deep denoising."
        DeviceTier.UPPER_MID ->
            "Most denoising, clarity, and natural color balancing algorithms run efficiently on-device."
        DeviceTier.FLAGSHIP ->
            "The full advanced processing pipeline runs locally at high speed with rarely any need for the cloud."
    }

    override fun hardwareLevelLabel(level: CameraHardwareLevel): String = when (level) {
        CameraHardwareLevel.UNKNOWN -> "Unknown"
        CameraHardwareLevel.LEGACY -> "Legacy (Basic)"
        CameraHardwareLevel.LIMITED -> "Limited"
        CameraHardwareLevel.FULL -> "Full"
        CameraHardwareLevel.LEVEL_3 -> "Level 3 (Pro)"
        CameraHardwareLevel.EXTERNAL -> "External"
    }

    override fun facingLabel(facing: CameraFacing): String = when (facing) {
        CameraFacing.BACK -> "Rear"
        CameraFacing.FRONT -> "Front"
        CameraFacing.EXTERNAL -> "External"
        CameraFacing.UNKNOWN -> "Unknown"
    }

    override fun algorithmTitle(id: AlgorithmId): String = when (id) {
        AlgorithmId.LUMA_CHROMA_DENOISE -> "Smart Noise Reduction"
        AlgorithmId.EDGE_PRESERVING_CLARITY -> "Natural Clarity"
        AlgorithmId.ADAPTIVE_TONE_BALANCE -> "Tone & Shadow Balance"
        AlgorithmId.NATURAL_COLOR_CONTRAST -> "Natural Color Contrast"
        AlgorithmId.MULTI_FRAME_LOW_LIGHT -> "Multi-Frame Low Light (HDR/Night)"
        AlgorithmId.RAW_COMPUTATIONAL_PIPELINE -> "RAW Computational Pipeline"
        AlgorithmId.DEEP_AI_DENOISE -> "Deep AI Denoising"
    }

    override fun executionTargetBadge(target: ExecutionTarget): String = when (target) {
        ExecutionTarget.ON_DEVICE_CPU -> "Local • CPU"
        ExecutionTarget.ON_DEVICE_GPU -> "Local • GPU"
        ExecutionTarget.CLOUD_OPTIONAL -> "Cloud • Opt-In"
        ExecutionTarget.WAITING_FOR_WIFI -> "Deferred • Wi-Fi"
        ExecutionTarget.WAITING_FOR_NETWORK -> "Deferred • Offline"
        ExecutionTarget.OPTED_OUT_LOCAL_FALLBACK -> "Local Fallback"
        ExecutionTarget.UNSUPPORTED -> "Unsupported"
    }

    override fun qualityLabel(preference: QualityPreference): String = when (preference) {
        QualityPreference.FAST -> "Fast"
        QualityPreference.BALANCED -> "Balanced"
        QualityPreference.MAX_QUALITY -> "Max Quality"
    }

    override fun cloudStatusMessage(key: CloudStatusKey): String = when (key) {
        CloudStatusKey.DISABLED_BY_USER ->
            "Cloud processing is off (full privacy and zero data usage)."
        CloudStatusKey.NO_NETWORK ->
            "Cloud processing is enabled, but you are offline — on-device processing will be used."
        CloudStatusKey.WAITING_FOR_WIFI ->
            "Cloud processing is waiting for Wi-Fi to protect your mobile data plan."
        CloudStatusKey.READY ->
            "Cloud processing is ready for heavy algorithms when needed."
    }

    override fun decisionReason(key: DecisionReasonKey): String = when (key) {
        DecisionReasonKey.DENOISE_GPU_LOCAL ->
            "Runs locally on the GPU to reduce noise quickly without using internet data."
        DecisionReasonKey.DENOISE_CPU_LOCAL ->
            "Runs a lightweight local CPU pass to keep capture responsive."
        DecisionReasonKey.CLARITY_LOCAL ->
            "Enhances real edges only without harsh halos, fully on-device."
        DecisionReasonKey.TONE_BALANCE_LOCAL ->
            "Balances highlights and shadows locally for clean, eye-friendly exposure."
        DecisionReasonKey.COLOR_CONTRAST_LOCAL ->
            "Applies natural contrast and vibrance in real time on the device."
        DecisionReasonKey.MULTI_FRAME_LOCAL ->
            "Your device supports local multi-frame blending for cleaner low-light shots."
        DecisionReasonKey.MULTI_FRAME_CLOUD_RECOMMENDED ->
            "Strong burst capture is unavailable — low-light shots can optionally use the cloud."
        DecisionReasonKey.MULTI_FRAME_OPTED_OUT ->
            "Using local single-frame enhancement because cloud processing is turned off."
        DecisionReasonKey.RAW_UNSUPPORTED ->
            "RAW capture is not exposed to third-party apps on this device — using YUV/JPEG instead."
        DecisionReasonKey.RAW_LOCAL ->
            "RAW is available via Camera2 for richer tones and detail locally."
        DecisionReasonKey.DEEP_AI_LOCAL ->
            "Processor and memory are strong enough to run a lightweight AI denoiser locally."
        DecisionReasonKey.DEEP_AI_CLOUD_UPPER_MID_MAX ->
            "In Max Quality mode, you can optionally use the cloud for deeper AI denoising."
        DecisionReasonKey.DEEP_AI_CLOUD_RECOMMENDED ->
            "Deep AI denoising is heavy for this hardware — optional cloud processing is recommended."
        DecisionReasonKey.DEEP_AI_OPTED_OUT ->
            "Cloud processing is turned off, so a balanced local denoiser will be used."
        DecisionReasonKey.CLOUD_WAITING_FOR_NETWORK ->
            "No internet connection right now — processing stays local until reconnected."
        DecisionReasonKey.CLOUD_WAITING_FOR_WIFI ->
            "Wi-Fi only is enabled to save mobile data — processing stays local for now."
    }

    override fun coresCount(count: Int) = "$count cores"
    override fun ramAndCoresSummary(ramGbFormatted: String, cores: Int) =
        "$ramGbFormatted RAM • $cores cores"
    override fun camerasSummary(count: Int, highestLevel: String) =
        if (count == 0) cameraNoLenses else "$count lenses • Highest $highestLevel"
    override fun vulkanLevelValue(level: Int) = "Available (Level $level)"
    override fun vulkan11SupportedSummary() = "Vulkan 1.1+ supported (Excellent)"
    override fun vulkanLevelSummary(level: Int) = "Vulkan L$level supported"
    override val glesSummary = "Advanced OpenGL ES supported"
    override val cpuFallbackSummary = "CPU fallback mode"
    override val networkOffPrivacySummary = "Cloud disabled (full privacy)"
    override val networkReadySummary = "Cloud ready (with your consent)"
    override val networkDeferredSummary = "Cloud deferred (waiting for suitable network)"
    override fun localAlgorithmsSummary(localCount: Int, totalCount: Int) =
        "$localCount of $totalCount algorithms run locally"
    override fun lensTitle(cameraId: String, facing: CameraFacing) =
        "Lens ID $cameraId • ${facingLabel(facing)}"
    override fun lensMetrics(maxMp: String, aperture: String) =
        "Max resolution: $maxMp • Aperture: $aperture"
    override fun probeErrorText(error: CameraProbeError, detail: String?): String {
        val base = when (error) {
            CameraProbeError.MANAGER_UNAVAILABLE -> cameraManagerUnavailable
            CameraProbeError.ACCESS_FAILED -> cameraAccessFailedPrefix
        }
        return if (!detail.isNullOrBlank()) "$base: $detail" else base
    }

    override val tabDeviceScan = "Device Scan"
    override val tabImageLab = "Photo Lab"
    override val labTitle = "Image Processing Lab"
    override val labSubtitle = "Test denoising, clarity, and natural tone algorithms on your photos"
    override val labEmptyTitle = "Choose a photo to test"
    override val labEmptyDescription = "No storage permission needed — photos open via the secure Android Photo Picker and are processed 100% locally on your device."
    override val labPickPhoto = "Pick Photo from Gallery"
    override val labAnotherPhoto = "Another Photo"
    override val labDragHint = "Drag the white divider left or right to compare Before & After"
    override val labBeforeLabel = "Before"
    override val labAfterLabel = "After"
    override val labProcessing = "Processing locally..."
    override val labMetricsTitle = "Processing Summary"
    override val labSceneLabel = "Scene"
    override val labNoiseReductionLabel = "Noise Reduced"
    override val labDurationLabel = "Time"
    override val labBrightnessLabel = "Average brightness (before → after)"
    override val labTuningTitle = "Fine-Tune Algorithms"
    override val sliderChromaDenoise = "Chroma Noise Reduction"
    override val sliderLumaDenoise = "Luma Noise Reduction"
    override val sliderClarity = "Natural Clarity"
    override val sliderShadowLift = "Soft Shadow Lift"
    override val sliderVibrance = "Natural Vibrance (skin-safe)"
    override val labApplyChanges = "Apply Changes"
    override val labSavePhoto = "Save Enhanced Photo"
    override val labSavedSuccess = "Saved to Gallery (Pictures/LiquidGlassCamera) ✓"
    override val labSavedError = "Could not save the photo. Please try again."
    override val labLoadingImage = "Loading and preparing photo..."
    override val labPickFromFiles = "Choose from Files"
    override val labNoImageSelected = "No photo was returned by the picker. You can try choosing from Files."
    override val labLoadErrorPrefix = "Failed to load image"
    override val labProcessErrorPrefix = "Image processing failed"

    override fun presetLabel(preset: EnhancementPreset): String = when (preset) {
        EnhancementPreset.AUTO_ADAPTIVE -> "Auto Smart"
        EnhancementPreset.NATURAL_BALANCED -> "Natural"
        EnhancementPreset.LOW_LIGHT_CLEAN -> "Low Light"
        EnhancementPreset.HIGH_CLARITY -> "High Clarity"
        EnhancementPreset.CUSTOM -> "Custom"
    }

    override fun sceneCategoryLabel(category: SceneCategory): String = when (category) {
        SceneCategory.LOW_LIGHT -> "Low Light"
        SceneCategory.BACKLIT_HIGH_CONTRAST -> "High Contrast"
        SceneCategory.FLAT_HAZY -> "Flat / Hazy"
        SceneCategory.BALANCED_DAYLIGHT -> "Balanced"
    }
}
