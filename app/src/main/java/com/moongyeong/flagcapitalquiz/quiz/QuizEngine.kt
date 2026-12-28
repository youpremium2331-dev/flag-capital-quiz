package com.moongyeong.flagcapitalquiz.quiz

import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.CountryBank
import kotlin.random.Random

/** 게임 모드 3가지. */
enum class GameMode(
    val title: String,
    val icon: String,
    val description: String,
    val prompt: String
) {
    /** 국기만 보이고 4지선다로 나라 이름을 맞힌다. */
    FLAG_TO_COUNTRY("국기 맞추기", "🚩", "국기를 보고 나라 이름 맞히기", "이 국기는 어느 나라일까요?"),

    /** 나라 이름만 보이고 4지선다로 국기를 맞힌다. */
    COUNTRY_TO_FLAG("나라 이름 맞추기", "🌍", "나라 이름을 보고 국기 맞히기", "이 나라는 어느 국기일까요?"),

    /** 나라 이름과 국기가 둘 다 보이고 4지선다로 수도 이름을 맞힌다. */
    FLAG_TO_CAPITAL("수도 맞추기", "🏛️", "국기와 나라를 보고 수도 맞히기", "이 나라의 수도는 어디일까요?");

    /** 보기 하나에 적히는 글자. 국기 맞추기(나라 이름 → 국기) 모드는 국기를 그리므로 null. */
    fun optionText(country: Country): String? = when (this) {
        FLAG_TO_COUNTRY -> country.ko
        COUNTRY_TO_FLAG -> null
        FLAG_TO_CAPITAL -> country.capitalKo
    }

    /** 정답·오답을 구분하는 데 쓰는 값. 같은 단계 안에서 겹치지 않는다. */
    fun answerKey(country: Country): String = when (this) {
        FLAG_TO_COUNTRY -> country.ko
        COUNTRY_TO_FLAG -> country.code
        FLAG_TO_CAPITAL -> country.capitalKo
    }
}

/** 문제 하나. [options] 는 4개이고 [answerIndex] 가 정답이다. */
data class Question(
    val country: Country,
    val options: List<Country>,
    val answerIndex: Int
) {
    val correct: Country get() = options[answerIndex]
}

/** 출제 가능한 나라가 4개국 미만이라 4지선다 문제를 만들 수 없을 때. */
class NotEnoughCountriesException(
    val available: Int,
    message: String = "not enough countries for a quiz: $available"
) : IllegalArgumentException(message)

/**
 * 문제 만들기. Android 클래스에 의존하지 않아 JVM 단위 테스트가 가능하다.
 * - 한 판에 [QUESTION_COUNT]문제, 같은 판에서 같은 나라는 두 번 나오지 않는다.
 * - 오답 보기 3개는 **같은 단계**의 다른 나라에서 뽑는다(수도 모드에서는 다른 나라의 수도).
 * - [blacklist] 에 있는 나라('정복한 문제')는 정답 후보에서도, 오답 보기에서도 빠진다.
 * - 보기 순서는 섞는다.
 */
object QuizEngine {
    const val QUESTION_COUNT = CountryBank.QUESTION_COUNT
    const val OPTION_COUNT = CountryBank.OPTION_COUNT

    /** [blacklist] 를 뺀 목록. 비어 있으면 원래 목록을 그대로 돌려준다. */
    fun filterBlacklist(countries: List<Country>, blacklist: Set<String>): List<Country> =
        if (blacklist.isEmpty()) countries else countries.filter { it.code !in blacklist }

    /** 한 단계에서 [blacklist] 를 빼고 출제할 수 있는 나라들. */
    fun eligibleCountries(level: Int, blacklist: Set<String> = emptySet()): List<Country> =
        filterBlacklist(CountryBank.level(level), blacklist)

    fun buildQuiz(
        mode: GameMode,
        level: Int,
        random: Random,
        count: Int = QUESTION_COUNT,
        blacklist: Set<String> = emptySet()
    ): List<Question> {
        val pool = eligibleCountries(level, blacklist)
        if (pool.size < OPTION_COUNT) throw NotEnoughCountriesException(pool.size)
        val targets = pool.shuffled(random).take(minOf(count, pool.size))
        return targets.map { buildQuestion(mode, it, pool, random, blacklist) }
    }

    fun buildQuestion(
        mode: GameMode,
        target: Country,
        pool: List<Country>,
        random: Random,
        blacklist: Set<String> = emptySet()
    ): Question {
        val correctKey = mode.answerKey(target)
        val distractors = pool
            .filter { it.code != target.code && it.code !in blacklist }
            .filter { mode.answerKey(it) != correctKey }
            .distinctBy { mode.answerKey(it) }
            .shuffled(random)
            .take(OPTION_COUNT - 1)
        check(distractors.size == OPTION_COUNT - 1) {
            "not enough distractors for ${target.code} in level ${target.level}"
        }
        return questionFrom(target, distractors, random)
    }

