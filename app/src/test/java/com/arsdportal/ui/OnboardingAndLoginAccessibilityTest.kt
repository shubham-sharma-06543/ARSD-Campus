package com.arsdportal.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.login.LoginScreen
import com.arsdportal.ui.onboarding.FirstLaunchOnboardingScreen
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.time.Duration

/**
 * Verifies TalkBack custom accessibility actions, headings, pane titles, validation,
 * and state synchronization across Onboarding and Login screens.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class OnboardingAndLoginAccessibilityTest {

    private fun collectNodes(view: android.view.View): List<SemanticsNode> {
        val result = mutableListOf<SemanticsNode>()
        fun walkViews(v: android.view.View) {
            if (v.javaClass.name.contains("AndroidComposeView")) {
                val owner = v.javaClass.getMethod("getSemanticsOwner").invoke(v)
                val root = owner.javaClass.getMethod("getRootSemanticsNode").invoke(owner) as SemanticsNode
                fun walkNode(n: SemanticsNode) {
                    result += n
                    n.children.forEach { walkNode(it) }
                }
                walkNode(root)
            }
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) walkViews(v.getChildAt(i))
            }
        }
        walkViews(view)
        return result
    }

    private fun pump() {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(Duration.ofMillis(300))
        looper.idle()
    }

    @Test
    fun onboardingExposesPaneTitleHeadingsAndCustomTalkBackActions() {
        var skipped = false
        var openedSource = false
        var openedSite = false
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                FirstLaunchOnboardingScreen(
                    onAgreeAndContinue = { skipped = true },
                    onOpenSourceCode = { openedSource = true },
                    onOpenOfficialSite = { openedSite = true },
                    initialPage = 0
                )
            }
        }
        pump()

        val nodes = collectNodes(activity.window.decorView)
        val paneTitles = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) }
        assertTrue(paneTitles.any { it.contains("Welcome to ARSD Campus, page 1 of 3") })

        val headings = nodes.filter { it.config.contains(SemanticsProperties.Heading) }
        assertTrue(headings.isNotEmpty())

        val actionLabels = nodes
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .map { it.label }
        assertTrue(actionLabels.contains("Next page"))
        assertTrue(actionLabels.contains("Skip to sign in"))
        assertTrue(actionLabels.contains("Open source code on GitHub"))
        assertTrue(actionLabels.contains("Visit official ARSD website"))
        assertFalse(actionLabels.contains("Previous page"))

        val skipAction = nodes
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .first { it.label == "Skip to sign in" }
        assertTrue(skipAction.action())
        assertTrue(skipped)

        val sourceAction = nodes
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .first { it.label == "Open source code on GitHub" }
        assertTrue(sourceAction.action())
        assertTrue(openedSource)

        val siteAction = nodes
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .first { it.label == "Visit official ARSD website" }
        assertTrue(siteAction.action())
        assertTrue(openedSite)
    }

    @Test
    fun loginScreenExposesTalkBackCustomActionsAndTriggersCallbacks() {
        var highContrast = false
        var selectedTheme = ThemeMode.SYSTEM
        var offlineReturned = false
        var signInCalled = false

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            ArsdCampusTheme {
                LoginScreen(
                    busy = false,
                    stage = null,
                    error = null,
                    savedRoll = "24/10001",
                    savedName = "AARAV SHARMA",
                    themeMode = selectedTheme,
                    highContrast = highContrast,
                    onSetThemeMode = { selectedTheme = it },
                    onSetHighContrast = { highContrast = it },
                    canReturnToSavedRecord = true,
                    onBackToSavedRecord = { offlineReturned = true },
                    onSignIn = { _, _, _ -> signInCalled = true },
                    onCancel = {}
                )
            }
        }
        pump()

        val nodes = collectNodes(activity.window.decorView)
        val paneTitles = nodes.mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) }
        assertTrue(paneTitles.contains("Sign in to ARSD Campus"))

        val customActionList = nodes
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        val labels = customActionList.map { it.label }

        assertTrue(labels.contains("Sign in to portal"))
        assertTrue(labels.contains("View saved record offline"))
        assertTrue(labels.contains("Generate or reset portal password"))
        assertTrue(labels.contains("Open login help"))
        assertTrue(labels.contains("Turn on high contrast"))
        assertTrue(labels.any { it.startsWith("Switch theme") })
        assertTrue(labels.contains("Show password"))
        assertTrue(labels.contains("Clear roll number"))
        assertTrue(labels.contains("Clear student name"))

        assertTrue(customActionList.first { it.label == "Turn on high contrast" }.action())
        assertTrue(highContrast)

        assertTrue(customActionList.first { it.label.startsWith("Switch theme") }.action())
        assertEquals(ThemeMode.LIGHT, selectedTheme)

        assertTrue(customActionList.first { it.label == "View saved record offline" }.action())
        assertTrue(offlineReturned)

        // Blank password blocks sign in even via custom action
        assertTrue(customActionList.first { it.label == "Sign in to portal" }.action())
        assertFalse(signInCalled)
    }
}
