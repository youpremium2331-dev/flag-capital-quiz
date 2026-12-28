package com.moongyeong.flagcapitalquiz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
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
 * v0.5.0 '정복한 문제' 별 버튼·목록 화면을 PNG 로 찍어 확인하기 위한 도구(항상 통과).
 * 미표시 회색 별 → 표시 검은 별(흰 테두리), 즐겨찾기 노란 별과의 구분, 목록·단계·도감 화면을 담는다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BlacklistScreenshotTest {

    private val outDir = File("/workspace/flag-capital-quiz/docs/screens")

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

    /** ScrollView 안쪽 전체를 한 장에 담는다. */
    private fun captureScroll(scroll: ScrollView, name: String) {
        val content = scroll.getChildAt(0)
        val w = 1080
        content.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val h = content.measuredHeight.coerceAtMost(4200)
        content.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.parseColor("#0E1116"))
        content.draw(canvas)
        outDir.mkdirs()
        File(outDir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File(outDir, name).length() > 1000)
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
        // 두 별 모두 미표시: 왼쪽 즐겨찾기 ☆, 오른쪽 정복한 문제 회색 ☆
        captureScroll(
            Screens.quiz(context, run, {}, {}, favorite = false, blacklisted = false),
            "50-quiz-stars-unmarked.png"
        )
        // 즐겨찾기 노란 별 + 정복한 문제 회색 별
        captureScroll(
            Screens.quiz(context, run, {}, {}, favorite = true, blacklisted = false),
            "51-quiz-favorite-yellow.png"
        )
        // 정복한 문제 검은 별(흰 테두리) + 즐겨찾기 ☆
        captureScroll(
            Screens.quiz(context, run, {}, {}, favorite = false, blacklisted = true),
            "52-quiz-black-marked.png"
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
    }
}
