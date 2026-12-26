package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.moongyeong.flagcapitalquiz.R

/**
 * 짧은 효과음 3종(버튼 탭 · 정답 · 오답)을 SoundPool 로 지연 없이 재생한다.
 *
 * - `res/raw/sfx_button.wav`  : button4_soft_02 원본 그대로
 * - `res/raw/sfx_correct.wav` : correct_01 원본 그대로
 * - `res/raw/sfx_wrong.wav`   : wrong_09 원본을 볼륨 0.55(-5.2dB)로 줄여 변환한 것
 *
 * 인터넷·권한 없이 재생되고, 소리를 낼 수 없는 환경(단위 테스트 등)에서는 조용히 넘어간다.
 */
object Sfx {
    private const val MAX_STREAMS = 4
    private var pool: SoundPool? = null
    private var buttonId = 0
    private var correctId = 0
    private var wrongId = 0

    /** 앱 시작 때 한 번 불러 세 효과음을 미리 메모리로 읽어 둔다. */
    fun init(context: Context) {
        if (pool != null) return
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build()
            buttonId = sp.load(context.applicationContext, R.raw.sfx_button, 1)
            correctId = sp.load(context.applicationContext, R.raw.sfx_correct, 1)
            wrongId = sp.load(context.applicationContext, R.raw.sfx_wrong, 1)
            pool = sp
        } catch (_: Throwable) {
            pool = null
        }
    }

    fun button() = play(buttonId)

    fun correct() = play(correctId)

    fun wrong() = play(wrongId)

    private fun play(id: Int) {
        if (id == 0) return
        try {
            pool?.play(id, 1f, 1f, 1, 0, 1f)
        } catch (_: Throwable) {
            // 소리 재생이 안 되는 환경에서는 조용히 넘어간다.
        }
    }

    /** 테스트 사이에 상태를 비운다. */
    fun resetForTest() {
        try {
            pool?.release()
        } catch (_: Throwable) {
        }
        pool = null
        buttonId = 0
        correctId = 0
        wrongId = 0
    }
}
