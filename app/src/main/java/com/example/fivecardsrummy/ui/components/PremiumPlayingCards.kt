package com.example.fivecardsrummy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.pow

private val EaseOutBackCard = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

private enum class CardSuit(
    val primaryColor: Color,
    val deepColor: Color
) {
    HEART(Color(0xFFD61F3C), Color(0xFF8E0B20)),
    DIAMOND(Color(0xFFE11D48), Color(0xFF9F1239)),
    SPADE(Color(0xFF1E293B), Color(0xFF090D16)),
    CLUB(Color(0xFF1E293B), Color(0xFF090D16))
}

private sealed interface DeckCardSpec {
    data class Standard(val rank: String, val suit: CardSuit) : DeckCardSpec
    data object Joker : DeckCardSpec
}

private val FiveCardShowcaseHand: List<DeckCardSpec> = listOf(
    DeckCardSpec.Standard("Q", CardSuit.DIAMOND),
    DeckCardSpec.Standard("A", CardSuit.HEART),
    DeckCardSpec.Joker,
    DeckCardSpec.Standard("A", CardSuit.DIAMOND),
    DeckCardSpec.Standard("K", CardSuit.HEART)
)

private val RummyShowcaseHand: List<DeckCardSpec> = listOf(
    DeckCardSpec.Standard("7", CardSuit.CLUB),
    DeckCardSpec.Standard("8", CardSuit.SPADE),
    DeckCardSpec.Standard("9", CardSuit.DIAMOND),
    DeckCardSpec.Standard("10", CardSuit.HEART),
    DeckCardSpec.Standard("J", CardSuit.DIAMOND),
    DeckCardSpec.Standard("Q", CardSuit.HEART),
    DeckCardSpec.Joker,
    DeckCardSpec.Standard("K", CardSuit.DIAMOND),
    DeckCardSpec.Standard("A", CardSuit.HEART),
    DeckCardSpec.Standard("A", CardSuit.DIAMOND),
    DeckCardSpec.Standard("K", CardSuit.SPADE),
    DeckCardSpec.Standard("Q", CardSuit.DIAMOND)
)

private val IvoryTop = Color(0xFFFFFDF7)
private val IvoryMid = Color(0xFFFDF8EC)
private val IvoryBottom = Color(0xFFF3EAD6)
private val GoldFoilLight = Color(0xFFFDE073)
private val GoldFoilMid = Color(0xFFD4AF37)
private val GoldFoilDark = Color(0xFF9A7214)
private val JokerVelvetTop = Color(0xFF1A1429)
private val JokerVelvetBottom = Color(0xFF0B0E17)

