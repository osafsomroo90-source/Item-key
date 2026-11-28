package com.example.engine

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BillingUiState(
    val isBillingAvailable: Boolean = false,
    val statusMessage: String? = null,
    val products: Map<String, ProductDetails> = emptyMap()
)

class PlayBillingManager(
    context: Context,
    private val onCoinsPurchased: (Int) -> Unit
) : PurchasesUpdatedListener {

    companion object {
        const val SKU_COINS_1000 = "coins_pack_1000"
        const val SKU_COINS_5000 = "coins_pack_5000"
        const val SKU_COINS_10000 = "coins_pack_10000"

        val SKU_COIN_REWARDS = mapOf(
            SKU_COINS_1000 to 1000,
            SKU_COINS_5000 to 5000,
            SKU_COINS_10000 to 10000
        )
    }

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val billingClient: BillingClient? = runCatching {
        BillingClient.newBuilder(context.applicationContext)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
            )
            .build()
    }.getOrNull()

    fun connect() {
        val client = billingClient ?: run {
            _state.value = _state.value.copy(
                isBillingAvailable = false,
                statusMessage = "Google Play Billing service unavailable on this device."
            )
            return
        }
        if (client.isReady) return
        runCatching {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.value = _state.value.copy(
                            isBillingAvailable = true,
                            statusMessage = null
                        )
                        queryProducts()
                    } else {
                        _state.value = _state.value.copy(
                            isBillingAvailable = false,
                            statusMessage = "Google Play Store billing is unavailable on this device."
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.value = _state.value.copy(isBillingAvailable = false)
                }
            })
        }.onFailure {
            _state.value = _state.value.copy(
                isBillingAvailable = false,
                statusMessage = "Google Play Billing service not installed."
            )
        }
    }

    private fun queryProducts() {
        val client = billingClient ?: return
        val productList = SKU_COIN_REWARDS.keys.map { sku ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(sku)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        client.queryProductDetailsAsync(params) { billingResult, detailsList ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val map = detailsList.associateBy { it.productId }
                _state.value = _state.value.copy(
                    products = map,
                    statusMessage = if (map.isEmpty()) {
                        "Play Console products not configured yet. Real-money purchases require Play Store setup."
                    } else null
                )
            }
        }
    }

    fun launchPurchase(activity: Activity, productId: String): String? {
        val client = billingClient
        if (client == null || !_state.value.isBillingAvailable) {
            return "Google Play Billing is unavailable on this device."
        }
        val details = _state.value.products[productId]
            ?: return "This coin bundle is not yet published on Google Play Console."

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            )
            .build()

        val result = client.launchBillingFlow(activity, flowParams)
        return if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            "Purchase cancelled or unavailable (${result.debugMessage})."
        } else {
            null
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            for (purchase in purchases) {
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    val consumeParams = ConsumeParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient?.consumeAsync(consumeParams) { consumeResult, _ ->
                        if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            val totalCoins = purchase.products.sumOf { SKU_COIN_REWARDS[it] ?: 0 }
                            if (totalCoins > 0) {
                                onCoinsPurchased(totalCoins)
                            }
                        }
                    }
                }
            }
        }
    }

    fun endConnection() {
        runCatching { billingClient?.endConnection() }
    }
}
