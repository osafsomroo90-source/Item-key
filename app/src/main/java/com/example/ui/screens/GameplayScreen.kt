package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GameSettings
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.ComparisonLayout
import com.example.data.model.DifferencePoint
import com.example.ui.ActiveGameplayState
import com.example.ui.DiscoveryBurst
import com.example.ui.GameplayPhase
import com.example.ui.WrongTapFeedback
import com.example.ui.components.CoinPill
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamSecondaryButton
import com.example.ui.components.LivesHeartsRow
import com.example.ui.components.RoundHintMagnifierButton
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.Golden
import com.example.ui.theme.LightIvory
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Stable
private class PhotoTransformState {
    var scale by mutableFloatStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var activeJob: Job? = null

    fun cancelAnimation() {
        activeJob?.cancel()
        activeJob = null
    }

    suspend fun animateReset() {
        val startScale = scale
        val startOffset = offset
        if (startScale == 1f && startOffset == Offset.Zero) return
        val animScale = Animatable(startScale)
        val animOffset = Animatable(startOffset, Offset.VectorConverter)
        coroutineScope {
            launch {
                animScale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) {
                    scale = value
                }
            }
            launch {
                animOffset.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) {
                    offset = value
                }
            }
        }
        scale = 1f
        offset = Offset.Zero
    }

    suspend fun animateFling(vx: Float, vy: Float, maxPanX: Float, maxPanY: Float) {
        val animOffset = Animatable(offset, Offset.VectorConverter)
        animOffset.updateBounds(
            lowerBound = Offset(-maxPanX, -maxPanY),
            upperBound = Offset(maxPanX, maxPanY)
        )
        animOffset.animateDecay(
            initialVelocity = Offset(vx, vy),
            animationSpec = exponentialDecay(frictionMultiplier = 2.6f)
        ) {
            offset = Offset(
                value.x.coerceIn(-maxPanX, maxPanX),
                value.y.coerceIn(-maxPanY, maxPanY)
            )
        }
    }
}

