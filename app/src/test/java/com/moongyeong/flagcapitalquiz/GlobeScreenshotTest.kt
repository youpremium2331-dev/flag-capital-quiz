package com.moongyeong.flagcapitalquiz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizEngine
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.GlobeScreens
import com.moongyeong.flagcapitalquiz.ui.GlobeView
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/**
 * v0.3.0 지구본 화면 PNG를 docs/screens/ 에 저장한다(항상 통과).
 * Robolectric 이 그린 화면이며 국기는 번들 PNG 로 그린다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlobeScreenshotTest {

    private val outDir = File("/workspace/flag-capital-quiz/docs/screens")
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        Flags.resetCacheForTest()
        Flags.emojiOverride = false
    }

    @After
    fun tearDown() {
        Flags.emojiOverride = null
        Flags.resetCacheForTest()
    }

    /** 정확한 크기(1080x2160)로 재고 그려 PNG 로 저장한다. */
    private fun capture(view: View, name: String): Bitmap {
        val w = 1080
        val h = 2160
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.parseColor("#0E1116"))
        view.draw(canvas)
        save(bmp, name)
        return bmp
    }

    private fun captureScroll(scroll: ScrollView, name: String) {
        val content = scroll.getChildAt(0)
        val w = 1080
        content.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val h = content.measuredHeight.coerceAtMost(4600)
        content.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.parseColor("#0E1116"))
        content.draw(canvas)
        save(bmp, name)
    }

    private fun save(bmp: Bitmap, name: String) {
        outDir.mkdirs()
        File(outDir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File(outDir, name).length() > 1000)
    }

    private fun findGlobe(root: View): GlobeView? {
        if (root is GlobeView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) findGlobe(root.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun tapAt(view: View, x: Float, y: Float) {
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
    fun captureMenu() {
        captureScroll(GlobeScreens.menu(context, {}, {}, {}, {}), "20-globe-menu.png")
    }

    @Test
    fun captureViewerFar() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 80f,
            initialLat = 20f,
            initialZoom = 1f,
            onBack = {}
        )
        capture(view, "21-globe-view-far.png")
    }

    @Test
    fun captureViewerMid() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 15f,
            initialLat = 50f,
            initialZoom = 2.5f,
            onBack = {}
        )
        capture(view, "22-globe-view-mid.png")
    }

    @Test
    fun captureViewerNear() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 2.55f,
            initialLat = 46.7f,
            initialZoom = 4.3f,
            onBack = {}
        )
        capture(view, "23-globe-view-near.png")
    }

    @Test
    fun captureViewerSubregionColors() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 15f,
            initialLat = 50f,
            initialZoom = 2.5f,
            initialScheme = GlobeView.ColorScheme.SUBREGION,
            onBack = {}
        )
        capture(view, "24-globe-view-subregion-colors.png")
    }

    @Test
    fun captureTapPopup() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 2.55f,
            initialLat = 46.7f,
            initialZoom = 2.5f,
            onBack = {}
        )
        val w = 1080
        val h = 2160
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val globe = findGlobe(view)!!
        val pos = globe.labelScreenPosition("fr")!!
        // GlobeView 의 화면 좌표 → 루트 기준 좌표
        val loc = IntArray(2)
        globe.getLocationInWindow(loc)
        val rootLoc = IntArray(2)
        view.getLocationInWindow(rootLoc)
        tapAt(globe, pos[0] + (loc[0] - rootLoc[0]), pos[1] + (loc[1] - rootLoc[1]))
        capture(view, "25-globe-tap-popup.png")
    }

    @Test
    fun captureContinentPick() {
        captureScroll(GlobeScreens.continentPick(context, {}, {}), "26-globe-continent-pick.png")
    }

    @Test
    fun captureSubregionPick() {
        val europe = GlobeRegions.continent("europe")!!
        captureScroll(GlobeScreens.subregionPick(context, europe, {}, {}), "27-globe-subregion-pick.png")
        val oceania = GlobeRegions.continent("oceania")!!
        captureScroll(GlobeScreens.subregionPick(context, oceania, {}, {}), "27b-globe-subregion-pick-oceania.png")
    }

    @Test
    fun captureRegionQuiz() {
        val run = GlobeQuizEngine.buildRegionRun("western-europe", Random(7))
        captureScroll(GlobeScreens.quiz(context, run, combo = 4, onChoose = {}, onNext = {}, onBack = {}), "28-globe-quiz-country.png")
        run.choose(run.question.answerIndex)
        captureScroll(GlobeScreens.quiz(context, run, combo = 5, onChoose = {}, onNext = {}, onBack = {}), "29-globe-quiz-country-answer.png")

        val run2 = GlobeQuizEngine.buildRegionRun("southern-europe", Random(11))
        run2.choose((run2.question.answerIndex + 1) % 4)
        captureScroll(GlobeScreens.quiz(context, run2, combo = 0, onChoose = {}, onNext = {}, onBack = {}), "29b-globe-quiz-wrong.png")
    }

    @Test
    fun captureRandomQuiz() {
        val europe = GlobeRegions.continent("europe")!!
        val run = GlobeQuizEngine.buildRandomRun(europe, Random(3))
        captureScroll(GlobeScreens.quiz(context, run, combo = 0, onChoose = {}, onNext = {}, onBack = {}), "30-globe-random-continent.png")
        run.choose(run.question.answerIndex)
        run.advance()
        captureScroll(GlobeScreens.quiz(context, run, combo = 1, onChoose = {}, onNext = {}, onBack = {}), "31-globe-random-country.png")
    }

    @Test
    fun captureResult() {
        val run = GlobeQuizEngine.buildRegionRun("southern-europe", Random(5))
        for (i in 0 until run.total) {
            if (i == 2 || i == 6) run.choose((run.question.answerIndex + 1) % 4)
            else run.choose(run.question.answerIndex)
            if (i < run.total - 1) run.advance()
        }
        captureScroll(GlobeScreens.result(context, run, {}, {}, {}), "32-globe-quiz-result.png")
    }

    @Test
    fun captureSoutheastAsiaQuiz() {
        val run = GlobeQuizEngine.buildRegionRun("south-eastern-asia", Random(9))
        captureScroll(GlobeScreens.quiz(context, run, combo = 0, onChoose = {}, onNext = {}, onBack = {}), "33-globe-quiz-sea.png")
    }

    // ------------------------------------------------------------ v0.4.0 펼쳐보기(평면 지도)

    @Test
    fun captureFlatWorld() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 80f,
            initialLat = 0f,
            initialZoom = 1f,
            initialFlat = true,
            onBack = {}
        )
        capture(view, "40-flat-world.png")
    }

    @Test
    fun captureFlatWorldSubregion() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 80f,
            initialLat = 0f,
            initialZoom = 1f,
            initialScheme = GlobeView.ColorScheme.SUBREGION,
            initialFlat = true,
            onBack = {}
        )
        capture(view, "41-flat-world-subregion.png")
    }

    @Test
    fun captureFlatEuropeNear() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 12f,
            initialLat = 50f,
            initialZoom = 7f,
            initialFlat = true,
            onBack = {}
        )
        capture(view, "42-flat-europe-near.png")
    }

    @Test
    fun captureFlatAsiaMidAndNear() {
        val mid = GlobeScreens.viewer(
            context,
            initialLon = 100f,
            initialLat = 25f,
            initialZoom = 5f,
            initialFlat = true,
            onBack = {}
        )
        capture(mid, "43-flat-asia-near.png")

        val worldMid = GlobeScreens.viewer(
            context,
            initialLon = 15f,
            initialLat = 20f,
            initialZoom = 2.3f,
            initialFlat = true,
            onBack = {}
        )
        capture(worldMid, "44-flat-world-mid.png")
    }

    @Test
    fun captureFlatDateLine() {
        val world = GlobeScreens.viewer(
            context,
            initialLon = 180f,
            initialLat = 0f,
            initialZoom = 1.6f,
            initialFlat = true,
            onBack = {}
        )
        capture(world, "45-flat-antimeridian.png")

        val zoom = GlobeScreens.viewer(
            context,
            initialLon = 178f,
            initialLat = 15f,
            initialZoom = 5.5f,
            initialFlat = true,
            onBack = {}
        )
        capture(zoom, "46-flat-dateline-zoom.png")
    }

    @Test
    fun captureFlatTapPopup() {
        val view = GlobeScreens.viewer(
            context,
            initialLon = 12f,
            initialLat = 50f,
            initialZoom = 7f,
            initialFlat = true,
            onBack = {}
        )
        val w = 1080
        val h = 2160
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val globe = findGlobe(view)!!
        val pos = globe.labelScreenPosition("fr")!!
        val loc = IntArray(2)
        globe.getLocationInWindow(loc)
        val rootLoc = IntArray(2)
        view.getLocationInWindow(rootLoc)
        tapAt(globe, pos[0] + (loc[0] - rootLoc[0]), pos[1] + (loc[1] - rootLoc[1]))
        capture(view, "47-flat-tap-popup.png")
    }
}
