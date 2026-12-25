package com.liquidglass.camera.core.policy

import com.liquidglass.camera.core.capability.DeviceTier

enum class AlgorithmId(
    val titleAr: String,
    val descriptionAr: String
) {
    LUMA_CHROMA_DENOISE(
        titleAr = "تقليل التشويش الذكي",
        descriptionAr = "تنقية الحبيبات وتشويش الألوان مع الحفاظ على التفاصيل الدقيقة."
    ),
    EDGE_PRESERVING_CLARITY(
        titleAr = "تحسين الوضوح الطبيعي",
        descriptionAr = "إبراز الحواف الحقيقية فقط بدون هالات بيضاء أو حدة مزعجة."
    ),
    ADAPTIVE_TONE_BALANCE(
        titleAr = "توازن الإضاءة والظلال",
        descriptionAr = "تحسين المناطق المظلمة والسطوع الزائد لتكون الإضاءة مريحة للعين."
    ),
    NATURAL_COLOR_CONTRAST(
        titleAr = "تعزيز تباين الألوان",
        descriptionAr = "تباين وألوان حيوية لكن طبيعية بعيداً عن التشبع المبالغ فيه."
    ),
    MULTI_FRAME_LOW_LIGHT(
        titleAr = "دمج الإطارات الليلية (HDR/Night)",
        descriptionAr = "دمج أكثر من لقطة لتقليل النويز الليلي ورفع الديناميك رينج."
    ),
    RAW_COMPUTATIONAL_PIPELINE(
        titleAr = "معالجة ملفات RAW الخام",
        descriptionAr = "الاستفادة من بيانات الحساس الخام لأقصى دقة وتدرج لوني."
    ),
    DEEP_AI_DENOISE(
        titleAr = "التنقية العميقة بالذكاء الاصطناعي",
        descriptionAr = "نموذج AI متقدم لاستعادة التفاصيل في الصور الصعبة جداً."
    )
}

enum class ExecutionTarget(val badgeAr: String) {
    ON_DEVICE_CPU("محلي • المعالج (CPU)"),
    ON_DEVICE_GPU("محلي • الرسوميات (GPU)"),
    CLOUD_OPTIONAL("سحابي • بموافقتك"),
    WAITING_FOR_WIFI("مؤجّل • ينتظر Wi-Fi"),
    WAITING_FOR_NETWORK("مؤجّل • لا يوجد اتصال"),
    OPTED_OUT_LOCAL_FALLBACK("محلي بديل (السحابة مغلقة)"),
    UNSUPPORTED("غير مدعوم بالعتاد")
}

enum class QualityPreference(val labelAr: String) {
    FAST("سريع"),
    BALANCED("متوازن"),
    MAX_QUALITY("أعلى جودة")
}

data class UserProcessingPreferences(
    val cloudProcessingEnabled: Boolean = false,
    val wifiOnlyForCloud: Boolean = true,
    val qualityPreference: QualityPreference = QualityPreference.BALANCED
)

data class AlgorithmDecision(
    val algorithm: AlgorithmId,
    val target: ExecutionTarget,
    val reasonAr: String
)

data class ProcessingPlan(
    val tier: DeviceTier,
    val totalScore: Int,
    val cameraScore: Int,
    val computeScore: Int,
    val cloudAllowedNow: Boolean,
    val cloudStatusSummaryAr: String,
    val decisions: List<AlgorithmDecision>
)
