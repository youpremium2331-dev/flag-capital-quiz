package com.moongyeong.flagcapitalquiz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.GlobeData
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.GlobeScreens
import com.moongyeong.flagcapitalquiz.ui.GlobeView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlobeViewTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Flags.resetCacheForTest()
        Flags.emojiOverride = false
        GlobeData.resetForTest()
    }

    @After
    fun tearDown() {
        Flags.emojiOverride = null
        Flags.resetCacheForTest()
        GlobeData.resetForTest()
    }

    private fun allViews(root: View): List<View> = buildList {
        add(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) addAll(allViews(root.getChildAt(i)))
    }

    private fun layout(v: View, w: Int = 1080, h: Int = 2160) {
        v.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        v.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    private fun newGlobe(w: Int = 800, h: Int = 800): GlobeView {
        val g = GlobeView(context)
        layout(g, w, h)
        return g
    }

    private fun tap(view: View, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0)
        view.dispatchTouchEvent(down)
        view.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun tierFollowsZoom() {
        assertEquals(GlobeView.LabelTier.FAR, GlobeView.tierFor(1f))
        assertEquals(GlobeView.LabelTier.FAR, GlobeView.tierFor(1.8f))
        assertEquals(GlobeView.LabelTier.MID, GlobeView.tierFor(2f))
        assertEquals(GlobeView.LabelTier.MID, GlobeView.tierFor(3.3f))
        assertEquals(GlobeView.LabelTier.NEAR, GlobeView.tierFor(3.4f))
        assertEquals(GlobeView.LabelTier.NEAR, GlobeView.tierFor(6f))
    }

    @Test
    fun centerTapHitsCountryUnderCameraAndOceanTapReturnsNull() {
        val g = newGlobe()
        val map = GlobeData.get(context)
        // 카메라를 한국 라벨 점에 맞추면 화면 한가운데가 한국
        val kr = map.country("kr")!!
        g.setCamera(kr.labelLon, kr.labelLat, 2.5f)
        layout(g, 800, 800)
        assertEquals("kr", g.countryAtScreen(400f, 400f))

        var tapped: String? = "unset"
        g.onCountryTapped = { tapped = it }
        tap(g, 400f, 400f)
        assertEquals("kr", tapped)

        // 바다 한가운데(태평양) → null
        g.setCamera(-140f, 0f, 1f)
        layout(g, 800, 800)
        assertNull(g.countryAtScreen(400f, 400f))
        tapped = "unset"
        tap(g, 400f, 400f)
        assertNull(tapped)

        // 지구 원반 밖 탭 → null
        assertNull(g.countryAtScreen(5f, 5f))
    }

    @Test
    fun tinyAndPointOnlyCountriesAreTappableByMarker() {
        val g = newGlobe()
        val map = GlobeData.get(context)
        listOf("va", "mc", "mv", "nr", "tv", "sg", "ad").forEach { code ->
            val c = map.country(code)!!
            g.setCamera(c.labelLon, (c.labelLat).coerceIn(-60f, 60f), 1f)
            layout(g, 800, 800)
            val pos = g.labelScreenPosition(code)!!
            assertTrue("$code visible", pos[2] > 0f)
            assertEquals(code, g.countryAtScreen(pos[0], pos[1]))
        }
    }

    @Test
    fun draggingRotatesAndPinchZoomsAndNotifiesCamera() {
        val g = newGlobe()
        g.setCamera(80f, 20f, 1f)
        var changes = 0
        var lastZoom = 0f
        g.onCameraChanged = { _, _, z -> changes++; lastZoom = z }

        // 오른쪽으로 끌면 중심 경도가 줄어든다
        val t = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 400f, 400f, 0)
        val move = MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, 500f, 430f, 0)
        val up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, 500f, 430f, 0)
        g.dispatchTouchEvent(down)
        g.dispatchTouchEvent(move)
        g.dispatchTouchEvent(up)
        down.recycle(); move.recycle(); up.recycle()
        assertTrue("lon decreased", g.lon0 < 80f)
        assertTrue("lat increased", g.lat0 > 20f)
        assertTrue(changes >= 1)
        // 끌기는 탭으로 처리되지 않는다
        var tapped: String? = "unset"
        g.onCountryTapped = { tapped = it }
        val t2 = SystemClock.uptimeMillis()
        val d2 = MotionEvent.obtain(t2, t2, MotionEvent.ACTION_DOWN, 400f, 400f, 0)
        val m2 = MotionEvent.obtain(t2, t2 + 20, MotionEvent.ACTION_MOVE, 400f, 460f, 0)
        val u2 = MotionEvent.obtain(t2, t2 + 40, MotionEvent.ACTION_UP, 400f, 460f, 0)
        g.dispatchTouchEvent(d2); g.dispatchTouchEvent(m2); g.dispatchTouchEvent(u2)
        d2.recycle(); m2.recycle(); u2.recycle()
        assertEquals("unset", tapped)

        g.zoomBy(2f)
        assertEquals(2f, g.zoom, 0.001f)
        assertEquals(2f, lastZoom, 0.001f)
        g.zoomBy(100f)
        assertEquals(GlobeView.MAX_ZOOM, g.zoom, 0.001f)
        g.zoomBy(0.001f)
        assertEquals(GlobeView.MIN_ZOOM, g.zoom, 0.001f)
    }

    @Test
    fun rendersAllModesWithoutError() {
        val g = newGlobe(600, 600)
        val bmp = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        g.setCamera(15f, 50f, 2.5f)
        g.colorScheme = GlobeView.ColorScheme.CONTINENT
        g.draw(canvas)
        g.colorScheme = GlobeView.ColorScheme.SUBREGION
        g.draw(canvas)
        g.labelsEnabled = false
        g.activeContinentId = "europe"
        g.draw(canvas)
        g.activeContinentId = null
        g.highlightCode = "fr"
        g.focusSubregionId = "western-europe"
        g.focusContinentId = "europe"
        g.draw(canvas)
        g.focusSubregionId = null
        g.focusContinentId = "europe"
        g.draw(canvas)
        g.highlightCode = null
        g.focusContinentId = null
        g.silhouetteContinentId = "europe"
        g.setCamera(15f, 50f, 2.2f)
        g.draw(canvas)
        g.silhouetteContinentId = null
        g.labelsEnabled = true
        g.setCamera(15f, 50f, 4.5f)
        g.draw(canvas)
    }

    @Test
    fun viewerShowsZoomButtonsAndPopupWithOnlyFlagAndName() {
        val view = GlobeScreens.viewer(context, initialLon = 2.55f, initialLat = 46.7f, initialZoom = 2.5f, onBack = {})
        layout(view, 1080, 2160)
        val views = allViews(view)
        views.forEach { v ->
            println("VIEW ${v.javaClass.simpleName} desc=${v.contentDescription} bounds=${v.left},${v.top},${v.right},${v.bottom} vis=${v.visibility}")
        }
        val zoomIn = views.firstOrNull { it.contentDescription?.toString() == "확대" }
        assertNotNull("zoom in button exists", zoomIn)
        assertTrue("zoom in button has size", zoomIn!!.width > 0 && zoomIn.height > 0)

        val globe = views.filterIsInstance<GlobeView>().single()
        val before = globe.zoom
        (zoomIn as TextView).performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue("zoom increased", globe.zoom > before)

        // 나라를 누르면 팝업: 국기 + 이름만 (수도·메모 없음)
        val pos = globe.labelScreenPosition("fr")!!
        tap(globe, pos[0], pos[1])
        val popup = allViews(view).firstOrNull { it.contentDescription?.toString() == "나라 카드" }!!
        assertEquals(View.VISIBLE, popup.visibility)
        val popupTexts = allViews(popup).filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue("popup has country name: $popupTexts", popupTexts.contains("프랑스"))
        assertFalse("popup has no capital", popupTexts.any { it.contains("파리") })
        assertFalse("popup has no English", popupTexts.any { it.contains("France") })
        assertFalse("popup has no note", popupTexts.any { it.contains("수도") })

        // 빈 곳(지구 밖)을 누르면 팝업이 닫힌다
        tap(globe, 5f, 5f)
        assertEquals(View.GONE, popup.visibility)
    }

    @Test
    fun colorSchemeChipSwitchesGlobeScheme() {
        val view = GlobeScreens.viewer(context, initialLon = 15f, initialLat = 50f, initialZoom = 2.5f, onBack = {})
        layout(view, 1080, 2160)
        val globe = allViews(view).filterIsInstance<GlobeView>().single()
        assertEquals(GlobeView.ColorScheme.CONTINENT, globe.colorScheme)
        val subChip = allViews(view).first { it.contentDescription?.toString() == "색 구분: 세부 지역" } as TextView
        subChip.performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)
        val contChip = allViews(view).first { it.contentDescription?.toString() == "색 구분: 대륙" } as TextView
        contChip.performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(GlobeView.ColorScheme.CONTINENT, globe.colorScheme)
    }
}
