package com.clevercorner.relic.ui.settings

import androidx.annotation.StringRes
import com.clevercorner.relic.R

/**
 * The words of the two legal pages, as data.
 *
 * A document is a title and an ordered list of sections; the text itself
 * lives in `legal.xml`. Keeping the structure here and the prose there means
 * adding a clause is one resource pair and one line, and [LegalScreen] never
 * learns the difference between a policy and a set of terms.
 */
internal class LegalSection(@StringRes val heading: Int, @StringRes val body: Int)

internal class LegalDocument(@StringRes val title: Int, val sections: List<LegalSection>)

internal val PrivacyPolicy = LegalDocument(
    title = R.string.about_privacy_policy,
    sections = listOf(
        LegalSection(R.string.privacy_short_title, R.string.privacy_short_body),
        LegalSection(R.string.privacy_who_title, R.string.privacy_who_body),
        LegalSection(R.string.privacy_device_title, R.string.privacy_device_body),
        LegalSection(R.string.privacy_collect_title, R.string.privacy_collect_body),
        LegalSection(R.string.privacy_ads_title, R.string.privacy_ads_body),
        LegalSection(R.string.privacy_google_title, R.string.privacy_google_body),
        LegalSection(R.string.privacy_reminders_title, R.string.privacy_reminders_body),
        LegalSection(R.string.privacy_creations_title, R.string.privacy_creations_body),
        LegalSection(R.string.privacy_permissions_title, R.string.privacy_permissions_body),
        LegalSection(R.string.privacy_never_title, R.string.privacy_never_body),
        LegalSection(R.string.privacy_keep_title, R.string.privacy_keep_body),
        LegalSection(R.string.privacy_rights_title, R.string.privacy_rights_body),
        LegalSection(R.string.privacy_children_title, R.string.privacy_children_body),
        LegalSection(R.string.privacy_security_title, R.string.privacy_security_body),
        LegalSection(R.string.privacy_world_title, R.string.privacy_world_body),
        LegalSection(R.string.privacy_changes_title, R.string.privacy_changes_body),
        LegalSection(R.string.privacy_contact_title, R.string.privacy_contact_body),
    ),
)

internal val TermsOfService = LegalDocument(
    title = R.string.about_terms_of_service,
    sections = listOf(
        LegalSection(R.string.terms_short_title, R.string.terms_short_body),
        LegalSection(R.string.terms_what_title, R.string.terms_what_body),
        LegalSection(R.string.terms_license_title, R.string.terms_license_body),
        LegalSection(R.string.terms_rules_title, R.string.terms_rules_body),
        LegalSection(R.string.terms_coins_title, R.string.terms_coins_body),
        LegalSection(R.string.terms_ads_title, R.string.terms_ads_body),
        LegalSection(R.string.terms_progress_title, R.string.terms_progress_body),
        LegalSection(R.string.terms_art_title, R.string.terms_art_body),
        LegalSection(R.string.terms_third_title, R.string.terms_third_body),
        LegalSection(R.string.terms_notify_title, R.string.terms_notify_body),
        LegalSection(R.string.terms_updates_title, R.string.terms_updates_body),
        LegalSection(R.string.terms_comfort_title, R.string.terms_comfort_body),
        LegalSection(R.string.terms_warranty_title, R.string.terms_warranty_body),
        LegalSection(R.string.terms_liability_title, R.string.terms_liability_body),
        LegalSection(R.string.terms_ending_title, R.string.terms_ending_body),
        LegalSection(R.string.terms_changes_title, R.string.terms_changes_body),
        LegalSection(R.string.terms_law_title, R.string.terms_law_body),
        LegalSection(R.string.terms_contact_title, R.string.terms_contact_body),
    ),
)
