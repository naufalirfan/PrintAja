package com.naufal.printaja

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.UUID

object PrinterHelper {

    // UUID standar Serial Port Profile (SPP) untuk printer thermal Bluetooth
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    const val ACTION_USB_PERMISSION = "com.naufal.printaja.USB_PERMISSION"

    // --- 1. BLUETOOTH THERMAL ---

    @SuppressLint("MissingPermission")
    fun getPairedBluetoothPrinters(context: Context): List<BluetoothDevice> {
        val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) return emptyList()
        return adapter.bondedDevices?.toList() ?: emptyList()
    }

    @SuppressLint("MissingPermission")
    suspend fun printBluetoothEscPos(device: BluetoothDevice, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                socket.connect()
                val out: OutputStream = socket.outputStream
                out.write(buildEscPosBytes(text))
                out.flush()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }

    // --- 2. USB OTG PRINTER ---

    fun getConnectedUsbPrinters(context: Context): List<UsbDevice> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        return usbManager.deviceList.values.toList()
    }

    fun requestUsbPermission(context: Context, device: UsbDevice) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else 0
        val intent = PendingIntent.getBroadcast(context, 0, Intent(ACTION_USB_PERMISSION), flags)
        usbManager.requestPermission(device, intent)
    }

    suspend fun printUsbEscPos(context: Context, device: UsbDevice, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
            if (!usbManager.hasPermission(device)) {
                return@withContext Result.failure(IllegalStateException("Izin USB belum diberikan"))
            }

            try {
                // Cari interface printer (Class 7) atau fallback interface pertama
                val usbInterface = (0 until device.interfaceCount)
                    .map { device.getInterface(it) }
                    .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_PRINTER }
                    ?: device.getInterface(0)

                val endpointOut = (0 until usbInterface.endpointCount)
                    .map { usbInterface.getEndpoint(it) }
                    .firstOrNull {
                        it.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                            it.direction == UsbConstants.USB_DIR_OUT
                    } ?: return@withContext Result.failure(IllegalStateException("Endpoint OUT tidak ditemukan"))

                val connection = usbManager.openDevice(device)
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membuka perangkat USB"))

                connection.claimInterface(usbInterface, true)
                val data = buildEscPosBytes(text)
                val transferred = connection.bulkTransfer(endpointOut, data, data.size, 5000)
                connection.releaseInterface(usbInterface)
                connection.close()

                if (transferred >= 0) Result.success(Unit)
                else Result.failure(IllegalStateException("Transfer USB gagal (code: $transferred)"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // --- 3. GENERATOR BYTE ESC/POS ---

    private fun buildEscPosBytes(body: String): ByteArray {
        val init = byteArrayOf(0x1B, 0x40)                 // ESC @ (Reset printer)
        val alignCenter = byteArrayOf(0x1B, 0x61, 0x01)   // Center
        val alignLeft = byteArrayOf(0x1B, 0x61, 0x00)     // Left
        val boldOn = byteArrayOf(0x1B, 0x45, 0x01)
        val boldOff = byteArrayOf(0x1B, 0x45, 0x00)
        val feedLines = byteArrayOf(0x0A, 0x0A, 0x0A)
        val cutPaper = byteArrayOf(0x1D, 0x56, 0x41, 0x00) // GS V A 0 (Auto-cut jika didukung)

        val header = "PrintAja\n".toByteArray(Charsets.UTF_8)
        val content = "$body\n\n-- PrintAja by Naufal Ganteng --\n".toByteArray(Charsets.UTF_8)

        return init + alignCenter + boldOn + header + boldOff +
            alignLeft + content + feedLines + cutPaper
    }
}
