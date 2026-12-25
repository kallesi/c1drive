package com.c1drive.dashboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** All view operations run on the main looper. No app usage monitoring. */
class FloatingGauge(private val context: Context, private val pulse: () -> Unit) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs = context.getSharedPreferences("floating", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private var window: View? = null
    private var main: TextView? = null
    private var detail: TextView? = null
    private var diagnostics = false
    private var updated = 0L
    private var format = "HH:mm"
    private val tick = object : Runnable {
        override fun run() {
            if (window == null) return
            if (!Settings.canDrawOverlays(context)) { hide(); return }
            if (SystemClock.elapsedRealtime() - updated > 3000) {
                main?.text = SimpleDateFormat(format, Locale.getDefault()).format(Date())
                detail?.text = if(diagnostics) "No live data" else SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
            }
            pulse()
            handler.postDelayed(this, 400)
        }
    }

    fun update(speed: String, description: String) {
        if (window == null) return
        updated = SystemClock.elapsedRealtime()
        main?.text = speed
        detail?.text = description
    }

    fun hide() {
        handler.removeCallbacks(tick)
        window?.let { runCatching { wm.removeViewImmediate(it) } }
        window = null
        main = null
        detail = null
    }

    @SuppressLint("ClickableViewAccessibility")
    @Suppress("DEPRECATION")
    fun show(accent: String, hours12: Boolean, diagnostics:Boolean) {
        this.diagnostics=diagnostics
        hide()
        if (!Settings.canDrawOverlays(context)) return
        format = if (hours12) "hh:mm a" else "HH:mm"
        updated = 0
        val metrics = context.resources.displayMetrics
        fun dp(n: Int) = (n * metrics.density).toInt()
        val tint = Color.parseColor(accent)
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                   else WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(dp(223), dp(79), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.LEFT
        fun place(x: Int, y: Int) {
            lp.x = x.coerceIn(0, maxOf(0, metrics.widthPixels - lp.width))
            lp.y = y.coerceIn(0, maxOf(0, metrics.heightPixels - lp.height))
        }
        place(prefs.getInt("x", dp(16)), prefs.getInt("y", dp(50)))
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.parseColor("#F20A1424"))
                setStroke(dp(1).coerceAtLeast(1), tint)
            }
            setPadding(dp(15), 0, dp(4), 0)
        }
        val stack = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun label(size: Float, color: Int) = TextView(context).apply {
            setTextColor(color)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size)
            setSingleLine()
        }
        main = label(23f, Color.WHITE).also { stack.addView(it) }
        detail = label(13f, tint).also { stack.addView(it) }
        row.addView(stack, LinearLayout.LayoutParams(0, -1, 1f))
        row.addView(label(25f, Color.WHITE).apply {
            text = "×"
            contentDescription = "Close floating dashboard"
            gravity = Gravity.CENTER
            setOnClickListener { hide() }
        }, dp(45), dp(55))
        var dx = 0f
        var dy = 0f
        stack.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = lp.x - e.rawX; dy = lp.y - e.rawY }
                MotionEvent.ACTION_MOVE -> {
                    place((dx + e.rawX).toInt(), (dy + e.rawY).toInt())
                    runCatching { wm.updateViewLayout(row, lp) }.onFailure { hide() }
                }
                MotionEvent.ACTION_UP -> prefs.edit().putInt("x", lp.x).putInt("y", lp.y).apply()
            }
            true
        }
        try {
            wm.addView(row, lp)
            window = row
            tick.run()
        } catch (_: Exception) {
            hide()
            Toast.makeText(context, "Floating dashboard unavailable", Toast.LENGTH_SHORT).show()
        }
    }
}