@Composable
fun AnimatedCardHand(
    cardCount: Int,
    replayTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val durationMs = if (cardCount <= 5) 1000 else 2000

    LaunchedEffect(cardCount, replayTrigger) {
        progress.snapTo(0f)
        delay(180L)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
    }

    val handSpecs = remember(cardCount) {
        if (cardCount <= 5) {
            FiveCardShowcaseHand.take(cardCount)
        } else {
            List(cardCount) { idx -> RummyShowcaseHand[idx % RummyShowcaseHand.size] }
        }
    }

    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(218.dp),
        contentAlignment = Alignment.Center
    ) {
        // Soft golden casino-table spotlight behind the fanned cards
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 0f) return@Canvas
            val glowRadius = (size.minDimension * 0.85f).coerceAtLeast(1f)
            val p = progress.value.coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AppColors.GoldPrimary.copy(alpha = 0.14f * p),
                        Color(0xFFD61F3C).copy(alpha = 0.05f * p),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.56f),
                    radius = glowRadius
                ),
                center = Offset(size.width / 2f, size.height * 0.56f),
                radius = glowRadius
            )
        }

        handSpecs.forEachIndexed { index, spec ->
            val normalizedIndex = if (cardCount > 1) {
                (index.toFloat() / (cardCount - 1)) * 2f - 1f
            } else {
                0f
            }

            val maxAngleDeg = if (cardCount > 8) 60f else 36f
            val targetAngle = normalizedIndex * maxAngleDeg

            val horizontalSpread = if (cardCount > 8) 128f else 78f
            val targetHorizontal = normalizedIndex * horizontalSpread

            val verticalDrop = if (cardCount > 8) 56f else 24f
            val targetVertical = abs(normalizedIndex).pow(2) * verticalDrop

            val startFrac = (index.toFloat() / cardCount) * 0.5f
            val rawLocal = ((progress.value - startFrac) / 0.5f).coerceIn(0f, 1f)
            val cardAnim = EaseOutBackCard.transform(rawLocal)

            val currentY = (1f - cardAnim) * 260f + targetVertical * cardAnim + 14f
            val currentX = targetHorizontal * cardAnim
            val currentAngle = targetAngle * cardAnim

            val cardModifier = Modifier.graphicsLayer {
                translationX = with(density) { currentX.dp.toPx() }
                translationY = with(density) { currentY.dp.toPx() }
                rotationZ = currentAngle
                transformOrigin = TransformOrigin(0.5f, 1.0f)
                alpha = cardAnim.coerceIn(0f, 1f)
            }

            when (spec) {
                is DeckCardSpec.Standard -> PremiumStandardCard(
                    rank = spec.rank,
                    suit = spec.suit,
                    modifier = cardModifier
                )
                DeckCardSpec.Joker -> PremiumJokerCard(
                    modifier = cardModifier
                )
            }
        }
    }
}

@Composable
private fun PremiumStandardCard(
    rank: String,
    suit: CardSuit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(width = 76.dp, height = 114.dp),
        shape = RoundedCornerShape(10.dp),
        color = IvoryMid,
        shadowElevation = 11.dp,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(GoldFoilLight, GoldFoilMid, Color(0xFFE2D5B7), GoldFoilMid)
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(IvoryTop, IvoryMid, IvoryBottom),
                        start = Offset(0f, 0f),
                        end = Offset(220f, 340f)
                    )
                )
        ) {
            // Subtle linen sheen + inner gold hairline frame
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.minDimension <= 0f) return@Canvas
                val inset = 4.5.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            GoldFoilMid.copy(alpha = 0.55f),
                            suit.primaryColor.copy(alpha = 0.22f),
                            GoldFoilMid.copy(alpha = 0.55f)
                        )
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (size.width - inset * 2f).coerceAtLeast(1f),
                        (size.height - inset * 2f).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = 0.85.dp.toPx())
                )
                // Diagonal soft satin specular highlight
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.38f to Color.White.copy(alpha = 0.28f),
                            0.55f to Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height * 0.75f)
                    )
                )
            }

            // Top-left authentic corner index
            CornerRankSuitIndex(
                rank = rank,
                suit = suit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 5.dp)
            )

            // Bottom-right upside-down corner index
            CornerRankSuitIndex(
                rank = rank,
                suit = suit,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 5.dp)
                    .graphicsLayer { rotationZ = 180f }
            )

            // Center authentic playing card artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = 17.dp),
                contentAlignment = Alignment.Center
            ) {
                when (rank) {
                    "A" -> AceCenterpiece(suit = suit)
                    "K", "Q", "J" -> CourtCenterpiece(rank = rank, suit = suit)
                    else -> NumberPipLayout(rank = rank, suit = suit)
                }
            }
        }
    }
}

@Composable
private fun CornerRankSuitIndex(
    rank: String,
    suit: CardSuit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = rank,
            color = suit.primaryColor,
            fontFamily = FontFamily.Serif,
            fontSize = if (rank.length > 1) 10.sp else 12.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
            lineHeight = 11.sp
        )
        Spacer(modifier = Modifier.height(1.dp))
        SuitPipIcon(suit = suit, size = 8.5.dp)
    }
}

