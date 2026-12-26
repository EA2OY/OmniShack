package org.ea2oy.omnishack.core.cat

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.ea2oy.omnishack.core.model.RigModulation
import org.ea2oy.omnishack.core.model.RigProfile
import java.util.Locale

@Serializable
data class DeclarativeRigSpec(
    val id: String,
    val name: String,
    val protocol: String = "ASCII", // "ASCII" or "HEX"
    val freqDigits: Int = 11,
    val readFreqCmd: String = "FA;",
    val readFreqPrefix: String = "FA",
    val writeFreqTemplate: String = "FA{FREQ};",
    val pttOnCmd: String = "TX;",
    val pttOffCmd: String = "RX;",
    val readModeCmd: String = "MD;",
    val modeWriteMap: Map<String, String> = mapOf(
        "LSB" to "MD1;",
        "USB" to "MD2;",
        "CW" to "MD3;",
        "FM" to "MD4;",
        "AM" to "MD5;",
        "USB_DATA" to "MD2;"
    ),
    val modeReadMap: Map<String, String> = mapOf(
        "MD1" to "LSB",
        "MD2" to "USB",
        "MD3" to "CW",
        "MD4" to "FM",
        "MD5" to "AM",
        "MD6" to "USB_DATA"
    ),
    val terminator: String = ";"
)

/**
 * Community-extensible JSON Declarative CAT Driver (ARCHITECTURE.md §2 / Rig-JSON v1).
 * Allows adding new HF/QRP transceivers without recompiling the app.
 */
class JsonDeclarativeRigDriver(
    override val profile: RigProfile,
    private val spec: DeclarativeRigSpec = BuiltInDeclarativeRigSpecs.forProfile(profile)
) : RigProtocolDriver {

    override fun initialize(transport: CatTransport) {
        transport.flushInput()
    }

    override fun readFrequencyHz(transport: CatTransport): Long? {
        val reply = exchangeAscii(transport, spec.readFreqCmd) ?: return null
        val idx = reply.indexOf(spec.readFreqPrefix)
        if (idx < 0) return null
        val digits = reply.substring(idx + spec.readFreqPrefix.length)
            .takeWhile { it.isDigit() }
        return digits.toLongOrNull()
    }

    override fun writeFrequencyHz(transport: CatTransport, freqHz: Long): Boolean {
        val padded = String.format(Locale.US, "%0${spec.freqDigits}d", freqHz.coerceAtLeast(0L))
        val cmd = spec.writeFreqTemplate.replace("{FREQ}", padded)
        sendCommand(transport, cmd)
        return true
    }

    override fun readModulation(transport: CatTransport): RigModulation? {
        val reply = exchangeAscii(transport, spec.readModeCmd) ?: return null
        val entry = spec.modeReadMap.entries.firstOrNull { reply.contains(it.key) } ?: return null
        return runCatching { RigModulation.valueOf(entry.value) }.getOrNull()
    }

    override fun writeModulation(transport: CatTransport, modulation: RigModulation): Boolean {
        val cmd = spec.modeWriteMap[modulation.name]
            ?: spec.modeWriteMap["USB"]
            ?: return false
        sendCommand(transport, cmd)
        return true
    }

    override fun setPtt(transport: CatTransport, transmit: Boolean): Boolean {
        sendCommand(transport, if (transmit) spec.pttOnCmd else spec.pttOffCmd)
        return true
    }

    private fun sendCommand(transport: CatTransport, command: String) {
        val bytes = if (spec.protocol.equals("HEX", ignoreCase = true)) {
            parseHex(command)
        } else {
            command.toByteArray(Charsets.US_ASCII)
        }
        transport.write(bytes, 300)
        if (profile.commandPacingMs > 0) {
            Thread.sleep(profile.commandPacingMs)
        }
    }

    private fun exchangeAscii(transport: CatTransport, command: String): String? {
        transport.flushInput()
        sendCommand(transport, command)
        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + 300L
        while (System.currentTimeMillis() < deadline) {
            val chunk = transport.read(64, 60)
            if (chunk.isNotEmpty()) {
                sb.append(String(chunk, Charsets.US_ASCII))
                if (spec.terminator.isNotEmpty() && sb.contains(spec.terminator)) break
            }
        }
        return sb.toString().takeIf { it.isNotBlank() }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseSpecJson(rawJson: String): DeclarativeRigSpec =
            json.decodeFromString(DeclarativeRigSpec.serializer(), rawJson)

        fun parseHex(hex: String): ByteArray {
            val tokens = hex.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return ByteArray(tokens.size) { i -> tokens[i].toInt(16).toByte() }
        }
    }
}

object BuiltInDeclarativeRigSpecs {
    val QRP_LABS_QMX = DeclarativeRigSpec(
        id = "qrplabs_qmx",
        name = "QRP-Labs QMX / QDX (TS-440/480 ASCII)",
        freqDigits = 11,
        readFreqCmd = "FA;",
        readFreqPrefix = "FA",
        writeFreqTemplate = "FA{FREQ};",
        pttOnCmd = "TX;",
        pttOffCmd = "RX;",
        readModeCmd = "MD;",
        modeWriteMap = mapOf(
            "LSB" to "MD1;",
            "USB" to "MD2;",
            "CW" to "MD3;",
            "USB_DATA" to "MD6;"
        )
    )

    val ELECRAFT_KX = DeclarativeRigSpec(
        id = "elecraft_kx",
        name = "Elecraft KX2 / KX3",
        freqDigits = 11,
        readFreqCmd = "FA;",
        readFreqPrefix = "FA",
        writeFreqTemplate = "FA{FREQ};",
        pttOnCmd = "TX;",
        pttOffCmd = "RX;",
        readModeCmd = "MD;",
        modeWriteMap = mapOf(
            "LSB" to "MD1;",
            "USB" to "MD2;",
            "CW" to "MD3;",
            "FM" to "MD4;",
            "AM" to "MD5;",
            "USB_DATA" to "MD6;"
        )
    )

    fun forProfile(profile: RigProfile): DeclarativeRigSpec {
        return when {
            profile.id.contains("qmx", ignoreCase = true) || profile.id.contains("qdx", ignoreCase = true) -> QRP_LABS_QMX
            profile.id.contains("elecraft", ignoreCase = true) || profile.id.contains("kx", ignoreCase = true) -> ELECRAFT_KX
            else -> QRP_LABS_QMX
        }
    }
}
