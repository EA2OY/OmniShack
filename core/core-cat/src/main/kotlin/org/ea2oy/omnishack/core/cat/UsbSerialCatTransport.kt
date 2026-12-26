package org.ea2oy.omnishack.core.cat

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.CdcAcmSerialDriver
import com.hoho.android.usbserial.driver.ProbeTable
import com.hoho.android.usbserial.driver.UsbSerialDriver
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import java.io.IOException

data class DiscoveredUsbSerialPort(
    val device: UsbDevice,
    val driver: UsbSerialDriver,
    val vendorId: Int,
    val productId: Int,
    val portIndex: Int,
    val totalPorts: Int,
    val driverName: String,
    val displayLabel: String
) {
    fun createTransport(usbManager: UsbManager): UsbSerialCatTransport =
        UsbSerialCatTransport(usbManager, driver, portIndex)
}

/**
 * Rootless Android USB-Serial CAT transport with:
 * - Custom ProbeTable registering mcHF (STM32 UHSDR 0x0483:0x5732) as CDC-ACM
 * - Explicit dual-port exposure for IC-7100 CP2105 (Port 0 Enhanced vs Port 1 Standard)
 * - Compound USB safety guard: never resets compound audio+serial devices (protects snd-usb-audio)
 * - Immediate DTR=false & RTS=false on open so IC-7300 / generic interfaces never lock in TX.
 */
