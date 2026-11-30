package com.finz.gamespace

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.max

object LiveLayers {

    private class Hold(
        val sig: String,
        val root: FrameLayout,
        val lp: WindowManager.LayoutParams,
        val content: View
    ) {
        var frame: View? = null
    }

    val IDS = arrayOf("health", "sub", "poll", "chat")
    val NAMES = arrayOf("Badge Kesehatan", "Subathon", "Polling", "Layer Chat")
    private val holds = HashMap<String, Hold>()
    private var app: Context? = null
    private var wm: WindowManager? = null
    private var editId = ""
    private var editBar: View? = null
    private val ui = Handler(Looper.getMainLooper())

    var afterEdit: (() -> Unit)? = null

    private val NORMAL = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

    fun nameOf(id: String): String = NAMES[IDS.indexOf(id).coerceAtLeast(0)]

    fun sync(ctx: Context) {
        val c = ctx.applicationContext
        app = c
        wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (!Settings.canDrawOverlays(c)) return
        val r = KeyMapStore.real(c)
        for (id in IDS) {
            val want = LiveStore.on(c, id) || id == editId
            val sig = if (id == "chat") LiveStore.str(c, "chat_url", "") else ""
            var h = holds[id]
            if (!want) {
                if (h != null) remove(id)
                continue
            }
            if (h != null && h.sig != sig) {
                remove(id)
                h = null
            }
            if (h == null) h = create(c, id, sig)
            if (h != null && id != editId) place(h, id, r, c)
        }
    }

