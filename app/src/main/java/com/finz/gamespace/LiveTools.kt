package com.finz.gamespace

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.Uri
import android.os.BatteryManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Toast
import java.util.Locale
import kotlin.math.max

object NetMeter {

    private var lastBytes = -1L
    private var lastT = 0L
    private var kbps = 0

    @Synchronized
    fun kbps(): Int {
        val now = SystemClock.elapsedRealtime()
        val b = TrafficStats.getTotalTxBytes()
        if (b < 0) return -1
        if (lastBytes < 0) {
            lastBytes = b
            lastT = now
            return 0
        }
        val dt = now - lastT
        if (dt >= 800) {
            kbps = (((b - lastBytes) * 8) / dt).toInt()
            lastBytes = b
            lastT = now
        }
        return kbps
    }
}

class Health(val level: Int, val up: Int, val ping: Int, val fps: Int, val temp: Float, val reason: String)

object LiveHealth {

    fun grade(c: Context): Health {
        val up = NetMeter.kbps()
        val ping = Ping.ms
        val fps = if (FpsClient.on) FpsClient.fps else -1
        val target = LiveStore.int(c, "target_kbps", 2500)
        val t = LiveTools.tempC(c)
        var lvl = 0
        val why = ArrayList<String>()
        if (ping < 0) {
            why.add("ping belum terbaca")
        } else if (ping > 200) {
            lvl = 2
            why.add("ping tinggi")
        } else if (ping > 100) {
            lvl = max(lvl, 1)
            why.add("ping agak tinggi")
        }
        if (up in 50 until (target * 0.4).toInt()) {
            lvl = 2
            why.add("upload jauh di bawah target")
        } else if (up in 50 until (target * 0.8).toInt()) {
            lvl = max(lvl, 1)
            why.add("upload di bawah target")
        }
        if (fps in 1..24) {
            lvl = 2
            why.add("FPS rendah")
        } else if (fps in 25..44) {
            lvl = max(lvl, 1)
            why.add("FPS kurang stabil")
        }
        if (t >= 44f) {
            lvl = 2
            why.add("HP panas")
        } else if (t >= 41f) {
            lvl = max(lvl, 1)
            why.add("HP mulai panas")
        }
        return Health(lvl, up, ping, fps, t, if (why.isEmpty()) "stabil" else why.joinToString(", "))
    }
}

object LiveTools {

    private val ui = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pending: String? = null

    fun toast(c: Context, s: String) {
        Toast.makeText(c.applicationContext, s, Toast.LENGTH_SHORT).show()
    }

