package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.data.StudyState
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuestion
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizEngine
import com.moongyeong.flagcapitalquiz.quiz.NotEnoughCountriesException
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

/** v0.5.0: '정복한 문제'(블랙리스트) 상태·배타성·출제 제외·예외 처리 검사. */
class BlacklistTest {

    // ------------------------------------------------------------ 상태와 배타성

    @Test
    fun blacklistToggleKeepsOrderIgnoresDuplicatesAndCanBeUndone() {
        val s = StudyState()
            .withBlacklist("fr")
            .withBlacklist("jp")
            .withBlacklist("fr")
            .withBlacklist("tr")
        assertEquals(listOf("fr", "jp", "tr"), s.blacklist)
        assertTrue(s.isBlacklisted("jp"))
        assertFalse(s.isBlacklisted("us"))

        // 이미 있으면 그대로
        assertEquals(s, s.withBlacklist("jp"))

        val removed = s.withoutBlacklist("jp")
        assertEquals(listOf("fr", "tr"), removed.blacklist)
        assertEquals(removed, removed.withoutBlacklist("us"))

        val toggled = s.toggleBlacklist("jp")
        assertEquals(listOf("fr", "tr"), toggled.blacklist)
        // 다시 넣으면 맨 뒤에 붙는다.
        assertEquals(listOf("fr", "tr", "jp"), removed.toggleBlacklist("jp").blacklist)
        assertEquals(listOf("fr", "tr", "jp"), toggled.toggleBlacklist("jp").blacklist)
    }

    @Test
    fun favoritesAndBlacklistAreMutuallyExclusive() {
        // 즐겨찾기 → 정복한 문제: 즐겨찾기에서 빠진다.
        val fav = StudyState().withFavorite("fr").withFavorite("jp")
        val black = fav.withBlacklist("fr")
        assertEquals(listOf("jp"), black.favorites)
        assertEquals(listOf("fr"), black.blacklist)

        // 정복한 문제 → 즐겨찾기: 정복한 문제에서 빠진다.
        val favAgain = black.withFavorite("fr")
        assertEquals(listOf("jp", "fr"), favAgain.favorites)
        assertEquals(emptyList<String>(), favAgain.blacklist)

        // 반대쪽 나라는 그대로 남는다.
        val blackTwo = favAgain.withBlacklist("us").withBlacklist("jp")
        assertEquals(listOf("fr"), blackTwo.favorites)
        assertEquals(listOf("us", "jp"), blackTwo.blacklist)

        // 다른 상태(오답 노트·콤보)는 건드리지 않는다.
        val withOther = StudyState(wrongNotes = listOf("kr"), combo = 4)
            .withBlacklist("fr")
        assertEquals(listOf("kr"), withOther.wrongNotes)
        assertEquals(4, withOther.combo)
    }

    // ------------------------------------------------------------ 단계별 퀴즈 제외

    @Test
    fun buildQuizExcludesBlacklistedCountriesFromTargetsAndOptions() {
        val level1 = CountryBank.level(1)
        val blacklist = level1.take(6).map { it.code }.toSet()
        for (mode in GameMode.values()) {
            for (seed in 1..30) {
                val quiz = QuizEngine.buildQuiz(mode, 1, Random(seed), blacklist = blacklist)
                assertEquals("quiz size from 24 eligible", 10, quiz.size)
                quiz.forEach { q ->
                    assertFalse("target not blacklisted", q.country.code in blacklist)
                    assertEquals(4, q.options.size)
                    assertEquals("no option is blacklisted", 0, q.options.count { it.code in blacklist })
                    assertEquals(4, q.options.map { mode.answerKey(it) }.distinct().size)
                    assertEquals(q.country.code, q.correct.code)
                    assertTrue(q.options.all { it.level == 1 })
                }
                assertEquals(10, quiz.map { it.country.code }.distinct().size)
            }
        }
    }

    @Test
    fun blacklistLeavingExactlyFourCountriesStillMakesAFullQuizInEveryMode() {
        val level1 = CountryBank.level(1)
        val keep = listOf("jp", "ke", "mx", "nl").toSet()
        val blacklist = level1.map { it.code }.filter { it !in keep }.toSet()
        assertEquals(26, blacklist.size)
        assertEquals(4, QuizEngine.eligibleCountries(1, blacklist).size)

        for (mode in GameMode.values()) {
            for (seed in 1..15) {
                val quiz = QuizEngine.buildQuiz(mode, 1, Random(seed), blacklist = blacklist)
                // 출제 가능한 4개국이면 10문제가 아니라 4문제.
                assertEquals("4 eligible -> 4 questions", 4, quiz.size)
                assertEquals(keep, quiz.map { it.country.code }.toSet())
                quiz.forEach { q ->
                    assertEquals(4, q.options.size)
                    assertEquals(keep, q.options.map { it.code }.toSet())
                    assertEquals(4, q.options.map { mode.answerKey(it) }.distinct().size)
                    assertTrue(q.options.none { it.code in blacklist })
                }
            }
        }
    }

