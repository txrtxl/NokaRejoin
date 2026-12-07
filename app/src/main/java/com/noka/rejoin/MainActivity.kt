package com.noka.rejoin

import android.app.Activity
import android.content.Intent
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
        val status = TextView(this).apply { setPadding(0, pad, 0, 0) }

        fun save() = p.edit()
            .putString("pkgs", pkgs.text.toString())
            .putString("link", link.text.toString())
            .putInt("check", check.text.toString().toIntOrNull() ?: 30)
            .putInt("restart", restart.text.toString().toIntOrNull() ?: 0)
            .apply()

        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }.also { col.addView(it) }

        btn("Setup (grant root)") {
            Thread {
                val ok = Shell.su("id")?.contains("uid=0") == true
                runOnUiThread { status.text = if (ok) "Root OK" else "Root NOT available - enable root on the emulator" }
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
        setContentView(ScrollView(this).apply { addView(col) })
    }
}
