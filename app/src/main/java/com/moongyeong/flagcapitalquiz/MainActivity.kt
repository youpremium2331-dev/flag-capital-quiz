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
import com.moongyeong.flagcapitalquiz.data.ProgressStore
import com.moongyeong.flagcapitalquiz.quiz.CollectionOrder
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizCollection
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.CodexScreens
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
        FAVORITES, WRONG_NOTES, COLLECTION_SETUP,
        CODEX, CODEX_DETAIL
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
                    Screen.FAVORITES, Screen.WRONG_NOTES, Screen.CODEX -> showHome()
                    Screen.COLLECTION_SETUP -> showCollection(setupCollection)
                    Screen.CODEX_DETAIL -> showCodex()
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
                onCodex = { showCodex() }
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
                onBack = { showHome() }
            )
        )
    }

    private fun startQuiz(selected: GameMode, level: Int) {
        mode = selected
        run = QuizRun(
            mode = selected,
            level = level,
            questions = QuizEngine.buildQuiz(selected, level, Random.Default)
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
                favorite = store.isFavorite(current.question.country.code),
                onFavorite = {
                    confirmFavoriteToggle(current.question.country) { showQuiz() }
                }
            )
        )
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
        val count = when (collection) {
            QuizCollection.FAVORITES -> store.favorites.size
            QuizCollection.WRONG_NOTES -> store.wrongNotes.size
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
        val targets = when (collection) {
            QuizCollection.FAVORITES -> store.favoriteCountries()
            QuizCollection.WRONG_NOTES -> store.wrongCountries()
        }
        if (targets.isEmpty()) return showCollection(collection)
        mode = selected
        run = QuizRun(
            mode = selected,
            level = 0,
            questions = QuizEngine.buildCollectionQuiz(selected, targets, collectionOrder, Random.Default),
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
                onBack = { showHome() }
            )
        )
    }

    private fun showCodexDetail() {
        val country = codexDetailCountry ?: return showCodex()
        screen = Screen.CODEX_DETAIL
        render(CodexScreens.detail(this, country) { showCodex() })
    }
}
