package com.omni.loud

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 36, 28, 24) }
        root.addView(TextView(this).apply { text = "OMNI LOUD ANDROID"; textSize = 24f })
        root.addView(TextView(this).apply { text = "Floating controls can stay visible on Messenger screens, including outside calls. Enable overlay permission, then start the panel."; textSize = 15f; setPadding(0, 16, 0, 20) })
        root.addView(Button(this).apply {
            text = "1. Grant floating-window permission"
            setOnClickListener { if (!Settings.canDrawOverlays(this@MainActivity)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }
        })
        root.addView(Button(this).apply {
            text = "2. Start Omni Loud floating panel"
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) {
                    val i = Intent(this@MainActivity, OmniOverlayService::class.java)
                    if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
                } else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        })
        root.addView(Button(this).apply { text = "Stop floating panel"; setOnClickListener { stopService(Intent(this@MainActivity, OmniOverlayService::class.java)) } })
        root.addView(TextView(this).apply { text = "Prototype status: UI + DSP module included. It does NOT yet intercept Messenger's microphone stream. See README before testing."; setPadding(0, 24, 0, 0) })
        setContentView(root)
    }
}
