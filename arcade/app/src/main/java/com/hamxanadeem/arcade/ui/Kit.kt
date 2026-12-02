package com.hamxanadeem.arcade.ui

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.button.MaterialButton
import com.hamxanadeem.arcade.audio.Sfx

/** Small helpers for building the arcade's screens in code. */
object Kit {
    fun dp(c: Context, v: Number): Int = (v.toFloat() * c.resources.displayMetrics.density).toInt()

    fun immersive(a: Activity) {
        WindowCompat.setDecorFitsSystemWindows(a.window, false)
        WindowCompat.getInsetsController(a.window, a.window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    fun text(c: Context, s: CharSequence, sp: Float, bold: Boolean = false, color: Int = 0xFFFFFFFF.toInt()): TextView =
        TextView(c).apply {
            text = s
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
            setTextColor(color)
            if (bold) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

    /** A pill button: solid [color] for the main action, glassy otherwise. */
    fun button(c: Context, s: CharSequence, color: Int? = null, onClick: () -> Unit): MaterialButton {
        val b = MaterialButton(c)
        b.text = s
        b.isAllCaps = false
        b.minHeight = dp(c, 52)
        b.cornerRadius = dp(c, 26)
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        b.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        if (color != null) {
            b.backgroundTintList = ColorStateList.valueOf(color)
            b.setTextColor(0xFF120B1E.toInt())
        } else {
            b.backgroundTintList = ColorStateList.valueOf(0x33FFFFFF)
            b.setTextColor(0xFFFFFFFF.toInt())
            b.strokeColor = ColorStateList.valueOf(0x55FFFFFF)
            b.strokeWidth = dp(c, 1)
        }
        b.setOnClickListener {
            Sfx.play(Sfx.CLICK)
            onClick()
        }
        return b
    }

    fun column(c: Context, gravity: Int = Gravity.CENTER_HORIZONTAL) = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        this.gravity = gravity
    }

    fun row(c: Context, gravity: Int = Gravity.CENTER) = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
    }

    /** A frosted rounded panel behind overlays. */
    fun glass(v: View, radiusDp: Int = 28, tint: Int = 0xCC120B1E.toInt()) {
        v.background = GradientDrawable().apply {
            cornerRadius = dp(v.context, radiusDp).toFloat()
            setColor(tint)
            setStroke(dp(v.context, 1), 0x33FFFFFF)
        }
        val p = dp(v.context, 22)
        v.setPadding(p, p, p, p)
    }

    fun lp(w: Int, h: Int, weight: Float = 0f, margin: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply { setMargins(margin, margin, margin, margin) }

    fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()
}
