package org.ea2oy.omnishack.features.qsl

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.serialization.Serializable
import org.ea2oy.omnishack.core.model.QsoRecord
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@Serializable
enum class QslTemplatePreset(val displayName: String) {
    CLASSIC_DX("Clásica DX (IARU 140×90 mm)"),
    PORTABLE_FIELD_10S("Foto de Campo POTA/SOTA (10 s)"),
    SATELLITE_QO100("Satélite LEO / QO-100"),
    SWL_REPORT("Tarjeta SWL / Escucha")
}

@Serializable
data class QslCardSpec(
    val widthMm: Float = STANDARD_IARU_WIDTH_MM,
    val heightMm: Float = STANDARD_IARU_HEIGHT_MM,
    val bleedMm: Float = 3.0f,
    val safeMarginMm: Float = 5.0f,
    val dpi: Int = 300,
    val preset: QslTemplatePreset = QslTemplatePreset.CLASSIC_DX,
    val myCallsign: String = "EA2OY",
    val myName: String = "",
    val myQth: String = "España",
    val myGrid: String = "IN92",
    val myDme: String = "",
    val myRigAndAntenna: String = "IC-7300 / IC-7100 / mcHF",
    val footerNote: String = "PSE QSL · TNX QSO · 73! (OmniShack GPLv3)",
    val includeQrCode: Boolean = true
) {
    val pixelWidth: Int get() = mmToPixels(widthMm, dpi)
    val pixelHeight: Int get() = mmToPixels(heightMm, dpi)
    val ptWidth: Int get() = mmToPoints(widthMm).roundToInt()
    val ptHeight: Int get() = mmToPoints(heightMm).roundToInt()

    companion object {
        const val STANDARD_IARU_WIDTH_MM = 140.0f
        const val STANDARD_IARU_HEIGHT_MM = 90.0f
        const val MM_PER_INCH = 25.4f

        fun mmToPixels(mm: Float, dpi: Int = 300): Int = ((mm / MM_PER_INCH) * dpi).roundToInt()
        fun mmToPoints(mm: Float): Float = (mm / MM_PER_INCH) * 72.0f
    }
}

data class VectorQrMatrix(
    val size: Int,
    val modules: BooleanArray
) {
    fun isDark(x: Int, y: Int): Boolean = modules[y * size + x]
}

/**
 * Millimeter-accurate QSL Card Designer & Vector PDF/QR Renderer (QSL-MANAGER-AND-DESIGNER-SPEC.md §2).
 * Supports single 140×90 mm vector PDFs AND A4 2×2 imposition sheets with printer crop marks.
 */
object QslCardRenderer {

