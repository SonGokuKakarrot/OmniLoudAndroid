package com.omni.loud

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.*

class OmniOverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private val channel = "omni_loud_overlay"
    override fun onCreate() {
        super.onCreate(); createChannel(); startForeground(41, notification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        if (android.provider.Settings.canDrawOverlays(this)) showPanel()
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel, "Omni Loud", NotificationManager.IMPORTANCE_LOW))
    }
    private fun notification(): Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel) else Notification.Builder(this)
        return b.setContentTitle("Omni Loud is active").setContentText("Floating controls are available over your apps").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentIntent(pi).build()
    }
    private fun showPanel() {
        if (panel != null) return
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(14, 12, 14, 12); setBackgroundColor(Color.rgb(22, 22, 32)) }
        val header = TextView(this).apply { text = "☰  OMNI ACTIVE     ×"; setTextColor(Color.WHITE); textSize = 16f; setPadding(4, 4, 4, 12) }
        root.addView(header)
        header.setOnClickListener { stopSelf() }
        val presets = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("CALM", "LOUD", "MAX").forEach { name -> presets.addView(Button(this).apply { text = name; setOnClickListener { OmniSettings.preset(this@OmniOverlayService, name); rebuildSliders(root) } }, LinearLayout.LayoutParams(0, 42, 1f)) }
        root.addView(presets)
        rebuildSliders(root)
        val params = WindowManager.LayoutParams( if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 180; width = dp(300); height = WindowManager.LayoutParams.WRAP_CONTENT }
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        header.setOnTouchListener { _, e -> when (e.action) {
            MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=params.x; oy=params.y; true }
            MotionEvent.ACTION_MOVE -> { params.x=ox-(e.rawX-sx).toInt(); params.y=oy+(e.rawY-sy).toInt(); wm.updateViewLayout(root, params); true }
            else -> false
        } }
        panel = root; wm.addView(root, params)
    }
    private fun rebuildSliders(root: LinearLayout) {
        while (root.childCount > 2) root.removeViewAt(2)
        addSlider(root, "Mic gain", "gain", 0.5f, 3f, 1.7f)
        val labels = listOf("100 Hz", "250 Hz", "1 kHz", "3 kHz", "6 kHz", "12 kHz")
        val eqDefaults = floatArrayOf(2f, 1f, 2f, 3f, 2f, 1f)
        labels.forEachIndexed { i, label -> addSlider(root, "EQ $label", "eq$i", -6f, 6f, eqDefaults[i]) }
        addSlider(root, "Bass enhancement", "bass", 0f, 100f, 10f)
        addSlider(root, "Noise gate", "gate", 0f, 100f, 12f)
        addSlider(root, "De-esser", "deess", 0f, 100f, 20f)
        root.addView(TextView(this).apply { text = "Peak clipping guard: ON (safe output ceiling)\nControls saved; RTC integration is still required."; setTextColor(Color.LTGRAY); textSize = 11f; setPadding(2, 8, 2, 0) })
    }
    private fun addSlider(parent: LinearLayout, title: String, key: String, min: Float, max: Float, fallback: Float) {
        val label = TextView(this).apply { setTextColor(Color.WHITE); textSize = 12f }
        val seek = SeekBar(this).apply { this.max = 1000; progress = (((OmniSettings.get(this@OmniOverlayService, key, fallback)-min)/(max-min).coerceAtLeast(0.0001f))*1000).toInt().coerceIn(0,1000) }
        fun update(v: Float) { label.text = "$title: ${"%.1f".format(v)}"; OmniSettings.set(this, key, v) }
        update(min + (max-min)*seek.progress/1000f)
        seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { if (fromUser) update(min+(max-min)*p/1000f) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        parent.addView(label); parent.addView(seek)
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    override fun onDestroy() { panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }; panel=null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
