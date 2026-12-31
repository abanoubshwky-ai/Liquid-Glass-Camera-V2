package com.liquidglass.camera.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.liquidglass.camera.ui.i18n.AppLanguage
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val badgeAr: String,
    val badgeEn: String,
    val titleAr: String,
    val titleEn: String,
    val descAr: String,
    val descEn: String,
    val accentA: Color,
    val accentB: Color,
    val symbol: String
)

private val ONBOARDING_PAGES = listOf(
    OnboardingPage(
        badgeAr = "تصميم زجاجي سائل",
        badgeEn = "Liquid Glass UI",
        titleAr = "كاميرا بتجربة عدسة حقيقية",
        titleEn = "A Lens-Inspired Glass Experience",
        descAr = "أشرطة شفافة تحاكي انكسار الضوء في العدسة، وحركة زجاجية انسيابية حول كل زر ووضع تصوير.",
        descEn = "Translucent refractive glass bars and smooth oval glass highlights that respond to every touch.",
        accentA = Color(0xFF38BDF8),
        accentB = Color(0xFFE11D48),
        symbol = "◎"
    ),
    OnboardingPage(
        badgeAr = "أوضاع متكاملة",
        badgeEn = "All Real Modes",
        titleAr = "ليلي، احترافي، بورتريه وفيديو",
        titleEn = "Night, Pro, Portrait & Video",
        descAr = "تحكّم كامل في الإضاءة والألوان والتباين والحدة وتقليل التشويش، مع فلاش شاشة بيضاوي للكاميرا الأمامية وتحكّم مرن في التكبير والعدسات.",
        descEn = "Full exposure, color, contrast, sharpness & denoise tools, oval front screen flash, and wide lens zoom control.",
        accentA = Color(0xFFA78BFA),
        accentB = Color(0xFF22D3EE),
        symbol = "✦"
    ),
    OnboardingPage(
        badgeAr = "مختبر صور ذكي",
        badgeEn = "Smart Photo Lab",
        titleAr = "يقيّم الصورة ويقترح التحسينات",
        titleEn = "Know What Your Photo Needs",
        descAr = "يفحص المختبر الإضاءة والتشويش والوضوح والألوان؛ فإن كانت الصورة متوازنة أخبرك بذلك، وإن احتاجت إلى تحسين أوضح لك مواضع التعديل.",
        descEn = "Analyzes lighting, noise, sharpness, and color—telling you if a shot is already clean or needs targeted tuning.",
        accentA = Color(0xFF34D399),
        accentB = Color(0xFF38BDF8),
        symbol = "◈"
    )
)

@Composable
fun OnboardingScreen(
    language: AppLanguage,
    onFinish: () -> Unit
) {
    val isArabic = language == AppLanguage.ARABIC
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGES.size })
    val scope = rememberCoroutineScope()
    val page = ONBOARDING_PAGES[pagerState.currentPage]

    val infiniteTransition = rememberInfiniteTransition(label = "onboardingGlass")
    val orbScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbScale"
    )
    val glowOffset by infiniteTransition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowOffset"
    )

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
                    .size(280.dp)
                    .align(Alignment.TopCenter)
                    .offset(x = glowOffset.dp, y = 70.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                page.accentA.copy(alpha = 0.34f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .align(Alignment.Center)
                    .offset(x = (-glowOffset).dp, y = (-30).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                page.accentB.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    val skipInteraction = remember { MutableInteractionSource() }
                    val skipPressed by skipInteraction.collectIsPressedAsState()
                    val skipScale by animateFloatAsState(
                        targetValue = if (skipPressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                        label = "skipScale"
                    )
                    Surface(
                        modifier = Modifier
                            .scale(skipScale)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = skipInteraction,
                                indication = null,
                                onClick = onFinish
                            ),
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = if (skipPressed) 0.22f else 0.10f),
                        border = BorderStroke(
                            1.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.50f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            )
                        )
                    ) {
                        Text(
                            text = if (isArabic) "تخطٍ" else "Skip",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { index ->
                    val activePage = ONBOARDING_PAGES[index]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(190.dp)
                                .scale(orbScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            activePage.accentA.copy(alpha = 0.35f),
                                            Color.White.copy(alpha = 0.10f),
                                            Color(0xFF0A1220).copy(alpha = 0.65f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.72f),
                                            activePage.accentA.copy(alpha = 0.45f),
                                            activePage.accentB.copy(alpha = 0.45f),
                                            Color.White.copy(alpha = 0.25f)
                                        )
                                    ),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(128.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.24f),
                                                Color.Transparent,
                                                activePage.accentB.copy(alpha = 0.20f)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = Color.White.copy(alpha = 0.32f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activePage.symbol,
                                    color = Color.White,
                                    fontSize = 46.sp,
                                    fontWeight = FontWeight.Light
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
                        ) {
                            Text(
                                text = if (isArabic) activePage.badgeAr else activePage.badgeEn,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (isArabic) activePage.titleAr else activePage.titleEn,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (isArabic) activePage.descAr else activePage.descEn,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ONBOARDING_PAGES.indices.forEach { idx ->
                            val selected = idx == pagerState.currentPage
                            val width by animateDpAsState(
                                targetValue = if (selected) 28.dp else 8.dp,
                                animationSpec = spring(dampingRatio = 0.72f),
                                label = "dotWidth"
                            )
                            Box(
                                modifier = Modifier
                                    .width(width)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (selected) Color.White else Color.White.copy(alpha = 0.28f)
                                    )
                            )
                        }
                    }

                    val nextInteraction = remember { MutableInteractionSource() }
                    val nextPressed by nextInteraction.collectIsPressedAsState()
                    val nextScale by animateFloatAsState(
                        targetValue = if (nextPressed) 0.93f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
                        label = "nextScale"
                    )
                    val isLast = pagerState.currentPage == ONBOARDING_PAGES.lastIndex

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(nextScale)
                            .clip(RoundedCornerShape(50))
                            .clickable(
                                interactionSource = nextInteraction,
                                indication = null
                            ) {
                                if (isLast) {
                                    onFinish()
                                } else {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                            },
                        shape = RoundedCornerShape(50),
                        color = if (nextPressed) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.75f),
                                    page.accentA.copy(alpha = 0.55f),
                                    page.accentB.copy(alpha = 0.55f)
                                )
                            )
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 15.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    isLast && isArabic -> "ابدأ التصوير الآن"
                                    isLast -> "Start Shooting"
                                    isArabic -> "التالي"
                                    else -> "Next"
                                },
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}
