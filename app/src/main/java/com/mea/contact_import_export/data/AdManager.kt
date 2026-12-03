package com.mea.contact_import_export.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.mea.contact_import_export.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class AdManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val premiumManager: PremiumManager
) {
    private val consentInformation = UserMessagingPlatform.getConsentInformation(context)
    private var rewardedAd: RewardedAd? = null
    private var isLoading = false
    private var isInitialized = false

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /** Asks for ad consent where the law requires it, then starts loading ads. */
    fun start(activity: Activity) {
        if (premiumManager.isProUser.value) return
        consentInformation.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form error: ${error.message}")
                    onConsentChanged()
                }
            },
            { error -> Log.w(TAG, "Consent update failed: ${error.message}") }
        )
        // Consent from an earlier session can be used right away.
        onConsentChanged()
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { onConsentChanged() }
    }

    private fun onConsentChanged() {
        _privacyOptionsRequired.value = consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (!consentInformation.canRequestAds()) return
        if (!isInitialized) {
            isInitialized = true
            MobileAds.initialize(context)
        }
        loadRewardedAd()
    }

    private fun loadRewardedAd() {
        if (isLoading || rewardedAd != null || !consentInformation.canRequestAds()) return
        isLoading = true
        RewardedAd.load(
            context,
            BuildConfig.REWARDED_AD_UNIT_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.d(TAG, "Ad failed to load: $adError")
                    isLoading = false
                }

                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    isLoading = false
                }
            }
        )
    }

    /** True when an action should first offer the rewarded ad to the user. */
    fun shouldOfferAd(): Boolean {
        if (premiumManager.isProUser.value) return false
        if (rewardedAd == null) loadRewardedAd()
        return rewardedAd != null
    }

    /**
     * Shows the rewarded ad. [onGranted] runs after the ad closes if the reward was earned,
     * or if the ad could not be shown. Otherwise [onNotEarned] runs.
     */
    fun showRewardedAd(activity: Activity, onGranted: () -> Unit, onNotEarned: () -> Unit) {
        val ad = rewardedAd
        if (premiumManager.isProUser.value || ad == null) {
            onGranted()
            return
        }
        rewardedAd = null
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadRewardedAd()
                if (earned) onGranted() else onNotEarned()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.d(TAG, "Ad failed to show: $adError")
                loadRewardedAd()
                onGranted()
            }
        }
        ad.show(activity) { earned = true }
    }

    private companion object {
        const val TAG = "AdManager"
    }
}