@Composable
private fun AceCenterpiece(suit: CardSuit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 0f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            val haloRadius = (size.minDimension * 0.52f).coerceAtLeast(1f)
            val outerRadius = (haloRadius * 1.15f).coerceAtLeast(1f)
            // Soft gold ornate emblem ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        suit.primaryColor.copy(alpha = 0.14f),
                        GoldFoilMid.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius
                ),
                radius = outerRadius,
                center = center
            )
            drawCircle(
                color = GoldFoilMid.copy(alpha = 0.55f),
                radius = haloRadius * 0.86f,
                center = center,
                style = Stroke(width = 0.9.dp.toPx())
            )
            // Cardinal tiny gold diamond filigree dots
            val dotDist = haloRadius * 0.86f
            val dotR = 1.6.dp.toPx()
            drawCircle(GoldFoilMid, dotR, Offset(center.x, center.y - dotDist))
            drawCircle(GoldFoilMid, dotR, Offset(center.x, center.y + dotDist))
            drawCircle(GoldFoilMid, dotR, Offset(center.x - dotDist, center.y))
            drawCircle(GoldFoilMid, dotR, Offset(center.x + dotDist, center.y))

            // Large sculpted hero suit pip
            drawSuitPip(
                suit = suit,
                center = center,
                pipSize = size.minDimension * 0.66f
            )
        }
    }
}

@Composable
private fun CourtCenterpiece(rank: String, suit: CardSuit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(4.dp))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        suit.primaryColor.copy(alpha = 0.08f),
                        GoldFoilMid.copy(alpha = 0.14f),
                        suit.primaryColor.copy(alpha = 0.08f)
                    )
                )
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(GoldFoilMid, suit.primaryColor.copy(alpha = 0.55f), GoldFoilMid)
                ),
                shape = RoundedCornerShape(4.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Top royal crown + bottom mirrored crown
            drawMiniCrown(
                center = Offset(w / 2f, h * 0.21f),
                crownWidth = w * 0.54f,
                crownHeight = h * 0.16f,
                color = GoldFoilDark,
                highlight = GoldFoilLight
            )
            rotate(degrees = 180f, pivot = Offset(w / 2f, h * 0.79f)) {
                drawMiniCrown(
                    center = Offset(w / 2f, h * 0.79f),
                    crownWidth = w * 0.54f,
                    crownHeight = h * 0.16f,
                    color = GoldFoilDark,
                    highlight = GoldFoilLight
                )
            }
            // Diagonal delicate gold sash line behind centerpiece
            drawLine(
                color = GoldFoilMid.copy(alpha = 0.45f),
                start = Offset(w * 0.14f, h * 0.36f),
                end = Offset(w * 0.86f, h * 0.36f),
                strokeWidth = 0.7.dp.toPx()
            )
            drawLine(
                color = GoldFoilMid.copy(alpha = 0.45f),
                start = Offset(w * 0.14f, h * 0.64f),
                end = Offset(w * 0.86f, h * 0.64f),
                strokeWidth = 0.7.dp.toPx()
            )
            // Flanking micro suit pips
            drawSuitPip(suit, Offset(w * 0.22f, h * 0.5f), w * 0.22f)
            drawSuitPip(suit, Offset(w * 0.78f, h * 0.5f), w * 0.22f)
        }

        // Regal serif rank crest in the medallion center
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(IvoryTop)
                .border(1.dp, GoldFoilMid, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = rank,
                color = suit.primaryColor,
                fontFamily = FontFamily.Serif,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun NumberPipLayout(rank: String, suit: CardSuit) {
    val count = rank.toIntOrNull() ?: 7
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pip = (w * 0.28f).coerceAtMost(h * 0.18f)
        val leftX = w * 0.25f
        val midX = w * 0.50f
        val rightX = w * 0.75f

        val positions: List<Pair<Offset, Boolean>> = when (count) {
            7 -> listOf(
                Offset(leftX, h * 0.16f) to false,
                Offset(rightX, h * 0.16f) to false,
                Offset(midX, h * 0.33f) to false,
                Offset(leftX, h * 0.50f) to false,
                Offset(rightX, h * 0.50f) to false,
                Offset(leftX, h * 0.84f) to true,
                Offset(rightX, h * 0.84f) to true
            )
            8 -> listOf(
                Offset(leftX, h * 0.15f) to false,
                Offset(rightX, h * 0.15f) to false,
                Offset(midX, h * 0.32f) to false,
                Offset(leftX, h * 0.50f) to false,
                Offset(rightX, h * 0.50f) to false,
                Offset(midX, h * 0.68f) to true,
                Offset(leftX, h * 0.85f) to true,
                Offset(rightX, h * 0.85f) to true
            )
            9 -> listOf(
                Offset(leftX, h * 0.14f) to false,
                Offset(rightX, h * 0.14f) to false,
                Offset(leftX, h * 0.38f) to false,
                Offset(rightX, h * 0.38f) to false,
                Offset(midX, h * 0.50f) to false,
                Offset(leftX, h * 0.62f) to true,
                Offset(rightX, h * 0.62f) to true,
                Offset(leftX, h * 0.86f) to true,
                Offset(rightX, h * 0.86f) to true
            )
            else -> listOf(
                Offset(leftX, h * 0.13f) to false,
                Offset(rightX, h * 0.13f) to false,
                Offset(midX, h * 0.27f) to false,
                Offset(leftX, h * 0.40f) to false,
                Offset(rightX, h * 0.40f) to false,
                Offset(leftX, h * 0.60f) to true,
                Offset(rightX, h * 0.60f) to true,
                Offset(midX, h * 0.73f) to true,
                Offset(leftX, h * 0.87f) to true,
                Offset(rightX, h * 0.87f) to true
            )
        }

        for ((pos, inverted) in positions) {
            if (inverted) {
                rotate(degrees = 180f, pivot = pos) {
                    drawSuitPip(suit, pos, pip)
                }
            } else {
                drawSuitPip(suit, pos, pip)
            }
        }
    }
}

