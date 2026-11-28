package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.GameSettings
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.ComparisonLayout
import com.example.data.model.StoreItemId
import com.example.data.repository.LevelCompletionResult
import com.example.ui.components.CreamSecondaryButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LivesHeartsRow
import com.example.ui.components.LuxuryCard
import com.example.ui.components.formatTimeMMSS
import com.example.ui.theme.BrightGold
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.Golden
import com.example.ui.theme.HeartRuby
import com.example.ui.theme.LightIvory
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PauseMenuOverlay(
    levelNumber: Int,
    settings: GameSettings,
    currentLayout: ComparisonLayout,
    onToggleSound: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleLayout: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExitToMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBrown.copy(alpha = 0.65f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LuxuryCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .testTag("pause_menu_dialog"),
            borderColor = Golden
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Game Paused",
                    style = MaterialTheme.typography.headlineMedium.copy(color = DarkBrown)
                )
                Text(
                    text = "Level $levelNumber",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown)
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = SoftBeige)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = DeepGold)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Sound Effects", style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown))
                    }
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = Golden)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = DeepGold)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Background Music", style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown))
                    }
                    Switch(
                        checked = settings.musicEnabled,
                        onCheckedChange = onToggleMusic,
                        colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = Golden)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                CreamSecondaryButton(
                    text = if (currentLayout == ComparisonLayout.VERTICAL_STACK) {
                        "Switch to Side-by-Side Layout"
                    } else {
                        "Switch to Top/Bottom Layout"
                    },
                    icon = Icons.Default.SwapVert,
                    onClick = onToggleLayout,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))
                GoldPrimaryButton(
                    text = "Resume Puzzle",
                    icon = Icons.Default.PlayArrow,
                    onClick = onResume,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "resume_button"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreamSecondaryButton(
                        text = "Restart",
                        icon = Icons.Default.Refresh,
                        onClick = onRestart,
                        modifier = Modifier.weight(1f)
                    )
                    CreamSecondaryButton(
                        text = "Menu",
                        icon = Icons.Default.Home,
                        onClick = onExitToMenu,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun HintConfirmationDialog(
    profile: PlayerProfileEntity,
    hintInventory: Int,
    nextCoinCost: Int,
    onUseInventoryHint: () -> Unit,
    onReplenishAndUseHint: () -> Unit,
    onOpenStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasInventory = hintInventory > 0
    val canAffordReplenish = profile.coins >= nextCoinCost

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LightIvory,
        icon = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(BrightGold, Golden, DeepGold))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = PureWhite, modifier = Modifier.size(28.dp))
            }
        },
        title = {
            Text(
                text = if (hasInventory) "Use 1 Hint?" else "Hint Inventory Empty",
                style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown),
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasInventory) {
                        "Highlights one undiscovered difference on the photographs using 1 hint from your inventory."
                    } else {
                        "Your hint inventory is empty. Replenish hints with coins or visit the Store."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown)
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Golden.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Available Hints: $hintInventory",
                            style = MaterialTheme.typography.labelLarge.copy(color = DarkBrown)
                        )
                        Text(
                            text = "Coin Balance: ${String.format(Locale.US, "%,d", profile.coins)} Coins" +
                                if (!hasInventory) "  •  Replenish 1 Hint: ${String.format(Locale.US, "%,d", nextCoinCost)}" else "",
                            style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                        )
                    }
                }
                if (!hasInventory && !canAffordReplenish) {
                    Text(
                        text = "Not enough coins to replenish a hint.",
                        style = MaterialTheme.typography.labelMedium.copy(color = CrimsonError)
                    )
                }
            }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasInventory) {
                    GoldPrimaryButton(
                        text = "Highlight 1 Difference (1 Hint)",
                        onClick = onUseInventoryHint,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "confirm_stored_hint_btn"
                    )
                } else if (canAffordReplenish) {
                    GoldPrimaryButton(
                        text = "Replenish & Use (${String.format(Locale.US, "%,d", nextCoinCost)} Coins)",
                        onClick = onReplenishAndUseHint,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "confirm_coin_hint_btn"
                    )
                } else {
                    GoldPrimaryButton(
                        text = "Visit Store",
                        icon = Icons.Default.Storefront,
                        onClick = onOpenStore,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkBrown)
            }
        }
    )
}

