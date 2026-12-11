package com.example.fivecardsrummy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.ui.theme.AppColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun ShimmerBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bg_shimmer")
    val progressState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_shimmer_progress"
    )

    Box(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val bgBrush = Brush.radialGradient(
                colors = listOf(AppColors.CardSlate, AppColors.DarkSlate),
                radius = 1200f
            )
            val stripWidth = (w * 0.65f).coerceAtLeast(1f)
            val shimmerBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.4f to Color.White.copy(alpha = 0.01f),
                    0.5f to Color.White.copy(alpha = 0.045f),
                    0.6f to Color.White.copy(alpha = 0.01f),
                    1.0f to Color.Transparent
                ),
                start = Offset.Zero,
                end = Offset(stripWidth, h * 0.25f)
            )
            onDrawBehind {
                drawRect(brush = bgBrush)
                val offsetX = (-0.65f + progressState.value * 2.3f) * w
                clipRect {
                    translate(left = offsetX) {
                        drawRect(
                            brush = shimmerBrush,
                            size = Size(stripWidth, h)
                        )
                    }
                }
            }
        },
        content = content
    )
}

@Composable
fun ShimmerGoldText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    baseColor: Color = AppColors.GoldPrimary,
    highlightColor: Color = Color.White,
    textAlign: TextAlign? = null,
    maxLines: Int = 1
) {
    val infiniteTransition = rememberInfiniteTransition(label = "gold_shimmer")
    val shimmerXState = infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gold_shimmer_x"
    )
    val shimmerBrush = remember(baseColor, highlightColor) {
        Brush.linearGradient(
            colors = listOf(baseColor, highlightColor, baseColor),
            start = Offset.Zero,
            end = Offset(260f, 80f)
        )
    }

    Text(
        text = text,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                clipRect {
                    translate(left = shimmerXState.value) {
                        drawRect(
                            brush = shimmerBrush,
                            size = Size(260f, size.height.coerceAtLeast(80f)),
                            blendMode = BlendMode.SrcAtop
                        )
                    }
                }
            },
        style = style.copy(color = baseColor),
        textAlign = textAlign,
        maxLines = maxLines
    )
}

@Composable
fun AnimatedSweepHeader(
    title: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    foregroundColor: Color,
    onClose: () -> Unit,
    leadingExtra: @Composable (() -> Unit)? = null,
    trailingExtra: @Composable (() -> Unit)? = null,
    cornerRadius: Dp = 24.dp
) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }

    val shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        // Dark base header
        HeaderRowContent(
            title = title,
            icon = icon,
            foregroundColor = AppColors.TextMuted,
            backgroundModifier = Modifier.background(AppColors.DarkSlate),
            onClose = onClose,
            leadingExtra = leadingExtra,
            trailingExtra = trailingExtra
        )
        // Animated sweeping colored header
        Box(
            modifier = Modifier
                .matchParentSize()
                .clipToBounds()
                .graphicsLayer {
                    scaleX = reveal.value
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
        ) {
            HeaderRowContent(
                title = title,
                icon = icon,
                foregroundColor = foregroundColor,
                backgroundModifier = Modifier.background(
                    brush = Brush.horizontalGradient(gradientColors)
                ),
                onClose = onClose,
                leadingExtra = leadingExtra,
                trailingExtra = trailingExtra
            )
        }
    }
}

@Composable
private fun HeaderRowContent(
    title: String,
    icon: ImageVector,
    foregroundColor: Color,
    backgroundModifier: Modifier,
    onClose: () -> Unit,
    leadingExtra: @Composable (() -> Unit)?,
    trailingExtra: @Composable (() -> Unit)?
) {
    Row(
        modifier = backgroundModifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (leadingExtra != null) {
                leadingExtra()
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = foregroundColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                color = foregroundColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                maxLines = 1
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trailingExtra != null) {
                trailingExtra()
                Spacer(modifier = Modifier.width(6.dp))
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("modal_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = foregroundColor
                )
            }
        }
    }
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val color: Color,
    val sizeDp: Float,
    val initialRotation: Float,
    val rotationSpeed: Float
)

@Composable
fun ConfettiOverlay(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isPlaying) return

    val particles = remember {
        val colors = listOf(
            Color(0xFF22C55E),
            Color(0xFF3B82F6),
            Color(0xFFEC4899),
            Color(0xFFF97316),
            AppColors.GoldPrimary,
            Color(0xFFA855F7)
        )
        List(72) { idx ->
            ConfettiParticle(
                angleRad = (Random.nextFloat() * 2f * PI).toFloat(),
                speed = 250f + Random.nextFloat() * 650f,
                color = colors[idx % colors.size],
                sizeDp = 7f + Random.nextFloat() * 7f,
                initialRotation = Random.nextFloat() * 360f,
                rotationSpeed = (Random.nextFloat() - 0.5f) * 540f
            )
        }
    }

    val progress = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 3000, easing = LinearEasing)
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value * 3.0f // seconds
        val cx = size.width / 2f
        val cy = size.height / 2f
        val gravity = 420f
        val alpha = (1f - (progress.value - 0.65f).coerceAtLeast(0f) / 0.35f).coerceIn(0f, 1f)

        for (p in particles) {
            val vx = cos(p.angleRad) * p.speed
            val vy = sin(p.angleRad) * p.speed
            val x = cx + vx * t * (1f - 0.15f * t).coerceAtLeast(0.35f)
            val y = cy + vy * t + 0.5f * gravity * t * t
            val pSize = p.sizeDp.dp.toPx()

            rotate(
                degrees = p.initialRotation + p.rotationSpeed * t,
                pivot = Offset(x, y)
            ) {
                drawRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x - pSize / 2f, y - pSize / 3f),
                    size = Size(pSize, pSize * 0.65f)
                )
            }
        }
    }
}
