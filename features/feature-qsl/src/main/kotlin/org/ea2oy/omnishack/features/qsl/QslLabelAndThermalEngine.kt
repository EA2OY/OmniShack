package org.ea2oy.omnishack.features.qsl

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.serialization.Serializable
import org.ea2oy.omnishack.core.model.QsoRecord
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@Serializable
data class A4LabelSheetTemplate(
    val id: String,
    val name: String,
    val pageWidthMm: Float = 210.0f,
    val pageHeightMm: Float = 297.0f,
    val labelWidthMm: Float,
    val labelHeightMm: Float,
    val columns: Int,
    val rows: Int,
    val marginLeftMm: Float,
    val marginTopMm: Float,
    val horizontalPitchMm: Float,
    val verticalPitchMm: Float,
    val maxQsosPerLabel: Int = 4
) {
    val labelsPerPage: Int get() = columns * rows
}

data class PlacedQslLabel(
    val pageIndex0: Int,
    val slotIndex1Based: Int,
    val xMm: Float,
    val yMm: Float,
    val widthMm: Float,
    val heightMm: Float,
    val callsign: String,
    val viaManager: String?,
    val qsos: List<QsoRecord>
)

/**
 * European A4 QSL Label Sheet Engine (Apli / Herma / Avery / gLabels XML) + ESC/POS Thermal Encoder
 * (QSL-MANAGER-AND-DESIGNER-SPEC.md §3).
 */
object QslLabelAndThermalEngine {

    val APLI_01273 = A4LabelSheetTemplate(
        id = "apli_01273",
        name = "Apli 01273 (70×37 mm · 24/hoja)",
        labelWidthMm = 70.0f, labelHeightMm = 37.0f,
        columns = 3, rows = 8,
        marginLeftMm = 0.0f, marginTopMm = 0.5f,
        horizontalPitchMm = 70.0f, verticalPitchMm = 37.0f
    )

    val APLI_01285 = A4LabelSheetTemplate(
        id = "apli_01285",
        name = "Apli 01285 (70×35 mm · 24/hoja)",
        labelWidthMm = 70.0f, labelHeightMm = 35.0f,
        columns = 3, rows = 8,
        marginLeftMm = 0.0f, marginTopMm = 8.5f,
        horizontalPitchMm = 70.0f, verticalPitchMm = 35.0f
    )

    val HERMA_4278 = A4LabelSheetTemplate(
        id = "herma_4278",
        name = "Herma 4278 (70×36 mm · 24/hoja)",
        labelWidthMm = 70.0f, labelHeightMm = 36.0f,
        columns = 3, rows = 8,
        marginLeftMm = 0.0f, marginTopMm = 4.5f,
        horizontalPitchMm = 70.0f, verticalPitchMm = 36.0f
    )

    val AVERY_L7160 = A4LabelSheetTemplate(
        id = "avery_l7160",
        name = "Avery L7160 (63.5×38.1 mm · 21/hoja)",
        labelWidthMm = 63.5f, labelHeightMm = 38.1f,
        columns = 3, rows = 7,
        marginLeftMm = 7.2f, marginTopMm = 15.15f,
        horizontalPitchMm = 66.04f, verticalPitchMm = 38.1f
    )

    val AVERY_L7163 = A4LabelSheetTemplate(
        id = "avery_l7163",
        name = "Avery L7163 (99.1×38.1 mm · 14/hoja)",
        labelWidthMm = 99.1f, labelHeightMm = 38.1f,
        columns = 2, rows = 7,
        marginLeftMm = 4.65f, marginTopMm = 15.15f,
        horizontalPitchMm = 101.6f, verticalPitchMm = 38.1f
    )

    val builtInEuropeanTemplates: List<A4LabelSheetTemplate> = listOf(
        APLI_01273, APLI_01285, HERMA_4278, AVERY_L7160, AVERY_L7163
    )

