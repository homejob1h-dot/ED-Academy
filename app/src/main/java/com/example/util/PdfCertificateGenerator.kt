package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.CertificateItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfCertificateGenerator {

    suspend fun writeCertificatePdf(
        context: Context,
        uri: Uri,
        certificate: CertificateItem,
        appName: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val document = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(842, 595, 1).create() // A4 Landscape
            val page = document.startPage(pageInfo)
            drawCertificate(page.canvas, certificate, appName)
            document.finishPage(page)

            val outputStream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open destination file."))
            outputStream.use { out ->
                document.writeTo(out)
            }
            document.close()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun drawCertificate(
        canvas: Canvas,
        certificate: CertificateItem,
        appName: String,
    ) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()

        // Crisp ivory paper backdrop
        canvas.drawColor(Color.parseColor("#FCFDFC"))

        // Soft botanical corner tint
        val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8F5EC")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(0f, 0f, 180f, cornerPaint)
        canvas.drawCircle(w, h, 180f, cornerPaint)

        // Outer emerald border
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#21834B")
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawRect(RectF(24f, 24f, w - 24f, h - 24f), outerBorder)

        // Inner gold hairline border
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8974A")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRect(RectF(38f, 38f, w - 38f, h - 38f), innerBorder)

        // Header brand
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#21834B")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText(appName.uppercase(), w / 2f, 108f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18211C")
            textSize = 38f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Certificate of Completion", w / 2f, 170f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#52606D")
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("This proudly certifies that", w / 2f, 224f, subtitlePaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#21834B")
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(certificate.studentName.take(48), w / 2f, 282f, namePaint)

        // Divider under student name
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B8974A")
            strokeWidth = 2f
        }
        canvas.drawLine(w / 2f - 180f, 300f, w / 2f + 180f, 300f, rulePaint)

        canvas.drawText("has successfully completed the online course", w / 2f, 344f, subtitlePaint)

        val coursePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18211C")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(certificate.courseName.take(56), w / 2f, 392f, coursePaint)

        // Footer metadata
        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7A72")
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val metaValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18211C")
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        // Left: Completion date
        canvas.drawLine(100f, 488f, 260f, 488f, rulePaint)
        canvas.drawText(certificate.completionDate, 180f, 478f, metaValuePaint)
        canvas.drawText("DATE OF COMPLETION", 180f, 508f, metaLabelPaint)

        // Center: Certificate ID badge
        val idPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#21834B")
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("ID: ${certificate.certificateCode}", w / 2f, 492f, idPaint)
        canvas.drawText("VERIFIED CREDENTIAL", w / 2f, 512f, metaLabelPaint)

        // Right: Signature
        canvas.drawLine(w - 260f, 488f, w - 100f, 488f, rulePaint)
        canvas.drawText(
            certificate.signatureText.ifBlank { "Director, $appName" }.take(32),
            w - 180f,
            478f,
            metaValuePaint,
        )
        canvas.drawText("AUTHORIZED SIGNATURE", w - 180f, 508f, metaLabelPaint)
    }
}