@Composable
private fun PremiumJokerCard(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(width = 80.dp, height = 118.dp),
        shape = RoundedCornerShape(10.dp),
        color = JokerVelvetBottom,
        shadowElevation = 14.dp,
        border = BorderStroke(
            width = 1.4.dp,
            brush = Brush.linearGradient(
                colors = listOf(GoldFoilLight, AppColors.GoldPrimary, GoldFoilDark, GoldFoilLight)
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(JokerVelvetTop, Color(0xFF13192C), JokerVelvetBottom)
                    )
                )
        ) {
            // Ornate metallic gold double frame & tiny ruby/gold corner pips
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.minDimension <= 0f) return@Canvas
                val inset = 4.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(GoldFoilLight, GoldFoilMid, GoldFoilLight)
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size(
                        (size.width - inset * 2f).coerceAtLeast(1f),
                        (size.height - inset * 2f).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Soft warm glow behind Joker medallion
                val jokerGlowRadius = (size.width * 0.56f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AppColors.GoldPrimary.copy(alpha = 0.34f),
                            Color(0xFFD61F3C).copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = jokerGlowRadius
                    ),
                    radius = jokerGlowRadius,
                    center = Offset(size.width / 2f, size.height / 2f)
                )

                // Top-right & bottom-left tiny heart/diamond sparkle emblems
                drawSuitPip(CardSuit.HEART, Offset(size.width - 10.dp.toPx(), 11.dp.toPx()), 7.dp.toPx())
                drawSuitPip(CardSuit.DIAMOND, Offset(10.dp.toPx(), size.height - 11.dp.toPx()), 7.dp.toPx())
            }

            // Vertical gold "J O K E R" index on top-left
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                listOf("J", "O", "K", "E", "R").forEach { letter ->
                    Text(
                        text = letter,
                        color = GoldFoilLight,
                        fontFamily = FontFamily.Serif,
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 6.5.sp
                    )
                }
            }

            // Upside-down vertical "J O K E R" index on bottom-right
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 6.dp)
                    .graphicsLayer { rotationZ = 180f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                listOf("J", "O", "K", "E", "R").forEach { letter ->
                    Text(
                        text = letter,
                        color = GoldFoilLight,
                        fontFamily = FontFamily.Serif,
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 6.5.sp
                    )
                }
            }

            // Center gold-rimmed Joker portrait medallion + crown crest + JOKER ribbon
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(modifier = Modifier.size(width = 24.dp, height = 10.dp)) {
                    drawMiniCrown(
                        center = Offset(size.width / 2f, size.height / 2f),
                        crownWidth = size.width * 0.92f,
                        crownHeight = size.height * 0.85f,
                        color = GoldFoilMid,
                        highlight = GoldFoilLight
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 64.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(
                            width = 1.6.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(GoldFoilLight, AppColors.GoldPrimary, GoldFoilDark)
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(2.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.joker_logo),
                        contentDescription = "Royal Joker Card",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color(0xFF9F1239), Color(0xFFD61F3C), Color(0xFF9F1239))
                            )
                        )
                        .border(0.6.dp, GoldFoilLight, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "JOKER",
                        color = GoldFoilLight,
                        fontFamily = FontFamily.Serif,
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp,
                        lineHeight = 8.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SuitPipIcon(suit: CardSuit, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        drawSuitPip(
            suit = suit,
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            pipSize = this.size.minDimension
        )
    }
}