    /**
     * Groups QSOs by (callsign, qslVia) into multi-QSO labels (up to maxQsosPerLabel per sticker)
     * and computes exact millimeter coordinates starting at `startAtLabel1Based` (so partially-used sheets are never wasted!).
     */
    fun layoutLabels(
        qsos: List<QsoRecord>,
        template: A4LabelSheetTemplate,
        startAtLabel1Based: Int = 1
    ): List<PlacedQslLabel> {
        val grouped = qsos.groupBy { "${it.call.uppercase()}|${it.qslVia?.uppercase().orEmpty()}" }
        val labelChunks = mutableListOf<Triple<String, String?, List<QsoRecord>>>()
        for ((_, list) in grouped) {
            val call = list.first().call.uppercase()
            val via = list.first().qslVia?.uppercase()?.takeIf { it.isNotBlank() }
            list.chunked(template.maxQsosPerLabel).forEach { chunk ->
                labelChunks.add(Triple(call, via, chunk))
            }
        }

        val perPage = template.labelsPerPage.coerceAtLeast(1)
        val startOffset = (startAtLabel1Based - 1).coerceIn(0, perPage - 1)

        return labelChunks.mapIndexed { idx, (call, via, chunk) ->
            val linearSlot = startOffset + idx
            val page = linearSlot / perPage
            val slotInPage = linearSlot % perPage
            val row = slotInPage / template.columns
            val col = slotInPage % template.columns
            PlacedQslLabel(
                pageIndex0 = page,
                slotIndex1Based = slotInPage + 1,
                xMm = template.marginLeftMm + col * template.horizontalPitchMm,
                yMm = template.marginTopMm + row * template.verticalPitchMm,
                widthMm = template.labelWidthMm,
                heightMm = template.labelHeightMm,
                callsign = call,
                viaManager = via,
                qsos = chunk
            )
        }
    }

