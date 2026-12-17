package com.arsdportal.ui.crash

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.arsdportal.BuildConfig
import com.arsdportal.MainActivity
import com.arsdportal.data.CrashLog

/**
 * The screen a student gets instead of the app vanishing when something it could not handle goes
 * wrong. It says what happened in plain words, keeps the promise that nothing left the phone, and
 * gives two ways out: open the app again, or close this screen.
 *
 * It runs in its own process (`:crash` in the manifest), so the process that is closing cannot take
 * the screen down with it. It is built from plain Android views on purpose: a failure must not be
 * able to happen again while the failure is being reported, so there is no Compose, no app state
 * and no reading of the student's record here.
 *
 * Nothing is written by this screen. The record it shows is the one [CrashLog] already keeps, and
 * signing out still deletes it with the rest of the diagnostics.
 *
 * What a student reads here is never the technical line. That line carries an exception class, its
 * message, and sometimes a page address with a roll number in it, so the screen shows only when it
 * happened and which version, and says where the details are kept if anyone needs to read them.
 * The full line stays in the file, where it already goes, and nothing leaves the phone.
 */
class CrashScreenActivity : Activity() {

    companion object {
        /**
         * Opens the crash screen, unless this already is the crash process. Called from the
         * uncaught-exception handler, so it must never throw: a screen that cannot be shown still
         * leaves the crash recorded.
         *
         * It is given nothing about the failure on purpose. The line the handler has is the
         * technical one, and that never goes on a screen; the screen reads the time and the version
         * from the record itself.
         */
        fun show(context: Context) {
            if (CrashLog.isCrashScreenProcess()) return
            runCatching {
                val intent = Intent(context, CrashScreenActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                }
                context.startActivity(intent)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // This screen exists because something went wrong, and a screen that cannot be built is
        // the same failure again with nothing to show for it. So the build is guarded, and a build
        // that fails falls back to a plain page that still offers a way out.
        runCatching { buildScreen() }.onFailure { showFallback() }
    }

    private fun buildScreen() {
        title = "ARSD Campus"

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pixels(24f), pixels(40f), pixels(24f), pixels(32f))
            setBackgroundColor(0xFFFDFBFF.toInt())
        }

        column.addView(line("The app stopped", 22f, bold = true, heading = true))
        column.addView(paragraph(
            "Something in ARSD Campus could not be handled, so this screen opened instead of the app closing on you."
        ))
        column.addView(paragraph(
            "Nothing was sent anywhere. The app has no crash reporting service, and the record of what went wrong stays on this phone until you sign out or clear the app's data."
        ))
        // When, and which version. Not what: the technical line stays in the file.
        val whenText = runCatching { CrashLog.lastCrashWhen(this) }.getOrNull()
        if (whenText != null) {
            column.addView(paragraph("$whenText, version ${BuildConfig.VERSION_NAME}"))
        }
        column.addView(paragraph(
            "The technical details are saved on this phone, under You, then About ARSD Campus, then Diagnostics, if you or anyone needs to read them."
        ))
        column.addView(paragraph("You can open the app again and carry on."))
        column.addView(action("Open the app again") { reopen() })
        column.addView(action("Close this screen") { finish() })

        val scroll = ScrollView(this)
        scroll.addView(column)
        setContentView(scroll)
    }

    /**
     * The smallest screen that still works, for when building the real one failed.
     *
     * It is deliberately plain: a title, one line, and the way out. If even this cannot be drawn,
     * the screen closes rather than leaving the student on a blank window.
     */
    private fun showFallback() {
        runCatching {
            title = "ARSD Campus"
            val column = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pixels(24f), pixels(40f), pixels(24f), pixels(32f))
                setBackgroundColor(0xFFFDFBFF.toInt())
            }
            column.addView(line("The app stopped", 22f, bold = true, heading = true))
            column.addView(paragraph("ARSD Campus closed unexpectedly. Nothing was sent anywhere."))
            column.addView(action("Close this screen") { finish() })
            setContentView(column)
        }.onFailure { runCatching { finish() } }
    }

    private fun reopen() {
        runCatching {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
            )
        }
        finish()
    }

    private fun line(
        value: String,
        sizeSp: Float,
        bold: Boolean = false,
        heading: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(0xFF1B1B1F.toInt())
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, pixels(6f), 0, pixels(6f))
        if (heading && Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }

    private fun paragraph(value: String): TextView = line(value, 16f)

    private fun action(label: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        minHeight = pixels(48f)
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun pixels(value: Float): Int = (value * resources.displayMetrics.density).toInt()
}
