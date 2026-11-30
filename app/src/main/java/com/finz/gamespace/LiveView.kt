package com.finz.gamespace

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.TextPaint
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private fun fitText(p: TextPaint, s: String, maxW: Float, minSize: Float) {
    while (p.measureText(s) > maxW && p.textSize > minSize) p.textSize = p.textSize - 0.5f
}

class HealthView(ctx: Context) : LoopView(ctx, 1000L) {

    private val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val d = resources.displayMetrics.density

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Ping.start()
    }

    override fun onDraw(c: Canvas) {
        val h = LiveHealth.grade(context)
        val w = width.toFloat()
        val ht = height.toFloat()
        rect.set(0f, 0f, w, ht)
        bg.style = Paint.Style.FILL
        bg.color = 0xCC070419.toInt()
        c.drawRoundRect(rect, ht / 2f, ht / 2f, bg)
        val col = when (h.level) {
            0 -> 0xFF22E58B.toInt()
            1 -> 0xFFFFE600.toInt()
            else -> 0xFFFF5B5B.toInt()
        }
        bg.color = Palette.alpha(col, 70)
        c.drawCircle(ht * 0.5f, ht / 2f, ht * 0.32f, bg)
        bg.color = col
        c.drawCircle(ht * 0.5f, ht / 2f, ht * 0.2f, bg)
        val up = if (h.up < 0) "--" else if (h.up >= 1000) "%.1fMb".format(h.up / 1000f) else "${h.up}kb"
        val pg = if (h.ping < 0) "--" else h.ping.toString()
        val fp = if (h.fps < 0) "--" else h.fps.toString()
        val s = "UP $up   PING $pg   FPS $fp"
        p.style = Paint.Style.FILL
        p.isFakeBoldText = true
        p.color = Color.WHITE
        p.textSize = min(13f * d, ht * 0.5f)
        p.setShadowLayer(2f * d, 0f, 0f, Color.BLACK)
        fitText(p, s, w - ht * 1.1f - 8 * d, 6 * d)
        c.drawText(s, ht * 0.95f, ht / 2f - (p.ascent() + p.descent()) / 2f, p)
    }
}

class SubView(ctx: Context) : LoopView(ctx, 500L) {

    private val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val d = resources.displayMetrics.density

    override fun onDraw(c: Canvas) {
        val end = LiveStore.long(context, "sub_end", 0L)
        val txt = if (end <= 0L) {
            "--:--:--"
        } else {
            val left = (end - System.currentTimeMillis()) / 1000
            if (left <= 0) "SELESAI"
            else String.format(Locale.US, "%02d:%02d:%02d", left / 3600, (left % 3600) / 60, left % 60)
        }
        val w = width.toFloat()
        val h = height.toFloat()
        rect.set(0f, 0f, w, h)
        bg.style = Paint.Style.FILL
        bg.shader = LinearGradient(
            0f, 0f, w, h, Palette.alpha(Palette.a(context), 210), Palette.alpha(Palette.b(context), 210),
            Shader.TileMode.CLAMP
        )
        c.drawRoundRect(rect, 14 * d, 14 * d, bg)
        bg.shader = null
        p.style = Paint.Style.FILL
        p.isFakeBoldText = true
        p.color = Color.WHITE
        p.textAlign = Paint.Align.CENTER
        p.setShadowLayer(3f * d, 0f, 0f, Color.BLACK)
        p.textSize = min(11f * d, h * 0.22f)
        c.drawText("SUBATHON", w / 2f, h * 0.30f, p)
        p.textSize = min(26f * d, h * 0.5f)
        fitText(p, txt, w - 12 * d, 8 * d)
        c.drawText(txt, w / 2f, h * 0.78f, p)
    }
}

class PollView(ctx: Context) : LoopView(ctx, 500L) {

    private val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val d = resources.displayMetrics.density

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        rect.set(0f, 0f, w, h)
        bg.style = Paint.Style.FILL
        bg.color = 0xCC080414.toInt()
        c.drawRoundRect(rect, 14 * d, 14 * d, bg)
        val q = LiveStore.str(context, "poll_q", "")
        val opts = ArrayList<Int>()
        for (i in 0..3) if (LiveStore.str(context, "poll_o$i", "").isNotBlank()) opts.add(i)
        var total = 0
        for (i in opts) total += LiveStore.int(context, "poll_v$i", 0)
        p.style = Paint.Style.FILL
        p.isFakeBoldText = true
        p.color = Color.WHITE
        p.textAlign = Paint.Align.LEFT
        p.setShadowLayer(2f * d, 0f, 0f, Color.BLACK)
        p.textSize = min(14f * d, h * 0.11f)
        fitText(p, q, w - 20 * d, 7 * d)
        c.drawText(q, 10 * d, h * 0.13f, p)
        if (opts.isEmpty()) return
        val top = h * 0.2f
        val rowH = (h - top - 8 * d) / opts.size
        for (k in opts.indices) {
            val i = opts[k]
            val v = LiveStore.int(context, "poll_v$i", 0)
            val pct = if (total > 0) v * 100 / total else 0
            val y0 = top + k * rowH
            val bw = w - 20 * d
            rect.set(10 * d, y0 + 3 * d, 10 * d + bw, y0 + rowH - 3 * d)
            bg.color = 0x33FFFFFF
            c.drawRoundRect(rect, 8 * d, 8 * d, bg)
            if (pct > 0) {
                rect.set(10 * d, y0 + 3 * d, 10 * d + bw * pct / 100f, y0 + rowH - 3 * d)
                bg.shader = LinearGradient(
                    0f, 0f, w, 0f, Palette.a(context), Palette.b(context), Shader.TileMode.CLAMP
                )
                c.drawRoundRect(rect, 8 * d, 8 * d, bg)
                bg.shader = null
            }
            p.textSize = min(12f * d, rowH * 0.45f)
            val label = LiveStore.str(context, "poll_o$i", "")
            val right = "$v ($pct%)"
            val ty = y0 + rowH / 2f - (p.ascent() + p.descent()) / 2f
            p.textAlign = Paint.Align.LEFT
            c.drawText(label, 16 * d, ty, p)
            p.textAlign = Paint.Align.RIGHT
            c.drawText(right, w - 16 * d, ty, p)
        }
    }
}
