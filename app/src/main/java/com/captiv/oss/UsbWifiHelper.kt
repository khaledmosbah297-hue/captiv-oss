package com.captiv.oss

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build

object UsbWifiHelper {
    const val ACTION_USB_PERMISSION = "com.captiv.oss.USB_PERMISSION"

    data class UsbDongleInfo(
        val name: String,
        val vendorId: Int,
        val productId: Int,
        val deviceName: String,
        val hasPermission: Boolean,
        val device: UsbDevice
    )

    fun listUsbDevices(context: Context): List<UsbDongleInfo> {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        return manager.deviceList.values.map { dev ->
            val label = dev.productName?.takeIf { it.isNotBlank() }
                ?: "USB ${dev.vendorId}:${dev.productId}"
            UsbDongleInfo(
                name = label,
                vendorId = dev.vendorId,
                productId = dev.productId,
                deviceName = dev.deviceName,
                hasPermission = manager.hasPermission(dev),
                device = dev
            )
        }
    }

    fun requestPermission(context: Context, device: UsbDevice) {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val intent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
            flags
        )
        manager.requestPermission(device, intent)
    }
}
