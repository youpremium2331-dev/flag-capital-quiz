package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.levelInfo
import kotlin.math.abs

/**
 * 도감(전체 훑어보기).
 * - 뒤집기 기능은 없다. 한 장씩 보기에서는 국기·이름(한/영)·수도(한/영)·메모가 한꺼번에 다 보인다.
 * - 격자 보기는 국기 썸네일만 깔고, 누르면 상세 화면이 열린다.
 * - 난이도별(1~6단계) + 전체 필터.
 */
object CodexScreens {

    fun codex(
        context: Context,
        countries: List<Country>,
        filter: Int,
        grid: Boolean,
        page: Int,
        onFilter: (Int) -> Unit,
        onToggleView: (Boolean) -> Unit,
        onPage: (Int) -> Unit,
        onOpen: (Country) -> Unit,
        onBack: () -> Unit,
        blacklist: Set<String> = emptySet()
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(StudyScreens.backLink(context, "← 처음으로", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "📖 도감", 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(
                context,
                if (filter == 0) "전체 ${countries.size}개국"
                else "${filter}단계 · ${levelInfo(filter).name} · ${countries.size}개국",
                14f,
                Ui.MUTED
            ).apply { setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 12f)) }
        )

        // 보기 방식: 한 장씩 넘겨 보기 / 도감처럼 펼쳐 보기(격자)
        val viewRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        viewRow.addView(
            segChip(context, "🃏 한 장씩", selected = !grid, description = "보기 방식: 한 장씩") {
                if (grid) onToggleView(false)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        viewRow.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 8f), 1)
        })
        viewRow.addView(
            segChip(context, "🔲 도감 펼쳐 보기", selected = grid, description = "보기 방식: 격자") {
                if (!grid) onToggleView(true)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        col.addView(viewRow)
        col.addView(Ui.spacing(context, 12f))

        // 난이도 필터 (전체 · 1~6단계)
        val filterScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        val filterRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (lv in 0..CountryBank.LEVEL_COUNT) {
            val label = if (lv == 0) "전체" else "${lv}단계"
            filterRow.addView(
                filterChip(context, label, selected = filter == lv, description = "난이도: $label") {
                    if (filter != lv) onFilter(lv)
                }
            )
            filterRow.addView(View(context).apply {
                layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 8f), 1)
            })
        }
        filterScroll.addView(filterRow)
        col.addView(filterScroll)
        col.addView(Ui.spacing(context, 14f))

        if (countries.isEmpty()) {
            col.addView(Ui.text(context, "이 단계에는 나라가 없어요.", 15f, Ui.MUTED, gravity = Gravity.CENTER))
        } else if (grid) {
            col.addView(gridView(context, countries, blacklist, onOpen))
            col.addView(Ui.spacing(context, 12f))
            col.addView(
                Ui.text(context, "국기를 누르면 이름·수도·메모를 볼 수 있어요.", 12f, Ui.MUTED, gravity = Gravity.CENTER)
            )
        } else {
            col.addView(pager(context, countries, page.coerceIn(0, countries.lastIndex), blacklist, onPage))
        }
    }

    // ------------------------------------------------------------ 한 장씩 넘겨 보기

    private fun pager(
        context: Context,
        countries: List<Country>,
        page: Int,
        blacklist: Set<String>,
        onPage: (Int) -> Unit
    ): LinearLayout {
        val country = countries[page]
        val wrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val card = Ui.card(context, 18f, 18f).apply {
            contentDescription = "도감 카드"
            isClickable = true // 좌우 스와이프를 받으려면 터치 이벤트를 받아야 한다
            setOnTouchListener(object : View.OnTouchListener {
                private var downX = 0f
                private var downY = 0f
                override fun onTouch(v: View, e: MotionEvent): Boolean {
                    when (e.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = e.x
                            downY = e.y
                        }
                        MotionEvent.ACTION_UP -> {
                            val dx = e.x - downX
                            val dy = e.y - downY
                            if (abs(dx) > Ui.dp(context, 48f) && abs(dx) > abs(dy) * 1.5f) {
                                val next = if (dx < 0) page + 1 else page - 1
                                if (next in countries.indices) onPage(next)
                                return true
                            }
                        }
                    }
                    return false
                }
            })
        }

        card.addView(
            Ui.text(context, "${page + 1} / ${countries.size}", 13f, Ui.MUTED, gravity = Gravity.CENTER)
        )
        card.addView(
            Flags.box(context, country.code, 120f, 190f, imageHeightDp = 150f).apply {
                setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 6f))
            }
        )
        card.addView(
            Ui.text(context, country.ko, 30f, Ui.TEXT, bold = true, gravity = Gravity.CENTER).apply {
                setPadding(0, Ui.dp(context, 8f), 0, 0)
            }
        )
        card.addView(Ui.text(context, country.en, 16f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(
            Ui.text(context, "수도  ${country.capitalKo}", 21f, Ui.ACCENT, bold = true, gravity = Gravity.CENTER).apply {
                setPadding(0, Ui.dp(context, 12f), 0, 0)
            }
        )
        card.addView(Ui.text(context, country.capitalEn, 15f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(
            Ui.text(
                context,
                "${country.level}단계 · ${levelInfo(country.level).name}",
                13f,
                Ui.MUTED,
                gravity = Gravity.CENTER
            ).apply { setPadding(0, Ui.dp(context, 8f), 0, 0) }
        )
        if (country.code in blacklist) {
            card.addView(
                Ui.text(context, BlacklistText.CODEX_BADGE, 12.5f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
                    .apply { setPadding(0, Ui.dp(context, 8f), 0, 0) }
            )
        }
        if (country.note.isNotBlank()) {
            card.addView(
                Ui.text(context, "📌 ${country.note}", 13f, Ui.TEXT).apply {
                    setPadding(Ui.dp(context, 12f), Ui.dp(context, 10f), Ui.dp(context, 12f), Ui.dp(context, 10f))
                    background = Ui.rounded(Ui.CARD2, 12f, context, Ui.CARD_BORDER, 1f)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = Ui.dp(context, 12f) }
                }
            )
        }
        wrap.addView(card)
        wrap.addView(Ui.spacing(context, 14f))

        val nav = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        nav.addView(
            pagerButton(context, "← 이전", enabled = page > 0) { onPage(page - 1) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        nav.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 10f), 1)
        })
        nav.addView(
            pagerButton(context, "다음 →", enabled = page < countries.lastIndex) { onPage(page + 1) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        wrap.addView(nav)
        wrap.addView(Ui.spacing(context, 10f))
        wrap.addView(
            Ui.text(context, "좌우로 밀거나 버튼으로 넘겨 보세요.", 12f, Ui.MUTED, gravity = Gravity.CENTER)
        )
        return wrap
    }

    private fun pagerButton(context: Context, label: String, enabled: Boolean, onClick: () -> Unit): TextView =
        Ui.actionButton(context, label, onClick = onClick).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (!enabled) {
                alpha = 0.35f
                isClickable = false
                isFocusable = false
                setOnClickListener(null)
            }
        }

    // ------------------------------------------------------------ 도감처럼 펼쳐 보기(격자)

    private fun gridView(
        context: Context,
        countries: List<Country>,
        blacklist: Set<String>,
        onOpen: (Country) -> Unit
    ): GridLayout {
        val grid = GridLayout(context).apply {
            columnCount = 4
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        countries.forEach { c ->
            val cell = FrameLayout(context).apply {
                background = Ui.rounded(Ui.CARD, 12f, context, Ui.CARD_BORDER, 1f)
                contentDescription = "국기 ${c.ko}"
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    Sfx.button()
                    onOpen(c)
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    height = Ui.dp(context, 54f)
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    rowSpec = GridLayout.spec(GridLayout.UNDEFINED)
                    setMargins(Ui.dp(context, 3f), Ui.dp(context, 3f), Ui.dp(context, 3f), Ui.dp(context, 3f))
                }
            }
            cell.addView(Flags.thumb(context, c.code, 28f, imageHeightDp = 32f))
            if (c.code in blacklist) {
                cell.addView(
                    BlacklistStarView(context).apply {
                        marked = true
                        isClickable = false
                        isFocusable = false
                        layoutParams = FrameLayout.LayoutParams(Ui.dp(context, 20f), Ui.dp(context, 20f)).apply {
                            gravity = Gravity.TOP or Gravity.END
                            topMargin = Ui.dp(context, 1f)
                            rightMargin = Ui.dp(context, 1f)
                        }
                    }
                )
            }
            grid.addView(cell)
        }
        return grid
    }

    // ------------------------------------------------------------ 상세 보기(격자에서 누르면)

    fun detail(
        context: Context,
        country: Country,
        blacklisted: Boolean = false,
        onBack: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(StudyScreens.backLink(context, "← 도감", onBack))
        col.addView(Ui.spacing(context, 10f))

        val card = Ui.card(context, 18f, 18f)
        card.addView(Flags.box(context, country.code, 120f, 180f, imageHeightDp = 140f))
        card.addView(
            Ui.text(context, country.ko, 32f, Ui.TEXT, bold = true, gravity = Gravity.CENTER).apply {
                setPadding(0, Ui.dp(context, 10f), 0, 0)
            }
        )
        card.addView(Ui.text(context, country.en, 17f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(
            Ui.text(context, "수도  ${country.capitalKo}", 22f, Ui.ACCENT, bold = true, gravity = Gravity.CENTER).apply {
                setPadding(0, Ui.dp(context, 14f), 0, 0)
            }
        )
        card.addView(Ui.text(context, country.capitalEn, 15f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(
            Ui.text(
                context,
                "${country.level}단계 · ${levelInfo(country.level).name}",
                13f,
                Ui.MUTED,
                gravity = Gravity.CENTER
            ).apply { setPadding(0, Ui.dp(context, 10f), 0, 0) }
        )
        if (blacklisted) {
            card.addView(
                Ui.text(context, BlacklistText.CODEX_BADGE, 12.5f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
                    .apply { setPadding(0, Ui.dp(context, 8f), 0, 0) }
            )
        }
        col.addView(card)
        col.addView(Ui.spacing(context, 12f))

        if (country.note.isNotBlank()) {
            val note = Ui.card(context, 16f, 14f)
            note.addView(Ui.text(context, "📌 메모", 14f, Ui.MUTED, bold = true))
            note.addView(
                Ui.text(context, country.note, 15f, Ui.TEXT).apply {
                    setPadding(0, Ui.dp(context, 6f), 0, 0)
                }
            )
            col.addView(note)
            col.addView(Ui.spacing(context, 12f))
        }
    }

    // ------------------------------------------------------------ 공통 조각

    private fun segChip(
        context: Context,
        label: String,
        selected: Boolean,
        description: String,
        onClick: () -> Unit
    ): TextView = Ui.text(
        context,
        label,
        14f,
        if (selected) Color.BLACK else Ui.TEXT,
        bold = true,
        gravity = Gravity.CENTER
    ).apply {
        contentDescription = description
        setPadding(Ui.dp(context, 8f), Ui.dp(context, 12f), Ui.dp(context, 8f), Ui.dp(context, 12f))
        background = if (selected) Ui.rounded(Ui.ACCENT, 12f, context)
        else Ui.rounded(Ui.CARD2, 12f, context, Ui.BORDER, 1.5f)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            Sfx.button()
            onClick()
        }
    }

    private fun filterChip(
        context: Context,
        label: String,
        selected: Boolean,
        description: String,
        onClick: () -> Unit
    ): TextView = Ui.text(
        context,
        label,
        14f,
        if (selected) Color.BLACK else Ui.TEXT,
        bold = selected,
        gravity = Gravity.CENTER
    ).apply {
        contentDescription = description
        setPadding(Ui.dp(context, 14f), Ui.dp(context, 9f), Ui.dp(context, 14f), Ui.dp(context, 9f))
        background = if (selected) Ui.rounded(Ui.ACCENT, 20f, context)
        else Ui.rounded(Ui.CARD2, 20f, context, Ui.BORDER, 1.5f)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            Sfx.button()
            onClick()
        }
    }
}
