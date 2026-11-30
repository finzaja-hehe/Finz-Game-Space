package com.finz.gamespace

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.max

class BoostUi(private val ctx: Context, private val kit: OverlayKit) {

    private val dark = 0xFF1F2430.toInt()
    private val app = ctx.applicationContext
    private val act = OverlayActions(app, Handler(Looper.getMainLooper()))
    private val sv = ScrollView(ctx)
    private val body = LinearLayout(ctx)
    private val open = HashSet<String>()
    private var bar: ProgressLine? = null
    private var ramTv: TextView? = null
    private var tempTv: TextView? = null
    val view: View get() = sv

    private val tick = object : Runnable {
        override fun run() {
            if (!sv.isAttachedToWindow) return
            refresh()
            sv.postDelayed(this, 2000)
        }
    }

    init {
        body.orientation = LinearLayout.VERTICAL
        body.setPadding(dp(4), dp(4), dp(4), dp(16))
        sv.isVerticalScrollBarEnabled = false
        sv.addView(body)
        build()
        sv.post(tick)
    }

    private fun dp(v: Int) = kit.dp(v)

    private fun mp(top: Int) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private fun lp(w: Int, h: Int, wt: Float = 0f): LinearLayout.LayoutParams =
        if (wt > 0f) LinearLayout.LayoutParams(w, h, wt) else LinearLayout.LayoutParams(w, h)

    private fun toast(s: String) = Toast.makeText(app, s, Toast.LENGTH_SHORT).show()

    private fun rebuildKeep() {
        val y = sv.scrollY
        build()
        sv.post { sv.scrollTo(0, y) }
    }

    private fun btn(label: String, on: Boolean, action: () -> Unit): TextView =
        kit.tx(label, 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = if (on) kit.grad(12) else kit.box(dark, 12, kit.accent, 1)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setOnClickListener { action() }
        }

    private fun fold(parent: LinearLayout, key: String, title: String, content: (LinearLayout) -> Unit) {
        val isOpen = open.contains(key)
        parent.addView(
            btn((if (isOpen) "-  " else "+  ") + title, isOpen) {
                if (!open.add(key)) open.remove(key)
                rebuildKeep()
            },
            mp(8)
        )
        if (isOpen) {
            val box = LinearLayout(ctx)
            box.orientation = LinearLayout.VERTICAL
            content(box)
            parent.addView(box, mp(4))
        }
    }

    private fun refresh() {
        val mi = ActivityManager.MemoryInfo()
        app.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        val total = max(1L, mi.totalMem / 1048576)
        val free = mi.availMem / 1048576
        val used = total - free
        bar?.progress = used.toFloat() / total
        ramTv?.text = "RAM terpakai ${used * 100 / total}%  •  kosong $free MB dari $total MB"
        tempTv?.text = "Suhu %.1f°C  •  Baterai %d%%".format(act.tempC(), act.batPct())
    }

    private fun toggle(b: LinearLayout, label: String, key: String, def: Boolean) {
        val r = LinearLayout(ctx)
        r.gravity = Gravity.CENTER_VERTICAL
        r.addView(kit.tx(label, 12f, Color.WHITE), lp(0, -2, 1f))
        val on = BoostEngine.get(app, key, def)
        r.addView(btn(if (on) "ON" else "OFF", on) {
            BoostEngine.put(app, key, !on)
            rebuildKeep()
        }, lp(dp(56), -2).apply { leftMargin = dp(6) })
        b.addView(r, mp(6))
    }

