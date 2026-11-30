package com.qiblio.app.data.platform

import android.app.Activity
import android.content.Context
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
import com.qiblio.app.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

data class StoreProduct(val id: String, val title: String, val price: String, val period: String, val details: ProductDetails, val offerToken: String)

enum class BillingMessage { NONE, PENDING, CANCELED, ERROR, VERIFIED, NOT_VERIFIED, LOGIN_REQUIRED, UNAVAILABLE }

data class BillingState(
    val connected: Boolean = false,
    val loading: Boolean = false,
    val products: List<StoreProduct> = emptyList(),
    val message: BillingMessage = BillingMessage.NONE,
)

/**
 * Google Play Billing (subscriptions). Purchases are only honoured after the Qıblio server verified them with
 * the Google Play Developer API; the app never unlocks premium on the device's word alone.
 */
@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext context: Context,
    private val platform: PlatformRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : PurchasesUpdatedListener {
    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private val _state = MutableStateFlow(BillingState())
    val state: StateFlow<BillingState> = _state.asStateFlow()

    /** Premium is purchasable only when the panel enabled it and the server can verify Google Play receipts. */
    val storeEnabled: Flow<Boolean> = platform.config.combine(platform.entitlement) { config, _ ->
        platform.isConfigured && config?.premium?.enabled == true && config.premium.verificationAvailable
    }

    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        return suspendCancellableCoroutine { cont ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {
                    _state.update { it.copy(connected = false) }
                }
            })
        }.also { ok -> _state.update { it.copy(connected = ok) } }
    }

    suspend fun loadProducts() {
        val config = platform.config.first() ?: return
        if (!config.premium.enabled || config.premium.products.isEmpty()) return
        _state.update { it.copy(loading = true) }
        if (!connect()) {
            _state.update { it.copy(loading = false, message = BillingMessage.UNAVAILABLE) }
            return
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            config.premium.products.map {
                QueryProductDetailsParams.Product.newBuilder().setProductId(it.id).setProductType(BillingClient.ProductType.SUBS).build()
            },
        ).build()
        val details: List<ProductDetails> = suspendCancellableCoroutine { cont ->
            client.queryProductDetailsAsync(params) { result, queryResult ->
                if (cont.isActive) {
                    cont.resume(if (result.responseCode == BillingClient.BillingResponseCode.OK) queryResult.productDetailsList else emptyList())
                }
            }
        }
        val products = details.mapNotNull { d ->
            val offer = d.subscriptionOfferDetails?.let { offers -> offers.firstOrNull { it.offerId == null } ?: offers.firstOrNull() }
                ?: return@mapNotNull null
            val phase = offer.pricingPhases.pricingPhaseList.lastOrNull() ?: return@mapNotNull null
            StoreProduct(d.productId, d.name, phase.formattedPrice, phase.billingPeriod, d, offer.offerToken)
        }
        _state.update { it.copy(loading = false, products = products, message = if (products.isEmpty()) BillingMessage.UNAVAILABLE else it.message) }
    }

    suspend fun purchase(activity: Activity, product: StoreProduct) {
        if (platform.me().isFailure) {
            _state.update { it.copy(message = BillingMessage.LOGIN_REQUIRED) }
            return
        }
        if (!connect()) return
        val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(
            listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product.details).setOfferToken(product.offerToken).build()),
        ).build()
        val result = client.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) _state.update { it.copy(message = BillingMessage.ERROR) }
    }

    /** "Restore purchases": re-sends every active subscription token to the server for verification. */
    suspend fun restore() {
        if (!connect()) return
        val purchases: List<Purchase> = suspendCancellableCoroutine { cont ->
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { result, list ->
                if (cont.isActive) cont.resume(if (result.responseCode == BillingClient.BillingResponseCode.OK) list else emptyList())
            }
        }
        if (purchases.isEmpty()) {
            platform.refreshEntitlement()
            _state.update { it.copy(message = BillingMessage.NOT_VERIFIED) }
        }
        purchases.forEach { verify(it) }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases.orEmpty().forEach { p -> scope.launch { verify(p) } }
            BillingClient.BillingResponseCode.USER_CANCELED -> _state.update { it.copy(message = BillingMessage.CANCELED) }
            else -> _state.update { it.copy(message = BillingMessage.ERROR) }
        }
    }

    private suspend fun verify(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            _state.update { it.copy(message = BillingMessage.PENDING) }
            return
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val productId = purchase.products.firstOrNull() ?: return
        val verified = platform.verifyPurchase(productId, purchase.purchaseToken)
        _state.update {
            it.copy(message = if (verified.getOrNull()?.premium == true) BillingMessage.VERIFIED else BillingMessage.NOT_VERIFIED)
        }
    }

    fun clearMessage() = _state.update { it.copy(message = BillingMessage.NONE) }
}

/** Which features need premium. When premium is disabled in the panel everything is free. */
@Singleton
class PremiumGate @Inject constructor(private val platform: PlatformRepository) {
    data class Status(val premiumActive: Boolean, val lockedFeatures: Set<String>) {
        fun isLocked(feature: String): Boolean = !premiumActive && feature in lockedFeatures
    }

    val status: Flow<Status> = platform.config.combine(platform.entitlement) { config, entitlement ->
        val enabled = config?.premium?.enabled == true && config.premium.verificationAvailable
        Status(entitlement?.premium == true, if (enabled) config?.premium?.features.orEmpty().toSet() else emptySet())
    }

    companion object {
        const val CLOUD_SYNC = "cloud_sync"
        const val ADVANCED_STATS = "advanced_stats"
        const val MULTI_HATIM = "multi_hatim"
        const val WORD_MEANINGS = "word_meanings"
    }
}
