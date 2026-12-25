package com.maximasoft.kadrokur.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.*
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.maximasoft.kadrokur.BuildConfig
import com.maximasoft.kadrokur.Prefs
import com.maximasoft.kadrokur.kit.RemoveAds
import kotlinx.coroutines.flow.MutableStateFlow

/** AdMob: no ad is requested before the consent form allows it, and none is shown while editing a line-up. */
object Ads {
    private const val TAG = "Ads"
    val ready = MutableStateFlow(false)
    val rewardReady = MutableStateFlow(false)
    private var started = false
    private var inter: InterstitialAd? = null
    private var reward: RewardedAd? = null

    init {
        RemoveAds.addListener { owned ->
            if (owned) { inter = null; reward = null; ready.value = false; rewardReady.value = false }
        }
    }

    fun start(a: Activity) {
        if (RemoveAds.owned()) return // buyers are not asked about ad consent
        val info = UserMessagingPlatform.getConsentInformation(a)
        info.requestConsentInfoUpdate(a, ConsentRequestParameters.Builder().build(), {
            if (a.isFinishing || a.isDestroyed) return@requestConsentInfoUpdate
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(a) { if (info.canRequestAds()) initSdk(a) }
        }, { if (info.canRequestAds()) initSdk(a) })
        if (info.canRequestAds()) initSdk(a)
    }

    private fun initSdk(a: Activity) {
        if (started || RemoveAds.owned()) return
        started = true
        val app = a.applicationContext
        Thread { MobileAds.initialize(app) { a.runOnUiThread { if (RemoveAds.owned()) return@runOnUiThread; ready.value = true; loadInter(app); loadReward(app) } } }.start()
    }

    fun privacyOptionsRequired(c: Context) = UserMessagingPlatform.getConsentInformation(c).privacyOptionsRequirementStatus ==
        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    fun showPrivacyOptions(a: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(a) { e -> if (e != null) Log.w(TAG, e.message) }

    private fun loadInter(c: Context) = InterstitialAd.load(c, BuildConfig.AD_INTERSTITIAL, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
        override fun onAdLoaded(ad: InterstitialAd) { inter = ad }
        override fun onAdFailedToLoad(e: LoadAdError) { inter = null }
    })

    private fun loadReward(c: Context) = RewardedAd.load(c, BuildConfig.AD_REWARDED, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
        override fun onAdLoaded(ad: RewardedAd) { reward = ad; rewardReady.value = true }
        override fun onAdFailedToLoad(e: LoadAdError) { reward = null; rewardReady.value = false }
    })

    /** After a result was saved; three a day at most. */
    fun maybeInterstitial(a: Activity) {
        if (RemoveAds.owned()) return
        val ad = inter
        if (ad == null) { if (started && ready.value) loadInter(a.applicationContext); return }
        if (!Prefs.takeDaily("inter", 3)) return
        inter = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadInter(a.applicationContext) }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { loadInter(a.applicationContext) }
        }
        ad.show(a)
    }

    /** Calls [onReward] when the video was watched. Without an available ad the extra is simply free. */
    fun rewarded(a: Activity, onReward: () -> Unit) {
        if (RemoveAds.owned()) { onReward(); return }
        val ad = reward
        if (ad == null) { if (started && ready.value) loadReward(a.applicationContext); onReward(); return }
        reward = null; rewardReady.value = false
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadReward(a.applicationContext); if (earned) onReward() }
            override fun onAdFailedToShowFullScreenContent(e: AdError) { loadReward(a.applicationContext); onReward() }
        }
        ad.show(a) { earned = true }
    }
}

/** True once the one-time purchase is owned; recomposes when that changes. */
@Composable
fun adsRemoved(): Boolean {
    var owned by remember { mutableStateOf(RemoveAds.owned()) }
    DisposableEffect(Unit) {
        val l = RemoveAds.Changed { owned = it }
        owned = RemoveAds.owned()
        RemoveAds.addListener(l)
        onDispose { RemoveAds.removeListener(l) }
    }
    return owned
}

@Composable
fun Banner(modifier: Modifier = Modifier) {
    val ok by Ads.ready.collectAsState()
    if (!ok || adsRemoved()) return
    val context = LocalContext.current
    val width = LocalConfiguration.current.screenWidthDp
    val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width) }
    val view = remember(width) { AdView(context).apply { setAdSize(size); adUnitId = BuildConfig.AD_BANNER; loadAd(AdRequest.Builder().build()) } }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(view, owner) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) view.pause() else if (e == Lifecycle.Event.ON_RESUME) view.resume()
        }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o); view.destroy() }
    }
    key(view) { AndroidView({ view }, modifier.fillMaxWidth().height(size.height.dp)) }
}
