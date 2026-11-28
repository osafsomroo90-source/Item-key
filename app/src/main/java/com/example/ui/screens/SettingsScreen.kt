package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedPackEntity
import com.example.data.local.GameSettings
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.ComparisonLayout
import com.example.data.model.PuzzlePack
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamSecondaryButton
import com.example.ui.components.CreamTopBar
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepGold
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.Golden
import com.example.ui.theme.MediumBrown
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftBeige

@Composable
fun SettingsScreen(
    settings: GameSettings,
    profile: PlayerProfileEntity,
    puzzlePacks: List<PuzzlePack>,
    downloadedPacks: Map<String, DownloadedPackEntity>,
    packDownloadProgress: Map<String, Float>,
    onSetSound: (Boolean) -> Unit,
    onSetMusic: (Boolean) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetMusicVolume: (Float) -> Unit,
    onSetSfxVolume: (Float) -> Unit,
    onSetDefaultLayout: (ComparisonLayout) -> Unit,
    onToggleRoyalTheme: (Boolean) -> Unit,
    onDownloadPack: (PuzzlePack) -> Unit,
    onBack: () -> Unit
) {
    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CreamTopBar(title = "Settings", onBack = onBack)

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
                            Text("Audio & Feedback", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))

                            SettingToggleRow(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                title = "Sound Effects",
                                checked = settings.soundEnabled,
                                onCheckedChange = onSetSound
                            )
                            Slider(
                                value = settings.sfxVolume,
                                onValueChange = onSetSfxVolume,
                                enabled = settings.soundEnabled,
                                colors = SliderDefaults.colors(thumbColor = Golden, activeTrackColor = Golden)
                            )

                            SettingToggleRow(
                                icon = Icons.Default.MusicNote,
                                title = "Background Music",
                                checked = settings.musicEnabled,
                                onCheckedChange = onSetMusic
                            )
                            Slider(
                                value = settings.musicVolume,
                                onValueChange = onSetMusicVolume,
                                enabled = settings.musicEnabled,
                                colors = SliderDefaults.colors(thumbColor = Golden, activeTrackColor = Golden)
                            )

                            SettingToggleRow(
                                icon = Icons.Default.Vibration,
                                title = "Haptic Feedback",
                                checked = settings.hapticsEnabled,
                                onCheckedChange = onSetHaptics
                            )
                        }
                    }
                }

                item {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Puzzle Layout & Theme", style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown))
                            Text(
                                "Choose how the two real photographs are compared in portrait view:",
                                style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = settings.defaultLayout == ComparisonLayout.VERTICAL_STACK,
                                    onClick = { onSetDefaultLayout(ComparisonLayout.VERTICAL_STACK) },
                                    label = { Text("Top / Bottom") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Golden,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                                FilterChip(
                                    selected = settings.defaultLayout == ComparisonLayout.HORIZONTAL_SPLIT,
                                    onClick = { onSetDefaultLayout(ComparisonLayout.HORIZONTAL_SPLIT) },
                                    label = { Text("Side-by-Side") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Golden,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (profile.hasRoyalTheme) Icons.Default.Palette else Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = DeepGold
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text("Royal Velvet Cream Theme", style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown))
                                        Text(
                                            if (profile.hasRoyalTheme) "Unlocked in Store" else "Unlock in Store (50,000 Coins)",
                                            style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                                        )
                                    }
                                }
                                Switch(
                                    checked = profile.useRoyalTheme,
                                    enabled = profile.hasRoyalTheme,
                                    onCheckedChange = onToggleRoyalTheme,
                                    colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = Golden)
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Offline Photography Packs",
                        style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    Text(
                        text = "40 curated photographs are bundled offline. Download extra packs for offline access:",
                        style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                    )
                }

                items(puzzlePacks, key = { it.packId }) { pack ->
                    val isDone = downloadedPacks[pack.packId]?.downloaded == true
                    val dlProg = packDownloadProgress[pack.packId]
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, Golden.copy(alpha = 0.45f)),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pack.name, style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown))
                                    Text(
                                        "${pack.photos.size} real photos • ${pack.description}",
                                        style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                if (isDone) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = EmeraldSuccess)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Offline", style = MaterialTheme.typography.labelLarge.copy(color = EmeraldSuccess))
                                    }
                                } else if (dlProg == null) {
                                    CreamSecondaryButton(text = "Download", onClick = { onDownloadPack(pack) })
                                }
                            }
                            if (dlProg != null) {
                                Spacer(modifier = Modifier.height(8.dp))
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
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = DeepGold)
            Spacer(modifier = Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = PureWhite, checkedTrackColor = Golden)
        )
    }
}
