package com.moongyeong.flagcapitalquiz

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.data.ProgressStore
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.GlobeView
import com.moongyeong.flagcapitalquiz.ui.Screens
import com.moongyeong.flagcapitalquiz.ui.Sfx
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** v0.3.0 지구본 메뉴·보기·퀴즈 Activity 흐름 검사(Robolectric). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class GlobeAppUiTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Flags.resetCacheForTest()
        Flags.emojiOverride = true
        context.getSharedPreferences(ProgressStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        Sfx.resetForTest()
    }

    @After
    fun tearDown() {
        Flags.emojiOverride = null
        Flags.resetCacheForTest()
        Sfx.resetForTest()
    }

    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idle()

    private fun store() = ProgressStore(context)

    private fun allViews(root: View): List<View> = buildList {
        add(root)
        if (root is ViewGroup) for (i in 0 until root.childCount) addAll(allViews(root.getChildAt(i)))
    }

    private fun texts(root: View): List<String> =
        allViews(root).filterIsInstance<TextView>().map { it.text.toString() }

    private fun findByDesc(root: View, desc: String): View? =
        allViews(root).firstOrNull { it.contentDescription?.toString() == desc }

    private fun findByText(root: View, value: String): TextView? =
        allViews(root).filterIsInstance<TextView>().firstOrNull { it.text.toString() == value }

    private fun clickByDesc(root: View, desc: String) {
        val v = findByDesc(root, desc)
        assertNotNull("no view with desc: $desc", v)
        v!!.performClick()
        idle()
    }

    /** 글자를 찾아 가장 가까운 누를 수 있는 조상(카드)을 누른다. */
    private fun clickText(root: View, value: String) {
        var v: View? = findByText(root, value)
        assertNotNull("no text: $value", v)
        while (v != null && !v.isClickable) v = v.parent as? View
        assertNotNull("no clickable ancestor for: $value", v)
        v!!.performClick()
        idle()
    }

    private fun launch(): MainActivity {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        return a
    }

    private fun layoutActivity(a: MainActivity) {
        val d = a.window.decorView
        d.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2160, View.MeasureSpec.EXACTLY)
        )
        d.layout(0, 0, 1080, 2160)
        idle()
    }

    private fun tap(view: View, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0)
        view.dispatchTouchEvent(down)
        view.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
        idle()
    }

    @Test
    fun homeShowsGlobeEntryAndInvokesCallback() {
        var globe = 0
        val v = Screens.home(context, onGlobe = { globe++ }) {}
        val t = texts(v)
        assertTrue(t.contains("지구본"))
        assertTrue(t.any { it.contains("지구본 돌리기") && it.contains("랜덤 퀴즈") })
        clickText(v, "지구본")
        assertEquals(1, globe)
    }

    @Test
    fun activityGlobeViewerZoomColorPopupAndBackFlow() {
        val a = launch()
        val decor = a.window.decorView

        // 홈 → 지구본 메뉴
        clickText(decor, "지구본")
        var t = texts(decor)
        assertTrue(t.contains("🌍 지구본"))
        assertTrue(t.contains("지구본 둘러보기"))
        assertTrue(t.contains("대륙·지역 퀴즈"))
        assertTrue(t.contains("랜덤 퀴즈"))

        // 지구본 보기: 멀리서 → 대륙 이름
        clickText(decor, "지구본 둘러보기")
        t = texts(decor)
        assertTrue(t.contains("멀리서 · 대륙 이름"))
        assertNotNull(findByDesc(decor, "지구본"))
        layoutActivity(a)
        val globe = allViews(decor).filterIsInstance<GlobeView>().single()
        assertEquals(GlobeView.LabelTier.FAR, GlobeView.tierFor(globe.zoom))

        // + 두 번 → 나라 이름(국기) → 나라+수도
        clickByDesc(decor, "확대")
        assertTrue(texts(decor).contains("확대 · 대륙 이름 + 나라 이름(국기)"))
        clickByDesc(decor, "확대")
        assertTrue(texts(decor).contains("더 확대 · 나라 이름 + 수도 이름(국기·대륙 포함)"))
        clickByDesc(decor, "축소")
        clickByDesc(decor, "축소")
        assertTrue(texts(decor).contains("멀리서 · 대륙 이름"))

        // 색 구분 전환
        clickByDesc(decor, "색 구분: 세부 지역")
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)
        clickByDesc(decor, "색 구분: 대륙")
        assertEquals(GlobeView.ColorScheme.CONTINENT, globe.colorScheme)

        // 처음 위치로 → 기본 카메라(80, 20) 한가운데는 인도. 누르면 국기와 이름만.
        clickByDesc(decor, "처음 위치로")
        layoutActivity(a)
        tap(globe, globe.width / 2f, globe.height / 2f)
        val card = allViews(decor).firstOrNull { it.contentDescription?.toString() == "나라 카드" }
        assertNotNull("country popup card", card)
        assertEquals(View.VISIBLE, card!!.visibility)
        val cardTexts = allViews(card).filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue("popup name: $cardTexts", cardTexts.contains("인도"))
        assertFalse("popup has no capital", cardTexts.any { it.contains("뉴델리") || it.contains("New Delhi") })

        // 빈 곳(지구 원반 밖)을 누르면 닫힌다
        tap(globe, 4f, 4f)
        assertEquals(View.GONE, card.visibility)

        // 카메라(확대 상태)는 화면을 나갔다 돌아와도 이어진다
        clickByDesc(decor, "확대")
        assertTrue(texts(decor).contains("확대 · 대륙 이름 + 나라 이름(국기)"))
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("지구본 둘러보기"))
        clickText(decor, "지구본 둘러보기")
        assertTrue(texts(decor).contains("확대 · 대륙 이름 + 나라 이름(국기)"))

        // 뒤로 → 메뉴 → 뒤로 → 홈
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("지구본 둘러보기"))
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("국기·수도 퀴즈"))
    }

    @Test
    fun activityRegionQuizFlowFromContinentToSubregionToQuiz() {
        val a = launch()
        val decor = a.window.decorView

        clickText(decor, "지구본")
        clickText(decor, "대륙·지역 퀴즈")
        var t = texts(decor)
        assertTrue(t.contains("🧩 대륙·지역 퀴즈"))
        listOf("유럽", "아시아", "북아메리카", "남아메리카", "아프리카", "오세아니아").forEach { name ->
            assertNotNull("대륙: $name", findByDesc(decor, "대륙: $name"))
        }

        // 대륙 → 세부 지역 선택 화면(그 대륙이 확대된 지구본 + 세부 지역 버튼)
        clickByDesc(decor, "대륙: 남아메리카")
        t = texts(decor)
        assertTrue(t.contains("🗺️ 남아메리카"))
        assertTrue(t.contains("12개국 · 세부 지역 1개"))
        assertNotNull(findByDesc(decor, "대륙 지구본"))
        assertNotNull(findByDesc(decor, "세부 지역: 남아메리카"))

        // 세부 지역 → 퀴즈 시작 (12개국 중 10문제)
        clickByDesc(decor, "세부 지역: 남아메리카")
        t = texts(decor)
        assertTrue(t.any { it.contains("남아메리카 퀴즈") })
        assertTrue(t.contains("1 / 10"))
        assertTrue(t.contains("색으로 강조된 나라의 이름은?"))
        assertNotNull(findByDesc(decor, "퀴즈 지구본"))
        for (i in 1..4) assertNotNull("보기 $i", findByDesc(decor, "보기 $i"))

        // 보기 1을 고르면 정답/오답 표시 + 콤보·오답 노트 반영
        clickByDesc(decor, "보기 1")
        t = texts(decor)
        val right = t.contains("정답이에요! 🎉")
        assertTrue(right || t.contains("아쉬워요! 정답은…"))
        if (right) {
            assertEquals(1, store().combo)
            assertTrue(store().wrongNotes.isEmpty())
        } else {
            assertEquals(0, store().combo)
            assertEquals(1, store().wrongNotes.size)
            assertEquals("south-america", GlobeRegions.subregionOf(store().wrongNotes[0])?.id)
        }
        clickText(decor, "다음 문제 →")
        assertTrue(texts(decor).contains("2 / 10"))

        // 뒤로: 퀴즈 → 세부 지역 선택 → 대륙 선택 → 지구본 메뉴 → 홈
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertNotNull(findByDesc(decor, "세부 지역: 남아메리카"))
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("대륙을 고르면 세부 지역이 색으로 나뉘어 보여요."))
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("지구본 둘러보기"))
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("국기·수도 퀴즈"))
    }

    @Test
    fun activityRegionQuizRunsToResultAndRetries() {
        val a = launch()
        val decor = a.window.decorView

        clickText(decor, "지구본")
        clickText(decor, "대륙·지역 퀴즈")
        clickByDesc(decor, "대륙: 오세아니아")
        var t = texts(decor)
        assertTrue(t.contains("🗺️ 오세아니아"))
        assertTrue(t.contains("14개국 · 세부 지역 4개"))
        listOf("오스트레일리아·뉴질랜드", "멜라네시아", "미크로네시아", "폴리네시아").forEach { name ->
            assertNotNull("세부 지역: $name", findByDesc(decor, "세부 지역: $name"))
        }

        // 폴리네시아(3개국) → 3문제
        clickByDesc(decor, "세부 지역: 폴리네시아")
        t = texts(decor)
        assertTrue(t.any { it.contains("폴리네시아 퀴즈") })
        assertTrue(t.contains("1 / 3"))
        for (i in 0 until 3) {
            assertTrue(texts(decor).contains("${i + 1} / 3"))
            clickByDesc(decor, "보기 1")
            val after = texts(decor)
            assertTrue(after.any { it == "정답이에요! 🎉" || it == "아쉬워요! 정답은…" })
            clickText(decor, if (i == 2) "결과 보기" else "다음 문제 →")
        }
        t = texts(decor)
        assertTrue("score shown: ${t.filter { it.contains("/") }}", t.any { it.matches(Regex("\\d+ / 3")) })
        assertTrue(t.contains("같은 범위 다시 풀기"))
        assertTrue(t.contains("다른 세부 지역 고르기"))
        assertTrue(t.contains("처음으로"))
        assertTrue(t.any { it.startsWith("틀린 문제 다시 보기") || it.contains("틀린 문제가 없어요") })

        // 같은 범위 다시 풀기 → 새 판 1 / 3
        clickText(decor, "같은 범위 다시 풀기")
        assertTrue(texts(decor).contains("1 / 3"))
        assertTrue(texts(decor).any { it.contains("폴리네시아 퀴즈") })

        // 뒤로 → 세부 지역 선택
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertNotNull(findByDesc(decor, "세부 지역: 폴리네시아"))
    }

    @Test
    fun activityRandomQuizFlowFromContinentShapeToResult() {
        val a = launch()
        val decor = a.window.decorView

        clickText(decor, "지구본")
        clickText(decor, "랜덤 퀴즈")
        var t = texts(decor)
        assertTrue(t.contains("🎲 랜덤 퀴즈"))
        assertTrue(t.contains("이 대륙은 어디일까요?"))
        assertTrue(t.contains("1 / 11"))
        for (i in 1..6) assertNotNull("대륙 보기 $i", findByDesc(decor, "보기 $i"))
        assertNotNull(findByDesc(decor, "퀴즈 지구본"))

        // 1번: 대륙 모양 보고 대륙 맞히기
        clickByDesc(decor, "보기 1")
        t = texts(decor)
        val continentRight = t.contains("정답이에요! 🎉")
        assertTrue(continentRight || t.contains("아쉬워요! 정답은…"))
        if (continentRight) assertEquals(1, store().combo) else assertEquals(0, store().combo)
        assertTrue("continent question never adds a wrong note", store().wrongNotes.isEmpty())

        clickText(decor, "다음 문제 →")
        t = texts(decor)
        assertTrue(t.contains("색으로 강조된 나라의 이름은?"))
        assertTrue(t.contains("2 / 11"))

        // 2~11번: 그 대륙의 나라 이름 맞히기 (10문제) 이어서 결과까지
        for (n in 2..11) {
            val before = texts(decor)
            assertTrue("progress $n", before.contains("$n / 11"))
            assertTrue(before.any { it.endsWith("나라 이어 맞히기") })
            clickByDesc(decor, "보기 1")
            val after = texts(decor)
            assertTrue(after.any { it == "정답이에요! 🎉" || it == "아쉬워요! 정답은…" })
            clickText(decor, if (n == 11) "결과 보기" else "다음 문제 →")
        }
        t = texts(decor)
        assertTrue("random result score", t.any { it.matches(Regex("\\d+ / 11")) })
        assertTrue(t.any { it.contains("🎲 랜덤 퀴즈 · ") })
        assertTrue(t.contains("같은 범위 다시 풀기"))
        assertTrue(t.contains("지구본 메뉴로"))

        // 결과에서 뒤로 → 랜덤이므로 지구본 메뉴
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("지구본 둘러보기"))
        a.onBackPressedDispatcher.onBackPressed(); idle()
        assertTrue(texts(decor).contains("국기·수도 퀴즈"))
    }

    @Test
    fun globeQuizWorksEvenWhenFlagsUseBundledPng() {
        Flags.emojiOverride = false
        val a = launch()
        val decor = a.window.decorView
        clickText(decor, "지구본")
        clickText(decor, "랜덤 퀴즈")
        clickByDesc(decor, "보기 1")
        val t = texts(decor)
        assertTrue(t.any { it == "정답이에요! 🎉" || it == "아쉬워요! 정답은…" })
    }

    @Test
    fun activityViewerSwitchesToFlatMapAndRemembersMode() {
        val a = launch()
        val decor = a.window.decorView
        clickText(decor, "지구본")
        clickText(decor, "지구본 둘러보기")
        layoutActivity(a)
        var globe = allViews(decor).filterIsInstance<GlobeView>().single()
        assertFalse(globe.flatMode)
        assertTrue(texts(decor).contains("🌍 지구본"))

        // 🌐 지구본 → 🗺️ 펼쳐보기
        clickByDesc(decor, "보기 방식: 펼쳐보기")
        globe = allViews(decor).filterIsInstance<GlobeView>().single()
        assertTrue(globe.flatMode)
        assertTrue(texts(decor).contains("🗺️ 펼쳐보기"))
        assertTrue(texts(decor).contains("멀리서 · 대륙 이름"))

        // 평면에서도 + − 버튼과 색 구분이 동작한다
        val z0 = globe.zoom
        clickByDesc(decor, "확대")
        assertTrue("flat zoom in: ${globe.zoom}", globe.zoom > z0)
        clickByDesc(decor, "색 구분: 세부 지역")
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)

        // 나라를 누르면 국기와 이름만 뜨는 카드 (확대 상태라 작은 점 마커에 가려지지 않는다)
        layoutActivity(a)
        val pos = globe.labelScreenPosition("in")!!
        assertTrue("india visible in flat world: $pos", pos[2] > 0f && pos[0] in 0f..globe.width.toFloat())
        tap(globe, pos[0], pos[1])
        val card = allViews(decor).firstOrNull { it.contentDescription?.toString() == "나라 카드" }
        assertNotNull("country popup card in flat mode", card)
        assertEquals(View.VISIBLE, card!!.visibility)
        val cardTexts = allViews(card).filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue("popup name: $cardTexts", cardTexts.contains("인도"))
        assertFalse("popup has no capital", cardTexts.any { it.contains("뉴델리") || it.contains("New Delhi") })
        clickByDesc(decor, "축소")

        // 다른 화면에 갔다 돌아와도 펼쳐보기·카메라·색 구분 유지
        val lon = globe.lon0
        val zoom = globe.zoom
        a.onBackPressedDispatcher.onBackPressed(); idle()
        clickText(decor, "지구본 둘러보기")
        layoutActivity(a)
        globe = allViews(decor).filterIsInstance<GlobeView>().single()
        assertTrue(globe.flatMode)
        assertEquals(lon, globe.lon0, 0.01f)
        assertEquals(zoom, globe.zoom, 0.001f)
        assertEquals(GlobeView.ColorScheme.SUBREGION, globe.colorScheme)
        layoutActivity(a)
        assertEquals("camera kept after relayout", lon, globe.lon0, 0.01f)

        // 다시 🌐 지구본으로
        clickByDesc(decor, "보기 방식: 지구본")
        globe = allViews(decor).filterIsInstance<GlobeView>().single()
        assertFalse(globe.flatMode)
        assertTrue(texts(decor).contains("🌍 지구본"))
    }
}
