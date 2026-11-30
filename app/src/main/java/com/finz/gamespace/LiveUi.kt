package com.finz.gamespace

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.max

class LiveUi(
    private val ctx: Context,
    private val kit: OverlayKit,
    private val onEdit: (String) -> Unit
) {
    private val dark = 0xFF1F2430.toInt()
    private val body = LinearLayout(ctx)
    private val sv = ScrollView(ctx)
    private val open = HashSet<String>()
    private var hLamp: View? = null
    private var hText: TextView? = null
    private var hSub: TextView? = null
    val view: View get() = sv

    private val tick = object : Runnable {
        override fun run() {
            if (!sv.isAttachedToWindow) return
            refreshHealth()
            sv.postDelayed(this, 1000)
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

    private fun toast(s: String) = Toast.makeText(ctx.applicationContext, s, Toast.LENGTH_SHORT).show()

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

    private fun field(
        hint: String, value: String, multi: Boolean, number: Boolean = false, onText: (String) -> Unit
    ): EditText {
        val e = EditText(ctx)
        e.setText(value)
        e.hint = hint
        e.setTextColor(Color.WHITE)
        e.setHintTextColor(kit.muted)
        e.textSize = 14f
        e.background = kit.box(dark, 10, kit.accent, 1)
        e.setPadding(dp(10), dp(8), dp(10), dp(8))
        e.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
        e.inputType = if (number) InputType.TYPE_CLASS_NUMBER
        else InputType.TYPE_CLASS_TEXT or (if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
        e.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                onText(s?.toString() ?: "")
            }
        })
        return e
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

    private fun label(s: String) = kit.tx(s, 11f, kit.muted, true)

    private fun note(s: String) = kit.tx(s, 10f, kit.muted)

    private fun widgetRow(b: LinearLayout, id: String) {
        val on = LiveStore.on(ctx, id)
        val r = LinearLayout(ctx)
        r.addView(btn(if (on) "Layar: ON" else "Layar: OFF", on) {
            LiveStore.setOn(ctx, id, !on)
            LiveLayers.sync(ctx)
            rebuildKeep()
        }, lp(0, -2, 1f).apply { rightMargin = dp(4) })
        r.addView(btn("Atur posisi", false) {
            LiveStore.setOn(ctx, id, true)
            onEdit(id)
        }, lp(0, -2, 1f))
        b.addView(r, mp(6))
    }

    private fun build() {
        hLamp = null
        hText = null
        hSub = null
        body.removeAllViews()
        body.addView(
            kit.tx(
                "Live Center: alat bantu untuk live dari HP. Semua layer di sini tidak menghalangi sentuhan.",
                11f, kit.muted
            )
        )
        fold(body, "health", "Kesehatan stream") { b -> healthBody(b) }
        fold(body, "check", "Checklist sebelum live") { b -> checkBody(b) }
        fold(body, "scene", "Scene tersimpan") { b -> sceneBody(b) }
        fold(body, "mark", "Penanda momen") { b -> markBody(b) }
        fold(body, "reply", "Balasan cepat") { b -> replyBody(b) }
        fold(body, "give", "Pengacak giveaway") { b -> giveBody(b) }
        fold(body, "poll", "Polling") { b -> pollBody(b) }
        fold(body, "sub", "Subathon") { b -> subBody(b) }
        fold(body, "chat", "Layer Chat") { b -> chatBody(b) }
        fold(body, "tts", "Pembaca donasi (suara)") { b -> ttsBody(b) }
        fold(body, "link", "Pintasan platform") { b -> linkBody(b) }
    }

    // ---------- kesehatan ----------
    private fun refreshHealth() {
        val l = hLamp ?: return
        val h = LiveHealth.grade(ctx)
        val col = when (h.level) {
            0 -> 0xFF22E58B.toInt()
            1 -> 0xFFFFE600.toInt()
            else -> 0xFFFF5B5B.toInt()
        }
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(col)
        l.background = g
        val up = if (h.up < 0) "--" else if (h.up >= 1000) "%.1f Mbps".format(h.up / 1000f) else "${h.up} kbps"
        val pg = if (h.ping < 0) "--" else "${h.ping} ms"
        val fp = if (h.fps < 0) "--" else h.fps.toString()
        hText?.text = "Kondisi: ${h.reason}"
        hSub?.text = "Upload $up  •  Ping $pg  •  FPS $fp  •  Suhu %.1f°C".format(h.temp)
    }

    private fun healthBody(b: LinearLayout) {
        Ping.start()
        val r = LinearLayout(ctx)
        r.gravity = Gravity.CENTER_VERTICAL
        val lamp = View(ctx)
        hLamp = lamp
        r.addView(lamp, lp(dp(22), dp(22)).apply { rightMargin = dp(10) })
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        val t1 = kit.tx("-", 13f, Color.WHITE, true)
        val t2 = kit.tx("-", 11f, kit.muted)
        hText = t1
        hSub = t2
        col.addView(t1)
        col.addView(t2)
        r.addView(col, lp(0, -2, 1f))
        b.addView(r, mp(4))
        refreshHealth()
        b.addView(label("TARGET BITRATE LIVE"), mp(10))
        val opts = intArrayOf(1000, 2500, 4000, 6000)
        val row = LinearLayout(ctx)
        val cur = LiveStore.int(ctx, "target_kbps", 2500)
        for (o in opts) {
            row.addView(btn("${o / 1000f} Mbps".replace(".0", ""), o == cur) {
                LiveStore.putInt(ctx, "target_kbps", o)
                rebuildKeep()
            }, lp(0, -2, 1f).apply { rightMargin = dp(3) })
        }
        b.addView(row, mp(4))
        widgetRow(b, "health")
        b.addView(btn("Nyalakan pembacaan FPS (butuh ADB)", false) {
            FpsClient.start(ctx.applicationContext) { toast(it) }
            toast("Membaca FPS...")
        }, mp(6))
        b.addView(
            note(
                "Upload dihitung dari lalu lintas keluar seluruh HP. Kalau live lewat aplikasi lain " +
                    "(YouTube, TikTok), angkanya sama dengan bitrate live-mu."
            ), mp(6)
        )
    }

    // ---------- checklist ----------
    private fun checkBody(b: LinearLayout) {
        for (c in LiveTools.checks(ctx)) {
            val r = LinearLayout(ctx)
            r.gravity = Gravity.CENTER_VERTICAL
            val chip = kit.tx(if (c.second) "OK" else "CEK", 10f, Color.BLACK, true)
            chip.gravity = Gravity.CENTER
            chip.background = kit.box(if (c.second) 0xFF22E58B.toInt() else 0xFFFFB454.toInt(), 8)
            chip.setPadding(dp(8), dp(3), dp(8), dp(3))
            r.addView(chip, lp(dp(46), -2).apply { rightMargin = dp(8) })
            val col = LinearLayout(ctx)
            col.orientation = LinearLayout.VERTICAL
            col.addView(kit.tx(c.first, 12f, Color.WHITE, true))
            col.addView(kit.tx(c.third, 10f, kit.muted))
            r.addView(col, lp(0, -2, 1f))
            b.addView(r, mp(6))
        }
        b.addView(btn("Periksa ulang", true) { rebuildKeep() }, mp(8))
    }

    // ---------- scene ----------
    private fun sceneBody(b: LinearLayout) {
        var name = ""
        b.addView(note("Scene menyimpan layer mana saja yang menyala di Stream Studio."))
        b.addView(field("Nama scene (contoh: Main)", "", false) { name = it }, mp(6))
        b.addView(btn("Simpan scene dari layer yang menyala", true) {
            LiveTools.saveScene(ctx, name)
            toast("Scene disimpan")
            rebuildKeep()
        }, mp(6))
        val q = LinearLayout(ctx)
        q.addView(btn("Semua layer ON", false) { setAll(true) }, lp(0, -2, 1f).apply { rightMargin = dp(4) })
        q.addView(btn("Semua layer OFF", false) { setAll(false) }, lp(0, -2, 1f))
        b.addView(q, mp(6))
        for (s in LiveTools.scenes(ctx)) {
            val r = LinearLayout(ctx)
            r.gravity = Gravity.CENTER_VERTICAL
            r.addView(kit.tx("${s.first}  (${s.second.size} layer)", 12f, Color.WHITE, true), lp(0, -2, 1f))
            r.addView(btn("Pakai", true) {
                LiveTools.applyScene(ctx, s.first)
                toast("Scene dipakai: ${s.first}")
            }, lp(dp(60), -2).apply { rightMargin = dp(4) })
            r.addView(btn("Hapus", false) {
                LiveTools.deleteScene(ctx, s.first)
                rebuildKeep()
            }, lp(dp(60), -2))
            b.addView(r, mp(6))
        }
    }

    private fun setAll(on: Boolean) {
        val list = StreamStore.load(ctx)
        for (l in list) l.on = on
        StreamStore.save(ctx, list)
        StreamLayers.sync(ctx)
        toast(if (on) "Semua layer menyala" else "Semua layer dimatikan")
    }

    // ---------- momen ----------
    private fun markBody(b: LinearLayout) {
        b.addView(btn("Tandai momen sekarang", true) {
            LiveTools.mark(ctx)
            rebuildKeep()
        }, mp(2))
        b.addView(note("Waktu dihitung dari saat Layer stream dinyalakan. Tombol Tandai juga ada di dock game."), mp(4))
        val list = LiveStore.list(ctx, "marks", emptyList())
        for (i in list.indices) {
            val p = list[i].split("|")
            val sec = p.getOrNull(0)?.toLongOrNull() ?: 0L
            val r = LinearLayout(ctx)
            r.gravity = Gravity.CENTER_VERTICAL
            r.addView(kit.tx(LiveTools.fmt(sec) + "   " + p.getOrElse(1) { "" }, 12f, Color.WHITE, true), lp(0, -2, 1f))
            r.addView(btn("Hapus", false) {
                list.removeAt(i)
                LiveStore.putList(ctx, "marks", list)
                rebuildKeep()
            }, lp(dp(60), -2))
            b.addView(r, mp(6))
        }
        if (list.isNotEmpty()) {
            val q = LinearLayout(ctx)
            q.addView(btn("Salin daftar", true) {
                val txt = list.joinToString("\n") {
                    val p = it.split("|")
                    LiveTools.fmt(p.getOrNull(0)?.toLongOrNull() ?: 0L) + "  " + p.getOrElse(1) { "" }
                }
                LiveTools.copy(ctx, txt)
                toast("Daftar momen disalin")
            }, lp(0, -2, 1f).apply { rightMargin = dp(4) })
            q.addView(btn("Hapus semua", false) {
                LiveStore.putList(ctx, "marks", emptyList())
                rebuildKeep()
            }, lp(0, -2, 1f))
            b.addView(q, mp(8))
        }
    }

    // ---------- balasan cepat ----------
    private fun replyBody(b: LinearLayout) {
        val def = listOf(
            "Halo semuanya, selamat datang di live!",
            "Jangan lupa follow dan subscribe ya",
            "Donasi lewat: saweria.co/namamu",
            "Aturan chat: sopan dan tanpa spam"
        )
        val list = LiveStore.list(ctx, "replies", def)
        for (i in list.indices) {
            val r = LinearLayout(ctx)
            r.gravity = Gravity.CENTER_VERTICAL
            r.addView(kit.tx(list[i], 12f, Color.WHITE), lp(0, -2, 1f))
            r.addView(btn("Salin", true) {
                LiveTools.copy(ctx, list[i])
                toast("Disalin")
            }, lp(dp(56), -2).apply { leftMargin = dp(4); rightMargin = dp(4) })
            r.addView(btn("Hapus", false) {
                list.removeAt(i)
                LiveStore.putList(ctx, "replies", list)
                rebuildKeep()
            }, lp(dp(60), -2))
            b.addView(r, mp(6))
        }
        var nw = ""
        b.addView(field("Balasan baru", "", false) { nw = it }, mp(8))
        b.addView(btn("Tambah balasan", true) {
            if (nw.isNotBlank()) {
                list.add(nw.trim())
                LiveStore.putList(ctx, "replies", list)
                rebuildKeep()
            }
        }, mp(6))
    }

    // ---------- giveaway ----------
    private fun giveBody(b: LinearLayout) {
        var txt = LiveStore.str(ctx, "giv_names", "")
        b.addView(note("Satu nama per baris, atau dipisah koma."))
        b.addView(field("Daftar nama peserta", txt, true) {
            txt = it
            LiveStore.putStr(ctx, "giv_names", it)
        }, mp(6))
        val q = LinearLayout(ctx)
        q.addView(btn("Undi pemenang", true) {
            LiveTools.giveaway(ctx, LiveTools.parseNames(txt))
        }, lp(0, -2, 1f).apply { rightMargin = dp(4) })
        q.addView(btn("Hapus daftar", false) {
            LiveStore.putStr(ctx, "giv_names", "")
            rebuildKeep()
        }, lp(0, -2, 1f))
        b.addView(q, mp(6))
        b.addView(note("Hasil undian tampil di layar. Aktifkan Pembaca donasi untuk membacakan nama pemenang."), mp(6))
    }

    // ---------- polling ----------
    private fun pollBody(b: LinearLayout) {
        b.addView(field("Pertanyaan polling", LiveStore.str(ctx, "poll_q", ""), false) {
            LiveStore.putStr(ctx, "poll_q", it)
        }, mp(4))
        for (i in 0..3) {
            b.addView(field("Pilihan ${i + 1} (kosongkan jika tidak dipakai)", LiveStore.str(ctx, "poll_o$i", ""), false) {
                LiveStore.putStr(ctx, "poll_o$i", it)
            }, mp(6))
            val v = LiveStore.int(ctx, "poll_v$i", 0)
            val r = LinearLayout(ctx)
            r.gravity = Gravity.CENTER_VERTICAL
            r.addView(kit.tx("Suara: $v", 12f, Color.WHITE, true), lp(0, -2, 1f))
            r.addView(btn("+1", true) {
                LiveStore.putInt(ctx, "poll_v$i", v + 1)
                rebuildKeep()
            }, lp(dp(56), -2).apply { rightMargin = dp(4) })
            r.addView(btn("-1", false) {
                LiveStore.putInt(ctx, "poll_v$i", max(0, v - 1))
                rebuildKeep()
            }, lp(dp(56), -2))
            b.addView(r, mp(4))
        }
        b.addView(btn("Reset semua suara", false) {
            for (i in 0..3) LiveStore.putInt(ctx, "poll_v$i", 0)
            rebuildKeep()
        }, mp(8))
        widgetRow(b, "poll")
    }

    // ---------- subathon ----------
    private fun subBody(b: LinearLayout) {
        val end = LiveStore.long(ctx, "sub_end", 0L)
        val left = if (end <= 0L) 0L else max(0L, (end - System.currentTimeMillis()) / 1000)
        b.addView(kit.tx(if (end <= 0L) "Belum dimulai" else "Sisa: " + LiveTools.fmt(left), 13f, Color.WHITE, true), mp(2))
        var min = LiveStore.int(ctx, "sub_min", 60).toString()
        b.addView(field("Menit awal", min, false, true) {
            min = it
            LiveStore.putInt(ctx, "sub_min", it.trim().toIntOrNull() ?: 60)
        }, mp(6))
        b.addView(btn("Mulai / reset subathon", true) {
            val m = min.trim().toIntOrNull() ?: 60
            LiveStore.putLong(ctx, "sub_end", System.currentTimeMillis() + m * 60000L)
            rebuildKeep()
        }, mp(6))
        b.addView(label("TAMBAH WAKTU (saat ada donasi)"), mp(10))
        val q = LinearLayout(ctx)
        for (n in intArrayOf(5, 10, 30, -5)) {
            q.addView(btn(if (n > 0) "+$n m" else "$n m", false) {
                val e = LiveStore.long(ctx, "sub_end", 0L)
                if (e > 0L) {
                    val base = max(e, System.currentTimeMillis())
                    LiveStore.putLong(ctx, "sub_end", base + n * 60000L)
                    rebuildKeep()
                } else {
                    toast("Mulai subathon dulu")
                }
            }, lp(0, -2, 1f).apply { rightMargin = dp(3) })
        }
        b.addView(q, mp(4))
        widgetRow(b, "sub")
    }

    // ---------- chat ----------
    private fun chatBody(b: LinearLayout) {
        b.addView(
            note(
                "Buka live chat di browser, pilih popout chat, salin linknya, lalu tempel di sini. " +
                    "Chat tampil di atas game dan tidak menghalangi sentuhan."
            )
        )
        b.addView(field("Link popout chat", LiveStore.str(ctx, "chat_url", ""), false) {
            LiveStore.putStr(ctx, "chat_url", it)
        }, mp(6))
        b.addView(btn("Terapkan link", true) {
            LiveLayers.sync(ctx)
            toast("Link diterapkan")
        }, mp(6))
        widgetRow(b, "chat")
    }

    // ---------- suara ----------
    private fun ttsBody(b: LinearLayout) {
        val on = LiveStore.bool(ctx, "tts_on", false)
        b.addView(btn(if (on) "Bacakan donasi: ON" else "Bacakan donasi: OFF", on) {
            LiveStore.putBool(ctx, "tts_on", !on)
            rebuildKeep()
        }, mp(2))
        b.addView(btn("Tes suara", false) {
            LiveTools.speak(ctx, "Halo, ini tes suara pembaca donasi dari Finz Game Space")
        }, mp(6))
        b.addView(
            note("Alert manual dari Stream Studio dan hasil giveaway akan dibacakan. Suara memakai mesin suara bawaan HP."),
            mp(6)
        )
    }

    // ---------- pintasan ----------
    private fun linkBody(b: LinearLayout) {
        val items = arrayOf(
            "YouTube Studio" to "https://studio.youtube.com",
            "TikTok Live" to "https://www.tiktok.com/live",
            "Twitch Dashboard" to "https://dashboard.twitch.tv",
            "Facebook Gaming" to "https://www.facebook.com/gaming/",
            "Saweria" to "https://saweria.co/dashboard",
            "Trakteer" to "https://trakteer.id/dashboard",
            "Sociabuzz" to "https://sociabuzz.com",
            "Streamlabs" to "https://streamlabs.com/dashboard"
        )
        var i = 0
        while (i < items.size) {
            val row = LinearLayout(ctx)
            for (j in 0 until 2) {
                val k = i + j
                row.addView(btn(items[k].first, false) {
                    LiveTools.openUrl(ctx, items[k].second)
                }, lp(0, -2, 1f).apply { setMargins(dp(2), dp(3), dp(2), dp(3)) })
            }
            b.addView(row)
            i += 2
        }
    }
}
