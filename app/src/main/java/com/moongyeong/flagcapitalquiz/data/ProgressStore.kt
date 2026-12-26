package com.moongyeong.flagcapitalquiz.data

import android.content.Context
import android.content.SharedPreferences

/**
 * 즐겨찾기·오답 노트·연속 정답 콤보를 담는 순수 상태.
 * 저장과 분리해 두어 JVM 단위 테스트로 규칙을 검사한다.
 *
 * - [favorites], [wrongNotes] 는 나라 코드(두 글자 소문자)를 모은 순서 있는 목록이다.
 * - [combo] 는 연속 정답 수. 정답이면 +1, 오답일 때만 0으로 돌아간다.
 */
data class StudyState(
    val favorites: List<String> = emptyList(),
    val wrongNotes: List<String> = emptyList(),
    val combo: Int = 0
) {
    fun isFavorite(code: String): Boolean = code in favorites

    /** 즐겨찾기에 없으면 맨 뒤에 추가한다(순서 유지). */
    fun withFavorite(code: String): StudyState =
        if (code in favorites) this else copy(favorites = favorites + code)

    fun withoutFavorite(code: String): StudyState =
        if (code !in favorites) this else copy(favorites = favorites - code)

    /** 오답 노트에 없으면 맨 뒤에 추가하고, 이미 있으면 그대로 둔다. */
    fun withWrongNote(code: String): StudyState =
        if (code in wrongNotes) this else copy(wrongNotes = wrongNotes + code)

    fun withoutWrongNote(code: String): StudyState =
        if (code !in wrongNotes) this else copy(wrongNotes = wrongNotes - code)

    /**
     * 답 하나를 반영한다.
     * - 정답: 콤보 +1. [removeWrongOnCorrect] 가 참(오답 노트 퀴즈)이면 오답 노트에서 뺀다.
     * - 오답: 콤보 0, 오답 노트에 추가(이미 있으면 유지).
     */
    fun recordAnswer(code: String, correct: Boolean, removeWrongOnCorrect: Boolean = false): StudyState =
        if (correct) {
            val next = copy(combo = combo + 1)
            if (removeWrongOnCorrect) next.withoutWrongNote(code) else next
        } else {
            copy(combo = 0).withWrongNote(code)
        }

    /**
     * 나라가 아닌 문제(지구본 랜덤 퀴즈의 대륙 맞히기)의 정답/오답을 콤보에만 반영한다.
     * 정답이면 +1, 오답일 때만 0으로 돌아간다. 오답 노트는 그대로 둔다.
     */
    fun recordCombo(correct: Boolean): StudyState =
        if (correct) copy(combo = combo + 1) else copy(combo = 0)
}

/**
 * [StudyState] 를 SharedPreferences 에 영구 저장한다.
 * 코드가 두 글자 소문자라 쉼표로 이어 붙여 저장해도 안전하고 추가한 순서도 그대로 남는다.
 */
class ProgressStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    var state: StudyState
        get() = StudyState(
            favorites = decode(prefs.getString(KEY_FAVORITES, "")),
            wrongNotes = decode(prefs.getString(KEY_WRONG_NOTES, "")),
            combo = prefs.getInt(KEY_COMBO, 0).coerceAtLeast(0)
        )
        set(value) {
            prefs.edit()
                .putString(KEY_FAVORITES, encode(value.favorites))
                .putString(KEY_WRONG_NOTES, encode(value.wrongNotes))
                .putInt(KEY_COMBO, value.combo)
                .apply()
        }

    val favorites: List<String> get() = state.favorites
    val wrongNotes: List<String> get() = state.wrongNotes
    val combo: Int get() = state.combo

    fun favoriteCountries(): List<Country> = favorites.mapNotNull { CountryBank.byCode[it] }
    fun wrongCountries(): List<Country> = wrongNotes.mapNotNull { CountryBank.byCode[it] }

    fun isFavorite(code: String): Boolean = state.isFavorite(code)

    fun addFavorite(code: String) {
        if (CountryBank.byCode.containsKey(code)) state = state.withFavorite(code)
    }

    fun removeFavorite(code: String) {
        state = state.withoutFavorite(code)
    }

    /** 답 하나를 저장하고 새 콤보 값을 돌려준다. */
    fun recordAnswer(code: String, correct: Boolean, removeWrongOnCorrect: Boolean = false): Int {
        val next = state.recordAnswer(code, correct, removeWrongOnCorrect)
        state = next
        return next.combo
    }

    /** 대륙 맞히기처럼 나라 코드가 없는 문제의 정답/오답을 콤보에 반영하고 새 콤보 값을 돌려준다. */
    fun recordCombo(correct: Boolean): Int {
        val next = state.recordCombo(correct)
        state = next
        return next.combo
    }

    companion object {
        const val PREFS_NAME = "study_progress"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_WRONG_NOTES = "wrong_notes"
        private const val KEY_COMBO = "combo"

        fun encode(codes: List<String>): String =
            codes.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().joinToString(",")

        fun decode(raw: String?): List<String> =
            if (raw.isNullOrBlank()) emptyList()
            else raw.split(',').map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
    }
}
