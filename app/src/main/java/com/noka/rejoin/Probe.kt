package com.noka.rejoin

import android.content.Context

data class Status(
    val pkg: String, val pid: Int?, val udp: Int, val gameUdp: Int, val tcp: Int, val acts: String
)

object Probe {
    /** Probes every package as root. Returns null if root is unavailable. */
    fun all(pkgs: List<String>, withActs: Boolean): List<Status>? {
        val net = Shell.su("for f in udp udp6 tcp tcp6; do echo ==\$f; cat /proc/net/\$f; done") ?: return null
        val dump = if (withActs) Shell.su("dumpsys activity activities") ?: "" else ""
        val tables = parseNet(net)
        return pkgs.map { one(it, tables, dump) }
    }

    private fun parseNet(s: String): Map<String, List<List<String>>> {
        val m = HashMap<String, MutableList<List<String>>>()
        var cur = ""
        for (line in s.lines()) {
            val l = line.trim()
            if (l.startsWith("==")) { cur = l.substring(2); m[cur] = ArrayList(); continue }
            if (l.isEmpty() || l.startsWith("sl")) continue
            m[cur]?.add(l.split(Regex("\\s+")))
        }
        return m
    }

    private fun one(pkg: String, t: Map<String, List<List<String>>>, dump: String): Status {
        val out = Shell.su("pidof $pkg || ps -A -o PID,NAME | grep -w $pkg | grep -v grep") ?: ""
        val pid = out.trim().split(Regex("\\s+")).firstOrNull()?.toIntOrNull()
            ?: return Status(pkg, null, 0, 0, 0, "")
        val uid = Shell.su("stat -c %u /proc/$pid")?.trim() ?: ""
        var udp = 0; var game = 0; var tcp = 0
        for (name in listOf("udp", "udp6")) for (r in t[name].orEmpty()) {
            if (r.size > 7 && r[7] == uid) {
                udp++
                val port = r[2].substringAfter(':', "0").toIntOrNull(16) ?: 0
                if (port != 0 && port != 443 && port != 53) game++
            }
        }
        for (name in listOf("tcp", "tcp6")) for (r in t[name].orEmpty())
            if (r.size > 7 && r[7] == uid && r[3] == "01") tcp++
        val acts = Regex("ActivityRecord\\{[0-9a-f]+ u\\d+ " + Regex.escape(pkg) + "/([^\\s}]+)")
            .findAll(dump).map { it.groupValues[1].substringAfterLast('.') }.distinct().take(2).joinToString(",")
        return Status(pkg, pid, udp, game, tcp, acts)
    }

    fun log(c: Context, msg: String) {
        val p = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val t = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        val lines = (p.getString("log", "")!!.lines().filter { it.isNotBlank() } + "$t $msg").takeLast(25)
        p.edit().putString("log", lines.joinToString("\n")).apply()
    }
}
