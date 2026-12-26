package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuestion
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizEngine
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizKind
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 지구본 퀴즈(대륙·세부 지역 퀴즈 / 랜덤 퀴즈) 문제 만들기와 진행 상태 검사. */
class GlobeQuizTest {

    @Test
    fun everySubregionBuildsAValidRegionQuiz() {
        GlobeRegions.subregions.forEach { sub ->
            val pool = GlobeRegions.countriesIn(sub.id)
            val poolCodes = pool.map { it.code }.toSet()
            val continentCodes = GlobeRegions.codesInContinent(sub.continentId).toSet()
            for (seed in 1..6) {
                val run = GlobeQuizEngine.buildRegionRun(sub.id, Random(seed))
                assertEquals(GlobeQuizKind.REGION, run.kind)
                assertEquals(sub.id, run.subregionId)
                assertEquals(sub.continentId, run.continentId)
                assertEquals("${sub.id} count", minOf(10, pool.size), run.total)
                val targets = run.questions.map { (it as GlobeQuestion.CountryQ).country.code }
                assertEquals("${sub.id} unique targets", targets.size, targets.distinct().size)
                targets.forEach { assertTrue("${sub.id} target in subregion", it in poolCodes) }
                run.questions.forEach { q ->
                    val cq = q as GlobeQuestion.CountryQ
                    assertEquals(4, cq.countryOptions.size)
                    assertEquals(4, cq.countryOptions.map { it.ko }.distinct().size)
                    assertTrue(cq.answerIndex in 0..3)
                    assertEquals(cq.country.code, cq.countryOptions[cq.answerIndex].code)
                    assertEquals(1, cq.countryOptions.count { it.code == cq.country.code })
                    assertTrue("option in subregion or continent", cq.countryOptions.all { it.code in continentCodes })
                    if (pool.size >= 4) {
                        assertTrue("options from same subregion", cq.countryOptions.all { it.code in poolCodes })
                    }
                }
            }
        }
    }

    @Test
    fun smallSubregionsFillDistractorsFromTheContinent() {
        // 오스트레일리아·뉴질랜드(2개국), 북아메리카(2개국), 폴리네시아(3개국)도 4지선다가 만들어진다.
        listOf("australia-new-zealand", "northern-america", "polynesia").forEach { subId ->
            val sub = GlobeRegions.subregion(subId)!!
            val continentCodes = GlobeRegions.codesInContinent(sub.continentId).toSet()
            val run = GlobeQuizEngine.buildRegionRun(subId, Random(3))
            assertEquals(GlobeRegions.codesIn(subId).size, run.total)
            run.questions.forEach { q ->
                val cq = q as GlobeQuestion.CountryQ
                assertEquals(4, cq.countryOptions.map { it.ko }.distinct().size)
                assertTrue("distractors from continent", cq.countryOptions.all { it.code in continentCodes })
            }
        }
    }

    @Test
    fun everyContinentBuildsARandomQuizWithContinentQuestionFirst() {
        GlobeRegions.continents.forEach { cont ->
            val pool = GlobeRegions.countriesInContinent(cont.id)
            val poolCodes = pool.map { it.code }.toSet()
            for (seed in 1..4) {
                val run = GlobeQuizEngine.buildRandomRun(cont, Random(seed))
                assertEquals(GlobeQuizKind.RANDOM, run.kind)
                assertNull(run.subregionId)
                assertEquals(cont.id, run.continentId)
                assertEquals(1 + minOf(10, pool.size), run.total)

                val first = run.questions.first()
                assertTrue(first is GlobeQuestion.ContinentQ)
                first as GlobeQuestion.ContinentQ
                assertEquals(cont.id, first.continent.id)
                assertEquals(6, first.continentOptions.size)
                assertEquals(6, first.continentOptions.map { it.id }.distinct().size)
                assertEquals(GlobeRegions.continents.map { it.id }.toSet(), first.continentOptions.map { it.id }.toSet())
                assertEquals(cont.id, first.continentOptions[first.answerIndex].id)

                val rest = run.questions.drop(1).map { it as GlobeQuestion.CountryQ }
                assertEquals(minOf(10, pool.size), rest.size)
                assertEquals(rest.size, rest.map { it.country.code }.distinct().size)
                rest.forEach { cq ->
                    assertTrue("${cont.id} target in continent", cq.country.code in poolCodes)
                    assertEquals(4, cq.countryOptions.size)
                    assertEquals(4, cq.countryOptions.map { it.ko }.distinct().size)
                    assertTrue(cq.countryOptions.all { it.code in poolCodes })
                    assertEquals(cq.country.code, cq.countryOptions[cq.answerIndex].code)
                }
            }
        }
    }

    @Test
    fun randomQuizPicksContinentsAcrossSeeds() {
        val picked = (1..60).map { GlobeQuizEngine.buildRandomRun(Random(it)).continentId }.toSet()
        assertTrue("varied continents: $picked", picked.size >= 4)
        assertEquals(GlobeRegions.continents.map { it.id }.toSet().intersect(picked), picked)
    }

