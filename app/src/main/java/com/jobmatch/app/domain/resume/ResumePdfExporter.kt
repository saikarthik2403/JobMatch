package com.jobmatch.app.domain.resume

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.jobmatch.app.domain.model.TailoredApplication
import com.jobmatch.app.domain.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ResumePdfExporter @Inject constructor() {

    /**
     * Builds a clean tailored PDF locally on the phone, re-attaching the user's
     * personal contact details (name, email, phone, location, links) on-device.
     */
    fun exportTailoredPdf(
        context: Context,
        profile: UserProfile,
        tailored: TailoredApplication,
        jobTitle: String,
        company: String
    ): File {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val maxWidth = pageWidth - margin * 2

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 52f

        val titlePaint = Paint().apply {
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headingPaint = Paint().apply {
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            textSize = 10.5f
            typeface = Typeface.DEFAULT
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 48f
            }
        }

        fun drawWrapped(text: String, paint: Paint, lineHeight: Float = 15f) {
            val words = text.split(Regex("\\s+"))
            var line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) > maxWidth) {
                    ensureSpace(lineHeight)
                    canvas.drawText(line.toString(), margin, y, paint)
                    y += lineHeight
                    line = StringBuilder(word)
                } else {
                    line = StringBuilder(candidate)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), margin, y, paint)
                y += lineHeight
            }
        }

        // Contact details added back strictly on-device
        drawWrapped(profile.fullName.ifBlank { "Candidate Resume" }, titlePaint, 22f)
        val contactParts = listOfNotNull(
            profile.email.takeIf { it.isNotBlank() },
            profile.phone.takeIf { it.isNotBlank() },
            profile.location.takeIf { it.isNotBlank() }
        ) + profile.links.take(2)
        if (contactParts.isNotEmpty()) {
            drawWrapped(contactParts.joinToString("  |  "), bodyPaint, 14f)
        }
        y += 8f

        drawWrapped("SUMMARY", headingPaint, 16f)
        drawWrapped(tailored.tailoredSummary, bodyPaint)
        y += 8f

        drawWrapped("SKILLS", headingPaint, 16f)
        drawWrapped(tailored.reorderedSkills.joinToString(" • "), bodyPaint)
        y += 8f

        if (tailored.tailoredBullets.isNotEmpty()) {
            drawWrapped("HIGHLIGHTED EXPERIENCE", headingPaint, 16f)
            tailored.tailoredBullets.forEach { bullet ->
                drawWrapped("• $bullet", bodyPaint)
            }
            y += 8f
        }

        if (profile.education.isNotEmpty()) {
            drawWrapped("EDUCATION", headingPaint, 16f)
            profile.education.forEach { edu ->
                drawWrapped(
                    listOf(edu.degree, edu.institution, edu.year).filter { it.isNotBlank() }.joinToString(" — "),
                    bodyPaint
                )
            }
        }

        doc.finishPage(page)

        val safeCompany = company.replace(Regex("[^A-Za-z0-9]+"), "_").take(20)
        val safeRole = jobTitle.replace(Regex("[^A-Za-z0-9]+"), "_").take(20)
        val outFile = File(context.filesDir, "Resume_${safeCompany}_${safeRole}.pdf")
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return outFile
    }
}
