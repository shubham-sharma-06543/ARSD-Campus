package com.arsdportal.ui.profile

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Rule
import androidx.compose.ui.graphics.vector.ImageVector
import com.arsdportal.AppRoute
import com.arsdportal.R
import com.arsdportal.data.LegalContent

/**
 * The pages on the Legal and policies list, in the order it shows them.
 *
 * One entry per page, holding everything that page needs: where it goes, the two lines the list
 * shows, and the words on the page itself. The list is a loop over this enum and the page itself
 * is drawn from the entry, so a page added later appears on the list and opens correctly with no
 * second edit anywhere. That is the whole reason this is an enum and not a list written out in
 * the screen: the screen used to know all four pages by name.
 *
 * A page also marks its route as [AppRoute.LegalPage], which is what gives it the list as its
 * parent in NavGraph, and therefore the right back behaviour: back to the list, then back to You,
 * no bottom bar on either.
 */
enum class LegalPage(
    /** The route this entry is the screen for. */
    val route: AppRoute,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    /** The mark on the row, so the list is read at a glance and not only by its words. */
    val icon: ImageVector,
    /** The page's text, from the one place the app keeps it. */
    val body: String
) {
    PRIVACY(
        route = AppRoute.Privacy,
        titleRes = R.string.you_privacy_title,
        subtitleRes = R.string.you_privacy_subtitle,
        icon = Icons.Filled.PrivacyTip,
        body = LegalContent.privacyPolicy
    ),
    TERMS(
        route = AppRoute.Terms,
        titleRes = R.string.you_terms_title,
        subtitleRes = R.string.you_terms_subtitle,
        icon = Icons.Filled.Rule,
        body = LegalContent.termsOfUse
    ),
    DISCLAIMER(
        route = AppRoute.Disclaimer,
        titleRes = R.string.you_disclaimer_title,
        subtitleRes = R.string.you_disclaimer_subtitle,
        icon = Icons.Filled.Description,
        body = LegalContent.disclaimerAndPurpose
    ),
    PERMISSIONS(
        route = AppRoute.Permissions,
        titleRes = R.string.you_permissions_title,
        subtitleRes = R.string.you_permissions_subtitle,
        icon = Icons.Filled.Lock,
        body = LegalContent.permissionsAndDeletion
    );

    companion object {
        /** The entry for a route, or null if that route is not on the list. */
        fun of(route: AppRoute): LegalPage? = entries.firstOrNull { it.route == route }
    }
}
