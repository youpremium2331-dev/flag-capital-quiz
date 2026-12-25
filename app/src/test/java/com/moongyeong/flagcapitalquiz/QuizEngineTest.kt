package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 3개 모드 × 6단계의 문제 생성·보기·채점 로직 검사. */
class QuizEngineTest {

    @Test
    fun everyModeAndLevelBuildsValidTenQuestionQuiz() {
        for (mode in GameMode.values()) {
            for (level in 1..6) {
                for (seed in 1..40) {
                    val quiz = QuizEngine.buildQuiz(mode, level, Random(seed))
                    val pool = CountryBank.level(level)
                    assertEquals("$mode L$level seed$seed count", 10, quiz.size)
                    assertEquals("$mode L$level seed$seed unique targets", 10, quiz.map { it.country.code }.distinct().size)
                    quiz.forEach { q ->
                        assertEquals("option count", 4, q.options.size)
                        assertTrue("answerIndex in range", q.answerIndex in 0..3)
                        assertEquals("correct is target", q.country.code, q.correct.code)
                        assertTrue("target is in pool", q.country in pool)
                        q.options.forEach { opt ->
                            assertTrue("option in same level", opt in pool)
                        }
                        val keys = q.options.map { mode.answerKey(it) }
                        assertEquals("options distinct", 4, keys.distinct().size)
                        assertEquals(
                            "exactly one correct option",
                            1,
                            q.options.count { mode.answerKey(it) == mode.answerKey(q.country) }
                        )
                        // 오답 보기는 정답 나라가 아니다.
                        q.options.filterIndexed { i, _ -> i != q.answerIndex }.forEach { wrong ->
                            assertTrue("distractor differs", wrong.code != q.country.code)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun optionTextByMode() {
        val fr = CountryBank.byCode.getValue("fr")
        assertNull(GameMode.COUNTRY_TO_FLAG.optionText(fr))
        assertEquals("프랑스", GameMode.FLAG_TO_COUNTRY.optionText(fr))
        assertEquals("파리", GameMode.FLAG_TO_CAPITAL.optionText(fr))
        assertEquals("fr", GameMode.COUNTRY_TO_FLAG.answerKey(fr))
        assertEquals("프랑스", GameMode.FLAG_TO_COUNTRY.answerKey(fr))
        assertEquals("파리", GameMode.FLAG_TO_CAPITAL.answerKey(fr))
    }

    @Test
    fun everyCountryCanBeAskedAndGetDistractorsInEveryMode() {
        for (mode in GameMode.values()) {
            for (level in 1..6) {
                val pool = CountryBank.level(level)
                pool.forEach { target ->
                    val q = QuizEngine.buildQuestion(mode, target, pool, Random(target.code.hashCode()))
                    assertEquals(target.code, q.country.code)
                    assertEquals(4, q.options.size)
                    assertEquals(target.code, q.correct.code)
                    assertTrue(q.options.all { it.level == level })
                }
            }
        }
    }

    @Test
    fun quizIsDeterministicForASeedAndShufflesOtherwise() {
        val a = QuizEngine.buildQuiz(GameMode.FLAG_TO_COUNTRY, 1, Random(7))
        val b = QuizEngine.buildQuiz(GameMode.FLAG_TO_COUNTRY, 1, Random(7))
        assertEquals(a.map { it.country.code }, b.map { it.country.code })
        assertEquals(a.map { it.options.map { o -> o.code } }, b.map { it.options.map { o -> o.code } })

        val targets = (1..30).map { QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, 2, Random(it)).map { q -> q.country.code } }
        assertTrue("targets vary across seeds", targets.distinct().size > 5)
        val orders = (1..30).map { QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, 2, Random(it)).first().options.map { o -> o.code } }
        assertTrue("option order varies across seeds", orders.distinct().size > 5)
    }

    @Test
    fun distractorsComeFromSameLevelOnly() {
        for (level in 1..6) {
            val pool = CountryBank.level(level)
            val poolCodes = pool.map { it.code }.toSet()
            val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, level, Random(99))
            quiz.forEach { q ->
                assertEquals(4, q.options.map { it.capitalKo }.distinct().size)
                assertTrue(q.options.all { it.code in poolCodes })
                assertTrue(q.options.all { it.level == level })
            }
        }
    }

    @Test
    fun scoringAndWrongReview() {
        val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_COUNTRY, 1, Random(3))
        val run = QuizRun(GameMode.FLAG_TO_COUNTRY, 1, quiz)
        assertEquals(0, run.score)
        assertEquals(0, run.current)
        assertFalse(run.answered)
        assertFalse(run.advance())

        // 1번 문제: 정답
        val first = run.question
        assertTrue(run.choose(first.answerIndex)!!)
        assertTrue(run.answered)
        assertNull("cannot answer twice", run.choose(first.answerIndex))

        // 2번 문제: 일부러 오답
        assertTrue(run.advance())
        val second = run.question
        val wrongIndex = (second.answerIndex + 1) % 4
        assertFalse(run.choose(wrongIndex)!!)

        // 나머지: 아무거나 정답으로
        while (run.advance()) {
            assertTrue(run.choose(run.question.answerIndex)!!)
        }
        assertTrue(run.finished)
        assertFalse(run.advance())
        assertEquals(9, run.score)
        assertEquals(1, run.wrongAnswers.size)
        assertEquals(second.country.code, run.wrongAnswers.first().first.country.code)
        assertEquals(wrongIndex, run.wrongAnswers.first().second)
    }

    @Test
    fun allWrongScoresZeroAndKeepsAllTenForReview() {
        for (mode in GameMode.values()) {
            val quiz = QuizEngine.buildQuiz(mode, 6, Random(11))
            val run = QuizRun(mode, 6, quiz)
            for (i in 0 until run.total) {
                val q = run.question
                val wrong = (q.answerIndex + 1) % 4
                assertFalse(run.choose(wrong)!!)
                if (i < run.total - 1) assertTrue(run.advance())
            }
            assertTrue(run.finished)
            assertEquals(0, run.score)
            assertEquals(10, run.wrongAnswers.size)
        }
    }

    @Test
    fun allCorrectScoresTenInEveryModeAndLevel() {
        for (mode in GameMode.values()) {
            for (level in 1..6) {
                val quiz = QuizEngine.buildQuiz(mode, level, Random(level * 31 + mode.ordinal))
                val run = QuizRun(mode, level, quiz)
                repeat(10) { i ->
                    val q = run.question
                    assertNotNull(run.choose(q.answerIndex))
                    if (i < 9) assertTrue(run.advance())
                }
                assertEquals(10, run.score)
                assertTrue(run.wrongAnswers.isEmpty())
                assertTrue(run.finished)
            }
        }
    }

    @Test
    fun outOfRangeChoiceIsIgnored() {
        val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, 1, Random(1))
        val run = QuizRun(GameMode.FLAG_TO_CAPITAL, 1, quiz)
        assertNull(run.choose(-1))
        assertNull(run.choose(4))
        assertFalse(run.answered)
    }

    @Test
    fun scoreMessageThresholds() {
        assertEquals("완벽해요! 다 맞혔어요", com.moongyeong.flagcapitalquiz.ui.Screens.scoreMessage(10, 10))
        assertEquals("훌륭해요!", com.moongyeong.flagcapitalquiz.ui.Screens.scoreMessage(8, 10))
        assertEquals("좋아요! 조금만 더", com.moongyeong.flagcapitalquiz.ui.Screens.scoreMessage(5, 10))
        assertEquals("다시 도전해 봐요", com.moongyeong.flagcapitalquiz.ui.Screens.scoreMessage(4, 10))
    }
}
