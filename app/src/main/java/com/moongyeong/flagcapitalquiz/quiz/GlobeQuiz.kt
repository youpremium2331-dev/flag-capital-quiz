package com.moongyeong.flagcapitalquiz.quiz

import com.moongyeong.flagcapitalquiz.data.ContinentInfo
import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import kotlin.random.Random

/** 지구본 퀴즈의 문제 하나: 대륙 맞히기 또는 강조된 나라 이름 맞히기. */
sealed class GlobeQuestion {
    abstract val options: List<Any>
    abstract val answerIndex: Int

    data class ContinentQ(
        val continent: ContinentInfo,
        val continentOptions: List<ContinentInfo>,
        override val answerIndex: Int
    ) : GlobeQuestion() {
        override val options: List<Any> get() = continentOptions
    }

    data class CountryQ(
        val country: Country,
        val countryOptions: List<Country>,
        override val answerIndex: Int
    ) : GlobeQuestion() {
        override val options: List<Any> get() = countryOptions
    }
}

enum class GlobeQuizKind { REGION, RANDOM }

/**
 * 지구본 퀴즈의 문제 만들기와 진행 상태. Android 클래스에 의존하지 않아 JVM 단위 테스트가 가능하다.
 *
 * - 진입 방법 1(대륙 → 세부 지역 → 퀴즈): 그 세부 지역 나라들에서 최대 10문제.
 *   오답 보기는 같은 세부 지역 → 같은 대륙 → 전체 197개국 순으로 채운다.
 * - 진입 방법 2(랜덤 퀴즈): 대륙 모양을 보고 대륙 이름을 먼저 맞힌 뒤(6지선다),
 *   그 대륙 나라들에서 최대 10문제를 이어서 낸다. 오답 보기는 그 대륙에서 채운다.
 * - [blacklist]('정복한 문제')에 있는 나라는 정답 후보에서도, 오답 보기에서도 빠진다.
 *   랜덤 퀴즈는 정복한 문제만 남아 나라가 없는 대륙을 고르지 않는다.
 */
object GlobeQuizEngine {
    const val COUNTRY_QUESTION_COUNT = 10
    const val OPTION_COUNT = CountryBank.OPTION_COUNT

    fun eligibleSubregionCountries(subregionId: String, blacklist: Set<String> = emptySet()): List<Country> =
        QuizEngine.filterBlacklist(GlobeRegions.countriesIn(subregionId), blacklist)

    /** [blacklist] 를 빼고도 나라가 하나 이상 남는 대륙들. */
    fun eligibleContinents(blacklist: Set<String> = emptySet()): List<ContinentInfo> =
        if (blacklist.isEmpty()) GlobeRegions.continents
        else GlobeRegions.continents.filter { cont ->
            GlobeRegions.countriesInContinent(cont.id).any { it.code !in blacklist }
        }

    fun buildRegionRun(
        subregionId: String,
        random: Random,
        count: Int = COUNTRY_QUESTION_COUNT,
        blacklist: Set<String> = emptySet()
    ): GlobeQuizRun {
        val sub = GlobeRegions.subregion(subregionId)
        requireNotNull(sub) { "unknown subregion $subregionId" }
        val pool = eligibleSubregionCountries(subregionId, blacklist)
        if (pool.isEmpty()) throw NotEnoughCountriesException(0)
        val continentPool = QuizEngine.filterBlacklist(GlobeRegions.countriesInContinent(sub.continentId), blacklist)
        val allPool = QuizEngine.filterBlacklist(CountryBank.countries, blacklist)
        if (allPool.size < OPTION_COUNT) throw NotEnoughCountriesException(allPool.size)
        val targets = pool.shuffled(random).take(minOf(count, pool.size))
        val questions = targets.map {
            countryQuestion(it, pool, continentPool, allPool, random, blacklist)
        }
        return GlobeQuizRun(
            kind = GlobeQuizKind.REGION,
            subregionId = subregionId,
            continentId = sub.continentId,
            questions = questions
        )
    }

    fun buildRandomRun(
        random: Random,
        count: Int = COUNTRY_QUESTION_COUNT,
        blacklist: Set<String> = emptySet()
    ): GlobeQuizRun {
        val continents = eligibleContinents(blacklist)
        if (continents.isEmpty()) throw NotEnoughCountriesException(0)
        val continent = continents.random(random)
        return buildRandomRun(continent, random, count, blacklist)
    }

