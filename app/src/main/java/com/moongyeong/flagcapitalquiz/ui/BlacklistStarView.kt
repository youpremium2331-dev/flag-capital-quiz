package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v0.5.0 '정복한 문제' 별 버튼.
 * - 미표시(marked = false): 회색 ☆ (회색 외곽선 별)
 * - 표시(marked = true): 검은색으로 채운 ★ + 흰 테두리 (어두운 배경에서도 '검은 별'로 보이게)
 *
 * 즐겨찾기 별은 기존처럼 TextView("☆"/"★", 노란색)를 그대로 쓰고, 이 별만 따로 그린다.
 */
class BlacklistStarView(context: Context) : View(context) {

    var marked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                isSelected = value
                invalidate()
            }
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val density = resources.displayMetrics.density
        // 작은 도감 격자 표시에서도 별 모양이 유지되도록 여백·선 굵기를 크기에 비례시킨다.
        val pad = size * (if (marked) 0.16f else 0.19f)
        val stroke = (size * 0.08f).coerceIn(1.2f * density, 2.2f * density)
        val cx = width / 2f
        val cy = height / 2f
        val outer = (size / 2f - pad).coerceAtLeast(1f)
        val inner = outer * 0.45f
        val path = starPath(cx, cy, outer, inner)
        if (marked) {
            // 검은색으로 채우고 그 위에 흰 테두리를 그린다(어두운 배경에서도 '검은 별'로 보이게).
            paint.style = Paint.Style.FILL
            paint.color = Color.BLACK
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.color = Color.WHITE
            paint.strokeWidth = stroke
            canvas.drawPath(path, paint)
        } else {
            paint.style = Paint.Style.STROKE
            paint.color = OUTLINE_GRAY
            paint.strokeWidth = (size * 0.075f).coerceIn(1.2f * density, 2f * density)
            canvas.drawPath(path, paint)
        }
    }

    companion object {
        /** 미표시 회색 별의 색(어두운 배경 Ui.BG 위에서 잘 보이는 회색). */
        const val OUTLINE_GRAY = 0xFF9AA4B2.toInt()

        private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
            val path = Path()
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outer else inner
                val angle = Math.toRadians((-90 + i * 36).toDouble())
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            return path
        }
    }
}
