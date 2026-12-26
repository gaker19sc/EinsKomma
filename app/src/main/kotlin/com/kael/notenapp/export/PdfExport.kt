package com.kael.notenapp.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.kael.notenapp.grade.GradeCalc
import com.kael.notenapp.model.AppData
import com.kael.notenapp.model.HalfYear
import com.kael.notenapp.model.Scale
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds a one-page A4 overview: per-subject H1/H2/Ende values + overall averages. */
object PdfExport {

    fun buildBytes(context: Context, data: AppData): ByteArray {
        val page = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 pt
        val doc = PdfDocument()
        val pdfPage = doc.startPage(page)
        val canvas: Canvas = pdfPage.canvas
        val title = Paint().apply { textSize = 22f; isFakeBoldText = true; color = Color.BLACK }
        val head = Paint().apply { textSize = 11f; isFakeBoldText = true; color = Color.DKGRAY }
        val body = Paint().apply { textSize = 11f; color = Color.BLACK }
        val small = Paint().apply { textSize = 9f; color = Color.GRAY }

        var y = 56f
        val date = SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date())
        canvas.drawText("Notenübersicht", 48f, y, title)
        canvas.drawText("Stand: $date", 48f, y + 18f, small)
        y += 48f

        canvas.drawText("Fach", 48f, y, head)
        canvas.drawText("Lehrer", 240f, y, head)
        canvas.drawText("H1", 400f, y, head)
        canvas.drawText("H2", 450f, y, head)
        canvas.drawText("Ende", 500f, y, head)
        y += 8f
        canvas.drawLine(48f, y, 547f, y, head)
        y += 18f

        for (s in data.subjects.sortedBy { it.name.lowercase() }) {
            val entries = data.entries.filter { it.subjectId == s.id }
            val h1 = GradeCalc.halfFinal(s, entries, HalfYear.H1)
            val h2 = GradeCalc.halfFinal(s, entries, HalfYear.H2)
            val end = GradeCalc.yearFinal(s, entries)
            canvas.drawText(clip(s.name, 180f, body), 48f, y, body)
            s.teacherName?.let { canvas.drawText(clip(it, 150f, small), 240f, y, small) }
            h1?.let { canvas.drawText(GradeCalc.formatNote(it, s.scale), 400f, y, body) }
            h2?.let { canvas.drawText(GradeCalc.formatNote(it, s.scale), 450f, y, body) }
            end?.let { canvas.drawText(GradeCalc.formatNote(it, s.scale), 500f, y, body) }
            y += 16f
            if (y > 790f) break
        }

        y += 10f
        canvas.drawLine(48f, y - 8f, 547f, y - 8f, head)
        val h1All = GradeCalc.overallAverage(data.subjects, data.entries, data.config, HalfYear.H1)
        val h2All = GradeCalc.overallAverage(data.subjects, data.entries, data.config, HalfYear.H2)
        val yearAll = GradeCalc.overallAverage(data.subjects, data.entries, data.config, null)
        val overallScale = data.config.defaultScale
        canvas.drawText("Schnitt H1", 48f, y + 8f, head); h1All?.let { canvas.drawText(GradeCalc.formatOverallForScale(it, overallScale), 48f, y + 24f, body) }
        canvas.drawText("Schnitt H2", 200f, y + 8f, head); h2All?.let { canvas.drawText(GradeCalc.formatOverallForScale(it, overallScale), 200f, y + 24f, body) }
        canvas.drawText("Jahresschnitt", 360f, y + 8f, head); yearAll?.let { canvas.drawText(GradeCalc.formatOverallForScale(it, overallScale), 360f, y + 24f, body) }

        doc.finishPage(pdfPage)
        val out = File.createTempFile("noten", ".pdf", context.cacheDir)
        doc.writeTo(out.outputStream())
        doc.close()
        return out.readBytes()
    }

    private fun clip(text: String, maxWidth: Float, paint: Paint): String {
        var t = text
        while (t.length > 3 && t.length * paint.textSize * 0.55 > maxWidth) t = t.dropLast(1)
        return if (t.length < text.length) t.trimEnd() + "…" else t
    }
}