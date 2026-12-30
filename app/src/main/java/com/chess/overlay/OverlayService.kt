package com.chess.overlay
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.*
import android.widget.Button
import android.widget.TextView
import org.json.JSONObject
import java.io.File
class OverlayService : Service() {
    private lateinit var wm: WindowManager; private var bubbleView: View? = null
    private val handler = Handler(Looper.getMainLooper()); private var side = "White"
    private val engineFile = File("/storage/emulated/0/chess_engine.json")
    private val overlayFile = File("/storage/emulated/0/chess_overlay.json")
    private val pollRunnable = object : Runnable { override fun run() { refreshMove(); handler.postDelayed(this, 400) } }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        side = intent?.getStringExtra("side") ?: side
        if (bubbleView == null) { createBubble(); handler.post(pollRunnable) } else updateSideBadge()
        return START_STICKY
    }
    private fun createBubble() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_bubble, null)
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.START; x = 40; y = 240
        }
        view.findViewById<Button>(R.id.btnOverlaySide).setOnClickListener {
            side = if (side == "White") "Black" else "White"; updateSideBadge(); writeSide(side)
        }
        var dX = 0f; var dY = 0f
        view.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dX = params.x - e.rawX; dY = params.y - e.rawY; true }
                MotionEvent.ACTION_MOVE -> { params.x = (e.rawX + dX).toInt(); params.y = (e.rawY + dY).toInt(); wm.updateViewLayout(v, params); true }
                else -> false
            }
        }
        wm.addView(view, params); bubbleView = view; updateSideBadge()
    }
    private fun updateSideBadge() { bubbleView?.findViewById<Button>(R.id.btnOverlaySide)?.text = if (side == "White") "W" else "B" }
    private fun writeSide(newSide: String) = runCatching {
        val obj = if (overlayFile.exists()) JSONObject(overlayFile.readText()) else JSONObject()
        obj.put("side", newSide); obj.put("ts", System.currentTimeMillis() / 1000.0)
        val tmp = File(overlayFile.parentFile, "chess_overlay.json.tmp")
        tmp.writeText(obj.toString()); tmp.renameTo(overlayFile)
    }
    private fun refreshMove() {
        val tv = bubbleView?.findViewById<TextView>(R.id.tvOverlayMove) ?: return
        if (!engineFile.exists()) { tv.text = "$side: --"; return }
        runCatching {
            val obj = JSONObject(engineFile.readText())
            if (!obj.optString("side", side).equals(side, true)) { tv.text = "$side: waiting..."; return }
            val best = obj.optString("bestmove", "--"); val san = obj.optString("san", best)
            tv.text = "$side: $san ($best)"
        }
    }
    override fun onDestroy() { handler.removeCallbacks(pollRunnable); bubbleView?.let { wm.removeView(it) }; bubbleView = null; super.onDestroy() }
}
