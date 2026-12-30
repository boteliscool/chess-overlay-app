package com.chess.overlay
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File
class MainActivity : AppCompatActivity() {
    private val overlayFile = File("/storage/emulated/0/chess_overlay.json")
    private val engineFile = File("/storage/emulated/0/chess_engine.json")
    private var selectedSide = "White"
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); setContentView(R.layout.activity_main)
        val sideBtn = findViewById<Button>(R.id.btnSideToggle)
        val startBtn = findViewById<Button>(R.id.btnStartOverlay)
        val stopBtn = findViewById<Button>(R.id.btnStopOverlay)
        val moveTv = findViewById<TextView>(R.id.tvBestMove)
        selectedSide = readCurrentSide(); renderSideButton(sideBtn)
        sideBtn.setOnClickListener {
            selectedSide = if (selectedSide == "White") "Black" else "White"
            renderSideButton(sideBtn); writeSideToOverlay(selectedSide)
            moveTv.text = "Locked to $selectedSide"
        }
        startBtn.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return@setOnClickListener
            }
            writeSideToOverlay(selectedSide)
            startService(Intent(this, OverlayService::class.java).putExtra("side", selectedSide))
        }
        stopBtn.setOnClickListener { stopService(Intent(this, OverlayService::class.java)) }
        if (engineFile.exists()) runCatching {
            val obj = JSONObject(engineFile.readText())
            moveTv.text = "${obj.optString("side", selectedSide)} move: ${obj.optString("san", obj.optString("bestmove", "-"))}"
        }
    }
    private fun renderSideButton(btn: Button) { btn.text = if (selectedSide == "White") "Side: WHITE (Tap for Black)" else "Side: BLACK (Tap for White)" }
    private fun readCurrentSide(): String = if (!overlayFile.exists()) "White" else runCatching {
        if (JSONObject(overlayFile.readText()).optString("side", "White").equals("Black", true)) "Black" else "White"
    }.getOrDefault("White")
    private fun writeSideToOverlay(side: String) = runCatching {
        val obj = if (overlayFile.exists()) JSONObject(overlayFile.readText()) else JSONObject()
        obj.put("side", side); obj.put("ts", System.currentTimeMillis() / 1000.0)
        val tmp = File(overlayFile.parentFile, "chess_overlay.json.tmp")
        tmp.writeText(obj.toString()); tmp.renameTo(overlayFile)
    }
}
