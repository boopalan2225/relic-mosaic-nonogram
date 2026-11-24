package com.clevercorner.relic.consent

import android.app.Activity
import android.content.Context
import com.clevercorner.relic.log.AppLog
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Asks the player's permission before anything is collected about them.
 *
 * ## Why an app with one banner needs this
 *
 * Google's own rules, not an abundance of caution. Serving a personalised
 * ad to someone in the EEA or the UK without a TCF consent record breaches
 * both AdMob policy and the GDPR, and Play's Data Safety declaration has to
 * match what the app actually does. Analytics is in the same boat: Firebase
 * collection used to switch itself on the moment a real `google-services.json`
 * existed, which is a decision the player was never party to.
 *
 * ## The shape of it
 *
 * Google's User Messaging Platform (UMP) decides whether a form is needed
 * at all -- it knows the player's region and what they have already said --
 * and shows Google's own form when one is. Outside the EEA and the UK,
 * nothing appears and [canRequestAds] is true from the first moment.
 *
 * The form itself is configured in the AdMob console, so no credential and
 * no copy lives in this repository.
 *
 * ## Failing open, deliberately
 *
 * Every error path here leaves [canRequestAds] as UMP last reported it and
 * logs. The consent SDK needs the network, and a player on a train must not
 * get a blocked game because a form could not be fetched. The SDK itself is
 * the thing that remembers consent across launches, so a failed update
 * simply means "carry on with whatever was decided last time".
 *
 * A side effect worth knowing: on a device with no network at all -- an
 * emulator, typically -- the update fails, ads are requested with whatever
 * status is cached, and the test creatives keep working exactly as before.
 */
class ConsentManager(context: Context) {

    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context.applicationContext)

    private val _canRequestAds = MutableStateFlow(consentInformation.canRequestAds())

    /**
     * Whether an ad request is allowed right now.
     *
     * Observable rather than a snapshot: it flips from false to true the
     * moment a player finishes the form, and the banner should appear then
     * rather than on the next cold start.
     */
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)

    /**
     * Whether to show a "Privacy choices" row in Settings.
     *
     * Required by AdMob policy wherever a form was shown: consent has to be
     * withdrawable as easily as it was given.
     */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /**
     * Refreshes what UMP knows and shows the form if one is due.
     *
     * Called once per cold start from the Activity, because UMP needs a
     * window to put a form on.
     */
    fun gather(activity: Activity, onResolved: (Boolean) -> Unit = {}) {
        val params = ConsentRequestParameters.Builder()
            // Not a children's app, and claiming otherwise would mean
            // telling Google a legal thing that is not true.
            .setTagForUnderAgeOfConsent(false)
            .build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                // A form is shown only where one is required; elsewhere this
                // returns immediately and nothing is displayed.
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        AppLog.w(TAG) { "Consent form: ${formError.errorCode} ${formError.message}" }
                    }
                    publish()
                    onResolved(_canRequestAds.value)
                }
            },
            { requestError ->
                // Keep whatever was decided last time. See the class doc.
                AppLog.w(TAG) { "Consent update: ${requestError.errorCode} ${requestError.message}" }
                publish()
                onResolved(_canRequestAds.value)
            },
        )
    }

    /** The Settings row: reopens the form so a player can change their mind. */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) AppLog.w(TAG) { "Privacy options: ${error.errorCode} ${error.message}" }
            publish()
        }
    }

    private fun publish() {
        _canRequestAds.value = consentInformation.canRequestAds()
        _privacyOptionsRequired.value =
            consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private companion object {
        const val TAG = "Consent"
    }
}
