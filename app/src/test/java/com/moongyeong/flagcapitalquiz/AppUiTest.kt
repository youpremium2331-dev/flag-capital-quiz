package com.moongyeong.flagcapitalquiz

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.ProgressStore
import com.moongyeong.flagcapitalquiz.data.StudyState
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizCollection
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.CodexScreens
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.Screens
import com.moongyeong.flagcapitalquiz.ui.Sfx
import com.moongyeong.flagcapitalquiz.ui.StudyScreens
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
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
        context.getSharedPreferences(ProgressStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        Sfx.resetForTest()
        ShadowAlertDialog.reset()
    }

    @After
    fun tearDown() {
        Flags.emojiOverride = null
        Flags.resetCacheForTest()
        Sfx.resetForTest()
        ShadowAlertDialog.reset()
    }

    private fun store() = ProgressStore(context)

    private fun seed(state: StudyState) {
        store().state = state
    }

    private fun findById(root: View, id: Int): View? = allViews(root).firstOrNull { it.id == id }

    private fun clickByDesc(root: View, desc: String) {
        val v = findByDesc(root, desc)
        assertNotNull("no view with desc: $desc", v)
        v!!.performClick()
        idle()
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

    // ------------------------------------------------------------ v0.2.0

    @Test
    fun homeShowsFavoritesWrongNotesAndCodexEntries() {
        var fav = 0
        var wrong = 0
        var codex = 0
        val v = Screens.home(
            context,
            favoriteCount = 2,
            wrongCount = 3,
            onFavorites = { fav++ },
            onWrongNotes = { wrong++ },
            onCodex = { codex++ }
        ) {}
        val t = texts(v)
        assertTrue(t.contains("즐겨찾기 모음"))
        assertTrue(t.contains("저장한 나라 2개국"))
        assertTrue(t.contains("오답 노트"))
        assertTrue(t.contains("틀린 나라 3개국"))
        assertTrue(t.contains("도감"))
        clickText(v, "즐겨찾기 모음")
        clickText(v, "오답 노트")
        clickText(v, "도감")
        assertEquals(1, fav)
        assertEquals(1, wrong)
        assertEquals(1, codex)
    }

    @Test
    fun quizScreenShowsComboStarAndMilestoneMessages() {
        val fr = CountryBank.byCode.getValue("fr")
        val q = QuizEngine.buildQuestion(GameMode.FLAG_TO_COUNTRY, fr, CountryBank.level(1), Random(1))

        val before = Screens.quiz(context, QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q)), {}, {}, combo = 5)
        val bt = texts(before)
        assertTrue(bt.contains("🔥 5연속 정답!"))
        assertTrue(bt.contains("☆"))
        assertNotNull(findByDesc(before, "즐겨찾기"))

        var starTaps = 0
        val favorite = Screens.quiz(context, QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q)), {}, {}, combo = 5, favorite = true) {
            starTaps++
        }
        val favTexts = texts(favorite)
        assertTrue(favTexts.contains("★"))
        assertFalse(favTexts.contains("☆"))
        findByDesc(favorite, "즐겨찾기")!!.performClick()
        assertEquals(1, starTaps)

        // 15 · 30 · 50연속 정확한 멘트
        listOf(15 to "대단해요!", 30 to "훌륭해요!", 50 to "천재신가요?").forEach { (combo, msg) ->
            val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))
            run.choose(q.answerIndex)
            val t = texts(Screens.quiz(context, run, {}, {}, combo = combo))
            assertTrue("top combo $combo", t.contains("🔥 ${combo}연속 정답!"))
            assertTrue("milestone $combo", t.any { it.contains(msg) && it.contains("${combo}연속 정답!") })
        }
        // 16연속에는 마일스톤 멘트가 없다.
        val run16 = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))
        run16.choose(q.answerIndex)
        val t16 = texts(Screens.quiz(context, run16, {}, {}, combo = 16))
        assertTrue(t16.contains("🔥 16연속 정답!"))
        assertTrue(t16.none { it.contains("대단해요!") || it.contains("훌륭해요!") || it.contains("천재신가요?") })
    }

    @Test
    fun favoritesScreenShowsSavedCountriesAndQuizEntry() {
        val list = listOf("fr", "jp", "tr").map { CountryBank.byCode.getValue(it) }
        var quizzes = 0
        val v = StudyScreens.favorites(context, list, { quizzes++ }, {}) {}
        val t = texts(v)
        assertTrue(t.contains("⭐ 즐겨찾기 모음"))
        assertTrue(t.contains("저장한 나라 3개국"))
        assertTrue(t.contains("⭐ 즐겨찾기만으로 퀴즈 풀기"))
        assertTrue(t.contains("프랑스"))
        assertTrue(t.contains("France"))
        assertTrue(t.any { it.contains("파리") && it.contains("Paris") })
        assertTrue(t.contains("튀르키예"))
        assertTrue(t.contains("Türkiye"))
        assertTrue(t.contains("옛 명칭: 터키"))
        assertNotNull(findByDesc(v, "즐겨찾기 해제"))
        clickText(v, "⭐ 즐겨찾기만으로 퀴즈 풀기")
        assertEquals(1, quizzes)

        val empty = StudyScreens.favorites(context, emptyList(), {}, {}) {}
        val et = texts(empty)
        assertTrue(et.contains("아직 즐겨찾기한 나라가 없어요."))
        assertTrue(et.contains("저장한 나라 0개국"))
        assertFalse(et.contains("⭐ 즐겨찾기만으로 퀴즈 풀기"))
    }

    @Test
    fun wrongNotesScreenShowsCountriesAndQuizEntry() {
        val list = listOf("kr", "br").map { CountryBank.byCode.getValue(it) }
        var quizzes = 0
        val v = StudyScreens.wrongNotes(context, list, { quizzes++ }) {}
        val t = texts(v)
        assertTrue(t.contains("📝 오답 노트"))
        assertTrue(t.contains("틀린 나라 2개국"))
        assertTrue(t.contains("📝 오답 노트만으로 퀴즈 풀기"))
        assertTrue(t.contains("한국"))
        assertTrue(t.any { it.contains("서울") && it.contains("Seoul") })
        assertTrue(t.contains("브라질"))
        clickText(v, "📝 오답 노트만으로 퀴즈 풀기")
        assertEquals(1, quizzes)

        val empty = StudyScreens.wrongNotes(context, emptyList(), {}) {}
        assertTrue(texts(empty).contains("아직 오답 노트가 비어 있어요."))
        assertTrue(texts(empty).contains("틀린 나라 0개국"))
    }

    @Test
    fun collectionSetupOffersOrderAndModes() {
        var pickedOrder: CollectionOrder? = null
        var pickedMode: GameMode? = null
        val v = StudyScreens.collectionSetup(
            context = context,
            collection = QuizCollection.FAVORITES,
            count = 6,
            order = CollectionOrder.RANDOM,
            onOrder = { pickedOrder = it },
            onMode = { pickedMode = it },
            onBack = {}
        )
        val t = texts(v)
        assertTrue(t.contains("⭐ 즐겨찾기 퀴즈"))
        assertTrue(t.contains("모아 둔 6개국에서 최대 10문제를 냅니다."))
        assertTrue(t.contains("출제 순서"))
        assertTrue(t.contains("🔀 랜덤"))
        assertTrue(t.contains("🔢 순서대로"))
        assertTrue(t.contains("매번 무작위로 섞어서 출제해요."))
        assertTrue(t.contains("국기 맞추기"))
        assertTrue(t.contains("나라 이름 맞추기"))
        assertTrue(t.contains("수도 맞추기"))

        clickByDesc(v, "출제 순서: 순서대로")
        assertEquals(CollectionOrder.SEQUENTIAL, pickedOrder)
        clickText(v, "수도 맞추기")
        assertEquals(GameMode.FLAG_TO_CAPITAL, pickedMode)

        val sequential = StudyScreens.collectionSetup(
            context, QuizCollection.WRONG_NOTES, 2, CollectionOrder.SEQUENTIAL, {}, {}, {}
        )
        val st = texts(sequential)
        assertTrue(st.contains("📝 오답 노트 퀴즈"))
        assertTrue(st.contains("모아 둔 2개국에서 최대 10문제를 냅니다."))
        assertTrue(st.contains("모아 둔 순서 그대로 출제해요."))
    }

    @Test
    fun codexPagerShowsAllInfoAtOnceWithNoFlip() {
        var filterPicked = -1
        val v = CodexScreens.codex(
            context, CountryBank.countries, filter = 0, grid = false, page = 0,
            onFilter = { filterPicked = it }, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {}
        )
        val t = texts(v)
        assertTrue(t.contains("📖 도감"))
        assertTrue(t.contains("전체 197개국"))
        assertTrue(t.contains("1 / 197"))
        assertTrue(t.contains("아르헨티나"))
        assertTrue(t.contains("Argentina"))
        assertTrue(t.contains("수도  부에노스아이레스"))
        assertTrue(t.contains("Buenos Aires"))
        assertTrue(t.contains("1단계 · 아주 쉬움"))
        assertTrue("뒤집기 없음", t.none { it.contains("뒤집") })
        for (lv in 0..6) {
            val label = if (lv == 0) "전체" else "${lv}단계"
            assertNotNull("filter $label", findByDesc(v, "난이도: $label"))
        }
        assertNotNull(findByDesc(v, "보기 방식: 한 장씩"))
        assertNotNull(findByDesc(v, "보기 방식: 격자"))
        clickByDesc(v, "난이도: 3단계")
        assertEquals(3, filterPicked)

        // 튀르키예 항목은 한/영 이름·수도·옛 명칭 메모가 한 번에 보인다.
        val trIndex = CountryBank.countries.indexOfFirst { it.code == "tr" }
        val tv = CodexScreens.codex(
            context, CountryBank.countries, filter = 0, grid = false, page = trIndex,
            onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {}
        )
        val tt = texts(tv)
        assertTrue(tt.contains("${trIndex + 1} / 197"))
        assertTrue(tt.contains("튀르키예"))
        assertTrue(tt.contains("Türkiye"))
        assertTrue(tt.contains("수도  앙카라"))
        assertTrue(tt.contains("Ankara"))
        assertTrue(tt.contains("📌 옛 명칭: 터키"))

        // 이전/다음 버튼 콜백
        var paged = -1
        val pv = CodexScreens.codex(
            context, CountryBank.countries, 0, grid = false, page = 5,
            onFilter = {}, onToggleView = {}, onPage = { paged = it }, onOpen = {}, onBack = {}
        )
        clickText(pv, "다음 →")
        assertEquals(6, paged)
        clickText(pv, "← 이전")
        assertEquals(4, paged)

        val last = CodexScreens.codex(
            context, CountryBank.countries, 0, grid = false, page = 196,
            onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {}
        )
        assertTrue(texts(last).contains("197 / 197"))
    }

    @Test
    fun codexGridShowsOnlyFlagsAndOpensDetail() {
        var opened: com.moongyeong.flagcapitalquiz.data.Country? = null
        val level1 = CountryBank.level(1)
        val v = CodexScreens.codex(
            context, level1, filter = 1, grid = true, page = 0,
            onFilter = {}, onToggleView = {}, onPage = {}, onOpen = { opened = it }, onBack = {}
        )
        val t = texts(v)
        assertTrue(t.contains("1단계 · 아주 쉬움 · 30개국"))
        assertTrue("grid shows flags only", t.none { it == "일본" || it == "France" })
        val cells = allViews(v).filter { it.contentDescription?.toString()?.startsWith("국기 ") == true }
        assertEquals(30, cells.size)
        clickByDesc(v, "국기 일본")
        assertEquals("jp", opened?.code)
        // 플래그는 이모지(테스트에서는 강제) 하나만 있다.
        val flagTexts = allViews(v).filterIsInstance<TextView>().map { it.text.toString() }
            .filter { it.length == 4 && it.codePointAt(0) in 0x1F1E6..0x1F1FF }
        assertEquals(30, flagTexts.size)

        val detail = CodexScreens.detail(context, CountryBank.byCode.getValue("jp")) {}
        val dt = texts(detail)
        assertTrue(dt.contains("일본"))
        assertTrue(dt.contains("Japan"))
        assertTrue(dt.contains("수도  도쿄"))
        assertTrue(dt.contains("Tokyo"))
        assertTrue(dt.contains("1단계 · 아주 쉬움"))

        val trDetail = CodexScreens.detail(context, CountryBank.byCode.getValue("tr")) {}
        val trt = texts(trDetail)
        assertTrue(trt.contains("튀르키예"))
        assertTrue(trt.contains("Türkiye"))
        assertTrue(trt.contains("수도  앙카라"))
        assertTrue(trt.contains("Ankara"))
        assertTrue(trt.contains("📌 메모"))
        assertTrue(trt.contains("옛 명칭: 터키"))
    }

    @Test
    fun activityStarDialogAddsAndRemovesFavorite() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val decor = activity.window.decorView
        clickText(decor, "국기 맞추기")
        clickText(decor, "1단계")

        assertEquals("☆", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())
        clickByDesc(decor, "즐겨찾기")
        val addDialog = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(addDialog)
        assertEquals("즐겨찾기 하시겠습니까?", Shadows.shadowOf(addDialog).title.toString())
        addDialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(1, store().favorites.size)
        assertEquals("★", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())

        clickByDesc(decor, "즐겨찾기")
        val removeDialog = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(removeDialog)
        assertEquals("즐겨찾기에서 제거할까요?", Shadows.shadowOf(removeDialog).title.toString())
        removeDialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        assertTrue(store().favorites.isEmpty())
        assertEquals("☆", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())
    }

    @Test
    fun activityFavoritesQuizFollowsSavedOrder() {
        seed(StudyState(favorites = listOf("fr", "jp", "tr", "us")))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val decor = activity.window.decorView
        assertTrue(texts(decor).contains("저장한 나라 4개국"))

        clickText(decor, "즐겨찾기 모음")
        assertTrue(texts(decor).contains("저장한 나라 4개국"))
        clickText(decor, "⭐ 즐겨찾기만으로 퀴즈 풀기")
        assertTrue(texts(decor).contains("출제 순서"))
        clickByDesc(decor, "출제 순서: 순서대로")
        assertTrue(texts(decor).contains("모아 둔 순서 그대로 출제해요."))
        clickText(decor, "국기 맞추기")

        var t = texts(decor)
        assertTrue(t.any { it.contains("국기 맞추기") && it.contains("즐겨찾기") })
        assertTrue(t.contains("1 / 4"))
        assertTrue(t.contains("🇫🇷"))
        // 보기는 즐겨찾기한 4개국 이름만
        assertTrue(t.contains("프랑스") && t.contains("일본") && t.contains("튀르키예") && t.contains("미국"))

        clickText(decor, "프랑스")
        t = texts(decor)
        assertTrue(t.contains("정답이에요! 🎉"))
        assertTrue(t.contains("🔥 1연속 정답!"))
        assertEquals(1, store().combo)
        clickText(decor, "다음 문제 →")
        t = texts(decor)
        assertTrue(t.contains("2 / 4"))
        assertTrue(t.contains("🇯🇵"))
    }

    @Test
    fun activityWrongNoteQuizRemovesCountryWhenAnsweredCorrectly() {
        seed(StudyState(wrongNotes = listOf("fr")))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val decor = activity.window.decorView
        assertTrue(texts(decor).contains("틀린 나라 1개국"))

        clickText(decor, "오답 노트")
        assertTrue(texts(decor).contains("📝 오답 노트만으로 퀴즈 풀기"))
        clickText(decor, "📝 오답 노트만으로 퀴즈 풀기")
        assertTrue(texts(decor).contains("📝 오답 노트 퀴즈"))
        clickText(decor, "수도 맞추기")

        var t = texts(decor)
        assertTrue(t.any { it.contains("수도 맞추기") && it.contains("오답 노트") })
        assertTrue(t.contains("1 / 1"))
        clickText(decor, "파리")
        t = texts(decor)
        assertTrue(t.contains("정답이에요! 🎉"))
        assertTrue("removed from wrong notes", store().wrongNotes.isEmpty())
        assertEquals(1, store().combo)

        // 결과 화면 → 처음으로 → 오답 노트는 비어 있다.
        clickText(decor, "결과 보기")
        assertTrue(texts(decor).contains("같은 범위 다시 풀기"))
        clickText(decor, "처음으로")
        assertTrue(texts(decor).contains("틀린 나라가 여기에 쌓여요"))
    }

    @Test
    fun activityComboPersistsAcrossRestartAndResetsOnlyOnWrong() {
        seed(StudyState(combo = 7))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val decor = activity.window.decorView
        clickText(decor, "국기 맞추기")
        clickText(decor, "1단계")
        assertTrue(texts(decor).contains("🔥 7연속 정답!"))

        clickByDesc(decor, "보기 1")
        val answered = texts(decor)
        val st = store().state
        if (answered.contains("정답이에요! 🎉")) {
            assertEquals(8, st.combo)
            assertTrue(st.wrongNotes.isEmpty())
            assertTrue(answered.contains("🔥 8연속 정답!"))
        } else {
            assertEquals(0, st.combo)
            assertEquals(1, st.wrongNotes.size)
            assertTrue(answered.contains("🔥 0연속 정답"))
        }

        // 앱을 껐다 켜도(새 Activity) 콤보가 이어진다.
        val restarted = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val decor2 = restarted.window.decorView
        clickText(decor2, "국기 맞추기")
        clickText(decor2, "1단계")
        val expected = if (store().combo > 0) "🔥 ${store().combo}연속 정답!" else "🔥 0연속 정답"
        assertTrue(texts(decor2).contains(expected))
    }

    @Test
    fun activityCodexBrowsesFiltersViewsAndDetail() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        idle()
        val decor = activity.window.decorView
        clickText(decor, "도감")
        var t = texts(decor)
        assertTrue(t.contains("📖 도감"))
        assertTrue(t.contains("전체 197개국"))
        assertTrue(t.contains("1 / 197"))
        assertTrue(t.contains("아르헨티나"))

        clickText(decor, "다음 →")
        t = texts(decor)
        assertTrue(t.contains("2 / 197"))
        assertTrue(t.contains("오스트리아"))
        clickText(decor, "← 이전")
        assertTrue(texts(decor).contains("1 / 197"))

        clickByDesc(decor, "난이도: 3단계")
        t = texts(decor)
        assertTrue(t.contains("3단계 · 보통 · 30개국"))
        assertTrue(t.contains("1 / 30"))
        assertTrue(t.contains("알바니아"))

        clickByDesc(decor, "보기 방식: 격자")
        t = texts(decor)
        assertTrue("grid has no names", t.none { it == "알바니아" })
        assertNotNull(findByDesc(decor, "국기 알바니아"))

        clickByDesc(decor, "국기 알바니아")
        t = texts(decor)
        assertTrue(t.contains("알바니아"))
        assertTrue(t.contains("Albania"))
        assertTrue(t.contains("수도  티라나"))
        assertTrue(t.contains("Tirana"))

        // 뒤로 → 보던 필터·격자 그대로
        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        assertTrue(texts(decor).contains("3단계 · 보통 · 30개국"))
        assertNotNull(findByDesc(decor, "국기 알바니아"))

        clickByDesc(decor, "보기 방식: 한 장씩")
        assertTrue(texts(decor).contains("1 / 30"))
        assertTrue(texts(decor).contains("알바니아"))
    }
}
