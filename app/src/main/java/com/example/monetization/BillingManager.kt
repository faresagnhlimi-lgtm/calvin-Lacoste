package com.example.monetization

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.data.model.BillingPlanInfo
import com.example.data.model.BillingStoreStatus
import com.example.data.model.BillingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Production Google Play Billing wrapper for Spotyme Premium subscriptions.
 *
 * Create these subscription product IDs inside Google Play Console before publishing:
 * - [PRODUCT_MONTHLY] ("spotyme_premium_monthly")
 * - [PRODUCT_YEARLY] ("spotyme_premium_yearly")
 *
 * Never fakes purchases or unlocks entitlements without a verified Google Play receipt.
 */
class BillingManager(context: Context) : PurchasesUpdatedListener {

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProducts()
            queryExistingPurchases()
            return
        }
        _state.update { it.copy(status = BillingStoreStatus.CONNECTING, message = null) }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProducts()
                    queryExistingPurchases()
                } else {
                    _state.update {
                        it.copy(
                            status = BillingStoreStatus.BILLING_UNAVAILABLE,
                            message = result.debugMessage.ifBlank { null }
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.update { it.copy(status = BillingStoreStatus.BILLING_UNAVAILABLE) }
            }
        })
    }

    fun queryProducts() {
        if (!billingClient.isReady) return

        val products = listOf(PRODUCT_MONTHLY, PRODUCT_YEARLY).map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(products)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, productDetailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _state.update {
                    it.copy(
                        status = BillingStoreStatus.ERROR,
                        message = result.debugMessage.ifBlank { null }
                    )
                }
                return@queryProductDetailsAsync
            }

            val list = productDetailsResult.productDetailsList
            productDetailsMap.clear()
            list.forEach { details -> productDetailsMap[details.productId] = details }

            val monthly = productDetailsMap[PRODUCT_MONTHLY]?.toPlanInfo()
            val yearly = productDetailsMap[PRODUCT_YEARLY]?.toPlanInfo()

            _state.update {
                it.copy(
                    status = if (monthly != null || yearly != null) {
                        BillingStoreStatus.READY
                    } else {
                        BillingStoreStatus.PRODUCTS_UNAVAILABLE
                    },
                    monthlyPlan = monthly,
                    yearlyPlan = yearly
                )
            }
        }
    }

    fun queryExistingPurchases() {
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val hasActivePremium = purchases.any { purchase ->
                    purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                        purchase.products.any { it == PRODUCT_MONTHLY || it == PRODUCT_YEARLY }
                }
                purchases.forEach { handlePurchase(it) }
                _state.update { it.copy(isPremium = hasActivePremium) }
            }
        }
    }

    fun launchSubscriptionFlow(activity: Activity, productId: String): Boolean {
        val details = productDetailsMap[productId] ?: return false
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: return false

        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()

        _state.update { it.copy(isProcessingPurchase = true, message = null) }
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(
                    isProcessingPurchase = false,
                    message = result.debugMessage.ifBlank { null }
                )
            }
            return false
        }
        return true
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        _state.update { it.copy(isProcessingPurchase = false) }
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                // User dismissed Play Billing sheet; keep state unchanged
            }
            else -> {
                _state.update { it.copy(message = result.debugMessage.ifBlank { null }) }
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        val isPremiumProduct = purchase.products.any { it == PRODUCT_MONTHLY || it == PRODUCT_YEARLY }
        if (!isPremiumProduct) return

        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
            if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update { it.copy(isPremium = true) }
                    }
                }
            } else {
                _state.update { it.copy(isPremium = true) }
            }
        }
    }

    private fun ProductDetails.toPlanInfo(): BillingPlanInfo? {
        val pricingPhase = subscriptionOfferDetails
            ?.firstOrNull()
            ?.pricingPhases
            ?.pricingPhaseList
            ?.lastOrNull()
            ?: return null
        return BillingPlanInfo(
            productId = productId,
            title = title,
            formattedPrice = pricingPhase.formattedPrice,
            billingPeriod = pricingPhase.billingPeriod
        )
    }

    fun release() {
        runCatching { billingClient.endConnection() }
    }

    companion object {
        const val PRODUCT_MONTHLY = "spotyme_premium_monthly"
        const val PRODUCT_YEARLY = "spotyme_premium_yearly"
        const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"
    }
}
