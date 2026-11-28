package com.pebbly.app.feature.pro

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.pebbly.app.core.database.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class BillingManager(
    context: Context,
    private val preferences: PreferencesRepository
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(Dispatchers.IO)

    private val _billingStatus = MutableStateFlow("Ready")
    val billingStatus: StateFlow<String> = _billingStatus

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .build()

    fun queryAndRestorePurchases() {
        connectAndRun {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            billingClient.queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val hasActive = purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    scope.launch { preferences.setProUnlocked(hasActive) }
                    _billingStatus.value = if (hasActive) "Pebbly Pro active" else "No active Pro subscription found"
                } else {
                    _billingStatus.value = "Play Billing unavailable (${result.debugMessage})"
                }
            }
        }
    }

    fun launchProPurchase(activity: Activity) {
        connectAndRun {
            val productList = listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(PRO_SUB_PRODUCT_ID)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            )
            val queryParams = QueryProductDetailsParams.newBuilder()
                .setProductList(productList)
                .build()
            billingClient.queryProductDetailsAsync(queryParams) { result, productDetailsList ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK || productDetailsList.isEmpty()) {
                    _billingStatus.value = "Play Console product ($PRO_SUB_PRODUCT_ID) not published in this test build"
                    return@queryProductDetailsAsync
                }
                val details = productDetailsList.first()
                val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                if (offerToken == null) {
                    _billingStatus.value = "No subscription offer available"
                    return@queryProductDetailsAsync
                }
                val flowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(
                        listOf(
                            BillingFlowParams.ProductDetailsParams.newBuilder()
                                .setProductDetails(details)
                                .setOfferToken(offerToken)
                                .build()
                        )
                    )
                    .build()
                billingClient.launchBillingFlow(activity, flowParams)
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.forEach { purchase ->
                if (!purchase.isAcknowledged) {
                    val ackParams = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(ackParams) {}
                }
            }
            scope.launch { preferences.setProUnlocked(true) }
            _billingStatus.value = "Welcome to Pebbly Pro!"
        } else if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            _billingStatus.value = "Purchase cancelled — core features stay 100% free."
        }
    }

    private fun connectAndRun(onConnected: () -> Unit) {
        if (billingClient.isReady) {
            onConnected()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    onConnected()
                } else {
                    _billingStatus.value = "Play Store connection unavailable"
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingStatus.value = "Billing service disconnected"
            }
        })
    }

    companion object {
        const val PRO_SUB_PRODUCT_ID = "pebbly_pro_monthly"
    }
}
