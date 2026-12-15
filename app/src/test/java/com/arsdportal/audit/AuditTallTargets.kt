package com.arsdportal.audit

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The same audit on a tall window, so a screen's scrolling content is composed and its targets
 * can be measured instead of only the handful that fit on the first screen. The width and the
 * text scale are the phone's; only the height is longer than any phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w320dp-h2400dp-xxhdpi")
class AuditTallTargets : AuditTapTargets()
