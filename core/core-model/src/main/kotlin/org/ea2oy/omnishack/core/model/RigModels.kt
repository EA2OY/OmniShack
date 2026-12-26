package org.ea2oy.omnishack.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class RigModulation {
    USB,
    LSB,
    USB_DATA,
    LSB_DATA,
    CW,
    CW_R,
    RTTY,
    FM,
    FM_DATA,
    AM,
    UNKNOWN
}

@Serializable
enum class RigProtocolFamily {
    ICOM_CIV,
    YAESU_FT817_5BYTE,
    YAESU_ASCII,
    KENWOOD_ASCII,
    JSON_DECLARATIVE,
    HAMLIB_RIGCTLD,
    NONE_VOX
}

@Serializable
enum class PttMethod {
    CAT,
    USB_RTS,
    USB_DTR,
    VOX,
    MANUAL
}

@Serializable
enum class CatTransportType {
    USB_SERIAL,
    BLUETOOTH_SPP,
    BLUETOOTH_LE,
    TCP_RIGCTLD,
    NONE_VOX,
    SIMULATOR
}

@Serializable
data class RigProfile(
    val id: String,
    val name: String,
    val manufacturer: String,
    val model: String,
    val protocolFamily: RigProtocolFamily,
    val transportType: CatTransportType = CatTransportType.USB_SERIAL,
    val baudRate: Int = 115_200,
    val civAddress: Int = 0x94,
    val usbVendorId: Int? = null,
    val usbProductId: Int? = null,
    val usbPortIndex: Int = 0,
    val pttMethod: PttMethod = PttMethod.CAT,
    val supportsNativeDvkCiv: Boolean = false,
    val supportsNativeCwText: Boolean = false,
    val supportsMeters: Boolean = false,
    val commandPacingMs: Long = 10L,
    val rxDelayMs: Int = 15,
    val txLeadMs: Int = 25,
    val totTimeoutSec: Int = 180,
    val saveRestoreState: Boolean = true
)

data class RigTelemetry(
    val connected: Boolean = false,
    val rigName: String = "Sin emisora (Simulador/VOX)",
    val frequencyHz: Long = 14_074_000L,
    val modulation: RigModulation = RigModulation.USB_DATA,
    val isTransmitting: Boolean = false,
    val sMeterRaw: Int = 0, // 0..255
    val swrRaw: Int = 0,    // 0..255
    val alcRaw: Int = 0,    // 0..255
    val rfPowerPercent: Int = 0,
    val splitEnabled: Boolean = false,
    val lastError: String? = null,
    val bandWarning: String? = null
) {
    val currentBand: Band? get() = Band.fromFrequencyHz(frequencyHz)

    /** Guardrail check: warns if user is in LSB during USB-standard digital modes (FT8/FT4/FT2/JS8). */
    val isWrongSidebandForDigital: Boolean
        get() = modulation == RigModulation.LSB || modulation == RigModulation.LSB_DATA
}

object BuiltInRigProfiles {
    val ICOM_IC_7300 = RigProfile(
        id = "icom_ic7300",
        name = "Icom IC-7300 (USB CI-V)",
        manufacturer = "Icom",
        model = "IC-7300",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 115_200,
        civAddress = 0x94,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA60,
        usbPortIndex = 0,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        commandPacingMs = 5L,
        rxDelayMs = 15,
        txLeadMs = 25
    )

    val ICOM_IC_7100 = RigProfile(
        id = "icom_ic7100",
        name = "Icom IC-7100 (CP2105 Port 0 Enhanced)",
        manufacturer = "Icom",
        model = "IC-7100",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 19_200,
        civAddress = 0x88,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA70,
        usbPortIndex = 0, // Port 0 = Enhanced (CI-V); Port 1 = Standard (Keying/GPS)
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        commandPacingMs = 10L,
        rxDelayMs = 15,
        txLeadMs = 25
    )

    val MCHF_UHSDR = RigProfile(
        id = "mchf_uhsdr",
        name = "mcHF / UHSDR / Fénix (USB CDC FT-817)",
        manufacturer = "M0NKA / UHSDR",
        model = "mcHF",
        protocolFamily = RigProtocolFamily.YAESU_FT817_5BYTE,
        baudRate = 38_400,
        usbVendorId = 0x0483,
        usbProductId = 0x5732,
        usbPortIndex = 0,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = false,
        supportsNativeCwText = false,
        supportsMeters = false,
        commandPacingMs = 30L, // Protects STM32 CDC buffer
        rxDelayMs = 30,
        txLeadMs = 35
    )

    val YAESU_FT_710 = RigProfile(
        id = "yaesu_ft710",
        name = "Yaesu FT-710 / FT-991A / FTDX10",
        manufacturer = "Yaesu",
        model = "FT-710",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        commandPacingMs = 15L
    )

    val KENWOOD_QMX = RigProfile(
        id = "kenwood_qmx",
        name = "Kenwood TS-590 / Elecraft / QRP Labs QMX",
        manufacturer = "Kenwood / QRP Labs",
        model = "TS-480 / QMX",
        protocolFamily = RigProtocolFamily.KENWOOD_ASCII,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        commandPacingMs = 15L
    )

    val TCP_RIGCTLD = RigProfile(
        id = "tcp_rigctld",
        name = "Red Wi-Fi / LAN — Hamlib rigctld (TCP :4532)",
        manufacturer = "Hamlib",
        model = "rigctld Network",
        protocolFamily = RigProtocolFamily.HAMLIB_RIGCTLD,
        transportType = CatTransportType.TCP_RIGCTLD,
        baudRate = 0,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        commandPacingMs = 0L
    )

    val SIMULATOR_VOX = RigProfile(
        id = "simulator_vox",
        name = "Modo Simulador / Audio sin CAT (Jack / Mic)",
        manufacturer = "OmniShack",
        model = "Virtual / VOX",
        protocolFamily = RigProtocolFamily.NONE_VOX,
        transportType = CatTransportType.SIMULATOR,
        pttMethod = PttMethod.VOX
    )

    val all: List<RigProfile> = listOf(
        ICOM_IC_7300,
        ICOM_IC_7100,
        MCHF_UHSDR,
        YAESU_FT_710,
        KENWOOD_QMX,
        TCP_RIGCTLD,
        SIMULATOR_VOX
    )
}
