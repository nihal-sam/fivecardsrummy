package com.example.fivecardsrummy.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fivecardsrummy.R
import com.example.fivecardsrummy.audio.AppAudioManager
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.model.VictoryTracks
import com.example.fivecardsrummy.ui.theme.AppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenColorPalette: () -> Unit,
    onOpenWinnerAudio: () -> Unit,
    onOpenLeaderboard: () -> Unit
) {
    Scaffold(
        containerColor = AppColors.DarkSlate,
        contentWindowInsets = WindowInsets.safeDrawing,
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
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsMenuCard(
                    title = stringResource(R.string.color_palette_title),
                    subtitle = "${AppColors.activeSelection.resolveBackground().name} • ${AppColors.activeSelection.resolveAccent().name}",
                    icon = Icons.Default.Palette,
                    iconColor = AppColors.GoldPrimary,
                    testTag = "color_palette_card",
                    trailingContent = {
                        Box(contentAlignment = Alignment.CenterStart) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.DarkSlate)
                                    .border(1.2.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(start = 14.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(AppColors.GoldPrimary)
                                    .border(1.2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    },
                    onClick = onOpenColorPalette
                )
                SettingsMenuCard(
                    title = stringResource(R.string.winner_audio_title),
                    icon = Icons.Default.MusicNote,
                    iconColor = AppColors.BlueAccent,
                    testTag = "winner_audio_card",
                    onClick = onOpenWinnerAudio
                )
                SettingsMenuCard(
                    title = stringResource(R.string.most_wins_title),
                    icon = Icons.Default.EmojiEvents,
                    iconColor = AppColors.GoldPrimary,
                    testTag = "most_wins_card",
                    onClick = onOpenLeaderboard
                )
            }
        }
    }
}

@Composable
private fun SettingsMenuCard(
    title: String,
    icon: ImageVector,
    iconColor: Color,
    testTag: String,
    subtitle: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSlate),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = AppColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
            if (trailingContent != null) {
                trailingContent()
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AppColors.TextMuted,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WinnerAudioScreen(
    repository: MatchRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val selectedSongIndex by repository.selectedVictorySong.collectAsState()
    var playingIndex by remember { mutableIntStateOf(-1) }

    DisposableEffect(Unit) {
        onDispose {
            AppAudioManager.stopClip()
        }
    }

    Scaffold(
        containerColor = AppColors.DarkSlate,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AppColors.CardSlate,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            AppAudioManager.stopClip()
                            onBack()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.winner_audio_title),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(VictoryTracks.all, key = { it.index }) { track ->
                    val isSelected = selectedSongIndex == track.index
                    val isPlaying = playingIndex == track.index

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                repository.setSelectedVictorySong(track.index)
                            }
                            .testTag("audio_track_${track.index}"),
                        shape = RoundedCornerShape(12.dp),
                        color = AppColors.CardSlate,
                        border = BorderStroke(
                            width = 2.dp,
                            color = if (isSelected) AppColors.GoldPrimary else Color.Transparent
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else "Not selected",
                                tint = if (isSelected) AppColors.GoldPrimary else AppColors.TextMuted
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = track.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        AppAudioManager.stopClip()
                                        playingIndex = -1
                                    } else {
                                        playingIndex = track.index
                                        AppAudioManager.playClip(
                                            context = context,
                                            rawResId = track.rawResId,
                                            startSec = track.startSec,
                                            durationSec = track.durationSec,
                                            onComplete = {
                                                if (playingIndex == track.index) {
                                                    playingIndex = -1
                                                }
                                            }
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("audio_play_${track.index}")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.StopCircle else Icons.Default.PlayCircle,
                                    contentDescription = if (isPlaying) "Stop preview" else "Play preview",
                                    tint = if (isPlaying) AppColors.RedAccent else AppColors.BlueAccent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(
    repository: MatchRepository,
    onBack: () -> Unit
) {
    val fiveCardsVm: FiveCardsViewModel = viewModel(factory = FiveCardsViewModel.factory())
    val rummyUiState by fiveCardsVm.rummyLeaderboardState.collectAsStateWithLifecycle()
    val fiveCardsUiState by fiveCardsVm.leaderboardState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        fiveCardsVm.refreshRummyLeaderboard()
        fiveCardsVm.refreshLeaderboard()
    }

    Scaffold(
        containerColor = AppColors.DarkSlate,
        contentWindowInsets = WindowInsets.safeDrawing,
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
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.most_wins_title),
                        fontWeight = FontWeight.Bold
                    )
                }
            )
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
                contentPadding = PaddingValues(16.dp)
            ) {
                item {
                    LeaderboardSectionHeader(
                        title = stringResource(R.string.top_rummy_wins),
                        color = AppColors.BlueAccent
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                when (val state = rummyUiState) {
                    is FiveCardsUiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = AppColors.BlueAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    is FiveCardsUiState.Error -> {
                        item {
                            LeaderboardErrorState(
                                message = state.message,
                                onRetry = { fiveCardsVm.refreshRummyLeaderboard() }
                            )
                        }
                    }
                    is FiveCardsUiState.Success -> {
                        val rummyTop = state.data
                        if (rummyTop.isEmpty()) {
                            item { EmptyLeaderboardText() }
                        } else {
                            items(rummyTop) { (name, wins) ->
                                LeaderboardPlayerCard(
                                    name = name,
                                    wins = wins,
                                    accentColor = AppColors.BlueAccent
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(28.dp))
                    LeaderboardSectionHeader(
                        title = stringResource(R.string.top_five_cards_wins),
                        color = AppColors.GreenAccent
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                when (val state = fiveCardsUiState) {
                    is FiveCardsUiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = AppColors.GreenAccent,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                    is FiveCardsUiState.Error -> {
                        item {
                            LeaderboardErrorState(
                                message = state.message,
                                onRetry = { fiveCardsVm.refreshLeaderboard() }
                            )
                        }
                    }
                    is FiveCardsUiState.Success -> {
                        val fiveCardsTop = state.data
                        if (fiveCardsTop.isEmpty()) {
                            item { EmptyLeaderboardText() }
                        } else {
                            items(fiveCardsTop) { (name, wins) ->
                                LeaderboardPlayerCard(
                                    name = name,
                                    wins = wins,
                                    accentColor = AppColors.GreenAccent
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
private fun LeaderboardSectionHeader(title: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.EmojiEvents,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun EmptyLeaderboardText() {
    Text(
        text = stringResource(R.string.no_wins_recorded),
        color = AppColors.TextMuted,
        fontSize = 16.sp,
        modifier = Modifier.padding(vertical = 16.dp)
    )
}

@Composable
private fun LeaderboardErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = message,
            color = AppColors.RedAccent,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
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

@Composable
private fun LeaderboardPlayerCard(
    name: String,
    wins: Int,
    accentColor: Color
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        colors = CardDefaults.cardColors(containerColor = AppColors.CardSlate),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = accentColor
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = name,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = AppColors.GoldPrimary.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, AppColors.GoldPrimary)
            ) {
                Text(
                    text = "$wins Wins",
                    color = AppColors.GoldPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