    @Test
    fun buildQuizThrowsWhenFewerThanFourCountriesRemain() {
        val level1 = CountryBank.level(1)
        // 27개국을 정복한 문제로 → 3개국만 남음
        val blacklist27 = level1.take(27).map { it.code }.toSet()
        assertEquals(3, QuizEngine.eligibleCountries(1, blacklist27).size)
        for (mode in GameMode.values()) {
            try {
                QuizEngine.buildQuiz(mode, 1, Random(1), blacklist = blacklist27)
                fail("expected NotEnoughCountriesException for ${mode.name}")
            } catch (e: NotEnoughCountriesException) {
                assertEquals(3, e.available)
            }
        }

        // 전부 정복한 문제로 → 0개국
        val allBlack = level1.map { it.code }.toSet()
        assertEquals(0, QuizEngine.eligibleCountries(1, allBlack).size)
        try {
            QuizEngine.buildQuiz(GameMode.FLAG_TO_COUNTRY, 1, Random(1), blacklist = allBlack)
            fail("expected NotEnoughCountriesException for fully blacklisted level")
        } catch (e: NotEnoughCountriesException) {
            assertEquals(0, e.available)
        }

        // 다른 단계는 영향 없다.
        val other = QuizEngine.buildQuiz(GameMode.FLAG_TO_COUNTRY, 2, Random(1), blacklist = allBlack)
        assertEquals(10, other.size)
        assertTrue(other.none { it.country.code in allBlack })
        assertTrue(other.flatMap { it.options }.none { it.code in allBlack })
    }

    @Test
    fun partiallyBlacklistedLevelKeepsCorrectTotalAndProgress() {
        val level1 = CountryBank.level(1)
        val blacklist = level1.take(25).map { it.code }.toSet() // 5개국 남음
        val quiz = QuizEngine.buildQuiz(GameMode.FLAG_TO_CAPITAL, 1, Random(4), blacklist = blacklist)
        assertEquals(5, quiz.size)
        val run = com.moongyeong.flagcapitalquiz.quiz.QuizRun(GameMode.FLAG_TO_CAPITAL, 1, quiz)
        assertEquals(5, run.total)
        assertEquals(1, run.current + 1)
        repeat(5) { i ->
            val q = run.question
            assertTrue(run.choose(q.answerIndex)!!)
            if (i < 4) assertTrue(run.advance())
        }
        assertTrue(run.finished)
        assertEquals(5, run.score)
        assertEquals(5, run.total)
    }

    // ------------------------------------------------------------ 모아 둔 퀴즈 제외

    @Test
    fun collectionQuizExcludesBlacklistedTargetsAndDistractors() {
        val targets = listOf("fr", "jp", "us", "br", "ca", "de").map { CountryBank.byCode.getValue(it) }
        val blacklist = setOf("jp", "us")
        for (mode in GameMode.values()) {
            for (order in CollectionOrder.values()) {
                for (seed in 1..15) {
                    val quiz = QuizEngine.buildCollectionQuiz(mode, targets, order, Random(seed), blacklist = blacklist)
                    assertEquals(setOf("fr", "br", "ca", "de"), quiz.map { it.country.code }.toSet())
                    quiz.forEach { q ->
                        assertEquals(4, q.options.size)
                        assertEquals(4, q.options.map { mode.answerKey(it) }.distinct().size)
                        assertTrue("no blacklisted options", q.options.none { it.code in blacklist })
                    }
                }
            }
        }
    }

    @Test
    fun singleCollectionTargetStillFillsDistractorsWithoutBlacklistMembers() {
        val target = listOf(CountryBank.byCode.getValue("kr"))
        val blacklist = setOf("jp", "cn", "fr", "us", "de", "br", "ca", "ru", "in", "au")
        for (mode in GameMode.values()) {
            for (seed in 1..20) {
                val quiz = QuizEngine.buildCollectionQuiz(mode, target, CollectionOrder.RANDOM, Random(seed), blacklist = blacklist)
                assertEquals(1, quiz.size)
                val q = quiz.first()
                assertEquals("kr", q.correct.code)
                assertEquals(4, q.options.size)
                assertEquals(4, q.options.map { mode.answerKey(it) }.distinct().size)
                assertTrue("fallback distractors exclude blacklist", q.options.none { it.code in blacklist })
            }
        }
    }

