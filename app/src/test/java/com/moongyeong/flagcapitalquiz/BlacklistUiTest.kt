package com.moongyeong.flagcapitalquiz

import android.app.AlertDialog
import android.content.Context
import android.content.DialogInterface
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.data.ProgressStore
import com.moongyeong.flagcapitalquiz.data.StudyState
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.BlacklistStarView
import com.moongyeong.flagcapitalquiz.ui.BlacklistText
import com.moongyeong.flagcapitalquiz.ui.CodexScreens
import com.moongyeong.flagcapitalquiz.ui.Flags
import com.moongyeong.flagcapitalquiz.ui.Screens
import com.moongyeong.flagcapitalquiz.ui.Sfx
import com.moongyeong.flagcapitalquiz.ui.StudyScreens
import com.moongyeong.flagcapitalquiz.ui.Ui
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

/** v0.5.0 '정복한 문제'(블랙리스트): 저장·별 버튼·목록·출제 제외 UI 흐름 검사. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class BlacklistUiTest {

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
    private fun seed(state: StudyState) { store().state = state }
    private fun idle() = Shadows.shadowOf(Looper.getMainLooper()).idle()
    private fun levelCodes(level: Int) = CountryBank.level(level).map { it.code }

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

    // ------------------------------------------------------------ 저장·배타성

    @Test
    fun progressStorePersistsBlacklistAndKeepsItExclusiveWithFavorites() {
        val s1 = store()
        s1.toggleBlacklist("fr")
        assertTrue(s1.isBlacklisted("fr"))
        val prefs = context.getSharedPreferences(ProgressStore.PREFS_NAME, Context.MODE_PRIVATE)
        assertEquals("fr", prefs.getString("blacklist", ""))

        // 앱을 껐다 켠 것처럼 새 인스턴스로 읽어도 유지된다.
        val s2 = store()
        assertEquals(listOf("fr"), s2.blacklist)
        assertTrue(s2.isBlacklisted("fr"))
        assertEquals(listOf("fr"), s2.blacklistedCountries().map { it.code })

        // 정복한 문제 → 즐겨찾기로 넣으면 정복한 문제에서 빠진다.
        s2.addFavorite("fr")
        assertTrue(s2.blacklist.isEmpty())
        assertTrue(s2.isFavorite("fr"))
        assertFalse(store().isBlacklisted("fr"))
        assertEquals(listOf("fr"), store().favorites)

        // 즐겨찾기 → 정복한 문제로 넣으면 즐겨찾기에서 빠진다.
        val s3 = store()
        s3.addBlacklist("fr")
        assertTrue(s3.isFavorite("fr") == false)
        assertEquals(listOf("fr"), s3.blacklist)
        assertTrue(store().favorites.isEmpty())

        // 없는 나라 코드는 무시된다.
        s3.toggleBlacklist("zz")
        assertEquals(listOf("fr"), store().blacklist)

        // 손상된 저장값(양쪽에 같은 코드)이라도 정복한 문제를 우선해 즐겨찾기에서 뺀다.
        store().state = StudyState(favorites = listOf("fr", "jp"), blacklist = listOf("fr"))
        assertEquals(listOf("jp"), store().favorites)
        assertEquals(listOf("fr"), store().blacklist)
    }

    // ------------------------------------------------------------ 문제 화면 별 버튼

    @Test
    fun quizScreenShowsFavoriteAndBlacklistStarsWithDistinctStates() {
        val fr = CountryBank.byCode.getValue("fr")
        val q = QuizEngine.buildQuestion(GameMode.FLAG_TO_COUNTRY, fr, CountryBank.level(1), Random(1))
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, listOf(q))

        var favoriteTaps = 0
        var blackTaps = 0
        val plain = Screens.quiz(
            context, run, {}, {},
            favorite = false, onFavorite = { favoriteTaps++ },
            blacklisted = false, onBlacklist = { blackTaps++ }
        )
        // v0.5.1: 왼쪽 = 정복한 문제 별, 오른쪽 = 즐겨찾기 별(위치 맞바꿈).
        val favStar = findByDesc(plain, "즐겨찾기") as TextView
        val blackStar = findByDesc(plain, BlacklistText.STAR_DESC_MARK) as BlacklistStarView
        val header = blackStar.parent as ViewGroup
        assertTrue("blacklist star must be left of favorite star", header.indexOfChild(blackStar) < header.indexOfChild(favStar))
        // 오른쪽 즐겨찾기 별: 지금 그대로 검은 바탕 흰 테두리 ☆ (회색 글자)
        assertEquals("☆", favStar.text.toString())
        assertEquals(Ui.MUTED, favStar.currentTextColor)
        // 왼쪽 정복한 문제 별: 미표시 = 꽉 찬 회색 별(테두리 없음)
        assertFalse(blackStar.marked)
        assertFalse(blackStar.isSelected)
        assertTrue(blackStar.isClickable)
        blackStar.performClick()
        assertEquals(1, blackTaps)
        assertEquals(0, favoriteTaps)
        favStar.performClick()
        assertEquals(1, favoriteTaps)

        // 즐겨찾기 표시 = 노란 별, 정복한 문제 별은 회색 그대로
        val favorite = Screens.quiz(context, run, {}, {}, favorite = true, blacklisted = false)
        val yellow = findByDesc(favorite, "즐겨찾기") as TextView
        assertEquals("★", yellow.text.toString())
        assertEquals(Ui.ACCENT, yellow.currentTextColor)
        val grayBlack = findByDesc(favorite, BlacklistText.STAR_DESC_MARK) as BlacklistStarView
        assertFalse(grayBlack.marked)

        // 정복한 문제 표시 = 꽉 찬 네이비 별, 즐겨찾기는 오른쪽 ☆ 그대로
        val marked = Screens.quiz(context, run, {}, {}, favorite = false, blacklisted = true)
        val blackMarked = findByDesc(marked, BlacklistText.STAR_DESC_UNMARK) as BlacklistStarView
        assertTrue(blackMarked.marked)
        assertTrue(blackMarked.isSelected)
        assertEquals("☆", (findByDesc(marked, "즐겨찾기") as TextView).text.toString())
        assertNull(findByDesc(marked, BlacklistText.STAR_DESC_MARK))
    }

    @Test
    fun activityBlacklistStarTogglesStoreAndIsExclusiveWithFavorite() {
        val activity = launch()
        val decor = activity.window.decorView
        clickText(decor, "국기 맞추기")
        clickText(decor, "1단계")

        // 처음에는 꽉 찬 회색 별(미표시)
        val before = findByDesc(decor, BlacklistText.STAR_DESC_MARK) as BlacklistStarView
        assertFalse(before.marked)
        assertEquals("☆", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())

        // 누르면 꽉 찬 네이비 별이 되고 저장된다.
        before.performClick()
        idle()
        assertEquals(1, store().blacklist.size)
        val code = store().blacklist.single()
        val after = findByDesc(decor, BlacklistText.STAR_DESC_UNMARK) as BlacklistStarView
        assertTrue(after.marked)
        assertTrue(after.isSelected)
        assertEquals("☆", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())
        assertEquals(code, store().blacklist.single())

        // 다시 누르면 해제되어 회색 별로 돌아간다.
        after.performClick()
        idle()
        assertTrue(store().blacklist.isEmpty())
        assertFalse((findByDesc(decor, BlacklistText.STAR_DESC_MARK) as BlacklistStarView).marked)

        // 정복한 문제로 표시한 나라를 즐겨찾기로 추가하면 정복한 문제에서 빠진다.
        findByDesc(decor, BlacklistText.STAR_DESC_MARK)!!.performClick()
        idle()
        assertEquals(1, store().blacklist.size)
        val markedCode = store().blacklist.single()
        clickByDesc(decor, "즐겨찾기")
        val addDialog = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(addDialog)
        assertEquals("즐겨찾기 하시겠습니까?", Shadows.shadowOf(addDialog).title.toString())
        addDialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        assertEquals(listOf(markedCode), store().favorites)
        assertTrue("favorite removes blacklist", store().blacklist.isEmpty())
        assertEquals("★", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())
        val backToGray = findByDesc(decor, BlacklistText.STAR_DESC_MARK) as BlacklistStarView
        assertFalse(backToGray.marked)

        // 반대로 즐겨찾기한 나라를 정복한 문제로 표시하면 즐겨찾기에서 빠진다.
        backToGray.performClick()
        idle()
        assertEquals(listOf(markedCode), store().blacklist)
        assertTrue("blacklist removes favorite", store().favorites.isEmpty())
        assertEquals("☆", (findByDesc(decor, "즐겨찾기") as TextView).text.toString())
        assertTrue((findByDesc(decor, BlacklistText.STAR_DESC_UNMARK) as BlacklistStarView).marked)
    }

    // ------------------------------------------------------------ 목록 화면

    @Test
    fun blacklistScreenEmptyState() {
        val v = StudyScreens.blacklist(context, emptyList(), {}) {}
        val t = texts(v)
        assertTrue(t.contains("🖤 정복한 문제"))
        assertTrue(t.contains("정복한 문제 0개국"))
        assertTrue(t.contains("아직 정복한 문제가 없어요."))
        assertTrue(t.any { it.contains("왼쪽 위") && it.contains("회색 별") && it.contains("정복한 문제") })
        assertNull(findByDesc(v, BlacklistText.LIST_STAR_DESC))
    }

    @Test
    fun activityBlacklistScreenListsCountriesAndUnmarksOnStarTap() {
        seed(StudyState(favorites = listOf("us"), blacklist = listOf("fr", "jp")))
        val activity = launch()
        val decor = activity.window.decorView

        val home = texts(decor)
        assertTrue(home.contains("정복한 문제"))
        assertTrue(home.contains("정복한 문제 2개국"))
        clickText(decor, "정복한 문제")

        val t = texts(decor)
        assertTrue(t.contains("🖤 정복한 문제"))
        assertTrue(t.contains("정복한 문제 2개국"))
        assertTrue(t.any { it.contains("모든 퀴즈에서 빠져요") })
        // 기존 나라 카드 구성(국기·한/영 이름·수도·단계)을 그대로 쓴다.
        assertTrue(t.contains("프랑스"))
        assertTrue(t.contains("France"))
        assertTrue(t.any { it.contains("파리") && it.contains("Paris") })
        assertTrue(t.contains("일본"))
        assertTrue(t.contains("Japan"))
        assertTrue(t.contains("1단계 · 아주 쉬움"))

        val stars = allViews(decor).filterIsInstance<BlacklistStarView>().filter { it.contentDescription?.toString() == "정복 해제" }
        assertEquals(2, stars.size)
        assertTrue(stars.all { it.marked })

        // 별을 누르면 정복 해제
        stars.first().performClick()
        idle()
        assertEquals(1, store().blacklist.size)
        assertTrue(texts(decor).contains("정복한 문제 1개국"))

        (findByDesc(decor, BlacklistText.LIST_STAR_DESC) as BlacklistStarView).performClick()
        idle()
        assertTrue(store().blacklist.isEmpty())
        val empty = texts(decor)
        assertTrue(empty.contains("정복한 문제 0개국"))
        assertTrue(empty.contains("아직 정복한 문제가 없어요."))
        assertNull(findByDesc(decor, BlacklistText.LIST_STAR_DESC))

        // 뒤로 → 홈의 카드 문구도 0개국 상태로 바뀐다.
        activity.onBackPressedDispatcher.onBackPressed()
        idle()
        assertTrue(texts(decor).contains(BlacklistText.homeSubtitleEmpty()))

        // 즐겨찾기는 그대로 남아 있다(서로 영향 없음).
        assertEquals(listOf("us"), store().favorites)
    }

    // ------------------------------------------------------------ 단계 선택·진행·예외

    @Test
    fun partiallyBlacklistedLevelShowsRemainingCountAndRunsWithCorrectProgress() {
        val l1 = levelCodes(1)
        val black = l1.take(26).toSet() // 4개국 남음: 태국·튀르키예·미국·베트남
        seed(StudyState(blacklist = black.toList()))
        val activity = launch()
        val decor = activity.window.decorView
        clickText(decor, "국기 맞추기")

        val levelTexts = texts(decor)
        assertTrue(levelTexts.contains("4/30개국"))
        assertTrue(levelTexts.contains("정복한 문제 26개국 제외"))
        // 나머지 단계(2~5단계)는 정복한 문제가 없어 예전처럼 "30개국" 그대로다.
        assertEquals(4, levelTexts.count { it == "30개국" })
        assertEquals(1, levelTexts.count { it == "47개국" })

        clickText(decor, "1단계")
        val remainingNames = CountryBank.level(1).filter { it.code !in black }.map { it.ko }.toSet()
        for (n in 1..4) {
            val t = texts(decor)
            assertTrue("progress $n / 4", t.contains("$n / 4"))
            // 보기 4개는 남은 4개국 이름만
            val optionTexts = (1..4).map { i ->
                allViews(findByDesc(decor, "보기 $i")!!).filterIsInstance<TextView>().single().text.toString()
            }
            assertEquals(remainingNames, optionTexts.toSet())
            clickByDesc(decor, "보기 1")
            clickText(decor, if (n == 4) "결과 보기" else "다음 문제 →")
        }
        val result = texts(decor)
        assertTrue(result.any { it.matches(Regex("\\d+ / 4")) })
        assertTrue(result.contains("같은 단계 다시 하기"))
    }

    @Test
    fun activityBlocksLevelWithFewerThanFourAndAllBlacklistedLevel() {
        // 3개국 남음 → 시작 막고 안내
        val l1 = levelCodes(1)
        seed(StudyState(blacklist = l1.take(27).toList()))
        val a1 = launch()
        val d1 = a1.window.decorView
        clickText(d1, "국기 맞추기")
        var t = texts(d1)
        assertTrue(t.contains("3/30개국"))
        assertTrue(t.contains("정복한 문제를 빼면 3개국뿐이에요 (4개국 미만)"))
        clickText(d1, "1단계")
        val dlg1 = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(dlg1)
        assertEquals("퀴즈를 시작할 수 없어요", Shadows.shadowOf(dlg1).title.toString())
        assertTrue(Shadows.shadowOf(dlg1).message.toString().contains("3개국뿐이라"))
        dlg1.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        t = texts(d1)
        assertTrue("stays on level screen", t.contains("난이도를 고르세요"))
        assertTrue(t.none { it == "1 / 10" || it == "1 / 3" })
        ShadowAlertDialog.reset()

        // 전부 정복한 문제 → '정복한 문제만 남았어요' 안내
        seed(StudyState(blacklist = l1))
        val a2 = launch()
        val d2 = a2.window.decorView
        clickText(d2, "국기 맞추기")
        t = texts(d2)
        assertTrue(t.contains("0/30개국"))
        assertTrue(t.contains("정복한 문제만 남았어요"))
        clickText(d2, "1단계")
        val dlg2 = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(dlg2)
        assertEquals("정복한 문제만 남았어요", Shadows.shadowOf(dlg2).title.toString())
        assertTrue(Shadows.shadowOf(dlg2).message.toString().contains("모두 정복한 문제로 표시했어요"))
        dlg2.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        assertTrue(texts(d2).contains("난이도를 고르세요"))
    }

    // ------------------------------------------------------------ 모음 퀴즈(오답 노트) 제외

    @Test
    fun activityWrongNoteQuizExcludesBlacklistedCountries() {
        seed(StudyState(wrongNotes = listOf("fr", "jp"), blacklist = listOf("jp")))
        val activity = launch()
        val decor = activity.window.decorView

        clickText(decor, "오답 노트")
        assertTrue(texts(decor).contains("📝 오답 노트만으로 퀴즈 풀기"))
        clickText(decor, "📝 오답 노트만으로 퀴즈 풀기")
        assertTrue(texts(decor).contains("모아 둔 1개국에서 최대 10문제를 냅니다."))
        clickText(decor, "수도 맞추기")

        var t = texts(decor)
        assertTrue(t.contains("1 / 1"))
        assertTrue("correct country shown: $t", t.contains("프랑스"))
        assertTrue("no blacklisted country shown: $t", t.none { it == "일본" || it == "도쿄" })
        // 보기 4개에 도쿄(일본 수도)가 없고 파리(프랑스 수도)가 있다.
        val optionTexts = (1..4).map { i ->
            allViews(findByDesc(decor, "보기 $i")!!).filterIsInstance<TextView>().single().text.toString()
        }
        assertTrue(optionTexts.contains("파리"))
        assertTrue(optionTexts.none { it == "도쿄" })
        assertEquals(4, optionTexts.distinct().size)
    }

    // ------------------------------------------------------------ 도감 표시

    @Test
    fun codexShowsBlacklistBadgeAndMarkedStar() {
        val frIndex = CountryBank.countries.indexOfFirst { it.code == "fr" }
        val badge = BlacklistText.CODEX_BADGE

        val pager = CodexScreens.codex(
            context, CountryBank.countries, filter = 0, grid = false, page = frIndex,
            onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {},
            blacklist = setOf("fr")
        )
        assertTrue(texts(pager).contains(badge))

        val plain = CodexScreens.codex(
            context, CountryBank.countries, filter = 0, grid = false, page = frIndex,
            onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {}
        )
        assertFalse(texts(plain).contains(badge))

        val grid = CodexScreens.codex(
            context, CountryBank.level(1), filter = 1, grid = true, page = 0,
            onFilter = {}, onToggleView = {}, onPage = {}, onOpen = {}, onBack = {},
            blacklist = setOf("fr")
        )
        val stars = allViews(grid).filterIsInstance<BlacklistStarView>()
        assertEquals(1, stars.size)
        assertTrue(stars.single().marked)

        val detail = CodexScreens.detail(context, CountryBank.byCode.getValue("fr"), blacklisted = true) {}
        assertTrue(texts(detail).contains(badge))
        val plainDetail = CodexScreens.detail(context, CountryBank.byCode.getValue("fr")) {}
        assertFalse(texts(plainDetail).contains(badge))

        // Activity 흐름: 첫 나라(아르헨티나)를 정복한 문제로 표시해 두고 도감에서 확인
        seed(StudyState(blacklist = listOf("ar")))
        val activity = launch()
        val decor = activity.window.decorView
        clickText(decor, "도감")
        assertTrue(texts(decor).contains(badge))
        clickByDesc(decor, "보기 방식: 격자")
        assertTrue(allViews(decor).filterIsInstance<BlacklistStarView>().any { it.marked })
        clickByDesc(decor, "국기 아르헨티나")
        assertTrue(texts(decor).contains(badge))
    }

    // ------------------------------------------------------------ 지구본 퀴즈 제외·막기

    @Test
    fun activityGlobeRegionQuizExcludesBlacklistAndBlocksAllBlacklistedSubregion() {
        val polynesia = GlobeRegions.codesIn("polynesia")
        assertEquals(3, polynesia.size)

        // 폴리네시아 전부 정복한 문제 → 시작 막고 안내
        seed(StudyState(blacklist = polynesia))
        val a1 = launch()
        val d1 = a1.window.decorView
        clickText(d1, "지구본")
        clickText(d1, "대륙·지역 퀴즈")
        clickByDesc(d1, "대륙: 오세아니아")
        var t = texts(d1)
        assertTrue(t.contains("11/14개국 · 세부 지역 4개"))
        assertTrue(t.any { it.contains("정복한 문제만 남았어요") })
        clickByDesc(d1, "세부 지역: 폴리네시아")
        val dlg = ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(dlg)
        assertEquals("정복한 문제만 남았어요", Shadows.shadowOf(dlg).title.toString())
        dlg.getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        idle()
        assertTrue("stays on subregion screen", texts(d1).contains("🗺️ 오세아니아"))
        ShadowAlertDialog.reset()

        // 2개국만 정복한 문제 → 1개국만 출제, 보기에도 정복한 나라가 없다.
        val remainingCode = polynesia.last()
        val black = polynesia.dropLast(1)
        seed(StudyState(blacklist = black))
        val a2 = launch()
        val d2 = a2.window.decorView
        clickText(d2, "지구본")
        clickText(d2, "대륙·지역 퀴즈")
        clickByDesc(d2, "대륙: 오세아니아")
        t = texts(d2)
        assertTrue(t.any { it.contains("1/3개국") })
        assertTrue(t.contains("정복한 문제 2개국 제외"))
        clickByDesc(d2, "세부 지역: 폴리네시아")
        t = texts(d2)
        assertTrue(t.contains("1 / 1"))
        assertTrue(t.contains(CountryBank.byCode.getValue(remainingCode).ko))
        val blackNames = black.map { CountryBank.byCode.getValue(it).ko }.toSet()
        assertTrue("no blacklisted name in globe quiz: $t", t.none { it in blackNames })
        for (i in 1..4) {
            val opt = allViews(findByDesc(d2, "보기 $i")!!).filterIsInstance<TextView>().map { it.text.toString() }.toSet()
            assertTrue(opt.none { it in blackNames })
        }
    }
}