@Composable
fun GameplayScreen(
    state: ActiveGameplayState,
    profile: PlayerProfileEntity,
    settings: GameSettings,
    isOnline: Boolean,
    onPhotoTapped: (Float, Float, Boolean) -> Unit,
    onToggleLayout: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: (Int) -> Unit,
    onRequestFreeHint: () -> Unit,
    onCancelPendingHintAd: () -> Unit,
    onNextLevel: (Int) -> Unit,
    onOpenStore: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onExitToMenu: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val transformState = remember(state.levelSpec?.levelNumber) { PhotoTransformState() }
    val isZoomed by remember(transformState) { derivedStateOf { transformState.scale > 1.04f } }
    var visibleWrongTap by remember { mutableStateOf<WrongTapFeedback?>(null) }

    LaunchedEffect(state.wrongTap?.id) {
        val wt = state.wrongTap
        if (wt != null) {
            visibleWrongTap = wt
            if (settings.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            delay(850L)
            visibleWrongTap = null
        }
    }

    val spec = state.levelSpec
    val totalDiffs = spec?.differences?.size ?: 0
    val foundCount = spec?.differences?.count { it.found } ?: 0
    val remainingDiffs = (totalDiffs - foundCount).coerceAtLeast(0)

    CreamScreenBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // TOP HUD BAR
                if (spec != null) {
                    GameplayTopHud(
                        levelNumber = spec.levelNumber,
                        tierTitle = spec.tier.title,
                        tierColor = Color(spec.tier.badgeColorHex),
                        foundCount = foundCount,
                        totalDiffs = totalDiffs,
                        isZoomed = isZoomed,
                        onResetZoom = {
                            transformState.cancelAnimation()
                            transformState.activeJob = scope.launch {
                                transformState.animateReset()
                            }
                        },
                        onToggleLayout = onToggleLayout,
                        onPause = onPause
                    )
                }

                // MIDDLE PHOTO COMPARISON ARENA
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val orig = state.originalBitmap
                    val mod = state.modifiedBitmap
                    if (state.phase is GameplayPhase.LoadingLevel || orig == null || mod == null || spec == null) {
                        val lp = (state.phase as? GameplayPhase.LoadingLevel)?.progress ?: 0.5f
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Preloading Level ${spec?.levelNumber ?: ""} Photography...",
                                style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { lp },
                                modifier = Modifier
                                    .width(220.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = Golden,
                                trackColor = SoftBeige
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${(lp * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge.copy(color = MediumBrown)
                            )
                        }
                    } else if (state.phase is GameplayPhase.Error) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.phase.message, color = CrimsonError)
                            Spacer(modifier = Modifier.height(10.dp))
                            CreamSecondaryButton(text = "Back to Menu", onClick = onExitToMenu)
                        }
                    } else {
                        if (state.layout == ComparisonLayout.VERTICAL_STACK) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PuzzlePhotoPane(
                                    bitmap = orig,
                                    differences = spec.differences,
                                    transformState = transformState,
                                    wrongTap = visibleWrongTap?.takeIf { !it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTapNorm = { nx, ny -> onPhotoTapped(nx, ny, false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .testTag("photo_pane_original")
                                )
                                PuzzlePhotoPane(
                                    bitmap = mod,
                                    differences = spec.differences,
                                    transformState = transformState,
                                    wrongTap = visibleWrongTap?.takeIf { it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTapNorm = { nx, ny -> onPhotoTapped(nx, ny, true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .testTag("photo_pane_modified")
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PuzzlePhotoPane(
                                    bitmap = orig,
                                    differences = spec.differences,
                                    transformState = transformState,
                                    wrongTap = visibleWrongTap?.takeIf { !it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTapNorm = { nx, ny -> onPhotoTapped(nx, ny, false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("photo_pane_original")
                                )
                                PuzzlePhotoPane(
                                    bitmap = mod,
                                    differences = spec.differences,
                                    transformState = transformState,
                                    wrongTap = visibleWrongTap?.takeIf { it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTapNorm = { nx, ny -> onPhotoTapped(nx, ny, true) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("photo_pane_modified")
                                )
                            }
                        }
                    }
                }

                // BOTTOM CONTROL DOCK (Inspired by luxury puzzle reference: Lives, Remaining Count, Round Hint Magnifier, Coins)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = LightIvory,
                    border = BorderStroke(1.3.dp, Golden.copy(alpha = 0.6f)),
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LivesHeartsRow(
                                lives = profile.lives,
                                compact = true
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CoinPill(coins = profile.coins, onClick = onOpenStore)
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SoftBeige,
                                    border = BorderStroke(1.dp, Golden.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "$remainingDiffs left",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = DarkBrown,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        val hintBadge = when {
                            state.isLoadingHintAd -> "Loading..."
                            isOnline -> "Free Hint"
                            else -> "Offline"
                        }
                        RoundHintMagnifierButton(
                            costLabel = hintBadge,
                            hasGoldenMagnifier = profile.hasGoldenMagnifier,
                            onClick = onRequestFreeHint
                        )
                    }
                }
            }

            if (state.isLoadingHintAd) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = DarkBrown.copy(alpha = 0.9f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 74.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Loading Free Hint Ad...",
                            style = MaterialTheme.typography.labelLarge.copy(color = LightIvory)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Golden,
                            onClick = onCancelPendingHintAd
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = DarkBrown,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            when (val phase = state.phase) {
                GameplayPhase.Paused -> {
                    PauseMenuOverlay(
                        levelNumber = spec?.levelNumber ?: profile.currentLevel,
                        settings = settings,
                        currentLayout = state.layout,
                        onToggleSound = onToggleSound,
                        onToggleMusic = onToggleMusic,
                        onToggleLayout = onToggleLayout,
                        onResume = onResume,
                        onRestart = { onRestart(spec?.levelNumber ?: profile.currentLevel) },
                        onExitToMenu = onExitToMenu
                    )
                }
                is GameplayPhase.GameOver -> {
                    GameOverOverlay(
                        reason = phase.reason,
                        lives = profile.lives,
                        onRetryLevel = { onRestart(spec?.levelNumber ?: profile.currentLevel) },
                        onMainMenu = onExitToMenu
                    )
                }
                is GameplayPhase.Completed -> {
                    LevelCompletedOverlay(
                        result = phase.result,
                        isPreparingNextLevel = state.isPreparingNextLevel,
                        onNextLevel = { onNextLevel(phase.result.nextLevelUnlocked) },
                        onReplayLevel = { onRestart(phase.result.levelNumber) },
                        onMainMenu = onExitToMenu
                    )
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun GameplayTopHud(
    levelNumber: Int,
    tierTitle: String,
    tierColor: Color,
    foundCount: Int,
    totalDiffs: Int,
    isZoomed: Boolean,
    onResetZoom: () -> Unit,
    onToggleLayout: () -> Unit,
    onPause: () -> Unit
) {
    val progress = if (totalDiffs > 0) foundCount.toFloat() / totalDiffs.toFloat() else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        border = BorderStroke(1.2.dp, Golden.copy(alpha = 0.55f)),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Level $levelNumber",
                        style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown),
                        modifier = Modifier.testTag("gameplay_level_title")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(shape = RoundedCornerShape(50), color = tierColor) {
                        Text(
                            text = tierTitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = PureWhite,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isZoomed) {
                        IconButton(onClick = onResetZoom, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.ZoomOutMap, contentDescription = "Reset Zoom", tint = DeepGold)
                        }
                    }
                    IconButton(onClick = onToggleLayout, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.SwapVert, contentDescription = "Switch Layout", tint = DarkBrown)
                    }
                    IconButton(
                        onClick = onPause,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("pause_button")
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause", tint = DarkBrown)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Golden,
                    trackColor = SoftBeige
                )
                Text(
                    text = "$foundCount / $totalDiffs",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = DeepGold,
                        fontSize = 13.sp
                    ),
                    modifier = Modifier.testTag("gameplay_progress_text")
                )
            }
        }
    }
}

@Composable
private fun PuzzlePhotoPane(
    bitmap: Bitmap,
    differences: List<DifferencePoint>,
    transformState: PhotoTransformState,
    wrongTap: WrongTapFeedback?,
    bursts: List<DiscoveryBurst>,
    onTapNorm: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val cachedImageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val hasActiveHint = remember(differences) { differences.any { it.hintHighlighted } }
    val hintPulse = if (hasActiveHint) {
        rememberInfiniteTransition(label = "hint_target").animateFloat(
            initialValue = 0.88f,
            targetValue = 1.22f,
            animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "hint_ring"
        ).value
    } else {
        1f
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = LightIvory,
        border = BorderStroke(2.dp, Golden.copy(alpha = 0.78f)),
        shadowElevation = 4.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(DarkBrown.copy(alpha = 0.08f))
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val boxW = with(density) { maxWidth.toPx() }
            val boxH = with(density) { maxHeight.toPx() }
            val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
            val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)
            val fitScale = min(boxW / bmpW, boxH / bmpH)
            val imgW = bmpW * fitScale
            val imgH = bmpH * fitScale

            val imgWidthDp = with(density) { imgW.toDp() }
            val imgHeightDp = with(density) { imgH.toDp() }

            // Zero-recomposition gesture handler: mutates PhotoTransformState read only inside graphicsLayer
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(transformState, boxW, boxH, imgW, imgH) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            transformState.cancelAnimation()

                            val velocityTracker = VelocityTracker()
                            var totalMove = 0f
                            var pastTouchSlop = false
                            var isMultiTouch = false
                            var panAccum = Offset.Zero
                            var zoomAccum = 1f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedChanges = event.changes.filter { it.pressed }
                                if (pressedChanges.size >= 2) {
                                    isMultiTouch = true
                                    pastTouchSlop = true
                                }

                                val curScale = transformState.scale
                                val zChange = if (pressedChanges.size >= 2) event.calculateZoom() else 1f
                                val pChange = event.calculatePan()

                                if (!pastTouchSlop) {
                                    zoomAccum *= zChange
                                    panAccum += pChange
                                    val zoomMotion = abs(1f - zoomAccum) * (min(boxW, boxH) * 0.25f)
                                    val panMotion = panAccum.getDistance()
                                    if (zoomMotion > touchSlop || (panMotion > touchSlop && (isMultiTouch || curScale > 1.02f))) {
                                        pastTouchSlop = true
                                    }
                                }

                                if (pastTouchSlop && (isMultiTouch || curScale > 1.02f)) {
                                    val nextScale = (curScale * zChange).coerceIn(1f, 4.5f)
                                    val centroid = if (pressedChanges.size >= 2) {
                                        event.calculateCentroid(useCurrent = false)
                                    } else {
                                        Offset.Unspecified
                                    }
                                    val boxCenter = Offset(boxW / 2f, boxH / 2f)

                                    val rawOffset = if (nextScale <= 1.005f) {
                                        Offset.Zero
                                    } else if (centroid != Offset.Unspecified && zChange != 1f) {
                                        val d = centroid - boxCenter
                                        val ratio = nextScale / curScale
                                        transformState.offset * ratio + d * (1f - ratio) + pChange
                                    } else {
                                        transformState.offset + pChange
                                    }

                                    val maxPanX = ((imgW * nextScale - boxW) / 2f).coerceAtLeast(0f)
                                    val maxPanY = ((imgH * nextScale - boxH) / 2f).coerceAtLeast(0f)
                                    transformState.scale = nextScale
                                    transformState.offset = Offset(
                                        rawOffset.x.coerceIn(-maxPanX, maxPanX),
                                        rawOffset.y.coerceIn(-maxPanY, maxPanY)
                                    )

                                    if (pressedChanges.size == 1 && nextScale > 1.02f) {
                                        val ch = pressedChanges.first()
                                        velocityTracker.addPosition(ch.uptimeMillis, ch.position)
                                    }
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }

                                event.changes.forEach { ch ->
                                    totalMove += hypot(
                                        (ch.position.x - ch.previousPosition.x).toDouble(),
                                        (ch.position.y - ch.previousPosition.y).toDouble()
                                    ).toFloat()
                                }

                                if (pressedChanges.isEmpty()) {
                                    if (!isMultiTouch && !pastTouchSlop && totalMove < touchSlop * 1.4f) {
                                        val tap = firstDown.position
                                        val s = transformState.scale
                                        val o = transformState.offset
                                        val nx = ((tap.x - boxW / 2f - o.x) / s + imgW / 2f) / imgW
                                        val ny = ((tap.y - boxH / 2f - o.y) / s + imgH / 2f) / imgH
                                        if (nx in 0f..1f && ny in 0f..1f) {
                                            onTapNorm(nx, ny)
                                        }
                                    } else if (transformState.scale <= 1.04f) {
                                        transformState.cancelAnimation()
                                        transformState.activeJob = scope.launch {
                                            transformState.animateReset()
                                        }
                                    } else if (!isMultiTouch && pastTouchSlop) {
                                        val vel = velocityTracker.calculateVelocity()
                                        val speed = hypot(vel.x.toDouble(), vel.y.toDouble())
                                        if (speed > 140.0) {
                                            val maxPanX = ((imgW * transformState.scale - boxW) / 2f).coerceAtLeast(0f)
                                            val maxPanY = ((imgH * transformState.scale - boxH) / 2f).coerceAtLeast(0f)
                                            transformState.cancelAnimation()
                                            transformState.activeJob = scope.launch {
                                                transformState.animateFling(vel.x, vel.y, maxPanX, maxPanY)
                                            }
                                        }
                                    }
                                    break
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(imgWidthDp, imgHeightDp)
                        .graphicsLayer {
                            scaleX = transformState.scale
                            scaleY = transformState.scale
                            translationX = transformState.offset.x
                            translationY = transformState.offset.y
                        }
                ) {
                    Image(
                        bitmap = cachedImageBitmap,
                        contentDescription = "Puzzle Photograph",
                        contentScale = ContentScale.FillBounds,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier.fillMaxSize()
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Found difference golden rings
                        differences.forEach { diff ->
                            val center = Offset(diff.normX * w, diff.normY * h)
                            val radiusPx = (diff.visualRadius * w).coerceAtLeast(18f)

                            if (diff.found) {
                                drawCircle(
                                    color = BrightGold.copy(alpha = 0.22f),
                                    radius = radiusPx,
                                    center = center
                                )
                                drawCircle(
                                    color = PureWhite,
                                    radius = radiusPx,
                                    center = center,
                                    style = Stroke(width = 6f)
                                )
                                drawCircle(
                                    color = Golden,
                                    radius = radiusPx,
                                    center = center,
                                    style = Stroke(width = 3.5f)
                                )
                            } else if (diff.hintHighlighted) {
                                val outerRadius = radiusPx * 1.55f * hintPulse
                                val innerRadius = radiusPx * 1.15f
                                drawCircle(
                                    color = BrightGold.copy(alpha = 0.28f),
                                    radius = outerRadius,
                                    center = center
                                )
                                drawCircle(
                                    color = PureWhite,
                                    radius = outerRadius,
                                    center = center,
                                    style = Stroke(width = 7f)
                                )
                                drawCircle(
                                    color = Golden,
                                    radius = outerRadius,
                                    center = center,
                                    style = Stroke(width = 4f)
                                )
                                drawCircle(
                                    color = BrightGold,
                                    radius = innerRadius,
                                    center = center,
                                    style = Stroke(width = 3f)
                                )
                            }
                        }

                        // Subtle golden sparkle burst on recent finds
                        bursts.takeLast(2).forEach { burst ->
                            val c = Offset(burst.normX * w, burst.normY * h)
                            for (k in 0 until 8) {
                                val ang = (k * 45.0) * Math.PI / 180.0
                                val dist = 28f
                                drawCircle(
                                    color = BrightGold.copy(alpha = 0.8f),
                                    radius = 4f,
                                    center = Offset(
                                        c.x + (cos(ang) * dist).toFloat(),
                                        c.y + (sin(ang) * dist).toFloat()
                                    )
                                )
                            }
                        }

                        // Wrong tap X marker
                        if (wrongTap != null) {
                            val wc = Offset(wrongTap.normX * w, wrongTap.normY * h)
                            val arm = 16f
                            drawCircle(
                                color = CrimsonError.copy(alpha = 0.22f),
                                radius = 26f,
                                center = wc
                            )
                            drawLine(
                                color = CrimsonError,
                                start = Offset(wc.x - arm, wc.y - arm),
                                end = Offset(wc.x + arm, wc.y + arm),
                                strokeWidth = 5f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = CrimsonError,
                                start = Offset(wc.x + arm, wc.y - arm),
                                end = Offset(wc.x - arm, wc.y + arm),
                                strokeWidth = 5f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
        }
    }
}
