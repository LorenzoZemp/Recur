package com.lorenzozemp.recur.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean

/** What happened after the person bought a beer. */
enum class TipEvent {
    /** Paid and done. */
    Thanks,
    /** Paid with a slow method, such as cash at a shop; it finishes later. */
    Pending,
}

/**
 * The "buy the developer a beer" tip. A beer unlocks nothing, so it can be
 * bought again and again, and Recur keeps no record of it.
 */
interface TipJar {
    /** Google Play's own price text, or null when a beer can't be bought here. */
    val price: StateFlow<String?>
    val events: Flow<TipEvent>
    /** Opens Google Play's purchase sheet over [activity]. */
    fun buy(activity: Activity)
    /** Called when the app comes back to the front, to finish payments that cleared while it was away. */
    fun refresh()
}

/**
 * The tip jar backed by Google Play billing.
 *
 * Billing talks to the Play Store app on the phone, never to a server of
 * Recur's. When there is no Play Store, or the product hasn't been set up in
 * Play Console yet, [price] simply stays null and Settings hides the row.
 */
class PlayTipJar(context: Context, private val scope: CoroutineScope) : TipJar {
    private val appContext = context.applicationContext

    private val _price = MutableStateFlow<String?>(null)
    override val price: StateFlow<String?> = _price.asStateFlow()

    private val _events = MutableSharedFlow<TipEvent>(extraBufferCapacity = 4)
    override val events: Flow<TipEvent> = _events.asSharedFlow()

    @Volatile
    private var beer: ProductDetails? = null
    // Serialises refreshes from startup and foreground so beer loading and consumption never overlap.
    private val refreshMutex = Mutex()
    private val refreshQueued = AtomicBoolean(false)
    private var hasRefreshed = false
    private var lastRefreshNanos = 0L
    // Tokens already consumed in this process, guarded by refreshMutex to prevent duplicate Thanks.
    private val consumedTokens = mutableSetOf<String>()

    private val client: BillingClient by lazy {
        BillingClient.newBuilder(appContext)
            .setListener { result, purchases -> onPurchasesUpdated(result, purchases) }
            // Needed for payments that finish later, like cash at a shop.
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            // Reconnects to the Play Store by itself if Android stops its service.
            .enableAutoServiceReconnection()
            .build()
    }

    init {
        scope.launch(Dispatchers.IO) {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingResponseCode.OK && beer == null) refresh()
                }

                override fun onBillingServiceDisconnected() = Unit
            })
        }
    }

    override fun buy(activity: Activity) {
        val beer = beer ?: return
        val product = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(beer)
            // Names the beer's base price; Play falls back to it when there is no token.
            .apply { beer.oneTimePurchaseOfferDetails?.offerToken?.let(::setOfferToken) }
            .build()
        client.launchBillingFlow(
            activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(product)).build(),
        )
    }

    override fun refresh() = refresh(minIntervalMs = 500L)

    private fun refresh(minIntervalMs: Long) {
        // Coalesce queued refresh calls before entering the lock.
        if (!refreshQueued.compareAndSet(false, true)) return
        // Don't guard on client.isReady: with auto-reconnection enabled, making a billing call
        // while disconnected is what triggers Play Billing to reconnect.
        scope.launch(Dispatchers.IO) {
            refreshMutex.withLock {
                refreshQueued.set(false)
                val now = System.nanoTime()
                if (hasRefreshed && minIntervalMs > 0L && now - lastRefreshNanos < minIntervalMs * 1_000_000L) {
                    return@withLock
                }
                if (beer == null) loadBeer()
                // Google refunds a purchase that isn't consumed within three days.
                // A payment that cleared while Recur was closed, or one interrupted
                // before it was consumed, is picked up here.
                val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()
                val owned = client.queryPurchasesAsync(params)
                if (owned.billingResult.responseCode == BillingResponseCode.OK) {
                    owned.purchasesList.filter { it.isBeer }.forEach { consumeAndThank(it) }
                    hasRefreshed = true
                    lastRefreshNanos = System.nanoTime()
                }
            }
        }
    }

    private suspend fun loadBeer() {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(BEER_PRODUCT_ID)
            .setProductType(ProductType.INAPP)
            .build()
        val result = client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
        )
        val details = result.productDetailsList?.firstOrNull() ?: return
        beer = details
        _price.value = details.oneTimePurchaseOfferDetails?.formattedPrice
    }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        // A prior purchase whose consume failed blocks buying again until it is consumed.
        if (result.responseCode == BillingResponseCode.ITEM_ALREADY_OWNED) {
            refresh(minIntervalMs = 0L)
            return
        }
        // A cancelled sheet or a failed payment needs no message; Google Play already explained.
        if (result.responseCode != BillingResponseCode.OK) return
        val beerPurchases = purchases.orEmpty().filter { it.isBeer }
        beerPurchases
            .filter { it.purchaseState == Purchase.PurchaseState.PENDING }
            .forEach { _events.tryEmit(TipEvent.Pending) }
        val purchased = beerPurchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
        if (purchased.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                refreshMutex.withLock {
                    purchased.forEach { consumeAndThank(it) }
                }
            }
        }
    }

    /** Consuming completes the purchase and lets the same beer be bought again. Must run under [refreshMutex]. */
    private suspend fun consumeAndThank(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val token = purchase.purchaseToken
        if (token in consumedTokens) return
        val params = ConsumeParams.newBuilder().setPurchaseToken(token).build()
        if (client.consumePurchase(params).billingResult.responseCode == BillingResponseCode.OK) {
            consumedTokens += token
            _events.tryEmit(TipEvent.Thanks)
        }
    }

    private val Purchase.isBeer: Boolean get() = productsList.any { it.productId == BEER_PRODUCT_ID }

    private companion object {
        /** Must match the one-time product created in Play Console. It can never be renamed there. */
        const val BEER_PRODUCT_ID = "tip_beer"
    }
}
