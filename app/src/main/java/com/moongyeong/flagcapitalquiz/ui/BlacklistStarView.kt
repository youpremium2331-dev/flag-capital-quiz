package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * v0.5.1 '정복한 문제' 별 버튼.
 * - 미표시(marked = false): 테두리 없이 꽉 채운 회색 별 ★ ([UNMARKED_GRAY])
 * - 표시(marked = true): 테두리 없이 꽉 채운 네이비 별 ★ ([MARKED_COLOR])
 *
 * v0.5.0은 미표시 = 회색 테두리 ☆, 표시 = 검은 채움 + 흰 테두리 ★ 였는데
 * 둘 다 테두리 별처럼 보여 구분이 안 됐다. v0.5.1부터는 실루엣 자체를 꽉 채워
 * 즐겨찾기 별(테두리만 있는 ☆ / 노란 ★)과 한눈에 구분되게 한다.
 * 도감 격자·정복한 문제 목록의 작은 별도 이 클래스를 그대로 쓴다.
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

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        // 꽉 찬 별이므로 여백을 작게 잡아 버튼 크기 안에서 최대한 크게 그린다.
        // 작은 도감 격자 표시에서도 별 모양이 유지되도록 여백을 크기에 비례시킨다.
        val pad = size * 0.12f
        val cx = width / 2f
        val cy = height / 2f
        val outer = (size / 2f - pad).coerceAtLeast(1f)
        val inner = outer * 0.45f
        val path = starPath(cx, cy, outer, inner)
        paint.style = Paint.Style.FILL
        paint.color = if (marked) MARKED_COLOR else UNMARKED_GRAY
        canvas.drawPath(path, paint)
    }

    companion object {
        /** 미표시 회색 별의 색(어두운 배경 Ui.BG 위에서 잘 보이는 중간 밝기 회색). */
        const val UNMARKED_GRAY = 0xFF808A9E.toInt()

        /**
         * 표시(정복) 상태 별의 색 — v0.5.1 네이비.
         * 색을 바꾸려면 이 상수 한 곳만 고치면 된다(문제 화면·목록·도감 격자 공통).
         */
        const val MARKED_COLOR = 0xFF2A4C9B.toInt()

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
