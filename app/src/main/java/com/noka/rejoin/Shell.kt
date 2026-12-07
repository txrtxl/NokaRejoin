package com.noka.rejoin

object Shell {
    /** Runs a command as root. Returns stdout, or null if su failed. */
    fun su(cmd: String): String? = try {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", cmd))
        val out = p.inputStream.bufferedReader().readText()
        p.errorStream.readBytes()
        p.waitFor()
        out
    } catch (e: Exception) { null }
}
