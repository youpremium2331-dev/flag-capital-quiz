package com.moongyeong.flagcapitalquiz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.ui.BlacklistStarView
import com.moongyeong.flagcapitalquiz.ui.Ui
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v0.5.1 '정복한 문제' 별 모양 검사.
 * - 미표시: 테두리만 있는 ☆가 아니라 꽉 채운 회색 ★ (가운데와 별팔 안쪽이 모두 회색으로 칠해진다)
 * - 표시: 꽉 채운 네이비 ★ (같은 실루엣, 흰 테두리 없음)
 * 실제 픽셀을 그려서(Robolectric NATIVE graphics) 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlacklistStarViewTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val size = 120

    private fun render(marked: Boolean): Bitmap {
        val view = BlacklistStarView(context).apply { this.marked = marked }
        view.measure(
            View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        return bmp
    }

    private fun luminance(color: Int): Double {
        fun channel(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(Color.red(color)) +
            0.7152 * channel(Color.green(color)) +
            0.0722 * channel(Color.blue(color))
    }

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun unmarkedStarIsSolidGraySilhouetteWithoutOutline() {
        val bmp = render(marked = false)
        val cx = size / 2
        val cy = size / 2
        // 가운데가 비어 있는 테두리 ☆라면 여기는 투명해야 한다. 꽉 찬 별이므로 회색이어야 한다.
        assertEquals(BlacklistStarView.UNMARKED_GRAY, bmp.getPixel(cx, cy))
        // 위쪽 별팔 안쪽(가운데에서 별 꼭대기 쪽으로 절반)도 회색으로 채워져 있다.
        // 여백 0.12 * 120 = 14.4, 바깥 반지름 = 60 - 14.4 = 45.6 → 꼭대기에서 22.8px 아래.
        assertEquals(BlacklistStarView.UNMARKED_GRAY, bmp.getPixel(cx, (cy - 22.8f).toInt()))
        // 테두리 없이 실루엣만 있으므로 별 바깥 왼쪽 가장자리(가운데 높이)는 비어 있다.
        assertEquals(0, bmp.getPixel(2, cy))
        assertEquals(0, bmp.getPixel(cx, 2))
    }

    @Test
    fun markedStarIsSolidNavySilhouetteWithNoWhiteOutline() {
        val bmp = render(marked = true)
        val cx = size / 2
        val cy = size / 2
        assertEquals(BlacklistStarView.MARKED_COLOR, bmp.getPixel(cx, cy))
        assertEquals(BlacklistStarView.MARKED_COLOR, bmp.getPixel(cx, (cy - 22.8f).toInt()))

        var whitePixels = 0
        var navyPixels = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val p = bmp.getPixel(x, y)
                if (p == Color.WHITE) whitePixels++
                if (p == BlacklistStarView.MARKED_COLOR) navyPixels++
            }
        }
        // v0.5.0의 '검은 채움 + 흰 테두리'와 달리 밝은 테두리가 전혀 없다.
        assertEquals(0, whitePixels)
        // 실루엣이 꽉 차 있다(외곽선만 그리면 훨씬 적다).
        assertTrue("navy filled pixels: $navyPixels", navyPixels > size * size / 8)
    }

    @Test
    fun markedAndUnmarkedShareSameFilledSilhouette() {
        val unmarked = render(marked = false)
        val marked = render(marked = true)
        var filledUnmarked = 0
        var filledMarked = 0
        var bothFilled = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                val a = unmarked.getPixel(x, y)
                val b = marked.getPixel(x, y)
                if (a != 0) filledUnmarked++
                if (b != 0) filledMarked++
                if (a != 0 && b != 0) bothFilled++
            }
        }
        // 모양·크기는 같고 색만 바뀐다.
        assertEquals(filledUnmarked, filledMarked)
        assertEquals(filledUnmarked, bothFilled)
        assertTrue(filledUnmarked > size * size / 8)
        assertFalse(BlacklistStarView.UNMARKED_GRAY == BlacklistStarView.MARKED_COLOR)
    }

    @Test
    fun markedNavyIsVisibleOnDarkBackground() {
        // 배경 #0E1116 대비 충분히 떠 보이는 색인지 확인한다(검정은 대비가 1에 가깝다).
        val bg = Ui.BG
        val grayContrast = contrast(BlacklistStarView.UNMARKED_GRAY, bg)
        val navyContrast = contrast(BlacklistStarView.MARKED_COLOR, bg)
        val whiteContrast = contrast(Color.WHITE, bg)
        assertTrue("gray contrast=$grayContrast", grayContrast >= 4.0)
        assertTrue("navy contrast=$navyContrast", navyContrast >= 2.2)
        assertTrue("white contrast=$whiteContrast", whiteContrast > navyContrast)
        // 미표시 회색과 표시 네이비는 서로 뚜렷이 달라야 한다.
        assertTrue(contrast(BlacklistStarView.UNMARKED_GRAY, BlacklistStarView.MARKED_COLOR) >= 1.5)
    }
}
