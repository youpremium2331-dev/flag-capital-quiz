package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.levelInfo
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizCollection

/** 즐겨찾기 모음 · 오답 노트 · 모음 퀴즈 설정 화면. */
object StudyScreens {

    // ------------------------------------------------------------ 즐겨찾기 모음

    fun favorites(
        context: Context,
        countries: List<Country>,
        onQuiz: () -> Unit,
        onRemove: (Country) -> Unit,
        onBack: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(backLink(context, "← 처음으로", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "⭐ 즐겨찾기 모음", 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(
                context,
                if (countries.isEmpty()) "저장한 나라 0개국" else "저장한 나라 ${countries.size}개국",
                14f,
                Ui.MUTED
            ).apply { setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 16f)) }
        )

        if (countries.isEmpty()) {
            val card = Ui.card(context, 16f, 18f)
            card.addView(
                Ui.text(context, "아직 즐겨찾기한 나라가 없어요.", 17f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
            )
            card.addView(
                Ui.text(
                    context,
                    "문제 화면 오른쪽 위 ☆를 눌러\n좋아하는 나라를 모아 보세요.",
                    14f,
                    Ui.MUTED,
                    gravity = Gravity.CENTER
                ).apply { setPadding(0, Ui.dp(context, 6f), 0, 0) }
            )
            col.addView(card)
            col.addView(Ui.spacing(context, 14f))
        } else {
            col.addView(
                Ui.actionButton(context, "⭐ 즐겨찾기만으로 퀴즈 풀기", filled = true, onClick = onQuiz).apply {
                    layoutParams = Ui.matchWidth()
                }
            )
            col.addView(Ui.spacing(context, 16f))
            col.addView(
                Ui.text(context, "즐겨찾기한 나라", 16f, Ui.ACCENT, bold = true).apply {
                    setPadding(0, 0, 0, Ui.dp(context, 10f))
                }
            )
            countries.forEach { c ->
                col.addView(
                    countryCard(
                        context = context,
                        country = c,
                        trailing = starButton(context, "즐겨찾기 해제") { onRemove(c) }
                    )
                )
                col.addView(Ui.spacing(context, 10f))
            }
        }
    }

    // ------------------------------------------------------------ 정복한 문제(블랙리스트)

    fun blacklist(
        context: Context,
        countries: List<Country>,
        onRemove: (Country) -> Unit,
        onBack: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(backLink(context, "← 처음으로", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, BlacklistText.LIST_TITLE, 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(context, BlacklistText.countLabel(countries.size), 14f, Ui.MUTED)
                .apply { setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 16f)) }
        )

        if (countries.isEmpty()) {
            val card = Ui.card(context, 16f, 18f)
            card.addView(
                Ui.text(context, BlacklistText.EMPTY_TITLE, 17f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
            )
            card.addView(
                Ui.text(context, BlacklistText.EMPTY_BODY, 14f, Ui.MUTED, gravity = Gravity.CENTER).apply {
                    setPadding(0, Ui.dp(context, 6f), 0, 0)
                }
            )
            col.addView(card)
            col.addView(Ui.spacing(context, 14f))
        } else {
            col.addView(
                Ui.text(context, BlacklistText.INTRO, 13f, Ui.MUTED).apply {
                    setPadding(0, 0, 0, Ui.dp(context, 16f))
                }
            )
            col.addView(
                Ui.text(context, BlacklistText.NAME, 16f, Ui.ACCENT, bold = true).apply {
                    setPadding(0, 0, 0, Ui.dp(context, 10f))
                }
            )
            countries.forEach { c ->
                col.addView(
                    countryCard(
                        context = context,
                        country = c,
                        trailing = blacklistStarButton(context) { onRemove(c) }
                    )
                )
                col.addView(Ui.spacing(context, 10f))
            }
        }
    }

    // ------------------------------------------------------------ 오답 노트

