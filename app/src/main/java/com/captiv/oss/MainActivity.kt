package com.captiv.oss
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CaptivScreen() }
    }
}

@Composable
fun CaptivScreen() {
    val templates = listOf("we", "we_fiber", "vodafone", "orange", "orange_livebox", "etisalat", "zte", "zain", "mobily", "stc", "huawei", "settings_renew", "free_carriers", "update_download")
    val interfaces = remember { RootRunner.listInterfaces() }
    var selectedIface by remember { mutableStateOf(interfaces.firstOrNull { it != "wlan0" } ?: interfaces.first()) }
    var selectedTemplate by remember { mutableStateOf("we") }
    var ssid by remember { mutableStateOf("TestNetwork") }
    var channel by remember { mutableStateOf("6") }
    var handshakePath by remember { mutableStateOf("") }
    var enableInject by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf("Ready") }
    var logs by remember { mutableStateOf("") }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? -> uri?.let { handshakePath = it.path ?: it.toString() } }

    LaunchedEffect(Unit) {
        while (true) {
            logs = RootRunner.readLogsTail(60)
            delay(1200)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF0B0F14)).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("CaptivOSS", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
        Text("Status: $statusText", color = Color(0xFF22C55E))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { statusText = RootRunner.startService(selectedIface, selectedTemplate, ssid, channel, handshakePath, enableInject) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)), modifier = Modifier.weight(1f)) { Text("START") }
            Button(onClick = { statusText = RootRunner.stopService() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)), modifier = Modifier.weight(1f)) { Text("STOP") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            interfaces.forEach { iface -> FilterChip(selected = selectedIface == iface, onClick = { selectedIface = iface }, label = { Text(iface) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            templates.forEach { tpl -> FilterChip(selected = selectedTemplate == tpl, onClick = { selectedTemplate = tpl }, label = { Text(tpl) }) }
        }
        OutlinedTextField(value = ssid, onValueChange = { ssid = it }, label = { Text("SSID") }, singleLine = true)
        OutlinedTextField(value = channel, onValueChange = { channel = it }, label = { Text("Channel") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { filePicker.launch("*/*") }) { Text("Pick Handshake") }
            Switch(checked = enableInject, onCheckedChange = { enableInject = it })
        }
        if (handshakePath.isNotBlank()) Text("HS: $handshakePath", color = Color(0xFF38BDF8), style = MaterialTheme.typography.bodySmall)
        Box(modifier = Modifier.fillMaxWidth().height(240.dp).background(Color(0xFF111827)).padding(10.dp)) {
            Text(logs, color = Color(0xFFE2E8F0), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }
}
