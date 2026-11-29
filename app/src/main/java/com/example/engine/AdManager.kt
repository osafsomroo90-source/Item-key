package com.example.engine

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

object AdMobConfig {
    val bannerAdUnitId: String get() = BuildConfig.ADMOB_BANNER_AD_UNIT_ID
    val interstitialAdUnitId: String get() = BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID
    val rewardedAdUnitId: String get() = BuildConfig.ADMOB_REWARDED_AD_UNIT_ID
}

/**
 * Pure unit-testable coordinator for level-completion interstitials and rewarded hint guards.
 */
class AdFlowPolicy(
    private val connectivityChecker: ConnectivityChecker
) {
    private var completedLevelShown: Int? = null
    private var interstitialActive = false
    private var rewardedActive = false

    fun onLevelStarted(levelNumber: Int) {
        if (completedLevelShown == levelNumber) {
            completedLevelShown = null
        }
    }

    fun tryBeginInterstitialForCompletedLevel(completedLevel: Int): Boolean {
        if (!connectivityChecker.isOnlineNow()) return false
        if (interstitialActive) return false
        if (completedLevelShown == completedLevel) return false
        interstitialActive = true
        completedLevelShown = completedLevel
        return true
    }

    fun endInterstitial() {
        interstitialActive = false
    }

    fun canStartRewardedHint(hasValidTarget: Boolean): Pair<Boolean, String?> {
        if (!hasValidTarget) {
            return false to "No undiscovered differences left to highlight."
        }
        if (rewardedActive) {
            return false to null
        }
        if (!connectivityChecker.isOnlineNow()) {
            return false to "Internet connection required. Turn on Wi-Fi or mobile data for a free hint."
        }
        rewardedActive = true
        return true to null
    }

    fun endRewardedHint() {
        rewardedActive = false
    }
}