    fun wrongNotes(
        context: Context,
        countries: List<Country>,
        onQuiz: () -> Unit,
        onBack: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(backLink(context, "← 처음으로", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "📝 오답 노트", 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(
                context,
                if (countries.isEmpty()) "틀린 나라 0개국" else "틀린 나라 ${countries.size}개국",
                14f,
                Ui.MUTED
            ).apply { setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 16f)) }
        )

        if (countries.isEmpty()) {
            val card = Ui.card(context, 16f, 18f)
            card.addView(
                Ui.text(context, "아직 오답 노트가 비어 있어요.", 17f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
            )
            card.addView(
                Ui.text(
                    context,
                    "퀴즈에서 틀린 나라는 자동으로\n여기에 쌓여요.",
                    14f,
                    Ui.MUTED,
                    gravity = Gravity.CENTER
                ).apply { setPadding(0, Ui.dp(context, 6f), 0, 0) }
            )
            col.addView(card)
            col.addView(Ui.spacing(context, 14f))
        } else {
            col.addView(
                Ui.actionButton(context, "📝 오답 노트만으로 퀴즈 풀기", filled = true, onClick = onQuiz).apply {
                    layoutParams = Ui.matchWidth()
                }
            )
            col.addView(
                Ui.text(
                    context,
                    "오답 노트에서 다시 풀어 맞히면 그 나라는 오답 노트에서 빠져요.",
                    13f,
                    Ui.MUTED
                ).apply { setPadding(0, Ui.dp(context, 8f), 0, Ui.dp(context, 16f)) }
            )
            col.addView(
                Ui.text(context, "틀린 나라", 16f, Ui.ACCENT, bold = true).apply {
                    setPadding(0, 0, 0, Ui.dp(context, 10f))
                }
            )
            countries.forEach { c ->
                col.addView(countryCard(context = context, country = c))
                col.addView(Ui.spacing(context, 10f))
            }
        }
    }

    // ------------------------------------------------------------ 모음 퀴즈 설정

    fun collectionSetup(
        context: Context,
        collection: QuizCollection,
        count: Int,
        order: CollectionOrder,
        onOrder: (CollectionOrder) -> Unit,
        onMode: (GameMode) -> Unit,
        onBack: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        val backLabel = when (collection) {
            QuizCollection.FAVORITES -> "← 즐겨찾기 모음"
            QuizCollection.WRONG_NOTES -> "← 오답 노트"
        }
        col.addView(backLink(context, backLabel, onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "${collection.icon} ${collection.title}", 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(
                context,
                "모아 둔 ${count}개국에서 최대 10문제를 냅니다.",
                14f,
                Ui.MUTED
            ).apply { setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 4f)) }
        )
        col.addView(
            Ui.text(
                context,
                "4개국 미만이면 오답 보기는 전체 197개국에서 채워요.",
                13f,
                Ui.MUTED
            ).apply { setPadding(0, 0, 0, Ui.dp(context, 20f)) }
        )

