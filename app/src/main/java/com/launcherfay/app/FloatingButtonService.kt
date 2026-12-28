package com.launcherfay.app

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.Toast

class FloatingButtonService : Service() {

    companion object {
        const val PREFS_NAME = "launcherfay_prefs"
        const val KEY_FLOATING_BUTTON_ENABLED = "floating_button_enabled"
    }

    private var windowManager: WindowManager? = null
    private var floatingButton: View? = null
    private var isVisible = false

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun isFloatingButtonEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_FLOATING_BUTTON_ENABLED, false)
    }

    private fun getActiveSpaceId(context: Context): Long? {
        val prefs = getPrefs(context)
        val id = prefs.getLong("active_space_id", -1L)
        return if (id == -1L) null else id
    }

    override fun onBind(intent: Intent): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val context = applicationContext

            if (!isFloatingButtonEnabled(context)) {
                stopSelf()
                return START_NOT_STICKY
            }

            val spaceId = getActiveSpaceId(context)
            if (spaceId == null) {
                stopSelf()
                return START_NOT_STICKY
            }

            showFloatingButton(context, spaceId)
        } catch (e: Exception) {
            e.printStackTrace()
            stopSelf()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        hideFloatingButton()
        super.onDestroy()
    }

    private fun showFloatingButton(context: Context, spaceId: Long) {
        if (isVisible || floatingButton != null) return

        // Проверяем разрешение SYSTEM_ALERT_WINDOW
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!android.provider.Settings.canDrawOverlays(context)) {
                stopSelf()
                return
            }
        }

        windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val button = Button(context)
        button.text = "Launcherfay"
        button.setTextColor(android.graphics.Color.WHITE)
        button.setBackgroundColor(android.graphics.Color.parseColor("#6200EE"))
        button.setPadding(24, 12, 24, 12)
        button.textSize = 14f
        button.alpha = 0.25f

        button.setOnClickListener {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("space_id", spaceId)
            }
            context.startActivity(intent)
        }

        val params = WindowManager.LayoutParams().apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                type = WindowManager.LayoutParams.TYPE_PHONE
            }
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
            format = PixelFormat.TRANSLUCENT
            gravity = Gravity.BOTTOM or Gravity.START
            width = WindowManager.LayoutParams.WRAP_CONTENT
            height = WindowManager.LayoutParams.WRAP_CONTENT
            x = 24
            y = 24
        }

        windowManager?.addView(button, params)
        floatingButton = button
        isVisible = true
    }

    private fun hideFloatingButton() {
        isVisible = false
        floatingButton?.let { btn ->
            try {
                windowManager?.removeViewImmediate(btn)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            floatingButton = null
        }
    }
}
