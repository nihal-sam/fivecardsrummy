package com.example.fivecardsrummy.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPlayersOverlay(
    maxAllowed: Int,
    totalMaxPlayers: Int = 15,
    initialPlayerCount: Int? = null,
    onAddPlayers: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sanitizedInitial = initialPlayerCount?.coerceIn(1, maxAllowed.coerceAtLeast(1))
    var selectedCount by remember(sanitizedInitial) { mutableStateOf(sanitizedInitial) }
    var countInput by remember { mutableStateOf(sanitizedInitial?.toString() ?: "") }
    var countError by remember { mutableStateOf<String?>(null) }
    val names = remember(sanitizedInitial) {
        mutableStateListOf<String>().apply {
            if (sanitizedInitial != null) {
                repeat(sanitizedInitial) { add("") }
            }
        }
    }

    BackHandler {
        if (selectedCount != null) {
            selectedCount = null
            names.clear()
        } else {
            onDismiss()
        }
    }

    val quickCounts = remember(maxAllowed) {
        listOf(2, 4, 5, 6, 8, 9, 10, 12, 15).filter { it <= maxAllowed }
    }

    val proceedWithCount: (Int) -> Unit = { count ->
        selectedCount = count
        names.clear()
        repeat(count) { names.add("") }
    }

    val tryConfirmCount = {
        val parsed = countInput.trim().toIntOrNull()
        when {
            parsed == null || parsed < 1 -> {
                countError = "Please enter a number between 1 and $maxAllowed"
            }
            parsed > maxAllowed -> {
                countError = "Maximum $maxAllowed players can be added (Max $totalMaxPlayers total)"
            }
            else -> {
                countError = null
                proceedWithCount(parsed)
            }
        }
    }

    val activeCount = selectedCount
    if (activeCount == null) {
        // Step 1: Compact centered luxury modal for player count (1 to 15)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(24.dp),
                color = AppColors.CardSlate,
                border = BorderStroke(1.5.dp, AppColors.GoldPrimary),
                shadowElevation = 16.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedSweepHeader(
                        title = stringResource(R.string.add_players_title),
                        icon = Icons.Default.GroupAdd,
                        gradientColors = listOf(AppColors.GoldMuted, AppColors.GoldPrimary),
                        foregroundColor = AppColors.DarkSlate,
                        onClose = onDismiss
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.enter_player_count_prompt),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Enter 1 to $maxAllowed players (Max $totalMaxPlayers)",
                            color = AppColors.TextMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = countInput,
                            onValueChange = { next ->
                                if (next.all { it.isDigit() } && next.length <= 2) {
                                    countInput = next
                                    countError = null
                                }
                            },
                            placeholder = {
                                Text(
                                    text = "1 - $maxAllowed",
                                    color = AppColors.TextSubtle,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = AppColors.GoldPrimary,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { tryConfirmCount() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = AppColors.DarkSlate,
                                unfocusedContainerColor = AppColors.DarkSlate,
                                focusedBorderColor = AppColors.GoldPrimary,
                                unfocusedBorderColor = AppColors.GoldPrimary.copy(alpha = 0.45f),
                                cursorColor = AppColors.GoldPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_count_input")
                        )

                        if (countError != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = countError!!,
                                color = AppColors.RedAccent,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (quickCounts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                quickCounts.forEach { preset ->
                                    val isSelected = countInput.trim().toIntOrNull() == preset
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                countInput = preset.toString()
                                                countError = null
                                            }
                                            .testTag("player_count_chip_$preset"),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) AppColors.GoldPrimary else AppColors.DarkSlate,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) AppColors.GoldPrimary else AppColors.GoldPrimary.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Text(
                                            text = "$preset",
                                            color = if (isSelected) AppColors.DarkSlate else AppColors.GoldPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = tryConfirmCount,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("continue_player_count_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.GoldPrimary,
                                contentColor = AppColors.DarkSlate
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.continue_action),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.5.sp
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Step 2: Full-Screen Luxury Roster Entry (100% keyboard-safe & visible for all 1..15 players)
        PlayerNamesRosterSheet(
            playerCount = activeCount,
            names = names,
            onBack = {
                selectedCount = null
                names.clear()
            },
            onDismiss = onDismiss,
            onConfirm = { finalNames ->
                onAddPlayers(finalNames)
            }
        )
    }
}

@Composable
private fun PlayerNamesRosterSheet(
    playerCount: Int,
    names: MutableList<String>,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val chipRowState = rememberLazyListState()
    val focusRequesters = remember(playerCount) { List(playerCount) { FocusRequester() } }

    var focusedIndex by remember(playerCount) { mutableIntStateOf(0) }
    var highlightMissing by remember(playerCount) { mutableStateOf(false) }
    var missingBannerText by remember(playerCount) { mutableStateOf<String?>(null) }

    val filledCount = names.count { it.isNotBlank() }
    val allFilled = filledCount == playerCount && playerCount > 0
    val animatedProgress by animateFloatAsState(
        targetValue = if (playerCount > 0) filledCount.toFloat() / playerCount else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "roster_progress"
    )

    val jumpToPlayer: (Int) -> Unit = { targetIdx ->
        if (targetIdx in 0 until playerCount) {
            focusedIndex = targetIdx
            scope.launch {
                listState.animateScrollToItem((targetIdx - 1).coerceAtLeast(0))
                chipRowState.animateScrollToItem((targetIdx - 2).coerceAtLeast(0))
                delay(40L)
                runCatching { focusRequesters[targetIdx].requestFocus() }
            }
        }
    }

    val trySubmit = {
        val trimmed = names.map { it.trim() }
        val firstEmpty = trimmed.indexOfFirst { it.isEmpty() }
        if (firstEmpty != -1) {
            highlightMissing = true
            val missingCount = trimmed.count { it.isEmpty() }
            missingBannerText = if (missingCount == 1) {
                "Enter Player ${firstEmpty + 1}'s name to continue"
            } else {
                "Enter Player ${firstEmpty + 1}'s name ($missingCount left)"
            }
            jumpToPlayer(firstEmpty)
        } else {
            highlightMissing = false
            missingBannerText = null
            onConfirm(trimmed)
        }
    }

    // Auto-focus Player 1 when opening the roster
    LaunchedEffect(playerCount) {
        delay(120L)
        runCatching { focusRequesters.firstOrNull()?.requestFocus() }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = AppColors.DeepCasino
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            // Sticky Gold Sweep Header
            AnimatedSweepHeader(
                title = stringResource(R.string.enter_names_title),
                icon = Icons.Default.GroupAdd,
                gradientColors = listOf(AppColors.GoldMuted, AppColors.GoldPrimary),
                foregroundColor = AppColors.DarkSlate,
                onClose = onDismiss,
                leadingExtra = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("roster_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to player count",
                            tint = AppColors.DarkSlate
                        )
                    }
                },
                trailingExtra = {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (allFilled) AppColors.EmeraldShow else AppColors.DarkSlate
                    ) {
                        Text(
                            text = "$filledCount / $playerCount",
                            color = if (allFilled) Color.White else AppColors.GoldPrimary,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            )

            // Progress Bar + Quick-Jump Numbered Player Strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.DarkSlate)
                    .padding(top = 10.dp, bottom = 10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (allFilled) AppColors.EmeraldShow else AppColors.GoldPrimary,
                    trackColor = AppColors.CardSlate,
                    strokeCap = StrokeCap.Round
                )

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    state = chipRowState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(names) { idx, nameVal ->
                        val isFilled = nameVal.isNotBlank()
                        val isFocused = idx == focusedIndex
                        val isMissing = highlightMissing && !isFilled
                        val chipBg = when {
                            isFilled -> AppColors.EmeraldShow.copy(alpha = 0.22f)
                            isFocused -> AppColors.GoldPrimary.copy(alpha = 0.22f)
                            isMissing -> AppColors.RedAccent.copy(alpha = 0.2f)
                            else -> AppColors.CardSlate
                        }
                        val chipBorder = when {
                            isFocused -> AppColors.GoldPrimary
                            isMissing -> AppColors.RedAccent
                            isFilled -> AppColors.EmeraldShow
                            else -> AppColors.BorderSubtle
                        }
                        val chipTextColor = when {
                            isFocused -> AppColors.GoldPrimary
                            isMissing -> AppColors.RedAccent
                            isFilled -> AppColors.GreenAccent
                            else -> AppColors.TextSecondary
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { jumpToPlayer(idx) }
                                .testTag("roster_jump_chip_$idx"),
                            shape = RoundedCornerShape(10.dp),
                            color = chipBg,
                            border = BorderStroke(if (isFocused) 1.5.dp else 1.dp, chipBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isFilled) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = AppColors.GreenAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = if (isFilled) {
                                        "${idx + 1}. ${nameVal.trim().take(8)}"
                                    } else {
                                        "P${idx + 1}"
                                    },
                                    color = chipTextColor,
                                    fontSize = 12.sp,
                                    fontWeight = if (isFocused || isFilled) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = missingBannerText != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = missingBannerText.orEmpty(),
                        color = AppColors.RedAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Full-Height Scrollable Player Name List (uses 100% of space above keyboard)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(names) { idx, nameVal ->
                    val isFilled = nameVal.isNotBlank()
                    val isFocused = idx == focusedIndex
                    val isMissing = highlightMissing && !isFilled
                    val isLast = idx == playerCount - 1

                    PlayerNameInputRow(
                        playerNumber = idx + 1,
                        value = nameVal,
                        isFilled = isFilled,
                        isFocused = isFocused,
                        isMissing = isMissing,
                        isLast = isLast,
                        focusRequester = focusRequesters[idx],
                        onFocus = {
                            focusedIndex = idx
                            scope.launch {
                                chipRowState.animateScrollToItem((idx - 2).coerceAtLeast(0))
                            }
                        },
                        onValueChange = { next ->
                            names[idx] = next.take(50)
                            if (next.isNotBlank() && missingBannerText != null) {
                                missingBannerText = null
                            }
                        },
                        onNextOrDone = {
                            if (!isLast) {
                                jumpToPlayer(idx + 1)
                            } else {
                                trySubmit()
                            }
                        }
                    )
                }
            }

            // Sticky Bottom Action Bar (always docked right above the keyboard)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = AppColors.DarkSlate,
                border = BorderStroke(1.dp, AppColors.BorderSubtle),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!allFilled) {
                        OutlinedButton(
                            onClick = {
                                for (i in 0 until names.size) {
                                    if (names[i].isBlank()) {
                                        names[i] = "Player ${i + 1}"
                                    }
                                }
                                highlightMissing = false
                                missingBannerText = null
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("autofill_empty_players_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, AppColors.GoldPrimary.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = AppColors.GoldPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Fill Rest",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = trySubmit,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("confirm_add_players_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (allFilled) AppColors.EmeraldShow else AppColors.GoldPrimary,
                            contentColor = if (allFilled) Color.White else AppColors.DarkSlate
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (allFilled) Icons.Default.Check else Icons.Default.GroupAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (playerCount == 1) {
                                "ADD 1 PLAYER"
                            } else {
                                "ADD $playerCount PLAYERS"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerNameInputRow(
    playerNumber: Int,
    value: String,
    isFilled: Boolean,
    isFocused: Boolean,
    isMissing: Boolean,
    isLast: Boolean,
    focusRequester: FocusRequester,
    onFocus: () -> Unit,
    onValueChange: (String) -> Unit,
    onNextOrDone: () -> Unit
) {
    val borderColor = when {
        isFocused -> AppColors.GoldPrimary
        isMissing -> AppColors.RedAccent
        isFilled -> AppColors.EmeraldShow.copy(alpha = 0.55f)
        else -> AppColors.BorderSubtle
    }
    val badgeBg = when {
        isFilled -> AppColors.EmeraldShow
        isFocused -> AppColors.GoldPrimary
        isMissing -> AppColors.RedAccent
        else -> AppColors.DarkSlate
    }
    val badgeFg = when {
        isFocused && !isFilled -> AppColors.DarkSlate
        isFilled || isMissing -> Color.White
        else -> AppColors.GoldPrimary
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AppColors.CardSlate,
        border = BorderStroke(if (isFocused || isMissing) 1.5.dp else 1.dp, borderColor),
        shadowElevation = if (isFocused) 6.dp else 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Numbered circular badge (turns emerald checkmark when filled)
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
                    .border(
                        width = 1.dp,
                        color = if (isFilled || isFocused || isMissing) Color.Transparent else AppColors.GoldPrimary.copy(alpha = 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isFilled) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Player $playerNumber entered",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "$playerNumber",
                        color = badgeFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Clean inline input field
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = if (isMissing) "Enter Player $playerNumber Name *" else "Player $playerNumber Name",
                        color = if (isMissing) AppColors.RedAccent.copy(alpha = 0.85f) else AppColors.TextSubtle,
                        fontSize = 16.sp
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    cursorBrush = SolidColor(AppColors.GoldPrimary),
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = if (isLast) ImeAction.Done else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { onNextOrDone() },
                        onDone = { onNextOrDone() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                onFocus()
                            }
                        }
                        .testTag("player_name_input_${playerNumber - 1}")
                )
            }

            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear Player $playerNumber name",
                        tint = AppColors.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
