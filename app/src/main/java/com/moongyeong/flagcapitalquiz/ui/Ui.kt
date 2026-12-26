package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** 화면을 코드로 그릴 때 쓰는 공통 스타일 도구. */
object Ui {

    const val BG = 0xFF0E1116.toInt()
    const val CARD = 0xFF1B2130.toInt()
    const val CARD2 = 0xFF232B3B.toInt()
    const val ACCENT = 0xFFFFC857.toInt()
    const val TEXT = 0xFFF2F4F8.toInt()
    const val MUTED = 0xFF9AA4B2.toInt()
    const val DANGER = 0xFFE5484D.toInt()
    const val DANGER_TEXT = 0xFFFF9AA0.toInt()
    const val DANGER_BG = 0xFF33171B.toInt()
    const val OK = 0xFF3FBF7F.toInt()
    const val OK_BG = 0xFF123020.toInt()
    const val BORDER = 0xFF3A4558.toInt()
    const val CARD_BORDER = 0xFF323C4E.toInt()

    fun dp(context: Context, v: Float): Int =
        (v * context.resources.displayMetrics.density + 0.5f).toInt()

    fun rounded(
        color: Int,
        radiusDp: Float,
        context: Context,
        strokeColor: Int? = null,
        strokeDp: Float = 0f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(color)
        cornerRadius = dp(context, radiusDp).toFloat()
        if (strokeColor != null) setStroke(dp(context, strokeDp).coerceAtLeast(1), strokeColor)
    }

    fun text(
        context: Context,
        value: CharSequence,
        sizeSp: Float = 15f,
        color: Int = TEXT,
        bold: Boolean = false,
        gravity: Int = Gravity.START
    ): TextView = TextView(context).apply {
        text = value
        textSize = sizeSp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        this.gravity = gravity
        setLineSpacing(0f, 1.15f)
    }

    fun card(context: Context, paddingH: Float = 16f, paddingV: Float = 14f): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, paddingH), dp(context, paddingV), dp(context, paddingH), dp(context, paddingV))
            background = rounded(CARD, 16f, context, CARD_BORDER, 1f)
        }

    fun spacing(context: Context, dpValue: Float): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(context, dpValue))
    }

    fun actionButton(
        context: Context,
        label: String,
        filled: Boolean = false,
        color: Int = ACCENT,
        textColor: Int = if (filled) Color.BLACK else TEXT,
        sizeSp: Float = 17f,
        paddingH: Float = 18f,
        paddingV: Float = 15f,
        onClick: () -> Unit
    ): TextView = text(context, label, sizeSp = sizeSp, color = textColor, bold = true).apply {
        gravity = Gravity.CENTER
        maxLines = 1
        setPadding(dp(context, paddingH), dp(context, paddingV), dp(context, paddingH), dp(context, paddingV))
        background = if (filled) rounded(color, 14f, context) else
            rounded(Color.TRANSPARENT, 14f, context, strokeColor = BORDER, strokeDp = 1.5f)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            Sfx.button()
            onClick()
        }
    }

    fun matchWidth(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

    /** 스크롤되는 화면 전체. [fill] 이 세로로 꽉 차는 화면에서도 배경이 맞도록 한다. */
    fun screen(context: Context, fill: (LinearLayout) -> Unit): ScrollView = ScrollView(context).apply {
        setBackgroundColor(BG)
        isFillViewport = true
        clipToPadding = false
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20f), dp(context, 14f), dp(context, 20f), dp(context, 36f))
        }
        addView(col, android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT))
        fill(col)
    }
}
