package com.arsdportal.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Exports an offline attendance & marks summary PDF strictly on Dispatchers.IO. */
object PdfExporter {

    suspend fun writeAttendanceAndMarks(context: Context, snapshot: Snapshot): File =
        withContext(Dispatchers.IO) {
            val doc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            val margin = 40f
            val ink = Paint().apply { color = Color.BLACK; textSize = 11.5f; isAntiAlias = true }
            val bold = Paint().apply { color = Color.BLACK; textSize = 14.5f; isFakeBoldText = true; isAntiAlias = true }
            val faint = Paint().apply { color = Color.DKGRAY; textSize = 10f; isAntiAlias = true }

            fun fitText(text: String, paint: Paint, maxWidth: Float): String {
                if (paint.measureText(text) <= maxWidth) return text
                val ellipsis = "..."
                var end = text.length
                while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
                    end--
                }
                return if (end <= 0) ellipsis else text.substring(0, end) + ellipsis
            }

            try {
                var pageNum = 1
                var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                var canvas: Canvas = page.canvas
                var y = margin + 10f

                fun newPage() {
                    doc.finishPage(page)
                    pageNum++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = margin + 10f
                }

                canvas.drawText("ARSD Campus — Academic Summary", margin, y, bold)
                y += 18f
                val courseLabel = snapshot.profile.courseName.ifBlank { snapshot.profile.courseCode }
                canvas.drawText(
                    fitText(
                        listOf(snapshot.profile.name.ifBlank { "Student" }, snapshot.profile.collegeRoll, courseLabel)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        ink,
                        pageWidth - 2 * margin
                    ),
                    margin, y, ink
                )
                y += 14f
                val stamp = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(snapshot.fetchedAt))
                canvas.drawText("Synced from the ARSD student portal on $stamp", margin, y, faint)
                if (snapshot.iaConfirmStatus.isNotBlank()) {
                    y += 13f
                    canvas.drawText(fitText("IA Portal Status: ${snapshot.iaConfirmStatus}", faint, pageWidth - 2 * margin), margin, y, faint)
                }
                if (snapshot.partialWarnings.isNotEmpty()) {
                    y += 13f
                    canvas.drawText(
                        fitText("Partial sync notes: ${snapshot.partialWarnings.joinToString("; ")}", faint, pageWidth - 2 * margin),
                        margin, y, faint
                    )
                }
                y += 26f

                canvas.drawText("Attendance", margin, y, bold)
                y += 18f
                // One line per paper type, with the college's own figure for that type, then the
                // app's own sum under its own name so the two can never be read as one number.
                val board = AttendanceSummary.board(snapshot)
                if (!board.hasAnyClasses) {
                    canvas.drawText("No classes recorded yet", margin, y, ink)
                    y += 20f
                } else {
                    canvas.drawText(fitText("Attendance, ${board.caption.lowercase(Locale.US)}", ink, pageWidth - 2 * margin), margin, y, ink)
                    y += 18f
                    board.lines.forEach { line ->
                        val attribution = if (line.fromCollege) "the college's own figure" else "the app's own sum"
                        val lineText = "${line.label}: ${line.percentText} ($attribution)"
                        canvas.drawText(fitText(lineText, ink, pageWidth - 2 * margin), margin, y, ink)
                        y += 15f
                    }
                    board.emptyLines.forEach { line ->
                        canvas.drawText(fitText("${line.label}: nothing recorded yet", faint, pageWidth - 2 * margin), margin, y, faint)
                        y += 15f
                    }
                    if (board.secondaryText.isNotBlank()) {
                        canvas.drawText(fitText(board.secondaryText, faint, pageWidth - 2 * margin), margin, y, faint)
                        y += 15f
                    }
                    if (board.note.isNotBlank()) {
                        canvas.drawText(fitText(board.note, faint, pageWidth - 2 * margin), margin, y, faint)
                        y += 15f
                    }
                    y += 5f
                }

                snapshot.attendance.forEach { p ->
                    if (y > pageHeight - margin - 40) newPage()
                    val count = if (p.hasClasses) {
                        String.format(Locale.US, "%d/%d (%.2f%%)", p.effectiveAttended, p.effectiveHeld, p.percentExact)
                    } else "0/0"
                    val rightColX = pageWidth - margin - 110f
                    val label = fitText("${p.paperName} (${p.category.label})", ink, rightColX - margin - 10f)
                    canvas.drawText(label, margin, y, ink)
                    canvas.drawText(count, rightColX, y, ink)
                    y += 15f
                }

                y += 16f
                if (y > pageHeight - margin - 60) newPage()
                canvas.drawText("Marks (IA / Tutorial)", margin, y, bold)
                y += 18f
                if (snapshot.marks.isEmpty()) {
                    canvas.drawText("No IA/TU marks published yet.", margin, y, faint)
                    y += 15f
                } else {
                    snapshot.marks.forEach { m ->
                        if (y > pageHeight - margin - 30) newPage()
                        val rightColX = pageWidth - margin - 145f
                        val name = fitText(m.paperName, ink, rightColX - margin - 10f)
                        canvas.drawText(name, margin, y, ink)
                        val ia = "IA " + m.ia.ifBlank { "-" } + if (m.maxIa.isNotBlank()) "/${m.maxIa}" else ""
                        val tu = "TU " + m.tu.ifBlank { "-" } + if (m.maxTu.isNotBlank()) "/${m.maxTu}" else ""
                        canvas.drawText("$ia   $tu", rightColX, y, ink)
                        y += 15f
                    }
                }

                if (snapshot.classTest.isNotEmpty()) {
                    y += 16f
                    if (y > pageHeight - margin - 60) newPage()
                    canvas.drawText("Class Tests & Assignments", margin, y, bold)
                    y += 18f
                    snapshot.classTest.forEach { c ->
                        if (y > pageHeight - margin - 30) newPage()
                        val rightColX = pageWidth - margin - 155f
                        val name = fitText(c.paperName, ink, rightColX - margin - 10f)
                        canvas.drawText(name, margin, y, ink)
                        val ct = "CT " + c.classTest.ifBlank { "-" } + if (c.maxClassTest.isNotBlank()) "/${c.maxClassTest}" else ""
                        val ass = "Assn " + c.assignment.ifBlank { "-" } + if (c.maxAssignment.isNotBlank()) "/${c.maxAssignment}" else ""
                        canvas.drawText("$ct   $ass", rightColX, y, ink)
                        y += 15f
                    }
                }

                y += 18f
                if (y > pageHeight - margin - 40) newPage()
                canvas.drawText("Generated locally for personal reference. Not an official college document.", margin, y, faint)

                doc.finishPage(page)
                val dir = ExportCache.dir(context)
                val file = File(dir, "arsd-campus-record.pdf")
                FileOutputStream(file).use { doc.writeTo(it) }
                file
            } finally {
                doc.close()
            }
        }
}
