package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arsdportal.BuildConfig
import com.arsdportal.data.AppUpdater
import com.arsdportal.data.LegalContent
import com.arsdportal.ui.components.CleanSurfaceCard

@Composable
private fun MultiParagraphBody(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val parts = remember(text) {
        text.split("\n\n", "\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        parts.forEach { para ->
            Text(
                text = para,
                style = MaterialTheme.typography.bodyMedium,
                color = color
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onOpenWebPortal: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onCheckForUpdates: () -> Unit = {},
    isCheckingUpdate: Boolean = false
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CleanSurfaceCard {
            Text(
                text = "ARSD Campus",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · Independent Student Project",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ARSD Campus is a fast, private Android companion built for students of Atma Ram Sanatan Dharma College (University of Delhi). It brings portal attendance, timetable, internal marks, university date sheets, syllabi, and official college notices together in one simple native experience.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(onClick = onCheckForUpdates, enabled = !isCheckingUpdate) {
                    Text(if (isCheckingUpdate) "Checking..." else "Check for updates")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri(AppUpdater.REPO_URL) } }) {
                    Text("GitHub Repository")
                }
            }
        }

        CleanSurfaceCard {
            Text("About the Developer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ARSD Campus was built by Shubham Sharma, a visually impaired student of Atma Ram Sanatan Dharma College.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.aboutDeveloper, MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://github.com/shubham-sharma-06543") } }) {
                    Text("GitHub")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://www.linkedin.com/in/shubham-sharma-fullstack/") } }) {
                    Text("LinkedIn")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri("https://shubham-sharma-06543.github.io/") } }) {
                    Text("Portfolio")
                }
                OutlinedButton(onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } }) {
                    Text("Email")
                }
            }
        }

        CleanSurfaceCard {
            Text("Why This App Was Created", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.whyCreated)
        }

        CleanSurfaceCard {
            Text("Purpose & Official Disclaimer", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.disclaimerAndPurpose)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onOpenWebPortal("ARSD Official Website", LegalContent.OFFICIAL_WEBSITE, false) }) {
                    Text("Official Website")
                }
                TextButton(onClick = { onOpenWebPortal("ARSD Student Portal", LegalContent.OFFICIAL_PORTAL, true) }) {
                    Text("Official Portal")
                }
            }
        }

        CleanSurfaceCard {
            Text("Notice to College Administration", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.noticeToAdministration)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { runCatching { uriHandler.openUri(LegalContent.DEVELOPER_EMAIL) } }) {
                Text("Contact Developer (shubham.ss06543@gmail.com)")
            }
        }

        CleanSurfaceCard {
            Text("Privacy Policy & Security", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.privacyPolicy)
        }

        CleanSurfaceCard {
            Text("Terms of Use", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            MultiParagraphBody(LegalContent.termsOfUse)
        }
    }
}
