package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.domain.DesignedDocument
import com.example.domain.DocumentDesignStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object DocumentExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 42f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - 84)
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 54f

    suspend fun writePdfToUri(
        context: Context,
        uri: Uri,
        doc: DesignedDocument,
        style: DocumentDesignStyle
    ) = withContext(Dispatchers.IO) {
        val pdf = renderPdfDocument(doc, style)
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                pdf.writeTo(out)
            } ?: throw IllegalStateException("No se pudo abrir la ubicación para guardar el PDF.")
        } finally {
            pdf.close()
        }
    }

    suspend fun createShareablePdfUri(
        context: Context,
        doc: DesignedDocument,
        style: DocumentDesignStyle
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
        val safeName = doc.title
            .replace(Regex("[^a-zA-Z0-9áéíóúÁÉÍÓÚñÑ_\\- ]"), "")
            .trim()
            .replace(' ', '_')
            .take(36)
            .ifBlank { "Documento_LuminAI" }
        val file = File(dir, "$safeName.pdf")
        val pdf = renderPdfDocument(doc, style)
        try {
            FileOutputStream(file).use { out ->
                pdf.writeTo(out)
            }
        } finally {
            pdf.close()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun writeWordDocToUri(
        context: Context,
        uri: Uri,
        doc: DesignedDocument,
        style: DocumentDesignStyle
    ) = withContext(Dispatchers.IO) {
        val html = buildWordHtml(doc, style)
        context.contentResolver.openOutputStream(uri)?.use { out: OutputStream ->
            out.write(html.toByteArray(Charsets.UTF_8))
        } ?: throw IllegalStateException("No se pudo guardar el documento Word.")
    }

    private fun renderPdfDocument(
        doc: DesignedDocument,
        style: DocumentDesignStyle
    ): PdfDocument {
        val pdf = PdfDocument()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)

        // Top Designer Header Banner
        val headerPaint = Paint().apply {
            color = style.headerColorArgb
            isAntiAlias = true
        }
        val accentPaint = Paint().apply {
            color = style.accentColorArgb
            isAntiAlias = true
        }
        val tintPaint = Paint().apply {
            color = style.tintColorArgb
            isAntiAlias = true
        }

        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.tintColorArgb
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E8F0.toInt()
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val titleLayout = StaticLayout.Builder
            .obtain(doc.title, 0, doc.title.length, titlePaint, CONTENT_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .build()
        val subtitleLayout = StaticLayout.Builder
            .obtain(doc.subtitle, 0, doc.subtitle.length, subtitlePaint, CONTENT_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .build()

        val headerHeight = 62f + titleLayout.height + subtitleLayout.height + 24f
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, headerPaint)
        canvas.drawRect(0f, headerHeight, PAGE_WIDTH.toFloat(), headerHeight + 5f, accentPaint)

        // Document Type Pill
        val pillText = doc.documentType.uppercase()
        val pillWidth = badgePaint.measureText(pillText) + 20f
        val pillRect = RectF(MARGIN_X, 26f, MARGIN_X + pillWidth, 44f)
        canvas.drawRoundRect(pillRect, 9f, 9f, accentPaint)
        canvas.drawText(pillText, MARGIN_X + 10f, 38.5f, badgePaint)

        // Author & Date top right
        val metaText = "${doc.authorOrCompany} • ${doc.dateLabel}"
        canvas.drawText(metaText, MARGIN_X, headerHeight - 14f, metaPaint)

        canvas.save()
        canvas.translate(MARGIN_X, 54f)
        titleLayout.draw(canvas)
        canvas.translate(0f, titleLayout.height + 6f)
        subtitleLayout.draw(canvas)
        canvas.restore()

        var cursorY = headerHeight + 24f

        val summaryTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.headerColorArgb
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E293B.toInt()
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.headerColorArgb
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF64748B.toInt()
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        fun drawFooter(targetCanvas: android.graphics.Canvas, pageNum: Int) {
            val linePaint = Paint().apply {
                color = 0xFFE2E8F0.toInt()
                strokeWidth = 1f
            }
            targetCanvas.drawLine(MARGIN_X, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_X, PAGE_HEIGHT - 38f, linePaint)
            targetCanvas.drawText(doc.footerNote.take(72), MARGIN_X, PAGE_HEIGHT - 22f, footerPaint)
            val pageLabel = "Página $pageNum"
            val labelWidth = footerPaint.measureText(pageLabel)
            targetCanvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - labelWidth, PAGE_HEIGHT - 22f, footerPaint)
        }

        fun startNextPage() {
            drawFooter(canvas, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), PAGE_HEIGHT.toFloat(), bgPaint)
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, accentPaint)
            canvas.drawText(doc.title.take(64), MARGIN_X, 28f, footerPaint)
            cursorY = 46f
        }

        // Executive Summary Box
        if (doc.executiveSummary.isNotBlank()) {
            val summaryLayout = StaticLayout.Builder
                .obtain(doc.executiveSummary, 0, doc.executiveSummary.length, bodyPaint, CONTENT_WIDTH - 28)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.15f)
                .build()
            val boxHeight = summaryLayout.height + 36f
            if (cursorY + boxHeight > BOTTOM_LIMIT) {
                startNextPage()
            }
            val boxRect = RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + boxHeight)
            canvas.drawRoundRect(boxRect, 8f, 8f, tintPaint)
            val leftStripe = RectF(MARGIN_X, cursorY, MARGIN_X + 5f, cursorY + boxHeight)
            canvas.drawRoundRect(leftStripe, 3f, 3f, accentPaint)

            canvas.drawText("RESUMEN EJECUTIVO", MARGIN_X + 14f, cursorY + 18f, summaryTitlePaint)
            canvas.save()
            canvas.translate(MARGIN_X + 14f, cursorY + 26f)
            summaryLayout.draw(canvas)
            canvas.restore()
            cursorY += boxHeight + 18f
        }

        // Sections
        for (section in doc.sections) {
            val headingLayout = StaticLayout.Builder
                .obtain(section.heading, 0, section.heading.length, headingPaint, CONTENT_WIDTH)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()

            if (cursorY + headingLayout.height + 30f > BOTTOM_LIMIT) {
                startNextPage()
            }

            canvas.save()
            canvas.translate(MARGIN_X, cursorY)
            headingLayout.draw(canvas)
            canvas.restore()
            cursorY += headingLayout.height + 3f

            val ruleRect = RectF(MARGIN_X, cursorY, MARGIN_X + 46f, cursorY + 2.5f)
            canvas.drawRect(ruleRect, accentPaint)
            cursorY += 10f

            if (section.body.isNotBlank()) {
                val paraLayout = StaticLayout.Builder
                    .obtain(section.body, 0, section.body.length, bodyPaint, CONTENT_WIDTH)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.18f)
                    .build()
                if (cursorY + paraLayout.height > BOTTOM_LIMIT) {
                    startNextPage()
                }
                canvas.save()
                canvas.translate(MARGIN_X, cursorY)
                paraLayout.draw(canvas)
                canvas.restore()
                cursorY += paraLayout.height + 8f
            }

            for (bullet in section.bullets) {
                val bulletText = "•  $bullet"
                val bulletLayout = StaticLayout.Builder
                    .obtain(bulletText, 0, bulletText.length, bodyPaint, CONTENT_WIDTH - 12)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1.5f, 1.15f)
                    .build()
                if (cursorY + bulletLayout.height > BOTTOM_LIMIT) {
                    startNextPage()
                }
                canvas.save()
                canvas.translate(MARGIN_X + 10f, cursorY)
                bulletLayout.draw(canvas)
                canvas.restore()
                cursorY += bulletLayout.height + 4f
            }

            cursorY += 12f
        }

        drawFooter(canvas, pageNumber)
        pdf.finishPage(page)
        return pdf
    }

    private fun buildWordHtml(doc: DesignedDocument, style: DocumentDesignStyle): String {
        val headerHex = String.format("#%06X", 0xFFFFFF and style.headerColorArgb)
        val accentHex = String.format("#%06X", 0xFFFFFF and style.accentColorArgb)
        val tintHex = String.format("#%06X", 0xFFFFFF and style.tintColorArgb)

        fun esc(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

        return buildString {
            appendLine("<html xmlns:o='urn:schemas-microsoft-com:office:office' xmlns:w='urn:schemas-microsoft-com:office:word' xmlns='http://www.w3.org/TR/REC-html40'>")
            appendLine("<head><meta charset='utf-8'><title>${esc(doc.title)}</title>")
            appendLine("<style>")
            appendLine("body { font-family: Calibri, Arial, sans-serif; color: #1e293b; line-height: 1.5; margin: 32px; }")
            appendLine(".header { background-color: $headerHex; color: #ffffff; padding: 24px; border-bottom: 5px solid $accentHex; }")
            appendLine(".badge { background-color: $accentHex; color: #ffffff; display: inline-block; padding: 4px 10px; font-size: 11px; font-weight: bold; }")
            appendLine("h1 { margin: 10px 0 4px 0; font-size: 24px; color: #ffffff; }")
            appendLine(".subtitle { margin: 0 0 8px 0; font-size: 14px; color: #e2e8f0; }")
            appendLine(".meta { font-size: 12px; color: #cbd5e1; }")
            appendLine(".summary { background-color: $tintHex; border-left: 5px solid $accentHex; padding: 14px 18px; margin: 20px 0; }")
            appendLine("h2 { color: $headerHex; border-bottom: 2px solid $accentHex; padding-bottom: 4px; margin-top: 22px; font-size: 16px; }")
            appendLine("ul { margin-top: 6px; }")
            appendLine(".footer { margin-top: 32px; border-top: 1px solid #cbd5e1; padding-top: 10px; font-size: 11px; color: #64748b; }")
            appendLine("</style></head><body>")
            appendLine("<div class='header'>")
            appendLine("<div class='badge'>${esc(doc.documentType.uppercase())}</div>")
            appendLine("<h1>${esc(doc.title)}</h1>")
            appendLine("<p class='subtitle'>${esc(doc.subtitle)}</p>")
            appendLine("<div class='meta'>${esc(doc.authorOrCompany)} &bull; ${esc(doc.dateLabel)}</div>")
            appendLine("</div>")
            if (doc.executiveSummary.isNotBlank()) {
                appendLine("<div class='summary'><strong>RESUMEN EJECUTIVO</strong><br/>${esc(doc.executiveSummary)}</div>")
            }
            for (section in doc.sections) {
                appendLine("<h2>${esc(section.heading)}</h2>")
                if (section.body.isNotBlank()) {
                    appendLine("<p>${esc(section.body)}</p>")
                }
                if (section.bullets.isNotEmpty()) {
                    appendLine("<ul>")
                    for (bullet in section.bullets) {
                        appendLine("<li>${esc(bullet)}</li>")
                    }
                    appendLine("</ul>")
                }
            }
            appendLine("<div class='footer'>${esc(doc.footerNote)}</div>")
            appendLine("</body></html>")
        }
    }
}
