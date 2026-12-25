package com.captiv.oss

object RootRunner {
    private const val WORK_DIR = "/data/local/tmp/captiv_oss"
    private const val SCRIPT_PATH = "$WORK_DIR/portal_lab.py"
    private const val LOG_PATH = "$WORK_DIR/live.log"
    private const val PID_PATH = "$WORK_DIR/runner.pid"
    private const val KALI_CHROOT = "/data/local/nhsystem/kali-arm64"

    data class ScannedNetwork(
        val ssid: String,
        val bssid: String,
        val channel: String,
        val signal: String
    )

    fun listInterfaces(): List<String> {
        val out = execRoot(
            "ls /sys/class/net 2>/dev/null; [ -d $KALI_CHROOT/sys/class/net ] && ls $KALI_CHROOT/sys/class/net 2>/dev/null"
        )
        val parsed = out.lineSequence()
            .flatMap { it.split(Regex("\\s+")).asSequence() }
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "lo" }
            .distinct()
            .sorted()
            .toList()
        return if (parsed.isEmpty()) listOf("wlan0", "wlan1") else parsed
    }

    fun prepareMonitorMode(iface: String, channel: String): String {
        val safeIface = iface.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val safeChan = channel.replace(Regex("[^0-9]"), "").ifBlank { "6" }
        val cmd = """
            IW=$(command -v iw || [ -x $KALI_CHROOT/usr/sbin/iw ] && echo $KALI_CHROOT/usr/sbin/iw || [ -x $KALI_CHROOT/sbin/iw ] && echo $KALI_CHROOT/sbin/iw)
            IP=$(command -v ip || echo /system/bin/ip)
            if [ -z "$IW" ]; then
                echo "iw not found"
                exit 1
            fi
            $IP link set "$safeIface" down 2>/dev/null || true
            $IW dev "$safeIface" set type monitor 2>&1 || true
            $IP link set "$safeIface" up 2>&1 || true
            $IW dev "$safeIface" set channel "$safeChan" 2>&1 || true
            $IW dev "$safeIface" info 2>&1
        """.trimIndent()
        return execRoot(cmd)
    }

    fun scanNetworks(iface: String): List<ScannedNetwork> {
        val safeIface = iface.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val cmd = """
            IW=$(command -v iw || [ -x $KALI_CHROOT/usr/sbin/iw ] && echo $KALI_CHROOT/usr/sbin/iw || [ -x $KALI_CHROOT/sbin/iw ] && echo $KALI_CHROOT/sbin/iw)
            IP=$(command -v ip || echo /system/bin/ip)
            if [ -n "$IW" ]; then
                $IP link set "$safeIface" up 2>/dev/null || true
                $IW dev "$safeIface" scan 2>/dev/null | awk '
                    /^BSS / { bssid=substr($2,1,17); ssid=""; freq=""; sig="" }
                    /SSID:/ { sub(/.*SSID: /,""); ssid=$0 }
                    /freq:/ { freq=$2 }
                    /signal:/ { sig=$2" "$3 }
                    /^BSS / || END {
                        if (bssid != "" && ssid != "") {
                            ch = (freq >= 2412 && freq <= 2472) ? (freq - 2407) / 5 : (freq == 2484 ? 14 : freq)
                            print ssid "|" bssid "|" ch "|" sig
                        }
                    }
                '
            fi
        """.trimIndent()
        val raw = execRoot(cmd)
        return raw.lineSequence()
            .mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size >= 3) {
                    ScannedNetwork(
                        ssid = parts[0].trim(),
                        bssid = parts[1].trim(),
                        channel = parts[2].trim(),
                        signal = parts.getOrElse(3) { "" }.trim()
                    )
                } else null
            }
            .distinctBy { "${it.ssid}|${it.bssid}" }
            .toList()
    }

    fun startService(
        iface: String,
        template: String,
        ssid: String,
        channel: String,
        handshakePath: String,
        enableInject: Boolean
    ): String {
        fun esc(s: String) = s.replace("'", "'\\''")
        val hsArg = if (handshakePath.isNotBlank()) " --handshake '${esc(handshakePath)}'" else ""
        val injArg = if (enableInject) " --inject" else ""
        val pyArgs = "'${esc(SCRIPT_PATH)}' --non-interactive --iface '${esc(iface)}' --template '${esc(template)}' --ssid '${esc(ssid)}' --channel '${esc(channel)}'$hsArg$injArg"

        val cmd = """
            mkdir -p '$WORK_DIR' && : > '$LOG_PATH'
            PY=""
            for p in /data/local/nhsystem/kali-arm64/usr/bin/python3 /usr/bin/python3 /system/bin/python3 /data/adb/magisk/busybox; do
                if [ -x "$p" ]; then PY="$p"; break; fi
            done
            if [ -z "$PY" ]; then
                echo "python3 binary not found in su PATH or chroot" > '$LOG_PATH'
                exit 1
            fi
            if [ -d '$KALI_CHROOT/usr/bin' ] && [ "$PY" = "/data/local/nhsystem/kali-arm64/usr/bin/python3" ]; then
                nohup chroot '$KALI_CHROOT' /usr/bin/env PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin python3 $pyArgs >> '$LOG_PATH' 2>&1 &
            else
                export PATH=/data/local/nhsystem/kali-arm64/usr/bin:/system/bin:/system/xbin:${'$'}PATH
                nohup "$PY" $pyArgs >> '$LOG_PATH' 2>&1 &
            fi
            echo ${'$'}! > '$PID_PATH'
        """.trimIndent()
        return execRoot(cmd)
    }

    fun stopService(): String = execRoot(
        "if [ -f $PID_PATH ]; then kill -TERM \"\$(cat $PID_PATH)\" 2>/dev/null || true; fi; pkill -f portal_lab.py 2>/dev/null || true; pkill -f hostapd 2>/dev/null || true; pkill -f dnsmasq 2>/dev/null || true"
    )

    fun readLogsTail(lines: Int = 80): String {
        val out = execRoot("if [ -f '$LOG_PATH' ]; then tail -n $lines '$LOG_PATH'; fi")
        return if (out.isBlank()) "Waiting for logs..." else out
    }

    private fun execRoot(command: String): String = try {
        val proc = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().readText()
        proc.waitFor()
        out.trim()
    } catch (e: Exception) {
        "Root error: ${e.message}"
    }
}
