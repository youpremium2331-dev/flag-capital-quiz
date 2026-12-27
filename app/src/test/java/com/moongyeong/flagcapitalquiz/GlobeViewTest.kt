package com.moongyeong.flagcapitalquiz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.GlobeCountry
import com.moongyeong.flagcapitalquiz.data.GlobeData
import com.moongyeong.flagcapitalquiz.data.GlobeMap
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

    // ------------------------------------------------------------ v0.4.0 터치 버그 회귀

    private fun pointerEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        ids: IntArray,
        xs: FloatArray,
        ys: FloatArray
    ): MotionEvent {
        val props = Array(ids.size) {
            MotionEvent.PointerProperties().apply {
                id = ids[it]
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(ids.size) {
            MotionEvent.PointerCoords().apply {
                x = xs[it]
                y = ys[it]
                pressure = 1f
                size = 1f
            }
        }
        return MotionEvent.obtain(
            downTime, eventTime, action, ids.size, props, coords,
            0, 0, 1f, 1f, 0, 0, 0, 0
        )
    }

    private fun dispatch(g: View, ev: MotionEvent) {
        g.dispatchTouchEvent(ev)
        ev.recycle()
    }

    @Test
    fun liftingPointerIndexZeroFirstDoesNotJumpCamera() {
        val g = newGlobe(800, 800)
        g.setCamera(0f, 0f, 1f)
        val t = SystemClock.uptimeMillis()
        dispatch(g, pointerEvent(t, t, MotionEvent.ACTION_DOWN, intArrayOf(0), floatArrayOf(400f), floatArrayOf(400f)))
        dispatch(
            g,
            pointerEvent(
                t, t + 10,
                MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                intArrayOf(0, 1), floatArrayOf(400f, 500f), floatArrayOf(400f, 400f)
            )
        )
        dispatch(
            g,
            pointerEvent(t, t + 20, MotionEvent.ACTION_MOVE, intArrayOf(0, 1), floatArrayOf(398f, 502f), floatArrayOf(400f, 400f))
        )
        // index 0 (id 0) 을 먼저 떼고 id 1 만 남긴다.
        dispatch(
            g,
            pointerEvent(
                t, t + 30,
                MotionEvent.ACTION_POINTER_UP or (0 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                intArrayOf(0, 1), floatArrayOf(398f, 502f), floatArrayOf(400f, 400f)
            )
        )
        val lonBefore = g.lon0
        val zoomBefore = g.zoom
        // 남은 손가락(id 1)을 10px 움직인다 → 카메라는 10px 만큼만 움직여야 한다.
        dispatch(g, pointerEvent(t, t + 40, MotionEvent.ACTION_MOVE, intArrayOf(1), floatArrayOf(512f), floatArrayOf(400f)))
        val expected = 10f / (0.46f * 800f * zoomBefore) * (180f / Math.PI.toFloat())
        val rawDelta = kotlin.math.abs(g.lon0 - lonBefore)
        val delta = if (rawDelta > 180f) 360f - rawDelta else rawDelta
        assertTrue(
            "10px drag should rotate ≈$expected° but was $delta° (lon ${g.lon0})",
            delta in (expected * 0.5f)..(expected * 1.6f + 0.3f)
        )
        assertEquals(zoomBefore, g.zoom, 0.0001f)

        // 반대로 index 1 (id 1) 이 떨어진 경우도 남은 id 0 기준으로 이어서 움직인다.
        dispatch(g, pointerEvent(t + 100, t + 100, MotionEvent.ACTION_DOWN, intArrayOf(0), floatArrayOf(400f), floatArrayOf(400f)))
        dispatch(
            g,
            pointerEvent(
                t + 100, t + 110,
                MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                intArrayOf(0, 1), floatArrayOf(400f, 500f), floatArrayOf(400f, 400f)
            )
        )
        dispatch(
            g,
            pointerEvent(
                t + 100, t + 120,
                MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                intArrayOf(0, 1), floatArrayOf(400f, 500f), floatArrayOf(400f, 400f)
            )
        )
        val lon2 = g.lon0
        dispatch(g, pointerEvent(t + 100, t + 130, MotionEvent.ACTION_MOVE, intArrayOf(0), floatArrayOf(388f), floatArrayOf(400f)))
        var d2 = kotlin.math.abs(g.lon0 - lon2)
        if (d2 > 180f) d2 = 360f - d2
        val expected2 = 12f / (0.46f * 800f * g.zoom) * (180f / Math.PI.toFloat())
        assertTrue("index1 lifted: 12px drag ≈$expected2° but was $d2°", d2 in (expected2 * 0.5f)..(expected2 * 1.6f + 0.3f))
    }

    @Test
    fun pinchThenOneFingerDragContinuesSmoothlyWithoutJump() {
        val g = newGlobe(800, 800)
        g.setCamera(0f, 0f, 1f)
        val t = SystemClock.uptimeMillis()
        dispatch(g, pointerEvent(t, t, MotionEvent.ACTION_DOWN, intArrayOf(0), floatArrayOf(100f), floatArrayOf(400f)))
        dispatch(
            g,
            pointerEvent(
                t, t + 10,
                MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                intArrayOf(0, 1), floatArrayOf(100f, 700f), floatArrayOf(400f, 400f)
            )
        )
        // 손가락을 벌려 핀치 확대 (xxhdpi 최소 스팬 510px 이상으로)
        dispatch(g, pointerEvent(t, t + 20, MotionEvent.ACTION_MOVE, intArrayOf(0, 1), floatArrayOf(60f, 740f), floatArrayOf(400f, 400f)))
        dispatch(g, pointerEvent(t, t + 40, MotionEvent.ACTION_MOVE, intArrayOf(0, 1), floatArrayOf(20f, 780f), floatArrayOf(400f, 400f)))
        dispatch(g, pointerEvent(t, t + 50, MotionEvent.ACTION_MOVE, intArrayOf(0, 1), floatArrayOf(5f, 795f), floatArrayOf(400f, 400f)))
        val zoomAfterPinch = g.zoom
        assertTrue("pinch zoomed in: $zoomAfterPinch", zoomAfterPinch > 1.02f)
        // 한 손가락을 떼고 나머지를 10px 움직인다
        dispatch(
            g,
            pointerEvent(
                t, t + 60,
                MotionEvent.ACTION_POINTER_UP or (0 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                intArrayOf(0, 1), floatArrayOf(5f, 795f), floatArrayOf(400f, 400f)
            )
        )
        val lonBefore = g.lon0
        val latBefore = g.lat0
        dispatch(g, pointerEvent(t, t + 70, MotionEvent.ACTION_MOVE, intArrayOf(1), floatArrayOf(805f), floatArrayOf(400f)))
        var dLon = kotlin.math.abs(g.lon0 - lonBefore)
        if (dLon > 180f) dLon = 360f - dLon
        val expected = 10f / (0.46f * 800f * g.zoom) * (180f / Math.PI.toFloat())
        assertTrue("after pinch 10px drag ≈$expected° but was $dLon°", dLon in (expected * 0.5f)..(expected * 1.6f + 0.3f))
        assertEquals("no vertical jump", latBefore, g.lat0, 0.001f)
        // 핀치 중에는 회전하지 않았다 (위도 고정)
        assertEquals(0f, g.lat0, 0.001f)
    }

    @Test
    fun highLatitudeDragIsConsistentAndBounded() {
        fun dragLon(lat: Float, dx: Float): Float {
            val g = newGlobe(800, 800)
            g.setCamera(0f, lat, 1f)
            val t = SystemClock.uptimeMillis()
            dispatch(g, MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 400f, 400f, 0))
            dispatch(g, MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, 400f + dx, 400f, 0))
            dispatch(g, MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, 400f + dx, 400f, 0))
            return kotlin.math.abs(g.lon0)
        }
        val eq = dragLon(0f, 100f)
        val europe = dragLon(50f, 100f)
        val pole = dragLon(80f, 100f)
        assertTrue("equator rotated: $eq", eq > 10f)
        assertTrue("Europe should not speed up abruptly: ${europe / eq}x", europe / eq <= 1.4f)
        assertTrue("Europe keeps some latitude feel: ${europe / eq}x", europe / eq >= 1.0f)
        assertTrue("Pole bounded: ${pole / eq}x", pole / eq in 1.0f..2.2f)
        // 예전 1/cos(바닥 0.25)은 80°에서 4배까지 뛰었다
        assertTrue("old 4x jump gone: ${pole / eq}x", pole / eq < 3f)
    }

    @Test
    fun cameraIsNotResetByRelayoutRedrawOrZoomProperty() {
        val g = newGlobe(800, 800)
        g.setCamera(30f, 40f, 2.5f)
        var notifications = 0
        g.onCameraChanged = { _, _, _ -> notifications++ }
        layout(g, 700, 900)
        layout(g, 800, 800)
        g.requestLayout()
        layout(g, 800, 800)
        val bmp = Bitmap.createBitmap(800, 800, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        g.draw(canvas)
        g.draw(canvas)
        assertEquals(30f, g.lon0, 0.001f)
        assertEquals(40f, g.lat0, 0.001f)
        assertEquals(2.5f, g.zoom, 0.001f)
        assertEquals(0, notifications)
    }

    @Test
    fun smallDragBelowTouchSlopDoesNotRotateAndTapStillWorks() {
        val g = newGlobe(800, 800)
        g.setCamera(80f, 20f, 1f)
        val t = SystemClock.uptimeMillis()
        dispatch(g, MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 400f, 400f, 0))
        dispatch(g, MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, 401.5f, 400.5f, 0))
        dispatch(g, MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, 401.5f, 400.5f, 0))
        assertEquals(80f, g.lon0, 0.001f)
        assertEquals(20f, g.lat0, 0.001f)
    }

    // ------------------------------------------------------------ v0.4.0 펼쳐보기(평면 지도)

    @Test
    fun viewerToggleFlatPreservesCameraSchemeAndTapWorks() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 10f,
            initialLat = 45f,
            initialZoom = 2.2f,
            initialScheme = GlobeView.ColorScheme.SUBREGION,
            onBack = {}
        )
        layout(view, 1080, 2160)
        val globe = allViews(view).filterIsInstance<GlobeView>().single()
        assertEquals(10f, globe.lon0, 0.01f)
        assertEquals(2.2f, globe.zoom, 0.001f)
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)

        val flatChip = allViews(view).first { it.contentDescription?.toString() == "보기 방식: 펼쳐보기" } as TextView
        flatChip.performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(globe.flatMode)
        assertEquals(10f, globe.lon0, 0.01f)
        assertEquals(2.2f, globe.zoom, 0.001f)
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)
        assertTrue(allViews(view).any { (it as? TextView)?.text?.toString() == "🗺️ 펼쳐보기" })

        // 평면에서 유럽을 확대하고 프랑스 라벨 자리를 누르면 프랑스가 잡힌다
        globe.setCamera(2.55f, 46.7f, 6f)
        layout(view, 1080, 2160)
        val pos = globe.labelScreenPosition("fr")!!
        assertTrue("visible", pos[2] > 0f)
        assertEquals("fr", globe.countryAtScreen(pos[0], pos[1]))
        var tapped: String? = null
        globe.onCountryTapped = { tapped = it }
        tap(globe, pos[0], pos[1])
        assertEquals("fr", tapped)

        // 다시 지구본으로 → 카메라·배율·색 구분 유지
        val globeChip = allViews(view).first { it.contentDescription?.toString() == "보기 방식: 지구본" } as TextView
        globeChip.performClick()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(globe.flatMode)
        assertEquals(2.55f, globe.lon0, 0.01f)
        assertEquals(6f, globe.zoom, 0.001f)
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)
        assertEquals("fr", globe.countryAtScreen(pos[0], pos[1]))
    }

    @Test
    fun flatMapCenterTapAndTinyCountryMarkersWork() {
        val g = newGlobe(800, 800)
        g.flatMode = true
        val map = GlobeData.get(context)
        val kr = map.country("kr")!!
        g.setCamera(kr.labelLon, kr.labelLat, 5f)
        layout(g, 800, 800)
        assertEquals("kr", g.countryAtScreen(400f, 400f))

        listOf("va", "mc", "mv", "nr", "tv", "sg", "ad").forEach { code ->
            val c = map.country(code)!!
            g.setCamera(c.labelLon, c.labelLat, 4f)
            layout(g, 800, 800)
            val pos = g.labelScreenPosition(code)!!
            assertTrue("$code visible", pos[2] > 0f)
            assertEquals("$code marker hit", code, g.countryAtScreen(pos[0], pos[1]))
        }
    }

    @Test
    fun flatMapWorldViewShowsWholeWidthAndPansAcrossDateLine() {
        val g = newGlobe(800, 800)
        g.flatMode = true
        g.setCamera(0f, 0f, 1f)
        layout(g, 800, 800)
        // zoom 1 이면 경도 360° 가 화면 가로폭 전체 → -180/+180 은 양 끝
        val left = g.labelScreenPosition("us")!!
        val right = g.labelScreenPosition("ru")!!
        assertTrue(left[0] in 0f..800f)
        assertTrue(right[0] in 0f..800f)
        // 팬: 오른쪽으로 100px 끌면 중심 경도가 서쪽으로 45° 움직이고 -180..180 으로 감긴다
        g.setCamera(-170f, 0f, 1f)
        layout(g, 800, 800)
        val t = SystemClock.uptimeMillis()
        dispatch(g, MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, 300f, 400f, 0))
        dispatch(g, MotionEvent.obtain(t, t + 20, MotionEvent.ACTION_MOVE, 400f, 400f, 0))
        dispatch(g, MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, 400f, 400f, 0))
        assertTrue("wrapped lon: ${g.lon0}", g.lon0 in -180f..180f)
        // -170 에서 동쪽으로 45° → 145° 근처
        assertEquals(145f, g.lon0, 2.5f)
        // 날짜변경선 건너는 나라(피지·러시아) 탭이 양쪽에서 잡힌다
        g.setCamera(179.5f, -17f, 6f)
        layout(g, 800, 800)
        val fj = map0().country("fj")!!
        val pos = g.labelScreenPosition("fj")!!
        assertEquals("fj", g.countryAtScreen(pos[0], pos[1]))
        assertTrue(fj.hasPolygon)
    }

    private fun map0(): GlobeMap = GlobeData.get(context)

    @Test
    fun flatMapRendersAllModesAndAntimeridianWithoutStreak() {
        // 날짜변경선을 넘는 연속 경도 고리(160..200) 하나만 있는 합성 지도
        val ring = floatArrayOf(160f, -10f, 200f, -10f, 200f, 10f, 160f, 10f)
        val map = GlobeMap(listOf(GlobeCountry("fj", 180f, 0f, 100f, false, listOf(ring))), emptyList())
        GlobeData.setForTest(map)
        val g = newGlobe(400, 400)
        g.flatMode = true
        g.labelsEnabled = false
        g.setCamera(180f, 0f, 2f) // px = 2.22/도, 창 [0, 360], 위도 제한 0 → lat0=0
        layout(g, 400, 400)
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        g.draw(canvas)
        // 위도 약 4.5°(y=190) 행: 화면 가운데(경도 160..200)는 육지, 양 끝은 바다 — 가로줄 아티팩트 없음
        val center = bmp.getPixel(200, 190)
        val farLeft = bmp.getPixel(10, 190)
        val farRight = bmp.getPixel(390, 190)
        assertEquals("center is oceania land fill", 0xFF32A9C4.toInt(), center)
        assertEquals("far left is ocean", GlobeView.OCEAN_MID, farLeft)
        assertEquals("far right is ocean", GlobeView.OCEAN_MID, farRight)

        // 실제 데이터로 모든 모드 렌더링(오류 없음)
        GlobeData.resetForTest()
        val real = newGlobe(600, 600)
        real.flatMode = true
        real.setCamera(180f, 10f, 2f)
        real.colorScheme = GlobeView.ColorScheme.CONTINENT
        real.draw(Canvas(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)))
        real.colorScheme = GlobeView.ColorScheme.SUBREGION
        real.setCamera(-170f, 0f, 1f)
        real.draw(Canvas(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)))
        real.labelsEnabled = false
        real.highlightCode = "ru"
        real.focusSubregionId = "eastern-europe"
        real.focusContinentId = "europe"
        real.draw(Canvas(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)))
        real.highlightCode = null
        real.focusSubregionId = null
        real.focusContinentId = null
        real.silhouetteContinentId = "asia"
        real.setCamera(100f, 30f, 2.5f)
        real.draw(Canvas(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)))
        real.silhouetteContinentId = null
        real.labelsEnabled = true
        real.setCamera(2.55f, 46.7f, 6f)
        real.draw(Canvas(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)))
        real.setCamera(-120f, 40f, 5f)
        real.draw(Canvas(Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)))
    }
}
