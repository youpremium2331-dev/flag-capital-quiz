package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.moongyeong.flagcapitalquiz.data.CountryBank

/**
 * 국기 그리기.
 *
 * 기본은 국기 이모지(지역지표 문자 두 개)다. 기기의 시스템 글꼴에 국기 이모지가 없으면
 * 두 글자가 따로 떨어진 글자로 보이므로, 시작할 때 [Paint.hasGlyph] 로 확인해서 없으면
 * 앱에 넣어 둔 국기 PNG(`res/drawable-nodpi/flag_<code>.png`, flagcdn.com)로 그린다.
 */
object Flags {

    /** 테스트에서 강제로 이모지/그림을 고를 때 쓴다. null 이면 기기 글꼴을 확인한다. */
    @Volatile
    var emojiOverride: Boolean? = null

    @Volatile
    private var cached: Boolean? = null

    fun resetCacheForTest() {
        cached = null
    }

    fun emojiSupported(context: Context): Boolean {
        emojiOverride?.let { return it }
        cached?.let { return it }
        val ok = computeEmojiSupport()
        cached = ok
        return ok
    }

    private fun computeEmojiSupport(): Boolean = try {
        val paint = Paint().apply { typeface = Typeface.DEFAULT }
        paint.hasGlyph(CountryBank.flagEmoji("jp")) && paint.hasGlyph(CountryBank.flagEmoji("gb"))
    } catch (t: Throwable) {
        false
    }

    fun resId(context: Context, code: String): Int =
        context.resources.getIdentifier("flag_$code", "drawable", context.packageName)

    /** 도감 격자용 작은 국기 그림(160px 폭, `flag_thumb_<code>.png`). */
    fun thumbResId(context: Context, code: String): Int =
        context.resources.getIdentifier("flag_thumb_$code", "drawable", context.packageName)

    /**
     * 이 나라를 이모지로 그릴 수 있는지. 기기 글꼴에 국기 이모지가 있어야 하고,
     * ISO 3166-1 에 정식 코드가 없는 코소보(`xk`)는 글꼴에 없을 수 있어 늘 번들 PNG 를 쓴다.
     */
    fun canUseEmoji(context: Context, code: String): Boolean =
        code != "xk" && (emojiOverride ?: emojiSupported(context))

    /**
     * 국기 하나를 그리는 View.
     * 이모지일 때는 [sizeSp] 크기의 글자, 그림일 때는 높이 [imageHeightDp] 의 이미지.
     * 부모가 FrameLayout 이면 가운데에 놓이도록 LayoutParams 를 맞춰 준다.
     */
    fun view(
        context: Context,
        code: String,
        sizeSp: Float,
        imageHeightDp: Float = sizeSp * 0.62f,
        useEmoji: Boolean = canUseEmoji(context, code)
    ): View = if (useEmoji) {
        TextView(context).apply {
            text = CountryBank.flagEmoji(code)
            textSize = sizeSp
            setTextColor(Color.WHITE)
            includeFontPadding = false
            gravity = Gravity.CENTER
            contentDescription = "국기"
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
    } else {
        ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val id = resId(context, code)
            if (id != 0) setImageResource(id)
            contentDescription = "국기"
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(context, imageHeightDp),
                Gravity.CENTER
            )
        }
    }

    /**
     * 도감 격자처럼 작은 칸에 쓰는 국기 View. 이모지를 못 쓰면 160px 썸네일 PNG 로 그린다.
     * 197장을 한 화면에 펼쳐도 메모리를 아끼도록 원본 640px 대신 썸네일을 읽는다.
     */
    fun thumb(
        context: Context,
        code: String,
        sizeSp: Float,
        imageHeightDp: Float = sizeSp * 0.62f,
        useEmoji: Boolean = canUseEmoji(context, code)
    ): View = if (useEmoji) {
        TextView(context).apply {
            text = CountryBank.flagEmoji(code)
            textSize = sizeSp
            setTextColor(Color.WHITE)
            includeFontPadding = false
            gravity = Gravity.CENTER
            contentDescription = "국기"
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }
    } else {
        ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val thumbId = thumbResId(context, code)
            val id = if (thumbId != 0) thumbId else resId(context, code)
            if (id != 0) setImageResource(id)
            contentDescription = "국기"
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(context, imageHeightDp),
                Gravity.CENTER
            )
        }
    }

    /** 국기를 가운데에 담는 FrameLayout 상자. 높이는 이모지 크기에 맞춰 정한다. */
    fun box(
        context: Context,
        code: String,
        sizeSp: Float,
        boxHeightDp: Float,
        imageHeightDp: Float = boxHeightDp * 0.72f,
        useEmoji: Boolean = canUseEmoji(context, code)
    ): FrameLayout = FrameLayout(context).apply {
        layoutParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            Ui.dp(context, boxHeightDp)
        )
        addView(view(context, code, sizeSp, imageHeightDp, useEmoji))
    }
}