    /**
     * 즐겨찾기·오답 노트처럼 모아 둔 나라만으로 한 판을 만든다.
     * - [order] 가 순서대로면 [targets] 에 담긴 순서 그대로, 랜덤이면 섞어서 낸다.
     * - 한 판은 최대 [count]문제(모아 둔 나라가 그보다 적으면 전부).
     * - [blacklist] 에 있는 나라는 정답 후보에서도, 오답 보기에서도 빠진다.
     * - 오답 보기는 먼저 [targets] 안에서 뽑고, 4개 미만이라 모자라면 [fallbackPool](전체 197개국)에서
     *   같은 정답 표기가 겹치지 않는 나라로 채운다.
     * - 정복한 문제를 빼고 출제 가능한 나라가 4개국 미만이면 [NotEnoughCountriesException].
     */
    fun buildCollectionQuiz(
        mode: GameMode,
        targets: List<Country>,
        order: CollectionOrder,
        random: Random,
        fallbackPool: List<Country> = CountryBank.countries,
        count: Int = QUESTION_COUNT,
        blacklist: Set<String> = emptySet()
    ): List<Question> {
        val eligible = filterBlacklist(targets, blacklist)
        if (eligible.isEmpty()) throw NotEnoughCountriesException(0)
        val fallback = filterBlacklist(fallbackPool, blacklist)
        val available = (eligible + fallback).distinctBy { it.code }.size
        if (available < OPTION_COUNT) throw NotEnoughCountriesException(available)
        val ordered = when (order) {
            CollectionOrder.SEQUENTIAL -> eligible
            CollectionOrder.RANDOM -> eligible.shuffled(random)
        }
        return ordered
            .take(minOf(count, ordered.size))
            .map { buildCollectionQuestion(mode, it, eligible, fallback, random, blacklist) }
    }

    /** 모아 둔 목록 [collection] 에서 오답 보기를 채우고, 모자라면 [fallbackPool] 에서 보충한다. */
    fun buildCollectionQuestion(
        mode: GameMode,
        target: Country,
        collection: List<Country>,
        fallbackPool: List<Country>,
        random: Random,
        blacklist: Set<String> = emptySet()
    ): Question {
        val usedKeys = mutableSetOf(mode.answerKey(target))
        val distractors = mutableListOf<Country>()
        fun fillFrom(pool: List<Country>) {
            for (c in pool.shuffled(random)) {
                if (distractors.size >= OPTION_COUNT - 1) return
                if (c.code == target.code) continue
                if (c.code in blacklist) continue
                if (usedKeys.add(mode.answerKey(c))) distractors += c
            }
        }
        fillFrom(collection)
        if (distractors.size < OPTION_COUNT - 1) fillFrom(fallbackPool)
        check(distractors.size == OPTION_COUNT - 1) {
            "not enough distractors for ${target.code} in collection"
        }
        return questionFrom(target, distractors, random)
    }

    private fun questionFrom(target: Country, distractors: List<Country>, random: Random): Question {
        val options = (listOf(target) + distractors).shuffled(random)
        return Question(
            country = target,
            options = options,
            answerIndex = options.indexOfFirst { it.code == target.code }
        )
    }
}

/** 한 판의 진행 상태와 채점. */
class QuizRun(
    val mode: GameMode,
    val level: Int,
    val questions: List<Question>,
    /** null 이면 난이도 퀴즈, 값이 있으면 즐겨찾기·오답 노트 퀴즈. */
    val collection: QuizCollection? = null
) {
    /** 문제 화면·결과 화면에 붙는 범위 이름. 난이도 퀴즈는 "3단계", 모음 퀴즈는 "즐겨찾기" 등. */
    val scopeLabel: String get() = collection?.label ?: "${level}단계"

    private val chosen = IntArray(questions.size) { -1 }

    var current: Int = 0
        private set

    val total: Int get() = questions.size
    val question: Question get() = questions[current]
    val chosenIndex: Int get() = chosen[current]
    val answered: Boolean get() = chosen[current] >= 0
    val isLast: Boolean get() = current == questions.lastIndex
    val finished: Boolean get() = chosen.all { it >= 0 }

    val score: Int get() = chosen.indices.count { chosen[it] == questions[it].answerIndex }

    /** 틀린 문제와 내가 고른 보기 번호. */
    val wrongAnswers: List<Pair<Question, Int>>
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
