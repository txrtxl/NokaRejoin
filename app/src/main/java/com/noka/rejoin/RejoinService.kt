package com.noka.rejoin

import android.app.*
import android.content.*
import android.os.Build

class RejoinService : Service() {
    @Volatile private var running = false
    private val lastStart = HashMap<String, Long>()
    private val noConn = HashMap<String, Long>()
    private val GRACE = 150_000L // ignore connection checks this long after a launch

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
            val auto = p.getBoolean("auto", false)
            val noConnSec = p.getInt("noconn", 120).coerceAtLeast(30)
            val st = Probe.all(pkgs, false)
            if (st != null) for (s in st) {
                if (!running) return
                val now = System.currentTimeMillis()
                val started = lastStart.getOrPut(s.pkg) { now }
                var why: String? = null
                if (s.pid == null) {
                    why = "not running"
                } else {
                    if (restartMin > 0 && now - started > restartMin * 60_000L) why = "restart timer"
                    if (auto && s.gameUdp == 0 && now - started > GRACE) {
                        val since = noConn.getOrPut(s.pkg) { now }
                        if (now - since > noConnSec * 1000L) why = "no game connection for ${noConnSec}s"
                    } else noConn.remove(s.pkg)
                }
                if (why != null) {
                    if (s.pid != null) Shell.su("am force-stop ${s.pkg}")
                    launch(s.pkg, link)
                    lastStart[s.pkg] = System.currentTimeMillis()
                    noConn.remove(s.pkg)
                    Probe.log(this, "${s.pkg}: $why -> relaunched")
                    sleep(8000) // stagger so clones don't all load at once
                }
            }
            sleep(checkSec * 1000L)
        }
    }

    private fun launch(pkg: String, link: String) {
        if (link.isEmpty()) Shell.su("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
        else Shell.su("am start -a android.intent.action.VIEW -d '${link.replace("'", "")}' -p $pkg")
    }

    private fun sleep(ms: Long) { try { Thread.sleep(ms) } catch (_: InterruptedException) {} }
}
