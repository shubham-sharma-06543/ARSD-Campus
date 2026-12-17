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
 */
class CrashScreenActivity : Activity() {

    companion object {
        private const val EXTRA_SUMMARY = "com.arsdportal.crash.SUMMARY"

        /**
         * Opens the crash screen, unless this already is the crash process. Called from the
         * uncaught-exception handler, so it must never throw: a screen that cannot be shown still
         * leaves the crash recorded.
         */
        fun show(context: Context, summary: String?) {
            if (CrashLog.isCrashScreenProcess()) return
            runCatching {
                val intent = Intent(context, CrashScreenActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                    putExtra(EXTRA_SUMMARY, summary)
                }
                context.startActivity(intent)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "ARSD Campus"

        val summary = (intent?.getStringExtra(EXTRA_SUMMARY)?.takeIf { it.isNotBlank() }
            ?: CrashLog.lastCrashSummary(this))?.takeIf { it.isNotBlank() }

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
        if (summary != null) {
            column.addView(line("What was recorded", 17f, bold = true, heading = true))
            column.addView(line(summary, 14f, mono = true))
        }
        column.addView(paragraph(
            "You can open the app again and carry on. If it stops again in the same place, the last few crashes are listed under You, then About ARSD Campus, then Diagnostics."
        ))
        column.addView(action("Open the app again") { reopen() })
        column.addView(action("Close this screen") { finish() })

        val scroll = ScrollView(this)
        scroll.addView(column)
        setContentView(scroll)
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
        mono: Boolean = false,
        heading: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(0xFF1B1B1F.toInt())
        if (bold) setTypeface(typeface, Typeface.BOLD)
        if (mono) typeface = Typeface.MONOSPACE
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
