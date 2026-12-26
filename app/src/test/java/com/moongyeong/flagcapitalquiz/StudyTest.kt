package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.ProgressStore
import com.moongyeong.flagcapitalquiz.data.StudyState
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.Combo
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizCollection
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** v0.2.0: 즐겨찾기 · 오답 노트 · 연속 정답 콤보의 순수 규칙 검사. */
class StudyTest {

    // ------------------------------------------------------------ 즐겨찾기

    @Test
    fun favoritesKeepInsertionOrderAndIgnoreDuplicates() {
        val s = StudyState()
            .withFavorite("fr")
            .withFavorite("jp")
            .withFavorite("fr")
            .withFavorite("tr")
        assertEquals(listOf("fr", "jp", "tr"), s.favorites)
        assertTrue(s.isFavorite("jp"))
        assertFalse(s.isFavorite("us"))

        val removed = s.withoutFavorite("jp")
        assertEquals(listOf("fr", "tr"), removed.favorites)
        // 없는 것을 빼도 그대로
        assertEquals(removed, removed.withoutFavorite("us"))
    }

    // ------------------------------------------------------------ 오답 노트

    @Test
    fun wrongAnswerAddsToWrongNoteOnce() {
        var s = StudyState()
        s = s.recordAnswer("fr", correct = false)
        assertEquals(listOf("fr"), s.wrongNotes)
        // 같은 나라를 또 틀려도 하나만, 순서 유지
        s = s.recordAnswer("jp", correct = false)
        s = s.recordAnswer("fr", correct = false)
        assertEquals(listOf("fr", "jp"), s.wrongNotes)
    }

    @Test
    fun correctInNormalQuizKeepsWrongNoteButCorrectInWrongNoteQuizRemovesIt() {
        var s = StudyState().recordAnswer("fr", correct = false).recordAnswer("jp", correct = false)
        // 일반 퀴즈에서 맞히면 오답 노트에는 그대로 남는다.
        s = s.recordAnswer("fr", correct = true)
        assertEquals(listOf("fr", "jp"), s.wrongNotes)
        // 오답 노트 퀴즈에서 맞히면 빠진다.
        s = s.recordAnswer("fr", correct = true, removeWrongOnCorrect = true)
        assertEquals(listOf("jp"), s.wrongNotes)
        // 오답 노트 퀴즈에서 다시 틀리면 노트에 그대로(이미 있으니 중복 없이) 남는다.
        s = s.recordAnswer("jp", correct = false, removeWrongOnCorrect = true)
        assertEquals(listOf("jp"), s.wrongNotes)
    }

    // ------------------------------------------------------------ 연속 정답 콤보

    @Test
    fun comboIncrementsOnCorrectAndResetsOnlyOnWrong() {
        var s = StudyState()
        repeat(5) { s = s.recordAnswer("fr", correct = true) }
        assertEquals(5, s.combo)
        // 다른 나라·다른 상황이어도 이어진다.
        s = s.recordAnswer("jp", correct = true, removeWrongOnCorrect = true)
        assertEquals(6, s.combo)
        // 오답일 때만 0.
        s = s.recordAnswer("jp", correct = false)
        assertEquals(0, s.combo)
        s = s.recordAnswer("jp", correct = true)
        assertEquals(1, s.combo)
    }

    @Test
    fun comboMilestonesUseExactMessages() {
        assertEquals("대단해요!", Combo.milestoneMessage(15))
        assertEquals("훈륭해요!", Combo.milestoneMessage(30))
        assertEquals("천재신가요?", Combo.milestoneMessage(50))
        listOf(0, 1, 14, 16, 29, 31, 49, 51, 100).forEach { n ->
            assertNull("no milestone at $n", Combo.milestoneMessage(n))
        }
        assertEquals("🔥 5연속 정답!", Combo.label(5))
        assertEquals("🔥 0연속 정답", Combo.label(0))
    }

    // ------------------------------------------------------------ 저장 인코딩

    @Test
    fun progressCodecRoundTripsOrderedCodes() {
        val encoded = ProgressStore.encode(listOf("fr", "JP", " fr", "", "tr"))
        assertEquals("fr,jp,tr", encoded)
        assertEquals(listOf("fr", "jp", "tr"), ProgressStore.decode(encoded))
        assertEquals(emptyList<String>(), ProgressStore.decode(null))
        assertEquals(emptyList<String>(), ProgressStore.decode(""))
        assertEquals(listOf("kr"), ProgressStore.decode("kr, kr"))
    }

    // ------------------------------------------------------------ 모음 퀴즈 만들기

    private fun codes(quiz: List<com.moongyeong.flagcapitalquiz.quiz.Question>) = quiz.map { it.country.code }

    @Test
    fun favoritesQuizUsesOnlyFavoritesWhenThereAreFourOrMore() {
        val targets = listOf("fr", "jp", "us", "br", "ca", "de").map { CountryBank.byCode.getValue(it) }
        for (mode in GameMode.values()) {
            for (seed in 1..20) {
                val quiz = QuizEngine.buildCollectionQuiz(mode, targets, CollectionOrder.RANDOM, Random(seed))
                assertEquals(6, quiz.size)
                assertEquals(targets.map { it.code }.toSet(), codes(quiz).toSet())
                quiz.forEach { q ->
                    assertEquals(4, q.options.size)
                    assertEquals(q.country.code, q.correct.code)
                    assertTrue("favorites only", q.options.all { it.code in targets.map { t -> t.code } })
                    assertEquals(4, q.options.map { mode.answerKey(it) }.distinct().size)
                }
            }
        }
    }

