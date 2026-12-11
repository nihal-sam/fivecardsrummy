package com.example.fivecardsrummy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.model.MatchPlayer
import com.example.fivecardsrummy.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val ElasticBounce = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

enum class RoundActionType {
    SHOW,
    WRONG_SHOW,
    FIRST_DROP,
    NEXT_DROP
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreboardModalSheet(
    players: List<MatchPlayer>,
    wrongShowPoints: Int,
    firstDropPoints: Int = 20,
    nextDropPoints: Int = 40,
    isSpeaking: Boolean,
    onSpeakAscending: () -> Unit,
    onSpeakDescending: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppColors.CardSlate.copy(alpha = 0.96f),
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            AnimatedSweepHeader(
                title = stringResource(R.string.scoreboard),
                icon = Icons.Default.Leaderboard,
                gradientColors = listOf(AppColors.BlueHeaderStart, AppColors.BlueHeaderEnd),
                foregroundColor = Color.White,
                onClose = onDismiss,
                trailingExtra = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSpeakAscending,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Read ascending",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onSpeakDescending,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Read descending",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onSpeakAscending,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "Stop speaking" else "Speak scoreboard",
                                tint = Color.White
                            )
                        }
                    }
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                AnimatedScoreboardList(
                    players = players,
                    wrongShowPoints = wrongShowPoints,
                    firstDropPoints = firstDropPoints,
                    nextDropPoints = nextDropPoints
                )
            }
        }
    }
}