    fun fmt(sec: Long): String =
        String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)

    fun copy(c: Context, text: String) {
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("finz", text))
    }

    fun openUrl(c: Context, url: String) {
        try {
            c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast(c, "Tidak bisa membuka tautan")
        }
    }

    fun vibrate(c: Context) {
        try {
            c.getSystemService(Vibrator::class.java)
                ?.vibrate(VibrationEffect.createOneShot(120, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
        }
    }

    fun tempC(c: Context): Float {
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    }

    private fun battery(c: Context): Pair<Int, Boolean> {
        val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lv = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
        val sc = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val ch = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        return Pair(lv * 100 / max(sc, 1), ch)
    }

    // ---------- penanda momen ----------
    fun mark(ctx: Context) {
        val c = ctx.applicationContext
        val list = LiveStore.list(c, "marks", emptyList())
        val sec = ((SystemClock.elapsedRealtime() - StreamLayers.liveStart) / 1000).coerceAtLeast(0)
        list.add("$sec|Momen ${list.size + 1}")
        LiveStore.putList(c, "marks", list)
        toast(c, "Momen ditandai ${fmt(sec)}")
        vibrate(c)
    }

    // ---------- suara ----------
    fun speak(ctx: Context, text: String) {
        val c = ctx.applicationContext
        if (tts == null) {
            pending = text
            tts = TextToSpeech(c) { st ->
                if (st == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.setLanguage(Locale("id", "ID"))
                    pending?.let { tts?.speak(it, TextToSpeech.QUEUE_ADD, null, "finz") }
                    pending = null
                }
            }
            return
        }
        if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "finz") else pending = text
    }

    // ---------- giveaway ----------
    fun parseNames(s: String): List<String> =
        s.split("\n", ",").map { it.trim() }.filter { it.isNotEmpty() }

    fun giveaway(ctx: Context, names: List<String>) {
        val c = ctx.applicationContext
        if (names.isEmpty()) {
            toast(c, "Isi daftar nama dulu")
            return
        }
        if (!Settings.canDrawOverlays(c)) {
            toast(c, "Izinkan 'Tampil di atas aplikasi lain' dulu (menu Izin)")
            return
        }
        val wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val kit = OverlayKit(c)
        val root = LinearLayout(c)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        val bg = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(0xF0200F5A.toInt(), 0xF0070419.toInt())
        )
        bg.cornerRadius = kit.dp(22).toFloat()
        bg.setStroke(kit.dp(2), kit.accent)
        root.background = bg
        root.setPadding(kit.dp(30), kit.dp(18), kit.dp(30), kit.dp(22))
        root.addView(kit.tx("PEMENANG GIVEAWAY", 12f, kit.muted, true))
        val tv = kit.tx("", 26f, Color.WHITE, true)
        tv.gravity = Gravity.CENTER
        root.addView(tv, LinearLayout.LayoutParams(-2, -2).apply { topMargin = kit.dp(8) })
        val lp = WindowManager.LayoutParams(
            -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        try {
            wm.addView(root, lp)
        } catch (e: Exception) {
            return
        }
        val winner = names.random()
        var step = 0
        val total = 28
        val r = object : Runnable {
            override fun run() {
                if (step < total) {
                    tv.text = names.random()
                    step++
                    ui.postDelayed(this, (60 + step * step / 3).toLong())
                } else {
                    tv.text = winner
                    tv.setTextColor(0xFFFFE600.toInt())
                    tv.textSize = 34f
                    if (LiveStore.bool(c, "tts_on", false)) speak(c, "Selamat kepada $winner")
                    ui.postDelayed({ try { wm.removeView(root) } catch (e: Exception) {} }, 8000)
                }
            }
        }
        ui.post(r)
    }

    // ---------- scene ----------
    fun scenes(c: Context): List<Pair<String, List<Int>>> =
        LiveStore.list(c, "scenes", emptyList()).map { s ->
            val i = s.indexOf('|')
            val name = if (i < 0) s else s.substring(0, i)
            val ids = if (i < 0) emptyList() else s.substring(i + 1).split(",").mapNotNull { it.trim().toIntOrNull() }
            Pair(name, ids)
        }

    fun saveScene(c: Context, name: String) {
        val n = name.trim().replace("|", "/").ifEmpty { "Scene ${scenes(c).size + 1}" }
        val ids = StreamStore.load(c).filter { it.on }.map { it.id }
        val raw = LiveStore.list(c, "scenes", emptyList()).filter { !it.startsWith("$n|") }.toMutableList()
        raw.add(n + "|" + ids.joinToString(","))
        LiveStore.putList(c, "scenes", raw)
    }

    fun deleteScene(c: Context, name: String) {
        val raw = LiveStore.list(c, "scenes", emptyList()).filter { !it.startsWith("$name|") }
        LiveStore.putList(c, "scenes", raw)
    }

    fun applyScene(c: Context, name: String) {
        val s = scenes(c).firstOrNull { it.first == name } ?: return
        val ids = s.second.toSet()
        val list = StreamStore.load(c)
        for (l in list) l.on = ids.contains(l.id)
        StreamStore.save(c, list)
        if (!StreamStore.master(c)) StreamLayers.setMaster(c, true) else StreamLayers.sync(c)
    }

    // ---------- checklist ----------
    fun checks(ctx: Context): List<Triple<String, Boolean, String>> {
        val c = ctx.applicationContext
        val out = ArrayList<Triple<String, Boolean, String>>()
        val cm = c.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        out.add(Triple("Wi-Fi tersambung", wifi, if (wifi) "Koneksi Wi-Fi aktif" else "Pakai Wi-Fi agar stabil"))
        val b = battery(c)
        val bok = b.second || b.first >= 40
        out.add(Triple("Baterai cukup", bok, "${b.first}%" + (if (b.second) " (mengisi)" else "")))
        val t = tempC(c)
        out.add(Triple("Suhu aman", t < 40f, "%.1f°C".format(t)))
        val sf = StatFs(Environment.getDataDirectory().path)
        val free = sf.availableBlocksLong * sf.blockSizeLong / 1e9
        out.add(Triple("Penyimpanan cukup", free >= 3.0, "%.1f GB kosong".format(free)))
        val nm = c.getSystemService(NotificationManager::class.java)
        val granted = nm.isNotificationPolicyAccessGranted
        val dnd = granted && nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        out.add(Triple("Jangan Ganggu aktif", dnd, if (!granted) "Izin Jangan Ganggu belum aktif" else if (dnd) "Aktif" else "Nyalakan agar live tidak terganggu"))
        val ov = Settings.canDrawOverlays(c)
        out.add(Triple("Izin overlay", ov, if (ov) "Diizinkan" else "Buka menu Izin"))
        out.add(Triple("ADB tersambung", InputBackend.ready, if (InputBackend.ready) "Siap untuk FPS dan foto layar" else "Opsional, untuk FPS dan foto layar"))
        val on = StreamStore.master(c)
        out.add(Triple("Layer stream aktif", on, if (on) "Layer tampil" else "Nyalakan di Stream Studio"))
        return out
    }
}
