package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChispaRed
import com.example.ui.theme.ChispaRedBright
import com.example.ui.theme.ChispaRedDark
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.MontserratFontFamily
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.VipGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pantalla de carga inicial cinematográfica de CHISPA con logotipo vectorial animado,
 * halo radial carmesí, estela luminosa de carga y transición suave al catálogo.
 */
@Composable
fun ChispaSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMs: Long = 1650L
) {
    val emblemScale = remember { Animatable(0.68f) }
    val emblemAlpha = remember { Animatable(0f) }
    val pulseRing = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkOffsetPx = remember { Animatable(36f) }
    val taglineAlpha = remember { Animatable(0f) }
    val beamProgress = remember { Animatable(0f) }
    val spotlightIntensity = remember { Animatable(0.15f) }

    LaunchedEffect(Unit) {
        launch {
            spotlightIntensity.animateTo(
                targetValue = 0.42f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
        launch {
            emblemAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
        launch {
            pulseRing.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = LinearOutSlowInEasing)
            )
        }
        launch {
            delay(180L)
            launch {
                wordmarkAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
                )
            }
            launch {
                wordmarkOffsetPx.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
        }
        launch {
            delay(360L)
            taglineAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(380L)
            beamProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1120, easing = LinearOutSlowInEasing)
            )
        }

        delay(holdDurationMs)
        onFinished()
    }

    val logoDescription = stringResource(R.string.splash_logo_description)
    val tagline = stringResource(R.string.splash_tagline)
    val loadingStatus = stringResource(R.string.splash_loading_status)
    val footerMotto = stringResource(R.string.splash_footer_motto)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawBehind {
                // Cinema projector radial spotlight behind the emblem
                val center = Offset(size.width * 0.5f, size.height * 0.45f)
                val glowRadius = size.minDimension * 0.72f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ChispaRed.copy(alpha = spotlightIntensity.value),
                            ChispaRedDark.copy(alpha = spotlightIntensity.value * 0.35f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    center = center,
                    radius = glowRadius
                )

                // Subtle 9:16 vertical cinema frame hairline
                val frameWidth = (size.minDimension * 0.78f).coerceAtMost(size.width * 0.88f)
                val frameHeight = (frameWidth * (16f / 9f)).coerceAtMost(size.height * 0.82f)
                val frameLeft = (size.width - frameWidth) / 2f
                val frameTop = (size.height - frameHeight) / 2f
                drawRoundRect(
                    color = NoirBorder.copy(alpha = 0.28f * emblemAlpha.value),
                    topLeft = Offset(frameLeft, frameTop),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = CornerRadius(48f, 48f),
                    style = Stroke(width = 1.5f)
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("chispa_splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            // Animated CHISPA Emblem + Expanding Spark Ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(136.dp)
                    .semantics { contentDescription = logoDescription }
                    .testTag("chispa_splash_logo")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ringRadius = (size.minDimension * 0.32f) + (size.minDimension * 0.18f * pulseRing.value)
                    val ringAlpha = (1f - pulseRing.value).coerceIn(0f, 1f) * 0.55f
                    if (ringAlpha > 0.01f) {
                        drawCircle(
                            color = ChispaRedBright.copy(alpha = ringAlpha),
                            radius = ringRadius,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }

                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        1.5.dp,
                        Brush.linearGradient(
                            listOf(
                                CrispWhite.copy(alpha = 0.48f),
                                VipGold.copy(alpha = 0.35f),
                                ChispaRedBright.copy(alpha = 0.6f)
                            )
                        )
                    ),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .size(84.dp)
                        .scale(emblemScale.value)
                        .alpha(emblemAlpha.value)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(ChispaRedBright, ChispaRed, ChispaRedDark)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        // Crisp custom CHISPA Spark/Bolt emblem
                        Canvas(modifier = Modifier.size(44.dp)) {
                            val w = size.width
                            val h = size.height
                            val boltPath = Path().apply {
                                moveTo(w * 0.58f, h * 0.06f)
                                lineTo(w * 0.18f, h * 0.54f)
                                lineTo(w * 0.48f, h * 0.54f)
                                lineTo(w * 0.40f, h * 0.94f)
                                lineTo(w * 0.82f, h * 0.44f)
                                lineTo(w * 0.52f, h * 0.44f)
                                close()
                            }
                            drawPath(
                                path = boltPath,
                                brush = Brush.verticalGradient(
                                    listOf(CrispWhite, CrispWhite.copy(alpha = 0.92f), VipGold.copy(alpha = 0.85f))
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Wordmark: CHISPA
            Text(
                text = stringResource(R.string.app_name),
                fontFamily = MontserratFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 38.sp,
                letterSpacing = 9.sp,
                color = CrispWhite,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .offset { IntOffset(0, wordmarkOffsetPx.value.roundToInt()) }
                    .alpha(wordmarkAlpha.value)
            )

            Spacer(Modifier.height(8.dp))

            // Tagline
            Text(
                text = tagline,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 3.5.sp,
                color = SilverMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(taglineAlpha.value)
            )

            Spacer(Modifier.height(34.dp))

            // Sleek Cinema Loading Beam
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .width(210.dp)
                    .alpha(taglineAlpha.value)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                ) {
                    drawRect(color = NoirBorder.copy(alpha = 0.7f))
                    val activeWidth = (size.width * beamProgress.value).coerceAtLeast(0f)
                    if (activeWidth > 0f) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(ChispaRedDark, ChispaRed, ChispaRedBright, VipGold),
                                startX = 0f,
                                endX = activeWidth
                            ),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(activeWidth, size.height / 2f),
                            strokeWidth = size.height,
                            cap = StrokeCap.Round
                        )
                    }
                }

                Text(
                    text = loadingStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDim,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Subtle Cinema Footer Motto
        Text(
            text = footerMotto,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 2.8.sp,
            color = SlateDim.copy(alpha = 0.8f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .alpha(taglineAlpha.value)
        )
    }
}
