package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedPackEntity
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.DifficultyTier
import com.example.data.model.PuzzlePack
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamSecondaryButton
import com.example.ui.components.CreamTopBar
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.Golden
import com.example.ui.theme.LightIvory
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige
import kotlin.math.ceil

@Composable
fun LevelSelectionScreen(
    profile: PlayerProfileEntity,
    progressMap: Map<Int, LevelProgressEntity>,
    puzzlePacks: List<PuzzlePack>,
    downloadedPacks: Map<String, DownloadedPackEntity>,
    packDownloadProgress: Map<String, Float>,
    onDownloadPack: (PuzzlePack) -> Unit,
    onSelectLevel: (Int) -> Unit,
    onOpenStore: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTier by remember { mutableStateOf<DifficultyTier?>(null) }
    val pageSize = 50
    val activeRange = selectedTier?.levelRange ?: (1..10_000)
    val totalInRange = activeRange.last - activeRange.first + 1
    val totalPages = ceil(totalInRange / pageSize.toDouble()).toInt().coerceAtLeast(1)

    val initialPage = remember(selectedTier, profile.currentLevel) {
        if (profile.currentLevel in activeRange) {
            ((profile.currentLevel - activeRange.first) / pageSize).coerceIn(0, totalPages - 1)
        } else {
            0
        }
    }
    var pageIndex by remember(selectedTier) { mutableIntStateOf(initialPage) }

    var showJumpDialog by remember { mutableStateOf(false) }
    var showPacksDialog by remember { mutableStateOf(false) }

    val startLevel = activeRange.first + pageIndex * pageSize
    val endLevel = (startLevel + pageSize - 1).coerceAtMost(activeRange.last)
    val levelsOnPage = remember(startLevel, endLevel) { (startLevel..endLevel).toList() }

    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CreamTopBar(
                title = "10,000 Levels",
                onBack = onBack,
                coins = profile.coins,
                onCoinsClick = onOpenStore
            )

            // Difficulty Tier Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedTier == null,
                        onClick = { selectedTier = null },
                        label = { Text("All (1–10k)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Golden,
                            selectedLabelColor = PureWhite,
                            containerColor = PureWhite,
                            labelColor = DarkBrown
                        )
                    )
                }
                items(DifficultyTier.entries) { tier ->
                    FilterChip(
                        selected = selectedTier == tier,
                        onClick = { selectedTier = tier },
                        label = { Text("${tier.title} (${tier.levelRange.first}–${tier.levelRange.last})") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(tier.badgeColorHex),
                            selectedLabelColor = PureWhite,
                            containerColor = PureWhite,
                            labelColor = DarkBrown
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Chapter/Page Navigator + Jump + Offline Packs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Golden.copy(alpha = 0.45f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (pageIndex > 0) pageIndex-- },
                            enabled = pageIndex > 0
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous Page",
                                tint = if (pageIndex > 0) DarkBrown else SoftBeige
                            )
                        }
                        Text(
                            text = "Levels $startLevel–$endLevel",
                            style = MaterialTheme.typography.labelLarge.copy(color = DarkBrown),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { if (pageIndex < totalPages - 1) pageIndex++ },
                            enabled = pageIndex < totalPages - 1
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next Page",
                                tint = if (pageIndex < totalPages - 1) DarkBrown else SoftBeige
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, Golden.copy(alpha = 0.5f)),
                        onClick = { showJumpDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Jump", tint = DeepGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Jump", style = MaterialTheme.typography.labelLarge.copy(color = DarkBrown))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, Golden.copy(alpha = 0.5f)),
                        onClick = { showPacksDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = "Offline Packs", tint = DeepGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Packs", style = MaterialTheme.typography.labelLarge.copy(color = DarkBrown))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Grid of Levels on Current Page
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 86.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(levelsOnPage, key = { it }) { lvl ->
                    val unlocked = lvl <= profile.highestUnlockedLevel
                    val progress = progressMap[lvl]
                    val tier = DifficultyTier.forLevel(lvl)
                    val isCurrent = lvl == profile.currentLevel

                    LevelTile(
                        levelNumber = lvl,
                        tier = tier,
                        unlocked = unlocked,
                        isCurrent = isCurrent,
                        stars = progress?.stars ?: 0,
                        completed = progress?.completed == true,
                        onClick = { if (unlocked) onSelectLevel(lvl) }
                    )
                }
            }
        }
    }

    if (showJumpDialog) {
        var inputText by remember { mutableStateOf(profile.currentLevel.toString()) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = LightIvory,
            title = {
                Text("Jump to Level", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))
            },
            text = {
                Column {
                    Text(
                        "Enter a level number (1 – 10,000). Unlocked up to ${profile.highestUnlockedLevel}.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it.filter(Char::isDigit).take(5); errorMsg = null },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        label = { Text("Level #") }
                    )
                    if (errorMsg != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                GoldPrimaryButton(
                    text = "Go",
                    onClick = {
                        val num = inputText.toIntOrNull()
                        if (num == null || num !in 1..10_000) {
                            errorMsg = "Enter a valid number between 1 and 10,000."
                        } else {
                            selectedTier = null
                            pageIndex = ((num - 1) / pageSize).coerceIn(0, (10_000 / pageSize) - 1)
                            showJumpDialog = false
                            if (num <= profile.highestUnlockedLevel) {
                                onSelectLevel(num)
                            }
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text("Cancel", color = DarkBrown)
                }
            }
        )
    }

    if (showPacksDialog) {
        AlertDialog(
            onDismissRequest = { showPacksDialog = false },
            containerColor = LightIvory,
            title = {
                Text("Offline Photography Packs", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "40 high-res real photographs are bundled offline. Download extra curated packs for even more scenic variety offline!",
                        style = MaterialTheme.typography.bodyMedium.copy(color = MediumBrown)
                    )
                    puzzlePacks.forEach { pack ->
                        val isDone = downloadedPacks[pack.packId]?.downloaded == true
                        val dlProg = packDownloadProgress[pack.packId]
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PureWhite,
                            border = BorderStroke(1.dp, Golden.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            pack.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = DarkBrown,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${pack.photos.size} real photos • ${pack.description}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (isDone) {
                                        Text(
                                            "Offline Ready",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = EmeraldSuccess,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    } else if (dlProg == null) {
                                        CreamSecondaryButton(
                                            text = "Get",
                                            onClick = { onDownloadPack(pack) }
                                        )
                                    }
                                }
                                if (dlProg != null) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { dlProg },
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                                        color = Golden,
                                        trackColor = SoftBeige
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPacksDialog = false }) {
                    Text("Close", color = DarkBrown)
                }
            }
        )
    }
}

@Composable
private fun LevelTile(
    levelNumber: Int,
    tier: DifficultyTier,
    unlocked: Boolean,
    isCurrent: Boolean,
    stars: Int,
    completed: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .aspectRatio(0.95f)
            .testTag("level_tile_$levelNumber")
            .clickable(enabled = unlocked, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = when {
            isCurrent -> LightIvory
            unlocked -> PureWhite
            else -> SoftBeige.copy(alpha = 0.65f)
        },
        border = BorderStroke(
            width = if (isCurrent) 2.2.dp else 1.1.dp,
            color = when {
                isCurrent -> Golden
                unlocked -> Golden.copy(alpha = 0.45f)
                else -> MediumBrown.copy(alpha = 0.2f)
            }
        ),
        shadowElevation = if (unlocked) 3.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(tier.badgeColorHex).copy(alpha = if (unlocked) 0.85f else 0.3f))
            )

            if (unlocked) {
                Text(
                    text = "$levelNumber",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = DarkBrown,
                        fontWeight = FontWeight.Bold
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(3) { idx ->
                        Icon(
                            imageVector = if (idx < stars) Icons.Default.Star else Icons.Default.StarOutline,
                            contentDescription = null,
                            tint = if (idx < stars) Golden else SoftBeige,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = MediumBrown.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "$levelNumber",
                    style = MaterialTheme.typography.labelSmall.copy(color = MediumBrown.copy(alpha = 0.7f))
                )
            }
        }
    }
}
