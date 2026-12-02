package com.finz.gamespace

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class MusicPanel(
    private val ctx: Context,
    private val wm: WindowManager,
    private val kit: OverlayKit
) {
    private var host: PanelHost? = null

    fun hide() {
        host?.hide()
        host = null
    }

    fun show() {
        if (host != null) return
        val h = PanelHost(ctx, wm, kit, "MUSIK", MusicUi(ctx, kit).view, 440) { host = null }
        host = h
        h.show()
    }
}

class MusicUi(private val ctx: Context, private val kit: OverlayKit) {

    private val ui = Handler(Looper.getMainLooper())
    private var dragging = false

    private val tvStatus = kit.tx("Siap diputar", 11f, kit.muted)
    private val tvTitle = kit.tx("-", 16f, Color.WHITE, true)
    private val tvPos = kit.tx("0:00", 11f, kit.muted)
    private val tvDur = kit.tx("0:00", 11f, kit.muted)
    private val seek = SeekBar(ctx)
    private val btnPlay = kit.tx("Putar", 12f, Color.WHITE, true)
    private val tgNext = kit.tx("MATI", 11f, kit.muted, true)
    private val tgRepeat = kit.tx("MATI", 11f, kit.muted, true)
    private val rows = ArrayList<LinearLayout>()
    private val badges = ArrayList<TextView>()

