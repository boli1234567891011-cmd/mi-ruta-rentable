package com.personal.mirutarentable

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import java.text.NumberFormat
import java.util.Locale

class OverlayManager(private val context: Context) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var overlayView: View? = null
    private val autoDismissRunnable = Runnable { dismiss() }
    private val numberFormat = NumberFormat.getIntegerInstance(Locale("es", "CL"))

    fun show(platform: String, result: EvaluationResult, durationSeconds: Int) {
        if (!Settings.canDrawOverlays(context)) return

        mainHandler.post {
            dismiss()

            val view = LayoutInflater.from(context).inflate(R.layout.overlay_signal, null)
            val txtPlatform = view.findViewById<TextView>(R.id.txtPlatformTag)
            val txtBadge = view.findViewById<TextView>(R.id.txtBadge)
            val txtRates = view.findViewById<TextView>(R.id.txtOverlayRates)
            val txtDetails = view.findViewById<TextView>(R.id.txtOverlayDetails)
            val btnClose = view.findViewById<TextView>(R.id.btnCloseOverlay)

            val borderColor = when (result.level) {
                SignalLevel.GREEN -> Color.parseColor("#22C55E")
                SignalLevel.YELLOW -> Color.parseColor("#F59E0B")
                SignalLevel.RED -> Color.parseColor("#EF4444")
            }

            val bg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 28f
                setColor(Color.parseColor("#F00B1120"))
                setStroke(6, borderColor)
            }
            view.background = bg

            txtPlatform.text = platform
            txtBadge.text = result.label
            txtBadge.setTextColor(borderColor)

            txtRates.text = "$${fmt(result.perKm)}/km  ·  $${fmt(result.perHour)}/h"
            val timePart = if (result.totalMin > 0) "  ·  ${result.totalMin.toInt()} min" else ""
            txtDetails.text = "Neto: $${fmt(result.netProfit)}  ·  ${String.format(Locale.US, "%.1f", result.totalKm)} km$timePart"

            btnClose.setOnClickListener { dismiss() }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 140
            }

            try {
                windowManager.addView(view, params)
                overlayView = view
                mainHandler.postDelayed(autoDismissRunnable, durationSeconds * 1000L)
            } catch (_: Exception) {
                overlayView = null
            }
        }
    }

    fun dismiss() {
        mainHandler.removeCallbacks(autoDismissRunnable)
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
    }

    private fun fmt(value: Double): String = numberFormat.format(value.toLong())
}
