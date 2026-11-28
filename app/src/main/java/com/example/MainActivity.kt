package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.GameViewModel
import com.example.ui.GameplayPhase
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.DailyRewardsScreen
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.LevelSelectionScreen
import com.example.ui.screens.LoadingScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.FindDifferenceTheme
import com.example.ui.theme.LightIvory
import kotlinx.serialization.Serializable

@Serializable object RouteSplash
@Serializable object RouteLoading
@Serializable object RouteMainMenu
@Serializable object RouteLevelSelect
@Serializable data class RouteGameplay(val levelNumber: Int)
@Serializable object RouteStore
@Serializable object RouteDailyRewards
@Serializable object RouteSettings
@Serializable object RouteAchievements
@Serializable object RouteStatistics

class MainActivity : ComponentActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val profile by viewModel.profile.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val allProgress by viewModel.allProgress.collectAsStateWithLifecycle()
            val completedCount by viewModel.completedCount.collectAsStateWithLifecycle()
            val totalStars by viewModel.totalStars.collectAsStateWithLifecycle()
            val achievements by viewModel.achievements.collectAsStateWithLifecycle()
            val downloadedPacks by viewModel.downloadedPacks.collectAsStateWithLifecycle()
            val billingState by viewModel.billingState.collectAsStateWithLifecycle()
            val loadingProgress by viewModel.loadingProgress.collectAsStateWithLifecycle()
            val loadingStatus by viewModel.loadingStatus.collectAsStateWithLifecycle()
            val isLoaded by viewModel.isInitialLoadComplete.collectAsStateWithLifecycle()
            val catalog by viewModel.catalog.collectAsStateWithLifecycle()
            val puzzlePacks by viewModel.puzzlePacks.collectAsStateWithLifecycle()
            val packProgress by viewModel.packDownloadProgress.collectAsStateWithLifecycle()
            val hintInventory by viewModel.hintInventory.collectAsStateWithLifecycle()
            val gameplayState by viewModel.gameplay.collectAsStateWithLifecycle()

            val snackbarHostState = remember { SnackbarHostState() }
            LaunchedEffect(Unit) {
                viewModel.toastMessages.collect { msg ->
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(msg)
                }
            }

            FindDifferenceTheme(useRoyalTheme = profile.hasRoyalTheme && profile.useRoyalTheme) {
                val navController = rememberNavController()

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = RouteSplash,
                        enterTransition = { fadeIn() },
                        exitTransition = { fadeOut() }
                    ) {
                        composable<RouteSplash> {
                            SplashScreen(
                                onFinished = {
                                    navController.navigate(RouteLoading) {
                                        popUpTo<RouteSplash> { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable<RouteLoading> {
                            LoadingScreen(
                                progress = loadingProgress,
                                statusText = loadingStatus,
                                isLoaded = isLoaded,
                                onStartPreload = { viewModel.startInitialPreload() },
                                onReady = {
                                    navController.navigate(RouteMainMenu) {
                                        popUpTo<RouteLoading> { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable<RouteMainMenu> {
                            MainMenuScreen(
                                profile = profile,
                                completedLevels = completedCount,
                                totalStars = totalStars,
                                catalog = catalog,
                                catalogLoader = viewModel.catalogLoader,
                                onContinueLevel = { lvl ->
                                    viewModel.audio.playTap()
                                    viewModel.startLevel(lvl)
                                    navController.navigate(RouteGameplay(lvl))
                                },
                                onOpenLevels = {
                                    viewModel.audio.playTap()
                                    navController.navigate(RouteLevelSelect)
                                },
                                onOpenStore = {
                                    viewModel.audio.playTap()
                                    navController.navigate(RouteStore)
                                },
                                onOpenDailyRewards = {
                                    viewModel.audio.playTap()
                                    navController.navigate(RouteDailyRewards)
                                },
                                onOpenSettings = {
                                    viewModel.audio.playTap()
                                    navController.navigate(RouteSettings)
                                },
                                onOpenAchievements = {
                                    viewModel.audio.playTap()
                                    navController.navigate(RouteAchievements)
                                },
                                onOpenStatistics = {
                                    viewModel.audio.playTap()
                                    navController.navigate(RouteStatistics)
                                }
                            )
                        }

                        composable<RouteLevelSelect> {
                            LevelSelectionScreen(
                                profile = profile,
                                progressMap = allProgress,
                                puzzlePacks = puzzlePacks,
                                downloadedPacks = downloadedPacks,
                                packDownloadProgress = packProgress,
                                onDownloadPack = { viewModel.downloadPuzzlePack(it) },
                                onSelectLevel = { lvl ->
                                    viewModel.audio.playTap()
                                    viewModel.startLevel(lvl)
                                    navController.navigate(RouteGameplay(lvl))
                                },
                                onOpenStore = { navController.navigate(RouteStore) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<RouteGameplay> {
                            GameplayScreen(
                                state = gameplayState,
                                profile = profile,
                                settings = settings,
                                hintInventory = hintInventory,
                                nextHintCoinCost = viewModel.nextHintCoinCost(),
                                onPhotoTapped = { nx, ny, onMod -> viewModel.onPhotoTapped(nx, ny, onMod) },
                                onToggleLayout = { viewModel.toggleComparisonLayout() },
                                onPause = { viewModel.pauseGame() },
                                onResume = { viewModel.resumeGame() },
                                onRestart = { lvl -> viewModel.startLevel(lvl) },
                                onOpenHintConfirm = { viewModel.openHintConfirmation() },
                                onDismissHintConfirm = { viewModel.dismissHintConfirmation() },
                                onConfirmHint = { replenish -> viewModel.confirmUseHint(replenish) },
                                onRestoreLife = { itemId -> viewModel.restoreLifeAndContinue(itemId) },
                                onNextLevel = { nextLvl -> viewModel.startLevel(nextLvl) },
                                onOpenStore = { navController.navigate(RouteStore) },
                                onToggleSound = { viewModel.setSoundEnabled(it) },
                                onToggleMusic = { viewModel.setMusicEnabled(it) },
                                onExitToMenu = {
                                    viewModel.exitGameplay()
                                    navController.popBackStack(RouteMainMenu, inclusive = false)
                                }
                            )
                        }

                        composable<RouteStore> {
                            StoreScreen(
                                profile = profile,
                                hintInventory = hintInventory,
                                billingState = billingState,
                                onPurchaseItem = { id, act -> viewModel.purchaseStoreItem(id, act) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<RouteDailyRewards> {
                            DailyRewardsScreen(
                                profile = profile,
                                onClaimDailyLogin = { viewModel.claimDailyLogin() },
                                onClaimDailyChallenge = { idx -> viewModel.claimDailyChallenge(idx) },
                                onOpenStore = { navController.navigate(RouteStore) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<RouteSettings> {
                            SettingsScreen(
                                settings = settings,
                                profile = profile,
                                puzzlePacks = puzzlePacks,
                                downloadedPacks = downloadedPacks,
                                packDownloadProgress = packProgress,
                                onSetSound = { viewModel.setSoundEnabled(it) },
                                onSetMusic = { viewModel.setMusicEnabled(it) },
                                onSetHaptics = { viewModel.setHapticsEnabled(it) },
                                onSetMusicVolume = { viewModel.setMusicVolume(it) },
                                onSetSfxVolume = { viewModel.setSfxVolume(it) },
                                onSetDefaultLayout = { viewModel.setDefaultLayout(it) },
                                onToggleRoyalTheme = { viewModel.toggleRoyalTheme(it) },
                                onDownloadPack = { viewModel.downloadPuzzlePack(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<RouteAchievements> {
                            AchievementsScreen(
                                profile = profile,
                                completedLevels = completedCount,
                                achievementsMap = achievements,
                                onClaimAchievement = { viewModel.claimAchievement(it) },
                                onOpenStore = { navController.navigate(RouteStore) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<RouteStatistics> {
                            StatisticsScreen(
                                profile = profile,
                                completedLevels = completedCount,
                                totalStars = totalStars,
                                onOpenStore = { navController.navigate(RouteStore) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .systemBarsPadding()
                            .padding(16.dp)
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = DarkBrown,
                            contentColor = LightIvory
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.audio.onForegroundChanged(true)
    }

    override fun onPause() {
        super.onPause()
        viewModel.audio.onForegroundChanged(false)
        if (viewModel.gameplay.value.phase == GameplayPhase.Playing) {
            viewModel.pauseGame()
        }
    }
}
