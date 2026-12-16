package com.arsdportal.core

import java.util.Locale

/**
 * A percentage the way every screen prints it: one decimal, no space before the sign.
 *
 * One function rather than a format call per screen, because a record that says 73.2% on one
 * screen and 73.21% on another reads as two different numbers. Callers that draw it in a column
 * ask for tabular figures themselves; the digits are the same either way.
 */
fun formatPercent(value: Double): String = String.format(Locale.US, "%.1f%%", value)
