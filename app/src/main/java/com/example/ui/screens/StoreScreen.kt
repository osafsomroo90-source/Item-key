package com.example.ui.screens

import android.app.Activity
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PlayerProfileEntity
import com.example.data.model.StoreItem
import com.example.data.model.StoreItemId
import com.example.data.repository.GameRepository
import com.example.engine.BillingUiState
import com.example.ui.components.CreamScreenBackground
import com.example.ui.components.CreamTopBar
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LivesHeartsRow
import com.example.ui.components.LuxuryCard
import com.example.ui.theme.BrightGold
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

@Composable
fun StoreScreen(
    profile: PlayerProfileEntity,
    hintInventory: Int,
    billingState: BillingUiState,
    onPurchaseItem: (StoreItemId, Activity?) -> Unit,
    onBack: () -> Unit
) {
    val activity = LocalContext.current as? Activity
    val coinItems = GameRepository.STORE_ITEMS.filter { it.coinCost != null }
    val iapItems = GameRepository.STORE_ITEMS.filter { it.iapProductId != null }

    CreamScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CreamTopBar(
                title = "Boutique Store",
                onBack = onBack,
                coins = profile.coins
            )

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    LuxuryCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LivesHeartsRow(
                                lives = profile.lives
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SoftBeige
                            ) {
                                Text(
                                    text = "Hints: $hintInventory",
                                    style = MaterialTheme.typography.labelLarge.copy(color = DarkBrown),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Supplies & Luxury Upgrades",
                        style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(coinItems, key = { it.id.name }) { item ->
                    val alreadyOwned = (item.id == StoreItemId.GOLDEN_MAGNIFIER && profile.hasGoldenMagnifier) ||
                        (item.id == StoreItemId.ROYAL_THEME && profile.hasRoyalTheme)
                    val livesFull = (item.id == StoreItemId.EXTRA_LIFE_1 || item.id == StoreItemId.EXTRA_LIVES_3) &&
                        profile.lives >= GameRepository.MAX_LIVES
                    val cost = item.coinCost ?: 0
                    val affordable = profile.coins >= cost

                    StoreItemRow(
                        item = item,
                        buttonText = when {
                            alreadyOwned -> "Owned"
                            livesFull -> "Full (5/5)"
                            else -> "${String.format(Locale.US, "%,d", cost)} Coins"
                        },
                        enabled = !alreadyOwned && !livesFull && affordable,
                        owned = alreadyOwned,
                        onClick = { onPurchaseItem(item.id, activity) }
                    )
                }

                item {
                    Text(
                        text = "Royal Coin Vault (Google Play)",
                        style = MaterialTheme.typography.titleLarge.copy(color = DarkBrown),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    if (!billingState.isBillingAvailable || billingState.statusMessage != null) {
                        Text(
                            text = billingState.statusMessage
                                ?: "Real-money coin bundles require an active Google Play Store connection.",
                            style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                items(iapItems, key = { it.id.name }) { item ->
                    val sku = item.iapProductId
                    val playPrice = sku?.let { billingState.products[it]?.oneTimePurchaseOfferDetails?.formattedPrice }
                    val canBuyIap = billingState.isBillingAvailable && playPrice != null
                    StoreItemRow(
                        item = item,
                        buttonText = playPrice ?: "Play Store Only",
                        enabled = canBuyIap,
                        owned = false,
                        onClick = { onPurchaseItem(item.id, activity) }
                    )
                }

                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun StoreItemRow(
    item: StoreItem,
    buttonText: String,
    enabled: Boolean,
    owned: Boolean,
    onClick: () -> Unit
) {
    val icon = when (item.id) {
        StoreItemId.EXTRA_LIFE_1, StoreItemId.EXTRA_LIVES_3 -> Icons.Default.Favorite
        StoreItemId.HINT_1, StoreItemId.HINTS_5 -> Icons.Default.Search
        StoreItemId.GOLDEN_MAGNIFIER -> Icons.Default.AutoAwesome
        StoreItemId.ROYAL_THEME -> Icons.Default.Palette
        else -> Icons.Default.MonetizationOn
    }
    val iconTint = when (item.id) {
        StoreItemId.EXTRA_LIFE_1, StoreItemId.EXTRA_LIVES_3 -> HeartRuby
        else -> PureWhite
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_item_${item.id.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        border = BorderStroke(1.2.dp, Golden.copy(alpha = 0.5f)),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (iconTint == HeartRuby) Brush.radialGradient(listOf(LightIvory, SoftBeige))
                        else Brush.radialGradient(listOf(BrightGold, Golden, DeepGold))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(25.dp))
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(color = DarkBrown)
                    )
                    if (item.badge != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(shape = RoundedCornerShape(50), color = SoftBeige) {
                            Text(
                                text = item.badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = DeepGold,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(color = MediumBrown)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            if (owned) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Owned", tint = EmeraldSuccess, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Owned", style = MaterialTheme.typography.labelLarge.copy(color = EmeraldSuccess))
                }
            } else {
                GoldPrimaryButton(
                    text = buttonText,
                    onClick = onClick,
                    enabled = enabled,
                    testTag = "buy_${item.id.name.lowercase()}"
                )
            }
        }
    }
}
