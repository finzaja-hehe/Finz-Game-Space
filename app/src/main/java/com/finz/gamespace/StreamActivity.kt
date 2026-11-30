package com.finz.gamespace

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class StreamActivity : AppCompatActivity() {

    private lateinit var kit: OverlayKit

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        kit = OverlayKit(this)
        window.setBackgroundDrawable(ColorDrawable(Palette.BG))
        window.statusBarColor = Palette.BG
        window.navigationBarColor = Palette.BG
    }

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun btn(label: String, action: () -> Unit): TextView =
        kit.tx(label, 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = kit.grad(12)
            setPadding(dp(14), dp(9), dp(14), dp(9))
            setOnClickListener { action() }
        }

    private fun build() {
        val ui = StreamUi(
            this, kit,
            { id ->
                StreamLayers.afterEdit = null
                StreamLayers.startEdit(this, id)
            },
            { id ->
                StreamLayers.afterPick = null
                startActivity(Intent(this, MediaPickActivity::class.java).putExtra("id", id))
            }
        )
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(18), dp(14), dp(18), dp(10))
        val head = LinearLayout(this)
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(kit.tx("Stream Studio", 24f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(
            btn("Live Center") { startActivity(Intent(this, LiveActivity::class.java)) },
            LinearLayout.LayoutParams(-2, -2).apply { rightMargin = dp(8) }
        )
        head.addView(btn("Game Booster") { startActivity(Intent(this, BoostActivity::class.java)) })
        root.addView(head)
        root.addView(ui.view, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        setContentView(root)
    }
}