    private fun build() {
        body.removeAllViews()
        val st = LinearLayout(ctx)
        st.orientation = LinearLayout.VERTICAL
        st.background = kit.box(0xFF140C34.toInt(), 16, Palette.alpha(kit.accent, 120), 1)
        st.setPadding(dp(12), dp(10), dp(12), dp(10))
        val rt = kit.tx("RAM", 12f, Color.WHITE, true)
        ramTv = rt
        st.addView(rt)
        val pb = ProgressLine(ctx)
        bar = pb
        st.addView(pb, lp(-1, dp(6)).apply { topMargin = dp(6) })
        val tt = kit.tx("", 11f, kit.muted)
        tempTv = tt
        st.addView(tt, mp(6))
        body.addView(st)
        refresh()

        val busy = BoostEngine.busy
        val go = kit.tx(if (busy) "Memproses..." else "BOOST SEKARANG", 16f, Color.WHITE, true)
        go.gravity = Gravity.CENTER
        go.background = kit.grad(16)
        go.setPadding(dp(10), dp(14), dp(10), dp(14))
        go.setOnClickListener {
            if (BoostEngine.busy) return@setOnClickListener
            BoostEngine.run(app, null) { rebuildKeep() }
            rebuildKeep()
        }
        body.addView(go, mp(10))

        val r = BoostEngine.last
        if (r != null) {
            val c = LinearLayout(ctx)
            c.orientation = LinearLayout.VERTICAL
            c.background = kit.box(0xFF140C34.toInt(), 16, 0xFF22E58B.toInt(), 1)
            c.setPadding(dp(12), dp(10), dp(12), dp(10))
            val gain = max(0L, r.after - r.before)
            c.addView(kit.tx("Hasil boost terakhir", 13f, Color.WHITE, true))
            c.addView(kit.tx("RAM kosong ${r.before} MB menjadi ${r.after} MB (+$gain MB)", 12f, 0xFF22E58B.toInt(), true), mp(4))
            for (n in r.notes) c.addView(kit.tx("•  $n", 11f, 0xFFD9D4FF.toInt()), mp(3))
            body.addView(c, mp(8))
        }

        fold(body, "set", "Pengaturan boost") { b ->
            toggle(b, "Boost otomatis saat tombol MAIN", "auto", false)
            toggle(b, "Tutup proses latar (aman)", "ram", true)
            toggle(b, "Aktifkan Jangan Ganggu", "dnd", false)
            b.addView(kit.tx("BUTUH ADB TERSAMBUNG", 10f, kit.muted, true), mp(10))
            toggle(b, "Force stop aplikasi lain", "adbstop", false)
            toggle(b, "Bersihkan cache semua aplikasi", "adbcache", false)
            toggle(b, "Percepat animasi sistem", "adbanim", false)
            b.addView(btn("Kembalikan animasi sistem", false) {
                BoostEngine.restoreAnim(app) { toast(it) }
            }, mp(8))
            b.addView(
                kit.tx(
                    "Force stop menghentikan aplikasi lain sampai dibuka lagi, termasuk aplikasi chat. " +
                        "Masukkan aplikasi penting ke Daftar putih dulu.",
                    10f, kit.muted
                ), mp(6)
            )
        }
        fold(body, "heavy", "Aplikasi berat (butuh ADB)") { b -> heavyBody(b) }
        fold(body, "white", "Daftar putih (tidak ditutup)") { b -> whiteBody(b) }
        body.addView(
            kit.tx(
                "Booster tidak menaikkan FPS secara ajaib. Yang dilakukan: membebaskan RAM dan " +
                    "mengurangi aktivitas latar. Efeknya paling terasa di HP dengan RAM kecil.",
                11f, kit.muted
            ), mp(12)
        )
    }

    private fun heavyBody(b: LinearLayout) {
        val status = kit.tx("Ketuk Muat untuk membaca pemakaian RAM per aplikasi.", 11f, kit.muted)
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.VERTICAL
        b.addView(btn("Muat daftar", true) { loadHeavy(box, status) }, mp(2))
        b.addView(status, mp(6))
        b.addView(box, mp(2))
    }

    private fun loadHeavy(box: LinearLayout, status: TextView) {
        status.text = "Membaca..."
        Thread {
            val r = BoostEngine.heavy(app)
            sv.post {
                val l = r.first
                box.removeAllViews()
                if (l == null || l.isEmpty()) {
                    status.text = r.second.ifEmpty { "Tidak ada data" }
                    return@post
                }
                status.text = "Ketuk Tutup untuk menghentikan aplikasi itu. Notifikasinya berhenti sampai dibuka lagi."
                for (a in l) box.addView(heavyRow(a, box), mp(6))
            }
        }.start()
    }

    private fun heavyRow(a: HeavyApp, box: LinearLayout): View {
        val row = LinearLayout(ctx)
        row.gravity = Gravity.CENTER_VERTICAL
        row.addView(kit.tx(a.label, 12f, Color.WHITE, true), lp(0, -2, 1f))
        row.addView(kit.tx("${a.mb} MB", 12f, 0xFFFFE600.toInt(), true), lp(-2, -2).apply { rightMargin = dp(8) })
        row.addView(btn("Tutup", false) {
            Thread {
                val m = BoostEngine.forceStop(app, a.pkg)
                sv.post {
                    toast(m)
                    box.removeView(row)
                }
            }.start()
        }, lp(dp(64), -2))
        return row
    }

    private fun whiteBody(b: LinearLayout) {
        val w = BoostEngine.white(app)
        b.addView(kit.tx("Aplikasi bercentang tidak pernah ditutup booster.", 11f, kit.muted))
        for (a in BoostEngine.userApps(app)) {
            val t = kit.tx("", 12f, Color.WHITE, true)
            t.setPadding(dp(10), dp(9), dp(10), dp(9))
            fun paint() {
                val on = w.contains(a.first)
                t.text = (if (on) "✓  " else "     ") + a.second
                t.background = if (on) kit.grad(10) else kit.box(dark, 10, kit.accent, 1)
            }
            paint()
            t.setOnClickListener {
                if (!w.add(a.first)) w.remove(a.first)
                BoostEngine.saveWhite(app, w)
                paint()
            }
            b.addView(t, mp(4))
        }
    }
}
