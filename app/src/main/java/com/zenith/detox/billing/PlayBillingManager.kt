package com.zenith.detox.billing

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
import com.zenith.detox.data.prefs.DetoxPreferences
import com.zenith.detox.data.prefs.ProPlanType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlayBillingManager(
    private val context: Context,
    private val prefs: DetoxPreferences
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _yearlyDetails = MutableStateFlow<ProductDetails?>(null)
    val yearlyDetails: StateFlow<ProductDetails?> = _yearlyDetails.asStateFlow()

    private val _lifetimeDetails = MutableStateFlow<ProductDetails?>(null)
    val lifetimeDetails: StateFlow<ProductDetails?> = _lifetimeDetails.asStateFlow()

    private val _billingMessage = MutableStateFlow<String?>(null)
    val billingMessage: StateFlow<String?> = _billingMessage.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun connect() {
        if (billingClient.isReady) {
            queryAllProducts()
            restorePurchases()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryAllProducts()
                    restorePurchases()
                } else {
                    _billingMessage.value = "Google Play Billing unavailable (${result.debugMessage})"
                }
            }

            override fun onBillingServiceDisconnected() {
                // Will reconnect on next user action
            }
        })
    }

    private fun queryAllProducts() {
        val subsParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_YEARLY)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            ).build()

        billingClient.queryProductDetailsAsync(subsParams) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _yearlyDetails.value = detailsList.firstOrNull()
            }
        }

        val inappParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_LIFETIME)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()

        billingClient.queryProductDetailsAsync(inappParams) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _lifetimeDetails.value = detailsList.firstOrNull()
            }
        }
    }

    fun launchYearlyPurchase(activity: Activity) {
        val details = _yearlyDetails.value
        val offerToken = details?.subscriptionOfferDetails?.firstOrNull()?.offerToken
        if (details == null || offerToken == null) {
            _billingMessage.value =
                "Play Store product '$PRODUCT_YEARLY' (\$1/yr) abhi Play Console mein publish nahi hai. Release upload ke baad automatically chalega."
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build()
                )
            ).build()
        billingClient.launchBillingFlow(activity, params)
    }

    fun launchLifetimePurchase(activity: Activity) {
        val details = _lifetimeDetails.value
        if (details == null) {
            _billingMessage.value =
                "Play Store product '$PRODUCT_LIFETIME' (\$3 Lifetime) abhi Play Console mein publish nahi hai. Release upload ke baad automatically chalega."
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            ).build()
        billingClient.launchBillingFlow(activity, params)
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            connect()
            return
        }
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        ) { _, purchases ->
            handlePurchases(purchases)
        }
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { _, purchases ->
            handlePurchases(purchases)
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases != null) handlePurchases(purchases)
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _billingMessage.value = "Payment cancelled."
            }
            else -> {
                _billingMessage.value = "Billing error: ${result.debugMessage}"
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        purchases.forEach { purchase ->
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) {}
                }
                val plan = when {
                    PRODUCT_LIFETIME in purchase.products -> ProPlanType.LIFETIME
                    PRODUCT_YEARLY in purchase.products -> ProPlanType.YEARLY
                    else -> ProPlanType.NONE
                }
                if (plan != ProPlanType.NONE) {
                    scope.launch {
                        prefs.setProStatus(unlocked = true, planType = plan)
                        _billingMessage.value = "Thank you! Zenith Pro ($plan) unlocked."
                    }
                }
            }
        }
    }

    fun clearMessage() {
        _billingMessage.value = null
    }

    fun destroy() {
        billingClient.endConnection()
    }

    companion object {
        const val PRODUCT_YEARLY = "zenith_yearly_1usd"       // $1 / year subscription
        const val PRODUCT_LIFETIME = "zenith_lifetime_3usd"   // $3 one-time lifetime
    }
}
