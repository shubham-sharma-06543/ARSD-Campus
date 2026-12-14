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
            canvas.drawText(
                listOf(snapshot.profile.name.ifBlank { "Student" }, snapshot.profile.collegeRoll, snapshot.profile.courseCode)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                margin, y, ink
            )
            y += 14f
            val stamp = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(snapshot.fetchedAt))
            canvas.drawText("Synced from the ARSD student portal on $stamp", margin, y, faint)
            y += 26f

            canvas.drawText("Attendance", margin, y, bold)
            y += 18f
            val overallStr = if (snapshot.overallHeld > 0) {
                val bonus = AttendancePlanner.rewardMarks(snapshot.overallPercentExact)
                String.format(
                    Locale.US,
                    "%d of %d lectures (%.1f%%) · attendance marks by the app's slab: %.1f/6",
                    snapshot.overallAttended,
                    snapshot.overallHeld,
                    snapshot.overallPercentExact,
                    bonus
                )
            } else "No lectures recorded yet"
            canvas.drawText(overallStr, margin, y, ink)
            y += 20f

            snapshot.attendance.forEach { p ->
                if (y > pageHeight - margin - 40) newPage()
                val rawLabel = "${p.paperName} (${p.category.label})"
                val label = if (rawLabel.length > 52) rawLabel.take(49) + "..." else rawLabel
                canvas.drawText(label, margin, y, ink)
                val count = if (p.hasClasses) {
                    String.format(Locale.US, "%d/%d (%.1f%%)", p.effectiveAttended, p.effectiveHeld, p.percentExact)
                } else "0/0"
                canvas.drawText(count, pageWidth - margin - 110f, y, ink)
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
                    val name = if (m.paperName.length > 42) m.paperName.take(39) + "..." else m.paperName
                    canvas.drawText(name, margin, y, ink)
                    val ia = "IA " + m.ia.ifBlank { "-" } + if (m.maxIa.isNotBlank()) "/${m.maxIa}" else ""
                    val tu = "TU " + m.tu.ifBlank { "-" } + if (m.maxTu.isNotBlank()) "/${m.maxTu}" else ""
                    canvas.drawText("$ia   $tu", pageWidth - margin - 145f, y, ink)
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
                    val name = if (c.paperName.length > 42) c.paperName.take(39) + "..." else c.paperName
                    canvas.drawText(name, margin, y, ink)
                    val ct = "CT " + c.classTest.ifBlank { "-" } + if (c.maxClassTest.isNotBlank()) "/${c.maxClassTest}" else ""
                    val ass = "Assn " + c.assignment.ifBlank { "-" } + if (c.maxAssignment.isNotBlank()) "/${c.maxAssignment}" else ""
                    canvas.drawText("$ct   $ass", pageWidth - margin - 155f, y, ink)
                    y += 15f
                }
            }

            y += 18f
            if (y > pageHeight - margin - 40) newPage()
            canvas.drawText("Generated locally for personal reference. Not an official college document.", margin, y, faint)

            doc.finishPage(page)
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "arsd-campus-record.pdf")
            FileOutputStream(file).use { doc.writeTo(it) }
            doc.close()
            file
        }
}
