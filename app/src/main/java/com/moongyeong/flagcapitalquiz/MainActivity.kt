package com.moongyeong.flagcapitalquiz

import android.app.AlertDialog
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.moongyeong.flagcapitalquiz.data.Country
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.data.ProgressStore
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuestion
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizEngine
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizKind
import com.moongyeong.flagcapitalquiz.quiz.GlobeQuizRun
import com.moongyeong.flagcapitalquiz.quiz.QuizCollection
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.BlacklistText
import com.moongyeong.flagcapitalquiz.ui.CodexScreens
import com.moongyeong.flagcapitalquiz.ui.GlobeScreens
import com.moongyeong.flagcapitalquiz.ui.GlobeView
import com.moongyeong.flagcapitalquiz.ui.Screens
import com.moongyeong.flagcapitalquiz.ui.Sfx
import com.moongyeong.flagcapitalquiz.ui.StudyScreens
import com.moongyeong.flagcapitalquiz.ui.Ui
import kotlin.random.Random

/**
 * 앱의 유일한 Activity.
 * 화면 흐름: 홈 → (난이도 선택 → 문제 10개 → 결과)
 *                 → (즐겨찾기 모음 / 오답 노트 → 출제 순서·모드 선택 → 문제 → 결과)
 *                 → (도감 → 상세)
 * 상태는 [ProgressStore] 에 저장해 앱을 껐다 켜도 즐겨찾기·오답 노트·연속 정답이 이어진다.
 */
class MainActivity : ComponentActivity() {

    private enum class Screen {
        HOME, LEVEL, QUIZ, RESULT,
        FAVORITES, WRONG_NOTES, BLACKLIST, COLLECTION_SETUP,
        CODEX, CODEX_DETAIL,
        GLOBE_MENU, GLOBE_VIEW, GLOBE_CONTINENT_PICK, GLOBE_SUBREGION_PICK,
        GLOBE_QUIZ, GLOBE_RESULT
    }

    private lateinit var content: FrameLayout
    private lateinit var store: ProgressStore
    private var screen: Screen = Screen.HOME
    private var mode: GameMode = GameMode.FLAG_TO_COUNTRY
    private var run: QuizRun? = null
    private var collectionOrder: CollectionOrder = CollectionOrder.RANDOM
    private var setupCollection: QuizCollection = QuizCollection.FAVORITES
    private var codexFilter: Int = 0
    private var codexGrid: Boolean = false
    private var codexPage: Int = 0
    private var codexDetailCountry: Country? = null

    // v0.3.0 지구본 상태(화면을 다시 그려도 카메라·퀴즈가 이어지도록 Activity 에 둔다)
    private var globeLon: Float = GlobeView.DEFAULT_LON
    private var globeLat: Float = GlobeView.DEFAULT_LAT
    private var globeZoom: Float = 1f
    private var globeScheme: GlobeView.ColorScheme = GlobeView.ColorScheme.CONTINENT
    private var globeFlat: Boolean = false
    private var globeRun: GlobeQuizRun? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false

        store = ProgressStore(this)
        Sfx.init(this)

