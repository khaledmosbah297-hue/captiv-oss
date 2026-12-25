package com.captiv.oss
import java.io.File

object RootRunner {
    private const val WORK_DIR = "/data/local/tmp/captiv_oss"
    private const val SCRIPT_PATH = "$WORK_DIR/portal_lab.py"
    private const val LOG_PATH = "$WORK_DIR/live.log"
    private const val PID_PATH = "$WORK_DIR/runner.pid"

    fun listInterfaces(): List<String> {
        val found = File("/sys/class/net").listFiles()?.map { it.name }?.filter { it != "lo" }?.sorted() ?: emptyList()
        return if (found.isEmpty()) listOf("wlan0", "wlan1") else found
    }

    fun startService(iface: String, template: String, ssid: String, channel: String, handshakePath: String, enableInject: Boolean): String {
        val hsArg = if (handshakePath.isNotBlank()) "--handshake '${handshakePath.replace("'", "")}'" else ""
        val injArg = if (enableInject) "--inject" else ""
        val cmd = "mkdir -p $WORK_DIR && : > $LOG_PATH && nohup python3 $SCRIPT_PATH --non-interactive --iface '${iface.replace("'", "")}' --template '${template.replace("'", "")}' --ssid '${ssid.replace("'", "")}' --channel '${channel.replace("'", "")}' $hsArg $injArg > $LOG_PATH 2>&1 & echo $! > $PID_PATH"
        return execRoot(cmd)
    }

    fun stopService(): String = execRoot("if [ -f $PID_PATH ]; then kill -TERM \"$(cat $PID_PATH)\" 2>/dev/null || true; fi; pkill -f portal_lab.py 2>/dev/null || true; pkill -f hostapd 2>/dev/null || true; pkill -f dnsmasq 2>/dev/null || true")

    fun readLogsTail(lines: Int = 80): String {
        val f = File(LOG_PATH)
        return if (!f.exists()) "لا يوجد سجل بعد..." else f.readLines().takeLast(lines).joinToString("\n")
    }

    private fun execRoot(command: String): String = try {
        val proc = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        out.ifBlank { "تم التنفيذ" }
    } catch (e: Exception) { "خطأ Root: ${e.message}" }
}
