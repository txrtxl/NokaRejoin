package com.noka.rejoin

import android.app.*
import android.content.*
import android.os.Build

class RejoinService : Service() {
    @Volatile private var running = false
    private val lastStart = HashMap<String, Long>()

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel("rejoin", "Rejoin", NotificationManager.IMPORTANCE_LOW))
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "rejoin") else Notification.Builder(this)
        startForeground(1, b.setContentTitle("Noka Rejoin running")
            .setSmallIcon(android.R.drawable.ic_popup_sync).build())
        if (!running) { running = true; Thread { loop() }.start() }
        return START_STICKY
    }

    override fun onDestroy() { running = false; super.onDestroy() }

    private fun loop() {
        val p = getSharedPreferences("cfg", MODE_PRIVATE)
        while (running) {
            val pkgs = p.getString("pkgs", MainActivity.DEFAULT_PKGS)!!.split(",", "\n").map { it.trim() }.filter { it.isNotEmpty() }
            val link = p.getString("link", "")!!.trim()
            val checkSec = p.getInt("check", 30).coerceAtLeast(5)
            val restartMin = p.getInt("restart", 0)
            for (pkg in pkgs) {
                if (!running) return
                val now = System.currentTimeMillis()
                val alive = isAlive(pkg)
                val due = restartMin > 0 && now - (lastStart[pkg] ?: 0L) > restartMin * 60_000L
                if (!alive || due) {
                    if (alive) Shell.su("am force-stop $pkg")
                    launch(pkg, link)
                    lastStart[pkg] = System.currentTimeMillis()
                    sleep(8000) // stagger so clones don't all load at once
                }
            }
            sleep(checkSec * 1000L)
        }
    }

    private fun isAlive(pkg: String): Boolean {
        val out = Shell.su("pidof $pkg || ps -A -o NAME | grep -x $pkg") ?: return true // no root: don't spam
        return out.isNotBlank()
    }

    private fun launch(pkg: String, link: String) {
        if (link.isEmpty()) Shell.su("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        else Shell.su("am start -a android.intent.action.VIEW -d '${link.replace("'", "")}' -p $pkg")
    }

    private fun sleep(ms: Long) { try { Thread.sleep(ms) } catch (_: InterruptedException) {} }
}
