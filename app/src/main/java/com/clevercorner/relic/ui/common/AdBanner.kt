package com.clevercorner.relic.ui.common

import com.clevercorner.relic.log.AppLog
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * The one ad slot for the whole app -- a real AdMob banner, not a reserved
 * rectangle.
 *
 * Section 9: banner ads only, reserved layout space, never blocking a saved
 * reveal. [RelicNavHost] still owns both of those rules -- this composable
 * only renders whatever the SDK gives it into the exact 320x50dp box the
 * old placeholder reserved, so wiring in the real ad unit changed nothing
 * about where or when an ad can appear.
 *
 * **Everything below is a dummy by request, not an oversight:**
 * - [TEST_AD_UNIT_ID] is Google's own published test banner unit.
 * - The manifest's `com.google.android.gms.ads.APPLICATION_ID` meta-data is
 *   Google's own published sample App ID, not Relic's.
 *
 * Both are documented at https://developers.google.com/admob/android/test-ads
 * and are safe to ship as-is: they always serve a clearly-labelled test
 * creative, never a real impression, and never real revenue. Going live
 * means creating a real AdMob app + ad unit and swapping both this constant
 * and the manifest value -- nothing else about this composable changes.
 *
 * No manual sync was run to pull the new `play-services-ads` dependency in;
 * that happens the next time this project opens in Android Studio.
 */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 320.dp)
            .height(50.dp),
        factory = { context ->
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = TEST_AD_UNIT_ID
                adListener = object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        AppLog.w(TAG) { "Banner failed to load: code=${error.code} ${error.message}" }
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        },
        onRelease = { adView -> adView.destroy() },
    )
}

/**
 * Google's published test banner unit. See the class doc for why this is safe to ship.
 *
 * TODO(RELEASE-KEYS): replace with Relic's real banner ad unit id, together
 * with the AdMob App ID in AndroidManifest.xml.
 */
private const val TAG = "AdBanner"

private const val TEST_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