    /**
     * Minimal open-source gLabels XML template parser (reads millimeter dimensions from <Label-rectangle> & <Layout>).
     */
    fun parseGLabelsTemplateXml(xml: String): A4LabelSheetTemplate? {
        fun attr(tagRegex: String, attrName: String): String? {
            val tag = Regex(tagRegex).find(xml)?.value ?: return null
            return Regex("""$attrName="([^"]+)"""").find(tag)?.groupValues?.getOrNull(1)
        }
        fun parseMm(raw: String?): Float? {
            if (raw == null) return null
            val num = raw.filter { it.isDigit() || it == '.' }.toFloatOrNull() ?: return null
            return when {
                raw.endsWith("in", ignoreCase = true) -> num * 25.4f
                raw.endsWith("pt", ignoreCase = true) -> (num / 72.0f) * 25.4f
                else -> num
            }
        }
        val brand = attr("<Template[^>]+>", "brand") ?: "Custom"
        val part = attr("<Template[^>]+>", "part") ?: "XML"
        val w = parseMm(attr("<Label-rectangle[^>]+>", "width")) ?: return null
        val h = parseMm(attr("<Label-rectangle[^>]+>", "height")) ?: return null
        val nx = attr("<Layout[^>]+>", "nx")?.toIntOrNull() ?: return null
        val ny = attr("<Layout[^>]+>", "ny")?.toIntOrNull() ?: return null
        val x0 = parseMm(attr("<Layout[^>]+>", "x0")) ?: 0f
        val y0 = parseMm(attr("<Layout[^>]+>", "y0")) ?: 0f
        val dx = parseMm(attr("<Layout[^>]+>", "dx")) ?: w
        val dy = parseMm(attr("<Layout[^>]+>", "dy")) ?: h

        return A4LabelSheetTemplate(
            id = "glabels_${brand.lowercase()}_${part.lowercase()}",
            name = "$brand $part (${w.toInt()}×${h.toInt()} mm)",
            labelWidthMm = w,
            labelHeightMm = h,
            columns = nx,
            rows = ny,
            marginLeftMm = x0,
            marginTopMm = y0,
            horizontalPitchMm = dx,
            verticalPitchMm = dy
        )
    }

    /**
     * Builds raw ESC/POS bytes for 58 mm / 80 mm Bluetooth/USB thermal QSL label printers.
     */
    fun encodeEscPosThermalLabel(myCallsign: String, callsign: String, via: String?, qsos: List<QsoRecord>): ByteArray {
        val out = ByteArrayOutputStream()
        // ESC @ (Init printer)
        out.write(byteArrayOf(0x1B, 0x40))
        // ESC E 1 (Bold ON) + GS ! 0x11 (Double height & width)
        out.write(byteArrayOf(0x1B, 0x45, 0x01, 0x1D, 0x21, 0x11))
        out.write("TO: ${callsign.uppercase()}\n".toByteArray(Charsets.US_ASCII))
        // Reset normal size
        out.write(byteArrayOf(0x1D, 0x21, 0x00, 0x1B, 0x45, 0x00))
        if (!via.isNullOrBlank()) {
            out.write("VIA BUREAU/MGR: ${via.uppercase()}\n".toByteArray(Charsets.US_ASCII))
        }
        out.write("--------------------------------\n".toByteArray(Charsets.US_ASCII))
        out.write("DATE     UTC  BAND MODE  RST\n".toByteArray(Charsets.US_ASCII))
        for (q in qsos) {
            val line = "${q.qsoDate} ${q.timeOn.take(4)} ${q.band.padEnd(4)} ${(q.submode ?: q.mode).padEnd(5)} ${q.rstSent}\n"
            out.write(line.toByteArray(Charsets.US_ASCII))
        }
        out.write("--------------------------------\n".toByteArray(Charsets.US_ASCII))
        out.write("DE ${myCallsign.uppercase()} - TNX QSO 73!\n\n\n".toByteArray(Charsets.US_ASCII))
        // GS V 66 0 (Partial cut)
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    /**
     * Renders millimeter-accurate A4 European QSL Label Sheets (Apli/Herma/Avery/gLabels) to printable PDF.
     */
    fun renderLabelsA4Pdf(
        placedLabels: List<PlacedQslLabel>,
        template: A4LabelSheetTemplate,
        myCallsign: String,
        outFile: File
    ): File {
        outFile.parentFile?.mkdirs()
        val pageW = QslCardSpec.mmToPoints(template.pageWidthMm).roundToInt()
        val pageH = QslCardSpec.mmToPoints(template.pageHeightMm).roundToInt()
        val doc = PdfDocument()

        val byPage = placedLabels.groupBy { it.pageIndex0 }.ifEmpty { mapOf(0 to emptyList()) }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.4f
        }
        val callPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 7.2f
            typeface = Typeface.MONOSPACE
        }

        for ((pageIdx, labels) in byPage.toSortedMap()) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create())
            val c = page.canvas
            for (lbl in labels) {
                val x = QslCardSpec.mmToPoints(lbl.xMm)
                val y = QslCardSpec.mmToPoints(lbl.yMm)
                val w = QslCardSpec.mmToPoints(lbl.widthMm)
                val h = QslCardSpec.mmToPoints(lbl.heightMm)
                c.drawRect(x, y, x + w, y + h, borderPaint)
                val viaSuffix = lbl.viaManager?.let { " via $it" } ?: ""
                c.drawText("TO: ${lbl.callsign}$viaSuffix", x + 6f, y + 14f, callPaint)
                c.drawText("DE ${myCallsign.uppercase()}  DATE     UTC  BND  MODE  RST", x + 6f, y + 24f, bodyPaint)
                lbl.qsos.take(template.maxQsosPerLabel).forEachIndexed { idx, q ->
                    val row = "${q.qsoDate} ${q.timeOn.take(4)} ${q.band.padEnd(4)} ${(q.submode ?: q.mode).padEnd(5)} ${q.rstSent}"
                    c.drawText(row, x + 6f, y + 34f + idx * 9.5f, bodyPaint)
                }
            }
            doc.finishPage(page)
        }
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