@Composable
fun GameOverOverlay(
    reason: String,
    profile: PlayerProfileEntity,
    onRestoreLife: (StoreItemId) -> Unit,
    onRetryLevel: () -> Unit,
    onOpenStore: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBrown.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LuxuryCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("game_over_overlay"),
            borderColor = CrimsonError.copy(alpha = 0.65f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(HeartRuby.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = null,
                        tint = HeartRuby,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = reason,
                    style = MaterialTheme.typography.headlineMedium.copy(color = DarkBrown),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "All 5 hearts have been used. Continue with coins or retry this level with 5 fresh hearts!",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))
                LivesHeartsRow(lives = profile.lives)

                Spacer(modifier = Modifier.height(18.dp))

                GoldPrimaryButton(
                    text = "Retry Level (5 Hearts)",
                    icon = Icons.Default.Refresh,
                    onClick = onRetryLevel,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "game_over_retry_button"
                )
                Spacer(modifier = Modifier.height(8.dp))
                CreamSecondaryButton(
                    text = "Continue +1 Life (2,000 Coins)",
                    icon = Icons.Default.Favorite,
                    onClick = { onRestoreLife(StoreItemId.EXTRA_LIFE_1) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "restore_1_life_button"
                )
                Spacer(modifier = Modifier.height(8.dp))
                CreamSecondaryButton(
                    text = "Continue +3 Lives (5,000 Coins)",
                    icon = Icons.Default.MonetizationOn,
                    onClick = { onRestoreLife(StoreItemId.EXTRA_LIVES_3) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreamSecondaryButton(
                        text = "Store",
                        icon = Icons.Default.Storefront,
                        onClick = onOpenStore,
                        modifier = Modifier.weight(1f)
                    )
                    CreamSecondaryButton(
                        text = "Main Menu",
                        icon = Icons.Default.Home,
                        onClick = onMainMenu,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun LevelCompletedOverlay(
    result: LevelCompletionResult,
    onNextLevel: () -> Unit,
    onReplayLevel: () -> Unit,
    onMainMenu: () -> Unit
) {
    val anim = rememberInfiniteTransition(label = "victory_particles")
    val phase by anim.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "particle_phase"
    )
    val seeds = remember {
        List(22) { i ->
            val rng = Random(i * 97 + 13)
            Triple(rng.nextFloat(), rng.nextFloat() * 0.6f, 4f + rng.nextFloat() * 6f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBrown.copy(alpha = 0.68f))
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        // Golden celebration particle shower
        Canvas(modifier = Modifier.fillMaxSize()) {
            seeds.forEachIndexed { idx, (xFrac, yStart, radius) ->
                val yPos = ((yStart + phase) % 1f) * size.height
                val xPos = xFrac * size.width + sin(phase * 6.28f + idx) * 18f
                val alpha = (1f - ((yStart + phase) % 1f)).coerceIn(0.15f, 0.9f)
                drawCircle(
                    color = if (idx % 2 == 0) BrightGold.copy(alpha = alpha) else PureWhite.copy(alpha = alpha * 0.7f),
                    radius = radius,
                    center = Offset(xPos, yPos)
                )
            }
        }

        LuxuryCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("level_completed_overlay"),
            borderColor = Golden
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Level ${result.levelNumber} Complete!",
                    style = MaterialTheme.typography.headlineMedium.copy(color = DarkBrown),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Stars Row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { idx ->
                        val earned = idx < result.starsEarned
                        Icon(
                            imageVector = if (earned) Icons.Default.Star else Icons.Default.StarOutline,
                            contentDescription = null,
                            tint = if (earned) Golden else SoftBeige,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = LightIvory,
                    border = BorderStroke(1.dp, Golden.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompletionStatRow("Completion Time", formatTimeMMSS(result.timeSeconds))
                        CompletionStatRow("Mistakes", "${result.mistakes}")
                        CompletionStatRow("Hints Used", "${result.hintsUsed}")
                        HorizontalDivider(color = SoftBeige)
                        CompletionStatRow(
                            "Coins Earned",
                            "+${String.format(Locale.US, "%,d", result.coinsEarned)} Coins",
                            highlightColor = DeepGold
                        )
                        if (result.perfectBonus > 0) {
                            CompletionStatRow(
                                "Perfect Level Bonus",
                                "+${result.perfectBonus} Coins",
                                highlightColor = EmeraldSuccess
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                GoldPrimaryButton(
                    text = "Next Level (${result.nextLevelUnlocked})",
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    onClick = onNextLevel,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "next_level_button"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CreamSecondaryButton(
                        text = "Replay",
                        icon = Icons.Default.Refresh,
                        onClick = onReplayLevel,
                        modifier = Modifier.weight(1f)
                    )
                    CreamSecondaryButton(
                        text = "Menu",
                        icon = Icons.Default.Home,
                        onClick = onMainMenu,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletionStatRow(
    label: String,
    value: String,
    highlightColor: Color = DarkBrown
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(
                color = highlightColor,
                fontWeight = FontWeight.Bold
            )
        )
    }
}
