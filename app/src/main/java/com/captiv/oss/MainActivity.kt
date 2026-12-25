package com.captiv.oss

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CaptivScreen()
                }
            }
        }
    }
}

@Composable
fun CaptivScreen() {
    val context = LocalContext.current

    var interfaces by remember { mutableStateOf(RootRunner.listInterfaces()) }
    var selectedIface by remember { mutableStateOf(interfaces.firstOrNull() ?: "wlan0") }

    val templates = listOf("we", "we_fiber", "vodafone", "orange", "orange_livebox", "etisalat", "zte")
    var selectedTemplate by remember { mutableStateOf(templates.first()) }

    var ssid by remember { mutableStateOf("TestNetwork") }
    var channel by remember { mutableStateOf("6") }
    var handshakePath by remember { mutableStateOf("") }
    var selectedBssid by remember { mutableStateOf("") }
    var scannedNetworks by remember { mutableStateOf(emptyList<RootRunner.ScannedNetwork>()) }
    var isScanning by remember { mutableStateOf(false) }
    var selectedBssid by remember { mutableStateOf("") }
    var deauthActive by remember { mutableStateOf(false) }
    var injectConcurrent by remember { mutableStateOf(false) }

    var statusText by remember { mutableStateOf("Ready") }
    var logsText by remember { mutableStateOf("في انتظار السجل...") }
    var usbDevices by remember { mutableStateOf(UsbWifiHelper.listUsbDevices(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                usbDevices = UsbWifiHelper.listUsbDevices(ctx)
                interfaces = RootRunner.listInterfaces()
                if (intent.action == UsbWifiHelper.ACTION_USB_PERMISSION) {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    statusText = if (granted) "تم منح إذن USB" else "تم رفض إذن USB"
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(UsbWifiHelper.ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            context.unregisterReceiver(receiver)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("CaptivOSS", style = MaterialTheme.typography.headlineMedium)
        Text("Status: $statusText", color = MaterialTheme.colorScheme.primary)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    statusText = "Running..."
                    val out = RootRunner.startService(
                        iface = selectedIface,
                        template = selectedTemplate,
                        ssid = ssid.ifBlank { "TestNetwork" },
                        channel = channel.ifBlank { "6" },
                        handshakePath = handshakePath,
                        enableInject = injectConcurrent
                    )
                    logsText = if (out.isBlank()) RootRunner.readLogsTail() else "$out\n${RootRunner.readLogsTail()}"
                },
                modifier = Modifier.weight(1f)
            ) { Text("START") }

            Button(
                onClick = {
                    statusText = "Stopped"
                    logsText = RootRunner.stopService().ifBlank { "Stopped" }
                },
                modifier = Modifier.weight(1f)
            ) { Text("STOP") }
        }

        Text("USB Devices (Host)")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (usbDevices.isEmpty()) {
                FilterChip(
                    selected = false,
                    onClick = { usbDevices = UsbWifiHelper.listUsbDevices(context) },
                    label = { Text("No USB (Refresh)") }
                )
            } else {
                usbDevices.forEach { dongle ->
                    val tag = if (dongle.hasPermission) "OK" else "Request"
                    FilterChip(
                        selected = dongle.hasPermission,
                        onClick = {
                            if (!dongle.hasPermission) {
                                UsbWifiHelper.requestPermission(context, dongle.device)
                            } else {
                                statusText = "USB Ready: ${dongle.name} (${dongle.vendorId}:${dongle.productId})"
                            }
                        },
                        label = { Text("${dongle.name} [$tag]") }
                    )
                }
            }
        }

        Text("Interfaces")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            interfaces.forEach { iface ->
                FilterChip(
                    selected = selectedIface == iface,
                    onClick = { selectedIface = iface },
                    label = { Text(iface) }
                )
            }
        }

        Text("Templates")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            templates.forEach { tpl ->
                FilterChip(
                    selected = selectedTemplate == tpl,
                    onClick = { selectedTemplate = tpl },
                    label = { Text(tpl) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                isScanning = true
                                statusText = "Scanning..."
                                scannedNetworks = RootRunner.scanNetworks(selectedIface)
                                statusText = "Found ${scannedNetworks.size} networks"
                                isScanning = false
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isScanning) "Scanning..." else "Scan Wi-Fi") }
                    }
                    if (scannedNetworks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            scannedNetworks.forEach { net ->
                                OutlinedCard(
                                    onClick = {
                                        ssid = net.ssid
                                        channel = net.channel
                                        selectedBssid = net.bssid
                                        statusText = "Selected ${net.ssid} (${net.bssid})"
                                    }
                                ) {
                                    Text("${net.ssid} | CH ${net.channel} | ${net.signal}", modifier = Modifier.padding(10.dp))
                                }
                            }
                        }
                    }
                    OutlinedTextField(
            value = ssid,
            onValueChange = { ssid = it },
            label = { Text("SSID") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = channel,
            onValueChange = { channel = it },
            label = { Text("Channel") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = handshakePath,
            onValueChange = { handshakePath = it },
            label = { Text("Handshake path (optional)") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Concurrent Injection", modifier = Modifier.weight(1f))
            Switch(checked = injectConcurrent, onCheckedChange = { injectConcurrent = it })
        }

        Button(
            onClick = { logsText = RootRunner.readLogsTail() },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Refresh Logs & USB") }

        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp)
        ) {
            Text(
                text = logsText,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
