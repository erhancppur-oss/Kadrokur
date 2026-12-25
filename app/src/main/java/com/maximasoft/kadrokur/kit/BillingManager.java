package com.maximasoft.kadrokur.kit;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClient.BillingResponseCode;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;

import java.util.Collections;
import java.util.List;

/**
 * The single one-time product "remove_ads". Ownership is cached so that a buyer never sees ads offline,
 * and is refreshed from Google Play on every start (which also covers reinstalls and refunds).
 */
public final class BillingManager implements PurchasesUpdatedListener {
    public static final String REMOVE_ADS = "remove_ads";

    /** state: "owned", "revoked", "pending", "cancelled", "error", "none" (restore found nothing) or "price" */
    public interface Listener { void onBilling(String state); }

    private final SharedPreferences prefs;
    private final BillingClient client;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile ProductDetails details;
    private volatile String price = "";
    private volatile boolean owned;

    public static boolean ownedCached(Context c) { return prefs(c).getBoolean("no_ads", false); }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("purchases", Context.MODE_PRIVATE); }

    public BillingManager(Context c, Listener l) {
        listener = l;
        prefs = prefs(c);
        owned = prefs.getBoolean("no_ads", false);
        client = BillingClient.newBuilder(c.getApplicationContext())
                .setListener(this)
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .enableAutoServiceReconnection()
                .build();
    }

    public boolean isOwned() { return owned; }
    public String price() { return price; }

    public void start() { connect(null); }

    private void connect(@Nullable Runnable then) {
        if (client.isReady()) { if (then != null) then.run(); return; }
        client.startConnection(new BillingClientStateListener() {
            @Override public void onBillingSetupFinished(@NonNull BillingResult r) {
                if (r.getResponseCode() == BillingResponseCode.OK) {
                    queryProduct(null);
                    refresh(false);
                    if (then != null) then.run();
                } else if (then != null) emit("error");
            }
            @Override public void onBillingServiceDisconnected() { }
        });
    }

    private void queryProduct(@Nullable Runnable then) {
        QueryProductDetailsParams.Product p = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(REMOVE_ADS).setProductType(BillingClient.ProductType.INAPP).build();
        client.queryProductDetailsAsync(
                QueryProductDetailsParams.newBuilder().setProductList(Collections.singletonList(p)).build(),
                (r, res) -> {
                    if (r.getResponseCode() == BillingResponseCode.OK && !res.getProductDetailsList().isEmpty()) {
                        ProductDetails d = res.getProductDetailsList().get(0);
                        ProductDetails.OneTimePurchaseOfferDetails o = d.getOneTimePurchaseOfferDetails();
                        details = d;
                        if (o != null) price = o.getFormattedPrice();
                        emit("price");
                    }
                    if (then != null) main.post(then);
                });
    }

    /** Re-reads what the Google account owns. With {@code report}, tells the player when there is nothing to restore. */
    private void refresh(boolean report) {
        client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
                (r, list) -> {
                    if (r.getResponseCode() != BillingResponseCode.OK) { if (report) emit("error"); return; }
                    if (handle(list)) return;
                    if (owned) { setOwned(false); emit("revoked"); }
                    else if (report) emit("none");
                });
    }

    public void restore() { connect(() -> refresh(true)); }

    public void buy(Activity a) {
        if (owned) { emit("owned"); return; }
        connect(() -> {
            if (details != null) launch(a);
            else queryProduct(() -> { if (details != null) launch(a); else emit("error"); });
        });
    }

    private void launch(Activity a) {
        main.post(() -> {
            if (a.isFinishing()) return;
            BillingFlowParams.ProductDetailsParams p = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build();
            BillingResult r = client.launchBillingFlow(a, BillingFlowParams.newBuilder().setProductDetailsParamsList(Collections.singletonList(p)).build());
            if (r.getResponseCode() == BillingResponseCode.ITEM_ALREADY_OWNED) refresh(false);
            else if (r.getResponseCode() != BillingResponseCode.OK) emit("error");
        });
    }

    @Override
    public void onPurchasesUpdated(@NonNull BillingResult r, @Nullable List<Purchase> list) {
        int code = r.getResponseCode();
        if (code == BillingResponseCode.OK && list != null) handle(list);
        else if (code == BillingResponseCode.ITEM_ALREADY_OWNED) refresh(false);
        else if (code == BillingResponseCode.USER_CANCELED) emit("cancelled");
        else emit("error");
    }

    /** @return true when the product is in the list as bought or as a pending (e.g. cash) payment */
    private boolean handle(List<Purchase> list) {
        for (Purchase p : list) {
            if (!p.getProducts().contains(REMOVE_ADS)) continue;
            if (p.getPurchaseState() == Purchase.PurchaseState.PENDING) { if (!owned) { emit("pending"); return true; } continue; }
            if (p.getPurchaseState() != Purchase.PurchaseState.PURCHASED) continue;
            // Google refunds purchases that are not acknowledged within three days; retried on every start
            if (!p.isAcknowledged())
                client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.getPurchaseToken()).build(), res -> { });
            setOwned(true);
            emit("owned");
            return true;
        }
        return false;
    }

    private void setOwned(boolean on) {
        owned = on;
        prefs.edit().putBoolean("no_ads", on).apply();
    }

    private void emit(String state) { main.post(() -> listener.onBilling(state)); }

    public void close() { client.endConnection(); }
}
