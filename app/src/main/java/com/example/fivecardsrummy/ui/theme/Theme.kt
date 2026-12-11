package com.example.fivecardsrummy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.R

object AppColors {
    var activeSelection by mutableStateOf(ThemePaletteSelection())
        private set

    var DarkSlate by mutableStateOf(Color(0xFF0F172A))
        private set
    var DeepCasino by mutableStateOf(Color(0xFF0B1319))
        private set
    var CardSlate by mutableStateOf(Color(0xFF1E293B))
        private set
    val EliminatedRedBg = Color(0xFF3B1E22)

    var GoldPrimary by mutableStateOf(Color(0xFFFFD700))
        private set
    var GoldAmber by mutableStateOf(Color(0xFFFFC107))
        private set
    var GoldMuted by mutableStateOf(Color(0xFFD4AF37))
        private set

    val EmeraldShow = Color(0xFF10B981)
    val GreenAccent = Color(0xFF69F0AE)
    val RedAccent = Color(0xFFFF5252)
    val RedDark = Color(0xFF7F1D1D)
    val BlueAccent = Color(0xFF448AFF)
    val BlueHeaderStart = Color(0xFF2563EB)
    val BlueHeaderEnd = Color(0xFF3B82F6)
    val OrangeAccent = Color(0xFFFFAB40)

    val TextPrimary = Color.White
    val TextSecondary = Color(0xB3FFFFFF)
    val TextMuted = Color(0x8AFFFFFF)
    val TextSubtle = Color(0x3DFFFFFF)
    val BorderSubtle = Color(0x1AFFFFFF)

    fun applySelection(selection: ThemePaletteSelection) {
        val bg = selection.resolveBackground()
        val accent = selection.resolveAccent()
        activeSelection = ThemePaletteSelection(backgroundId = bg.id, accentId = accent.id)
        DarkSlate = bg.darkSlate
        DeepCasino = bg.deepCasino
        CardSlate = bg.cardSlate
        GoldPrimary = accent.primary
        GoldAmber = accent.amber
        GoldMuted = accent.muted
    }
}

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit, FontWeight.Normal),
    Font(R.font.outfit, FontWeight.Medium),
    Font(R.font.outfit, FontWeight.SemiBold),
    Font(R.font.outfit, FontWeight.Bold),
    Font(R.font.outfit, FontWeight.Black)
)

val PlusJakartaSansFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold)
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 28.sp,
        letterSpacing = 3.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 22.sp,
        letterSpacing = 2.sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        letterSpacing = 1.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSansFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp
    )
)

@Composable
fun FiveCardRummyTheme(content: @Composable () -> Unit) {
    val colorScheme = darkColorScheme(
        primary = AppColors.GoldPrimary,
        onPrimary = AppColors.DarkSlate,
        secondary = AppColors.BlueAccent,
        onSecondary = Color.White,
        tertiary = AppColors.EmeraldShow,
        background = AppColors.DarkSlate,
        onBackground = Color.White,
        surface = AppColors.CardSlate,
        onSurface = Color.White,
        surfaceVariant = AppColors.DeepCasino,
        onSurfaceVariant = AppColors.TextSecondary,
        error = AppColors.RedAccent,
        onError = Color.White
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