class AdManager(
    context: Context,
    private val networkMonitor: NetworkMonitor
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val policy = AdFlowPolicy(networkMonitor)

    private var sdkInitialized = false
    private var interstitialAd: InterstitialAd? = null
    private var isLoadingInterstitial = false
    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewarded = false
    private var activeInterstitialWaitJob: Job? = null
    private var activeRewardedWaitJob: Job? = null

    init {
        scope.launch {
            networkMonitor.status
                .map { it.isConnected }
                .distinctUntilChanged()
                .collect { connected ->
                    if (connected) {
                        ensureInitialized()
                        preloadInterstitial()
                        preloadRewarded()
                    }
                }
        }
    }

    fun ensureInitialized() {
        if (sdkInitialized) return
        sdkInitialized = true
        runCatching {
            MobileAds.initialize(appContext) {
                if (networkMonitor.isOnlineNow()) {
                    preloadInterstitial()
                    preloadRewarded()
                }
            }
        }.onFailure { err ->
            sdkInitialized = false
            Log.w(TAG, "MobileAds init skipped: ${err.message}")
        }
    }

    fun onLevelStarted(levelNumber: Int) {
        policy.onLevelStarted(levelNumber)
        if (networkMonitor.isOnlineNow()) {
            preloadInterstitial()
            preloadRewarded()
        }
    }

    fun preloadInterstitial() {
        if (!networkMonitor.isOnlineNow()) return
        if (interstitialAd != null || isLoadingInterstitial) return
        ensureInitialized()
        isLoadingInterstitial = true
        runCatching {
            InterstitialAd.load(
                appContext,
                AdMobConfig.interstitialAdUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        isLoadingInterstitial = false
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoadingInterstitial = false
                        interstitialAd = null
                        Log.w(TAG, "Interstitial failed to load: ${error.message}")
                    }
                }
            )
        }.onFailure {
            isLoadingInterstitial = false
        }
    }

    fun preloadRewarded() {
        if (!networkMonitor.isOnlineNow()) return
        if (rewardedAd != null || isLoadingRewarded) return
        ensureInitialized()
        isLoadingRewarded = true
        runCatching {
            RewardedAd.load(
                appContext,
                AdMobConfig.rewardedAdUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        isLoadingRewarded = false
                        rewardedAd = ad
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoadingRewarded = false
                        rewardedAd = null
                        Log.w(TAG, "Rewarded ad failed to load: ${error.message}")
                    }
                }
            )
        }.onFailure {
            isLoadingRewarded = false
        }
    }

    fun showInterstitialAfterLevel(
        activity: Activity?,
        completedLevel: Int,
        onLoadingChanged: (Boolean) -> Unit,
        onProceedToNext: () -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onProceedToNext()
            return
        }
        if (!policy.tryBeginInterstitialForCompletedLevel(completedLevel)) {
            onProceedToNext()
            return
        }

        val proceedOnce = AtomicBoolean(false)
        fun finishFlow() {
            if (proceedOnce.compareAndSet(false, true)) {
                onLoadingChanged(false)
                policy.endInterstitial()
                preloadInterstitial()
                onProceedToNext()
            }
        }

        val cached = interstitialAd
        if (cached != null) {
            interstitialAd = null
            showLoadedInterstitial(activity, cached, ::finishFlow)
            return
        }

        // Load on-demand with a short non-blocking timeout so poor connection never stalls gameplay
        activeInterstitialWaitJob?.cancel()
        activeInterstitialWaitJob = scope.launch {
            onLoadingChanged(true)
            val loaded = withTimeoutOrNull(4500L) {
                loadInterstitialSuspend()
            }
            if (loaded != null && !activity.isFinishing && !activity.isDestroyed && networkMonitor.isOnlineNow()) {
                onLoadingChanged(false)
                interstitialAd = null
                showLoadedInterstitial(activity, loaded, ::finishFlow)
            } else {
                finishFlow()
            }
        }
    }

    private fun showLoadedInterstitial(
        activity: Activity,
        ad: InterstitialAd,
        onDone: () -> Unit
    ) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                onDone()
            }
        }
        runCatching {
            ad.show(activity)
        }.onFailure {
            onDone()
        }
    }

    private suspend fun loadInterstitialSuspend(): InterstitialAd? {
        interstitialAd?.let { return it }
        ensureInitialized()
        val deferred = CompletableDeferred<InterstitialAd?>()
        runCatching {
            InterstitialAd.load(
                appContext,
                AdMobConfig.interstitialAdUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        deferred.complete(ad)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        deferred.complete(null)
                    }
                }
            )
        }.onFailure {
            deferred.complete(null)
        }
        return deferred.await()
    }

    fun requestRewardedHint(
        activity: Activity?,
        hasValidTarget: () -> Boolean,
        onLoadingChanged: (Boolean) -> Unit,
        onRewardEarned: () -> Unit,
        onNoReward: (String?) -> Unit
    ) {
        val (allowed, denyReason) = policy.canStartRewardedHint(hasValidTarget())
        if (!allowed) {
            onNoReward(denyReason)
            return
        }
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            policy.endRewardedHint()
            onNoReward("Unable to open ad right now.")
            return
        }

        val rewardEarned = AtomicBoolean(false)
        val rewardHandled = AtomicBoolean(false)

        fun finishWithoutReward(message: String?) {
            if (rewardHandled.compareAndSet(false, true)) {
                onLoadingChanged(false)
                policy.endRewardedHint()
                preloadRewarded()
                onNoReward(message)
            }
        }

        fun finishWithReward() {
            if (rewardHandled.compareAndSet(false, true)) {
                onLoadingChanged(false)
                policy.endRewardedHint()
                preloadRewarded()
                if (hasValidTarget()) {
                    onRewardEarned()
                } else {
                    onNoReward("No undiscovered differences remain.")
                }
            }
        }

        val cached = rewardedAd
        if (cached != null) {
            rewardedAd = null
            showLoadedRewarded(activity, cached, rewardEarned, ::finishWithReward, ::finishWithoutReward)
            return
        }

        activeRewardedWaitJob?.cancel()
        activeRewardedWaitJob = scope.launch {
            onLoadingChanged(true)
            val loaded = withTimeoutOrNull(8500L) {
                loadRewardedSuspend()
            }
            if (loaded != null && !activity.isFinishing && !activity.isDestroyed && networkMonitor.isOnlineNow()) {
                onLoadingChanged(false)
                rewardedAd = null
                showLoadedRewarded(activity, loaded, rewardEarned, ::finishWithReward, ::finishWithoutReward)
            } else {
                finishWithoutReward("Rewarded ad could not load. Please check your connection and try again.")
            }
        }
    }

    fun cancelPendingRewardedLoad() {
        activeRewardedWaitJob?.cancel()
        activeRewardedWaitJob = null
        policy.endRewardedHint()
    }

    private fun showLoadedRewarded(
        activity: Activity,
        ad: RewardedAd,
        rewardEarned: AtomicBoolean,
        onCompleteWithReward: () -> Unit,
        onClosedWithoutReward: (String?) -> Unit
    ) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                if (rewardEarned.get()) {
                    onCompleteWithReward()
                } else {
                    onClosedWithoutReward("Ad closed early — watch the full ad to get a free hint.")
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${adError.message}")
                onClosedWithoutReward("Failed to display ad. No hint was granted.")
            }
        }

        runCatching {
            ad.show(activity) {
                rewardEarned.set(true)
            }
        }.onFailure {
            onClosedWithoutReward("Unable to play ad. No hint was granted.")
        }
    }

    private suspend fun loadRewardedSuspend(): RewardedAd? {
        rewardedAd?.let { return it }
        ensureInitialized()
        val deferred = CompletableDeferred<RewardedAd?>()
        runCatching {
            RewardedAd.load(
                appContext,
                AdMobConfig.rewardedAdUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        deferred.complete(ad)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        deferred.complete(null)
                    }
                }
            )
        }.onFailure {
            deferred.complete(null)
        }
        return deferred.await()
    }

    fun release() {
        activeInterstitialWaitJob?.cancel()
        activeRewardedWaitJob?.cancel()
        scope.cancel()
    }

    companion object {
        private const val TAG = "SpotoriaAdManager"
    }
}
