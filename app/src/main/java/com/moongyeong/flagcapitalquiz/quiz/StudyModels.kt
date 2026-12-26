package com.moongyeong.flagcapitalquiz.quiz

/** 즐겨찾기·오답 노트 퀴즈의 출제 순서. */
enum class CollectionOrder(val label: String) {
    /** 매번 무작위로 섞는다. */
    RANDOM("랜덤"),

    /** 모아 둔(저장한) 순서 그대로 낸다. */
    SEQUENTIAL("순서대로")
}

/** 모아 둔 나라만으로 푸는 두 가지 퀴즈 범위. */
enum class QuizCollection(val label: String, val title: String, val icon: String) {
    FAVORITES("즐겨찾기", "즐겨찾기 퀴즈", "⭐"),
    WRONG_NOTES("오답 노트", "오답 노트 퀴즈", "📝")
}

/** 연속 정답 콤보의 마일스톤 멘트(사용자가 정한 정확한 기준). */
object Combo {
    const val MILESTONE_15 = 15
    const val MILESTONE_30 = 30
    const val MILESTONE_50 = 50

    /** 정확히 15·30·50연속일 때만 축하 멘트를 준다. 그 밖에는 null. */
    fun milestoneMessage(combo: Int): String? = when (combo) {
        MILESTONE_15 -> "대단해요!"
        MILESTONE_30 -> "훈륭해요!"
        MILESTONE_50 -> "천재신가요?"
        else -> null
    }

    /** 퀴즈 화면 상단에 보여 주는 연속 정답 문구. */
    fun label(combo: Int): String = if (combo > 0) "🔥 ${combo}연속 정답!" else "🔥 0연속 정답"
}
