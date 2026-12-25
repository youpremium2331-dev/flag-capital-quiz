package com.moongyeong.flagcapitalquiz

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.Screens
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class AppUiTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Flags.resetCacheForTest()
        Flags.emojiOverride = true
    }

    @After
    fun tearDown() {
        Flags.emojiOverride = null
        Flags.resetCacheForTest()
    }

    private fun allViews(root: View): List<View> = buildList {
        add(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) addAll(allViews(root.getChildAt(i)))
        }
    }

    private fun texts(root: View): List<String> =
        allViews(root).filterIsInstance<TextView>().map { it.text.toString() }

    private fun findByDesc(root: View, desc: String): View? =
        allViews(root).firstOrNull { it.contentDescription?.toString() == desc }

    private fun findByText(root: View, value: String): TextView? =
        allViews(root).filterIsInstance<TextView>().firstOrNull { it.text.toString() == value }

    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idle()

    /** 글자를 찾아 가장 가까운 누를 수 있는 조상(카드)을 누른다. */
    private fun clickText(root: View, value: String) {
        var v: View? = findByText(root, value)
        assertNotNull("no text: $value", v)
        while (v != null && !v.isClickable) v = v.parent as? View
        assertNotNull("no clickable ancestor for: $value", v)
        v!!.performClick()
        idle()
    }

    @Test
    fun all197FlagsHaveBundledPngFallback() {
        assertEquals(197, CountryBank.countries.size)
        CountryBank.countries.forEach { c ->
            val id = context.resources.getIdentifier("flag_${c.code}", "drawable", context.packageName)
            assertTrue("missing flag_${c.code}.png", id != 0)
            val d = context.getDrawable(id)
            assertNotNull("drawable null for ${c.code}", d)
            assertTrue("drawable size for ${c.code}", d!!.intrinsicWidth > 0)
        }
    }

    @Test
    fun flagViewUsesEmojiWhenSupportedAndPngOtherwise() {
        Flags.emojiOverride = true
        val emojiView = Flags.view(context, "fr", 40f)
        assertTrue(emojiView is TextView)
        assertEquals("🇫🇷", (emojiView as TextView).text.toString())

        Flags.emojiOverride = false
        val pngView = Flags.view(context, "fr", 40f)
        assertTrue(pngView is ImageView)
        assertNotNull((pngView as ImageView).drawable)

        // 코소보(xk)는 ISO 정식 코드가 없어 글꼴에 플래그가 없을 수 있으니 늘 번들 PNG 를 쓴다.
        Flags.emojiOverride = true
        assertTrue(Flags.view(context, "fr", 40f) is TextView)
        assertTrue(Flags.view(context, "xk", 40f) is ImageView)
        assertNotNull((Flags.view(context, "xk", 40f) as ImageView).drawable)
    }

    @Test
    fun homeListsThreeModes() {
        val v = Screens.home(context) {}
        val t = texts(v)
        assertTrue(t.contains("국기 맞추기"))
        assertTrue(t.contains("나라 이름 맞추기"))
        assertTrue(t.contains("수도 맞추기"))
        assertTrue(t.contains("국기·수도 퀴즈"))
    }

    @Test
    fun levelListsSixLevelsWithCountryCounts() {
        val v = Screens.level(context, GameMode.FLAG_TO_COUNTRY, {}, {})
        val t = texts(v)
        for (lv in 1..6) assertTrue(t.contains("${lv}단계"))
        assertEquals(5, t.count { it == "30개국" })
        assertEquals(1, t.count { it == "47개국" })
    }

    @Test
    fun flagToCountryQuestionShowsOnlyTheFlagAndCountryNamesAsOptions() {
        val target = CountryBank.byCode.getValue("fr")
        val pool = CountryBank.level(1)
        val q = QuizEngine.buildQuestion(GameMode.FLAG_TO_COUNTRY, target, pool, Random(1))
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))
        val v = Screens.quiz(context, run, {}, {})

        val t = texts(v)
        assertTrue(t.contains("이 국기는 어느 나라일까요?"))
        assertTrue(t.contains("1 / 1"))
        // 보기 4개는 나라 이름, 정답이 정확히 하나.
        assertTrue(t.contains(target.ko))
        for (i in 1..4) assertNotNull(findByDesc(v, "보기 $i"))
        // 질문 화면에는 영어 이름이 미리 나오지 않는다.
        assertTrue(t.none { it == "France" })

        // 정답을 고르면 한국어·영어 정답이 함께 보인다.
        val option = findByDesc(v, "보기 ${q.answerIndex + 1}")!!
        option.performClick()
        run.choose(q.answerIndex)
        val after = Screens.quiz(context, run, {}, {})
        val at = texts(after)
        assertTrue(at.contains("정답이에요! 🎉"))
        assertTrue(at.contains("프랑스"))
        assertTrue(at.contains("France"))
        assertTrue(at.any { it.contains("파리") && it.contains("Paris") })
    }

    @Test
    fun countryToFlagQuestionShowsNameAndFourFlagOptions() {
        val target = CountryBank.byCode.getValue("jp")
        val q = QuizEngine.buildQuestion(GameMode.COUNTRY_TO_FLAG, target, CountryBank.level(1), Random(2))
        val run = QuizRun(GameMode.COUNTRY_TO_FLAG, 1, listOf(q))
        val v = Screens.quiz(context, run, {}, {})
        val t = texts(v)
        assertTrue(t.contains("이 나라는 어느 국기일까요?"))
        assertTrue(t.contains("일본"))
        assertTrue(t.none { it == "Japan" })
        for (i in 1..4) assertNotNull(findByDesc(v, "보기 $i"))
        // 네 보기 모두 국기 이모지
        val opts = allViews(v).filter { it.contentDescription?.toString()?.startsWith("보기 ") == true }
        assertEquals(4, opts.size)
        val flags = allViews(v).filterIsInstance<TextView>().map { it.text.toString() }
            .filter { it.length == 4 && it.codePointAt(0) in 0x1F1E6..0x1F1FF }
        assertEquals(4, flags.toSet().size.coerceAtMost(4))
        assertTrue(flags.contains("🇯🇵"))

        // 오답을 고르면 정답 국기와 정답 나라를 보여 준다.
        val wrong = (q.answerIndex + 1) % 4
        run.choose(wrong)
        val after = Screens.quiz(context, run, {}, {})
        val at = texts(after)
        assertTrue(at.contains("아쉬워요! 정답은…"))
        assertTrue(at.contains("일본"))
        assertTrue(at.contains("Japan"))
    }

    @Test
    fun capitalQuestionShowsFlagAndCountryThenAnswersInBothLanguages() {
        val target = CountryBank.byCode.getValue("kr")
        val q = QuizEngine.buildQuestion(GameMode.FLAG_TO_CAPITAL, target, CountryBank.level(2), Random(3))
        val run = QuizRun(GameMode.FLAG_TO_CAPITAL, 2, listOf(q))
        val v = Screens.quiz(context, run, {}, {})
        val t = texts(v)
        assertTrue(t.contains("이 나라의 수도는 어디일까요?"))
        assertTrue(t.contains("한국"))
        assertTrue(t.contains("🇰🇷"))
        assertTrue(t.contains("서울"))
        assertTrue(t.none { it == "South Korea" })

        run.choose(q.answerIndex)
        val after = Screens.quiz(context, run, {}, {})
        val at = texts(after)
        assertTrue(at.contains("정답이에요! 🎉"))
        assertTrue(at.contains("South Korea"))
        assertTrue(at.any { it.contains("서울") && it.contains("Seoul") })
    }

    @Test
    fun resultScreenShowsScoreAndWrongReview() {
        val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, 1, Random(5))
        val run = QuizRun(GameMode.FLAG_TO_CAPITAL, 1, quiz)
        val wrongOnes = mutableListOf<Int>()
        for (i in 0 until 10) {
            val q = run.question
            if (i % 4 == 0) {
                wrongOnes.add(i)
                run.choose((q.answerIndex + 1) % 4)
            } else {
                run.choose(q.answerIndex)
            }
            if (i < 9) run.advance()
        }
        val v = Screens.result(context, run, {}, {}, {})
        val t = texts(v)
        assertTrue(t.contains("7 / 10"))
        assertEquals("좋아요! 조금만 더", t.firstOrNull { it.startsWith("좋아요") || it.startsWith("훌륭") || it.startsWith("완벽") || it.startsWith("다시") })
        assertTrue(t.any { it.startsWith("틀린 문제 다시 보기") && it.contains("3개") })
        assertEquals(3, t.count { it.startsWith("정답  ") })
        assertEquals(3, t.count { it.startsWith("내 답  ") })
        assertTrue(t.contains("같은 단계 다시 하기"))
        assertTrue(t.contains("난이도 바꾸기"))
        assertTrue(t.contains("처음으로"))
    }

    @Test
    fun perfectResultHasNoWrongReview() {
        val quiz = QuizEngine.buildQuiz(GameMode.COUNTRY_TO_FLAG, 3, Random(8))
        val run = QuizRun(GameMode.COUNTRY_TO_FLAG, 3, quiz)
        for (i in 0 until 10) {
            run.choose(run.question.answerIndex)
            if (i < 9) run.advance()
        }
        val t = texts(Screens.result(context, run, {}, {}, {}))
        assertTrue(t.contains("10 / 10"))
        assertTrue(t.contains("완벽해요! 다 맞혔어요"))
        assertTrue(t.any { it.contains("틀린 문제가 없어요") })
    }

    @Test
    fun mainActivityPlaysThroughTenQuestionsAndRestarts() {
        Flags.emojiOverride = false
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()

        // 홈 → 국기 맞추기
        clickText(activity.window.decorView, "국기 맞추기")
        // 난이도 선택 → 1단계
        clickText(activity.window.decorView, "1단계")

        for (n in 1..10) {
            val root = activity.window.decorView
            val t = texts(root)
            assertTrue("question ${n} header", t.contains("$n / 10"))
            val option = findByDesc(root, "보기 1")!!
            option.performClick()
            idle()
            val after = texts(activity.window.decorView)
            assertTrue(
                "feedback ${n}",
                after.any { it == "정답이에요! 🎉" || it == "아쉬워요! 정답은…" }
            )
            val nextLabel = if (n == 10) "결과 보기" else "다음 문제 →"
            clickText(activity.window.decorView, nextLabel)
        }

        val resultTexts = texts(activity.window.decorView)
        assertTrue(resultTexts.any { it.matches(Regex("\\d+ / 10")) })
        assertTrue(resultTexts.contains("같은 단계 다시 하기"))

        // 같은 단계 다시 하기 → 새 판 1 / 10
        clickText(activity.window.decorView, "같은 단계 다시 하기")
        assertTrue(texts(activity.window.decorView).contains("1 / 10"))

        // 뒤로 → 난이도 → 뒤로 → 홈
        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        assertTrue(texts(activity.window.decorView).contains("난이도를 고르세요"))
        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        assertTrue(texts(activity.window.decorView).contains("국기·수도 퀴즈"))
    }

    @Test
    fun mainActivityModesAllReachable() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        listOf("나라 이름 맞추기", "수도 맞추기").forEach { modeTitle ->
            clickText(activity.window.decorView, modeTitle)
            assertTrue(texts(activity.window.decorView).contains("난이도를 고르세요"))
            clickText(activity.window.decorView, "6단계")
            val t = texts(activity.window.decorView)
            assertTrue(t.contains("1 / 10"))
            assertTrue(t.any { it.contains(modeTitle) && it.contains("6단계") })
            activity.onBackPressedDispatcher.onBackPressed()
            idle()
            activity.onBackPressedDispatcher.onBackPressed()
            idle()
        }
    }

    @Test
    fun quizScreenIsScrollableForSmallScreens() {
        val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_COUNTRY, 1, Random(1))
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, quiz)
        val v = Screens.quiz(context, run, {}, {})
        assertTrue(v is ScrollView)
    }
}
