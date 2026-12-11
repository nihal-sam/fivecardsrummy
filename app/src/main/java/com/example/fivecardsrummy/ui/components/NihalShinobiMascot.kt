package com.example.fivecardsrummy.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.ai.NihalVoiceMode
import com.example.fivecardsrummy.ui.theme.AppColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private class MascotDrawCache {
    val leftTail = Path()
    val rightTail = Path()
    val collarPath = Path()
    val innerCollar = Path()
    val backHair = Path()
    val facePath = Path()
    val grinPath = Path()
    val emblemPath = Path()
    val frontBangs = Path()

    val hairGradientColors = listOf(Color(0xFFFFF176), Color(0xFFFFCA28), Color(0xFFE68A00))
    val skinGradientColors = listOf(Color(0xFFFFE0BD), Color(0xFFFFE0BD), Color(0xFFF3C396))
    val irisGradientColors = listOf(Color(0xFF0284C7), Color(0xFF38BDF8), Color(0xFF7DD3FC))
    val plateGradientColors = listOf(Color.White, Color(0xFFDDE5F0), Color(0xFF94A3B8))
    val cloudCreamColors = listOf(Color(0xFFFFFBF0), Color(0xFFFFECB3))
    val cloudWhiteColors = listOf(Color.White, Color(0xFFFFECB3))
}

/**
 * Premium floating live-animated anime shinobi mascot ("Nihal") riding a fluffy glowing cloud.
 * Features sinusoidal cloud floating, natural blinking eyes, reactive lip-sync when speaking,
 * fluttering headband tails, swirling chakra aura, and drifting cloud sparkles.
 */
@Composable
fun NihalFloatingShinobiMascot(
    voiceMode: NihalVoiceMode,
    isThinking: Boolean,
    wakeActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isListening = voiceMode == NihalVoiceMode.COMMAND_LISTENING
    val isSpeaking = voiceMode == NihalVoiceMode.SPEAKING

    val infinite = rememberInfiniteTransition(label = "nihal_shinobi_live")
    val drawCache = remember { MascotDrawCache() }

    // Smooth vertical cloud-riding float
    val floatOffsetDpState = infinite.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_bob"
    )

    // Subtle cloud breath & puff drift
    val cloudBreathState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cloud_breath"
    )

    // Natural eye blink every ~3.8 seconds (1f = open, 0.08f = closed)
    val eyeOpennessState = infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3800
                1f at 0
                1f at 3420
                0.08f at 3530
                1f at 3680
                1f at 3800
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_blink"
    )

    // Headband ribbon & hair wind flutter phase
    val windPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wind_flutter"
    )

    // Swirling chakra aura rotation
    val auraAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isListening || isThinking) 1800 else 5200,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "chakra_aura"
    )

    // Only tick talking/thinking animations when actively speaking or thinking
    val talkCycleState = if (isSpeaking) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "talk_mouth"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val glancePhaseState = if (isThinking) {
        infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glance_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer { translationY = floatOffsetDpState.value.dp.toPx() }
            .minimumInteractiveComponentSize()
            .semantics { contentDescription = "Open Nihal AI Agent" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .testTag("nihal_agent_fab")
    ) {
        Box(
            modifier = Modifier.size(width = 86.dp, height = 84.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawShinobiOnCloud(
                    cache = drawCache,
                    eyeOpenness = eyeOpennessState.value,
                    windPhase = windPhaseState.value,
                    cloudBreath = cloudBreathState.value,
                    auraAngle = auraAngleState.value,
                    talkAmount = if (isSpeaking) talkCycleState.value else 0f,
                    glanceX = if (isThinking) glancePhaseState.value * 0.65f else 0f,
                    isListening = isListening,
                    isThinking = isThinking,
                    isSpeaking = isSpeaking,
                    wakeActive = wakeActive,
                    showCloud = true
                )
            }
        }

        // Sleek floating golden "NIHAL" cloud-tag badge right under the nimbus cloud
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = AppColors.DarkSlate.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isListening -> AppColors.GreenAccent
                    isSpeaking -> AppColors.GoldPrimary
                    wakeActive -> AppColors.GoldPrimary.copy(alpha = 0.85f)
                    else -> AppColors.GoldPrimary.copy(alpha = 0.55f)
                }
            ),
            shadowElevation = 6.dp,
            modifier = Modifier.offset(y = (-6).dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isListening -> AppColors.GreenAccent
                                isThinking -> Color(0xFF38BDF8)
                                isSpeaking -> AppColors.GoldPrimary
                                wakeActive -> AppColors.GreenAccent
                                else -> AppColors.GoldPrimary.copy(alpha = 0.6f)
                            }
                        )
                )
                Text(
                    text = when {
                        isListening -> "LISTENING"
                        isThinking -> "THINKING"
                        else -> "NIHAL"
                    },
                    color = if (isListening) AppColors.GreenAccent else AppColors.GoldPrimary,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.9.sp
                )
            }
        }
    }
}

