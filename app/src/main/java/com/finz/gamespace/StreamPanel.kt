package com.finz.gamespace

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class StreamPanel(
    private val ctx: Context,
    private val wm: WindowManager,
    private val kit: OverlayKit
) {
    private var host: PanelHost? = null

    fun hide() {
        host?.hide()
        host = null
    }

    private fun btn(label: String, action: () -> Unit): TextView =
        kit.tx(label, 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = kit.grad(12)
            setPadding(kit.dp(8), kit.dp(10), kit.dp(8), kit.dp(10))
            setOnClickListener { action() }
        }

    fun show() {
        if (host != null) return
        val ui = StreamUi(ctx, kit, { id -> edit(id) }, { id -> pick(id) })
        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL
        val row = LinearLayout(ctx)
        row.addView(btn("Live Center") {
            hide()
            LivePanel(ctx, wm, kit).show()
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = kit.dp(4) })
        row.addView(btn("Game Booster") {
            hide()
            BoostPanel(ctx, wm, kit).show()
        }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(row)
        col.addView(ui.view, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = kit.dp(6) })
        val h = PanelHost(ctx, wm, kit, "STREAM STUDIO", col, 420) { host = null }
        host = h
        h.show()
    }

    private fun edit(id: Int) {
        hide()
        StreamLayers.afterEdit = { show() }
        StreamLayers.startEdit(ctx, id)
    }

    private fun pick(id: Int) {
        hide()
        StreamLayers.afterPick = { show() }
        ctx.startActivity(
            Intent(ctx, MediaPickActivity::class.java).putExtra("id", id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
