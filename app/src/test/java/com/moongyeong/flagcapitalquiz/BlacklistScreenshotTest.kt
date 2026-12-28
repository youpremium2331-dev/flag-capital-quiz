package com.moongyeong.flagcapitalquiz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.BlacklistText
import com.moongyeong.flagcapitalquiz.ui.CodexScreens
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.Screens
import com.moongyeong.flagcapitalquiz.ui.StudyScreens
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * v0.5.1 '정복한 문제' 별(위치 맞바꿈 · 꽉 찬 별)과 목록·단계·도감 화면을 PNG 로 찍어 확인하기 위한 도구(항상 통과).
 * 왼쪽 = 정복한 문제(미표시 꽉 찬 회색 ★ / 표시 꽉 찬 네이비 ★), 오른쪽 = 즐겨찾기(☆ / 노란 ★).
 * 머리줄 확대 컷(61·62)으로 어두운 배경에서 네이비 별이 눈에 보이는지도 확인한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlacklistScreenshotTest {

    private val outDir = File("/workspace/flag-capital-quiz/docs/screens")
    private val bg = android.graphics.Color.parseColor("#0E1116")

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

    private fun layoutScroll(scroll: ScrollView): Triple<View, Int, Int> {
        val content = scroll.getChildAt(0)
        val w = 1080
        content.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val h = content.measuredHeight.coerceAtMost(4200)
        content.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return Triple(content, w, h)
    }

    private fun drawContent(content: View, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(bg)
        content.draw(canvas)
        return bmp
    }

    private fun save(bmp: Bitmap, name: String) {
        outDir.mkdirs()
        File(outDir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File(outDir, name).length() > 1000)
    }

    /** ScrollView 안쪽 전체를 한 장에 담는다. */
    private fun captureScroll(scroll: ScrollView, name: String) {
        val (content, w, h) = layoutScroll(scroll)
        save(drawContent(content, w, h), name)
    }

    private fun findView(root: View, desc: String): View? {
        if (root.contentDescription?.toString() == desc) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findView(root.getChildAt(i), desc)?.let { return it }
            }
        }
        return null
    }

    /** root 기준으로 target 의 왼쪽·위 좌표를 누적해 구한다. */
    private fun offsetIn(root: View, target: View): Pair<Int, Int> {
        var x = 0
        var y = 0
        var v: View? = target
        while (v != null && v !== root) {
            x += v.left
            y += v.top
            v = v.parent as? View
        }
        return x to y
    }

    /** 머리줄 우상단 두 별을 3배로 확대해 잘라 저장한다(가시성 확인용). */
    private fun captureHeaderZoom(scroll: ScrollView, blacklistDesc: String, name: String) {
        val (content, w, h) = layoutScroll(scroll)
        val bmp = drawContent(content, w, h)
        val blackStar = findView(content, blacklistDesc)
        val favStar = findView(content, "즐겨찾기")
        assertNotNull("blacklist star must exist", blackStar)
        assertNotNull("favorite star must exist", favStar)
        val (bx, by) = offsetIn(content, blackStar!!)
        val (fx, fy) = offsetIn(content, favStar!!)
        val left = (min(bx, fx) - 16).coerceAtLeast(0)
        val top = (min(by, fy) - 16).coerceAtLeast(0)
        val right = (max(bx + blackStar.width, fx + favStar.width) + 16).coerceAtMost(w)
        val bottom = (max(by + blackStar.height, fy + favStar.height) + 16).coerceAtMost(h)
        val crop = Bitmap.createBitmap(bmp, left, top, right - left, bottom - top)
        val zoomed = Bitmap.createScaledBitmap(crop, crop.width * 3, crop.height * 3, false)
        save(zoomed, name)
    }

    private fun question(mode: GameMode, code: String, seed: Int) =
        QuizEngine.buildQuestion(
            mode,
            CountryBank.byCode.getValue(code),
            CountryBank.level(CountryBank.byCode.getValue(code).level),
            Random(seed)
        )

    @Test
    fun captureQuizStarsAllStates() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val q = question(GameMode.FLAG_TO_COUNTRY, "fr", 4)
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))

        // 두 별 모두 미표시: 왼쪽 정복한 문제 = 꽉 찬 회색 ★, 오른쪽 즐겨찾기 = ☆
        val unmarked = Screens.quiz(context, run, {}, {}, favorite = false, blacklisted = false)
        captureScroll(unmarked, "50-quiz-stars-unmarked.png")
        captureHeaderZoom(unmarked, BlacklistText.STAR_DESC_MARK, "62-quiz-header-zoom-unmarked.png")

        // 왼쪽 정복한 문제 = 꽉 찬 회색 ★, 오른쪽 즐겨찾기 = 노란 ★
        captureScroll(
            Screens.quiz(context, run, {}, {}, favorite = true, blacklisted = false),
            "51-quiz-favorite-yellow.png"
        )

        // 왼쪽 정복한 문제 = 꽉 찬 네이비 ★, 오른쪽 즐겨찾기 = ☆
        val marked = Screens.quiz(context, run, {}, {}, favorite = false, blacklisted = true)
        captureScroll(marked, "52-quiz-navy-marked.png")
        captureHeaderZoom(marked, BlacklistText.STAR_DESC_UNMARK, "61-quiz-header-zoom-navy.png")

        // 정복한 문제 = 꽉 찬 네이비 ★ + 즐겨찾기 = 노란 ★ (둘 다 표시)
        captureScroll(
            Screens.quiz(context, run, {}, {}, favorite = true, blacklisted = true),
            "60-quiz-both-marked.png"
        )
    }

    @Test
    fun captureBlacklistListAndHome() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val list = listOf("fr", "jp", "tr").map { CountryBank.byCode.getValue(it) }
        captureScroll(StudyScreens.blacklist(context, list, {}) {}, "53-blacklist-list.png")
        captureScroll(StudyScreens.blacklist(context, emptyList(), {}) {}, "54-blacklist-empty.png")
        captureScroll(
            Screens.home(context, favoriteCount = 3, wrongCount = 2, blacklistCount = 3) {},
            "55-home-blacklist-card.png"
        )
    }

    @Test
    fun captureLevelsWithBlacklist() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val l1 = CountryBank.level(1)
        val l2 = CountryBank.level(2)
        val l3 = CountryBank.level(3)
        // 1단계: 6개국 정복(24개국 남음), 2단계: 전부 정복, 3단계: 27개국 정복(3개국 남음)
        val blacklist = (l1.take(6) + l2 + l3.dropLast(3)).map { it.code }.toSet()
        captureScroll(
            Screens.level(context, GameMode.FLAG_TO_COUNTRY, {}, {}, blacklist = blacklist),
            "56-levels-blacklist.png"
        )
    }

    @Test
    fun captureCodexBlacklistBadge() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val frIndex = CountryBank.countries.indexOfFirst { it.code == "fr" }
        captureScroll(
            CodexScreens.codex(
                context, CountryBank.countries, filter = 0, grid = false, page = frIndex,
                onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {},
                blacklist = setOf("fr")
            ),
            "57-codex-blacklist-pager.png"
        )
        captureScroll(
            CodexScreens.codex(
                context, CountryBank.level(1), filter = 1, grid = true, page = 0,
                onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {},
                blacklist = setOf("fr", "jp")
            ),
            "58-codex-blacklist-grid.png"
        )
        captureScroll(
            CodexScreens.detail(context, CountryBank.byCode.getValue("fr"), blacklisted = true) {},
            "59-codex-blacklist-detail.png"
        )
        // 문구가 한곳(BlacklistText)에서 온다는 확인용 이름
        assertTrue(BlacklistText.LIST_TITLE.contains(BlacklistText.NAME))
        assertEquals(BlacklistText.EMPTY_BODY, "문제 화면 왼쪽 위의 회색 별을 눌러\n완벽하게 외운 나라를 정복한 문제로\n표시해 보세요.")
    }
}