    private val tick = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 500)
        }
    }

    val view: View = build()

    private fun lp(w: Int, h: Int, weight: Float = 0f, left: Int = 0, top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h, weight)
        p.leftMargin = kit.dp(left)
        p.topMargin = kit.dp(top)
        return p
    }

    private fun style(tv: TextView, filled: Boolean) {
        tv.gravity = Gravity.CENTER
        tv.setPadding(kit.dp(6), kit.dp(9), kit.dp(6), kit.dp(9))
        tv.background = if (filled) {
            kit.box(Palette.alpha(kit.accent, 210), 12, kit.accent, 1)
        } else {
            kit.box(0xFF0C0724.toInt(), 12, Palette.alpha(kit.accent, 120), 1)
        }
    }

    private fun btn(tv: TextView, filled: Boolean, onClick: () -> Unit): TextView {
        style(tv, filled)
        tv.setOnClickListener {
            onClick()
            refresh()
        }
        return tv
    }

    private fun settingRow(title: String, desc: String, tg: TextView, onClick: () -> Unit): View {
        val row = LinearLayout(ctx)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(kit.dp(12), kit.dp(10), kit.dp(12), kit.dp(10))
        row.background = kit.box(0xFF140C34.toInt(), 12, Palette.alpha(kit.accent, 60), 1)

        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.addView(kit.tx(title, 12f, Color.WHITE, true))
        col.addView(kit.tx(desc, 10f, kit.muted), lp(-1, kit.WRAP, top = 2))
        row.addView(col, LinearLayout.LayoutParams(0, kit.WRAP, 1f))

        tg.gravity = Gravity.CENTER
        tg.setPadding(kit.dp(12), kit.dp(6), kit.dp(12), kit.dp(6))
        tg.setOnClickListener {
            onClick()
            refresh()
        }
        row.addView(tg, lp(kit.WRAP, kit.WRAP, left = 8))
        return row
    }

    private fun build(): View {
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(kit.dp(2), kit.dp(2), kit.dp(2), kit.dp(8))

        // kartu sedang diputar
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(kit.dp(12), kit.dp(10), kit.dp(12), kit.dp(10))
        card.background = kit.box(0xFF140C34.toInt(), 14, Palette.alpha(kit.accent, 120), 1)
        tvTitle.maxLines = 1
        tvTitle.ellipsize = TextUtils.TruncateAt.END
        card.addView(tvStatus)
        card.addView(tvTitle, lp(-1, kit.WRAP, top = 2))

        val sr = LinearLayout(ctx)
        sr.gravity = Gravity.CENTER_VERTICAL
        seek.max = 1
        seek.progressTintList = ColorStateList.valueOf(kit.accent)
        seek.thumbTintList = ColorStateList.valueOf(Color.WHITE)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) tvPos.text = fmt(p)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {
                dragging = true
            }

            override fun onStopTrackingTouch(s: SeekBar?) {
                dragging = false
                MusicPlayer.seekTo(s?.progress ?: 0)
            }
        })
        sr.addView(tvPos)
        sr.addView(seek, LinearLayout.LayoutParams(0, kit.WRAP, 1f))
        sr.addView(tvDur)
        card.addView(sr, lp(-1, kit.WRAP, top = 6))

        val ctl = LinearLayout(ctx)
        ctl.gravity = Gravity.CENTER_VERTICAL
        val bPrev = btn(kit.tx("Sebelumnya", 11f, Color.WHITE, true), false) { MusicPlayer.prev(ctx) }
        val bPlay = btn(btnPlay, true) { MusicPlayer.togglePlay(ctx) }
        val bNext = btn(kit.tx("Berikutnya", 11f, Color.WHITE, true), false) { MusicPlayer.next(ctx) }
        val bStop = btn(kit.tx("Stop", 11f, Color.WHITE, true), false) { MusicPlayer.stop() }
        ctl.addView(bPrev, LinearLayout.LayoutParams(0, kit.WRAP, 1f))
        ctl.addView(bPlay, lp(0, kit.WRAP, 1f, left = 5))
        ctl.addView(bNext, lp(0, kit.WRAP, 1f, left = 5))
        ctl.addView(bStop, lp(0, kit.WRAP, 1f, left = 5))
        card.addView(ctl, lp(-1, kit.WRAP, top = 8))
        col.addView(card, lp(-1, kit.WRAP))

        // pengaturan otomatis
        col.addView(
            settingRow("Ganti Musik Otomatis", "Lanjut ke lagu berikutnya saat lagu selesai", tgNext) {
                MusicPlayer.toggleAutoNext()
            }, lp(-1, kit.WRAP, top = 8)
        )
        col.addView(
            settingRow(
                "Putar Ulang Otomatis",
                "Ulang dari awal saat daftar habis (atau ulang lagu ini jika ganti otomatis mati)",
                tgRepeat
            ) { MusicPlayer.toggleAutoRepeat() }, lp(-1, kit.WRAP, top = 6)
        )

        // daftar lagu
        col.addView(kit.tx("Daftar Lagu", 12f, Color.WHITE, true), lp(-1, kit.WRAP, top = 12))
        for ((i, t) in MusicPlayer.tracks.withIndex()) {
            val row = LinearLayout(ctx)
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(kit.dp(10), kit.dp(10), kit.dp(10), kit.dp(10))
            row.setOnClickListener {
                MusicPlayer.play(ctx, i)
                refresh()
            }
            val num = kit.tx((i + 1).toString(), 12f, kit.muted, true)
            val name = kit.tx(t.title, 13f, Color.WHITE, true)
            name.maxLines = 1
            name.ellipsize = TextUtils.TruncateAt.END
            val badge = kit.tx("", 9f, kit.accent, true)
            row.addView(num, LinearLayout.LayoutParams(kit.dp(20), kit.WRAP))
            row.addView(name, LinearLayout.LayoutParams(0, kit.WRAP, 1f))
            row.addView(badge)
            rows.add(row)
            badges.add(badge)
            col.addView(row, lp(-1, kit.WRAP, top = 6))
        }

        val sv = ScrollView(ctx)
        sv.isVerticalScrollBarEnabled = false
        sv.overScrollMode = View.OVER_SCROLL_NEVER
        sv.addView(col)
        sv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                MusicPlayer.init(ctx)
                ui.removeCallbacks(tick)
                ui.post(tick)
            }

            override fun onViewDetachedFromWindow(v: View) {
                ui.removeCallbacks(tick)
            }
        })
        return sv
    }

    private fun refresh() {
        val st = MusicPlayer.state
        tvTitle.text = MusicPlayer.tracks[MusicPlayer.index].title
        tvStatus.text = when (st) {
            PlayState.LOADING -> "Memuat..."
            PlayState.PLAYING -> "Sedang diputar"
            PlayState.PAUSED -> "Dijeda"
            PlayState.IDLE -> "Siap diputar"
        }
        btnPlay.text = if (st == PlayState.PLAYING) "Jeda" else "Putar"

        for (i in rows.indices) {
            val current = i == MusicPlayer.index
            val active = current && st != PlayState.IDLE
            rows[i].background = if (current) {
                kit.box(Palette.alpha(kit.accent, 45), 10, kit.accent, 1)
            } else {
                kit.box(0xFF140C34.toInt(), 10, Palette.alpha(kit.accent, 40), 1)
            }
            badges[i].text = if (!active) "" else when (st) {
                PlayState.PLAYING -> "SEDANG DIPUTAR"
                PlayState.PAUSED -> "DIJEDA"
                else -> "MEMUAT"
            }
        }

        setToggle(tgNext, MusicPlayer.autoNext)
        setToggle(tgRepeat, MusicPlayer.autoRepeat)

        val d = MusicPlayer.duration()
        val p = MusicPlayer.position()
        val m = if (d > 0) d else 1
        if (seek.max != m) seek.max = m
        seek.isEnabled = d > 0
        if (!dragging) {
            seek.progress = if (p > m) m else p
            tvPos.text = fmt(p)
        }
        tvDur.text = fmt(d)
    }

    private fun setToggle(tv: TextView, on: Boolean) {
        tv.text = if (on) "AKTIF" else "MATI"
        tv.setTextColor(if (on) Color.WHITE else kit.muted)
        tv.background = if (on) {
            kit.box(Palette.alpha(kit.accent, 200), 12, kit.accent, 1)
        } else {
            kit.box(0xFF0C0724.toInt(), 12, Palette.alpha(kit.accent, 80), 1)
        }
    }

    private fun fmt(ms: Int): String {
        val total = if (ms < 0) 0 else ms / 1000
        return "%d:%02d".format(total / 60, total % 60)
    }
}
