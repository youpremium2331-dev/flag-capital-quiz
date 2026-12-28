package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.levelInfo
import com.moongyeong.flagcapitalquiz.quiz.Combo
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.Question
import com.moongyeong.flagcapitalquiz.quiz.QuizRun

/** 난이도 퀴즈 화면(모드 선택 · 난이도 선택 · 문제 · 결과)을 코드로 그린다. */
object Screens {

    private enum class OptionState { NORMAL, CORRECT, WRONG, DIMMED }

    // ------------------------------------------------------------ 모드 선택

    fun home(
        context: Context,
        favoriteCount: Int = 0,
        wrongCount: Int = 0,
        onFavorites: () -> Unit = {},
        onWrongNotes: () -> Unit = {},
        onCodex: () -> Unit = {},
        onGlobe: () -> Unit = {},
        blacklistCount: Int = 0,
        onBlacklist: () -> Unit = {},
        onMode: (GameMode) -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(Ui.spacing(context, 14f))
        col.addView(Ui.text(context, "국기·수도 퀴즈", 30f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(context, "197개국 국기와 수도, 한 판에 10문제", 14f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 22f))
            }
        )

        GameMode.values().forEach { mode ->
            val card = Ui.card(context, 18f, 18f).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { onMode(mode) }
            }
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(
                Ui.text(context, mode.icon, 34f, Ui.TEXT, gravity = Gravity.CENTER).apply {
                    setPadding(0, 0, Ui.dp(context, 14f), 0)
                }
            )
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(Ui.text(context, mode.title, 21f, Ui.TEXT, bold = true))
            texts.addView(
                Ui.text(context, mode.description, 14f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 3f), 0, 0)
                }
            )
            row.addView(texts)
            row.addView(Ui.text(context, "›", 28f, Ui.MUTED, gravity = Gravity.CENTER))
            card.addView(row)
            col.addView(card)
            col.addView(Ui.spacing(context, 12f))
        }

        // v0.3.0: 3D 지구본 메뉴
        col.addView(globeCard(context, onGlobe))
        col.addView(Ui.spacing(context, 16f))

        // 내 학습: 즐겨찾기 모음 · 오답 노트 · 도감
        col.addView(Ui.text(context, "내 학습", 16f, Ui.ACCENT, bold = true).apply {
            setPadding(0, 0, 0, Ui.dp(context, 10f))
        })
        col.addView(
            studyCard(
                context,
                icon = "⭐",
                title = "즐겨찾기 모음",
                subtitle = if (favoriteCount > 0) "저장한 나라 ${favoriteCount}개국" else "문제 화면의 ☆로 나라를 모아 보세요",
                onClick = onFavorites
            )
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            studyCard(
                context,
                icon = "📝",
                title = "오답 노트",
                subtitle = if (wrongCount > 0) "틀린 나라 ${wrongCount}개국" else "틀린 나라가 여기에 쌓여요",
                onClick = onWrongNotes
            )
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            studyCard(
                context,
                icon = "🖤",
                title = BlacklistText.HOME_TITLE,
                subtitle = if (blacklistCount > 0) BlacklistText.countLabel(blacklistCount)
                else BlacklistText.homeSubtitleEmpty(),
                onClick = onBlacklist
            )
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            studyCard(
                context,
                icon = "📖",
                title = "도감",
                subtitle = "197개국 국기·이름·수도를 한눈에",
                onClick = onCodex
            )
        )
        col.addView(Ui.spacing(context, 14f))

        col.addView(
            Ui.text(
                context,
                "난이도 6단계 · 초급부터 최고 난이도까지\n인터넷·광고·권한 없이 오프라인으로 동작해요",
                12f,
                Ui.MUTED,
                gravity = Gravity.CENTER
            ).apply { setPadding(0, Ui.dp(context, 12f), 0, 0) }
        )
    }

    /** 홈의 지구본 메뉴 카드(강조 테두리). */
    private fun globeCard(context: Context, onClick: () -> Unit): LinearLayout {
        val card = Ui.card(context, 16f, 15f).apply {
            background = Ui.rounded(Ui.CARD, 16f, context, Ui.ACCENT, 1.5f)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(
            Ui.text(context, "🌍", 28f, Ui.TEXT, gravity = Gravity.CENTER).apply {
                setPadding(0, 0, Ui.dp(context, 12f), 0)
            }
        )
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(Ui.text(context, "지구본", 19f, Ui.TEXT, bold = true))
        texts.addView(
            Ui.text(context, "지구본 돌리기 · 대륙·지역 퀴즈 · 랜덤 퀴즈", 12.5f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 2f), 0, 0)
            }
        )
        row.addView(texts)
        row.addView(Ui.text(context, "›", 26f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(row)
        return card
    }

    private fun studyCard(
        context: Context,
        icon: String,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): LinearLayout {
        val card = Ui.card(context, 16f, 14f).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(
            Ui.text(context, icon, 26f, Ui.TEXT, gravity = Gravity.CENTER).apply {
                setPadding(0, 0, Ui.dp(context, 12f), 0)
            }
        )
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(Ui.text(context, title, 18f, Ui.TEXT, bold = true))
        texts.addView(
            Ui.text(context, subtitle, 13f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 2f), 0, 0)
            }
        )
        row.addView(texts)
        row.addView(Ui.text(context, "›", 26f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(row)
        return card
    }

    // ------------------------------------------------------------ 난이도 선택

    fun level(
        context: Context,
        mode: GameMode,
        onLevel: (Int) -> Unit,
        onBack: () -> Unit,
        blacklist: Set<String> = emptySet()
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(backLink(context, "← 모드 선택", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "${mode.icon} ${mode.title}", 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(context, mode.description, 14f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 20f))
            }
        )
        col.addView(Ui.text(context, "난이도를 고르세요", 16f, Ui.ACCENT, bold = true).apply {
            setPadding(0, 0, 0, Ui.dp(context, 10f))
        })

        for (lv in 1..CountryBank.LEVEL_COUNT) {
            val info = levelInfo(lv)
            val total = CountryBank.level(lv).size
            val remaining = CountryBank.level(lv).count { it.code !in blacklist }
            val excluded = total - remaining
            val card = Ui.card(context, 16f, 15f).apply {
                isClickable = true
                isFocusable = true
                if (remaining < CountryBank.OPTION_COUNT) alpha = 0.6f
                setOnClickListener { onLevel(lv) }
            }
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(
                Ui.text(context, "${lv}단계", 20f, Ui.ACCENT, bold = true).apply {
                    minWidth = Ui.dp(context, 64f)
                }
            )
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(Ui.text(context, info.name, 17f, Ui.TEXT, bold = true))
            texts.addView(
                Ui.text(context, info.hint, 13f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 2f), 0, 0)
                }
            )
            if (excluded > 0) {
                val note = when {
                    remaining == 0 -> BlacklistText.LEVEL_ALL_DONE
                    remaining < CountryBank.OPTION_COUNT -> BlacklistText.levelUnderFour(remaining)
                    else -> BlacklistText.levelExcluded(excluded)
                }
                texts.addView(
                    Ui.text(
                        context,
                        note,
                        12.5f,
                        if (remaining < CountryBank.OPTION_COUNT) Ui.DANGER_TEXT else Ui.MUTED,
                        bold = remaining < CountryBank.OPTION_COUNT
                    ).apply { setPadding(0, Ui.dp(context, 3f), 0, 0) }
                )
            }
            row.addView(texts)
            row.addView(
                Ui.text(
                    context,
                    if (excluded > 0) "${remaining}/${total}개국" else "${total}개국",
                    13f,
                    if (remaining < CountryBank.OPTION_COUNT) Ui.DANGER_TEXT else Ui.MUTED,
                    gravity = Gravity.CENTER_VERTICAL
                ).apply {
                    setPadding(Ui.dp(context, 8f), 0, 0, 0)
                }
            )
            row.addView(Ui.text(context, " ›", 22f, Ui.MUTED, gravity = Gravity.CENTER))
            card.addView(row)
            col.addView(card)
            col.addView(Ui.spacing(context, 10f))
        }
    }

    private fun backLink(context: Context, label: String, onClick: () -> Unit): TextView =
        Ui.text(context, label, 14f, Ui.MUTED).apply {
            setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 6f))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    // ------------------------------------------------------------ 문제

    fun quiz(
        context: Context,
        run: QuizRun,
        onChoose: (Int) -> Unit,
        onNext: () -> Unit,
        combo: Int = 0,
        blacklisted: Boolean = false,
        onBlacklist: () -> Unit = {},
        favorite: Boolean = false,
        onFavorite: () -> Unit = {}
    ): ScrollView {
        val mode = run.mode
        val q = run.question
        val answered = run.answered

        val scroll = Ui.screen(context) { col ->
            // 머리줄
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            header.addView(Ui.text(context, "${mode.icon} ${mode.title} · ${run.scopeLabel}", 13f, Ui.MUTED))
            header.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            header.addView(Ui.text(context, "${run.current + 1} / ${run.total}", 14f, Ui.TEXT, bold = true))
            // 우상단 두 별 버튼: 왼쪽 = 정복한 문제(꽉 찬 별), 오른쪽 = 즐겨찾기(테두리 ☆/노란 ★)
            // (v0.5.1에서 경록님 피드백으로 두 별의 위치를 맞바꿨다.)
            header.addView(blacklistStar(context, blacklisted, onBlacklist))
            header.addView(
                Ui.text(context, if (favorite) "★" else "☆", 26f, if (favorite) Ui.ACCENT else Ui.MUTED, gravity = Gravity.CENTER).apply {
                    contentDescription = "즐겨찾기"
                    minWidth = Ui.dp(context, 42f)
                    minHeight = Ui.dp(context, 42f)
                    gravity = Gravity.CENTER
                    setPadding(Ui.dp(context, 2f), 0, Ui.dp(context, 8f), 0)
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        Sfx.button()
                        onFavorite()
                    }
                }
            )
            col.addView(header)
            col.addView(Ui.spacing(context, 4f))

            // 연속 정답 콤보
            val comboRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            comboRow.addView(
                Ui.text(context, Combo.label(combo), 15f, if (combo > 0) Ui.ACCENT else Ui.MUTED, bold = combo > 0)
            )
            Combo.milestoneMessage(combo)?.let { msg ->
                comboRow.addView(
                    Ui.text(context, "  🎉 $msg", 15f, Ui.ACCENT, bold = true)
                )
            }
            col.addView(comboRow)
            col.addView(Ui.spacing(context, 8f))

            // 진행 막대
            val bar = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                background = Ui.rounded(Ui.CARD2, 5f, context)
                clipToOutline = true
            }
            val done = run.current + 1
            bar.addView(View(context).apply {
                setBackgroundColor(Ui.ACCENT)
                layoutParams = LinearLayout.LayoutParams(0, Ui.dp(context, 6f), done.toFloat())
            })
            if (run.total - done > 0) {
                bar.addView(View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, Ui.dp(context, 6f), (run.total - done).toFloat())
                })
            }
            col.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(context, 6f)))
            col.addView(Ui.spacing(context, 14f))

            // 문제 카드
            val card = Ui.card(context, 16f, 16f)
            card.addView(
                Ui.text(context, mode.prompt, 14f, Ui.MUTED, gravity = Gravity.CENTER).apply {
                    setPadding(0, 0, 0, Ui.dp(context, 10f))
                }
            )
            when (mode) {
                GameMode.FLAG_TO_COUNTRY -> {
                    card.addView(Flags.box(context, q.country.code, 112f, 168f, imageHeightDp = 112f))
                }
                GameMode.COUNTRY_TO_FLAG -> {
                    card.addView(
                        Ui.text(context, q.country.ko, 42f, Ui.TEXT, bold = true, gravity = Gravity.CENTER).apply {
                            setPadding(0, Ui.dp(context, 12f), 0, Ui.dp(context, 26f))
                        }
                    )
                }
                GameMode.FLAG_TO_CAPITAL -> {
                    card.addView(Flags.box(context, q.country.code, 78f, 118f, imageHeightDp = 76f))
                    card.addView(
                        Ui.text(context, q.country.ko, 32f, Ui.TEXT, bold = true, gravity = Gravity.CENTER).apply {
                            setPadding(0, Ui.dp(context, 4f), 0, Ui.dp(context, 6f))
                        }
                    )
                }
            }
            col.addView(card)
            col.addView(Ui.spacing(context, 14f))

            // 보기
            if (mode == GameMode.COUNTRY_TO_FLAG) {
                for (rowStart in 0 until 4 step 2) {
                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                    }
                    for (i in rowStart until minOf(rowStart + 2, q.options.size)) {
                        if (i > rowStart) row.addView(View(context).apply {
                            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 10f), 1)
                        })
                        row.addView(flagOption(context, q, i, run, onChoose))
                    }
                    col.addView(row)
                    col.addView(Ui.spacing(context, 10f))
                }
            } else {
                q.options.forEachIndexed { i, country ->
                    col.addView(textOption(context, mode.optionText(country) ?: "", q, i, run, onChoose))
                    col.addView(Ui.spacing(context, 10f))
                }
            }

            // 정답 표시
            if (answered) {
                col.addView(Ui.spacing(context, 4f))
                col.addView(feedbackCard(context, run, combo))
                col.addView(Ui.spacing(context, 14f))
                col.addView(
                    Ui.actionButton(
                        context,
                        if (run.isLast) "결과 보기" else "다음 문제 →",
                        filled = true,
                        onClick = onNext
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    }
                )
            }
        }
        if (answered) {
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
        return scroll
    }

    /** 문제 화면 우상단 '정복한 문제' 별 버튼(왼쪽). 미표시 = 꽉 찬 회색 별, 표시 = 꽉 찬 네이비 별. */
    private fun blacklistStar(context: Context, marked: Boolean, onClick: () -> Unit): BlacklistStarView =
        BlacklistStarView(context).apply {
            this.marked = marked
            contentDescription = BlacklistText.starDescription(marked)
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 40f), Ui.dp(context, 42f))
            setPadding(Ui.dp(context, 4f), 0, Ui.dp(context, 4f), 0)
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }

    private fun stateOf(q: Question, i: Int, run: QuizRun): OptionState = when {
        !run.answered -> OptionState.NORMAL
        i == q.answerIndex -> OptionState.CORRECT
        i == run.chosenIndex -> OptionState.WRONG
        else -> OptionState.DIMMED
    }

    private fun optionBackground(context: Context, state: OptionState): GradientDrawable = when (state) {
        OptionState.NORMAL -> Ui.rounded(Ui.CARD2, 14f, context, Ui.BORDER, 1.5f)
        OptionState.CORRECT -> Ui.rounded(Ui.OK_BG, 14f, context, Ui.OK, 2f)
        OptionState.WRONG -> Ui.rounded(Ui.DANGER_BG, 14f, context, Ui.DANGER, 2f)
        OptionState.DIMMED -> Ui.rounded(Ui.CARD2, 14f, context, Ui.CARD_BORDER, 1f)
    }

    private fun textOption(
        context: Context,
        label: String,
        q: Question,
        i: Int,
        run: QuizRun,
        onChoose: (Int) -> Unit
    ): TextView {
        val state = stateOf(q, i, run)
        val prefix = when (state) {
            OptionState.CORRECT -> "✓ "
            OptionState.WRONG -> "✕ "
            else -> ""
        }
        val color = when (state) {
            OptionState.CORRECT -> Ui.OK
            OptionState.WRONG -> Ui.DANGER_TEXT
            OptionState.DIMMED -> Ui.MUTED
            else -> Ui.TEXT
        }
        val enabled = !run.answered
        return Ui.text(context, prefix + label, 19f, color, bold = true, gravity = Gravity.CENTER).apply {
            contentDescription = "보기 ${i + 1}"
            setPadding(Ui.dp(context, 14f), Ui.dp(context, 17f), Ui.dp(context, 14f), Ui.dp(context, 17f))
            background = optionBackground(context, state)
            if (state == OptionState.DIMMED) alpha = 0.55f
            isClickable = enabled
            isFocusable = enabled
            if (enabled) setOnClickListener { onChoose(i) }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun flagOption(
        context: Context,
        q: Question,
        i: Int,
        run: QuizRun,
        onChoose: (Int) -> Unit
    ): FrameLayout {
        val state = stateOf(q, i, run)
        val enabled = !run.answered
        return FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, Ui.dp(context, 104f), 1f)
            background = optionBackground(context, state)
            if (state == OptionState.DIMMED) alpha = 0.45f
            addView(Flags.view(context, q.options[i].code, 46f, imageHeightDp = 52f))
            contentDescription = "보기 ${i + 1}"
            isClickable = enabled
            isFocusable = enabled
            if (enabled) setOnClickListener { onChoose(i) }
        }
    }

    private fun feedbackCard(context: Context, run: QuizRun, combo: Int): LinearLayout {
        val q = run.question
        val correct: Country = q.correct
        val isRight = run.chosenIndex == q.answerIndex
        val card = Ui.card(context, 16f, 14f).apply {
            background = Ui.rounded(
                if (isRight) Ui.OK_BG else Ui.CARD,
                16f,
                context,
                if (isRight) Ui.OK else Ui.BORDER,
                1.5f
            )
        }
        if (isRight) {
            Combo.milestoneMessage(combo)?.let { msg ->
                card.addView(
                    Ui.text(context, "🎉 ${combo}연속 정답! $msg", 20f, Ui.ACCENT, bold = true, gravity = Gravity.CENTER).apply {
                        setPadding(0, 0, 0, Ui.dp(context, 10f))
                    }
                )
            }
        }
        card.addView(
            Ui.text(
                context,
                if (isRight) "정답이에요! 🎉" else "아쉬워요! 정답은…",
                18f,
                if (isRight) Ui.OK else Ui.ACCENT,
                bold = true
            )
        )
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, Ui.dp(context, 10f), 0, 0)
        }
        row.addView(FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 56f), Ui.dp(context, 40f))
            addView(Flags.view(context, correct.code, 30f, imageHeightDp = 28f))
        })
        val names = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        names.addView(Ui.text(context, correct.ko, 20f, Ui.TEXT, bold = true))
        names.addView(Ui.text(context, correct.en, 14f, Ui.MUTED))
        row.addView(names)
        card.addView(row)
        card.addView(
            Ui.text(context, "수도  ${correct.capitalKo} · ${correct.capitalEn}", 16f, Ui.TEXT, bold = true).apply {
                setPadding(0, Ui.dp(context, 10f), 0, 0)
            }
        )
        if (correct.note.isNotBlank()) {
            card.addView(
                Ui.text(context, correct.note, 13f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 8f), 0, 0)
                }
            )
        }
        return card
    }

    // ------------------------------------------------------------ 결과

    fun result(
        context: Context,
        run: QuizRun,
        onRetry: () -> Unit,
        onChangeLevel: () -> Unit,
        onHome: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(Ui.spacing(context, 10f))
        val subtitle = if (run.collection == null) {
            "${run.mode.icon} ${run.mode.title} · ${run.level}단계 ${levelInfo(run.level).name}"
        } else {
            "${run.mode.icon} ${run.mode.title} · ${run.scopeLabel}"
        }
        col.addView(Ui.text(context, "결과", 14f, Ui.MUTED))
        col.addView(
            Ui.text(context, subtitle, 15f, Ui.TEXT, bold = true)
                .apply { setPadding(0, Ui.dp(context, 4f), 0, Ui.dp(context, 14f)) }
        )

        val scoreCard = Ui.card(context, 18f, 20f).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        }
        scoreCard.addView(
            Ui.text(context, "${run.score} / ${run.total}", 46f, Ui.ACCENT, bold = true, gravity = Gravity.CENTER)
        )
        scoreCard.addView(
            Ui.text(context, scoreMessage(run.score, run.total), 18f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
                .apply { setPadding(0, Ui.dp(context, 4f), 0, 0) }
        )
        col.addView(scoreCard)
        col.addView(Ui.spacing(context, 14f))

        col.addView(
            Ui.actionButton(
                context,
                if (run.collection == null) "같은 단계 다시 하기" else "같은 범위 다시 풀기",
                filled = true,
                onClick = onRetry
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            Ui.actionButton(
                context,
                if (run.collection == null) "난이도 바꾸기" else "모드 바꾸기",
                onClick = onChangeLevel
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            Ui.actionButton(context, "처음으로", onClick = onHome).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
        )
        col.addView(Ui.spacing(context, 22f))

        val wrong = run.wrongAnswers
        if (wrong.isEmpty()) {
            col.addView(
                Ui.text(context, "틀린 문제가 없어요. 완벽해요! 🎉", 15f, Ui.OK, bold = true, gravity = Gravity.CENTER)
                    .apply { setPadding(0, Ui.dp(context, 6f), 0, 0) }
            )
        } else {
            col.addView(
                Ui.text(context, "틀린 문제 다시 보기 (${wrong.size}개)", 17f, Ui.TEXT, bold = true).apply {
                    setPadding(0, 0, 0, Ui.dp(context, 10f))
                }
            )
            wrong.forEachIndexed { n, (q, chosen) ->
                col.addView(wrongCard(context, run, q, chosen, n + 1))
                col.addView(Ui.spacing(context, 10f))
            }
        }
    }

    fun scoreMessage(score: Int, total: Int): String = when {
        score == total -> "완벽해요! 다 맞혔어요"
        score * 10 >= total * 8 -> "훌륭해요!"
        score * 10 >= total * 5 -> "좋아요! 조금만 더"
        else -> "다시 도전해 봐요"
    }

    private fun wrongCard(
        context: Context,
        run: QuizRun,
        q: Question,
        chosenIndex: Int,
        number: Int
    ): LinearLayout {
        val mode = run.mode
        val correct = q.correct
        val chosen = q.options.getOrNull(chosenIndex)
        val card = Ui.card(context, 14f, 12f)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 56f), Ui.dp(context, 40f))
            addView(Flags.view(context, correct.code, 30f, imageHeightDp = 28f))
        })
        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(Ui.text(context, "정답  ${correct.ko} · ${correct.en}", 16f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(context, "수도  ${correct.capitalKo} · ${correct.capitalEn}", 14f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 3f), 0, 0)
            }
        )
        val myAnswer = when (mode) {
            GameMode.FLAG_TO_COUNTRY -> chosen?.ko ?: ""
            GameMode.COUNTRY_TO_FLAG -> chosen?.let { c ->
                if (Flags.canUseEmoji(context, c.code)) "${c.flagEmoji} ${c.ko}" else c.ko
            } ?: ""
            GameMode.FLAG_TO_CAPITAL -> chosen?.capitalKo ?: ""
        }
        if (myAnswer.isNotEmpty()) {
            col.addView(
                Ui.text(context, "내 답  $myAnswer", 14f, Ui.DANGER_TEXT).apply {
                    setPadding(0, Ui.dp(context, 5f), 0, 0)
                }
            )
        }
        if (correct.note.isNotBlank()) {
            col.addView(
                Ui.text(context, correct.note, 12f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 5f), 0, 0)
                }
            )
        }
        row.addView(col)
        card.addView(row)
        return card
    }
}