    fun generateVectorQr(payload: String): VectorQrMatrix {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1
        )
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
        val size = matrix.width
        val bits = BooleanArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                bits[y * size + x] = matrix.get(x, y)
            }
        }
        return VectorQrMatrix(size, bits)
    }

    fun buildQslQrPayload(spec: QslCardSpec, qso: QsoRecord): String {
        return "https://www.qrz.com/db/${spec.myCallsign}?qso=${qso.call}&d=${qso.qsoDate}&b=${qso.band}&m=${qso.submode ?: qso.mode}"
    }

    /**
     * Renders a single 140×90 mm vector QSL card PDF (crisp vector text & vector QR at any zoom/DPI).
     */
    fun renderSingleCardPdf(spec: QslCardSpec, qsos: List<QsoRecord>, outFile: File): File {
        outFile.parentFile?.mkdirs()
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(spec.ptWidth, spec.ptHeight, 1).create()
        val page = doc.startPage(pageInfo)
        drawCardOnCanvas(page.canvas, spec, qsos.take(5), 0f, 0f, spec.ptWidth.toFloat(), spec.ptHeight.toFloat())
        doc.finishPage(page)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * Renders an A4 (210×297 mm) 2×2 imposition sheet containing up to 4 cards (140×90 mm rotated/packed)
     * with corner crop marks for guillotine cutting.
     */
    fun renderA4Imposition2x2Pdf(spec: QslCardSpec, cardBatches: List<List<QsoRecord>>, outFile: File): File {
        outFile.parentFile?.mkdirs()
        val a4W = QslCardSpec.mmToPoints(297f).roundToInt() // Landscape A4: 297×210 mm fits 2×2 140×90 mm cleanly!
        val a4H = QslCardSpec.mmToPoints(210f).roundToInt()
        val cardW = QslCardSpec.mmToPoints(spec.widthMm)
        val cardH = QslCardSpec.mmToPoints(spec.heightMm)
        val marginX = (a4W - 2f * cardW) / 2f
        val marginY = (a4H - 2f * cardH) / 2f

        val doc = PdfDocument()
        val pages = cardBatches.chunked(4)
        pages.forEachIndexed { pageIdx, pageCards ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(a4W, a4H, pageIdx + 1).create())
            val canvas = page.canvas
            val cropPaint = Paint().apply { color = Color.GRAY; strokeWidth = 0.5f }

            pageCards.forEachIndexed { idx, qsos ->
                val col = idx % 2
                val row = idx / 2
                val x = marginX + col * cardW
                val y = marginY + row * cardH
                drawCardOnCanvas(canvas, spec, qsos.take(5), x, y, cardW, cardH)
                // Crop marks
                canvas.drawLine(x - 6f, y, x - 2f, y, cropPaint)
                canvas.drawLine(x, y - 6f, x, y - 2f, cropPaint)
                canvas.drawLine(x + cardW + 2f, y + cardH, x + cardW + 6f, y + cardH, cropPaint)
                canvas.drawLine(x + cardW, y + cardH + 2f, x + cardW, y + cardH + 6f, cropPaint)
            }
            doc.finishPage(page)
        }
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    private fun drawCardOnCanvas(
        canvas: Canvas,
        spec: QslCardSpec,
        qsos: List<QsoRecord>,
        x: Float,
        y: Float,
        w: Float,
        h: Float
    ) {
        val bgPaint = Paint().apply { color = Color.parseColor("#0F172A") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 9f
        }
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
        }

        val pad = QslCardSpec.mmToPoints(spec.safeMarginMm)
        canvas.drawRect(RectF(x, y, x + w, y + h), bgPaint)
        canvas.drawRect(RectF(x + 2f, y + 2f, x + w - 2f, y + h - 2f), borderPaint)

        canvas.drawText(spec.myCallsign.uppercase(), x + pad, y + pad + 22f, titlePaint)
        canvas.drawText("${spec.myQth} · Grid ${spec.myGrid} ${if (spec.myDme.isNotBlank()) "· DME ${spec.myDme}" else ""}", x + pad, y + pad + 36f, subPaint)
        canvas.drawText("Confirming QSO with: ${qsos.firstOrNull()?.call.orEmpty()}", x + pad, y + pad + 56f, rowPaint)

        var rowY = y + pad + 74f
        canvas.drawText("DATE       UTC   BAND  MODE    RST   NOTES", x + pad, rowY, subPaint)
        rowY += 12f
        for (q in qsos) {
            val line = "${q.qsoDate}  ${q.timeOn.take(4)}  ${q.band.padEnd(5)} ${(q.submode ?: q.mode).padEnd(7)} ${q.rstSent.padEnd(5)} ${q.sigInfo.orEmpty().take(12)}"
            canvas.drawText(line, x + pad, rowY, rowPaint)
            rowY += 12f
        }

        canvas.drawText(spec.myRigAndAntenna, x + pad, y + h - pad - 14f, subPaint)
        canvas.drawText(spec.footerNote, x + pad, y + h - pad - 2f, subPaint)

        // Vector QR in top-right corner
        val first = qsos.firstOrNull()
        if (spec.includeQrCode && first != null) {
            val qr = generateVectorQr(buildQslQrPayload(spec, first))
            val qrBoxSize = QslCardSpec.mmToPoints(22f)
            val qrX = x + w - pad - qrBoxSize
            val qrY = y + pad
            val whitePaint = Paint().apply { color = Color.WHITE }
            val blackPaint = Paint().apply { color = Color.BLACK }
            canvas.drawRect(RectF(qrX - 2f, qrY - 2f, qrX + qrBoxSize + 2f, qrY + qrBoxSize + 2f), whitePaint)
            val cell = qrBoxSize / qr.size
            for (ry in 0 until qr.size) {
                for (rx in 0 until qr.size) {
                    if (qr.isDark(rx, ry)) {
                        canvas.drawRect(qrX + rx * cell, qrY + ry * cell, qrX + (rx + 1) * cell, qrY + (ry + 1) * cell, blackPaint)
                    }
                }
            }
        }
    }
}