/**
 * Compact live-animated Nihal shinobi portrait for the Chat Sheet Header.
 */
@Composable
fun NihalShinobiHeaderAvatar(
    voiceMode: NihalVoiceMode,
    isThinking: Boolean,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val isListening = voiceMode == NihalVoiceMode.COMMAND_LISTENING
    val isSpeaking = voiceMode == NihalVoiceMode.SPEAKING

    val infinite = rememberInfiniteTransition(label = "nihal_header_avatar")
    val drawCache = remember { MascotDrawCache() }
    val eyeOpennessState = infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3600
                1f at 0
                1f at 3250
                0.08f at 3360
                1f at 3500
                1f at 3600
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "header_blink"
    )
    val windPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "header_wind"
    )
    val auraAngleState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "header_aura"
    )
    val talkCycleState = if (isSpeaking) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "header_talk"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1F2B47), AppColors.DarkSlate)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawShinobiOnCloud(
                cache = drawCache,
                eyeOpenness = eyeOpennessState.value,
                windPhase = windPhaseState.value,
                cloudBreath = 0.5f,
                auraAngle = auraAngleState.value,
                talkAmount = if (isSpeaking) talkCycleState.value else 0f,
                glanceX = 0f,
                isListening = isListening,
                isThinking = isThinking,
                isSpeaking = isSpeaking,
                wakeActive = true,
                showCloud = false
            )
        }
    }
}