    @Test
    fun collectionQuizThrowsWhenTargetsAllBlacklistedOrFewerThanFourOverall() {
        val targets = listOf("fr", "jp").map { CountryBank.byCode.getValue(it) }
        try {
            QuizEngine.buildCollectionQuiz(
                GameMode.FLAG_TO_COUNTRY, targets, CollectionOrder.RANDOM, Random(1),
                blacklist = setOf("fr", "jp")
            )
            fail("all targets blacklisted should throw")
        } catch (e: NotEnoughCountriesException) {
            assertEquals(0, e.available)
        }

        // 대상 fr 하나만 남았는데, 보충할 수 있는 나라까지 합쳐 2개국뿐이면 시작할 수 없다.
        val tinyFallback = listOf("fr", "jp", "cn").map { CountryBank.byCode.getValue(it) }
        try {
            QuizEngine.buildCollectionQuiz(
                GameMode.FLAG_TO_COUNTRY, listOf(tinyFallback[0]), CollectionOrder.RANDOM, Random(1),
                fallbackPool = tinyFallback,
                blacklist = setOf("jp")
            )
            fail("fewer than 4 overall should throw")
        } catch (e: NotEnoughCountriesException) {
            assertEquals(2, e.available)
        }
    }

    // ------------------------------------------------------------ 지구본 퀴즈 제외

    @Test
    fun globeRegionQuizExcludesBlacklistedCountriesFromTargetsAndOptions() {
        val subCode = "eastern-asia"
        val pool = GlobeRegions.countriesIn(subCode)
        val blacklist = pool.take(2).map { it.code }.toSet()
        assertEquals(4, GlobeQuizEngine.eligibleSubregionCountries(subCode, blacklist).size)
        for (seed in 1..20) {
            val run = GlobeQuizEngine.buildRegionRun(subCode, Random(seed), blacklist = blacklist)
            assertEquals(4, run.total)
            run.questions.forEach { q ->
                val cq = q as GlobeQuestion.CountryQ
                assertFalse("globe target not blacklisted", cq.country.code in blacklist)
                assertEquals(4, cq.countryOptions.size)
                assertEquals(4, cq.countryOptions.map { it.ko }.distinct().size)
                assertTrue("globe options exclude blacklist", cq.countryOptions.none { it.code in blacklist })
                assertEquals(cq.country.code, cq.countryOptions[cq.answerIndex].code)
            }
        }
    }

    @Test
    fun globeRegionQuizThrowsWhenSubregionFullyBlacklisted() {
        val subCode = "polynesia"
        val allBlack = GlobeRegions.codesIn(subCode).toSet()
        assertEquals(0, GlobeQuizEngine.eligibleSubregionCountries(subCode, allBlack).size)
        try {
            GlobeQuizEngine.buildRegionRun(subCode, Random(1), blacklist = allBlack)
            fail("fully blacklisted subregion should throw")
        } catch (e: NotEnoughCountriesException) {
            assertEquals(0, e.available)
        }

        // 한 나라만 남아도 대륙/전체에서 검은 나라를 뺀 보기로 4지선다가 만들어진다.
        val one = allBlack - GlobeRegions.codesIn(subCode).first()
        val run = GlobeQuizEngine.buildRegionRun(subCode, Random(2), blacklist = one)
        assertEquals(1, run.total)
        val cq = run.questions.single() as GlobeQuestion.CountryQ
        assertFalse(cq.country.code in one)
        assertEquals(4, cq.countryOptions.size)
        assertTrue(cq.countryOptions.none { it.code in one })
    }

    @Test
    fun globeRandomQuizNeverPicksFullyBlacklistedContinentOrBlacklistedCountries() {
        val excludedContinent = "oceania"
        val oceaniaBlack = GlobeRegions.codesInContinent(excludedContinent).toSet()
        val continents = GlobeQuizEngine.eligibleContinents(oceaniaBlack).map { it.id }.toSet()
        assertFalse(excludedContinent in continents)
        assertEquals(5, continents.size)

        val picked = mutableSetOf<String>()
        for (seed in 1..40) {
            val run = GlobeQuizEngine.buildRandomRun(Random(seed), blacklist = oceaniaBlack)
            assertTrue(run.continentId != excludedContinent)
            picked += run.continentId!!
            val first = run.questions.first() as GlobeQuestion.ContinentQ
            assertEquals(run.continentId, first.continent.id)
            val countryQs = run.questions.drop(1).map { it as GlobeQuestion.CountryQ }
            val eligibleInContinent = GlobeRegions.countriesInContinent(run.continentId!!).count { it.code !in oceaniaBlack }
            assertEquals(minOf(10, eligibleInContinent), countryQs.size)
            countryQs.forEach { cq ->
                assertFalse(cq.country.code in oceaniaBlack)
                assertEquals(4, cq.countryOptions.size)
                assertTrue(cq.countryOptions.none { it.code in oceaniaBlack })
                assertEquals(4, cq.countryOptions.map { it.ko }.distinct().size)
            }
        }
        assertTrue("other continents still picked", picked.isNotEmpty())

        // 대륙 하나를 전부 정복한 문제로 만들고 그 대륙을 직접 고르면 예외.
        val europeBlack = GlobeRegions.codesInContinent("europe").toSet()
        try {
            GlobeQuizEngine.buildRandomRun(GlobeRegions.continent("europe")!!, Random(1), blacklist = europeBlack)
            fail("fully blacklisted continent should throw")
        } catch (e: NotEnoughCountriesException) {
            assertEquals(0, e.available)
        }
    }
}
