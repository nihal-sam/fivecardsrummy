package com.example.fivecardsrummy.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.ui.components.ShimmerGoldText
import com.example.fivecardsrummy.ui.theme.AccentPaletteOption
import com.example.fivecardsrummy.ui.theme.AppColors
import com.example.fivecardsrummy.ui.theme.BackgroundPaletteOption
import com.example.fivecardsrummy.ui.theme.OutfitFontFamily
import com.example.fivecardsrummy.ui.theme.PremiumPalettes
import com.example.fivecardsrummy.ui.theme.SignatureThemePreset
import com.example.fivecardsrummy.ui.theme.ThemePaletteSelection
import com.example.fivecardsrummy.ui.theme.ThemePaletteStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPaletteScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeSelection = AppColors.activeSelection
    var draftBgId by remember { mutableStateOf(activeSelection.backgroundId) }
    var draftAccentId by remember { mutableStateOf(activeSelection.accentId) }

    val draftSelection = remember(draftBgId, draftAccentId) {
        ThemePaletteSelection(backgroundId = draftBgId, accentId = draftAccentId)
    }
    val draftBg = remember(draftSelection) { draftSelection.resolveBackground() }
    val draftAccent = remember(draftSelection) { draftSelection.resolveAccent() }
    val hasChanges = draftBgId != activeSelection.backgroundId ||
        draftAccentId != activeSelection.accentId
    val appliedMessage = stringResource(R.string.palette_applied_message)

    Scaffold(
        containerColor = AppColors.DarkSlate,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = AppColors.GoldPrimary,
                    contentColor = AppColors.DarkSlate
                )
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppColors.CardSlate,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("palette_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.color_palette_title),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        bottomBar = {
            Surface(
                color = AppColors.DeepCasino,
                tonalElevation = 8.dp,
                border = BorderStroke(1.dp, AppColors.BorderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                draftBgId = PremiumPalettes.DEFAULT_BG_ID
                                draftAccentId = PremiumPalettes.DEFAULT_ACCENT_ID
                            },
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("reset_palette_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AppColors.BorderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = AppColors.TextSecondary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.reset_default),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }

                        val buttonAccent by animateColorAsState(
                            targetValue = draftAccent.primary,
                            animationSpec = tween(260),
                            label = "apply_btn_accent"
                        )
                        val buttonTextBg by animateColorAsState(
                            targetValue = draftBg.deepCasino,
                            animationSpec = tween(260),
                            label = "apply_btn_fg"
                        )

                        Button(
                            onClick = {
                                ThemePaletteStore.saveAndApply(context, draftSelection)
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(appliedMessage)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("apply_palette_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonAccent,
                                contentColor = buttonTextBg
                            ),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasChanges) {
                                    stringResource(R.string.apply_colors)
                                } else {
                                    stringResource(R.string.applied_active)
                                },
                                fontWeight = FontWeight.Black,
                                fontSize = 15.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PaletteSectionHeader(
                            title = stringResource(R.string.live_preview),
                            subtitle = "${draftBg.name}  •  ${draftAccent.name}",
                            accentColor = draftAccent.primary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LivePalettePreviewCard(
                            bg = draftBg,
                            accent = draftAccent
                        )
                    }
                }

                item {
                    Column {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            PaletteSectionHeader(
                                title = stringResource(R.string.signature_themes),
                                subtitle = stringResource(R.string.signature_themes_subtitle),
                                accentColor = draftAccent.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(PremiumPalettes.signaturePresets, key = { it.id }) { preset ->
                                val isSelected = draftBgId == preset.backgroundId &&
                                    draftAccentId == preset.accentId
                                SignaturePresetCard(
                                    preset = preset,
                                    isSelected = isSelected,
                                    onClick = {
                                        draftBgId = preset.backgroundId
                                        draftAccentId = preset.accentId
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PaletteSectionHeader(
                            title = stringResource(R.string.background_colors),
                            subtitle = stringResource(R.string.background_colors_subtitle),
                            accentColor = draftAccent.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val bgRows = remember { PremiumPalettes.backgrounds.chunked(2) }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            bgRows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { option ->
                                        BackgroundSwatchTile(
                                            option = option,
                                            accentColor = draftAccent.primary,
                                            isSelected = draftBgId == option.id,
                                            onClick = { draftBgId = option.id },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PaletteSectionHeader(
                            title = stringResource(R.string.accent_gold_colors),
                            subtitle = stringResource(R.string.accent_gold_colors_subtitle),
                            accentColor = draftAccent.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val accentRows = remember { PremiumPalettes.accents.chunked(2) }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            accentRows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEach { option ->
                                        AccentSwatchTile(
                                            option = option,
                                            isSelected = draftAccentId == option.id,
                                            onClick = { draftAccentId = option.id },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteSectionHeader(
    title: String,
    subtitle: String,
    accentColor: Color
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                color = Color.White,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
                letterSpacing = 1.6.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = AppColors.TextMuted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun LivePalettePreviewCard(
    bg: BackgroundPaletteOption,
    accent: AccentPaletteOption
) {
    val animDark by animateColorAsState(bg.darkSlate, tween(300), label = "prev_dark")
    val animDeep by animateColorAsState(bg.deepCasino, tween(300), label = "prev_deep")
    val animCard by animateColorAsState(bg.cardSlate, tween(300), label = "prev_card")
    val animPrimary by animateColorAsState(accent.primary, tween(300), label = "prev_primary")
    val animAmber by animateColorAsState(accent.amber, tween(300), label = "prev_amber")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = animDark,
        border = BorderStroke(1.5.dp, animPrimary.copy(alpha = 0.7f)),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(animCard, animDark),
                        radius = 700f
                    )
                )
        ) {
            // Miniature Top App Bar + Tab indicator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(animDeep)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ShimmerGoldText(
                        text = stringResource(R.string.app_title_uppercase),
                        baseColor = animPrimary,
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            letterSpacing = 1.8.sp
                        )
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = animPrimary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, animPrimary.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = animPrimary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PREVIEW",
                                color = animPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.tab_five_cards),
                            color = animPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(animPrimary)
                        )
                    }
                    Text(
                        text = stringResource(R.string.tab_rummy),
                        color = AppColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Miniature Room Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.five_cards_room),
                            color = Color.White,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = 1.8.sp
                        )
                        Text(
                            text = "Target 100 • 4 Players",
                            color = AppColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    brush = Brush.horizontalGradient(listOf(animAmber, animPrimary))
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.new_game),
                                color = animDeep,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Miniature Match History Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = animDeep,
                    border = BorderStroke(1.dp, animPrimary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = animPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FINISHED • WINNER: NIHAL",
                                color = animPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "All pages & scoreboards update together",
                                color = AppColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(animCard)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.view),
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SignaturePresetCard(
    preset: SignatureThemePreset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bg = remember(preset) {
        ThemePaletteSelection(preset.backgroundId, preset.accentId).resolveBackground()
    }
    val accent = remember(preset) {
        ThemePaletteSelection(preset.backgroundId, preset.accentId).resolveAccent()
    }

    Surface(
        modifier = Modifier
            .width(156.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("preset_${preset.id}"),
        shape = RoundedCornerShape(16.dp),
        color = bg.darkSlate,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accent.primary else AppColors.BorderSubtle
        ),
        shadowElevation = if (isSelected) 8.dp else 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(bg.cardSlate, bg.deepCasino)
                    )
                )
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Layered dual color swatch orbs
                Box(contentAlignment = Alignment.CenterStart) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(bg.darkSlate)
                            .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = 18.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(accent.primary, accent.muted)
                                )
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                    )
                }

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accent.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = bg.deepCasino,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = preset.name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.tagline,
                color = accent.primary.copy(alpha = 0.9f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BackgroundSwatchTile(
    option: BackgroundPaletteOption,
    accentColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("bg_swatch_${option.id}"),
        shape = RoundedCornerShape(14.dp),
        color = AppColors.CardSlate,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accentColor else AppColors.BorderSubtle
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // 3-tier surface strip preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(option.deepCasino)
                )
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .fillMaxSize()
                        .background(option.darkSlate)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(option.cardSlate)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = option.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = option.subtitle,
                        color = AppColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected background",
                            tint = option.deepCasino,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccentSwatchTile(
    option: AccentPaletteOption,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("accent_swatch_${option.id}"),
        shape = RoundedCornerShape(14.dp),
        color = AppColors.CardSlate,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) option.primary else AppColors.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Lustrous metallic gradient swatch orb
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f), option.primary, option.muted)
                        )
                    )
                    .border(1.2.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected accent",
                        tint = AppColors.DeepCasino,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.name,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(option.muted, option.amber, option.primary)
                            )
                        )
                )
            }
        }
    }
}