        col.addView(
            Ui.text(context, "출제 순서", 16f, Ui.ACCENT, bold = true).apply {
                setPadding(0, 0, 0, Ui.dp(context, 10f))
            }
        )
        val orderRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        orderRow.addView(
            chip(
                context = context,
                label = "🔀 랜덤",
                selected = order == CollectionOrder.RANDOM,
                description = "출제 순서: 랜덤"
            ) { onOrder(CollectionOrder.RANDOM) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        orderRow.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 10f), 1)
        })
        orderRow.addView(
            chip(
                context = context,
                label = "🔢 순서대로",
                selected = order == CollectionOrder.SEQUENTIAL,
                description = "출제 순서: 순서대로"
            ) { onOrder(CollectionOrder.SEQUENTIAL) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        col.addView(orderRow)
        col.addView(
            Ui.text(
                context,
                if (order == CollectionOrder.SEQUENTIAL) "모아 둔 순서 그대로 출제해요."
                else "매번 무작위로 섞어서 출제해요.",
                13f,
                Ui.MUTED
            ).apply { setPadding(0, Ui.dp(context, 8f), 0, Ui.dp(context, 20f)) }
        )

        col.addView(
            Ui.text(context, "모드를 고르세요", 16f, Ui.ACCENT, bold = true).apply {
                setPadding(0, 0, 0, Ui.dp(context, 10f))
            }
        )
        GameMode.values().forEach { mode ->
            val card = Ui.card(context, 16f, 15f).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    Sfx.button()
                    onMode(mode)
                }
            }
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(
                Ui.text(context, mode.icon, 30f, Ui.TEXT, gravity = Gravity.CENTER).apply {
                    setPadding(0, 0, Ui.dp(context, 12f), 0)
                }
            )
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(Ui.text(context, mode.title, 19f, Ui.TEXT, bold = true))
            texts.addView(
                Ui.text(context, mode.description, 13f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 2f), 0, 0)
                }
            )
            row.addView(texts)
            row.addView(Ui.text(context, "›", 26f, Ui.MUTED, gravity = Gravity.CENTER))
            card.addView(row)
            col.addView(card)
            col.addView(Ui.spacing(context, 10f))
        }
    }

    // ------------------------------------------------------------ 공통 조각

    /** 즐겨찾기·오답 노트 목록에 쓰는 나라 카드: 국기 · 한/영 이름 · 한/영 수도 · 메모 · 단계. */
    fun countryCard(context: Context, country: Country, trailing: View? = null): LinearLayout {
        val card = Ui.card(context, 14f, 12f)
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 56f), Ui.dp(context, 40f))
            addView(Flags.view(context, country.code, 30f, imageHeightDp = 28f))
        })
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(Ui.text(context, country.ko, 18f, Ui.TEXT, bold = true))
        texts.addView(Ui.text(context, country.en, 13f, Ui.MUTED))
        texts.addView(
            Ui.text(context, "수도  ${country.capitalKo} · ${country.capitalEn}", 14f, Ui.TEXT).apply {
                setPadding(0, Ui.dp(context, 4f), 0, 0)
            }
        )
        if (country.note.isNotBlank()) {
            texts.addView(
                Ui.text(context, country.note, 12f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 4f), 0, 0)
                }
            )
        }
        texts.addView(
            Ui.text(context, "${country.level}단계 · ${levelInfo(country.level).name}", 12f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 4f), 0, 0)
            }
        )
        row.addView(texts)
        if (trailing != null) {
            row.addView(trailing)
        }
        card.addView(row)
        return card
    }

    private fun starButton(context: Context, description: String, onClick: () -> Unit): TextView =
        Ui.text(context, "★", 24f, Ui.ACCENT, gravity = Gravity.CENTER).apply {
            contentDescription = description
            minWidth = Ui.dp(context, 40f)
            minHeight = Ui.dp(context, 40f)
            setPadding(Ui.dp(context, 8f), 0, 0, 0)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }

    /** '정복한 문제' 목록의 네이비 별 버튼(누르면 정복 해제). */
    private fun blacklistStarButton(context: Context, onClick: () -> Unit): BlacklistStarView =
        BlacklistStarView(context).apply {
            marked = true
            contentDescription = BlacklistText.LIST_STAR_DESC
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 40f), Ui.dp(context, 40f))
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }

    private fun chip(
        context: Context,
        label: String,
        selected: Boolean,
        description: String,
        onClick: () -> Unit
    ): TextView = Ui.text(
        context,
        label,
        15f,
        if (selected) android.graphics.Color.BLACK else Ui.TEXT,
        bold = true,
        gravity = Gravity.CENTER
    ).apply {
        contentDescription = description
        setPadding(Ui.dp(context, 10f), Ui.dp(context, 12f), Ui.dp(context, 10f), Ui.dp(context, 12f))
        background = if (selected) Ui.rounded(Ui.ACCENT, 12f, context)
        else Ui.rounded(Ui.CARD2, 12f, context, Ui.BORDER, 1.5f)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            Sfx.button()
            onClick()
        }
    }

    fun backLink(context: Context, label: String, onClick: () -> Unit): TextView =
        Ui.text(context, label, 14f, Ui.MUTED).apply {
            setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 6f))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }
}
