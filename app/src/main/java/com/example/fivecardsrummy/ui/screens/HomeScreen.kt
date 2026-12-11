package com.example.fivecardsrummy.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.ai.NihalAppBridge
import com.example.fivecardsrummy.audio.AppAudioManager
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.model.GameMatch
import com.example.fivecardsrummy.ui.components.AnimatedCardHand
import com.example.fivecardsrummy.ui.components.AnimatedSweepHeader
import com.example.fivecardsrummy.ui.components.ShimmerBackground
import com.example.fivecardsrummy.ui.components.ShimmerGoldText
import com.example.fivecardsrummy.ui.theme.AppColors
import com.example.fivecardsrummy.ui.theme.OutfitFontFamily
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: MatchRepository,
    nihalAppBridge: NihalAppBridge? = null,
    requestedTabIndex: Pair<Int, Int>? = null,
    onOpenMatch: (matchId: String, maxPlayers: Int, gameName: String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val fiveCardsVm: FiveCardsViewModel = viewModel(factory = FiveCardsViewModel.factory())
    val fiveCardsState by fiveCardsVm.matchesState.collectAsStateWithLifecycle()
    val rummyState by fiveCardsVm.rummyMatchesState.collectAsStateWithLifecycle()
    val lobbySnackbar by fiveCardsVm.snackbarMessage.collectAsStateWithLifecycle()
    val isCreatingFiveCards by fiveCardsVm.isCreating.collectAsStateWithLifecycle()
    val isCreatingRummy by fiveCardsVm.isCreatingRummy.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var setupModalGame by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var fiveCardsReplayTrigger by remember { mutableIntStateOf(0) }
    var rummyReplayTrigger by remember { mutableIntStateOf(0) }
    var lastAudioPage by remember { mutableIntStateOf(0) }

    val triggerRoomDeal: (Int) -> Unit = { page ->
        AppAudioManager.stopIntro()
        lastAudioPage = page
        if (page == 0) {
            fiveCardsReplayTrigger++
            AppAudioManager.playCardDealSequence(context, cardCount = 5)
        } else {
            rummyReplayTrigger++
            AppAudioManager.playCardDealSequence(context, cardCount = 12)
        }
    }

    LaunchedEffect(Unit) {
        AppAudioManager.preloadCardSound(context)
    }

    DisposableEffect(Unit) {
        onDispose {
            AppAudioManager.stopCardDeal()
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        val settled = pagerState.settledPage
        nihalAppBridge?.updateLobbyTab(if (settled == 0) "5 CARDS" else "RUMMY")
        if (settled != lastAudioPage) {
            triggerRoomDeal(settled)
        }
    }

    LaunchedEffect(requestedTabIndex) {
        val targetPage = requestedTabIndex?.first ?: return@LaunchedEffect
        if (targetPage in 0..1 && pagerState.currentPage != targetPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    LifecycleResumeEffect(Unit) {
        fiveCardsVm.refreshMatches(showLoadingIfEmpty = false)
        fiveCardsVm.refreshRummyMatches(showLoadingIfEmpty = false)
        onPauseOrDispose {}
    }

    LaunchedEffect(lobbySnackbar) {
        val msg = lobbySnackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg.first)
        fiveCardsVm.clearSnackbarMessage()
    }

    Scaffold(
        containerColor = AppColors.DarkSlate,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                val isError = lobbySnackbar?.second == true
                Snackbar(
                    snackbarData = data,
                    containerColor = if (isError) AppColors.RedAccent else AppColors.GoldPrimary,
                    contentColor = if (isError) Color.White else AppColors.DarkSlate
                )
            }
        },
        topBar = {
            Column(modifier = Modifier.background(AppColors.DeepCasino)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AppColors.DeepCasino,
                        titleContentColor = Color.White
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.joker_logo),
                                contentDescription = "Five Card Rummy Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            ShimmerGoldText(
                                text = stringResource(R.string.app_title_uppercase),
                                style = TextStyle(
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 2.sp,
                                    fontSize = 18.sp
                                ),
                                maxLines = 1
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = Color.White
                            )
                        }
                    }
                )

                TabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = AppColors.DeepCasino,
                    contentColor = AppColors.GoldPrimary,
                    indicator = { tabPositions ->
                        if (pagerState.currentPage < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                                height = 4.dp,
                                color = AppColors.GoldPrimary
                            )
                        }
                    }
                ) {
                    Tab(
                        selected = pagerState.currentPage == 0,
                        onClick = {
                            triggerRoomDeal(0)
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        modifier = Modifier.testTag("tab_five_cards"),
                        text = {
                            Text(
                                text = stringResource(R.string.tab_five_cards),
                                color = if (pagerState.currentPage == 0) AppColors.GoldPrimary else AppColors.TextMuted,
                                fontWeight = if (pagerState.currentPage == 0) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 15.sp,
                                letterSpacing = 1.5.sp
                            )
                        }
                    )
                    Tab(
                        selected = pagerState.currentPage == 1,
                        onClick = {
                            triggerRoomDeal(1)
                            scope.launch { pagerState.animateScrollToPage(1) }
                        },
                        modifier = Modifier.testTag("tab_rummy"),
                        text = {
                            Text(
                                text = stringResource(R.string.tab_rummy),
                                color = if (pagerState.currentPage == 1) AppColors.GoldPrimary else AppColors.TextMuted,
                                fontWeight = if (pagerState.currentPage == 1) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 15.sp,
                                letterSpacing = 1.5.sp
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            if (page == 0) {
                val matches = (fiveCardsState as? FiveCardsUiState.Success)?.data.orEmpty()
                val isLoading = fiveCardsState is FiveCardsUiState.Loading
                val errorMessage = (fiveCardsState as? FiveCardsUiState.Error)?.message

                RoomTabContent(
                    roomTitle = stringResource(R.string.five_cards_room),
                    cardCount = 5,
                    replayTrigger = fiveCardsReplayTrigger,
                    matches = matches,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onRetry = { fiveCardsVm.refreshMatches(showLoadingIfEmpty = true) },
                    onNewGame = {
                        AppAudioManager.stopIntro()
                        AppAudioManager.stopCardDeal()
                        setupModalGame = "5 CARDS" to 15
                    },
                    onResumeMatch = { match ->
                        AppAudioManager.stopIntro()
                        AppAudioManager.stopCardDeal()
                        onOpenMatch(match.id, 15, "5 CARDS")
                    },
                    onDeleteMatch = { matchId ->
                        fiveCardsVm.deleteMatch(matchId)
                    }
                )
            } else {
                val rummyMatches = (rummyState as? FiveCardsUiState.Success)?.data.orEmpty()
                val isLoading = rummyState is FiveCardsUiState.Loading
                val errorMessage = (rummyState as? FiveCardsUiState.Error)?.message

                RoomTabContent(
                    roomTitle = stringResource(R.string.rummy_room),
                    cardCount = 12,
                    replayTrigger = rummyReplayTrigger,
                    matches = rummyMatches,
                    isLoading = isLoading,
                    errorMessage = errorMessage,
                    onRetry = { fiveCardsVm.refreshRummyMatches(showLoadingIfEmpty = true) },
                    onNewGame = {
                        AppAudioManager.stopIntro()
                        AppAudioManager.stopCardDeal()
                        setupModalGame = "RUMMY" to 15
                    },
                    onResumeMatch = { match ->
                        AppAudioManager.stopIntro()
                        AppAudioManager.stopCardDeal()
                        onOpenMatch(match.id, 15, "RUMMY")
                    },
                    onDeleteMatch = { matchId ->
                        fiveCardsVm.deleteRummyMatch(matchId)
                    }
                )
            }
        }
    }

    setupModalGame?.let { (gameName, maxPlayers) ->
        val submitting = if (gameName == "5 CARDS") isCreatingFiveCards else isCreatingRummy
        SetupMatchSheet(
            gameName = gameName,
            isSubmitting = submitting,
            onDismiss = { if (!submitting) setupModalGame = null },
            onCreateMatch = { targetScore ->
                if (gameName == "5 CARDS") {
                    fiveCardsVm.createMatch(targetScore) { created ->
                        setupModalGame = null
                        onOpenMatch(created.id, maxPlayers, "5 CARDS")
                    }
                } else {
                    fiveCardsVm.createRummyMatch(targetScore) { created ->
                        setupModalGame = null
                        onOpenMatch(created.id, maxPlayers, "RUMMY")
                    }
                }
            }
        )
    }
}

@Composable
private fun RoomTabContent(
    roomTitle: String,
    cardCount: Int,
    replayTrigger: Int,
    matches: List<GameMatch>,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onNewGame: () -> Unit,
    onResumeMatch: (GameMatch) -> Unit,
    onDeleteMatch: (String) -> Unit
) {
    var showFinished by remember { mutableStateOf(false) }
    val filteredMatches = remember(matches, showFinished) {
        matches.filter { it.isFinished == showFinished }
    }

    ShimmerBackground(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                AnimatedCardHand(
                    cardCount = cardCount,
                    replayTrigger = replayTrigger
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = roomTitle,
                    color = Color.White,
                    fontFamily = OutfitFontFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.5.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onNewGame,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_game_button"),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.GoldPrimary,
                        contentColor = AppColors.DarkSlate
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
                    contentPadding = PaddingValues(horizontal = 40.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = stringResource(R.string.new_game),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppColors.DeepCasino)
                        .border(1.dp, AppColors.BorderSubtle, RoundedCornerShape(12.dp))
                ) {
                    val inProgressModifier = if (!showFinished) {
                        Modifier
                            .background(AppColors.CardSlate, RoundedCornerShape(12.dp))
                            .border(1.5.dp, AppColors.GoldPrimary, RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(inProgressModifier)
                            .clickable { showFinished = false }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 12.dp)
                            .testTag("toggle_in_progress"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.in_progress),
                            color = if (!showFinished) AppColors.GoldPrimary else AppColors.TextMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    val finishedModifier = if (showFinished) {
                        Modifier
                            .background(AppColors.CardSlate, RoundedCornerShape(12.dp))
                            .border(1.5.dp, AppColors.GoldPrimary, RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .then(finishedModifier)
                            .clickable { showFinished = true }
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 12.dp)
                            .testTag("toggle_finished"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.finished),
                            color = if (showFinished) AppColors.GoldPrimary else AppColors.TextMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = AppColors.GoldPrimary)
                    }
                }
            } else if (errorMessage != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = errorMessage,
                            color = AppColors.RedAccent,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        if (onRetry != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.GoldPrimary,
                                    contentColor = AppColors.DarkSlate
                                )
                            ) {
                                Text(
                                    text = stringResource(R.string.retry),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else if (filteredMatches.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 40.dp, start = 24.dp, end = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showFinished) {
                                stringResource(R.string.no_finished_matches)
                            } else {
                                stringResource(R.string.no_in_progress_matches)
                            },
                            color = AppColors.TextMuted,
                            fontSize = 15.sp
                        )
                    }
                }
            } else {
                items(filteredMatches, key = { it.id }) { match ->
                    MatchHistoryCard(
                        match = match,
                        onResume = { onResumeMatch(match) },
                        onDelete = { onDeleteMatch(match.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchHistoryCard(
    match: GameMatch,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember {
        SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault())
    }
    val dateStr = remember(match.dateMillis) {
        formatter.format(Date(match.dateMillis))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = AppColors.DeepCasino,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (match.isFinished) AppColors.GoldPrimary.copy(alpha = 0.5f) else AppColors.BorderSubtle
        ),
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (match.isFinished) Icons.Default.EmojiEvents else Icons.Default.PlayCircle,
                        contentDescription = null,
                        tint = if (match.isFinished) AppColors.GoldPrimary else AppColors.BlueAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (match.isFinished) stringResource(R.string.finished) else stringResource(R.string.in_progress),
                        color = if (match.isFinished) AppColors.GoldPrimary else AppColors.BlueAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = dateStr,
                    color = AppColors.TextSecondary,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Target Score: ${match.targetScore} • Players: ${match.players.size}",
                    color = AppColors.TextMuted,
                    fontSize = 12.sp
                )
                if (match.isFinished && !match.winnerName.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = AppColors.GoldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Winner: ${match.winnerName}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("match_action_${match.id}"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.CardSlate,
                        contentColor = if (match.isFinished) AppColors.TextMuted else Color.White
                    )
                ) {
                    Text(
                        text = if (match.isFinished) stringResource(R.string.view) else stringResource(R.string.resume),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_match_${match.id}")
                ) {
                    Text(
                        text = stringResource(R.string.delete),
                        color = AppColors.RedAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupMatchSheet(
    gameName: String,
    isSubmitting: Boolean = false,
    onDismiss: () -> Unit,
    onCreateMatch: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var scoreInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val tryCreate = {
        val parsed = scoreInput.trim().toIntOrNull()
        if (parsed == null || parsed <= 0) {
            errorMessage = "Please enter a valid target score (e.g. 100, 201)"
        } else {
            onCreateMatch(parsed)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppColors.CardSlate,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            AnimatedSweepHeader(
                title = "${stringResource(R.string.match_setup)} • $gameName",
                icon = Icons.Default.Settings,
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
                    text = stringResource(R.string.target_score_prompt),
                    color = AppColors.TextSecondary,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = scoreInput,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() } && next.length <= 5) {
                            scoreInput = next
                            errorMessage = null
                        }
                    },
                    enabled = !isSubmitting,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.target_score_hint),
                            color = AppColors.TextSubtle,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    },
                    textStyle = TextStyle(
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (!isSubmitting) tryCreate() }),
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
                        .testTag("target_score_input")
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = AppColors.RedAccent,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = tryCreate,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_match_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.GoldPrimary,
                        contentColor = AppColors.DarkSlate
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = AppColors.DarkSlate,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.create_match),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
