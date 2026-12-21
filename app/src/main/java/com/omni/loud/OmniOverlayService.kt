package com.omni.loud

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.omni.loud.ui.overlay.FloatingOverlayPanel
import com.omni.loud.ui.theme.OmniLoudTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground overlay service rendering the draggable Jetpack Compose [FloatingOverlayPanel]
 * over other apps (including Facebook Messenger screens in and out of calls).
 *
 * Uses `specialUse` foreground service type for Android 14/15 compliance, exposes a Stop
 * action in its low-priority notification, clamps drag positions on screen, and persists
 * state & position across restarts via [OmniSettings].
 */
class OmniOverlayService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {

    private lateinit var windowManager: WindowManager
    private var composeView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private val _viewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore
        get() = _viewModelStore

    private var posX = 24f
    private var posY = 220f

    override fun onCreate() {
        savedStateRegistryController.performRestore(null)
        super.onCreate()
        OmniSettings.ensureLoaded(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startAsForeground()

        val initialState = OmniSettings.state.value
        posX = initialState.overlayX.toFloat()
        posY = initialState.overlayY.toFloat()

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        attachOverlay()
        _isRunning.value = true

        lifecycleScope.launch {
            OmniSettings.state.collect { state ->
                updateNotification(state.masterEnabled)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MASTER -> {
                val cur = OmniSettings.ensureLoaded(this)
                OmniSettings.setMasterEnabled(this, !cur.masterEnabled)
            }
        }
        return START_STICKY
    }

    private fun attachOverlay() {
        if (composeView != null) return

        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - 96).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - 120).coerceAtLeast(0)
        posX = posX.coerceIn(0f, maxX.toFloat())
        posY = posY.coerceIn(48f, maxY.toFloat())

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = posX.toInt()
            y = posY.toInt()
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(this@OmniOverlayService))
            setViewTreeLifecycleOwner(this@OmniOverlayService)
            setViewTreeViewModelStoreOwner(this@OmniOverlayService)
            setViewTreeSavedStateRegistryOwner(this@OmniOverlayService)
            setContent {
                OmniLoudTheme {
                    val state by OmniSettings.state.collectAsState()
                    FloatingOverlayPanel(
                        state = state,
                        onDrag = { dx, dy ->
                            // Because gravity is TOP|END, dragging right decreases x offset
                            val curMetrics = resources.displayMetrics
                            val boundX = (curMetrics.widthPixels - 100).coerceAtLeast(0).toFloat()
                            val boundY = (curMetrics.heightPixels - 120).coerceAtLeast(0).toFloat()
                            posX = (posX - dx).coerceIn(0f, boundX)
                            posY = (posY + dy).coerceIn(48f, boundY)
                            params.x = posX.toInt()
                            params.y = posY.toInt()
                            try {
                                windowManager.updateViewLayout(this, params)
                            } catch (_: Exception) {
                            }
                        },
                        onDragEnd = {
                            OmniSettings.setOverlayPosition(this@OmniOverlayService, posX.toInt(), posY.toInt())
                        },
                        onToggleMaster = { enabled ->
                            OmniSettings.setMasterEnabled(this@OmniOverlayService, enabled)
                        },
                        onSelectPreset = { preset ->
                            OmniSettings.applyPreset(this@OmniOverlayService, preset)
                        },
                        onGainChange = { OmniSettings.setGain(this@OmniOverlayService, it) },
                        onEqBandChange = { idx, db -> OmniSettings.setEqBand(this@OmniOverlayService, idx, db) },
                        onVoiceChange = { OmniSettings.setVoiceEnhance(this@OmniOverlayService, it) },
                        onBassChange = { OmniSettings.setBassBoost(this@OmniOverlayService, it) },
                        onGateChange = { OmniSettings.setNoiseGate(this@OmniOverlayService, it) },
                        onDeEssChange = { OmniSettings.setDeEsser(this@OmniOverlayService, it) },
                        onToggleAgc = { OmniSettings.setAgcEnabled(this@OmniOverlayService, it) },
                        onToggleClipGuard = { OmniSettings.setClippingProtection(this@OmniOverlayService, it) },
                        onSetExpanded = { expanded ->
                            OmniSettings.setOverlayExpanded(this@OmniOverlayService, expanded)
                        },
                        onClose = { stopSelf() }
                    )
                }
            }
        }

        try {
            windowManager.addView(view, params)
            composeView = view
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun startAsForeground() {
        val notif = buildNotification(OmniSettings.state.value.masterEnabled)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(masterEnabled: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OmniOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, OmniOverlayService::class.java).apply { action = ACTION_TOGGLE_MASTER },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle(
                getString(
                    if (masterEnabled) R.string.notification_title_active
                    else R.string.notification_title_standby
                )
            )
            .setContentText(getString(R.string.notification_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.notification_action_toggle),
                    toggleIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.notification_action_stop),
                    stopIntent
                ).build()
            )
            .build()
    }

    private fun updateNotification(masterEnabled: Boolean) {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIFICATION_ID, buildNotification(masterEnabled))
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        composeView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        composeView = null
        layoutParams = null
        _viewModelStore.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    companion object {
        private const val CHANNEL_ID = "omni_loud_overlay"
        private const val NOTIFICATION_ID = 41
        const val ACTION_STOP = "com.omni.loud.action.STOP"
        const val ACTION_TOGGLE_MASTER = "com.omni.loud.action.TOGGLE_MASTER"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, OmniOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OmniOverlayService::class.java))
        }
    }
}