    private fun place(h: Hold, id: String, r: IntArray, c: Context) {
        val minPx = (40 * c.resources.displayMetrics.density).toInt()
        val p = LiveStore.pos(c, id)
        h.lp.x = (p[0] * r[0]).toInt()
        h.lp.y = (p[1] * r[1]).toInt()
        h.lp.width = max(minPx, (p[2] * r[0]).toInt())
        h.lp.height = max(minPx, (p[3] * r[1]).toInt())
        if (h.root.isAttachedToWindow) {
            try { wm?.updateViewLayout(h.root, h.lp) } catch (e: Exception) {}
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun chat(c: Context): View {
        val v = WebView(c)
        v.setBackgroundColor(Color.TRANSPARENT)
        v.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        val s = v.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        v.webViewClient = WebViewClient()
        v.isVerticalScrollBarEnabled = false
        val u = LiveStore.str(c, "chat_url", "").trim()
        if (u.isEmpty()) {
            v.loadData(
                "<html><body style='color:#fff;font:14px sans-serif'>Tempel link chat di Live Center</body></html>",
                "text/html", "UTF-8"
            )
        } else {
            v.loadUrl(if (u.startsWith("http")) u else "https://$u")
        }
        return v
    }

    private fun create(c: Context, id: String, sig: String): Hold? {
        val w = wm ?: return null
        val content: View = when (id) {
            "health" -> HealthView(c)
            "sub" -> SubView(c)
            "poll" -> PollView(c)
            else -> chat(c)
        }
        val root = FrameLayout(c)
        root.addView(content, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        val lp = WindowManager.LayoutParams(
            1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, NORMAL, PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        val h = Hold(sig, root, lp, content)
        place(h, id, KeyMapStore.real(c), c)
        try {
            w.addView(root, lp)
        } catch (e: Exception) {
            return null
        }
        holds[id] = h
        return h
    }

    private fun remove(id: String) {
        val h = holds.remove(id) ?: return
        try { wm?.removeView(h.root) } catch (e: Exception) {}
        val v = h.content
        if (v is WebView) {
            try {
                v.loadUrl("about:blank")
                v.destroy()
            } catch (e: Exception) {
            }
        }
    }

    fun destroyAll() {
        editBar?.let { try { wm?.removeView(it) } catch (e: Exception) {} }
        editBar = null
        editId = ""
        afterEdit = null
        for (id in holds.keys.toList()) remove(id)
    }

    private fun fireAfter() {
        val cb = afterEdit
        afterEdit = null
        if (cb != null) ui.post { cb() }
    }

    fun startEdit(ctx: Context, id: String) {
        val c = ctx.applicationContext
        app = c
        wm = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (!Settings.canDrawOverlays(c)) {
            Toast.makeText(c, "Izinkan 'Tampil di atas aplikasi lain' dulu (menu Izin)", Toast.LENGTH_LONG).show()
            fireAfter()
            return
        }
        endEdit(false, true)
        editId = id
        sync(c)
        val h = holds[id]
        if (h == null) {
            editId = ""
            fireAfter()
            return
        }
        val minPx = (40 * c.resources.displayMetrics.density).toInt()
        val fr = EditFrame(
            c, nameOf(id),
            { dx, dy ->
                h.lp.x += dx
                h.lp.y += dy
                try { wm?.updateViewLayout(h.root, h.lp) } catch (e: Exception) {}
            },
            { dx, dy ->
                h.lp.width = max(minPx, h.lp.width + dx)
                h.lp.height = max(minPx, h.lp.height + dy)
                try { wm?.updateViewLayout(h.root, h.lp) } catch (e: Exception) {}
            },
            { f ->
                val cx = h.lp.x + h.lp.width / 2f
                val cy = h.lp.y + h.lp.height / 2f
                val nw = max(minPx, (h.lp.width * f).toInt())
                val nh = max(minPx, (h.lp.height * f).toInt())
                h.lp.width = nw
                h.lp.height = nh
                h.lp.x = (cx - nw / 2f).toInt()
                h.lp.y = (cy - nh / 2f).toInt()
                try { wm?.updateViewLayout(h.root, h.lp) } catch (e: Exception) {}
            }
        )
        h.root.addView(fr, FrameLayout.LayoutParams(-1, -1))
        h.frame = fr
        h.lp.flags = h.lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        try { wm?.updateViewLayout(h.root, h.lp) } catch (e: Exception) {}
        showEditBar(c, nameOf(id))
    }

    fun endEdit(save: Boolean, silent: Boolean = false) {
        if (editId.isEmpty()) return
        val id = editId
        val c = app
        val h = holds[id]
        if (h != null) {
            if (save && c != null) {
                val r = KeyMapStore.real(c)
                LiveStore.setPos(
                    c, id,
                    floatArrayOf(
                        (h.lp.x / r[0].toFloat()).coerceIn(0f, 0.98f),
                        (h.lp.y / r[1].toFloat()).coerceIn(0f, 0.98f),
                        (h.lp.width / r[0].toFloat()).coerceIn(0.05f, 1f),
                        (h.lp.height / r[1].toFloat()).coerceIn(0.04f, 1f)
                    )
                )
            }
            h.frame?.let { h.root.removeView(it) }
            h.frame = null
            h.lp.flags = h.lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            try { wm?.updateViewLayout(h.root, h.lp) } catch (e: Exception) {}
        }
        editBar?.let { try { wm?.removeView(it) } catch (e: Exception) {} }
        editBar = null
        editId = ""
        if (c != null) sync(c)
        if (!silent) fireAfter()
    }

    private fun editBtn(kit: OverlayKit, label: String, main: Boolean, action: () -> Unit): TextView {
        val t = kit.tx(label, 12f, Color.WHITE, true)
        t.gravity = Gravity.CENTER
        t.background = if (main) kit.grad(10) else kit.box(0xFF1F2430.toInt(), 10, kit.accent, 1)
        t.setPadding(kit.dp(14), kit.dp(8), kit.dp(14), kit.dp(8))
        t.setOnClickListener { action() }
        return t
    }

    private fun showEditBar(c: Context, name: String) {
        val kit = OverlayKit(c)
        val row = LinearLayout(c)
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = kit.box(0xF012151C.toInt(), 16, kit.accent, 1)
        row.setPadding(kit.dp(12), kit.dp(8), kit.dp(12), kit.dp(8))
        row.addView(
            kit.tx("Atur: $name", 12f, Color.WHITE, true),
            LinearLayout.LayoutParams(kit.WRAP, kit.WRAP).apply { rightMargin = kit.dp(10) }
        )
        row.addView(
            editBtn(kit, "Simpan", true) { endEdit(true) },
            LinearLayout.LayoutParams(kit.WRAP, kit.WRAP).apply { rightMargin = kit.dp(6) }
        )
        row.addView(editBtn(kit, "Batal", false) { endEdit(false) })
        val p = WindowManager.LayoutParams(
            kit.WRAP, kit.WRAP, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        p.y = kit.dp(8)
        try {
            wm?.addView(row, p)
            editBar = row
        } catch (e: Exception) {
        }
    }
}