private fun DrawScope.drawShinobiOnCloud(
    cache: MascotDrawCache,
    eyeOpenness: Float,
    windPhase: Float,
    cloudBreath: Float,
    auraAngle: Float,
    talkAmount: Float,
    glanceX: Float,
    isListening: Boolean,
    isThinking: Boolean,
    isSpeaking: Boolean,
    wakeActive: Boolean,
    showCloud: Boolean
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val headCy = if (showCloud) h * 0.44f else h * 0.53f
    val headR = if (showCloud) w * 0.255f else w * 0.34f
    val windSway = sin(windPhase) * (headR * 0.14f)

    // Colors: Warm Anime Shinobi Palette + Luxury Gold & Dark Navy
    val chakraPrimary = when {
        isListening -> Color(0xFF22C55E) // Vivid Emerald Listening Aura
        isThinking -> Color(0xFF38BDF8)  // Electric Chakra Sky Blue
        isSpeaking -> Color(0xFFFFB703)  // Radiant Golden Flame
        wakeActive -> Color(0xFFFFC107)  // Warm Golden Aura
        else -> Color(0xFFF59E0B)
    }
    val chakraSecondary = when {
        isListening -> Color(0xFF86EFAC)
        isThinking -> Color(0xFFFDE047)
        else -> Color(0xFFFF7A00)
    }
    val hairGold = Color(0xFFFFCA28)
    val skinShade = Color(0xFFF3C396)
    val headbandNavy = Color(0xFF14213D)
    val jacketOrange = Color(0xFFFF6D00)
    val jacketDark = Color(0xFF1B2438)
    val outlineDark = Color(0xFF1E1B18)

    // 1. Swirling Chakra Aura Halo behind character
    val auraRadius = headR * (if (isListening || isThinking || isSpeaking) 1.72f else 1.48f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                chakraPrimary.copy(alpha = if (isListening || isSpeaking) 0.42f else 0.26f),
                chakraSecondary.copy(alpha = 0.10f),
                Color.Transparent
            ),
            center = Offset(cx, headCy),
            radius = auraRadius
        ),
        radius = auraRadius,
        center = Offset(cx, headCy)
    )

    // Rotating subtle chakra energy arcs & orbiting spark dots
    if (showCloud || isListening || isThinking || isSpeaking) {
        rotate(degrees = auraAngle, pivot = Offset(cx, headCy)) {
            val ringR = headR * 1.38f
            drawArc(
                color = chakraPrimary.copy(alpha = if (isListening || isThinking) 0.75f else 0.35f),
                startAngle = 20f,
                sweepAngle = 85f,
                useCenter = false,
                topLeft = Offset(cx - ringR, headCy - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = headR * 0.08f, cap = StrokeCap.Round)
            )
            drawArc(
                color = chakraSecondary.copy(alpha = if (isListening || isThinking) 0.65f else 0.28f),
                startAngle = 200f,
                sweepAngle = 75f,
                useCenter = false,
                topLeft = Offset(cx - ringR, headCy - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = headR * 0.07f, cap = StrokeCap.Round)
            )
            // Orbiting chakra energy sparks
            for (i in 0 until 3) {
                val rad = (i * 120.0) * PI / 180.0
                val sx = cx + (ringR * 1.06f) * cos(rad).toFloat()
                val sy = headCy + (ringR * 1.06f) * sin(rad).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = headR * 0.065f,
                    center = Offset(sx, sy)
                )
            }
        }
    }

    // 2. Fluttering Navy Headband Tails behind the head (left & right wind sway)
    val leftTail = cache.leftTail.apply {
        reset()
        moveTo(cx - headR * 0.82f, headCy - headR * 0.28f)
        quadraticTo(
            cx - headR * 1.38f, headCy - headR * 0.42f + windSway,
            cx - headR * 1.62f, headCy - headR * 0.05f + windSway * 1.4f
        )
        lineTo(cx - headR * 1.38f, headCy + headR * 0.14f + windSway * 1.2f)
        quadraticTo(
            cx - headR * 1.15f, headCy - headR * 0.12f + windSway * 0.6f,
            cx - headR * 0.78f, headCy - headR * 0.06f
        )
        close()
    }
    drawPath(leftTail, color = headbandNavy)
    drawPath(leftTail, color = outlineDark, style = Stroke(width = headR * 0.04f))

    val rightTail = cache.rightTail.apply {
        reset()
        moveTo(cx + headR * 0.82f, headCy - headR * 0.26f)
        quadraticTo(
            cx + headR * 1.36f, headCy - headR * 0.45f - windSway,
            cx + headR * 1.56f, headCy - headR * 0.12f - windSway * 1.3f
        )
        lineTo(cx + headR * 1.34f, headCy + headR * 0.07f - windSway)
        quadraticTo(
            cx + headR * 1.10f, headCy - headR * 0.15f - windSway * 0.5f,
            cx + headR * 0.78f, headCy - headR * 0.05f
        )
        close()
    }
    drawPath(rightTail, color = headbandNavy)
    drawPath(rightTail, color = outlineDark, style = Stroke(width = headR * 0.04f))

    // 3. Orange & Navy Shinobi Collar peeking above the cloud
    if (showCloud) {
        val collarPath = cache.collarPath.apply {
            reset()
            moveTo(cx - headR * 0.68f, headCy + headR * 0.78f)
            lineTo(cx - headR * 0.86f, headCy + headR * 1.35f)
            lineTo(cx + headR * 0.86f, headCy + headR * 1.35f)
            lineTo(cx + headR * 0.68f, headCy + headR * 0.78f)
            close()
        }
        drawPath(collarPath, color = jacketOrange)
        // Dark collar inner V-trim
        val innerCollar = cache.innerCollar.apply {
            reset()
            moveTo(cx - headR * 0.36f, headCy + headR * 0.82f)
            lineTo(cx, headCy + headR * 1.24f)
            lineTo(cx + headR * 0.36f, headCy + headR * 0.82f)
            close()
        }
        drawPath(innerCollar, color = jacketDark)
        drawPath(collarPath, color = outlineDark, style = Stroke(width = headR * 0.045f))
    }

    // 4. Spiky Golden Back Hair Silhouette (iconic anime ninja spikes!)
    val backHair = cache.backHair.apply {
        reset()
        val tipSway = windSway * 0.45f
        moveTo(cx - headR * 0.92f, headCy + headR * 0.10f)
        // Left lower spike
        lineTo(cx - headR * 1.32f + tipSway * 0.5f, headCy - headR * 0.18f)
        lineTo(cx - headR * 0.98f, headCy - headR * 0.45f)
        // Upper-left tall spike
        lineTo(cx - headR * 1.26f + tipSway, headCy - headR * 0.96f)
        lineTo(cx - headR * 0.68f, headCy - headR * 0.96f)
        // Top-left crown spike
        lineTo(cx - headR * 0.56f + tipSway, headCy - headR * 1.48f)
        lineTo(cx - headR * 0.14f, headCy - headR * 1.15f)
        // Center hero spike
        lineTo(cx + headR * 0.08f + tipSway * 1.1f, headCy - headR * 1.56f)
        lineTo(cx + headR * 0.36f, headCy - headR * 1.12f)
        // Top-right spike
        lineTo(cx + headR * 0.84f + tipSway, headCy - headR * 1.42f)
        lineTo(cx + headR * 0.78f, headCy - headR * 0.92f)
        // Upper-right spike
        lineTo(cx + headR * 1.28f + tipSway * 0.7f, headCy - headR * 0.88f)
        lineTo(cx + headR * 1.00f, headCy - headR * 0.42f)
        // Right lower spike
        lineTo(cx + headR * 1.30f + tipSway * 0.4f, headCy - headR * 0.12f)
        lineTo(cx + headR * 0.92f, headCy + headR * 0.12f)
        close()
    }
    drawPath(
        path = backHair,
        brush = Brush.verticalGradient(
            colors = cache.hairGradientColors,
            startY = headCy - headR * 1.55f,
            endY = headCy + headR * 0.25f
        )
    )
    drawPath(
        path = backHair,
        color = outlineDark,
        style = Stroke(width = headR * 0.055f, join = StrokeJoin.Round)
    )

    // 5. Ears
    val earY = headCy + headR * 0.18f
    drawCircle(color = skinShade, radius = headR * 0.22f, center = Offset(cx - headR * 0.88f, earY))
    drawCircle(color = outlineDark, radius = headR * 0.22f, center = Offset(cx - headR * 0.88f, earY), style = Stroke(headR * 0.045f))
    drawCircle(color = skinShade, radius = headR * 0.22f, center = Offset(cx + headR * 0.88f, earY))
    drawCircle(color = outlineDark, radius = headR * 0.22f, center = Offset(cx + headR * 0.88f, earY), style = Stroke(headR * 0.045f))

    // 6. Anime Chibi Face Shape (rounded cheeks + soft tapered chin)
    val facePath = cache.facePath.apply {
        reset()
        moveTo(cx - headR * 0.86f, headCy - headR * 0.22f)
        cubicTo(
            cx - headR * 0.92f, headCy + headR * 0.55f,
            cx - headR * 0.42f, headCy + headR * 0.98f,
            cx, headCy + headR * 1.00f
        )
        cubicTo(
            cx + headR * 0.42f, headCy + headR * 0.98f,
            cx + headR * 0.92f, headCy + headR * 0.55f,
            cx + headR * 0.86f, headCy - headR * 0.22f
        )
        cubicTo(
            cx + headR * 0.86f, headCy - headR * 0.88f,
            cx - headR * 0.86f, headCy - headR * 0.88f,
            cx - headR * 0.86f, headCy - headR * 0.22f
        )
        close()
    }
    drawPath(
        path = facePath,
        brush = Brush.radialGradient(
            colors = cache.skinGradientColors,
            center = Offset(cx, headCy + headR * 0.10f),
            radius = headR * 1.15f
        )
    )
    drawPath(facePath, color = outlineDark, style = Stroke(width = headR * 0.055f))

    // Soft anime cheek blush
    drawCircle(
        color = Color(0xFFFF8A80).copy(alpha = 0.26f),
        radius = headR * 0.19f,
        center = Offset(cx - headR * 0.52f, headCy + headR * 0.44f)
    )
    drawCircle(
        color = Color(0xFFFF8A80).copy(alpha = 0.26f),
        radius = headR * 0.19f,
        center = Offset(cx + headR * 0.52f, headCy + headR * 0.44f)
    )

    // 7. Signature Three Energetic Cheek Whisker Marks on both cheeks
    val whiskerStroke = Stroke(width = headR * 0.042f, cap = StrokeCap.Round)
    val whiskerColor = Color(0xFF4A3525).copy(alpha = 0.82f)
    for (i in -1..1) {
        val wy = headCy + headR * (0.44f + i * 0.12f)
        val tilt = i * headR * 0.03f
        // Left cheek marks
        drawLine(
            color = whiskerColor,
            start = Offset(cx - headR * 0.72f, wy - tilt),
            end = Offset(cx - headR * 0.44f, wy + tilt),
            strokeWidth = whiskerStroke.width,
            cap = StrokeCap.Round
        )
        // Right cheek marks
        drawLine(
            color = whiskerColor,
            start = Offset(cx + headR * 0.44f, wy + tilt),
            end = Offset(cx + headR * 0.72f, wy - tilt),
            strokeWidth = whiskerStroke.width,
            cap = StrokeCap.Round
        )
    }

    // 8. Expressive Sky-Blue Anime Eyes (live blink + thinking glance + listening sparkle)
    val eyeY = headCy + headR * 0.18f
    val eyeOffsetX = headR * 0.36f
    val eyeRx = headR * 0.21f
    val eyeRy = headR * 0.24f * eyeOpenness.coerceIn(0.08f, 1f)
    val pupilShiftX = glanceX * headR * 0.08f
    val pupilShiftY = if (isThinking) -headR * 0.04f else 0f

    listOf(-eyeOffsetX, eyeOffsetX).forEach { dx ->
        val ex = cx + dx
        if (eyeOpenness < 0.22f) {
            // Happy closed-eye blink arc
            drawArc(
                color = outlineDark,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(ex - eyeRx, eyeY - eyeRx * 0.35f),
                size = Size(eyeRx * 2f, eyeRx * 1.1f),
                style = Stroke(width = headR * 0.065f, cap = StrokeCap.Round)
            )
        } else {
            // White sclera
            drawOval(
                color = Color.White,
                topLeft = Offset(ex - eyeRx, eyeY - eyeRy),
                size = Size(eyeRx * 2f, eyeRy * 2f)
            )
            // Bright anime ocean-blue iris
            val irisR = eyeRx * 0.74f
            val irisCenter = Offset(ex + pupilShiftX, eyeY + pupilShiftY + eyeRy * 0.04f)
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = cache.irisGradientColors,
                    startY = irisCenter.y - irisR,
                    endY = irisCenter.y + irisR
                ),
                radius = irisR.coerceAtMost(eyeRy * 0.95f),
                center = irisCenter
            )
            // Deep pupil
            drawCircle(
                color = Color(0xFF0B132B),
                radius = irisR * 0.46f,
                center = irisCenter
            )
            // Crisp dual anime eye highlights (extra bright when listening!)
            drawCircle(
                color = Color.White,
                radius = irisR * (if (isListening) 0.34f else 0.28f),
                center = Offset(irisCenter.x - irisR * 0.32f, irisCenter.y - irisR * 0.32f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = irisR * 0.14f,
                center = Offset(irisCenter.x + irisR * 0.28f, irisCenter.y + irisR * 0.26f)
            )
            // Bold upper anime eyelash curve
            drawArc(
                color = outlineDark,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(ex - eyeRx * 1.05f, eyeY - eyeRy * 1.05f),
                size = Size(eyeRx * 2.1f, eyeRy * 2.1f),
                style = Stroke(width = headR * 0.075f, cap = StrokeCap.Round)
            )
        }
    }

    // 9. Cute tiny anime nose dot
    drawCircle(
        color = Color(0xFFD09468),
        radius = headR * 0.032f,
        center = Offset(cx, headCy + headR * 0.42f)
    )

    // 10. Live Animated Mouth (confident grin when idle, open talking lip-sync when speaking, "o" when listening)
    val mouthY = headCy + headR * 0.64f
    when {
        isSpeaking && talkAmount > 0.18f -> {
            // Animated speaking anime mouth
            val mw = headR * (0.28f + talkAmount * 0.12f)
            val mh = headR * (0.12f + talkAmount * 0.20f)
            drawOval(
                color = Color(0xFF7F1D1D),
                topLeft = Offset(cx - mw, mouthY - mh * 0.35f),
                size = Size(mw * 2f, mh * 1.45f)
            )
            // Pink tongue accent
            drawArc(
                color = Color(0xFFFB7185),
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = true,
                topLeft = Offset(cx - mw * 0.72f, mouthY + mh * 0.18f),
                size = Size(mw * 1.44f, mh * 0.85f)
            )
            drawOval(
                color = outlineDark,
                topLeft = Offset(cx - mw, mouthY - mh * 0.35f),
                size = Size(mw * 2f, mh * 1.45f),
                style = Stroke(width = headR * 0.048f)
            )
        }
        isListening -> {
            // Attentive excited open smile
            val smileW = headR * 0.26f
            val smileH = headR * 0.22f
            drawArc(
                color = Color(0xFF991B1B),
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - smileW, mouthY - smileH * 0.5f),
                size = Size(smileW * 2f, smileH * 1.4f)
            )
            drawArc(
                color = outlineDark,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - smileW, mouthY - smileH * 0.5f),
                size = Size(smileW * 2f, smileH * 1.4f),
                style = Stroke(width = headR * 0.048f)
            )
        }
        isThinking -> {
            // Curious little thinking "hmm" curve
            drawLine(
                color = outlineDark,
                start = Offset(cx - headR * 0.16f, mouthY + headR * 0.04f),
                end = Offset(cx + headR * 0.16f, mouthY - headR * 0.03f),
                strokeWidth = headR * 0.055f,
                cap = StrokeCap.Round
            )
        }
        else -> {
            // Signature bright confident anime grin!
            val grinPath = cache.grinPath.apply {
                reset()
                moveTo(cx - headR * 0.28f, mouthY - headR * 0.03f)
                quadraticTo(cx, mouthY + headR * 0.24f, cx + headR * 0.28f, mouthY - headR * 0.03f)
            }
            drawPath(
                path = grinPath,
                color = outlineDark,
                style = Stroke(width = headR * 0.058f, cap = StrokeCap.Round)
            )
        }
    }

    // 11. Shinobi Forehead Protector Headband (Dark Navy Band + Brushed Metal Plate + Swirl Emblem)
    val bandTop = headCy - headR * 0.58f
    val bandH = headR * 0.42f
    drawRoundRect(
        color = headbandNavy,
        topLeft = Offset(cx - headR * 0.90f, bandTop),
        size = Size(headR * 1.80f, bandH),
        cornerRadius = CornerRadius(headR * 0.16f, headR * 0.16f)
    )
    drawRoundRect(
        color = outlineDark,
        topLeft = Offset(cx - headR * 0.90f, bandTop),
        size = Size(headR * 1.80f, bandH),
        cornerRadius = CornerRadius(headR * 0.16f, headR * 0.16f),
        style = Stroke(width = headR * 0.048f)
    )

    // Metallic forehead plate
    val plateW = headR * 1.08f
    val plateH = bandH * 0.78f
    val plateLeft = cx - plateW / 2f
    val plateTop = bandTop + (bandH - plateH) / 2f
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = cache.plateGradientColors,
            start = Offset(plateLeft, plateTop),
            end = Offset(plateLeft + plateW, plateTop + plateH)
        ),
        topLeft = Offset(plateLeft, plateTop),
        size = Size(plateW, plateH),
        cornerRadius = CornerRadius(headR * 0.09f, headR * 0.09f)
    )
    drawRoundRect(
        color = outlineDark,
        topLeft = Offset(plateLeft, plateTop),
        size = Size(plateW, plateH),
        cornerRadius = CornerRadius(headR * 0.09f, headR * 0.09f),
        style = Stroke(width = headR * 0.04f)
    )

    // Tiny plate rivets on left & right
    val rivetR = headR * 0.032f
    val rivetY = plateTop + plateH / 2f
    drawCircle(color = Color(0xFF475569), radius = rivetR, center = Offset(plateLeft + headR * 0.11f, rivetY))
    drawCircle(color = Color(0xFF475569), radius = rivetR, center = Offset(plateLeft + plateW - headR * 0.11f, rivetY))

    // Glowing "N" / Ninja Swirl Emblem in the center of the forehead plate
    val emblemStroke = Stroke(width = headR * 0.048f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val emblemColor = if (isListening) Color(0xFF15803D) else Color(0xFF1E293B)
    val emblemPath = cache.emblemPath.apply {
        reset()
        val ew = headR * 0.17f
        val eh = plateH * 0.30f
        moveTo(cx - ew, rivetY + eh)
        lineTo(cx - ew, rivetY - eh)
        lineTo(cx + ew, rivetY + eh)
        lineTo(cx + ew, rivetY - eh)
    }
    drawPath(emblemPath, color = emblemColor, style = emblemStroke)

    // 12. Golden Front Hair Bangs overlapping the top of the headband
    val frontBangs = cache.frontBangs.apply {
        reset()
        moveTo(cx - headR * 0.85f, bandTop + headR * 0.08f)
        lineTo(cx - headR * 0.62f, bandTop - headR * 0.22f)
        lineTo(cx - headR * 0.44f, bandTop + headR * 0.14f)
        lineTo(cx - headR * 0.18f, bandTop - headR * 0.25f)
        lineTo(cx + headR * 0.04f, bandTop + headR * 0.12f)
        lineTo(cx + headR * 0.28f, bandTop - headR * 0.24f)
        lineTo(cx + headR * 0.50f, bandTop + headR * 0.14f)
        lineTo(cx + headR * 0.72f, bandTop - headR * 0.18f)
        lineTo(cx + headR * 0.86f, bandTop + headR * 0.08f)
        lineTo(cx + headR * 0.72f, bandTop - headR * 0.46f)
        lineTo(cx - headR * 0.72f, bandTop - headR * 0.46f)
        close()
    }
    drawPath(frontBangs, color = hairGold)
    drawPath(
        frontBangs,
        color = outlineDark,
        style = Stroke(width = headR * 0.042f, join = StrokeJoin.Round)
    )

    // 13. Plush Golden-White Floating Nimbus Cloud underneath Nihal!
    if (showCloud) {
        val cloudY = h * 0.77f
        val breathScale = 1f + (cloudBreath - 0.5f) * 0.06f
        val cloudShadow = Color(0xFFFFD580).copy(alpha = 0.55f)

        // Soft glowing cloud under-shadow
        drawOval(
            color = chakraPrimary.copy(alpha = 0.28f),
            topLeft = Offset(cx - w * 0.36f * breathScale, cloudY + h * 0.04f),
            size = Size(w * 0.72f * breathScale, h * 0.16f)
        )

        // Layered cloud puffs (back golden tint)
        val puffBaseR = w * 0.145f * breathScale
        drawCircle(color = cloudShadow, radius = puffBaseR * 0.95f, center = Offset(cx - w * 0.23f, cloudY + h * 0.02f))
        drawCircle(color = cloudShadow, radius = puffBaseR * 1.05f, center = Offset(cx + w * 0.23f, cloudY + h * 0.02f))
        drawCircle(color = cloudShadow, radius = puffBaseR * 1.18f, center = Offset(cx, cloudY + h * 0.03f))

        // Main fluffy bright cloud puffs
        drawCircle(
            brush = Brush.verticalGradient(cache.cloudCreamColors),
            radius = puffBaseR * 0.86f,
            center = Offset(cx - w * 0.25f, cloudY)
        )
        drawCircle(
            brush = Brush.verticalGradient(cache.cloudCreamColors),
            radius = puffBaseR * 0.98f,
            center = Offset(cx - w * 0.11f, cloudY - h * 0.035f)
        )
        drawCircle(
            brush = Brush.verticalGradient(cache.cloudWhiteColors),
            radius = puffBaseR * 1.08f,
            center = Offset(cx + w * 0.05f, cloudY - h * 0.04f)
        )
        drawCircle(
            brush = Brush.verticalGradient(cache.cloudCreamColors),
            radius = puffBaseR * 0.88f,
            center = Offset(cx + w * 0.24f, cloudY)
        )
        // Flat fluffy cloud base pill to unite all puffs cleanly
        drawRoundRect(
            brush = Brush.verticalGradient(cache.cloudCreamColors),
            topLeft = Offset(cx - w * 0.34f, cloudY - h * 0.03f),
            size = Size(w * 0.68f, h * 0.14f),
            cornerRadius = CornerRadius(h * 0.07f, h * 0.07f)
        )
        // Subtle crisp golden highlight rim on top puffs
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = puffBaseR * 0.30f,
            center = Offset(cx - w * 0.13f, cloudY - h * 0.07f)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.85f),
            radius = puffBaseR * 0.26f,
            center = Offset(cx + w * 0.06f, cloudY - h * 0.075f)
        )
    }
}
