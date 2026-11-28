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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MonetizationOn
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerProfileEntity
import com.example.data.repository.GameRepository
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamTopBar
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.Golden
import com.example.ui.theme.LightIvory
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige
import java.time.LocalDate
import java.util.Locale

@Composable
fun DailyRewardsScreen(
    profile: PlayerProfileEntity,
    onClaimDailyLogin: () -> Unit,
    onClaimDailyChallenge: (Int) -> Unit,
    onOpenStore: () -> Unit,
    onBack: () -> Unit
) {
    val today = LocalDate.now().toEpochDay()
    val alreadyClaimedToday = profile.lastDailyClaimEpochDay == today
    val nextDayNumber = if (alreadyClaimedToday) {
        profile.dailyLoginStreak.coerceIn(1, 7)
    } else if (profile.lastDailyClaimEpochDay == today - 1L) {
        (profile.dailyLoginStreak % 7) + 1
    } else {
        1
    }

    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CreamTopBar(
                title = "Daily Rewards",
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
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Brush.radialGradient(listOf(BrightGold, Golden, DeepGold))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = PureWhite)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        "7-Day Royal Login Bonus",
                                        style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown)
                                    )
                                    Text(
                                        if (alreadyClaimedToday) "Come back tomorrow to continue your streak!"
                                        else "Day $nextDayNumber reward is ready to collect.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // 7-day grid (4 + 3)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (1..4).forEach { day ->
                                        DailyDayTile(
                                            day = day,
                                            coins = GameRepository.DAILY_LOGIN_REWARDS[day - 1],
                                            claimed = day < nextDayNumber || (alreadyClaimedToday && day <= nextDayNumber),
                                            isTodayTarget = !alreadyClaimedToday && day == nextDayNumber,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (5..7).forEach { day ->
                                        DailyDayTile(
                                            day = day,
                                            coins = GameRepository.DAILY_LOGIN_REWARDS[day - 1],
                                            claimed = day < nextDayNumber || (alreadyClaimedToday && day <= nextDayNumber),
                                            isTodayTarget = !alreadyClaimedToday && day == nextDayNumber,
                                            extraNote = if (day == 7) "+1 Hint" else null,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            GoldPrimaryButton(
                                text = if (alreadyClaimedToday) "Claimed Today" else "Claim Day $nextDayNumber Reward",
                                enabled = !alreadyClaimedToday,
                                onClick = onClaimDailyLogin,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "claim_daily_login_button"
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Daily Challenges",
                        style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(GameRepository.DAILY_CHALLENGES, key = { it.index }) { ch ->
                    val currentProgress = when (ch.index) {
                        0 -> profile.dailyLevelsCompleted
                        1 -> profile.dailyDiffsFound
                        else -> profile.dailyPerfectLevels
                    }
                    val claimed = (profile.dailyChallengesClaimedMask and (1 shl ch.index)) != 0
                    val ready = currentProgress >= ch.targetCount && !claimed

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite,
                        border = BorderStroke(1.2.dp, Golden.copy(alpha = 0.5f)),
                        shadowElevation = 3.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ch.title,
                                        style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown)
                                    )
                                    Text(
                                        ch.description,
                                        style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                                    )
                                }
                                Surface(shape = RoundedCornerShape(50), color = SoftBeige) {
                                    Text(
                                        "+${ch.rewardCoins} Coins",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = DeepGold,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { (currentProgress.toFloat() / ch.targetCount.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = Golden,
                                trackColor = SoftBeige
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${currentProgress.coerceAtMost(ch.targetCount)} / ${ch.targetCount}",
                                    style = MaterialTheme.typography.labelMedium.copy(color = MediumBrown)
                                )
                                if (claimed) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Claimed", style = MaterialTheme.typography.labelLarge.copy(color = EmeraldSuccess))
                                    }
                                } else {
                                    GoldPrimaryButton(
                                        text = "Claim",
                                        enabled = ready,
                                        onClick = { onClaimDailyChallenge(ch.index) },
                                        testTag = "claim_challenge_${ch.index}"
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

@Composable
private fun DailyDayTile(
    day: Int,
    coins: Int,
    claimed: Boolean,
    isTodayTarget: Boolean,
    extraNote: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = when {
            isTodayTarget -> LightIvory
            claimed -> SoftBeige.copy(alpha = 0.7f)
            else -> PureWhite
        },
        border = BorderStroke(
            width = if (isTodayTarget) 2.dp else 1.dp,
            color = if (isTodayTarget) Golden else Golden.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Day $day",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = MediumBrown,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Icon(
                imageVector = if (claimed) Icons.Default.CheckCircle else Icons.Default.MonetizationOn,
                contentDescription = null,
                tint = if (claimed) EmeraldSuccess else Golden,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                String.format(Locale.US, "%,d", coins),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = DarkBrown,
                    fontWeight = FontWeight.Bold
                )
            )
            if (extraNote != null) {
                Text(
                    extraNote,
                    style = MaterialTheme.typography.labelSmall.copy(color = DeepGold)
                )
            }
        }
    }
}
