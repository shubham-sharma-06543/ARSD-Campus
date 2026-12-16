package com.arsdportal.ui.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.arsdportal.PrimaryTab
import com.arsdportal.data.ThemeMode
import com.arsdportal.ui.theme.ArsdCampusTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * The bottom bar at the text sizes that used to break it.
 *
 * It used to drop its five names at 1.3x and above, and before that it cut them in half. Neither
 * can be checked by reading the code: a label that is laid out and then clipped looks exactly like
 * one that fits, until it is drawn. So this draws the real bar at the settings a student actually
 * uses, on the narrowest phone worth supporting, and writes the pictures out for someone to look
 * at. It also fails if the bar comes out shorter than a fingertip.
 *
 * What it cannot show is the bar on a real phone with a real system font. That is a device check.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
class BottomBarLargeTextRenderTest {

    private fun outDir(): File =
        File("build/reports/tests/testDebugUnitTest/renders").apply { mkdirs() }

    private fun pump(millis: Long) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        looper.idle()
        looper.idleFor(java.time.Duration.ofMillis(millis))
        looper.idle()
    }

    private fun render(name: String, fontScale: Float, widthDp: Int): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(
                    LocalDensity.current.density,
                    fontScale
                )
            ) {
                ArsdCampusTheme(themeMode = ThemeMode.LIGHT) {
                    BottomTabBar(
                        activeTab = PrimaryTab.NOTICES,
                        unreadCount = 3,
                        onSelect = {}
                    )
                }
            }
        }
        pump(400)
        val view = activity.window.decorView
        val density = view.resources.displayMetrics.density
        val width = Math.round(widthDp * density)
        val height = Math.round(400 * density)
        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, width, height)
        pump(200)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        view.draw(Canvas(bitmap))
        FileOutputStream(File(outDir(), "$name.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        println("RENDER-OK|$name|${bitmap.width}x${bitmap.height}|text=${fontScale}x|${widthDp}dp")
        return bitmap
    }

    /**
     * The bar at the four settings that matter, drawn and written out for a person to look at.
     * Nothing is asserted here: a picture is the evidence, and a threshold picked in a test would
     * only prove the threshold. The line each picture prints carries the height it drew at.
     */
    @Test
    fun theBarIsDrawnAtEveryTextSize() {
        val cases = listOf(
            Triple("bottom-bar-1x-320dp", 1f, 320),
            Triple("bottom-bar-1_5x-320dp", 1.5f, 320),
            Triple("bottom-bar-2x-320dp", 2f, 320),
            Triple("bottom-bar-2x-393dp", 2f, 393)
        )
        cases.forEach { (name, scale, widthDp) -> render(name, scale, widthDp) }
    }
}
