package com.shri.assistant.control

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** The always-visible Stop button and the "Allow this tap?" prompt, drawn by the accessibility service. */
object Overlay {
    private var stopView: View? = null

    private fun wm(c: Context) = c.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    fun showStop(service: AccessibilityService, onStop: () -> Unit) {
        hideStop(service)
        val d = service.resources.displayMetrics.density
        val button = Button(service).apply {
            text = "Stop SHRI"
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF4F87"))
                cornerRadius = 24 * d
            }
            setPadding((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (8 * d).toInt())
            setOnClickListener { onStop() }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (12 * d).toInt()
            y = (80 * d).toInt()
        }
        try {
            wm(service).addView(button, lp)
            stopView = button
        } catch (e: Exception) {
            stopView = null
        }
    }

    fun hideStop(service: Context) {
        stopView?.let {
            try {
                wm(service).removeView(it)
            } catch (e: Exception) {
                // already gone
            }
        }
        stopView = null
    }

    /** Asks the owner. Returns true only if they tap Allow. */
    suspend fun confirm(service: AccessibilityService, message: String): Boolean =
        suspendCancellableCoroutine { cont ->
            val d = service.resources.displayMetrics.density
            val box = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt(), (12 * d).toInt())
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#15131B"))
                    cornerRadius = 20 * d
                    setStroke(2, Color.parseColor("#44FFFFFF"))
                }
            }
            val label = TextView(service).apply {
                text = message
                setTextColor(Color.WHITE)
                textSize = 16f
            }
            val row = LinearLayout(service).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
            }

            fun finish(result: Boolean) {
                try {
                    wm(service).removeView(box)
                } catch (e: Exception) {
                    // already gone
                }
                if (cont.isActive) cont.resume(result)
            }

            val no = Button(service).apply {
                text = "No"
                setOnClickListener { finish(false) }
            }
            val allow = Button(service).apply {
                text = "Allow"
                setOnClickListener { finish(true) }
            }
            row.addView(no)
            row.addView(allow)
            box.addView(label)
            box.addView(row)

            val lp = WindowManager.LayoutParams(
                service.resources.displayMetrics.widthPixels - (48 * d).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_DIM_BEHIND,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
                dimAmount = 0.6f
            }
            try {
                wm(service).addView(box, lp)
            } catch (e: Exception) {
                cont.resume(false)
                return@suspendCancellableCoroutine
            }
            cont.invokeOnCancellation {
                try {
                    wm(service).removeView(box)
                } catch (e: Exception) {
                    // already gone
                }
            }
        }
}
