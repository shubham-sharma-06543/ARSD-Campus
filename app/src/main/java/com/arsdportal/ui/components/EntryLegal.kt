package com.arsdportal.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.arsdportal.R
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.profile.LegalScreen
import com.arsdportal.ui.theme.Spacing

/**
 * The legal pages a student can read before signing in.
 *
 * The Privacy Policy, the Terms and the note about the developer live under About once a student is
 * signed in, and a signed-out student cannot reach About at all. The welcome and sign-in screens
 * therefore open the same pages here, so the words on offer before signing in are the words the app
 * ships, not a shortened copy written for the sign-in screen.
 */
enum class EntryLegalPage(val title: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms and Conditions"),
    DEVELOPER("About the developer");

    /** The page's text, from the one place the app keeps it. */
    fun body(): String = when (this) {
        PRIVACY -> LegalContent.privacyPolicy
        TERMS -> LegalContent.termsOfUse
        DEVELOPER -> LegalContent.aboutDeveloper
    }
}

/**
 * One legal page, full screen, with a way back and nothing else.
 *
 * It is drawn over the entry flow rather than pushed as a route, because the entry flow is not
 * inside the app's navigation: there is no back stack to push onto before a student is signed in.
 */
@Composable
fun EntryLegalReader(page: EntryLegalPage, onClose: () -> Unit) {
    BackHandler(enabled = true, onBack = onClose)
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .semantics { paneTitle = page.title }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.touchTarget)
                    .padding(horizontal = Spacing.tight, vertical = Spacing.tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The page's own heading says what this is, so the bar carries only the way back:
                // a title here as well would be read out twice.
                TappableIconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.legal_back)
                    )
                }
            }
            Box(Modifier.weight(1f)) {
                LegalScreen(title = page.title, body = page.body())
            }
        }
    }
}
