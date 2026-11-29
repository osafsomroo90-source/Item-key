package com.example.ui

import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AchievementEntity
import com.example.data.local.DownloadedPackEntity
import com.example.data.local.GameDatabase
import com.example.data.local.GameSettings
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.SettingsPreferences
import com.example.data.model.ComparisonLayout
import com.example.data.model.DifficultyTier
import com.example.data.model.DifferencePoint
import com.example.data.model.LevelSpec
import com.example.data.model.PhotoEntry
import com.example.data.model.PuzzlePack
import com.example.data.model.StoreItemId
import com.example.data.repository.GameRepository
import com.example.data.repository.LevelCompletionResult
import com.example.data.repository.PurchaseOutcome
import com.example.engine.AdManager
import com.example.engine.AudioController
import com.example.engine.BillingUiState
import com.example.engine.LevelGenerator
import com.example.engine.NetworkMonitor
import com.example.engine.NetworkStatus
import com.example.engine.PhotoCatalogLoader
import com.example.engine.PhotoDiffEngine
import com.example.engine.PlayBillingManager
import com.example.engine.PuzzlePackDownloader
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class WrongTapFeedback(
    val normX: Float,
    val normY: Float,
    val onModifiedPhoto: Boolean,
    val id: Long
)

data class DiscoveryBurst(
    val normX: Float,
    val normY: Float,
    val id: Long
)

sealed class GameplayPhase {
    data object Idle : GameplayPhase()
    data class LoadingLevel(val levelNumber: Int, val progress: Float) : GameplayPhase()
    data object Playing : GameplayPhase()
    data object Paused : GameplayPhase()
    data class Completed(val result: LevelCompletionResult) : GameplayPhase()
    data class GameOver(val reason: String) : GameplayPhase()
    data class Error(val message: String) : GameplayPhase()
}

