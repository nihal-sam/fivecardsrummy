package com.example.fivecardsrummy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.fivecardsrummy.ai.ActionExecutionResult
import com.example.fivecardsrummy.ai.AppScreenRoute
import com.example.fivecardsrummy.ai.NihalAgentViewModel
import com.example.fivecardsrummy.ai.NihalAppBridge
import com.example.fivecardsrummy.ai.NihalNavigationController
import com.example.fivecardsrummy.ai.configureAppCheck
import com.example.fivecardsrummy.audio.AppAudioManager
import com.example.fivecardsrummy.data.FiveCardsRemoteRepository
import com.example.fivecardsrummy.data.MatchRepository
import com.example.fivecardsrummy.ui.components.NihalAgentOverlay
import com.example.fivecardsrummy.ui.screens.ColorPaletteScreen
import com.example.fivecardsrummy.ui.screens.GameScoreScreen
import com.example.fivecardsrummy.ui.screens.HomeScreen
import com.example.fivecardsrummy.ui.screens.LeaderboardScreen
import com.example.fivecardsrummy.ui.screens.SettingsScreen
import com.example.fivecardsrummy.ui.screens.SplashScreen
import com.example.fivecardsrummy.ui.screens.WinnerAudioScreen
import com.example.fivecardsrummy.ui.theme.FiveCardRummyTheme
import com.example.fivecardsrummy.ui.theme.ThemePaletteStore
import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object HomeRoute

@Serializable
data class GameScoreRoute(
    val matchId: String,
    val maxPlayers: Int,
    val gameName: String
)

@Serializable
data object SettingsRoute

@Serializable
data object WinnerAudioRoute

@Serializable
data object LeaderboardRoute

@Serializable
data object ColorPaletteRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (REQUIRED): Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        runCatching { ThemePaletteStore.loadAndApply(this) }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            FiveCardRummyTheme {
                FiveCardRummyNavGraph()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        AppAudioManager.stopIntro()
        AppAudioManager.stopClip()
        AppAudioManager.stopCardDeal()
    }
}

