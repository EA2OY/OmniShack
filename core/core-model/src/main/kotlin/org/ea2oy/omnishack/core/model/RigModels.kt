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
enum class RigAgcMode(val label: String) {
    FAST("FAST"),
    MID("MID"),
    SLOW("SLOW")
}

@Serializable
data class RigExtendedControlState(
    val rfPowerPercent: Int = 50,
    val afGainPercent: Int = 40,
    val rfGainPercent: Int = 100,
    val micGainPercent: Int = 45,
    val preampLevel: Int = 0, // 0=OFF, 1=P.AMP1, 2=P.AMP2
    val attenuatorOn: Boolean = false,
    val ipPlusOn: Boolean = false,
    val agcMode: RigAgcMode = RigAgcMode.MID,
    val nbOn: Boolean = false,
    val nrOn: Boolean = false,
    val nrLevel: Int = 4, // 0..15
    val autoNotchOn: Boolean = false,
    val compOn: Boolean = false,
    val voxOn: Boolean = false,
    val splitOn: Boolean = false,
    val filterIndex1To3: Int = 1,
    val scopeOutputEnabled: Boolean = false,
    val scopeCenterMode: Boolean = true,
    val scopeSpanKhz: Int = 50,
    val atuTuning: Boolean = false
)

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
    val supportsRfScopeCiv: Boolean = false,
    val supportsSeparateAudio: Boolean = false,
    val supportsExtendedControls: Boolean = false,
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
    val compRaw: Int = 0,   // 0..255
    val vdVolts: Float = 13.8f,
    val idAmps: Float = 0.0f,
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
    // ================= ICOM =================
    val ICOM_IC_7300 = RigProfile(
        id = "icom_ic7300",
        name = "Icom IC-7300 MK1 (USB CI-V + Scope 0x27 · Turbo Mod)",
        manufacturer = "Icom",
        model = "IC-7300 MK1",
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
        supportsRfScopeCiv = true,
        supportsExtendedControls = true,
        commandPacingMs = 5L,
        rxDelayMs = 15,
        txLeadMs = 25
    )

    val ICOM_IC_7300_MK2 = RigProfile(
        id = "icom_ic7300_mk2",
        name = "Icom IC-7300 MK2 (USB / Ethernet LAN Native)",
        manufacturer = "Icom",
        model = "IC-7300 MK2",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 115_200,
        civAddress = 0x94,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA60,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        supportsRfScopeCiv = true,
        supportsExtendedControls = true,
        commandPacingMs = 4L
    )

    val ICOM_IC_705 = RigProfile(
        id = "icom_ic705",
        name = "Icom IC-705 (USB / Wi-Fi / BT SPP + Scope 0x27)",
        manufacturer = "Icom",
        model = "IC-705",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 115_200,
        civAddress = 0xA4,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        supportsRfScopeCiv = true,
        supportsExtendedControls = true,
        commandPacingMs = 5L
    )

    val ICOM_IC_7100 = RigProfile(
        id = "icom_ic7100",
        name = "Icom IC-7100 (CP2105 Port 0 Enhanced · HF/VHF/UHF)",
        manufacturer = "Icom",
        model = "IC-7100",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 19_200,
        civAddress = 0x88,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA70,
        usbPortIndex = 0,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        supportsExtendedControls = true,
        commandPacingMs = 10L
    )

    val ICOM_IC_7610 = RigProfile(
        id = "icom_ic7610",
        name = "Icom IC-7610 / IC-7110 (CI-V 0x98 · LAN/USB Scope)",
        manufacturer = "Icom",
        model = "IC-7610 / IC-7110",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 115_200,
        civAddress = 0x98,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        supportsRfScopeCiv = true,
        supportsExtendedControls = true,
        commandPacingMs = 5L
    )

    val ICOM_IC_9700 = RigProfile(
        id = "icom_ic9700",
        name = "Icom IC-9700 (CI-V 0xA2 · VHF/UHF/1.2GHz Satélite + Scope)",
        manufacturer = "Icom",
        model = "IC-9700",
        protocolFamily = RigProtocolFamily.ICOM_CIV,
        baudRate = 115_200,
        civAddress = 0xA2,
        pttMethod = PttMethod.CAT,
        supportsNativeDvkCiv = true,
        supportsNativeCwText = true,
        supportsMeters = true,
        supportsRfScopeCiv = true,
        supportsExtendedControls = true,
        commandPacingMs = 5L
    )

    // Backwards-compatible alias
    val ICOM_IC_7110: RigProfile get() = ICOM_IC_7610

    // ================= YAESU MODERNOS =================
    val YAESU_FTX_1 = RigProfile(
        id = "yaesu_ftx1",
        name = "Yaesu FTX-1F / FTX-1 Optima (USB Dual UART + Audio)",
        manufacturer = "Yaesu",
        model = "FTX-1",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsExtendedControls = true,
        commandPacingMs = 10L
    )

    val YAESU_FT_710 = RigProfile(
        id = "yaesu_ft710",
        name = "Yaesu FT-710 AESS / Field (CP2105 Dual UART + USB Audio)",
        manufacturer = "Yaesu",
        model = "FT-710",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA70,
        usbPortIndex = 0,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsExtendedControls = true,
        commandPacingMs = 12L
    )

    val YAESU_FTDX10_101 = RigProfile(
        id = "yaesu_ftdx10_101",
        name = "Yaesu FTDX10 / FTDX101D / FTDX101MP (USB CAT + Audio)",
        manufacturer = "Yaesu",
        model = "FTDX10 / FTDX101",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA70,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsExtendedControls = true,
        commandPacingMs = 12L
    )

    val YAESU_FT_991A = RigProfile(
        id = "yaesu_ft991a",
        name = "Yaesu FT-991 / FT-991A (CP2105 HF/VHF/UHF + USB Audio)",
        manufacturer = "Yaesu",
        model = "FT-991A",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA70,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsExtendedControls = true,
        commandPacingMs = 12L
    )

    val YAESU_FT_891 = RigProfile(
        id = "yaesu_ft891",
        name = "Yaesu FT-891 (USB CAT + Audio Separado SCU-17/Hub/Jack)",
        manufacturer = "Yaesu",
        model = "FT-891",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        usbVendorId = 0x10C4,
        usbProductId = 0xEA70,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsSeparateAudio = true,
        supportsExtendedControls = true,
        commandPacingMs = 15L
    )

    val YAESU_CLASSIC_ASCII = RigProfile(
        id = "yaesu_classic_ascii",
        name = "Yaesu FTDX3000 / FTDX1200 / FT-450D / FT-950 / FT-2000 (Audio Separado)",
        manufacturer = "Yaesu",
        model = "FT-450D / 950 / 1200 / 2000 / 3000",
        protocolFamily = RigProtocolFamily.YAESU_ASCII,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsSeparateAudio = true,
        supportsExtendedControls = true,
        commandPacingMs = 20L
    )

    // ================= YAESU VETERANOS (5-BYTE BINARIO + AUDIO SEPARADO) =================
    val YAESU_FT_817_818 = RigProfile(
        id = "yaesu_ft817_818",
        name = "Yaesu FT-817 / FT-817ND / FT-818ND (5-Byte CAT + Audio Separado)",
        manufacturer = "Yaesu",
        model = "FT-817 / 818",
        protocolFamily = RigProtocolFamily.YAESU_FT817_5BYTE,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsSeparateAudio = true,
        commandPacingMs = 25L
    )

    val YAESU_FT_857_897 = RigProfile(
        id = "yaesu_ft857_897",
        name = "Yaesu FT-857D / FT-897D / FT-100D / FT-847 (5-Byte + Audio Separado)",
        manufacturer = "Yaesu",
        model = "FT-857D / 897D / 847",
        protocolFamily = RigProtocolFamily.YAESU_FT817_5BYTE,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsSeparateAudio = true,
        commandPacingMs = 25L
    )

    // ================= MCHF / KENWOOD / RED / SIMULADOR =================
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
        commandPacingMs = 30L,
        rxDelayMs = 30,
        txLeadMs = 35
    )

    val KENWOOD_QMX = RigProfile(
        id = "kenwood_ts_series",
        name = "Kenwood TS-590 / TS-890 / TS-990 (ASCII CAT)",
        manufacturer = "Kenwood",
        model = "TS-590 / TS-890 / TS-990",
        protocolFamily = RigProtocolFamily.KENWOOD_ASCII,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsMeters = true,
        supportsExtendedControls = true,
        commandPacingMs = 15L
    )

    val QRP_LABS_QMX = RigProfile(
        id = "qrp_qmx_elecraft",
        name = "QRP Labs QMX / Elecraft KX2·KX3 / (tr)uSDX (TX; CAT)",
        manufacturer = "QRP Labs / Elecraft",
        model = "QMX / KX3 / (tr)uSDX",
        protocolFamily = RigProtocolFamily.KENWOOD_ASCII,
        baudRate = 38_400,
        pttMethod = PttMethod.CAT,
        supportsMeters = false,
        supportsExtendedControls = false,
        commandPacingMs = 20L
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
        pttMethod = PttMethod.VOX,
        supportsRfScopeCiv = true,
        supportsExtendedControls = true
    )

    val all: List<RigProfile> = listOf(
        ICOM_IC_7300,
        ICOM_IC_7300_MK2,
        ICOM_IC_705,
        ICOM_IC_7100,
        ICOM_IC_7610,
        ICOM_IC_9700,
        YAESU_FTX_1,
        YAESU_FT_710,
        YAESU_FTDX10_101,
        YAESU_FT_991A,
        YAESU_FT_891,
        YAESU_CLASSIC_ASCII,
        YAESU_FT_817_818,
        YAESU_FT_857_897,
        MCHF_UHSDR,
        KENWOOD_QMX,
        QRP_LABS_QMX,
        TCP_RIGCTLD,
        SIMULATOR_VOX
    )
}
