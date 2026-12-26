package org.ea2oy.omnishack.modes.packetwinlink

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class WinlinkMessageDraft(
    val messageId: String = UUID.randomUUID().toString().replace("-", "").uppercase().take(12),
    val fromCall: String,
    val toRecipients: List<String>,
    val subject: String,
    val body: String,
    val utcMillis: Long = System.currentTimeMillis()
)

data class Ics213EmergencyForm(
    val incidentName: String,
    val toNameAndPosition: String,
    val fromNameAndPosition: String,
    val subject: String,
    val dateUtc: String,
    val timeUtc: String,
    val messageBody: String,
    val approvedBy: String
)

enum class ArdopBandwidth(val label: String, val hz: Int) {
    BW_200("ARDOP 200 Hz (QRP / QRM)", 200),
    BW_500("ARDOP 500 Hz (Estándar HF)", 500),
    BW_1000("ARDOP 1000 Hz", 1000),
    BW_2000("ARDOP 2000 Hz (Alta velocidad)", 2000)
}

/**
 * Winlink B2F RFC-2822 Message Envelope, Offline ICS-213 EmComm Form Builder,
 * ARDOP (`ardopcf`) Control Framing & Rattlegram-style Acoustic Burst Payload Helper.
 */
object WinlinkAndEmcommCodec {

    fun formatB2fMessage(draft: WinlinkMessageDraft): String {
        val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val dateStr = fmt.format(Date(draft.utcMillis))
        val bodyBytes = draft.body.toByteArray(Charsets.UTF_8)
        return buildString {
            append("Mid: ${draft.messageId}\r\n")
            append("Date: $dateStr\r\n")
            append("Type: Private\r\n")
            append("From: ${draft.fromCall.uppercase()}\r\n")
            draft.toRecipients.forEach { append("To: ${it.trim().uppercase()}\r\n") }
            append("Subject: ${draft.subject}\r\n")
            append("Mbo: ${draft.fromCall.uppercase()}\r\n")
            append("Body: ${bodyBytes.size}\r\n")
            append("X-Mailer: OmniShack Android (GPLv3)\r\n")
            append("\r\n")
            append(draft.body)
            append("\r\n")
        }
    }

    fun formatIcs213AsWinlinkMessage(myCall: String, toCall: String, form: Ics213EmergencyForm): WinlinkMessageDraft {
        val body = buildString {
            append("=== ICS-213 GENERAL MESSAGE (EMCOMM) ===\n")
            append("1. Incident Name: ${form.incidentName}\n")
            append("2. To: ${form.toNameAndPosition}\n")
            append("3. From: ${form.fromNameAndPosition}\n")
            append("4. Subject: ${form.subject}\n")
            append("5. Date/Time UTC: ${form.dateUtc} ${form.timeUtc}Z\n")
            append("6. Message:\n${form.messageBody}\n")
            append("7. Approved By: ${form.approvedBy}\n")
        }
        return WinlinkMessageDraft(
            fromCall = myCall,
            toRecipients = listOf(toCall),
            subject = "ICS-213: ${form.subject}",
            body = body
        )
    }

    /** Formats standard ARDOP (`ardopcf`) TNC command lines (`ARQBW`, `MYCALL`, `ARQCALL`). */
    fun buildArdopConnectCommands(myCall: String, rmsGatewayCall: String, bw: ArdopBandwidth): List<String> = listOf(
        "INITIALIZE",
        "MYCALL ${myCall.uppercase()}",
        "ARQBW ${bw.hz}MAX",
        "ARQCALL ${rmsGatewayCall.uppercase()} 10"
    )

    /** Builds a compact Rattlegram-compatible EmComm acoustic burst text (< 170 UTF-8 bytes, 1s OFDM). */
    fun buildAcousticEmcommBurst(myCall: String, grid: String, text: String): ByteArray {
        val payload = "${myCall.uppercase()}|${grid.uppercase()}|${text.trim()}"
        val raw = payload.toByteArray(Charsets.UTF_8)
        return if (raw.size <= 170) raw else raw.copyOf(170)
    }
}