@Composable
private fun FiveCardRummyNavGraph() {
    val context = LocalContext.current
    val repository = remember(context) { MatchRepository.getInstance(context) }
    val remoteRepository = remember(context) { FiveCardsRemoteRepository.getInstance(context) }
    val nihalAppBridge = remember { NihalAppBridge() }
    val nihalViewModel: NihalAgentViewModel = viewModel(
        factory = NihalAgentViewModel.factory(
            context = context,
            remoteRepository = remoteRepository,
            appBridge = nihalAppBridge
        )
    )
    val navController = rememberNavController()
    var requestedLobbyTab by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var tabRequestCounter by remember { mutableIntStateOf(0) }

    DisposableEffect(navController, nihalAppBridge, remoteRepository) {
        val navBridge = object : NihalNavigationController {
            override suspend fun createAndOpenMatch(
                gameName: String,
                targetScore: Int,
                prefillPlayerCount: Int?,
                initialPlayerNames: List<String>
            ): ActionExecutionResult {
                val isRummy = gameName.equals("RUMMY", ignoreCase = true)
                val normalizedGame = if (isRummy) "RUMMY" else "5 CARDS"
                val result = if (isRummy) {
                    remoteRepository.createRummyMatch(targetScore)
                } else {
                    remoteRepository.createMatch(targetScore)
                }
                return result.fold(
                    onSuccess = { created ->
                        nihalAppBridge.requestAutoAddPlayers(
                            matchId = created.id,
                            count = prefillPlayerCount,
                            names = initialPlayerNames
                        )
                        navController.navigate(
                            GameScoreRoute(
                                matchId = created.id,
                                maxPlayers = 15,
                                gameName = normalizedGame
                            )
                        )
                        val playerPart = when {
                            initialPlayerNames.isNotEmpty() -> " and added ${initialPlayerNames.size} players"
                            prefillPlayerCount != null -> " and opened Add Players for $prefillPlayerCount players"
                            else -> ""
                        }
                        ActionExecutionResult(
                            success = true,
                            feedback = "Created your $normalizedGame match (elimination score $targetScore)$playerPart!",
                            actionTag = "CREATE_GAME"
                        )
                    },
                    onFailure = { err ->
                        ActionExecutionResult(
                            success = false,
                            feedback = err.localizedMessage ?: "Couldn't create the $normalizedGame match right now."
                        )
                    }
                )
            }

            override fun switchLobbyTab(gameName: String): ActionExecutionResult {
                val isRummy = gameName.equals("RUMMY", ignoreCase = true)
                tabRequestCounter++
                requestedLobbyTab = (if (isRummy) 1 else 0) to tabRequestCounter
                navController.navigate(HomeRoute) {
                    launchSingleTop = true
                }
                return ActionExecutionResult(
                    success = true,
                    feedback = "Switched to the ${if (isRummy) "Rummy" else "5 Cards"} room!",
                    actionTag = "SWITCH_TAB"
                )
            }

            override fun navigateToLobby(): ActionExecutionResult {
                navController.navigate(HomeRoute) {
                    popUpTo(HomeRoute) { inclusive = false }
                    launchSingleTop = true
                }
                return ActionExecutionResult(true, "Returned to the Lobby!", "NAVIGATE_LOBBY")
            }

            override fun navigateToSettings(): ActionExecutionResult {
                navController.navigate(SettingsRoute) { launchSingleTop = true }
                return ActionExecutionResult(true, "Opened Settings!", "NAVIGATE_SETTINGS")
            }

            override fun navigateToMostWins(): ActionExecutionResult {
                navController.navigate(LeaderboardRoute) { launchSingleTop = true }
                return ActionExecutionResult(true, "Opened the Most Wins leaderboard!", "NAVIGATE_MOST_WINS")
            }

            override fun navigateToColorPalette(): ActionExecutionResult {
                navController.navigate(ColorPaletteRoute) { launchSingleTop = true }
                return ActionExecutionResult(true, "Opened Color Palette!", "NAVIGATE_COLOR_PALETTE")
            }

            override fun navigateToWinnerAudio(): ActionExecutionResult {
                navController.navigate(WinnerAudioRoute) { launchSingleTop = true }
                return ActionExecutionResult(true, "Opened Winner Audio!", "NAVIGATE_WINNER_AUDIO")
            }
        }
        nihalAppBridge.navigationController = navBridge
        onDispose {
            if (nihalAppBridge.navigationController === navBridge) {
                nihalAppBridge.navigationController = null
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = SplashRoute
        ) {
            composable<SplashRoute>(
                exitTransition = { fadeOut(animationSpec = tween(700)) }
            ) {
                LaunchedEffect(Unit) { nihalAppBridge.updateRoute(AppScreenRoute.SPLASH) }
                SplashScreen(
                    onFinished = {
                        navController.navigate(HomeRoute) {
                            popUpTo(SplashRoute) { inclusive = true }
                        }
                    }
                )
            }

            composable<HomeRoute>(
                enterTransition = { fadeIn(animationSpec = tween(700)) }
            ) {
                LaunchedEffect(Unit) { nihalAppBridge.updateRoute(AppScreenRoute.LOBBY) }
                HomeScreen(
                    repository = repository,
                    nihalAppBridge = nihalAppBridge,
                    requestedTabIndex = requestedLobbyTab,
                    onOpenMatch = { matchId, maxPlayers, gameName ->
                        navController.navigate(
                            GameScoreRoute(
                                matchId = matchId,
                                maxPlayers = maxPlayers,
                                gameName = gameName
                            )
                        )
                    },
                    onOpenSettings = {
                        navController.navigate(SettingsRoute)
                    }
                )
            }

            composable<GameScoreRoute> { backStackEntry ->
                val route: GameScoreRoute = backStackEntry.toRoute()
                LaunchedEffect(route.matchId) { nihalAppBridge.updateRoute(AppScreenRoute.GAME_SCORE) }
                GameScoreScreen(
                    repository = repository,
                    matchId = route.matchId,
                    maxPlayers = route.maxPlayers,
                    gameName = route.gameName,
                    remoteRepository = if (route.gameName == "5 CARDS" || route.gameName == "RUMMY") remoteRepository else null,
                    nihalAppBridge = nihalAppBridge,
                    onExitToLobby = { navController.popBackStack() }
                )
            }

            composable<SettingsRoute> {
                LaunchedEffect(Unit) { nihalAppBridge.updateRoute(AppScreenRoute.SETTINGS) }
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenColorPalette = { navController.navigate(ColorPaletteRoute) },
                    onOpenWinnerAudio = { navController.navigate(WinnerAudioRoute) },
                    onOpenLeaderboard = { navController.navigate(LeaderboardRoute) }
                )
            }

            composable<ColorPaletteRoute> {
                LaunchedEffect(Unit) { nihalAppBridge.updateRoute(AppScreenRoute.COLOR_PALETTE) }
                ColorPaletteScreen(
                    onBack = { navController.popBackStack() }
                )
            }

            composable<WinnerAudioRoute> {
                LaunchedEffect(Unit) { nihalAppBridge.updateRoute(AppScreenRoute.WINNER_AUDIO) }
                WinnerAudioScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<LeaderboardRoute> {
                LaunchedEffect(Unit) { nihalAppBridge.updateRoute(AppScreenRoute.LEADERBOARD) }
                LeaderboardScreen(
                    repository = repository,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        // Floating Bottom-Right Nihal AI Agent (Voice + Wake Word + Chat + Live App Automation)
        NihalAgentOverlay(viewModel = nihalViewModel)
    }
}
