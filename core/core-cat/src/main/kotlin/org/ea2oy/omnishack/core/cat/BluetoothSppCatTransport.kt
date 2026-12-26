package org.ea2oy.omnishack.core.cat

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Android Bluetooth Classic SPP (RFCOMM) CAT Transport.
 * Works natively with Icom IC-705 Bluetooth CI-V, Yaesu FT-817/857/897 BT CAT dongles,
 * and ESP32/HC-05 wireless CAT interfaces without root.
 */
class BluetoothSppCatTransport(
    private val device: BluetoothDevice,
    private val sppUuid: UUID = STANDARD_SPP_UUID
) : CatTransport {

    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override var isOpen: Boolean = false
        private set

    override val description: String = "BT SPP ${device.address}"

    @SuppressLint("MissingPermission")
    override fun open(baudRate: Int, dataBits: Int, stopBits: Int, parity: Int) {
        val btSock = device.createRfcommSocketToServiceRecord(sppUuid)
        btSock.connect()
        socket = btSock
        input = btSock.inputStream
        output = btSock.outputStream
        isOpen = true
    }

    override fun close() {
        isOpen = false
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    override fun write(data: ByteArray, timeoutMs: Int) {
        val out = output ?: throw IOException("Socket Bluetooth SPP cerrado")
        out.write(data)
        out.flush()
    }

    override fun read(maxBytes: Int, timeoutMs: Int): ByteArray {
        val inp = input ?: return ByteArray(0)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val avail = inp.available()
            if (avail > 0) {
                val toRead = minOf(maxBytes, avail)
                val buf = ByteArray(toRead)
                val n = inp.read(buf)
                return if (n > 0) buf.copyOf(n) else ByteArray(0)
            }
            Thread.sleep(5L)
        }
        return ByteArray(0)
    }

    override fun setDtr(enabled: Boolean) {
        // Not supported over RFCOMM SPP
    }

    override fun setRts(enabled: Boolean) {
        // Not supported over RFCOMM SPP
    }

    override fun flushInput() {
        val inp = input ?: return
        try {
            val avail = inp.available()
            if (avail > 0) inp.skip(avail.toLong())
        } catch (_: Exception) {
        }
    }

    companion object {
        val STANDARD_SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

        @SuppressLint("MissingPermission")
        fun listPairedDevices(adapter: BluetoothAdapter?): List<BluetoothDevice> {
            return runCatching { adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())
        }
    }
}
