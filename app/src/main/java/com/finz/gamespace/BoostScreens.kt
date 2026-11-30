package com.finz.gamespace

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

class BoostActivity : AppCompatActivity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val kit = OverlayKit(this)
        window.setBackgroundDrawable(ColorDrawable(Palette.BG))
        window.statusBarColor = Palette.BG
        window.navigationBarColor = Palette.BG
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(18), dp(14), dp(18), dp(10))
        root.addView(kit.tx("Game Booster", 24f, Color.WHITE, true))
        root.addView(BoostUi(this, kit).view, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = dp(8) })
        setContentView(root)
    }
}

class BoostPanel(
    private val ctx: android.content.Context,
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
        val h = PanelHost(ctx, wm, kit, "GAME BOOSTER", BoostUi(ctx, kit).view, 420) { host = null }
        host = h
        h.show()
    }
}
