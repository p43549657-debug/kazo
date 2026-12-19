package com.kailashkhatiwada.kazo.player

import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.kailashkhatiwada.kazo.MainActivity
import com.kailashkhatiwada.kazo.R

/** Home-screen widget: title/artist + prev/play/next. */
class KazoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) updateWidget(context, manager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = when (intent.action) {
            "com.kailashkhatiwada.kazo.WIDGET_PLAY_PAUSE" -> PlayerService.ACTION_TOGGLE
            "com.kailashkhatiwada.kazo.WIDGET_NEXT" -> PlayerService.ACTION_NEXT
            "com.kailashkhatiwada.kazo.WIDGET_PREV" -> PlayerService.ACTION_PREV
            else -> null
        }
        if (action != null) {
            val svc = Intent(context, PlayerService::class.java).setAction(action)
            runCatching { context.startService(svc) }
        }
    }

    companion object {
        fun update(context: Context, title: String, artist: String, isPlaying: Boolean) {
            context.getSharedPreferences("kazo_widget", Context.MODE_PRIVATE).edit()
                .putString("title", title)
                .putString("artist", artist)
                .putBoolean("playing", isPlaying)
                .apply()
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, KazoWidgetProvider::class.java),
            )
            for (id in ids) updateWidget(context, manager, id)
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs = context.getSharedPreferences("kazo_widget", Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.widget_kazo)
            views.setTextViewText(R.id.widget_title, prefs.getString("title", "Kazo"))
            views.setTextViewText(R.id.widget_artist, prefs.getString("artist", "Tap play"))
            views.setTextViewText(
                R.id.widget_play,
                if (prefs.getBoolean("playing", false)) "⏸" else "▶",
            )
            fun broadcast(action: String, requestCode: Int): PendingIntent {
                val intent = Intent(context, KazoWidgetProvider::class.java).setAction(action)
                return PendingIntent.getBroadcast(
                    context, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
            views.setOnClickPendingIntent(
                R.id.widget_play,
                broadcast("com.kailashkhatiwada.kazo.WIDGET_PLAY_PAUSE", 1),
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                broadcast("com.kailashkhatiwada.kazo.WIDGET_NEXT", 2),
            )
            views.setOnClickPendingIntent(
                R.id.widget_prev,
                broadcast("com.kailashkhatiwada.kazo.WIDGET_PREV", 3),
            )
            val openApp = PendingIntent.getActivity(
                context, 4,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_title, openApp)
            manager.updateAppWidget(id, views)
        }
    }
}

/** Floating mini-player overlay (needs "draw over other apps" permission). */
class FloatingPlayerService : Service() {
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(0xE616161F.toInt())
            setPadding(24, 16, 24, 16)
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(this).apply {
            text = "Kazo"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 15f
        }
        fun button(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }
        layout.addView(label)
        layout.addView(button("⏮") { sendAction(PlayerService.ACTION_PREV) })
        layout.addView(button("⏯") { sendAction(PlayerService.ACTION_TOGGLE) })
        layout.addView(button("⏭") { sendAction(PlayerService.ACTION_NEXT) })
        layout.addView(button("✕") { stopSelf() })
        rootView = layout

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 120
        }
        runCatching { windowManager?.addView(layout, params) }
            .onFailure { stopSelf() }
    }

    private fun sendAction(action: String) {
        runCatching {
            startService(Intent(this, PlayerService::class.java).setAction(action))
        }
    }

    override fun onDestroy() {
        rootView?.let { runCatching { windowManager?.removeView(it) } }
        super.onDestroy()
    }
}
