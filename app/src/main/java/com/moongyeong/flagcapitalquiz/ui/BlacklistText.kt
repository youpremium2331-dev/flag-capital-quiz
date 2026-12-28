package com.moongyeong.flagcapitalquiz.ui

/**
 * v0.5.0 '정복한 문제'(완벽하게 외운 나라 · 내부 이름 blacklist) 문구를 한곳에 모아 둔다.
 * 이름이 바뀌면 이 객체의 문자열만 고치면 앱의 모든 안내 문구가 함께 바뀐다.
 */
object BlacklistText {
    const val NAME = "정복한 문제"
    const val HOME_TITLE = "정복한 문제"
    const val LIST_TITLE = "🖤 정복한 문제"

    /** 문제 화면 별 버튼의 접근성 설명. 누르기 전(표시)과 누른 뒤(해제). */
    const val STAR_DESC_MARK = "정복한 문제로 표시"
    const val STAR_DESC_UNMARK = "정복 해제"
    const val LIST_STAR_DESC = "정복 해제"

    const val CODEX_BADGE = "🖤 정복한 문제 · 퀴즈에서 제외됨"
    const val LEVEL_ALL_DONE = "정복한 문제만 남았어요"

    const val EMPTY_TITLE = "아직 정복한 문제가 없어요."
    const val EMPTY_BODY = "문제 화면 오른쪽 위의 검은 별을 눌러\n완벽하게 외운 나라를 정복한 문제로\n표시해 보세요."
    const val INTRO = "정복한 문제로 표시한 나라는 모든 퀴즈에서 빠져요.\n별을 누르면 다시 퀴즈에 나와요."

    const val BLOCKED_TITLE_ALL = "정복한 문제만 남았어요"
    const val BLOCKED_TITLE_UNDER_FOUR = "퀴즈를 시작할 수 없어요"

    fun homeSubtitleEmpty(): String = "완벽하게 외운 나라는 정복한 문제로 표시해 퀴즈에서 빼요"
    fun countLabel(count: Int): String = "정복한 문제 ${count}개국"
    fun starDescription(marked: Boolean): String = if (marked) STAR_DESC_UNMARK else STAR_DESC_MARK
    fun levelUnderFour(available: Int): String = "정복한 문제를 빼면 ${available}개국뿐이에요 (4개국 미만)"
    fun levelExcluded(blacklistedCount: Int): String = "정복한 문제 ${blacklistedCount}개국 제외"
    fun blockedMessageAll(): String =
        "여기 있는 나라는 모두 정복한 문제로 표시했어요.\n정복한 문제 목록에서 별을 누르면 다시 출제돼요."
    fun blockedMessageUnderFour(available: Int): String =
        "정복한 문제를 빼면 출제 가능한 나라가 ${available}개국뿐이라\n4지선다 문제를 만들 수 없어요."
}
