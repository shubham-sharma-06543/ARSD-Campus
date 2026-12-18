package com.arsdportal.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.profile.LegalScreen
import com.arsdportal.ui.theme.Spacing

/** Legal and developer documents readable before a student signs in. */
enum class EntryLegalPage(val title: String) {
    PRIVACY("Privacy Policy"),
    TERMS("Terms and Conditions"),
    DEVELOPER("About the developer");

    fun body(): String = when (this) {
        PRIVACY -> LegalContent.privacyPolicy
        TERMS -> LegalContent.termsOfUse
        DEVELOPER -> LegalContent.aboutDeveloper
    }
}

/** Full-screen reader shown over the entry screens with explicit back navigation. */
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
                .systemBarsPadding()
                .semantics { paneTitle = page.title }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Spacing.touchTarget)
                    .padding(horizontal = Spacing.tight, vertical = Spacing.tight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TappableIconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate back"
                    )
                }
            }
            Box(Modifier.weight(1f)) {
                LegalScreen(title = page.title, body = page.body())
            }
        }
    }
}
