package com.noka.rejoin

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    companion object {
        const val DEFAULT_PKGS = "free.nokaA,free.nokaB,free.nokaC,free.nokaD,free.nokaE,free.nokaF,free.nokaG,free.nokaH"
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val p = getSharedPreferences("cfg", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }

        fun label(t: String) = TextView(this).apply { text = t; setPadding(0, pad / 2, 0, 0) }.also { col.addView(it) }
        fun field(v: String, num: Boolean = false) = EditText(this).apply {
            setText(v); if (num) inputType = InputType.TYPE_CLASS_NUMBER
        }.also { col.addView(it) }

        label("Roblox app packages (comma separated)")
        val pkgs = field(p.getString("pkgs", DEFAULT_PKGS)!!)
        label("Private server / game link (optional)")
        val link = field(p.getString("link", "")!!)
        label("Check every (seconds)")
        val check = field(p.getInt("check", 30).toString(), true)
        label("Force restart every (minutes, 0 = off)")
        val restart = field(p.getInt("restart", 0).toString(), true)
        val auto = CheckBox(this).apply {
            text = "Auto-restart a clone with no game connection (test with Check first)"
            isChecked = p.getBoolean("auto", false)
        }.also { col.addView(it) }
        label("No-connection time before restart (seconds)")
        val noconn = field(p.getInt("noconn", 120).toString(), true)
        val status = TextView(this).apply { setPadding(0, pad, 0, 0) }
        val out = TextView(this).apply { typeface = Typeface.MONOSPACE; textSize = 11f; setPadding(0, pad, 0, 0) }

        fun save() = p.edit()
            .putString("pkgs", pkgs.text.toString())
            .putString("link", link.text.toString())
            .putInt("check", check.text.toString().toIntOrNull() ?: 30)
            .putInt("restart", restart.text.toString().toIntOrNull() ?: 0)
            .putBoolean("auto", auto.isChecked)
            .putInt("noconn", noconn.text.toString().toIntOrNull() ?: 120)
            .apply()

        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }.also { col.addView(it) }

        btn("Setup (grant root)") {
            Thread {
                val ok = Shell.su("id")?.contains("uid=0") == true
                runOnUiThread { status.text = if (ok) "Root OK" else "Root NOT available - enable root on the emulator" }
            }.start()
        }
        btn("Check clones") {
            save()
            out.text = "Checking..."
            val list = pkgs.text.toString().split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }
            Thread {
                val st = Probe.all(list, true)
                val sb = StringBuilder()
                if (st == null) sb.append("Root not available\n") else for (x in st) {
                    if (x.pid == null) sb.append("${x.pkg}: NOT RUNNING\n")
                    else sb.append("${x.pkg}: pid ${x.pid} | game-udp ${x.gameUdp} | udp ${x.udp} | tcp ${x.tcp} | ${x.acts}\n")
                }
                sb.append("\nLog:\n").append(p.getString("log", "")!!.ifBlank { "(empty)" })
                runOnUiThread { out.text = sb.toString() }
            }.start()
        }
        btn("Start") {
            save(); p.edit().putBoolean("on", true).apply()
            val i = Intent(this, RejoinService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            status.text = "Running"
        }
        btn("Stop") {
            p.edit().putBoolean("on", false).apply()
            stopService(Intent(this, RejoinService::class.java))
            status.text = "Stopped"
        }
        col.addView(status)
        col.addView(out)
        setContentView(ScrollView(this).apply { addView(col) })
    }
}