data class ActiveGameplayState(
    val phase: GameplayPhase = GameplayPhase.Idle,
    val levelSpec: LevelSpec? = null,
    val originalBitmap: Bitmap? = null,
    val modifiedBitmap: Bitmap? = null,
    val elapsedTimeSeconds: Int = 0,
    val mistakes: Int = 0,
    val hintsUsed: Int = 0,
    val layout: ComparisonLayout = ComparisonLayout.VERTICAL_STACK,
    val isLoadingHintAd: Boolean = false,
    val isPreparingNextLevel: Boolean = false,
    val wrongTap: WrongTapFeedback? = null,
    val bursts: List<DiscoveryBurst> = emptyList()
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val db = GameDatabase.getInstance(application)
    private val prefs = SettingsPreferences(application)
    val repository = GameRepository(db.gameDao(), prefs)
    val catalogLoader = PhotoCatalogLoader(application)
    private val packDownloader = PuzzlePackDownloader(application)
    val audio = AudioController(application)
    val networkMonitor = NetworkMonitor(application)
    val adManager = AdManager(application, networkMonitor)

    val networkStatus: StateFlow<NetworkStatus> = networkMonitor.status

    val billingManager = PlayBillingManager(application) { coins ->
        viewModelScope.launch {
            repository.grantVerifiedIapCoins(coins)
            audio.playCoin()
            _toastMessages.emit("Purchase complete: +$coins coins added!")
        }
    }

    val profile: StateFlow<PlayerProfileEntity> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlayerProfileEntity())

    val settings: StateFlow<GameSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    val allProgress: StateFlow<Map<Int, LevelProgressEntity>> = repository.allProgressFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val completedCount: StateFlow<Int> = repository.completedCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalStars: StateFlow<Int> = repository.totalStarsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val achievements: StateFlow<Map<String, AchievementEntity>> = repository.achievementsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val downloadedPacks: StateFlow<Map<String, DownloadedPackEntity>> = repository.downloadedPacksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val billingState: StateFlow<BillingUiState> = billingManager.state

    private val _loadingProgress = MutableStateFlow(0f)
    val loadingProgress: StateFlow<Float> = _loadingProgress.asStateFlow()

    private val _loadingStatus = MutableStateFlow("Preparing photographic gallery...")
    val loadingStatus: StateFlow<String> = _loadingStatus.asStateFlow()

    private val _isInitialLoadComplete = MutableStateFlow(false)
    val isInitialLoadComplete: StateFlow<Boolean> = _isInitialLoadComplete.asStateFlow()

    private val _catalog = MutableStateFlow<List<PhotoEntry>>(emptyList())
    val catalog: StateFlow<List<PhotoEntry>> = _catalog.asStateFlow()

    private val _puzzlePacks = MutableStateFlow<List<PuzzlePack>>(emptyList())
    val puzzlePacks: StateFlow<List<PuzzlePack>> = _puzzlePacks.asStateFlow()

    private val _packDownloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val packDownloadProgress: StateFlow<Map<String, Float>> = _packDownloadProgress.asStateFlow()

    private val _gameplay = MutableStateFlow(ActiveGameplayState())
    val gameplay: StateFlow<ActiveGameplayState> = _gameplay.asStateFlow()

    private val _toastMessages = MutableSharedFlow<String>()
    val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

    private var timerJob: Job? = null
    private var hintTimeoutJob: Job? = null

    init {
        viewModelScope.launch {
            settings.collect { s ->
                audio.updateSettings(
                    soundEnabled = s.soundEnabled,
                    musicEnabled = s.musicEnabled,
                    musicVolume = s.musicVolume,
                    sfxVolume = s.sfxVolume
                )
            }
        }
    }

    fun startInitialPreload() {
        if (_isInitialLoadComplete.value) return
        viewModelScope.launch {
            _loadingProgress.value = 0.08f
            _loadingStatus.value = "Loading saved progress..."
            val prof = repository.ensureInitialized()

            _loadingProgress.value = 0.25f
            _loadingStatus.value = "Initializing audio & ad services..."
            audio.init()
            adManager.ensureInitialized()
            billingManager.connect()

            _loadingProgress.value = 0.45f
            _loadingStatus.value = "Verifying real photo archive..."
            val photos = catalogLoader.loadCatalog()
            _catalog.value = photos
            _puzzlePacks.value = catalogLoader.loadPuzzlePacks()

            _loadingProgress.value = 0.72f
            _loadingStatus.value = "Preloading Level ${prof.currentLevel} photography..."
            if (photos.isNotEmpty()) {
                val previewSpec = LevelGenerator.generateLevel(prof.currentLevel, photos)
                val entry = photos.firstOrNull { it.id == previewSpec.photoId } ?: photos.first()
                catalogLoader.loadSourceBitmap(entry)
            }

            _loadingProgress.value = 0.92f
            _loadingStatus.value = "Calibrating puzzle coordinates..."
            delay(220)
            _loadingProgress.value = 1.0f
            _loadingStatus.value = "Ready!"
            delay(180)
            _isInitialLoadComplete.value = true
        }
    }

    fun startLevel(levelNumber: Int) {
        viewModelScope.launch {
            repository.resetLivesForNewLevel()

            val photos = _catalog.value.ifEmpty {
                catalogLoader.loadCatalog().also { _catalog.value = it }
            }
            if (photos.isEmpty()) {
                _gameplay.value = ActiveGameplayState(
                    phase = GameplayPhase.Error("No photographic assets found.")
                )
                return@launch
            }

            val prof = repository.ensureInitialized()
            val clampedLevel = levelNumber.coerceIn(1, GameRepository.MAX_LEVELS)
            if (clampedLevel <= prof.highestUnlockedLevel) {
                repository.setCurrentLevel(clampedLevel)
            }

            hintTimeoutJob?.cancel()
            adManager.cancelPendingRewardedLoad()
            adManager.onLevelStarted(clampedLevel)
            stopLevelTimer()
            _gameplay.value = ActiveGameplayState(
                phase = GameplayPhase.LoadingLevel(clampedLevel, 0.25f),
                layout = settings.value.defaultLayout
            )

            val spec = LevelGenerator.generateLevel(clampedLevel, photos)
            _gameplay.value = _gameplay.value.copy(
                phase = GameplayPhase.LoadingLevel(clampedLevel, 0.55f),
                levelSpec = spec
            )

            val entry = photos.firstOrNull { it.id == spec.photoId } ?: photos.first()
            val srcBitmap = catalogLoader.loadSourceBitmap(entry)
            if (srcBitmap == null) {
                _gameplay.value = ActiveGameplayState(
                    phase = GameplayPhase.Error("Unable to decode level photograph.")
                )
                return@launch
            }

            _gameplay.value = _gameplay.value.copy(
                phase = GameplayPhase.LoadingLevel(clampedLevel, 0.85f)
            )
            val pair = PhotoDiffEngine.renderLevelPair(srcBitmap, spec)

            _gameplay.value = ActiveGameplayState(
                phase = GameplayPhase.Playing,
                levelSpec = pair.validatedSpec,
                originalBitmap = pair.originalBitmap,
                modifiedBitmap = pair.modifiedBitmap,
                elapsedTimeSeconds = 0,
                mistakes = 0,
                hintsUsed = 0,
                layout = settings.value.defaultLayout
            )
            startLevelTimer()
        }
    }

    private fun startLevelTimer() {
        stopLevelTimer()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _gameplay.value
                if (state.phase == GameplayPhase.Playing) {
                    _gameplay.value = state.copy(
                        elapsedTimeSeconds = state.elapsedTimeSeconds + 1
                    )
                }
            }
        }
    }

    private fun stopLevelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun onPhotoTapped(normX: Float, normY: Float, onModifiedPhoto: Boolean) {
        val state = _gameplay.value
        val spec = state.levelSpec ?: return
        if (state.phase != GameplayPhase.Playing) return

        // Ignore taps inside already-discovered differences so players aren't unfairly penalized
        val alreadyFoundHit = spec.differences.any { diff ->
            diff.found && hypot((diff.normX - normX).toDouble(), (diff.normY - normY).toDouble()) <= diff.hitRadius
        }
        if (alreadyFoundHit) return

        val hitDiff = spec.differences
            .filter { !it.found }
            .minByOrNull { diff ->
                hypot((diff.normX - normX).toDouble(), (diff.normY - normY).toDouble())
            }
            ?.takeIf { diff ->
                hypot((diff.normX - normX).toDouble(), (diff.normY - normY).toDouble()) <= diff.hitRadius
            }

        if (hitDiff != null) {
            audio.playCorrect()
            val updatedDiffs = spec.differences.map { d ->
                if (d.id == hitDiff.id) d.copy(found = true, hintHighlighted = false) else d
            }
            val burst = DiscoveryBurst(hitDiff.normX, hitDiff.normY, System.nanoTime())
            val newState = state.copy(
                levelSpec = spec.copy(differences = updatedDiffs),
                bursts = (state.bursts + burst).takeLast(6),
                wrongTap = null
            )
            _gameplay.value = newState

            viewModelScope.launch {
                repository.recordTap(correct = true)
                if (updatedDiffs.all { it.found }) {
                    stopLevelTimer()
                    val result = repository.completeLevel(
                        levelNumber = spec.levelNumber,
                        timeSeconds = newState.elapsedTimeSeconds.coerceAtLeast(1),
                        mistakes = newState.mistakes,
                        hintsUsed = newState.hintsUsed
                    )
                    if (networkMonitor.isOnlineNow()) {
                        adManager.preloadInterstitial()
                    }
                    audio.playVictory()
                    delay(450L)
                    audio.playCoin()
                    _gameplay.value = _gameplay.value.copy(phase = GameplayPhase.Completed(result))
                }
            }
        } else {
            audio.playWrong()
            val newMistakes = state.mistakes + 1
            _gameplay.value = state.copy(
                mistakes = newMistakes,
                wrongTap = WrongTapFeedback(normX, normY, onModifiedPhoto, System.nanoTime())
            )
            viewModelScope.launch {
                val updatedProfile = repository.recordTap(correct = false)
                if (updatedProfile.lives <= 0) {
                    stopLevelTimer()
                    repository.recordLevelFailure()
                    _gameplay.value = _gameplay.value.copy(
                        phase = GameplayPhase.GameOver("Out of Lives")
                    )
                }
            }
        }
    }

    fun toggleComparisonLayout() {
        audio.playTap()
        val cur = _gameplay.value.layout
        val next = if (cur == ComparisonLayout.VERTICAL_STACK) {
            ComparisonLayout.HORIZONTAL_SPLIT
        } else {
            ComparisonLayout.VERTICAL_STACK
        }
        _gameplay.value = _gameplay.value.copy(layout = next)
    }

    fun pauseGame() {
        audio.playTap()
        if (_gameplay.value.phase == GameplayPhase.Playing) {
            _gameplay.value = _gameplay.value.copy(phase = GameplayPhase.Paused)
        }
    }

    fun resumeGame() {
        audio.playTap()
        if (_gameplay.value.phase == GameplayPhase.Paused) {
            _gameplay.value = _gameplay.value.copy(phase = GameplayPhase.Playing)
        }
    }

    fun requestFreeHint(activity: Activity?) {
        audio.playTap()
        val startState = _gameplay.value
        val startLevelNumber = startState.levelSpec?.levelNumber ?: return
        if (startState.phase != GameplayPhase.Playing) return

        adManager.requestRewardedHint(
            activity = activity,
            hasValidTarget = {
                val cur = _gameplay.value
                cur.phase == GameplayPhase.Playing &&
                    cur.levelSpec?.levelNumber == startLevelNumber &&
                    cur.levelSpec.differences.any { !it.found }
            },
            onLoadingChanged = { loading ->
                _gameplay.value = _gameplay.value.copy(isLoadingHintAd = loading)
            },
            onRewardEarned = {
                val curState = _gameplay.value
                val curSpec = curState.levelSpec ?: return@requestRewardedHint
                if (curSpec.levelNumber != startLevelNumber) return@requestRewardedHint
                val target = curSpec.differences.firstOrNull { !it.found && !it.hintHighlighted }
                    ?: curSpec.differences.firstOrNull { !it.found }
                    ?: return@requestRewardedHint

                audio.playCoin()
                val updatedDiffs = curSpec.differences.map { d ->
                    if (d.id == target.id) d.copy(hintHighlighted = true)
                    else d.copy(hintHighlighted = false)
                }
                _gameplay.value = curState.copy(
                    levelSpec = curSpec.copy(differences = updatedDiffs),
                    hintsUsed = curState.hintsUsed + 1,
                    isLoadingHintAd = false
                )
                viewModelScope.launch {
                    repository.recordAdRewardedHintUsed()
                }

                hintTimeoutJob?.cancel()
                hintTimeoutJob = viewModelScope.launch {
                    delay(12_000L)
                    val latestSpec = _gameplay.value.levelSpec ?: return@launch
                    if (latestSpec.levelNumber == startLevelNumber) {
                        _gameplay.value = _gameplay.value.copy(
                            levelSpec = latestSpec.copy(
                                differences = latestSpec.differences.map {
                                    if (it.id == target.id) it.copy(hintHighlighted = false) else it
                                }
                            )
                        )
                    }
                }
            },
            onNoReward = { message ->
                if (!message.isNullOrBlank()) {
                    viewModelScope.launch { _toastMessages.emit(message) }
                }
            }
        )
    }

    fun cancelPendingHintAd() {
        adManager.cancelPendingRewardedLoad()
        _gameplay.value = _gameplay.value.copy(isLoadingHintAd = false)
    }

    fun proceedToNextLevel(activity: Activity?, nextLevelNumber: Int) {
        val state = _gameplay.value
        if (state.isPreparingNextLevel) return
        val completedLevel = (state.phase as? GameplayPhase.Completed)?.result?.levelNumber
            ?: state.levelSpec?.levelNumber
            ?: nextLevelNumber - 1

        adManager.showInterstitialAfterLevel(
            activity = activity,
            completedLevel = completedLevel,
            onLoadingChanged = { loading ->
                _gameplay.value = _gameplay.value.copy(isPreparingNextLevel = loading)
            },
            onProceedToNext = {
                startLevel(nextLevelNumber)
            }
        )
    }

    fun purchaseStoreItem(itemId: StoreItemId, activity: Activity?) {
        val item = GameRepository.STORE_ITEMS.firstOrNull { it.id == itemId } ?: return
        if (item.iapProductId != null) {
            if (activity == null) return
            val err = billingManager.launchPurchase(activity, item.iapProductId)
            if (err != null) {
                viewModelScope.launch { _toastMessages.emit(err) }
            }
            return
        }
        viewModelScope.launch {
            when (val res = repository.purchaseStoreItemWithCoins(itemId)) {
                is PurchaseOutcome.Success -> {
                    audio.playCoin()
                    _toastMessages.emit(res.message)
                }
                is PurchaseOutcome.Failure -> {
                    audio.playWrong()
                    _toastMessages.emit(res.reason)
                }
            }
        }
    }

    fun claimDailyLogin() {
        viewModelScope.launch {
            when (val res = repository.claimDailyLoginReward()) {
                is PurchaseOutcome.Success -> {
                    audio.playCoin()
                    _toastMessages.emit(res.message)
                }
                is PurchaseOutcome.Failure -> _toastMessages.emit(res.reason)
            }
        }
    }

    fun claimDailyChallenge(index: Int) {
        viewModelScope.launch {
            when (val res = repository.claimDailyChallenge(index)) {
                is PurchaseOutcome.Success -> {
                    audio.playCoin()
                    _toastMessages.emit(res.message)
                }
                is PurchaseOutcome.Failure -> _toastMessages.emit(res.reason)
            }
        }
    }

    fun claimAchievement(id: String) {
        viewModelScope.launch {
            when (val res = repository.claimAchievementReward(id)) {
                is PurchaseOutcome.Success -> {
                    audio.playCoin()
                    _toastMessages.emit(res.message)
                }
                is PurchaseOutcome.Failure -> _toastMessages.emit(res.reason)
            }
        }
    }

    fun downloadPuzzlePack(pack: PuzzlePack) {
        if (_packDownloadProgress.value.containsKey(pack.packId)) return
        viewModelScope.launch {
            _packDownloadProgress.value = _packDownloadProgress.value + (pack.packId to 0.02f)
            val result = packDownloader.downloadPack(pack) { prog ->
                _packDownloadProgress.value = _packDownloadProgress.value + (pack.packId to prog)
            }
            _packDownloadProgress.value = _packDownloadProgress.value - pack.packId
            result.onSuccess { count ->
                repository.markPackDownloaded(pack.packId, count)
                catalogLoader.invalidateCatalogCache()
                _catalog.value = catalogLoader.loadCatalog()
                audio.playVictory()
                _toastMessages.emit("Downloaded ${pack.name} ($count photos ready offline!)")
            }.onFailure { err ->
                audio.playWrong()
                _toastMessages.emit("Download failed: ${err.message ?: "Check internet connection"}")
            }
        }
    }

    fun exitGameplay() {
        hintTimeoutJob?.cancel()
        adManager.cancelPendingRewardedLoad()
        stopLevelTimer()
        _gameplay.value = ActiveGameplayState(phase = GameplayPhase.Idle)
    }

    fun getDifficultyForLevel(levelNumber: Int): DifficultyTier = DifficultyTier.forLevel(levelNumber)

    fun calculatePlayerRank(completedLevels: Int): Int = (completedLevels / 5) + 1

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setMusicEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setMusicEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setMusicVolume(volume: Float) {
        viewModelScope.launch { repository.setMusicVolume(volume) }
    }

    fun setSfxVolume(volume: Float) {
        viewModelScope.launch { repository.setSfxVolume(volume) }
    }

    fun setDefaultLayout(layout: ComparisonLayout) {
        viewModelScope.launch { repository.setDefaultLayout(layout) }
    }

    fun toggleRoyalTheme(enabled: Boolean) {
        viewModelScope.launch { repository.toggleRoyalTheme(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        hintTimeoutJob?.cancel()
        stopLevelTimer()
        adManager.release()
        networkMonitor.release()
        audio.release()
        billingManager.endConnection()
        catalogLoader.clearMemoryCache()
    }
}