    @Test
    fun regionQuizIsDeterministicForASeed() {
        val a = GlobeQuizEngine.buildRegionRun("southern-europe", Random(42))
        val b = GlobeQuizEngine.buildRegionRun("southern-europe", Random(42))
        assertEquals(
            a.questions.map { (it as GlobeQuestion.CountryQ).country.code },
            b.questions.map { (it as GlobeQuestion.CountryQ).country.code }
        )
        assertEquals(
            a.questions.map { (it as GlobeQuestion.CountryQ).countryOptions.map { o -> o.code } },
            b.questions.map { (it as GlobeQuestion.CountryQ).countryOptions.map { o -> o.code } }
        )
    }

    @Test
    fun runStateScoresAndTracksWrongAnswers() {
        val run = GlobeQuizEngine.buildRegionRun("eastern-asia", Random(5))
        assertEquals(6, run.total)
        assertFalse(run.answered)
        assertFalse(run.advance())
        assertNull(run.choose(4))
        assertNull(run.choose(-1))

        // 1문제: 정답
        val first = run.question as GlobeQuestion.CountryQ
        assertTrue(run.choose(first.answerIndex)!!)
        assertTrue(run.answered)
        assertNull("두 번 고를 수 없다", run.choose(first.answerIndex))

        // 2문제: 오답
        assertTrue(run.advance())
        val second = run.question as GlobeQuestion.CountryQ
        val wrong = (second.answerIndex + 1) % 4
        assertFalse(run.choose(wrong)!!)

        // 나머지: 정답
        while (run.advance()) {
            val q = run.question as GlobeQuestion.CountryQ
            assertTrue(run.choose(q.answerIndex)!!)
        }
        assertTrue(run.finished)
        assertFalse(run.advance())
        assertEquals(5, run.score)
        assertEquals(1, run.wrongAnswers.size)
        assertEquals(second.country.code, (run.wrongAnswers.first().first as GlobeQuestion.CountryQ).country.code)
        assertEquals(wrong, run.wrongAnswers.first().second)
    }

    @Test
    fun allCorrectScoresFullInBothKinds() {
        val region = GlobeQuizEngine.buildRegionRun("caribbean", Random(9))
        for (i in 0 until region.total) {
            val q = region.question as GlobeQuestion.CountryQ
            assertNotNull(region.choose(q.answerIndex))
            if (i < region.total - 1) assertTrue(region.advance())
        }
        assertEquals(region.total, region.score)
        assertTrue(region.wrongAnswers.isEmpty())

        val random = GlobeQuizEngine.buildRandomRun(GlobeRegions.continent("africa")!!, Random(2))
        for (i in 0 until random.total) {
            val idx = random.question.answerIndex
            assertNotNull(random.choose(idx))
            if (i < random.total - 1) assertTrue(random.advance())
        }
        assertEquals(random.total, random.score)
        assertTrue(random.wrongAnswers.isEmpty())
    }

    @Test
    fun continentQuestionWrongIsTrackedWithChosenContinent() {
        val run = GlobeQuizEngine.buildRandomRun(GlobeRegions.continent("oceania")!!, Random(4))
        val cq = run.question as GlobeQuestion.ContinentQ
        val wrong = (cq.answerIndex + 1) % cq.continentOptions.size
        assertFalse(run.choose(wrong)!!)
        assertEquals(GlobeQuestion.ContinentQ::class, run.question::class)
        assertTrue(run.wrongAnswers.isNotEmpty())
        assertEquals(wrong, run.wrongAnswers.first().second)
    }

    @Test
    fun distractorsNeverRepeatTheSameNameAsTheTarget() {
        // 같은 이름의 보기가 두 번 나오면 안 된다(4지선다가 겹치지 않음).
        GlobeRegions.subregions.forEach { sub ->
            for (seed in 1..3) {
                val run = GlobeQuizEngine.buildRegionRun(sub.id, Random(seed * 17))
                run.questions.forEach { q ->
                    val cq = q as GlobeQuestion.CountryQ
                    val names = cq.countryOptions.map { it.ko }
                    assertEquals(names.size, names.distinct().size)
                }
            }
        }
    }

    @Test
    fun runRemainsUsableAfterWrongContinentChoiceForAfrica() {
        val run = GlobeQuizEngine.buildRandomRun(GlobeRegions.continent("africa")!!, Random(1))
        assertEquals(11, run.total)
        run.choose((run.question.answerIndex + 3) % 6)
        assertTrue(run.advance())
        assertEquals(GlobeQuestion.CountryQ::class, run.question::class)
        val cq = run.question as GlobeQuestion.CountryQ
        assertTrue(cq.country.code in GlobeRegions.codesInContinent("africa"))
        assertTrue(CountryBank.byCode.containsKey(cq.country.code))
    }
}
