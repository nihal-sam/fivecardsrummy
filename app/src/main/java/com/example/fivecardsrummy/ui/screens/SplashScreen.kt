package com.example.fivecardsrummy.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.audio.AppAudioManager
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.ui.components.ShimmerGoldText
import com.example.fivecardsrummy.ui.theme.AppColors
import com.example.fivecardsrummy.ui.theme.OutfitFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI

private val EaseOutBackSplash = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val cardRotation = remember { Animatable(0f) }
    val cardScale = remember { Animatable(0f) }
    val cardSlideY = remember { Animatable(0f) }

    val textFade = remember { Animatable(0f) }
    val textScale = remember { Animatable(0.6f) }

    val byNihalFade = remember { Animatable(0f) }
    val byNihalSlideY = remember { Animatable(30f) }

    val hideFade = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        val deviceRegJob = launch(Dispatchers.IO) {
            withTimeoutOrNull(2500L) {
                FiveCardsRemoteRepository.getInstance(context).registerDeviceSilently()
            }
        }
        AppAudioManager.playIntro(context)
        delay(300L)

        // Card 3D spin + scale + upward slide
        val spinJob = launch {
            cardRotation.animateTo(
                targetValue = 900f, // 5 * 180 deg = 5 * pi
                animationSpec = tween(durationMillis = 2000, easing = FastOutSlowInEasing)
            )
        }
        val scaleJob = launch {
            cardScale.animateTo(
                targetValue = 1.15f,
                animationSpec = tween(durationMillis = 1400, easing = EaseOutBackSplash)
            )
        }
        val slideJob = launch {
            delay(1200L)
            cardSlideY.animateTo(
                targetValue = -28f,
                animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
            )
        }
        spinJob.join()
        scaleJob.join()
        slideJob.join()

        // Title reveal
        val tFade = launch {
            textFade.animateTo(1f, animationSpec = tween(900))
        }
        val tScale = launch {
            textScale.animateTo(1f, animationSpec = tween(1100, easing = EaseOutBackSplash))
        }
        tFade.join()
        tScale.join()

        // "BY NIHAL" reveal
        val bFade = launch {
            byNihalFade.animateTo(1f, animationSpec = tween(700))
        }
        val bSlide = launch {
            byNihalSlideY.animateTo(0f, animationSpec = tween(750, easing = FastOutSlowInEasing))
        }
        bFade.join()
        bSlide.join()

        delay(700L)
        deviceRegJob.join()

        hideFade.animateTo(0f, animationSpec = tween(450))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.DeepCasino)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            val rotMod = ((cardRotation.value % 360f) + 360f) % 360f
            val isBack = rotMod in 90f..270f

            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = hideFade.value
                    translationY = with(density) { cardSlideY.value.dp.toPx() }
                    scaleX = cardScale.value
                    scaleY = cardScale.value
                    rotationY = cardRotation.value
                    cameraDistance = 14f * density.density
                }
            ) {
                if (isBack) {
                    // Counter-mirror back face so joker image isn't horizontally flipped
                    Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                        SplashCardBack()
                    }
                } else {
                    SplashCardFront()
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textFade.value
                    scaleX = textScale.value
                    scaleY = textScale.value
                }
            ) {
                ShimmerGoldText(
                    text = stringResource(R.string.app_title_uppercase),
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier.graphicsLayer {
                        alpha = byNihalFade.value * hideFade.value
                        translationY = with(density) { byNihalSlideY.value.dp.toPx() }
                    }
                ) {
                    ShimmerGoldText(
                        text = stringResource(R.string.by_nihal),
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 4.sp
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SplashCardFront() {
    val redSuit = Color(0xFFC62828)
    Surface(
        modifier = Modifier.size(width = 130.dp, height = 190.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        shadowElevation = 20.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
                    .border(
                        width = 1.dp,
                        color = redSuit.copy(alpha = 0.3f),
                        shape = RoundedCornerShape(6.dp)
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "A",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = redSuit,
                    lineHeight = 24.sp
                )
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = redSuit,
                    modifier = Modifier.size(18.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(redSuit.copy(alpha = 0.12f), Color.Transparent)
                        ),
                        shape = CircleShape
                    )
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Ace of Hearts",
                    tint = redSuit,
                    modifier = Modifier.size(66.dp)
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 12.dp)
                    .graphicsLayer { rotationZ = 180f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "A",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = redSuit,
                    lineHeight = 24.sp
                )
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = redSuit,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SplashCardBack() {
    Surface(
        modifier = Modifier.size(width = 130.dp, height = 190.dp),
        shape = RoundedCornerShape(12.dp),
        color = AppColors.CardSlate,
        border = BorderStroke(2.dp, AppColors.GoldPrimary),
        shadowElevation = 20.dp
    ) {
        Image(
            painter = painterResource(id = R.drawable.joker_logo),
            contentDescription = "Joker Card Back",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
        )
    }
}
