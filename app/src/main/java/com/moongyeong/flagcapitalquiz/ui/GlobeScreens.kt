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
import com.moongyeong.flagcapitalquiz.data.ContinentInfo
import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeData
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.data.SubRegionInfo
import com.moongyeong.flagcapitalquiz.quiz.Combo
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuestion
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizKind
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizRun

/**
 * v0.3.0 3D 지구본 화면들(메뉴 · 보기 · 대륙/세부 지역 선택 · 퀴즈 · 결과).
 * 지구본은 [GlobeView] 가 Canvas 로 직접 그리고, 여기서는 그 주위의 버튼·라벨·팝업을 만든다.
 */
object GlobeScreens {

    private enum class OptionState { NORMAL, CORRECT, WRONG, DIMMED }

    // ------------------------------------------------------------ 메뉴

    fun menu(
        context: Context,
        onView: () -> Unit,
        onRegionQuiz: () -> Unit,
        onRandomQuiz: () -> Unit,
        onBack: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(StudyScreens.backLink(context, "← 처음으로", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "🌍 지구본", 30f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(
                context,
                "손으로 돌리고 확대하는 3D 지구본.\n대륙·세부 지역을 색으로 나눠 보고 퀴즈도 풀어 보세요.",
                14f,
                Ui.MUTED
            ).apply { setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 20f)) }
        )

