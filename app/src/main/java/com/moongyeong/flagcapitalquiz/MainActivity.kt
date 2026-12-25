package com.moongyeong.flagcapitalquiz

import android.os.Build
import android.os.Bundle
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.moongyeong.flagcapitalquiz.quiz.GameMode
import com.moongyeong.flagcapitalquiz.quiz.QuizEngine
import com.moongyeong.flagcapitalquiz.quiz.QuizRun
import com.moongyeong.flagcapitalquiz.ui.Screens
import com.moongyeong.flagcapitalquiz.ui.Ui
import kotlin.random.Random

/**
 * 앱의 유일한 Activity. 화면은 모드 선택 → 난이도 선택 → 문제(10개) → 결과 순서다.
 * 상태를 저장하지 않는 짧은 한 판이라 화면 회전은 세로 고정(manifest)으로 막아 두었다.
 */
class MainActivity : ComponentActivity() {

    private enum class Screen { HOME, LEVEL, QUIZ, RESULT }

    private lateinit var content: FrameLayout
    private var screen: Screen = Screen.HOME
    private var mode: GameMode = GameMode.FLAG_TO_COUNTRY
    private var run: QuizRun? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = false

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
                    Screen.QUIZ -> showLevel(mode)
                    Screen.RESULT -> showLevel(mode)
                }
            }
        })

        showHome()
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

    private fun showHome() {
        screen = Screen.HOME
        run = null
        render(Screens.home(this) { selected ->
            mode = selected
            showLevel(selected)
        })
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
                onChoose = { option ->
                    if (current.choose(option) != null) showQuiz()
                },
                onNext = {
                    if (!current.advance()) showResult() else showQuiz()
                }
            )
        )
    }

    private fun showResult() {
        val current = run ?: return showHome()
        screen = Screen.RESULT
        render(
            Screens.result(
                context = this,
                run = current,
                onRetry = { startQuiz(current.mode, current.level) },
                onChangeLevel = { showLevel(current.mode) },
                onHome = { showHome() }
            )
        )
    }
}