    @Test
    fun favoritesQuizFillsDistractorsFromAllCountriesWhenFewerThanFour() {
        val targets = listOf("fr", "jp").map { CountryBank.byCode.getValue(it) }
        for (mode in GameMode.values()) {
            val quiz = QuizEngine.buildCollectionQuiz(mode, targets, CollectionOrder.SEQUENTIAL, Random(3))
            assertEquals(listOf("fr", "jp"), codes(quiz))
            quiz.forEach { q ->
                assertEquals(4, q.options.size)
                assertEquals(q.country.code, q.correct.code)
                assertEquals(4, q.options.map { mode.answerKey(it) }.distinct().size)
                // 모음 안의 나라(정답 + 다른 즐겨찾기)만으로는 4개를 못 채우니 전체 197개국에서 보충한다.
                val targetCodes = targets.map { t -> t.code }.toSet()
                assertTrue(q.options.count { it.code in targetCodes } in 1..2)
                assertTrue("filled from all countries", q.options.any { it.code !in targetCodes })
                assertTrue(q.options.all { it in CountryBank.countries })
            }
        }
    }

    @Test
    fun singleFavoriteStillMakesAValidQuestionInEveryMode() {
        val targets = listOf(CountryBank.byCode.getValue("kr"))
        for (mode in GameMode.values()) {
            val quiz = QuizEngine.buildCollectionQuiz(mode, targets, CollectionOrder.RANDOM, Random(1))
            assertEquals(1, quiz.size)
            assertEquals(4, quiz.first().options.size)
            assertEquals(4, quiz.first().options.map { mode.answerKey(it) }.distinct().size)
            assertEquals("kr", quiz.first().correct.code)
        }
    }

    @Test
    fun sequentialOrderPreservesSavedOrderAndRandomShuffles() {
        val targets = (1..12).map { CountryBank.level(1)[it].code }.map { CountryBank.byCode.getValue(it) }
        val sequential = QuizEngine.buildCollectionQuiz(
            GameMode.FLAG_TO_COUNTRY, targets, CollectionOrder.SEQUENTIAL, Random(5)
        )
        // 최대 10문제, 저장한 순서 그대로.
        assertEquals(targets.take(10).map { it.code }, codes(sequential))
        // 두 번째 판도 같은 순서.
        val again = QuizEngine.buildCollectionQuiz(
            GameMode.FLAG_TO_COUNTRY, targets, CollectionOrder.SEQUENTIAL, Random(99)
        )
        assertEquals(codes(sequential), codes(again))

        val orders = (1..30).map {
            codes(QuizEngine.buildCollectionQuiz(GameMode.FLAG_TO_COUNTRY, targets, CollectionOrder.RANDOM, Random(it)))
        }
        assertEquals(10, orders.first().size)
        assertEquals(10, orders.first().distinct().size)
        assertTrue(orders.first().all { it in targets.map { t -> t.code } })
        assertTrue("random shuffles", orders.distinct().size > 5)
    }

    @Test
    fun collectionQuizHandlesDifferentCollectionSizes() {
        for (size in 1..15) {
            val targets = CountryBank.countries.take(size)
            val quiz = QuizEngine.buildCollectionQuiz(
                GameMode.FLAG_TO_CAPITAL, targets, CollectionOrder.RANDOM, Random(size)
            )
            assertEquals(minOf(10, size), quiz.size)
            assertEquals(quiz.size, codes(quiz).distinct().size)
            quiz.forEach { q ->
                assertEquals(4, q.options.size)
                assertEquals(4, q.options.map { it.capitalKo }.distinct().size)
                assertEquals("capitalKo unique", 1, q.options.count { it.capitalKo == q.country.capitalKo })
            }
        }
    }

    @Test
    fun collectionRunCarriesScopeLabel() {
        val targets = listOf("fr", "jp").map { CountryBank.byCode.getValue(it) }
        val favQuiz = QuizEngine.buildCollectionQuiz(GameMode.FLAG_TO_COUNTRY, targets, CollectionOrder.SEQUENTIAL, Random(1))
        val favRun = QuizRun(GameMode.FLAG_TO_COUNTRY, 0, favQuiz, QuizCollection.FAVORITES)
        assertEquals("즐겨찾기", favRun.scopeLabel)
        val wrongRun = QuizRun(GameMode.FLAG_TO_COUNTRY, 0, favQuiz, QuizCollection.WRONG_NOTES)
        assertEquals("오답 노트", wrongRun.scopeLabel)
        val levelRun = QuizRun(GameMode.FLAG_TO_COUNTRY, 3, favQuiz)
        assertEquals("3단계", levelRun.scopeLabel)
        assertNull(levelRun.collection)
        assertNotNull(favRun.collection)
    }
}
