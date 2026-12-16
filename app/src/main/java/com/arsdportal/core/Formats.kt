package com.arsdportal.core

import java.util.Locale

/**
 * A percentage the way every screen prints it: one decimal, no space before the sign.
 *
 * One function rather than a format call per screen, because a record that says 73.2% on one
 * screen and 73.21% on another reads as two different numbers. Callers that draw it in a column
 * ask for tabular figures themselves; the digits are the same either way.
 */
fun formatPercent(value: Double): String = formatOneDecimal(value) + "%"

/**
 * A plain number with one decimal, for the values that are not percentages: attendance marks are
 * 1.2, 2.4, 3.6 and so on, and they are printed the same way everywhere for the same reason.
 */
fun formatOneDecimal(value: Double): String = String.format(Locale.US, "%.1f", value)

/**
 * Two decimals, for the one figure the university states to the hundredth: the two-thirds
 * minimum to sit the exam is 66.67%, and printing it as 66.7 would be a different number.
 */
fun formatTwoDecimals(value: Double): String = String.format(Locale.US, "%.2f", value)