private fun DrawScope.drawSuitPip(suit: CardSuit, center: Offset, pipSize: Float) {
    if (pipSize <= 0f) return
    val half = pipSize / 2f
    val brush = Brush.linearGradient(
        colors = listOf(suit.primaryColor, suit.deepColor),
        start = Offset(center.x - half, center.y - half),
        end = Offset(center.x + half, center.y + half)
    )

    when (suit) {
        CardSuit.HEART -> {
            val path = Path().apply {
                moveTo(center.x, center.y + half * 0.92f)
                cubicTo(
                    center.x - half * 1.18f, center.y + half * 0.20f,
                    center.x - half * 1.08f, center.y - half * 0.88f,
                    center.x - half * 0.44f, center.y - half * 0.88f
                )
                cubicTo(
                    center.x - half * 0.14f, center.y - half * 0.88f,
                    center.x, center.y - half * 0.56f,
                    center.x, center.y - half * 0.34f
                )
                cubicTo(
                    center.x, center.y - half * 0.56f,
                    center.x + half * 0.14f, center.y - half * 0.88f,
                    center.x + half * 0.44f, center.y - half * 0.88f
                )
                cubicTo(
                    center.x + half * 1.08f, center.y - half * 0.88f,
                    center.x + half * 1.18f, center.y + half * 0.20f,
                    center.x, center.y + half * 0.92f
                )
                close()
            }
            drawPath(path = path, brush = brush)
            // Subtle specular gleam on left lobe
            drawCircle(
                color = Color.White.copy(alpha = 0.26f),
                radius = half * 0.16f,
                center = Offset(center.x - half * 0.42f, center.y - half * 0.44f)
            )
        }

        CardSuit.DIAMOND -> {
            // Classic casino curved-edge diamond
            val path = Path().apply {
                moveTo(center.x, center.y - half * 0.98f)
                quadraticTo(
                    center.x + half * 0.26f, center.y - half * 0.26f,
                    center.x + half * 0.84f, center.y
                )
                quadraticTo(
                    center.x + half * 0.26f, center.y + half * 0.26f,
                    center.x, center.y + half * 0.98f
                )
                quadraticTo(
                    center.x - half * 0.26f, center.y + half * 0.26f,
                    center.x - half * 0.84f, center.y
                )
                quadraticTo(
                    center.x - half * 0.26f, center.y - half * 0.26f,
                    center.x, center.y - half * 0.98f
                )
                close()
            }
            drawPath(path = path, brush = brush)
            // Subtle top-left ruby facet highlight
            val facet = Path().apply {
                moveTo(center.x, center.y - half * 0.72f)
                lineTo(center.x, center.y)
                lineTo(center.x - half * 0.52f, center.y)
                close()
            }
            drawPath(path = facet, color = Color.White.copy(alpha = 0.22f))
        }

        CardSuit.SPADE -> {
            val head = Path().apply {
                moveTo(center.x, center.y - half * 0.96f)
                cubicTo(
                    center.x + half * 1.12f, center.y - half * 0.14f,
                    center.x + half * 1.05f, center.y + half * 0.72f,
                    center.x + half * 0.40f, center.y + half * 0.64f
                )
                cubicTo(
                    center.x + half * 0.16f, center.y + half * 0.61f,
                    center.x + half * 0.08f, center.y + half * 0.44f,
                    center.x, center.y + half * 0.30f
                )
                cubicTo(
                    center.x - half * 0.08f, center.y + half * 0.44f,
                    center.x - half * 0.16f, center.y + half * 0.61f,
                    center.x - half * 0.40f, center.y + half * 0.64f
                )
                cubicTo(
                    center.x - half * 1.05f, center.y + half * 0.72f,
                    center.x - half * 1.12f, center.y - half * 0.14f,
                    center.x, center.y - half * 0.96f
                )
                close()
            }
            val stem = Path().apply {
                moveTo(center.x, center.y + half * 0.22f)
                quadraticTo(
                    center.x + half * 0.08f, center.y + half * 0.78f,
                    center.x + half * 0.34f, center.y + half * 0.94f
                )
                lineTo(center.x - half * 0.34f, center.y + half * 0.94f)
                quadraticTo(
                    center.x - half * 0.08f, center.y + half * 0.78f,
                    center.x, center.y + half * 0.22f
                )
                close()
            }
            drawPath(path = head, brush = brush)
            drawPath(path = stem, brush = brush)
        }

        CardSuit.CLUB -> {
            val lobeR = half * 0.40f
            drawCircle(brush = brush, radius = lobeR, center = Offset(center.x, center.y - half * 0.44f))
            drawCircle(brush = brush, radius = lobeR, center = Offset(center.x - half * 0.46f, center.y + half * 0.14f))
            drawCircle(brush = brush, radius = lobeR, center = Offset(center.x + half * 0.46f, center.y + half * 0.14f))
            drawCircle(brush = brush, radius = lobeR * 0.55f, center = Offset(center.x, center.y + half * 0.02f))
            val stem = Path().apply {
                moveTo(center.x, center.y + half * 0.12f)
                quadraticTo(
                    center.x + half * 0.08f, center.y + half * 0.76f,
                    center.x + half * 0.34f, center.y + half * 0.94f
                )
                lineTo(center.x - half * 0.34f, center.y + half * 0.94f)
                quadraticTo(
                    center.x - half * 0.08f, center.y + half * 0.76f,
                    center.x, center.y + half * 0.12f
                )
                close()
            }
            drawPath(path = stem, brush = brush)
        }
    }
}

