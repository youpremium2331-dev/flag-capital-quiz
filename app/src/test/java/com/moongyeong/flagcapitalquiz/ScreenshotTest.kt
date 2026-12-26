package com.moongyeong.flagcapitalquiz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizCollection
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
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
 * 화면을 PNG 로 찍어 확인하기 위한 도구(항상 통과).
 * 실기기 화면은 아니고 Robolectric 이 그린 레이아웃이다. 국기는 이모지 대신 번들 PNG 로 그린다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotTest {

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

    private fun capture(view: View, name: String) {
        val w = 1080
        val h = 2160
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, w, h)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        outDir.mkdirs()
        File(outDir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue(File(outDir, name).length() > 1000)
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
        QuizEngine.buildQuestion(mode, CountryBank.byCode.getValue(code), CountryBank.level(CountryBank.byCode.getValue(code).level), Random(seed))

    @Test
    fun captureHome() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        captureScroll(Screens.home(context, favoriteCount = 3, wrongCount = 2) {}, "01-home.png")
    }

    @Test
    fun captureLevels() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        captureScroll(Screens.level(context, GameMode.FLAG_TO_COUNTRY, {}, {}), "02-levels.png")
    }

    @Test
    fun captureFlagQuiz() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val q = question(GameMode.FLAG_TO_COUNTRY, "fr", 4)
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))
        captureScroll(Screens.quiz(context, run, {}, {}), "03-quiz-flag.png")
        run.choose(q.answerIndex)
        captureScroll(Screens.quiz(context, run, {}, {}), "04-quiz-flag-answer.png")
    }

    @Test
    fun captureCountryToFlagQuiz() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val q = question(GameMode.COUNTRY_TO_FLAG, "jp", 2)
        val run = QuizRun(GameMode.COUNTRY_TO_FLAG, 1, listOf(q))
        captureScroll(Screens.quiz(context, run, {}, {}), "05-quiz-country.png")
        run.choose((q.answerIndex + 1) % 4)
        captureScroll(Screens.quiz(context, run, {}, {}), "06-quiz-country-wrong.png")
    }

    @Test
    fun captureCapitalQuiz() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val q = question(GameMode.FLAG_TO_CAPITAL, "kr", 3)
        val run = QuizRun(GameMode.FLAG_TO_CAPITAL, 2, listOf(q))
        captureScroll(Screens.quiz(context, run, {}, {}), "07-quiz-capital.png")
        run.choose(q.answerIndex)
        captureScroll(Screens.quiz(context, run, {}, {}), "08-quiz-capital-answer.png")
    }

    @Test
    fun captureResult() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, 3, Random(21))
        val run = QuizRun(GameMode.FLAG_TO_CAPITAL, 3, quiz)
        for (i in 0 until 10) {
            val q = run.question
            if (i == 1 || i == 6) run.choose((q.answerIndex + 1) % 4) else run.choose(q.answerIndex)
            if (i < 9) run.advance()
        }
        captureScroll(Screens.result(context, run, {}, {}, {}), "09-result.png")
    }

    // ------------------------------------------------------------ v0.2.0

    @Test
    fun captureFavorites() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val list = listOf("fr", "jp", "tr", "br").map { CountryBank.byCode.getValue(it) }
        captureScroll(StudyScreens.favorites(context, list, {}, {}) {}, "10-favorites.png")
        captureScroll(StudyScreens.favorites(context, emptyList(), {}, {}) {}, "10b-favorites-empty.png")
    }

    @Test
    fun captureCollectionSetup() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        captureScroll(
            StudyScreens.collectionSetup(
                context, QuizCollection.FAVORITES, 6, CollectionOrder.RANDOM, {}, {}, {}
            ),
            "11-collection-setup.png"
        )
    }

    @Test
    fun captureWrongNotes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val list = listOf("tr", "kr", "br").map { CountryBank.byCode.getValue(it) }
        captureScroll(StudyScreens.wrongNotes(context, list, {}) {}, "12-wrong-notes.png")
    }

    @Test
    fun captureCodex() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        // 튀르키예 쪽을 넘겨서 메모까지 한 화면에 담는다.
        val trIndex = CountryBank.countries.indexOfFirst { it.code == "tr" }
        captureScroll(
            CodexScreens.codex(
                context, CountryBank.countries, filter = 0, grid = false, page = trIndex,
                onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {}
            ),
            "13-codex-pager.png"
        )
        captureScroll(
            CodexScreens.codex(
                context, CountryBank.level(1), filter = 1, grid = true, page = 0,
                onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {}
            ),
            "14-codex-grid.png"
        )
        captureScroll(
            CodexScreens.detail(context, CountryBank.byCode.getValue("tr")) {},
            "15-codex-detail.png"
        )
    }

    @Test
    fun captureQuizWithComboMilestone() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val q = question(GameMode.FLAG_TO_COUNTRY, "fr", 4)
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))
        run.choose(q.answerIndex)
        captureScroll(
            Screens.quiz(context, run, {}, {}, combo = 15, favorite = true),
            "16-quiz-combo-15.png"
        )
    }
}
