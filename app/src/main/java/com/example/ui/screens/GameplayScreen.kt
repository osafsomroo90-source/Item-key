package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.data.model.StoreItemId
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
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GameplayScreen(
    state: ActiveGameplayState,
    profile: PlayerProfileEntity,
    settings: GameSettings,
    hintInventory: Int,
    nextHintCoinCost: Int,
    onPhotoTapped: (Float, Float, Boolean) -> Unit,
    onToggleLayout: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: (Int) -> Unit,
    onOpenHintConfirm: () -> Unit,
    onDismissHintConfirm: () -> Unit,
    onConfirmHint: (Boolean) -> Unit,
    onRestoreLife: (StoreItemId) -> Unit,
    onNextLevel: (Int) -> Unit,
    onOpenStore: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onExitToMenu: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var zoomScale by remember(state.levelSpec?.levelNumber) { mutableFloatStateOf(1f) }
    var panOffset by remember(state.levelSpec?.levelNumber) { mutableStateOf(Offset.Zero) }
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
                        isZoomed = zoomScale > 1.05f,
                        onResetZoom = {
                            zoomScale = 1f
                            panOffset = Offset.Zero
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
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    wrongTap = visibleWrongTap?.takeIf { !it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTransform = { z, p -> zoomScale = z; panOffset = p },
                                    onTapNorm = { nx, ny -> onPhotoTapped(nx, ny, false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .testTag("photo_pane_original")
                                )
                                PuzzlePhotoPane(
                                    bitmap = mod,
                                    differences = spec.differences,
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    wrongTap = visibleWrongTap?.takeIf { it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTransform = { z, p -> zoomScale = z; panOffset = p },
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
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    wrongTap = visibleWrongTap?.takeIf { !it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTransform = { z, p -> zoomScale = z; panOffset = p },
                                    onTapNorm = { nx, ny -> onPhotoTapped(nx, ny, false) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("photo_pane_original")
                                )
                                PuzzlePhotoPane(
                                    bitmap = mod,
                                    differences = spec.differences,
                                    zoomScale = zoomScale,
                                    panOffset = panOffset,
                                    wrongTap = visibleWrongTap?.takeIf { it.onModifiedPhoto },
                                    bursts = state.bursts,
                                    onTransform = { z, p -> zoomScale = z; panOffset = p },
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

                        val hintBadge = if (hintInventory > 0) {
                            "$hintInventory Hints"
                        } else {
                            "Replenish"
                        }
                        RoundHintMagnifierButton(
                            costLabel = hintBadge,
                            hasGoldenMagnifier = profile.hasGoldenMagnifier,
                            onClick = onOpenHintConfirm
                        )
                    }
                }
            }

            // OVERLAYS
            if (state.showHintConfirmation) {
                HintConfirmationDialog(
                    profile = profile,
                    hintInventory = hintInventory,
                    nextCoinCost = nextHintCoinCost,
                    onUseInventoryHint = { onConfirmHint(false) },
                    onReplenishAndUseHint = { onConfirmHint(true) },
                    onOpenStore = {
                        onDismissHintConfirm()
                        onOpenStore()
                    },
                    onDismiss = onDismissHintConfirm
                )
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
                        profile = profile,
                        onRestoreLife = onRestoreLife,
                        onRetryLevel = { onRestart(spec?.levelNumber ?: profile.currentLevel) },
                        onOpenStore = onOpenStore,
                        onMainMenu = onExitToMenu
                    )
                }
                is GameplayPhase.Completed -> {
                    LevelCompletedOverlay(
                        result = phase.result,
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
    zoomScale: Float,
    panOffset: Offset,
    wrongTap: WrongTapFeedback?,
    bursts: List<DiscoveryBurst>,
    onTransform: (Float, Offset) -> Unit,
    onTapNorm: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val hintPulse by rememberInfiniteTransition(label = "hint_target").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hint_ring"
    )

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
            val imgLeft = (boxW - imgW) / 2f
            val imgTop = (boxH - imgH) / 2f

            val imgWidthDp = with(density) { imgW.toDp() }
            val imgHeightDp = with(density) { imgH.toDp() }

            // Unified gesture handler: clean single taps AND smooth pinch-zoom/pan
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(zoomScale, panOffset, boxW, boxH, imgW, imgH) {
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            var totalMove = 0f
                            var multiTouch = false
                            var curZoom = zoomScale
                            var curPan = panOffset

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    multiTouch = true
                                }
                                if (multiTouch || curZoom > 1.03f) {
                                    val zChange = event.calculateZoom()
                                    val pChange = event.calculatePan()
                                    if (zChange != 1f || pChange != Offset.Zero) {
                                        val nextZoom = (curZoom * zChange).coerceIn(1f, 4f)
                                        val maxPanX = ((boxW * nextZoom) - boxW).coerceAtLeast(0f) / 2f + imgW * 0.1f * (nextZoom - 1f)
                                        val maxPanY = ((boxH * nextZoom) - boxH).coerceAtLeast(0f) / 2f + imgH * 0.1f * (nextZoom - 1f)
                                        val rawPan = if (nextZoom <= 1.01f) Offset.Zero else curPan + pChange
                                        val clampedPan = Offset(
                                            rawPan.x.coerceIn(-maxPanX, maxPanX),
                                            rawPan.y.coerceIn(-maxPanY, maxPanY)
                                        )
                                        curZoom = nextZoom
                                        curPan = clampedPan
                                        onTransform(curZoom, curPan)
                                    }
                                }
                                event.changes.forEach { ch ->
                                    totalMove += hypot(
                                        (ch.position.x - ch.previousPosition.x).toDouble(),
                                        (ch.position.y - ch.previousPosition.y).toDouble()
                                    ).toFloat()
                                }
                                if (event.changes.none { it.pressed }) {
                                    if (!multiTouch && totalMove < 18f) {
                                        val tap = firstDown.position
                                        val cx = boxW / 2f
                                        val cy = boxH / 2f
                                        val untransformedX = (tap.x - cx - curPan.x) / curZoom + cx
                                        val untransformedY = (tap.y - cy - curPan.y) / curZoom + cy
                                        val nx = (untransformedX - imgLeft) / imgW
                                        val ny = (untransformedY - imgTop) / imgH
                                        if (nx in 0f..1f && ny in 0f..1f) {
                                            onTapNorm(nx, ny)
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
                            scaleX = zoomScale
                            scaleY = zoomScale
                            translationX = panOffset.x
                            translationY = panOffset.y
                        }
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Puzzle Photograph",
                        contentScale = ContentScale.FillBounds,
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
