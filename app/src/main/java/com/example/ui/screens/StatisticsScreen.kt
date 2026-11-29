package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.DifficultyTier
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamTopBar
import com.example.ui.components.LuxuryCard
import com.example.ui.components.formatTimeMMSS
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.SoftBeige
import java.util.Locale

@Composable
fun StatisticsScreen(
    profile: PlayerProfileEntity,
    completedLevels: Int,
    totalStars: Int,
    onOpenStore: () -> Unit,
    onBack: () -> Unit
) {
    val accuracy = if (profile.totalTaps > 0) {
        (profile.correctTaps * 100f / profile.totalTaps.toFloat())
    } else {
        100f
    }
    val playerRank = (completedLevels / 5) + 1
    val currentTier = DifficultyTier.forLevel(profile.currentLevel)

    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CreamTopBar(
                title = "Player Statistics",
                onBack = onBack,
                coins = profile.coins,
                onCoinsClick = onOpenStore
            )

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Progression Overview", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))
                            StatRow("Player Rank", "Rank $playerRank")
                            StatRow("Current Level", "Level ${profile.currentLevel} (${currentTier.title})")
                            StatRow("Highest Unlocked", "Level ${profile.highestUnlockedLevel} / 10,000")
                            StatRow("Levels Completed", "$completedLevels / 10,000")
                            StatRow("Total Stars Earned", String.format(Locale.US, "%,d / 30,000", totalStars))
                        }
                    }
                }

                item {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Precision & Performance", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))
                            StatRow("Differences Found", String.format(Locale.US, "%,d", profile.totalDifferencesFound))
                            StatRow("Tap Accuracy", String.format(Locale.US, "%.1f%%", accuracy))
                            StatRow("Perfect Levels", "${profile.perfectLevelsCount}")
                            StatRow("Best Win Streak", "${profile.bestWinStreak} levels")
                            StatRow(
                                "Fastest Level Clear",
                                if (profile.fastestLevelSec > 0) formatTimeMMSS(profile.fastestLevelSec) else "—"
                            )
                            StatRow("Total Puzzle Time", formatDurationLong(profile.totalPlayTimeSec))
                        }
                    }
                }

                item {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Treasury & Equipment", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))
                            StatRow("Current Coins", String.format(Locale.US, "%,d", profile.coins))
                            StatRow("Lifetime Coins Earned", String.format(Locale.US, "%,d", profile.totalCoinsEarned))
                            StatRow("Hints Used", "${profile.totalHintsUsed}")
                            StatRow("Golden Magnifier", if (profile.hasGoldenMagnifier) "Owned (Ornate Gold Lens)" else "Not Owned")
                            StatRow("Royal Velvet Theme", if (profile.hasRoyalTheme) "Unlocked" else "Locked")
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = DeepGold,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = SoftBeige.copy(alpha = 0.7f))
    }
}

private fun formatDurationLong(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m ${secs}s"
}