        content = FrameLayout(this).apply { setBackgroundColor(Ui.BG) }
        setContentView(content)
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(0, bars.top, 0, maxOf(bars.bottom, ime.bottom))
            insets
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (screen) {
                    Screen.HOME -> finish()
                    Screen.LEVEL -> showHome()
                    Screen.QUIZ -> leaveQuiz()
                    Screen.RESULT -> leaveQuiz()
                    Screen.FAVORITES, Screen.WRONG_NOTES, Screen.BLACKLIST, Screen.CODEX -> showHome()
                    Screen.COLLECTION_SETUP -> showCollection(setupCollection)
                    Screen.CODEX_DETAIL -> showCodex()
                    Screen.GLOBE_MENU -> showHome()
                    Screen.GLOBE_VIEW -> showGlobeMenu()
                    Screen.GLOBE_CONTINENT_PICK -> showGlobeMenu()
                    Screen.GLOBE_SUBREGION_PICK -> showGlobeContinentPick()
                    Screen.GLOBE_QUIZ -> leaveGlobeQuiz()
                    Screen.GLOBE_RESULT -> leaveGlobeQuiz()
                }
            }
        })

        showHome()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) Sfx.resetForTest()
    }

    private fun render(view: android.view.View) {
        content.removeAllViews()
        content.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
    }

    // ------------------------------------------------------------ 홈 · 난이도 · 문제

    private fun showHome() {
        screen = Screen.HOME
        run = null
        render(
            Screens.home(
                context = this,
                favoriteCount = store.favorites.size,
                wrongCount = store.wrongNotes.size,
                onFavorites = { showFavorites() },
                onWrongNotes = { showWrongNotes() },
                onCodex = { showCodex() },
                onGlobe = { showGlobeMenu() },
                blacklistCount = store.blacklist.size,
                onBlacklist = { showBlacklist() }
            ) { selected ->
                mode = selected
                showLevel(selected)
            }
        )
    }

    private fun showLevel(selected: GameMode) {
        screen = Screen.LEVEL
        mode = selected
        run = null
        render(
            Screens.level(
                context = this,
                mode = selected,
                onLevel = { level -> startQuiz(selected, level) },
                onBack = { showHome() },
                blacklist = store.blacklist.toSet()
            )
        )
    }

    private fun startQuiz(selected: GameMode, level: Int) {
        mode = selected
        val blacklist = store.blacklist.toSet()
        val available = QuizEngine.eligibleCountries(level, blacklist).size
        if (available < QuizEngine.OPTION_COUNT) {
            showBlockedDialog(available)
            return
        }
        run = QuizRun(
            mode = selected,
            level = level,
            questions = QuizEngine.buildQuiz(selected, level, Random.Default, blacklist = blacklist)
        )
        showQuiz()
    }

    private fun showQuiz() {
        val current = run ?: return showHome()
        screen = Screen.QUIZ
        render(
            Screens.quiz(
                context = this,
                run = current,
                onChoose = { option -> handleChoose(current, option) },
                onNext = {
                    if (!current.advance()) showResult() else showQuiz()
                },
                combo = store.combo,
                blacklisted = store.isBlacklisted(current.question.country.code),
                onBlacklist = {
                    store.toggleBlacklist(current.question.country.code)
                    showQuiz()
                },
                favorite = store.isFavorite(current.question.country.code),
                onFavorite = {
                    confirmFavoriteToggle(current.question.country) { showQuiz() }
                }
            )
        )
    }

    /** 정복한 문제만 남았거나(0개국) 빼고 나면 4개국 미만이라 퀴즈를 시작할 수 없을 때 안내한다. */
    private fun showBlockedDialog(available: Int) {
        val builder = AlertDialog.Builder(this)
        if (available <= 0) {
            builder
                .setTitle(BlacklistText.BLOCKED_TITLE_ALL)
                .setMessage(BlacklistText.blockedMessageAll())
        } else {
            builder
                .setTitle(BlacklistText.BLOCKED_TITLE_UNDER_FOUR)
                .setMessage(BlacklistText.blockedMessageUnderFour(available))
        }
        builder.setPositiveButton("확인", null).show()
    }

    private fun handleChoose(current: QuizRun, option: Int) {
        val correct = current.choose(option) ?: return
        val code = current.question.country.code
        store.recordAnswer(
            code = code,
            correct = correct,
            removeWrongOnCorrect = current.collection == QuizCollection.WRONG_NOTES
        )
        if (correct) Sfx.correct() else Sfx.wrong()
        showQuiz()
    }

    /** 문제 화면·결과 화면에서 뒤로: 난이도 퀴즈면 난이도 선택으로, 모음 퀴즈면 설정으로. */
    private fun leaveQuiz() {
        val current = run
        if (current?.collection == null) {
            showLevel(current?.mode ?: mode)
        } else {
            showCollectionSetup(current.collection)
        }
    }

    private fun showResult() {
        val current = run ?: return showHome()
        screen = Screen.RESULT
        render(
            Screens.result(
                context = this,
                run = current,
                onRetry = {
                    if (current.collection == null) {
                        startQuiz(current.mode, current.level)
                    } else {
                        startCollectionQuiz(current.collection, current.mode)
                    }
                },
                onChangeLevel = {
                    if (current.collection == null) showLevel(current.mode)
                    else showCollectionSetup(current.collection)
                },
                onHome = { showHome() }
            )
        )
    }

    // ------------------------------------------------------------ 즐겨찾기 · 오답 노트

    private fun showFavorites() {
        screen = Screen.FAVORITES
        run = null
        render(
            StudyScreens.favorites(
                context = this,
                countries = store.favoriteCountries(),
                onQuiz = { showCollectionSetup(QuizCollection.FAVORITES) },
                onRemove = { country ->
                    confirmFavoriteToggle(country) { showFavorites() }
                },
                onBack = { showHome() }
            )
        )
    }

    private fun showBlacklist() {
        screen = Screen.BLACKLIST
        run = null
        render(
            StudyScreens.blacklist(
                context = this,
                countries = store.blacklistedCountries(),
                onRemove = { country ->
                    store.removeBlacklist(country.code)
                    showBlacklist()
                },
                onBack = { showHome() }
            )
        )
    }

    private fun showWrongNotes() {
        screen = Screen.WRONG_NOTES
        run = null
        render(
            StudyScreens.wrongNotes(
                context = this,
                countries = store.wrongCountries(),
                onQuiz = { showCollectionSetup(QuizCollection.WRONG_NOTES) },
                onBack = { showHome() }
            )
        )
    }

    private fun showCollection(collection: QuizCollection) {
        when (collection) {
            QuizCollection.FAVORITES -> showFavorites()
            QuizCollection.WRONG_NOTES -> showWrongNotes()
        }
    }

    private fun showCollectionSetup(collection: QuizCollection) {
        setupCollection = collection
        val blacklist = store.blacklist.toSet()
        val count = when (collection) {
            QuizCollection.FAVORITES -> store.favoriteCountries().count { it.code !in blacklist }
            QuizCollection.WRONG_NOTES -> store.wrongCountries().count { it.code !in blacklist }
        }
        if (count == 0) {
            showCollection(collection)
            return
        }
        screen = Screen.COLLECTION_SETUP
        run = null
        render(
            StudyScreens.collectionSetup(
                context = this,
                collection = collection,
                count = count,
                order = collectionOrder,
                onOrder = { order ->
                    collectionOrder = order
                    showCollectionSetup(collection)
                },
                onMode = { selected -> startCollectionQuiz(collection, selected) },
                onBack = { showCollection(collection) }
            )
        )
    }

    private fun startCollectionQuiz(collection: QuizCollection, selected: GameMode) {
        val blacklist = store.blacklist.toSet()
        val targets = when (collection) {
            QuizCollection.FAVORITES -> store.favoriteCountries()
            QuizCollection.WRONG_NOTES -> store.wrongCountries()
        }.filter { it.code !in blacklist }
        if (targets.isEmpty()) return showCollection(collection)
        val available = CountryBank.countries.count { it.code !in blacklist }
        if (available < QuizEngine.OPTION_COUNT) {
            showBlockedDialog(available)
            return
        }
        mode = selected
        run = QuizRun(
            mode = selected,
            level = 0,
            questions = QuizEngine.buildCollectionQuiz(
                selected,
                targets,
                collectionOrder,
                Random.Default,
                blacklist = blacklist
            ),
            collection = collection
        )
        showQuiz()
    }

    /** 별 버튼 확인 다이얼로그. 아직 즐겨찾기가 아니면 추가, 이미 있으면 제거를 묻는다. */
    private fun confirmFavoriteToggle(country: Country, onChanged: () -> Unit) {
        val already = store.isFavorite(country.code)
        val builder = AlertDialog.Builder(this)
        if (!already) {
            builder
                .setTitle("즐겨찾기 하시겠습니까?")
                .setMessage("${country.ko} · ${country.en}")
                .setPositiveButton("추가") { _, _ ->
                    store.addFavorite(country.code)
                    onChanged()
                }
                .setNegativeButton("취소", null)
        } else {
            builder
                .setTitle("즐겨찾기에서 제거할까요?")
                .setMessage("${country.ko} · ${country.en}")
                .setPositiveButton("제거") { _, _ ->
                    store.removeFavorite(country.code)
                    onChanged()
                }
                .setNegativeButton("취소", null)
        }
        builder.show()
    }

    // ------------------------------------------------------------ 도감

    private fun showCodex() {
        screen = Screen.CODEX
        run = null
        val list = if (codexFilter == 0) CountryBank.countries else CountryBank.level(codexFilter)
        if (codexPage !in list.indices) codexPage = 0
        render(
            CodexScreens.codex(
                context = this,
                countries = list,
                filter = codexFilter,
                grid = codexGrid,
                page = codexPage,
                onFilter = { lv ->
                    codexFilter = lv
                    codexPage = 0
                    showCodex()
                },
                onToggleView = { grid ->
                    codexGrid = grid
                    showCodex()
                },
                onPage = { p ->
                    val current = if (codexFilter == 0) CountryBank.countries else CountryBank.level(codexFilter)
                    if (p in current.indices) {
                        codexPage = p
                        showCodex()
                    }
                },
                onOpen = { country ->
                    codexDetailCountry = country
                    showCodexDetail()
                },
                onBack = { showHome() },
                blacklist = store.blacklist.toSet()
            )
        )
    }

    private fun showCodexDetail() {
        val country = codexDetailCountry ?: return showCodex()
        screen = Screen.CODEX_DETAIL
        render(
            CodexScreens.detail(
                context = this,
                country = country,
                blacklisted = store.isBlacklisted(country.code),
                onBack = { showCodex() }
            )
        )
    }

    // ------------------------------------------------------------ 지구본 (v0.3.0)

    private fun showGlobeMenu() {
        screen = Screen.GLOBE_MENU
        run = null
        globeRun = null
        render(
            GlobeScreens.menu(
                context = this,
                onView = { showGlobeView() },
                onRegionQuiz = { showGlobeContinentPick() },
                onRandomQuiz = { startGlobeRandomQuiz() },
                onBack = { showHome() }
            )
        )
    }

    private fun showGlobeView() {
        screen = Screen.GLOBE_VIEW
        run = null
        render(
            GlobeScreens.viewer(
                context = this,
                initialLon = globeLon,
                initialLat = globeLat,
                initialZoom = globeZoom,
                initialScheme = globeScheme,
                initialFlat = globeFlat,
                onCameraChanged = { lon, lat, zoom ->
                    globeLon = lon
                    globeLat = lat
                    globeZoom = zoom
                },
                onModeChanged = { flat -> globeFlat = flat },
                onSchemeChanged = { scheme -> globeScheme = scheme },
                onBack = { showGlobeMenu() }
            )
        )
    }

    private fun showGlobeContinentPick() {
        screen = Screen.GLOBE_CONTINENT_PICK
        run = null
        globeRun = null
        render(
            GlobeScreens.continentPick(
                context = this,
                onContinent = { cont -> showGlobeSubregionPick(cont.id) },
                onBack = { showGlobeMenu() },
                blacklist = store.blacklist.toSet()
            )
        )
    }

    private fun showGlobeSubregionPick(continentId: String) {
        val cont = GlobeRegions.continent(continentId) ?: return showGlobeContinentPick()
        screen = Screen.GLOBE_SUBREGION_PICK
        run = null
        globeRun = null
        render(
            GlobeScreens.subregionPick(
                context = this,
                continent = cont,
                onSubregion = { sub -> startGlobeRegionQuiz(sub.id) },
                onBack = { showGlobeContinentPick() },
                blacklist = store.blacklist.toSet()
            )
        )
    }

    private fun startGlobeRegionQuiz(subregionId: String) {
        val blacklist = store.blacklist.toSet()
        val pool = GlobeQuizEngine.eligibleSubregionCountries(subregionId, blacklist)
        val available = CountryBank.countries.count { it.code !in blacklist }
        if (pool.isEmpty()) {
            showBlockedDialog(0)
            return
        }
        if (available < QuizEngine.OPTION_COUNT) {
            showBlockedDialog(available)
            return
        }
        globeRun = GlobeQuizEngine.buildRegionRun(subregionId, Random.Default, blacklist = blacklist)
        showGlobeQuiz()
    }

    private fun startGlobeRandomQuiz() {
        val blacklist = store.blacklist.toSet()
        val available = CountryBank.countries.count { it.code !in blacklist }
        if (GlobeQuizEngine.eligibleContinents(blacklist).isEmpty() || available < QuizEngine.OPTION_COUNT) {
            showBlockedDialog(if (available < QuizEngine.OPTION_COUNT) available else 0)
            return
        }
        globeRun = GlobeQuizEngine.buildRandomRun(Random.Default, blacklist = blacklist)
        showGlobeQuiz()
    }

    private fun showGlobeQuiz() {
        val current = globeRun ?: return showGlobeMenu()
        screen = Screen.GLOBE_QUIZ
        render(
            GlobeScreens.quiz(
                context = this,
                run = current,
                combo = store.combo,
                onChoose = { option -> handleGlobeChoose(current, option) },
                onNext = {
                    if (!current.advance()) showGlobeResult() else showGlobeQuiz()
                },
                onBack = { leaveGlobeQuiz() }
            )
        )
    }

    private fun handleGlobeChoose(current: GlobeQuizRun, option: Int) {
        val correct = current.choose(option) ?: return
        when (val q = current.question) {
            is GlobeQuestion.CountryQ -> store.recordAnswer(q.country.code, correct, removeWrongOnCorrect = false)
            is GlobeQuestion.ContinentQ -> store.recordCombo(correct)
        }
        if (correct) Sfx.correct() else Sfx.wrong()
        showGlobeQuiz()
    }

    /** 퀴즈·결과에서 뒤로: 지역 퀴즈면 그 대륙의 세부 지역 선택으로, 랜덤 퀴즈면 지구본 메뉴로. */
    private fun leaveGlobeQuiz() {
        val current = globeRun
        if (current != null && current.kind == GlobeQuizKind.REGION) {
            val continentId = GlobeRegions.subregion(current.subregionId ?: "")?.continentId
            if (continentId != null) {
                showGlobeSubregionPick(continentId)
                return
            }
        }
        showGlobeMenu()
    }

    private fun showGlobeResult() {
        val current = globeRun ?: return showGlobeMenu()
        screen = Screen.GLOBE_RESULT
        render(
            GlobeScreens.result(
                context = this,
                run = current,
                onRetry = {
                    if (current.kind == GlobeQuizKind.REGION) startGlobeRegionQuiz(current.subregionId ?: "")
                    else startGlobeRandomQuiz()
                },
                onChangeScope = {
                    if (current.kind == GlobeQuizKind.REGION) {
                        val cid = GlobeRegions.subregion(current.subregionId ?: "")?.continentId
                        if (cid != null) showGlobeSubregionPick(cid) else showGlobeContinentPick()
                    } else {
                        showGlobeMenu()
                    }
                },
                onHome = { showHome() }
            )
        )
    }
}