class UsbSerialCatTransport(
    private val usbManager: UsbManager,
    private val driver: UsbSerialDriver,
    private val portIndex: Int = 0
) : CatTransport {

    private var port: UsbSerialPort? = null
    override var isOpen: Boolean = false
        private set

    override val description: String
        get() = "USB ${String.format("%04X:%04X", driver.device.vendorId, driver.device.productId)} [Port $portIndex]"

    override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {
        val device = driver.device
        // Safety guard for compound USB devices (mcHF, IC-705, QMX): ensure CDC interfaces exist without touching UAC1
        if (isCompoundAudioDevice(device) && !hasSerialClassInterface(device)) {
            throw IOException("Dispositivo USB compuesto sin interfaz serie CDC válida (audio protegido).")
        }

        val connection = usbManager.openDevice(device)
            ?: throw IOException("Permiso USB denegado o dispositivo desconectado: $description")

        val selectedPort = driver.ports.getOrElse(portIndex) {
            connection.close()
            throw IOException("Puerto USB índice $portIndex no disponible (total=${driver.ports.size})")
        }
        try {
            selectedPort.open(connection)
            selectedPort.setParameters(baudRate, dataBits, stopBits, parity)
        } catch (e: Exception) {
            try { selectedPort.close() } catch (_: Exception) {}
            try { connection.close() } catch (_: Exception) {}
            throw e
        }

        // CRITICAL SAFETY (HARDWARE-AND-AUDIO-SPEC §1.1): deassert DTR/RTS immediately to avoid TX lock-on
        try {
            selectedPort.dtr = false
            selectedPort.rts = false
        } catch (_: UnsupportedOperationException) {
            // Some minimal CDC chips omit modem control lines
        }

        port = selectedPort
        isOpen = true
    }

    override fun close() {
        val p = port
        port = null
        isOpen = false
        if (p != null) {
            try {
                p.dtr = false
                p.rts = false
            } catch (_: Exception) {
            }
            try {
                p.close()
            } catch (_: Exception) {
            }
        }
    }

    override fun write(data: ByteArray, timeoutMs: Int) {
        val p = port ?: throw IOException("Puerto serie cerrado")
        p.write(data, timeoutMs)
    }

    override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
        val p = port ?: return ByteArray(0)
        val buf = ByteArray(maxBytes)
        val n = p.read(buf, timeoutMs)
        return if (n > 0) buf.copyOf(n) else ByteArray(0)
    }

    override fun setDtr(enabled: Boolean) {
        port?.dtr = enabled
    }

    override fun setRts(enabled: Boolean) {
        port?.rts = enabled
    }

    override fun flushInput() {
        val p = port ?: return
        val scratch = ByteArray(256)
        repeat(4) {
            try {
                val n = p.read(scratch, 15)
                if (n <= 0) return
            } catch (_: Exception) {
                return
            }
        }
    }

    companion object {
        const val VID_STM32 = 0x0483
        const val PID_MCHF_UHSDR = 0x5732
        const val PID_NANOVNA_CDC = 0x5740
        const val VID_SILABS = 0x10C4
        const val PID_CP2102 = 0xEA60
        const val PID_CP2105_DUAL = 0xEA70
        const val VID_ICOM = 0x0C26
        const val PID_ICOM_705 = 0x0036
        const val PID_ICOM_9700 = 0x0029
        const val PID_ICOM_7610 = 0x0020
        const val VID_WCH = 0x1A86
        const val PID_CH9102 = 0x55D4
        const val PID_CH342 = 0x55D2

        fun buildProber(): UsbSerialProber {
            val customTable = ProbeTable()
            customTable.addProduct(VID_STM32, PID_MCHF_UHSDR, CdcAcmSerialDriver::class.java)
            customTable.addProduct(VID_ICOM, PID_ICOM_705, CdcAcmSerialDriver::class.java)
            customTable.addProduct(VID_ICOM, PID_ICOM_9700, CdcAcmSerialDriver::class.java)
            customTable.addProduct(VID_ICOM, PID_ICOM_7610, CdcAcmSerialDriver::class.java)
            customTable.addProduct(VID_WCH, PID_CH9102, CdcAcmSerialDriver::class.java)
            customTable.addProduct(VID_WCH, PID_CH342, CdcAcmSerialDriver::class.java)
            return UsbSerialProber(customTable)
        }

        fun discoverAllPorts(usbManager: UsbManager): List<DiscoveredUsbSerialPort> {
            val drivers = mutableListOf<UsbSerialDriver>()
            val defaultDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)
            drivers.addAll(defaultDrivers)

            val customDrivers = buildProber().findAllDrivers(usbManager)
            for (cd in customDrivers) {
                if (drivers.none { it.device.deviceId == cd.device.deviceId }) {
                    drivers.add(cd)
                }
            }

            return drivers.flatMap { drv ->
                val dev = drv.device
                val total = drv.ports.size
                drv.ports.indices.map { idx ->
                    val roleHint = when {
                        dev.vendorId == VID_SILABS && dev.productId == PID_CP2105_DUAL && idx == 0 ->
                            "CP2105 Port 0 (Enhanced CAT: Icom/Yaesu)"
                        dev.vendorId == VID_SILABS && dev.productId == PID_CP2105_DUAL && idx == 1 ->
                            "CP2105 Port 1 (Standard Keying/Aux)"
                        dev.vendorId == VID_SILABS && dev.productId == PID_CP2102 ->
                            "CP2102 (Icom / Yaesu / Xiegu / DigiRig)"
                        dev.vendorId == VID_ICOM ->
                            "Icom USB Nativo (${String.format("%04X", dev.productId)}) [Port $idx]"
                        dev.vendorId == VID_STM32 && dev.productId == PID_MCHF_UHSDR ->
                            "mcHF / UHSDR STM32 CDC"
                        else -> "${dev.productName ?: drv.javaClass.simpleName} [Port $idx]"
                    }
                    DiscoveredUsbSerialPort(
                        device = dev,
                        driver = drv,
                        vendorId = dev.vendorId,
                        productId = dev.productId,
                        portIndex = idx,
                        totalPorts = total,
                        driverName = drv.javaClass.simpleName,
                        displayLabel = roleHint
                    )
                }
            }
        }

        fun isCompoundAudioDevice(device: UsbDevice): Boolean {
            for (i in 0 until device.interfaceCount) {
                if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_AUDIO) {
                    return true
                }
            }
            return false
        }

        fun hasSerialClassInterface(device: UsbDevice): Boolean {
            for (i in 0 until device.interfaceCount) {
                val cls = device.getInterface(i).interfaceClass
                if (cls == UsbConstants.USB_CLASS_COMM ||
                    cls == UsbConstants.USB_CLASS_CDC_DATA ||
                    cls == UsbConstants.USB_CLASS_VENDOR_SPEC
                ) {
                    return true
                }
            }
            return false
        }
    }
}
