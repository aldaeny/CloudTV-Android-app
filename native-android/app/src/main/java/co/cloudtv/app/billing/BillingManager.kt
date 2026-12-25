package co.cloudtv.app.billing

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
import com.android.billingclient.api.BillingClient.ProductType
import co.cloudtv.app.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Play Billing for CLOUDTV Plus (annual subscription). When Play products cannot be loaded
 * (no Play Store, no network, product not configured yet) the UI offers a local 7-day trial
 * fallback handled through settings.
 */
class BillingManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _plus = MutableStateFlow(prefs.getBoolean(KEY_PURCHASED, false))
    val plus: StateFlow<Boolean> = _plus.asStateFlow()

    private val _productPrice = MutableStateFlow<String?>(null)
    val productPrice: StateFlow<String?> = _productPrice.asStateFlow()

    private val _productsUnavailable = MutableStateFlow(false)
    val productsUnavailable: StateFlow<Boolean> = _productsUnavailable.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var productDetails: ProductDetails? = null
    private var connected = false

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handlePurchases(purchases)
            _statusMessage.value = null
        } else if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            _statusMessage.value = "Purchase cancelled."
        } else if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _statusMessage.value = "Purchase could not be completed (${result.responseCode})."
        }
    }

    private val client: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesListener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    init {
        startConnection()
    }

    fun refresh() {
        if (client.isReady) {
            queryProducts()
            queryPurchases()
        } else {
            startConnection()
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    private fun startConnection() {
        if (client.isReady) {
            connected = true
            queryProducts()
            queryPurchases()
            return
        }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    connected = true
                    queryProducts()
                    queryPurchases()
                } else {
                    connected = false
                    _productsUnavailable.value = true
                    _statusMessage.value = "Play Billing is unavailable on this device."
                }
            }

            override fun onBillingServiceDisconnected() {
                connected = false
            }
        })
    }

    private fun queryProducts() {
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(BuildConfig.PLUS_PRODUCT_ID)
            .setProductType(ProductType.SUBS)
            .build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
        client.queryProductDetailsAsync(params) { result, productDetailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK && productDetailsList.isNotEmpty()) {
                val details = productDetailsList.first()
                productDetails = details
                val offer = details.subscriptionOfferDetails?.firstOrNull()
                _productPrice.value = offer?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice?.takeIf { it.isNotBlank() }
                _productsUnavailable.value = false
            } else {
                productDetails = null
                _productsUnavailable.value = true
            }
        }
    }

    private fun queryPurchases() {
        val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                handlePurchases(purchases)
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var ownsPlus = false
        for (purchase in purchases) {
            if (!purchase.products.contains(BuildConfig.PLUS_PRODUCT_ID)) continue
            if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                ownsPlus = true
                if (!purchase.isAcknowledged) {
                    val ack = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
                    client.acknowledgePurchase(ack) { }
                }
            }
        }
        _plus.value = ownsPlus
        prefs.edit().putBoolean(KEY_PURCHASED, ownsPlus).apply()
    }

    /** Returns true when the Play Billing purchase sheet was opened. */
    fun purchase(activity: Activity): Boolean {
        val details = productDetails ?: run {
            _productsUnavailable.value = true
            return false
        }
        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken ?: return false
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .build()
        val result = client.launchBillingFlow(activity, flowParams)
        return result.responseCode == BillingClient.BillingResponseCode.OK
    }

    /** Re-checks existing Play subscriptions (used by Restore purchases). */
    fun restore() {
        if (!client.isReady) startConnection() else queryPurchases()
    }

    companion object {
        private const val PREFS = "cloudtv_billing"
        private const val KEY_PURCHASED = "plus_purchased"
    }
}
