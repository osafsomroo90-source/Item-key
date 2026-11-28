package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AchievementEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.repository.GameRepository
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamTopBar
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.Golden
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige
import java.util.Locale

@Composable
fun AchievementsScreen(
    profile: PlayerProfileEntity,
    completedLevels: Int,
    achievementsMap: Map<String, AchievementEntity>,
    onClaimAchievement: (String) -> Unit,
    onOpenStore: () -> Unit,
    onBack: () -> Unit
) {
    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CreamTopBar(
                title = "Achievements",
                onBack = onBack,
                coins = profile.coins,
                onCoinsClick = onOpenStore
            )

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(GameRepository.ACHIEVEMENTS, key = { it.id }) { def ->
                    val entity = achievementsMap[def.id]
                    val unlocked = entity?.unlocked == true
                    val claimed = entity?.rewardClaimed == true

                    val progressVal = when (def.id) {
                        "first_step", "levels_10", "levels_50" -> completedLevels
                        "levels_100", "levels_500" -> profile.highestUnlockedLevel
                        "diffs_100", "diffs_500" -> profile.totalDifferencesFound
                        "perfect_5", "perfect_25" -> profile.perfectLevelsCount
                        "streak_5" -> profile.bestWinStreak
                        "coins_10k" -> profile.totalCoinsEarned
                        "fast_solve" -> if (profile.fastestLevelSec in 1..34) 1 else 0
                        else -> 0
                    }.coerceAtMost(def.targetCount)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite,
                        border = BorderStroke(
                            1.2.dp,
                            if (unlocked) Golden else Golden.copy(alpha = 0.35f)
                        ),
                        shadowElevation = 3.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (unlocked) Brush.radialGradient(listOf(BrightGold, Golden, DeepGold))
                                            else Brush.radialGradient(listOf(SoftBeige, SoftBeige))
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = if (unlocked) PureWhite else MediumBrown
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(def.title, style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown))
                                    Text(def.description, style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown))
                                }
                                Surface(shape = RoundedCornerShape(50), color = SoftBeige) {
                                    Text(
                                        "+${String.format(Locale.US, "%,d", def.rewardCoins)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = DeepGold,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { (progressVal.toFloat() / def.targetCount.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (unlocked) Golden else MediumBrown.copy(alpha = 0.5f),
                                trackColor = SoftBeige
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "$progressVal / ${def.targetCount}",
                                    style = MaterialTheme.typography.labelMedium.copy(color = MediumBrown)
                                )
                                if (claimed) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Claimed", style = MaterialTheme.typography.labelLarge.copy(color = EmeraldSuccess))
                                    }
                                } else if (unlocked) {
                                    GoldPrimaryButton(
                                        text = "Claim Coins",
                                        onClick = { onClaimAchievement(def.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