        col.addView(
            menuCard(
                context,
                icon = "🌍",
                title = "지구본 둘러보기",
                subtitle = "돌리기 · 확대/축소 · 🌐 지구본 ↔ 🗺️ 펼쳐보기 · 대륙/나라/수도 이름 · 나라를 누르면 국기와 이름",
                accent = true,
                onClick = onView
            )
        )
        col.addView(Ui.spacing(context, 12f))
        col.addView(
            menuCard(
                context,
                icon = "🧩",
                title = "대륙·지역 퀴즈",
                subtitle = "대륙 → 세부 지역을 고르고 그 지역 나라 이름 맞히기",
                onClick = onRegionQuiz
            )
        )
        col.addView(Ui.spacing(context, 12f))
        col.addView(
            menuCard(
                context,
                icon = "🎲",
                title = "랜덤 퀴즈",
                subtitle = "대륙 모양을 먼저 맞힌 뒤, 그 대륙 나라를 연속으로 맞히기",
                onClick = onRandomQuiz
            )
        )
        col.addView(Ui.spacing(context, 18f))
        col.addView(
            Ui.text(
                context,
                "197개국 경계 데이터를 앱에 내장해 인터넷 없이 동작해요.",
                12f,
                Ui.MUTED,
                gravity = Gravity.CENTER
            ).apply { setPadding(0, Ui.dp(context, 8f), 0, 0) }
        )
    }

    private fun menuCard(
        context: Context,
        icon: String,
        title: String,
        subtitle: String,
        accent: Boolean = false,
        onClick: () -> Unit
    ): LinearLayout {
        val card = Ui.card(context, 16f, 16f).apply {
            contentDescription = "지구본 메뉴: $title"
            if (accent) background = Ui.rounded(Ui.CARD, 16f, context, Ui.ACCENT, 1.5f)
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
            Ui.text(context, icon, 30f, Ui.TEXT, gravity = Gravity.CENTER).apply {
                setPadding(0, 0, Ui.dp(context, 12f), 0)
            }
        )
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(Ui.text(context, title, 19f, Ui.TEXT, bold = true))
        texts.addView(
            Ui.text(context, subtitle, 13f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 3f), 0, 0)
            }
        )
        row.addView(texts)
        row.addView(Ui.text(context, "›", 26f, Ui.MUTED, gravity = Gravity.CENTER))
        card.addView(row)
        return card
    }

    // ------------------------------------------------------------ 지구본 보기(자유 회전·확대)

    fun viewer(
        context: Context,
        initialLon: Float,
        initialLat: Float,
        initialZoom: Float,
        initialScheme: GlobeView.ColorScheme = GlobeView.ColorScheme.CONTINENT,
        initialFlat: Boolean = false,
        onCameraChanged: (Float, Float, Float) -> Unit = { _, _, _ -> },
        onModeChanged: (Boolean) -> Unit = {},
        onSchemeChanged: (GlobeView.ColorScheme) -> Unit = {},
        onBack: () -> Unit
    ): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
            setPadding(Ui.dp(context, 14f), Ui.dp(context, 6f), Ui.dp(context, 14f), Ui.dp(context, 10f))
        }
        var flat = initialFlat
        var switchMode: (Boolean) -> Unit = {}

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(StudyScreens.backLink(context, "← 지구본", onBack))
        topRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        val titleText = Ui.text(context, if (flat) "🗺️ 펼쳐보기" else "🌍 지구본", 20f, Ui.TEXT, bold = true)
        topRow.addView(titleText)
        root.addView(topRow)

        // 보기 방식 토글: 🌐 지구본 ↔ 🗺️ 펼쳐보기(평면 세계 지도)
        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val globeChip = segChip(context, "🌐 지구본", !flat, "보기 방식: 지구본") { switchMode(false) }
        val flatChip = segChip(context, "🗺️ 펼쳐보기", flat, "보기 방식: 펼쳐보기") { switchMode(true) }
        globeChip.setOnClickListener {
            Sfx.button()
            switchMode(false)
        }
        flatChip.setOnClickListener {
            Sfx.button()
            switchMode(true)
        }
        modeRow.addView(globeChip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        modeRow.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 8f), 1) })
        modeRow.addView(flatChip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(modeRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = Ui.dp(context, 6f)
        })

        val levelText = Ui.text(context, "", 12f, Ui.ACCENT, bold = true).apply {
            setPadding(0, Ui.dp(context, 6f), 0, 0)
        }
        root.addView(levelText)

        // 지구본 + 덮이는 버튼/팝업
        val holder = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        val globe = GlobeView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            contentDescription = "지구본"
            flatMode = initialFlat
            setCamera(initialLon, initialLat, initialZoom)
            colorScheme = initialScheme
        }
        holder.addView(globe)

        // 오른쪽 세로 확대/축소/처음 버튼
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            laysParamsEnd()
        }
        val btnLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        controls.addView(zoomButton(context, "+", "확대") { globe.zoomBy(2f) }, btnLp)
        controls.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 48f), Ui.dp(context, 8f))
        })
        controls.addView(zoomButton(context, "−", "축소") { globe.zoomBy(0.5f) }, btnLp)
        controls.addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 48f), Ui.dp(context, 8f))
        })
        controls.addView(zoomButton(context, "⟲", "처음 위치로") {
            val resetLat = if (globe.flatMode) 0f else GlobeView.DEFAULT_LAT
            globe.setCamera(GlobeView.DEFAULT_LON, resetLat, 1f)
            onCameraChanged(globe.lon0, globe.lat0, globe.zoom)
        }, btnLp)
        holder.addView(controls)

        // 나라를 누르면 뜨는 카드: 국기 + 이름만
        val popup = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Ui.rounded(Ui.CARD, 16f, context, Ui.ACCENT, 2f)
            setPadding(Ui.dp(context, 14f), Ui.dp(context, 8f), Ui.dp(context, 18f), Ui.dp(context, 8f))
            contentDescription = "나라 카드"
            visibility = View.GONE
        }
        val popupParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        ).apply { bottomMargin = Ui.dp(context, 8f) }
        holder.addView(popup, popupParams)

        globe.onCountryTapped = { code ->
            if (code == null) {
                popup.visibility = View.GONE
            } else {
                val c = CountryBank.byCode[code]
                if (c != null) {
                    popup.removeAllViews()
                    popup.addView(
                        FrameLayout(context).apply {
                            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 60f), Ui.dp(context, 42f))
                            addView(Flags.view(context, c.code, 32f, imageHeightDp = 34f))
                        }
                    )
                    popup.addView(
                        Ui.text(context, c.ko, 22f, Ui.TEXT, bold = true).apply {
                            setPadding(Ui.dp(context, 10f), 0, 0, 0)
                        }
                    )
                    popup.visibility = View.VISIBLE
                }
            }
        }

        fun updateLevel() {
            levelText.text = when (globe.currentTier()) {
                GlobeView.LabelTier.FAR -> "멀리서 · 대륙 이름"
                GlobeView.LabelTier.MID -> "확대 · 대륙 이름 + 나라 이름(국기)"
                GlobeView.LabelTier.NEAR -> "더 확대 · 나라 이름 + 수도 이름(국기·대륙 포함)"
            }
        }
        globe.onCameraChanged = { lon, lat, z ->
            onCameraChanged(lon, lat, z)
            updateLevel()
        }

        val hintText = Ui.text(
            context,
            if (flat) "한 손가락으로 밀어 이동하고, 두 손가락(또는 + −)으로 확대·축소해요. 나라를 누르면 국기와 이름이 떠요."
            else "한 손가락으로 돌리고, 두 손가락(또는 + −)으로 확대·축소해요. 나라를 누르면 국기와 이름이 떠요.",
            11.5f,
            Ui.MUTED,
            gravity = Gravity.CENTER
        ).apply { setPadding(0, Ui.dp(context, 6f), 0, 0) }

        switchMode = { toFlat ->
            if (toFlat != flat) {
                flat = toFlat
                globe.flatMode = toFlat
                popup.visibility = View.GONE
                titleText.text = if (toFlat) "🗺️ 펼쳐보기" else "🌍 지구본"
                hintText.text = if (toFlat) {
                    "한 손가락으로 밀어 이동하고, 두 손가락(또는 + −)으로 확대·축소해요. 나라를 누르면 국기와 이름이 떠요."
                } else {
                    "한 손가락으로 돌리고, 두 손가락(또는 + −)으로 확대·축소해요. 나라를 누르면 국기와 이름이 떠요."
                }
                styleSegChip(context, globeChip, !toFlat)
                styleSegChip(context, flatChip, toFlat)
                updateLevel()
                onCameraChanged(globe.lon0, globe.lat0, globe.zoom)
                onModeChanged(toFlat)
            }
            styleSegChip(context, globeChip, !flat)
            styleSegChip(context, flatChip, flat)
        }
        updateLevel()
        root.addView(holder)

        // 색 구분 전환: 대륙 색 / 세부 지역 색
        val schemeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        var scheme = initialScheme
        val contChip = segChip(context, "대륙 색", scheme == GlobeView.ColorScheme.CONTINENT, "색 구분: 대륙") {
            scheme = GlobeView.ColorScheme.CONTINENT
            globe.colorScheme = scheme
        }
        val subChip = segChip(context, "세부 지역 색", scheme == GlobeView.ColorScheme.SUBREGION, "색 구분: 세부 지역") {
            scheme = GlobeView.ColorScheme.SUBREGION
            globe.colorScheme = scheme
        }
        fun refreshChips() {
            styleSegChip(context, contChip, scheme == GlobeView.ColorScheme.CONTINENT)
            styleSegChip(context, subChip, scheme == GlobeView.ColorScheme.SUBREGION)
        }
        contChip.setOnClickListener {
            Sfx.button()
            scheme = GlobeView.ColorScheme.CONTINENT
            globe.colorScheme = scheme
            refreshChips()
            onSchemeChanged(scheme)
        }
        subChip.setOnClickListener {
            Sfx.button()
            scheme = GlobeView.ColorScheme.SUBREGION
            globe.colorScheme = scheme
            refreshChips()
            onSchemeChanged(scheme)
        }
        schemeRow.addView(contChip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        schemeRow.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 8f), 1) })
        schemeRow.addView(subChip, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(schemeRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = Ui.dp(context, 8f)
        })
        root.addView(hintText)
        return root
    }

    private fun LinearLayout.laysParamsEnd() {
        layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.END or Gravity.CENTER_VERTICAL
        ).apply { rightMargin = Ui.dp(context, 4f) }
    }

    private fun zoomButton(context: Context, label: String, description: String, onClick: () -> Unit): TextView =
        Ui.text(context, label, 24f, Ui.TEXT, bold = true, gravity = Gravity.CENTER).apply {
            contentDescription = description
            minWidth = Ui.dp(context, 48f)
            minHeight = Ui.dp(context, 48f)
            setPadding(Ui.dp(context, 8f), Ui.dp(context, 4f), Ui.dp(context, 8f), Ui.dp(context, 4f))
            background = Ui.rounded(0xDD1B2130.toInt(), 24f, context, Ui.BORDER, 1.5f)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                Sfx.button()
                onClick()
            }
        }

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
        setPadding(Ui.dp(context, 8f), Ui.dp(context, 11f), Ui.dp(context, 8f), Ui.dp(context, 11f))
        styleSegChip(context, this, selected)
        isClickable = true
        isFocusable = true
        setOnClickListener {
            Sfx.button()
            onClick()
        }
    }

    private fun styleSegChip(context: Context, view: TextView, selected: Boolean) {
        view.background = if (selected) Ui.rounded(Ui.ACCENT, 12f, context)
        else Ui.rounded(Ui.CARD2, 12f, context, Ui.BORDER, 1.5f)
        view.setTextColor(if (selected) Color.BLACK else Ui.TEXT)
    }

    // ------------------------------------------------------------ 대륙 선택 (퀴즈 진입 1)

    fun continentPick(
        context: Context,
        onContinent: (ContinentInfo) -> Unit,
        onBack: () -> Unit,
        blacklist: Set<String> = emptySet()
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(StudyScreens.backLink(context, "← 지구본", onBack))
        col.addView(Ui.spacing(context, 10f))
        col.addView(Ui.text(context, "🧩 대륙·지역 퀴즈", 28f, Ui.TEXT, bold = true))
        col.addView(
            Ui.text(context, "대륙을 고르면 세부 지역이 색으로 나뉘어 보여요.", 14f, Ui.MUTED).apply {
                setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 18f))
            }
        )
        GlobeRegions.continents.forEach { cont ->
            val subNames = twoLineSubregions(GlobeRegions.subregionsOf(cont.id).map { it.ko })
            val allCountries = GlobeRegions.countriesInContinent(cont.id)
            val count = allCountries.size
            val remaining = allCountries.count { it.code !in blacklist }
            val card = Ui.card(context, 16f, 14f).apply {
                contentDescription = "대륙: ${cont.ko}"
                isClickable = true
                isFocusable = true
                if (remaining == 0) alpha = 0.6f
                setOnClickListener {
                    Sfx.button()
                    onContinent(cont)
                }
            }
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(swatch(context, cont.color, 34f))
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(Ui.text(context, cont.ko, 20f, Ui.TEXT, bold = true))
            texts.addView(
                Ui.text(context, subNames, 11.5f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 3f), 0, 0)
                }
            )
            if (remaining < count) {
                texts.addView(
                    Ui.text(
                        context,
                        if (remaining == 0) BlacklistText.LEVEL_ALL_DONE
                        else BlacklistText.levelExcluded(count - remaining),
                        11.5f,
                        if (remaining == 0) Ui.DANGER_TEXT else Ui.MUTED,
                        bold = remaining == 0
                    ).apply { setPadding(0, Ui.dp(context, 2f), 0, 0) }
                )
            }
            row.addView(texts)
            row.addView(
                Ui.text(
                    context,
                    if (remaining < count) "${remaining}/${count}개국" else "${count}개국",
                    13f,
                    if (remaining == 0) Ui.DANGER_TEXT else Ui.MUTED,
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
        col.addView(
            Ui.text(context, "대륙 순서와 세부 지역은 UN geoscheme 기준이에요.", 12f, Ui.MUTED, gravity = Gravity.CENTER)
                .apply { setPadding(0, Ui.dp(context, 8f), 0, 0) }
        )
    }

    /** 세부 지역 이름을 두 줄로 고르게 나눈다(긴 이름이 글자 중간에서 잘리지 않게). */
    private fun twoLineSubregions(names: List<String>): String {
        if (names.isEmpty()) return ""
        val joined = names.joinToString("·")
        if (names.size <= 2 || joined.length <= 16) return names.joinToString(" · ")
        val left = (names.size + 1) / 2
        val first = names.take(left).joinToString("·")
        val second = names.drop(left).joinToString("·")
        return "$first\n$second"
    }

    /** 받침에 따라 '이' 또는 '가'를 붙인다. 예: 유럽이, 아시아가, 오세아니아가. */
    private fun withSubjectParticle(name: String): String {
        val last = name.lastOrNull() ?: return name
        val hasBatchim = last in '가'..'힣' && (last.code - 0xAC00) % 28 != 0
        return name + if (hasBatchim) "이" else "가"
    }

    private fun swatch(context: Context, color: Int, sizeDp: Float): View =
        View(context).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(context, sizeDp), Ui.dp(context, sizeDp)).apply {
                rightMargin = Ui.dp(context, 12f)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = Ui.dp(context, 9f).toFloat()
                setColor(color)
            }
        }

    // ------------------------------------------------------------ 세부 지역 선택 (대륙 → 세부 지역)

    fun subregionPick(
        context: Context,
        continent: ContinentInfo,
        onSubregion: (SubRegionInfo) -> Unit,
        onBack: () -> Unit,
        blacklist: Set<String> = emptySet()
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(StudyScreens.backLink(context, "← 대륙 선택", onBack))
        col.addView(Ui.spacing(context, 8f))
        col.addView(Ui.text(context, "🗺️ ${continent.ko}", 28f, Ui.TEXT, bold = true))
        val subs = GlobeRegions.subregionsOf(continent.id)
        val continentCountries = GlobeRegions.countriesInContinent(continent.id)
        val total = continentCountries.size
        val remainingTotal = continentCountries.count { it.code !in blacklist }
        col.addView(
            Ui.text(
                context,
                if (remainingTotal < total) "${remainingTotal}/${total}개국 · 세부 지역 ${subs.size}개"
                else "${total}개국 · 세부 지역 ${subs.size}개",
                14f,
                Ui.MUTED
            ).apply {
                setPadding(0, Ui.dp(context, 5f), 0, Ui.dp(context, 8f))
            }
        )

        // 이 대륙을 확대한 지구본(세부 지역 색)
        val globeCard = Ui.card(context, 6f, 6f).apply { clipToOutline = true }
        val map = GlobeData.get(context)
        val globe = GlobeView(context).apply {
            contentDescription = "대륙 지구본"
            colorScheme = GlobeView.ColorScheme.SUBREGION
            activeContinentId = continent.id
            focusOnContinent(continent, map.fitZoom(continent))
        }
        globeCard.addView(
            globe,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(context, 330f))
        )
        col.addView(globeCard)
        col.addView(
            Ui.text(
                context,
                "${withSubjectParticle(continent.ko)} 확대돼 보여요. 세부 지역 색을 확인하고 아래에서 고르세요.",
                12f,
                Ui.MUTED,
                gravity = Gravity.CENTER
            ).apply { setPadding(0, Ui.dp(context, 6f), 0, Ui.dp(context, 12f)) }
        )

        subs.forEach { sub ->
            val allPool = GlobeRegions.countriesIn(sub.id)
            val pool = if (blacklist.isEmpty()) allPool else allPool.filter { it.code !in blacklist }
            val count = pool.size
            val totalInSub = allPool.size
            val excluded = totalInSub - count
            val examples = when {
                count == 0 -> BlacklistText.LEVEL_ALL_DONE
                count > 3 -> pool.take(2).joinToString("·") { it.ko } + " 등"
                else -> pool.joinToString("·") { it.ko }
            }
            val card = Ui.card(context, 16f, 13f).apply {
                contentDescription = "세부 지역: ${sub.ko}"
                isClickable = true
                isFocusable = true
                if (count == 0) alpha = 0.6f
                setOnClickListener {
                    Sfx.button()
                    onSubregion(sub)
                }
            }
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(swatch(context, sub.color, 26f))
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            texts.addView(Ui.text(context, sub.ko, 19f, Ui.TEXT, bold = true))
            texts.addView(
                Ui.text(
                    context,
                    if (excluded > 0) "$examples · ${count}/${totalInSub}개국" else "$examples · ${count}개국",
                    12.5f,
                    Ui.MUTED
                ).apply { setPadding(0, Ui.dp(context, 2f), 0, 0) }
            )
            if (excluded > 0 && count > 0) {
                texts.addView(
                    Ui.text(context, BlacklistText.levelExcluded(excluded), 11.5f, Ui.MUTED)
                        .apply { setPadding(0, Ui.dp(context, 2f), 0, 0) }
                )
            }
            row.addView(texts)
            row.addView(Ui.text(context, " ›", 24f, Ui.MUTED, gravity = Gravity.CENTER))
            card.addView(row)
            col.addView(card)
            col.addView(Ui.spacing(context, 10f))
        }
    }

    // ------------------------------------------------------------ 퀴즈

    fun quiz(
        context: Context,
        run: GlobeQuizRun,
        combo: Int,
        onChoose: (Int) -> Unit,
        onNext: () -> Unit,
        onBack: () -> Unit
    ): ScrollView {
        val q = run.question
        val answered = run.answered
        val map = GlobeData.get(context)

        val scroll = Ui.screen(context) { col ->
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            header.addView(StudyScreens.backLink(context, "← 그만하기", onBack))
            header.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
            header.addView(Ui.text(context, "${run.current + 1} / ${run.total}", 15f, Ui.TEXT, bold = true))
            col.addView(header)
            col.addView(Ui.spacing(context, 2f))

            val title: String
            val subtitle: String
            if (run.kind == GlobeQuizKind.REGION) {
                val sub = GlobeRegions.subregion(run.subregionId ?: "")
                val cont = sub?.let { GlobeRegions.continent(it.continentId) }
                title = "🧩 ${sub?.ko ?: ""} 퀴즈"
                subtitle = "${cont?.ko ?: ""} · ${sub?.ko ?: ""}"
            } else {
                val cont = run.continentId?.let { GlobeRegions.continent(it) }
                title = "🎲 랜덤 퀴즈"
                subtitle = if (q is GlobeQuestion.ContinentQ) "대륙 모양을 보고 맞혀 보세요"
                else "${cont?.ko ?: ""} 나라 이어 맞히기"
            }
            col.addView(Ui.text(context, title, 23f, Ui.TEXT, bold = true))
            col.addView(
                Ui.text(context, subtitle, 13f, Ui.MUTED).apply {
                    setPadding(0, Ui.dp(context, 2f), 0, Ui.dp(context, 8f))
                }
            )

            // 연속 정답 콤보
            val comboRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            comboRow.addView(
                Ui.text(context, Combo.label(combo), 15f, if (combo > 0) Ui.ACCENT else Ui.MUTED, bold = combo > 0)
            )
            Combo.milestoneMessage(combo)?.let { msg ->
                comboRow.addView(Ui.text(context, "  🎉 $msg", 15f, Ui.ACCENT, bold = true))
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
            col.addView(Ui.spacing(context, 12f))

            // 문제 카드: 안내 문구 + 지구본
            val card = Ui.card(context, 12f, 12f)
            card.addView(
                Ui.text(
                    context,
                    if (q is GlobeQuestion.ContinentQ) "이 대륙은 어디일까요?"
                    else "색으로 강조된 나라의 이름은?",
                    15f,
                    Ui.TEXT,
                    bold = true,
                    gravity = Gravity.CENTER
                ).apply { setPadding(0, Ui.dp(context, 2f), 0, Ui.dp(context, 8f)) }
            )
            val globe = GlobeView(context).apply {
                contentDescription = "퀴즈 지구본"
                labelsEnabled = false
                when (q) {
                    is GlobeQuestion.ContinentQ -> {
                        silhouetteContinentId = q.continent.id
                        setCamera(q.continent.centerLon, q.continent.centerLat, map.fitZoom(q.continent))
                    }
                    is GlobeQuestion.CountryQ -> {
                        highlightCode = q.country.code
                        focusContinentId = run.continentId
                        focusSubregionId = if (run.kind == GlobeQuizKind.REGION) run.subregionId else null
                        val gc = map.country(q.country.code)
                        val lon = gc?.labelLon ?: 0f
                        val lat = (gc?.labelLat ?: 0f).coerceIn(-60f, 60f)
                        setCamera(lon, lat, quizZoomFor(gc))
                    }
                }
            }
            card.addView(
                globe,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(context, 300f))
            )
            card.addView(
                Ui.text(
                    context,
                    if (q is GlobeQuestion.ContinentQ) "대륙 모양만 보고 이름을 고르세요."
                    else "지구본은 손으로 돌리고 확대할 수 있어요.",
                    11.5f,
                    Ui.MUTED,
                    gravity = Gravity.CENTER
                ).apply { setPadding(0, Ui.dp(context, 4f), 0, 0) }
            )
            col.addView(card)
            col.addView(Ui.spacing(context, 12f))

            // 보기
            when (q) {
                is GlobeQuestion.ContinentQ -> {
                    val opts = q.continentOptions
                    for (rowStart in 0 until opts.size step 2) {
                        val row = LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        for (i in rowStart until minOf(rowStart + 2, opts.size)) {
                            if (i > rowStart) row.addView(View(context).apply {
                                layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 10f), 1)
                            })
                            row.addView(
                                textOption(
                                    context,
                                    opts[i].ko,
                                    i,
                                    q.answerIndex,
                                    run.chosenIndex,
                                    run.answered,
                                    onChoose
                                ),
                                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                            )
                        }
                        col.addView(row)
                        col.addView(Ui.spacing(context, 10f))
                    }
                }
                is GlobeQuestion.CountryQ -> {
                    q.countryOptions.forEachIndexed { i, c ->
                        col.addView(textOption(context, c.ko, i, q.answerIndex, run.chosenIndex, run.answered, onChoose))
                        col.addView(Ui.spacing(context, 10f))
                    }
                }
            }

            if (answered) {
                col.addView(Ui.spacing(context, 2f))
                col.addView(feedbackCard(context, run, combo))
                col.addView(Ui.spacing(context, 12f))
                col.addView(
                    Ui.actionButton(
                        context,
                        if (run.isLast) "결과 보기" else "다음 문제 →",
                        filled = true,
                        onClick = onNext
                    ).apply { layoutParams = Ui.matchWidth() }
                )
            }
        }
        if (answered) {
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
        return scroll
    }

    private fun stateOf(i: Int, answerIndex: Int, chosenIndex: Int, answered: Boolean): OptionState = when {
        !answered -> OptionState.NORMAL
        i == answerIndex -> OptionState.CORRECT
        i == chosenIndex -> OptionState.WRONG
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
        i: Int,
        answerIndex: Int,
        chosenIndex: Int,
        answered: Boolean,
        onChoose: (Int) -> Unit
    ): TextView {
        val state = stateOf(i, answerIndex, chosenIndex, answered)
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
        val enabled = !answered
        return Ui.text(context, prefix + label, 18f, color, bold = true, gravity = Gravity.CENTER).apply {
            contentDescription = "보기 ${i + 1}"
            setPadding(Ui.dp(context, 10f), Ui.dp(context, 16f), Ui.dp(context, 10f), Ui.dp(context, 16f))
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

    private fun feedbackCard(context: Context, run: GlobeQuizRun, combo: Int): LinearLayout {
        val q = run.question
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
                    Ui.text(context, "🎉 ${combo}연속 정답! $msg", 20f, Ui.ACCENT, bold = true, gravity = Gravity.CENTER)
                        .apply { setPadding(0, 0, 0, Ui.dp(context, 10f)) }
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
        when (q) {
            is GlobeQuestion.ContinentQ -> {
                card.addView(
                    Ui.text(context, "${q.continent.ko} · ${q.continent.en}", 22f, Ui.TEXT, bold = true).apply {
                        setPadding(0, Ui.dp(context, 8f), 0, 0)
                    }
                )
            }
            is GlobeQuestion.CountryQ -> {
                val correct: Country = q.country
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, Ui.dp(context, 8f), 0, 0)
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
                        setPadding(0, Ui.dp(context, 8f), 0, 0)
                    }
                )
                if (correct.note.isNotBlank()) {
                    card.addView(
                        Ui.text(context, correct.note, 13f, Ui.MUTED).apply {
                            setPadding(0, Ui.dp(context, 6f), 0, 0)
                        }
                    )
                }
            }
        }
        return card
    }

    // ------------------------------------------------------------ 결과

    fun result(
        context: Context,
        run: GlobeQuizRun,
        onRetry: () -> Unit,
        onChangeScope: () -> Unit,
        onHome: () -> Unit
    ): ScrollView = Ui.screen(context) { col ->
        col.addView(Ui.spacing(context, 10f))
        val subtitle = if (run.kind == GlobeQuizKind.REGION) {
            val sub = GlobeRegions.subregion(run.subregionId ?: "")
            val cont = sub?.let { GlobeRegions.continent(it.continentId) }
            "🧩 ${cont?.ko ?: ""} · ${sub?.ko ?: ""} 퀴즈"
        } else {
            val cont = run.continentId?.let { GlobeRegions.continent(it) }
            "🎲 랜덤 퀴즈 · ${cont?.ko ?: ""}"
        }
        col.addView(Ui.text(context, "결과", 14f, Ui.MUTED))
        col.addView(
            Ui.text(context, subtitle, 15f, Ui.TEXT, bold = true).apply {
                setPadding(0, Ui.dp(context, 4f), 0, Ui.dp(context, 14f))
            }
        )
        val scoreCard = Ui.card(context, 18f, 20f).apply { gravity = Gravity.CENTER_HORIZONTAL }
        scoreCard.addView(
            Ui.text(context, "${run.score} / ${run.total}", 46f, Ui.ACCENT, bold = true, gravity = Gravity.CENTER)
        )
        scoreCard.addView(
            Ui.text(context, Screens.scoreMessage(run.score, run.total), 18f, Ui.TEXT, bold = true, gravity = Gravity.CENTER)
                .apply { setPadding(0, Ui.dp(context, 4f), 0, 0) }
        )
        col.addView(scoreCard)
        col.addView(Ui.spacing(context, 14f))

        col.addView(
            Ui.actionButton(context, "같은 범위 다시 풀기", filled = true, onClick = onRetry).apply {
                layoutParams = Ui.matchWidth()
            }
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            Ui.actionButton(
                context,
                if (run.kind == GlobeQuizKind.REGION) "다른 세부 지역 고르기" else "지구본 메뉴로",
                onClick = onChangeScope
            ).apply { layoutParams = Ui.matchWidth() }
        )
        col.addView(Ui.spacing(context, 10f))
        col.addView(
            Ui.actionButton(context, "처음으로", onClick = onHome).apply { layoutParams = Ui.matchWidth() }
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
            wrong.forEachIndexed { n, (q, chosenIdx) ->
                col.addView(wrongCard(context, q, chosenIdx, n + 1))
                col.addView(Ui.spacing(context, 10f))
            }
        }
    }

    /** 퀴즈에서 강조한 나라를 얼마나 확대할지: 작은 나라일수록 더 가까이. */
    private fun quizZoomFor(c: com.moongyeong.flagcapitalquiz.data.GlobeCountry?): Float = when {
        c == null -> 2.5f
        c.tiny || !c.hasPolygon -> 4.2f
        c.areaDeg2 >= 300f -> 2.0f
        c.areaDeg2 >= 80f -> 2.3f
        c.areaDeg2 >= 25f -> 2.8f
        c.areaDeg2 >= 8f -> 3.4f
        c.areaDeg2 >= 2.5f -> 4.0f
        else -> 4.8f
    }

    private fun wrongCard(context: Context, q: GlobeQuestion, chosenIndex: Int, number: Int): LinearLayout {
        val card = Ui.card(context, 14f, 12f)
        when (q) {
            is GlobeQuestion.ContinentQ -> {
                val chosen = q.continentOptions.getOrNull(chosenIndex)
                card.addView(Ui.text(context, "정답 대륙  ${q.continent.ko} · ${q.continent.en}", 16f, Ui.TEXT, bold = true))
                if (chosen != null) {
                    card.addView(
                        Ui.text(context, "내 답  ${chosen.ko}", 14f, Ui.DANGER_TEXT).apply {
                            setPadding(0, Ui.dp(context, 5f), 0, 0)
                        }
                    )
                }
            }
            is GlobeQuestion.CountryQ -> {
                val correct = q.country
                val chosen = q.countryOptions.getOrNull(chosenIndex)
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                row.addView(FrameLayout(context).apply {
                    layoutParams = LinearLayout.LayoutParams(Ui.dp(context, 56f), Ui.dp(context, 40f))
                    addView(Flags.view(context, correct.code, 30f, imageHeightDp = 28f))
                })
                val texts = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                texts.addView(Ui.text(context, "정답  ${correct.ko}", 16f, Ui.TEXT, bold = true))
                texts.addView(Ui.text(context, correct.en, 12.5f, Ui.MUTED))
                texts.addView(
                    Ui.text(context, "수도  ${correct.capitalKo} · ${correct.capitalEn}", 13.5f, Ui.MUTED).apply {
                        setPadding(0, Ui.dp(context, 3f), 0, 0)
                    }
                )
                if (chosen != null) {
                    texts.addView(
                        Ui.text(context, "내 답  ${chosen.ko}", 14f, Ui.DANGER_TEXT).apply {
                            setPadding(0, Ui.dp(context, 5f), 0, 0)
                        }
                    )
                }
                row.addView(texts)
                card.addView(row)
            }
        }
        return card
    }
}