    fun buildRandomRun(
        continent: ContinentInfo,
        random: Random,
        count: Int = COUNTRY_QUESTION_COUNT,
        blacklist: Set<String> = emptySet()
    ): GlobeQuizRun {
        val continentOptions = GlobeRegions.continents.shuffled(random)
        val cq = GlobeQuestion.ContinentQ(
            continent = continent,
            continentOptions = continentOptions,
            answerIndex = continentOptions.indexOfFirst { it.id == continent.id }
        )
        val pool = QuizEngine.filterBlacklist(GlobeRegions.countriesInContinent(continent.id), blacklist)
        val allPool = QuizEngine.filterBlacklist(CountryBank.countries, blacklist)
        if (pool.isEmpty()) throw NotEnoughCountriesException(0)
        if (allPool.size < OPTION_COUNT) throw NotEnoughCountriesException(allPool.size)
        val targets = pool.shuffled(random).take(minOf(count, pool.size))
        val questions = ArrayList<GlobeQuestion>(1 + targets.size)
        questions.add(cq)
        targets.forEach { target ->
            questions.add(countryQuestion(target, pool, pool, allPool, random, blacklist))
        }
        return GlobeQuizRun(
            kind = GlobeQuizKind.RANDOM,
            subregionId = null,
            continentId = continent.id,
            questions = questions
        )
    }

    /** [target] 이름을 4지선다로 묻는다. 오답 보기는 [primary] → [secondary] → [fallback] 순으로 채운다. */
    fun countryQuestion(
        target: Country,
        primary: List<Country>,
        secondary: List<Country>,
        fallback: List<Country>,
        random: Random,
        blacklist: Set<String> = emptySet()
    ): GlobeQuestion.CountryQ {
        val used = mutableSetOf(target.ko)
        val distractors = ArrayList<Country>(OPTION_COUNT - 1)
        fun fill(pool: List<Country>) {
            for (c in pool.shuffled(random)) {
                if (distractors.size >= OPTION_COUNT - 1) return
                if (c.code == target.code) continue
                if (c.code in blacklist) continue
                if (used.add(c.ko)) distractors.add(c)
            }
        }
        fill(primary)
        if (distractors.size < OPTION_COUNT - 1) fill(secondary)
        if (distractors.size < OPTION_COUNT - 1) fill(fallback)
        check(distractors.size == OPTION_COUNT - 1) {
            "not enough distractors for ${target.code}"
        }
        val options = (listOf(target) + distractors).shuffled(random)
        return GlobeQuestion.CountryQ(
            country = target,
            countryOptions = options,
            answerIndex = options.indexOfFirst { it.code == target.code }
        )
    }
}

/** 한 판의 진행 상태와 채점. */
class GlobeQuizRun(
    val kind: GlobeQuizKind,
    /** REGION 퀴즈일 때 세부 지역 id */
    val subregionId: String?,
    /** 이 판의 대륙 id (REGION 이면 세부 지역의 대륙, RANDOM 이면 맞힐 대륙) */
    val continentId: String?,
    val questions: List<GlobeQuestion>
) {
    private val chosen = IntArray(questions.size) { -1 }

    var current: Int = 0
        private set

    val total: Int get() = questions.size
    val question: GlobeQuestion get() = questions[current]
    val chosenIndex: Int get() = chosen[current]
    val answered: Boolean get() = chosen[current] >= 0
    val isLast: Boolean get() = current == questions.lastIndex
    val finished: Boolean get() = chosen.all { it >= 0 }

    val score: Int get() = chosen.indices.count { chosen[it] == questions[it].answerIndex }

    val wrongAnswers: List<Pair<GlobeQuestion, Int>>
        get() = chosen.indices
            .filter { chosen[it] >= 0 && chosen[it] != questions[it].answerIndex }
            .map { questions[it] to chosen[it] }

    /** 답을 고른다. 이미 답했거나 보기 범위 밖이면 null. 맞히면 true, 틀리면 false. */
    fun choose(option: Int): Boolean? {
        if (answered) return null
        if (option !in question.options.indices) return null
        chosen[current] = option
        return option == question.answerIndex
    }

    /** 다음 문제로 넘어간다. 마지막 문제였으면 false. */
    fun advance(): Boolean {
        if (!answered || isLast) return false
        current++
        return true
    }
}