@Composable
private fun AnimatedScoreboardList(
    players: List<MatchPlayer>,
    wrongShowPoints: Int,
    firstDropPoints: Int = 20,
    nextDropPoints: Int = 40
) {
    val sortedWithIndex = remember(players, wrongShowPoints, firstDropPoints, nextDropPoints) {
        players.withIndex().sortedByDescending {
            it.value.totalScore(wrongShowPoints, firstDropPoints, nextDropPoints)
        }
    }
    var isSorted by remember { mutableStateOf(false) }
    val countProgress = remember { Animatable(0f) }

    LaunchedEffect(players) {
        delay(250L)
        countProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1800, easing = EaseOutExpo)
        )
    }

    LaunchedEffect(players) {
        delay(750L)
        isSorted = true
    }

    val rankColors = listOf(
        AppColors.GoldPrimary,
        Color(0xFF38BDF8),
        Color(0xFF4ADE80),
        Color(0xFFA78BFA),
        Color(0xFFF472B6),
        Color(0xFFFBBF24),
        Color(0xFF34D399),
        Color(0xFFFB923C),
        Color(0xFF60A5FA),
        Color(0xFFF87171)
    )

    val rowHeight = 76.dp
    val totalHeight = rowHeight * players.size.coerceAtLeast(1)

    if (players.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "All players eliminated.",
                color = AppColors.TextMuted,
                fontSize = 15.sp
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
        ) {
            players.forEachIndexed { origIndex, player ->
                val targetIndex = if (isSorted) {
                    sortedWithIndex.indexOfFirst { it.index == origIndex }.coerceAtLeast(0)
                } else {
                    origIndex
                }
                val topOffset by animateDpAsState(
                    targetValue = rowHeight * targetIndex,
                    animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                    label = "rank_position"
                )
                val targetScore = player.totalScore(wrongShowPoints, firstDropPoints, nextDropPoints)
                val displayScore = (targetScore * countProgress.value).roundToInt()
                val numColor = rankColors[targetIndex % rankColors.size]

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .offset(y = topOffset),
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.DarkSlate,
                    border = BorderStroke(1.dp, AppColors.BorderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${targetIndex + 1}.",
                                color = AppColors.TextMuted,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(30.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = player.name,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "$displayScore",
                            color = numColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerSelectionDialog(
    actionType: RoundActionType,
    activePlayers: List<Pair<Int, MatchPlayer>>,
    firstDropPoints: Int = 20,
    nextDropPoints: Int = 40,
    onSelect: (playerIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val borderColor = when (actionType) {
        RoundActionType.SHOW -> AppColors.EmeraldShow
        RoundActionType.WRONG_SHOW -> AppColors.RedAccent
        RoundActionType.FIRST_DROP -> AppColors.GoldPrimary
        RoundActionType.NEXT_DROP -> AppColors.OrangeAccent
    }
    val headerGradient = when (actionType) {
        RoundActionType.SHOW -> listOf(AppColors.EmeraldShow, AppColors.GreenAccent)
        RoundActionType.WRONG_SHOW -> listOf(AppColors.RedAccent, Color(0xFFDC2626))
        RoundActionType.FIRST_DROP -> listOf(AppColors.GoldAmber, AppColors.GoldPrimary)
        RoundActionType.NEXT_DROP -> listOf(Color(0xFFEA580C), AppColors.OrangeAccent)
    }
    val headerForeground = when (actionType) {
        RoundActionType.FIRST_DROP -> AppColors.DarkSlate
        else -> Color.White
    }
    val headerIcon = when (actionType) {
        RoundActionType.SHOW -> Icons.Default.CheckCircle
        RoundActionType.WRONG_SHOW -> Icons.Default.Cancel
        RoundActionType.FIRST_DROP -> Icons.Default.ArrowDownward
        RoundActionType.NEXT_DROP -> Icons.Default.FastForward
    }
    val title = when (actionType) {
        RoundActionType.SHOW -> stringResource(R.string.select_winner)
        RoundActionType.WRONG_SHOW -> stringResource(R.string.wrong_show)
        RoundActionType.FIRST_DROP -> "${stringResource(R.string.first_drop)} (+$firstDropPoints)"
        RoundActionType.NEXT_DROP -> "${stringResource(R.string.next_drop)} (+$nextDropPoints)"
    }
    val promptText = when (actionType) {
        RoundActionType.SHOW -> stringResource(R.string.who_made_show)
        RoundActionType.WRONG_SHOW -> stringResource(R.string.who_made_wrong_show)
        RoundActionType.FIRST_DROP -> stringResource(R.string.who_first_drop)
        RoundActionType.NEXT_DROP -> stringResource(R.string.who_next_drop)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(width = 1.5.dp, color = borderColor)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedSweepHeader(
                    title = title,
                    icon = headerIcon,
                    gradientColors = headerGradient,
                    foregroundColor = headerForeground,
                    onClose = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = promptText,
                        color = AppColors.TextSecondary,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        activePlayers.forEach { (origIndex, player) ->
                            Button(
                                onClick = { onSelect(origIndex) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("select_player_$origIndex"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.DarkSlate,
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.4f)),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp, horizontal = 20.dp)
                            ) {
                                Text(
                                    text = player.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmWrongShowDialog(
    playerName: String,
    wrongShowPoints: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(2.dp, AppColors.RedAccent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = AppColors.RedAccent,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Confirm Wrong Show for $playerName?",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "This will give them $wrongShowPoints points and everyone else 0 points.",
                    color = AppColors.TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = AppColors.TextMuted)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.RedAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text("YES", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerOutWarningDialog(
    playerName: String,
    totalScore: Int,
    targetScore: Int,
    onReenter: () -> Unit,
    onConfirmOut: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(2.dp, AppColors.RedAccent)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.EliminatedRedBg)
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = AppColors.RedAccent,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.player_out_warning),
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$playerName reached $totalScore points (Limit: $targetScore).",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "This score will eliminate them from the match! Do you confirm this elimination?",
                        color = AppColors.TextSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onReenter,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.DarkSlate,
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, AppColors.BlueAccent)
                        ) {
                            Text("No (Re-enter)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = onConfirmOut,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.RedAccent,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Yes (Out)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditWrongShowPointsDialog(
    currentPoints: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf(currentPoints.toString()) }
    val scale = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(550, easing = ElasticBounce))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(2.dp, AppColors.GoldPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.EditNote,
                    contentDescription = null,
                    tint = AppColors.GoldPrimary,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.edit_wrong_show_point),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() } && next.length <= 2) {
                            input = next
                        }
                    },
                    label = { Text("Points (e.g. 60)", color = AppColors.TextMuted) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AppColors.DarkSlate,
                        unfocusedContainerColor = AppColors.DarkSlate,
                        focusedBorderColor = AppColors.GoldPrimary,
                        unfocusedBorderColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("NO", color = AppColors.TextMuted, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val parsed = input.trim().toIntOrNull()
                            if (parsed != null && parsed >= 0) {
                                onSave(parsed)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.GoldPrimary,
                            contentColor = AppColors.DarkSlate
                        )
                    ) {
                        Text("YES", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun EditDropPointsDialog(
    currentFirstDrop: Int,
    currentNextDrop: Int,
    onSave: (firstDrop: Int, nextDrop: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var firstInput by remember { mutableStateOf(currentFirstDrop.toString()) }
    var nextInput by remember { mutableStateOf(currentNextDrop.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val scale = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, animationSpec = tween(550, easing = ElasticBounce))
    }

    val trySave = {
        val parsedFirst = firstInput.trim().toIntOrNull()
        val parsedNext = nextInput.trim().toIntOrNull()
        if (parsedFirst == null || parsedFirst < 0 || parsedNext == null || parsedNext < 0) {
            errorText = "Enter valid points for both First Drop and Next Drop."
        } else {
            onSave(parsedFirst, parsedNext)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(2.dp, AppColors.GoldPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = AppColors.GoldPrimary,
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.edit_drop_points_title),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = firstInput,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() } && next.length <= 3) {
                            firstInput = next
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.first_drop_points_label), color = AppColors.TextMuted) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AppColors.DarkSlate,
                        unfocusedContainerColor = AppColors.DarkSlate,
                        focusedBorderColor = AppColors.GoldPrimary,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = AppColors.GoldPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("first_drop_points_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = nextInput,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() } && next.length <= 3) {
                            nextInput = next
                            errorText = null
                        }
                    },
                    label = { Text(stringResource(R.string.next_drop_points_label), color = AppColors.TextMuted) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { trySave() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AppColors.DarkSlate,
                        unfocusedContainerColor = AppColors.DarkSlate,
                        focusedBorderColor = AppColors.OrangeAccent,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = AppColors.OrangeAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("next_drop_points_input")
                )
                if (errorText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        color = AppColors.RedAccent,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = AppColors.TextMuted, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = trySave,
                        modifier = Modifier.testTag("save_drop_points_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.GoldPrimary,
                            contentColor = AppColors.DarkSlate
                        )
                    ) {
                        Text("SAVE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun RemovePlayerConfirmDialog(
    playerName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(2.dp, AppColors.RedAccent)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = AppColors.RedAccent,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Remove Player?",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Are you sure you want to close $playerName?",
                    color = AppColors.TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = AppColors.TextMuted)
                    }
                    Button(
                        onClick = onConfirm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.RedAccent,
                            contentColor = Color.White
                        )
                    ) {
                        Text("YES", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun EditPlayerSelectionDialog(
    players: List<Pair<Int, MatchPlayer>>,
    onSelect: (playerIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(1.5.dp, AppColors.GoldPrimary)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedSweepHeader(
                    title = stringResource(R.string.edit_player_title),
                    icon = Icons.Default.Edit,
                    gradientColors = listOf(AppColors.GoldAmber, AppColors.GoldPrimary),
                    foregroundColor = AppColors.DarkSlate,
                    onClose = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.select_player_to_edit),
                        color = AppColors.TextSecondary,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        players.forEach { (idx, player) ->
                            Button(
                                onClick = { onSelect(idx) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_select_player_$idx"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.DarkSlate,
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, AppColors.GoldPrimary.copy(alpha = 0.45f)),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp, horizontal = 20.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}. ${player.name}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditPlayerNameDialog(
    currentName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember { mutableStateOf(currentName) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val trySave = {
        val trimmed = nameInput.trim().take(50)
        if (trimmed.isEmpty()) {
            errorText = "Please enter a valid player name."
        } else {
            onSave(trimmed)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = AppColors.CardSlate,
            border = BorderStroke(2.dp, AppColors.GoldPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = AppColors.GoldPrimary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.edit_player_title),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { next ->
                        nameInput = next.take(50)
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.player_name_label), color = AppColors.TextMuted) },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { trySave() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AppColors.DarkSlate,
                        unfocusedContainerColor = AppColors.DarkSlate,
                        focusedBorderColor = AppColors.GoldPrimary,
                        unfocusedBorderColor = Color.Transparent,
                        cursorColor = AppColors.GoldPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_player_name_input")
                )
                if (errorText != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        color = AppColors.RedAccent,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = AppColors.TextMuted, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = trySave,
                        modifier = Modifier.testTag("save_edit_player_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.GoldPrimary,
                            contentColor = AppColors.DarkSlate
                        )
                    ) {
                        Text("SAVE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun MatchFinishedDialog(
    winnerName: String?,
    lowestScore: Int,
    playConfetti: Boolean,
    onBackToLobby: () -> Unit,
    onViewDetails: () -> Unit
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = AppColors.CardSlate,
                border = BorderStroke(2.dp, AppColors.GoldPrimary),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = AppColors.GoldPrimary,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.match_finished),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(20.dp))

                    if (!winnerName.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.winner_is),
                            color = AppColors.TextMuted,
                            fontSize = 14.sp,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = winnerName.uppercase(),
                            color = AppColors.GoldPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AppColors.DarkSlate
                        ) {
                            Text(
                                text = "Score: $lowestScore",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.everyone_eliminated),
                            color = AppColors.RedAccent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))
                    Button(
                        onClick = onBackToLobby,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("back_to_lobby_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.GoldPrimary,
                            contentColor = AppColors.DarkSlate
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.back_to_lobby),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onViewDetails,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("view_match_details_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(2.dp, AppColors.GoldPrimary),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = AppColors.GoldPrimary
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.view_match_details),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            ConfettiOverlay(isPlaying = playConfetti)
        }
    }
}
