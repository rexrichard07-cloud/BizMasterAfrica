package com.example.util

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.example.data.local.SavedPrinterEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

data class DiscoveredPrinter(
    val name: String,
    val address: String,
    val connectionType: String // BLUETOOTH, USB, ANDROID_PRINT
)

object ReceiptPrinterManager {
    // Standard SPP UUID for Bluetooth ESC/POS thermal receipt printers
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun discoverBluetoothPrinters(context: Context): Result<List<DiscoveredPrinter>> {
        return runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ?: return@runCatching emptyList()
            val adapter = bm.adapter ?: return@runCatching emptyList()
            if (!adapter.isEnabled) {
                throw IllegalStateException("Bluetooth is turned off. Enable Bluetooth to discover paired printers.")
            }
            adapter.bondedDevices.orEmpty().map { device ->
                DiscoveredPrinter(
                    name = device.name?.ifBlank { "Bluetooth Printer" } ?: "Bluetooth Printer",
                    address = device.address,
                    connectionType = "BLUETOOTH"
                )
            }
        }
    }

    fun discoverUsbPrinters(context: Context): List<DiscoveredPrinter> {
        val um = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return um.deviceList.values.map { device ->
            val label = buildString {
                append(device.manufacturerName ?: "USB")
                append(" ")
                append(device.productName ?: "Printer (${device.vendorId}:${device.productId})")
            }.trim()
            DiscoveredPrinter(
                name = label,
                address = device.deviceName,
                connectionType = "USB"
            )
        }
    }

    fun buildEscPosBytes(receiptText: String): ByteArray {
        val out = ByteArrayOutputStream()
        // ESC @ (Initialize printer)
        out.write(byteArrayOf(0x1B, 0x40))
        // Line spacing & UTF-8 / ASCII safe fallback
        val sanitized = receiptText
            .replace("·", "-")
            .replace("•", "*")
            .replace("—", "-")
            .replace("–", "-")
            .replace("₦", "NGN ")
            .replace("₵", "GHS ")
            .replace("€", "EUR ")
            .replace("£", "GBP ")
        out.write(sanitized.toByteArray(Charsets.UTF_8))
        // Feed 4 lines & partial cut (GS V 66 0)
        out.write(byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A, 0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    @SuppressLint("MissingPermission")
    suspend fun printViaBluetooth(
        context: Context,
        macAddress: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                ?: throw IllegalStateException("Bluetooth is not supported on this device.")
            val adapter = bm.adapter
                ?: throw IllegalStateException("Bluetooth adapter unavailable.")
            if (!adapter.isEnabled) {
                throw IllegalStateException("Bluetooth is turned off. Turn it on and retry.")
            }
            val device = adapter.getRemoteDevice(macAddress)
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                adapter.cancelDiscovery()
                socket.connect()
                val bytes = buildEscPosBytes(receiptText)
                socket.outputStream.write(bytes)
                socket.outputStream.flush()
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    suspend fun printViaWifi(
        hostPort: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val parts = hostPort.trim().split(":")
            val host = parts[0].trim()
            val port = parts.getOrNull(1)?.toIntOrNull() ?: 9100
            if (host.isBlank()) throw IllegalArgumentException("Invalid printer IP address.")
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(host, port), 4000)
                socket.soTimeout = 4000
                val bytes = buildEscPosBytes(receiptText)
                socket.getOutputStream().write(bytes)
                socket.getOutputStream().flush()
            } finally {
                runCatching { socket.close() }
            }
        }
    }

    fun printViaAndroidPrintManager(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray,
        paperWidthMm: Int = 58
    ): Result<Unit> {
        return runCatching {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: throw IllegalStateException("Android Print Service is unavailable on this device.")

            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes?,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder("$jobName.pdf")
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(1)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor?,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback?
                ) {
                    try {
                        destination?.fileDescriptor?.let { fd ->
                            FileOutputStream(fd).use { out ->
                                out.write(pdfBytes)
                                out.flush()
                            }
                        }
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            }

            val mediaSize = if (paperWidthMm == 80) {
                PrintAttributes.MediaSize("THERMAL_80MM", "Thermal 80mm", 3150, 11800)
            } else {
                PrintAttributes.MediaSize("THERMAL_58MM", "Thermal 58mm", 2280, 11800)
            }
            val attrs = PrintAttributes.Builder()
                .setMediaSize(mediaSize)
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()

            printManager.print(jobName, adapter, attrs)
        }
    }

    suspend fun printToSavedPrinter(
        context: Context,
        printer: SavedPrinterEntity,
        receiptText: String,
        pdfBytes: ByteArray,
        jobName: String
    ): Result<Unit> {
        return when (printer.connectionType) {
            "BLUETOOTH" -> printViaBluetooth(context, printer.address, receiptText)
            "WIFI" -> printViaWifi(printer.address, receiptText)
            "ANDROID_PRINT" -> printViaAndroidPrintManager(context, jobName, pdfBytes, printer.paperWidthMm)
            "USB" -> printViaUsbBulk(context, printer.address, receiptText)
            else -> printViaAndroidPrintManager(context, jobName, pdfBytes, printer.paperWidthMm)
        }
    }

    private suspend fun printViaUsbBulk(
        context: Context,
        deviceName: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val um = context.getSystemService(Context.USB_SERVICE) as? UsbManager
                ?: throw IllegalStateException("USB host not supported on this device.")
            val device = um.deviceList[deviceName]
                ?: throw IllegalStateException("USB printer is disconnected. Reconnect the cable and retry.")
            if (!um.hasPermission(device)) {
                throw IllegalStateException("USB permission not granted yet. Use Android System Print or reconnect the printer.")
            }
            val connection = um.openDevice(device)
                ?: throw IllegalStateException("Could not open USB printer connection.")
            try {
                val iface = (0 until device.interfaceCount).map { device.getInterface(it) }.firstOrNull()
                    ?: throw IllegalStateException("No printable USB interface found.")
                connection.claimInterface(iface, true)
                val outEndpoint = (0 until iface.endpointCount)
                    .map { iface.getEndpoint(it) }
                    .firstOrNull { it.direction == android.hardware.usb.UsbConstants.USB_DIR_OUT }
                    ?: throw IllegalStateException("USB printer output endpoint unavailable.")
                val bytes = buildEscPosBytes(receiptText)
                val sent = connection.bulkTransfer(outEndpoint, bytes, bytes.size, 4000)
                if (sent < 0) throw IllegalStateException("Failed sending data to USB printer.")
            } finally {
                connection.close()
            }
        }
    }
}
