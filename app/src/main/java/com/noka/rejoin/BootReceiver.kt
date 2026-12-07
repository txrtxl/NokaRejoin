package com.noka.rejoin

import android.content.*
import android.os.Build

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (c.getSharedPreferences("cfg", Context.MODE_PRIVATE).getBoolean("on", false)) {
            val s = Intent(c, RejoinService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(s) else c.startService(s)
        }
    }
}
