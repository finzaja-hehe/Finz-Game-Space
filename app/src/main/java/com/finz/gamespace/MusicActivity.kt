package com.finz.gamespace

import android.content.pm.ActivityInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MusicActivity : AppCompatActivity() {

    private val ui = Handler(Looper.getMainLooper())
    private var dragging = false
    private var accent = Color.WHITE

    private lateinit var tvStatus: TextView
    private lateinit var tvTitle: TextView
    private lateinit var tvPos: TextView
    private lateinit var tvDur: TextView
    private lateinit var seek: SeekBar
    private lateinit var btnPlay: TextView
    private lateinit var tgNext: TextView
    private lateinit var tgRepeat: TextView
    private val rows = ArrayList<LinearLayout>()
    private val badges = ArrayList<TextView>()

    private val tick = object : Runnable {
        override fun run() {
            updateProgress()
            ui.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        MusicPlayer.init(this)
        accent = Palette.a(this)
        window.setBackgroundDrawable(ColorDrawable(Palette.BG))
        window.statusBarColor = Palette.BG
        window.navigationBarColor = Palette.BG
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        MusicPlayer.onChange = { refresh() }
        refresh()
        ui.removeCallbacks(tick)
        ui.post(tick)
    }

    override fun onPause() {
        ui.removeCallbacks(tick)
        MusicPlayer.onChange = null
        super.onPause()
    }

    private fun buildUi(): View {
        val root = LinearLayout(this)
        root.orientation = LinearLayout.HORIZONTAL
        root.setPadding(dp(20), dp(16), dp(20), dp(16))

        val left = LinearLayout(this)
        left.orientation = LinearLayout.VERTICAL

        val head = tx("FINZ GAME SPACE", 11f, accent, true)
        head.letterSpacing = 0.3f
        left.addView(head)
        left.addView(tx("Musik", 24f, Color.WHITE, true))

        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(16), dp(14), dp(16), dp(14))
        card.background = box(Palette.PANEL, 16, Palette.alpha(accent, 120), 1)

        tvStatus = tx("Siap diputar", 11f, Palette.MUTED, false)
        tvTitle = tx("-", 18f, Color.WHITE, true)
        tvTitle.maxLines = 1
        tvTitle.ellipsize = TextUtils.TruncateAt.END
        card.addView(tvStatus)
        card.addView(tvTitle, lp(MATCH, WRAP, top = 2))

        val seekRow = LinearLayout(this)
        seekRow.gravity = Gravity.CENTER_VERTICAL
        tvPos = tx("0:00", 11f, Palette.MUTED, false)
        tvDur = tx("0:00", 11f, Palette.MUTED, false)
        seek = SeekBar(this)
        seek.max = 1
        seek.progressTintList = ColorStateList.valueOf(accent)
        seek.thumbTintList = ColorStateList.valueOf(accent)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) tvPos.text = fmt(progress)
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {
                dragging = true
            }

            override fun onStopTrackingTouch(sb: SeekBar?) {
                dragging = false
                MusicPlayer.seekTo(sb?.progress ?: 0)
            }
        })
        seekRow.addView(tvPos)
        seekRow.addView(seek, LinearLayout.LayoutParams(0, WRAP, 1f))
        seekRow.addView(tvDur)
        card.addView(seekRow, lp(MATCH, WRAP, top = 8))

        val controls = LinearLayout(this)
        controls.gravity = Gravity.CENTER_VERTICAL
        val btnPrev = pill("Sebelumnya", false) { MusicPlayer.prev(this) }
        btnPlay = pill("Putar", true) { MusicPlayer.togglePlay(this) }
        val btnNext = pill("Berikutnya", false) { MusicPlayer.next(this) }
        val btnStop = pill("Stop", false) { MusicPlayer.stop() }
        controls.addView(btnPrev, LinearLayout.LayoutParams(0, WRAP, 1f))
        controls.addView(btnPlay, lp(0, WRAP, 1f, left = 6))
        controls.addView(btnNext, lp(0, WRAP, 1f, left = 6))
        controls.addView(btnStop, lp(0, WRAP, 1f, left = 6))
        card.addView(controls, lp(MATCH, WRAP, top = 10))

        left.addView(card, lp(MATCH, WRAP, top = 12))

        tgNext = toggle { MusicPlayer.toggleAutoNext() }
        tgRepeat = toggle { MusicPlayer.toggleAutoRepeat() }
        left.addView(
            settingRow(
                "Ganti Musik Otomatis",
                "Lanjut ke lagu berikutnya saat lagu selesai",
                tgNext
            ), lp(MATCH, WRAP, top = 12)
        )
        left.addView(
            settingRow(
                "Putar Ulang Otomatis",
                "Ulang dari awal saat daftar habis (atau ulang lagu ini jika ganti otomatis mati)",
                tgRepeat
            ), lp(MATCH, WRAP, top = 8)
        )

        val leftScroll = ScrollView(this)
        leftScroll.isVerticalScrollBarEnabled = false
        leftScroll.addView(left, ViewGroup.LayoutParams(MATCH, WRAP))
        root.addView(leftScroll, LinearLayout.LayoutParams(0, MATCH, 5f))

        val right = LinearLayout(this)
        right.orientation = LinearLayout.VERTICAL
        right.addView(tx("Daftar Lagu", 14f, Color.WHITE, true))

        for ((i, t) in MusicPlayer.tracks.withIndex()) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(12), dp(12), dp(12), dp(12))
            row.setOnClickListener { MusicPlayer.play(this, i) }

            val num = tx((i + 1).toString(), 13f, Palette.MUTED, true)
            val name = tx(t.title, 14f, Color.WHITE, true)
            name.maxLines = 1
            name.ellipsize = TextUtils.TruncateAt.END
            val badge = tx("", 10f, accent, true)

            row.addView(num, LinearLayout.LayoutParams(dp(22), WRAP))
            row.addView(name, LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(badge)
            rows.add(row)
            badges.add(badge)
            right.addView(row, lp(MATCH, WRAP, top = 8))
        }

        val rightScroll = ScrollView(this)
        rightScroll.isVerticalScrollBarEnabled = false
        rightScroll.addView(right, ViewGroup.LayoutParams(MATCH, WRAP))
        root.addView(rightScroll, lp(0, MATCH, 4f, left = 20))

        return root
    }

    private fun settingRow(title: String, desc: String, tg: TextView): View {
        val row = LinearLayout(this)
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(14), dp(12), dp(14), dp(12))
        row.background = box(Palette.PANEL, 14, Palette.alpha(accent, 60), 1)

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(tx(title, 13f, Color.WHITE, true))
        col.addView(tx(desc, 11f, Palette.MUTED, false), lp(MATCH, WRAP, top = 2))

        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(tg, lp(WRAP, WRAP, left = 10))
        return row
    }

    private fun refresh() {
        val t = MusicPlayer.tracks[MusicPlayer.index]
        val st = MusicPlayer.state
        tvTitle.text = t.title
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
                box(Palette.alpha(accent, 45), 12, accent, 1)
            } else {
                box(Palette.PANEL, 12, Palette.alpha(accent, 40), 1)
            }
            badges[i].text = if (!active) "" else when (st) {
                PlayState.PLAYING -> "SEDANG DIPUTAR"
                PlayState.PAUSED -> "DIJEDA"
                else -> "MEMUAT"
            }
        }

        setToggle(tgNext, MusicPlayer.autoNext)
        setToggle(tgRepeat, MusicPlayer.autoRepeat)
        updateProgress()
    }

    private fun updateProgress() {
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
        tv.setTextColor(if (on) Color.WHITE else Palette.MUTED)
        tv.background = if (on) {
            box(Palette.alpha(accent, 200), 14, accent, 1)
        } else {
            box(Palette.BG2, 14, Palette.alpha(accent, 80), 1)
        }
    }

    private fun toggle(onClick: () -> Unit): TextView {
        val tv = tx("MATI", 11f, Palette.MUTED, true)
        tv.gravity = Gravity.CENTER
        tv.setPadding(dp(14), dp(7), dp(14), dp(7))
        tv.setOnClickListener { onClick() }
        return tv
    }

    private fun pill(label: String, filled: Boolean, onClick: () -> Unit): TextView {
        val tv = tx(label, 12f, Color.WHITE, true)
        tv.gravity = Gravity.CENTER
        tv.setPadding(dp(8), dp(10), dp(8), dp(10))
        tv.background = if (filled) {
            box(Palette.alpha(accent, 210), 14, accent, 1)
        } else {
            box(Palette.BG2, 14, Palette.alpha(accent, 120), 1)
        }
        tv.setOnClickListener { onClick() }
        return tv
    }

    private fun tx(s: String, size: Float, color: Int, bold: Boolean): TextView {
        val tv = TextView(this)
        tv.text = s
        tv.textSize = size
        tv.setTextColor(color)
        if (bold) tv.setTypeface(tv.typeface, android.graphics.Typeface.BOLD)
        return tv
    }

    private fun box(fill: Int, radiusDp: Int, stroke: Int, strokeDp: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(fill)
        g.cornerRadius = dp(radiusDp).toFloat()
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke)
        return g
    }

    private fun lp(w: Int, h: Int, weight: Float = 0f, left: Int = 0, top: Int = 0): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h, weight)
        p.leftMargin = dp(left)
        p.topMargin = dp(top)
        return p
    }

    private fun fmt(ms: Int): String {
        val total = if (ms < 0) 0 else ms / 1000
        return "%d:%02d".format(total / 60, total % 60)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
