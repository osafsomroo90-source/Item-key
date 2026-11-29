package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.DifficultyTier
import com.example.data.model.PhotoEntry
import com.example.engine.LevelGenerator
import com.example.engine.PhotoCatalogLoader
import com.example.ui.components.AdBannerBar
import com.example.ui.components.CoinPill
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamSecondaryButton
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LivesHeartsRow
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.BrightGold
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.Golden
import com.example.ui.theme.LightIvory
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige
import java.time.LocalDate

@Composable
fun MainMenuScreen(
    profile: PlayerProfileEntity,
    completedLevels: Int,
    totalStars: Int,
    isOnline: Boolean,
    catalog: List<PhotoEntry>,
    catalogLoader: PhotoCatalogLoader,
    onContinueLevel: (Int) -> Unit,
    onOpenLevels: () -> Unit,
    onOpenStore: () -> Unit,
    onOpenDailyRewards: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenStatistics: () -> Unit
) {
    val playerRank = (completedLevels / 5) + 1
    val currentTier = DifficultyTier.forLevel(profile.currentLevel)
    val canClaimDaily = profile.lastDailyClaimEpochDay != LocalDate.now().toEpochDay()

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val currentSpec = remember(profile.currentLevel, catalog) {
        if (catalog.isNotEmpty()) LevelGenerator.generateLevel(profile.currentLevel, catalog) else null
    }

    LaunchedEffect(currentSpec?.photoId, catalog) {
        if (currentSpec != null && catalog.isNotEmpty()) {
            val entry = catalog.firstOrNull { it.id == currentSpec.photoId } ?: catalog.first()
            previewBitmap = catalogLoader.loadThumbnailBitmap(entry, 640)
        }
    }

    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Status Row: Player Rank, Lives, Coins
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PureWhite,
                        border = BorderStroke(1.2.dp, Golden.copy(alpha = 0.6f)),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(BrightGold, DeepGold))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Player Level",
                                    tint = PureWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Rank $playerRank",
                                style = MaterialTheme.typography.labelLarge.copy(color = DarkBrown),
                                modifier = Modifier.testTag("player_level_text")
                            )
                        }
                    }

                    CoinPill(
                        coins = profile.coins,
                        onClick = onOpenStore,
                        modifier = Modifier.testTag("menu_coins_pill")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LivesHeartsRow(
                    lives = profile.lives,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Title Header
                Text(
                    text = "SPOTORIA",
                    style = MaterialTheme.typography.displaySmall.copy(
                        color = DarkBrown,
                        letterSpacing = 1.5.sp
                    )
                )
                Text(
                    text = "$completedLevels / 10,000 Levels Completed  •  $totalStars Stars",
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Featured Real Photography Card for Current Level
                LuxuryCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = Golden.copy(alpha = 0.7f),
                    cornerRadius = 24.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(SoftBeige)
                    ) {
                        val bmp = previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = currentSpec?.photoTitle ?: "Featured Puzzle Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            DarkBrown.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        )
                        // Tier badge
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(50),
                            color = Color(currentTier.badgeColorHex)
                        ) {
                            Text(
                                text = currentTier.title.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        // Bottom photo caption
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Level ${profile.currentLevel}",
                                style = MaterialTheme.typography.headlineMedium.copy(color = PureWhite)
                            )
                            Text(
                                text = currentSpec?.let {
                                    "${it.photoCategory} • ${it.differences.size} Differences"
                                } ?: "Real Photographic Scene",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = LightIvory.copy(alpha = 0.92f)
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Primary Actions inside hero card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GoldPrimaryButton(
                            text = "Continue Level ${profile.currentLevel}",
                            icon = Icons.Default.PlayArrow,
                            onClick = { onContinueLevel(profile.currentLevel) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "continue_button"
                        )
                        CreamSecondaryButton(
                            text = "Play & Browse 10,000 Levels",
                            icon = Icons.Default.GridView,
                            onClick = onOpenLevels,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "play_levels_button"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2x2 Primary Menu Grid: Store, Daily Rewards, Achievements, Statistics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MenuActionTile(
                        title = "Store",
                        subtitle = "Coins & Upgrades",
                        icon = Icons.Default.Storefront,
                        badge = null,
                        onClick = onOpenStore,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_store_button"
                    )
                    MenuActionTile(
                        title = "Daily Rewards",
                        subtitle = if (canClaimDaily) "Ready to claim!" else "Streak Day ${profile.dailyLoginStreak}",
                        icon = Icons.Default.CardGiftcard,
                        badge = if (canClaimDaily) "NEW" else null,
                        onClick = onOpenDailyRewards,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_daily_button"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MenuActionTile(
                        title = "Achievements",
                        subtitle = "Milestones & Bonuses",
                        icon = Icons.Default.EmojiEvents,
                        badge = null,
                        onClick = onOpenAchievements,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_achievements_button"
                    )
                    MenuActionTile(
                        title = "Statistics",
                        subtitle = "${profile.totalDifferencesFound} Found",
                        icon = Icons.Default.BarChart,
                        badge = null,
                        onClick = onOpenStatistics,
                        modifier = Modifier.weight(1f),
                        testTag = "menu_stats_button"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                CreamSecondaryButton(
                    text = "Settings & Offline Photo Packs",
                    icon = Icons.Default.Settings,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "menu_settings_button"
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
            }

            AdBannerBar(isOnline = isOnline)
        }
    }
}

@Composable
private fun MenuActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        border = BorderStroke(1.2.dp, Golden.copy(alpha = 0.45f)),
        shadowElevation = 3.dp
    ) {
        Box(modifier = Modifier.padding(14.dp)) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SoftBeige),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = DeepGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (badge != null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Golden
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