private fun DrawScope.drawMiniCrown(
    center: Offset,
    crownWidth: Float,
    crownHeight: Float,
    color: Color,
    highlight: Color
) {
    if (crownWidth <= 0f || crownHeight <= 0f) return
    val hw = crownWidth / 2f
    val hh = crownHeight / 2f
    val path = Path().apply {
        moveTo(center.x - hw * 0.85f, center.y + hh)
        lineTo(center.x - hw, center.y - hh * 0.45f)
        lineTo(center.x - hw * 0.42f, center.y + hh * 0.10f)
        lineTo(center.x, center.y - hh)
        lineTo(center.x + hw * 0.42f, center.y + hh * 0.10f)
        lineTo(center.x + hw, center.y - hh * 0.45f)
        lineTo(center.x + hw * 0.85f, center.y + hh)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(highlight, color),
            startY = center.y - hh,
            endY = center.y + hh
        )
    )
    val jewelR = (crownHeight * 0.14f).coerceAtLeast(1.2f)
    drawCircle(highlight, jewelR, Offset(center.x, center.y - hh))
    drawCircle(highlight, jewelR * 0.85f, Offset(center.x - hw, center.y - hh * 0.45f))
    drawCircle(highlight, jewelR * 0.85f, Offset(center.x + hw, center.y - hh * 0.45f))
}
