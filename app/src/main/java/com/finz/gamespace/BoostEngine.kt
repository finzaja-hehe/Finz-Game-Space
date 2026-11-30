package com.finz.gamespace

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import kotlin.math.max

class BoostResult(val before: Long, val after: Long, val killed: Int, val notes: List<String>)

class HeavyApp(val pkg: String, val label: String, val mb: Int)

object BoostEngine {

    private val ui = Handler(Looper.getMainLooper())

    @Volatile
    var busy = false

    @Volatile
    var last: BoostResult? = null

    private val PROTECT = arrayOf(
        "dialer", "telecom", "incallui", "contacts", "mms", "messag", "keyboard", "inputmethod", "sms", "phone"
    )

    private fun sp(c: Context) = c.getSharedPreferences("boost", Context.MODE_PRIVATE)

    fun get(c: Context, k: String, def: Boolean): Boolean = sp(c).getBoolean(k, def)

    fun put(c: Context, k: String, v: Boolean) {
        sp(c).edit().putBoolean(k, v).apply()
    }

    fun white(c: Context): MutableSet<String> =
        HashSet(sp(c).getStringSet("white", emptySet()) ?: emptySet())

    fun saveWhite(c: Context, s: Set<String>) {
        sp(c).edit().putStringSet("white", HashSet(s)).apply()
    }

    fun freeMb(c: Context): Long {
        val mi = ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        return mi.availMem / 1048576
    }

    fun userApps(c: Context): List<Pair<String, String>> {
        val pm = c.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { Pair(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.first != c.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    private fun targets(c: Context, keep: String?): List<String> {
        val w = white(c)
        return userApps(c).map { it.first }.filter { p ->
            p != keep && !w.contains(p) && PROTECT.none { p.lowercase().contains(it) }
        }
    }

    private fun adb(c: Context, cmd: String): String {
        val st = AdbConn.shell(c, cmd)
        try {
            return st.openInputStream().bufferedReader().readText()
        } finally {
            try { st.close() } catch (e: Exception) {}
        }
    }

    private fun applyDnd(c: Context): String {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!nm.isNotificationPolicyAccessGranted) return "DND dilewati (izin Jangan Ganggu belum aktif)"
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        return "Jangan Ganggu diaktifkan"
    }

    private fun adbStop(c: Context, t: List<String>): String {
        if (t.isEmpty()) return "Force stop: tidak ada aplikasi target"
        return try {
            adb(c, t.joinToString("; ") { "am force-stop $it" })
            "Force stop (ADB): ${t.size} aplikasi"
        } catch (e: Throwable) {
            "Force stop dilewati: ${e.message ?: "ADB belum tersambung"}"
        }
    }

    private fun adbCache(c: Context): String {
        return try {
            adb(c, "pm trim-caches 999999999999")
            "Cache dibersihkan (hasil tergantung HP)"
        } catch (e: Throwable) {
            "Cache dilewati: ${e.message ?: "ADB belum tersambung"}"
        }
    }

    private fun adbAnim(c: Context, on: Boolean): String {
        val v = if (on) "0.5" else "1"
        return try {
            adb(
                c,
                "settings put global window_animation_scale $v; " +
                    "settings put global transition_animation_scale $v; " +
                    "settings put global animator_duration_scale $v"
            )
            put(c, "anim_on", on)
            if (on) "Animasi sistem dipercepat (0.5x)" else "Animasi sistem dikembalikan"
        } catch (e: Throwable) {
            "Animasi dilewati: ${e.message ?: "ADB belum tersambung"}"
        }
    }

    fun restoreAnim(c: Context, cb: (String) -> Unit) {
        Thread {
            val m = adbAnim(c, false)
            ui.post { cb(m) }
        }.start()
    }

    fun run(ctx: Context, keep: String?, cb: (BoostResult) -> Unit) {
        if (busy) return
        busy = true
        val c = ctx.applicationContext
        Thread {
            val notes = ArrayList<String>()
            val before = freeMb(c)
            var killed = 0
            val t = targets(c, keep)
            if (get(c, "dnd", false)) notes.add(applyDnd(c))
            if (get(c, "ram", true)) {
                val am = c.getSystemService(ActivityManager::class.java)
                for (p in t) {
                    try {
                        am.killBackgroundProcesses(p)
                        killed++
                    } catch (e: Exception) {
                    }
                }
                notes.add("Proses latar ditutup: $killed aplikasi")
            }
            if (get(c, "adbstop", false)) notes.add(adbStop(c, t))
            if (get(c, "adbcache", false)) notes.add(adbCache(c))
            if (get(c, "adbanim", false)) notes.add(adbAnim(c, true))
            try { Thread.sleep(800) } catch (e: Exception) {}
            val r = BoostResult(before, freeMb(c), killed, notes)
            last = r
            busy = false
            ui.post { cb(r) }
        }.start()
    }

    fun onLaunch(c: Context, pkg: String) {
        if (!get(c, "auto", false)) return
        run(c, pkg) { r ->
            Toast.makeText(
                c, "Boost: RAM kosong +${max(0L, r.after - r.before)} MB", Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun heavy(c: Context): Pair<List<HeavyApp>?, String> {
        return try {
            val out = adb(
                c, "dumpsys meminfo | sed -n '/Total PSS by process/,/Total PSS by OOM/p' | head -80"
            )
            val apps = userApps(c).toMap()
            val w = white(c)
            val rx = Regex("^\\s*([0-9.,]+)K:\\s+([A-Za-z0-9_.]+)")
            val res = ArrayList<HeavyApp>()
            for (ln in out.lines()) {
                val m = rx.find(ln) ?: continue
                val kb = m.groupValues[1].filter { it.isDigit() }.toLongOrNull() ?: continue
                val pkg = m.groupValues[2]
                val label = apps[pkg] ?: continue
                if (w.contains(pkg) || res.any { it.pkg == pkg }) continue
                res.add(HeavyApp(pkg, label, (kb / 1024).toInt()))
                if (res.size >= 8) break
            }
            Pair(res, if (res.isEmpty()) "Tidak ada data. HP mungkin menolak membaca memori aplikasi." else "")
        } catch (e: Throwable) {
            Pair(null, e.message ?: "ADB belum tersambung")
        }
    }

    fun forceStop(c: Context, pkg: String): String {
        return try {
            adb(c, "am force-stop $pkg")
            "Dihentikan: $pkg"
        } catch (e: Throwable) {
            "Gagal: ${e.message ?: "ADB belum tersambung"}"
        }
    }
}
