package com.moongyeong.flagcapitalquiz.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.LruCache
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import com.moongyeong.flagcapitalquiz.data.ContinentInfo
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeCountry
import com.moongyeong.flagcapitalquiz.data.GlobeData
import com.moongyeong.flagcapitalquiz.data.GlobeMap
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import com.moongyeong.flagcapitalquiz.data.SubRegionInfo
import com.moongyeong.flagcapitalquiz.globe.GlobeMath
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * v0.3.0 3D 지구본.
 *
 * - 직교(정사) 투영으로 실제 구체를 직접 그린다(Canvas + Path, 인터넷·라이브러리 없음).
 * - 손가락 한 개로 자유 회전(경도·위도), 두 손가락으로 확대·축소(핀치). +/- 버튼은 화면에서 호출.
 * - 배율에 따라 표시가 달라진다:
 *     멀리서 → 대륙 이름 / 확대 → 대륙 이름 + 나라 이름(국기) / 더 확대 → 나라 이름 + 수도 이름(국기·대륙 포함)
 * - 나라를 누르면 [onCountryTapped] 로 코드를 알려 준다(화면 쪽에서 국기·이름 팝업을 띄운다).
 * - 색 구분: 대륙 색([ColorScheme.CONTINENT]) · 세부 지역 색([ColorScheme.SUBREGION]).
 * - 퀴즈: [highlightCode] 나라를 밝게 강조, [focusSubregionId]/[focusContinentId] 범위만 밝게,
 *   [silhouetteContinentId] 가 있으면 그 대륙 모양만 그린다(랜덤 퀴즈 첫 문제).
 *
 * v0.4.0:
 * - [flatMode] = true 이면 같은 나라 경계 데이터를 정적원통(Equirectangular) 평면 지도로 펼쳐 그린다.
 *   경도는 ±180° 를 넘어 끊김 없이 이어지고(고리를 창 밖으로 ±360° 옮겨 겹쳐 그림),
 *   줌 1 에서 세계 전체가 화면 가로폭에 꽉 차며, 카메라(경도·위도·배율)와 색 구분을 그대로 공유한다.
 * - 멀티터치(핀치)에서 손가락 하나를 떼는 순간의 카메라 튐을 막았다(활성 포인터 추적·기준점 재설정).
 *   회전 감도는 위도와 무관하게 완만하고 일관되게 바뀐다(1/cos 을 0.45 바닥으로 부드럽게 제한).
 */
class GlobeView(context: Context) : View(context) {

    enum class ColorScheme { CONTINENT, SUBREGION }
    enum class LabelTier { FAR, MID, NEAR }

    companion object {
        const val DEFAULT_LON = 80f
        const val DEFAULT_LAT = 20f
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 8f
        const val FAR_ZOOM = 1.9f
        const val NEAR_ZOOM = 3.4f

        /** 회전 감도 보정: 1 / (DRAG_LAT_FLOOR + (1 - DRAG_LAT_FLOOR) * cos(lat)). 0°에서 1배, 극 근처에서 약 2배. */
        const val DRAG_LAT_FLOOR = 0.45f

        /** 평면 지도에서 한 화면에 담는 경도 폭(도). zoom 1 이면 360° = 세계 전체. */
        const val FLAT_LON_SPAN = 360f

        // 바다·육지 색
        val OCEAN_CENTER = 0xFF3B7CC7.toInt()
        val OCEAN_MID = 0xFF1B4C86.toInt()
        val OCEAN_EDGE = 0xFF0A2344.toInt()
        val OTHER_LAND = 0xFF2B3445.toInt()
        val OTHER_BORDER = 0xFF3C4859.toInt()
        val DIM_LAND = 0xFF1A2230.toInt()
        val DIM_BORDER = 0xFF263042.toInt()
        val NORMAL_BORDER = 0xFF0B1422.toInt()
        val SILHOUETTE_FILL = 0xFFF2C14E.toInt()
        val SILHOUETTE_BORDER = 0xFF8A6420.toInt()
        val HIGHLIGHT_FILL = 0xFFFFE066.toInt()
        val HIGHLIGHT_BORDER = 0xFFFFFFFF.toInt()
        val HIGHLIGHT_GLOW = 0xFFFFC857.toInt()

        fun tierFor(zoom: Float): LabelTier = when {
            zoom < FAR_ZOOM -> LabelTier.FAR
            zoom < NEAR_ZOOM -> LabelTier.MID
            else -> LabelTier.NEAR
        }

        private fun blend(color: Int, base: Int, keep: Float): Int {
            val r = (Color.red(color) * keep + Color.red(base) * (1 - keep)).toInt()
            val g = (Color.green(color) * keep + Color.green(base) * (1 - keep)).toInt()
            val b = (Color.blue(color) * keep + Color.blue(base) * (1 - keep)).toInt()
            return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        }
    }

    // ------------------------------------------------------------ 카메라

    var lon0: Float = DEFAULT_LON
    var lat0: Float = DEFAULT_LAT
    var zoom: Float = MIN_ZOOM
        set(value) {
            val clamped = value.coerceIn(MIN_ZOOM, MAX_ZOOM)
            if (field == clamped) return
            field = clamped
            if (flatMode) lat0 = clampFlatLat(lat0)
            invalidate()
        }

    /** true 면 3D 지구본 대신 펼쳐진 평면 세계 지도(정적원통)로 그린다. 카메라·색 구분은 그대로 공유한다. */
    var flatMode: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            lat0 = if (value) clampFlatLat(lat0) else lat0.coerceIn(-85f, 85f)
            invalidate()
        }

    var colorScheme: ColorScheme = ColorScheme.CONTINENT
        set(value) { field = value; invalidate() }

    var labelsEnabled: Boolean = true
        set(value) { field = value; invalidate() }

    /** 랜덤 퀴즈 대륙 모양: 이 대륙만 색칠하고 나머지 나라는 그리지 않는다. */
    var silhouetteContinentId: String? = null
        set(value) { field = value; invalidate() }

    /** 보기 화면에서 고른 대륙만 세부 지역 색으로 밝게(나머지는 어둡게). */
    var activeContinentId: String? = null
        set(value) { field = value; invalidate() }

    /** 이 세부 지역만 밝게(퀴즈). */
    var focusSubregionId: String? = null
        set(value) { field = value; invalidate() }

    /** 이 대륙만 밝게(퀴즈). */
    var focusContinentId: String? = null
        set(value) { field = value; invalidate() }

    /** 강조할 나라 코드. */
    var highlightCode: String? = null
        set(value) { field = value; invalidate() }

    var onCameraChanged: ((lon: Float, lat: Float, zoom: Float) -> Unit)? = null
    var onCountryTapped: ((String?) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // ------------------------------------------------------------ 상태·버퍼

    private var mapRef: GlobeMap? = null
    private var scratchOut = FloatArray(0)
    private var scratchTmp = FloatArray(0)
    private val paths = ArrayList<Path>()
    private val pathFlags = ArrayList<Boolean>() // 그릴 고리가 있는지
    private val fillColors = ArrayList<Int>()
    private var catList = IntArray(0)
    private var otherPaths = ArrayList<Path>()
    /** 나라별 고리 경도 경계: [ring0.min, ring0.max, ring1.min, ring1.max, ...] */
    private var countryRingBounds: Array<FloatArray> = emptyArray()
    /** 197개국 밖 육지 고리 경계: [min0, max0, min1, max1, ...] */
    private var otherRingBounds: FloatArray = FloatArray(0)

    private var oceanPaint: Paint? = null
    private var oceanGradR = -1f
    private var oceanGradCx = -1f
    private var oceanGradCy = -1f
    private var glowPaint: Paint? = null
    private var glowGradR = -1f
    private var glowGradCx = -1f
    private var glowGradCy = -1f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
    }
    private val textOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.DEFAULT_BOLD
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
    }

    private val flagCache = object : LruCache<String, Bitmap>(64 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = max(1, value.byteCount / 1024)
    }

    private val occupied = ArrayList<RectF>()
    private val tmpRect = RectF()
    private val viewVec = FloatArray(3)
    private val geoVec = FloatArray(2)

    // ------------------------------------------------------------ 카메라 조작

    fun setCamera(lon: Float, lat: Float, zoomValue: Float, notify: Boolean = false) {
        lon0 = wrapLon(lon)
        zoom = zoomValue
        lat0 = if (flatMode) clampFlatLat(lat) else lat.coerceIn(-85f, 85f)
        if (notify) onCameraChanged?.invoke(lon0, lat0, this.zoom)
        invalidate()
    }

    /** +/- 버튼용. 중심을 기준으로 [factor] 배 확대(또는 축소). */
    fun zoomBy(factor: Float) {
        zoom = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        onCameraChanged?.invoke(lon0, lat0, zoom)
    }

    /** 대륙에 맞춘 카메라. 세부 지역 선택·퀴즈에서 쓴다. */
    fun focusOnContinent(continent: ContinentInfo, zoomValue: Float) {
        setCamera(continent.centerLon, continent.centerLat, zoomValue)
    }

    private fun wrapLon(lon: Float): Float {
        var v = lon
        while (v > 180f) v -= 360f
        while (v < -180f) v += 360f
        return v
    }

    /** 평면 지도 배율: 경도 1도가 화면에서 차지하는 픽셀. zoom 1 이면 360° 가 화면 가로폭과 같다. */
    private fun flatPxPerDeg(): Float = width.toFloat() / FLAT_LON_SPAN * zoom

    /**
     * 평면 지도에서 세로 가운데 위도의 허용 범위(도).
     * 확대했을 때는 화면이 위도 [-90, 90] 밖으로 나가지 않게 하고,
     * 축소해 세계 전체가 세로로 다 들어올 때는 지도가 화면 안에 머물도록 잡는다.
     */
    private fun flatLatLimit(): Float {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return 85f
        val px = w / FLAT_LON_SPAN * zoom
        if (px <= 0f) return 85f
        val halfVisibleLat = (h / 2f) / px
        return kotlin.math.abs(halfVisibleLat - 90f).coerceAtMost(85f)
    }

    private fun clampFlatLat(lat: Float): Float {
        val limit = flatLatLimit()
        return lat.coerceIn(-limit, limit)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // 크기가 바뀌어도 카메라는 그대로 둔다. 평면 지도에서만 위도 범위를 다시 맞춘다.
        if (flatMode && width > 0 && height > 0) {
            lat0 = clampFlatLat(lat0)
        }
    }

    /** 현재 보기 방식에 맞는 라벨 단계. */
    fun currentTier(): LabelTier = tierFor(zoom)

    // ------------------------------------------------------------ 터치

    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private var scaling = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                scaling = true
                moved = true
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                zoom = (zoom * detector.scaleFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                onCameraChanged?.invoke(lon0, lat0, zoom)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                scaling = false
            }
        }
    ).apply {
        // 두 번 탭한 채 끄는 '빠른 확대'는 나라를 연달아 누를 때 카메라를 예고 없이 움직이므로 끈다.
        isQuickScaleEnabled = false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                activePointerId = event.getPointerId(0)
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                moved = false
                scaling = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // 두 손가락 이상이면 핀치 확대·축소만 한다(회전하지 않는다).
                moved = true
                val idx = event.actionIndex
                if (idx >= 0 && idx < event.pointerCount) {
                    activePointerId = event.getPointerId(idx)
                    lastX = event.getX(idx)
                    lastY = event.getY(idx)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = event.findPointerIndex(activePointerId)
                if (idx < 0) return true
                val x = event.getX(idx)
                val y = event.getY(idx)
                if (event.pointerCount == 1 && !scaling && !scaleDetector.isInProgress) {
                    val dist = hypot(x - downX, y - downY)
                    if (!moved && dist > touchSlop) moved = true
                    if (moved) rotateBy(x - lastX, y - lastY)
                    lastX = x
                    lastY = y
                } else {
                    // 멀티터치 중: 다음 한 손가락 전환의 기준점이 되도록 현재 좌표를 계속 맞춰 둔다.
                    lastX = x
                    lastY = y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val liftedIndex = event.actionIndex
                if (liftedIndex < 0 || liftedIndex >= event.pointerCount) return true
                val liftedId = event.getPointerId(liftedIndex)
                if (liftedId == activePointerId) {
                    // 활성 포인터가 떨어졌으면 남은 다른 포인터를 새 기준으로 삼는다.
                    val newIndex = if (liftedIndex == 0) 1 else 0
                    if (newIndex < event.pointerCount) {
                        activePointerId = event.getPointerId(newIndex)
                        lastX = event.getX(newIndex)
                        lastY = event.getY(newIndex)
                    } else {
                        activePointerId = MotionEvent.INVALID_POINTER_ID
                    }
                } else {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx >= 0) {
                        lastX = event.getX(idx)
                        lastY = event.getY(idx)
                    }
                }
                moved = true
            }
            MotionEvent.ACTION_UP -> {
                val idx = event.findPointerIndex(activePointerId)
                if (!moved && idx >= 0) {
                    performClick()
                    val code = countryAtScreen(event.getX(idx), event.getY(idx))
                    onCountryTapped?.invoke(code)
                }
                activePointerId = MotionEvent.INVALID_POINTER_ID
                moved = false
            }
            MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                moved = false
                scaling = false
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun rotateBy(dx: Float, dy: Float) {
        if (dx == 0f && dy == 0f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (flatMode) {
            val px = flatPxPerDeg()
            if (px <= 0f) return
            lon0 = wrapLon(lon0 - dx / px)
            lat0 = clampFlatLat(lat0 + dy / px)
            onCameraChanged?.invoke(lon0, lat0, zoom)
            invalidate()
            return
        }
        val radius = min(w, h) * 0.46f * zoom
        if (radius <= 0f) return
        // 위도가 높을수록 경도 회전이 급해지던 1/cos(바닥 0.25 → 최대 4배)을 없애고
        // 0°에서 1배, 극 근처에서도 약 2배를 넘지 않도록 부드럽게 눌러 감도를 일관되게 한다.
        val lonFactor = 1f / (DRAG_LAT_FLOOR + (1f - DRAG_LAT_FLOOR) * cos(lat0 * GlobeMath.DEG_TO_RAD))
        lon0 = wrapLon(lon0 - dx / radius * GlobeMath.RAD_TO_DEG * lonFactor)
        lat0 = (lat0 + dy / radius * GlobeMath.RAD_TO_DEG).coerceIn(-85f, 85f)
        onCameraChanged?.invoke(lon0, lat0, zoom)
        invalidate()
    }

    // ------------------------------------------------------------ 좌표 도우미

    private fun radiusPx(): Float = min(width, height) * 0.46f * zoom

    /** 나라 라벨 기준점의 화면 위치 [x, y, z]. 지구본에서 z < 0 이면 지구 뒤쪽, 평면에서는 보이면 1. */
    fun labelScreenPosition(code: String): FloatArray? {
        val map = mapRef ?: GlobeData.get(context)
        val c = map.country(code) ?: return null
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return null
        if (flatMode) {
            val p = flatScreenPosition(c.labelLon, c.labelLat, w, h)
            val z = if (c.labelLat >= -90f && c.labelLat <= 90f) 1f else -1f
            return floatArrayOf(p[0], p[1], z)
        }
        val r = radiusPx()
        GlobeMath.project(c.labelLon, c.labelLat, lon0, lat0, viewVec)
        return floatArrayOf(w / 2f + r * viewVec[0], h / 2f - r * viewVec[1], viewVec[2])
    }

    /** 평면 지도에서 경도·위도를 화면 좌표 [x, y] 로. */
    private fun flatScreenPosition(lon: Float, lat: Float, w: Float, h: Float): FloatArray {
        val px = w / FLAT_LON_SPAN * zoom
        val dLon = GlobeMath.wrapLonDelta(lon - lon0)
        val x = w / 2f + dLon * px
        val y = h / 2f - (lat - lat0) * px
        return floatArrayOf(x, y)
    }

    /** 화면 좌표 [x],[y] 에 있는 나라 코드. 없으면 null. */
    fun countryAtScreen(x: Float, y: Float): String? {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return null
        val cx = w / 2f
        val cy = h / 2f
        val r = radiusPx()
        val map = mapRef ?: GlobeData.get(context)
        var lon: Float
        var lat: Float
        if (flatMode) {
            val px = w / FLAT_LON_SPAN * zoom
            if (px <= 0f) return null
            lon = wrapLon(lon0 + (x - cx) / px)
            lat = lat0 - (y - cy) / px
            // 지도 띠(위도 ±90°) 밖은 바다가 아니라 지도 밖 → 선택 없음
            if (lat < -90f || lat > 90f) return null
        } else {
            val nx = (x - cx) / r
            val ny = -(y - cy) / r
            if (nx * nx + ny * ny > 1f) return null
            if (!GlobeMath.unproject(nx, ny, lon0, lat0, geoVec)) return null
            lon = geoVec[0]
            lat = geoVec[1]
        }

        // 1) 초소형 나라 점 마커 우선(마커가 이웃 나라 위에 그려지므로)
        var markerCode: String? = null
        var markerDist = Float.MAX_VALUE
        for (c in map.countries) {
            if (!isSmall(c)) continue
            val sx: Float
            val sy: Float
            if (flatMode) {
                val p = flatScreenPosition(c.labelLon, c.labelLat, w, h)
                sx = p[0]
                sy = p[1]
            } else {
                GlobeMath.project(c.labelLon, c.labelLat, lon0, lat0, viewVec)
                if (viewVec[2] < 0f) continue
                sx = cx + r * viewVec[0]
                sy = cy - r * viewVec[1]
            }
            val d = hypot(x - sx, y - sy)
            val hitRadius = max(dp(18f), dp(markerRadiusDp(c) + 8f))
            if (d <= hitRadius && d < markerDist) {
                markerDist = d
                markerCode = c.code
            }
        }
        if (markerCode != null) return markerCode

        // 2) 폴리곤 맞히기: 겹치면(레소토가 남아공 안 등) 면적이 작은 나라가 이긴다.
        var best: GlobeCountry? = null
        for (c in map.countries) {
            if (c.rings.isEmpty()) continue
            if (GlobeMath.pointInPolygon(lon, lat, c.rings)) {
                if (best == null || c.areaDeg2 < best.areaDeg2) best = c
            }
        }
        return best?.code
    }

    private fun isSmall(c: GlobeCountry): Boolean = c.tiny || c.rings.isEmpty()

    private fun markerRadiusDp(c: GlobeCountry): Float =
        (2.2f + (zoom - 1f) * 0.35f).coerceIn(2.2f, 4.5f)

    private fun dp(v: Float): Float = v * density
    private fun sp(v: Float): Float = v * scaledDensity

    // ------------------------------------------------------------ 그리기

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val map = GlobeData.get(context).also { ensureBuffers(it) }

        canvas.save()
        canvas.clipRect(0f, 0f, w, h)

        if (flatMode) {
            drawFlat(canvas, map, w, h)
        } else {
            val cx = w / 2f
            val cy = h / 2f
            val r = min(w, h) * 0.46f * zoom
            drawBackdropAndOcean(canvas, cx, cy, r)
            drawGraticule(canvas, cx, cy, r)
            drawOtherLand(canvas, map, cx, cy, r)
            buildCountryPaths(map, cx, cy, r)
            drawCountryPass(canvas, 1)
            drawCountryPass(canvas, 2)
            if (silhouetteContinentId == null) drawMarkers(canvas, map, cx, cy, r, w, h)
            drawCountryPass(canvas, 3)
            if (labelsEnabled && silhouetteContinentId == null) drawLabels(canvas, map, cx, cy, r, w, h)
            drawRim(canvas, cx, cy, r)
        }

        canvas.restore()
    }

    private fun ensureBuffers(map: GlobeMap) {
        if (mapRef === map) return
        mapRef = map
        var maxRing = 0
        for (c in map.countries) for (ring in c.rings) if (ring.size > maxRing) maxRing = ring.size
        for (ring in map.otherRings) if (ring.size > maxRing) maxRing = ring.size
        scratchOut = FloatArray(maxRing + 800)
        scratchTmp = FloatArray(maxRing + 800)
        paths.clear()
        for (i in 0 until map.countries.size) {
            paths.add(Path())
        }
        pathFlags.clear()
        for (i in 0 until map.countries.size) pathFlags.add(false)
        fillColors.clear()
        for (i in 0 until map.countries.size) fillColors.add(0)
        catList = IntArray(map.countries.size)
        otherPaths = ArrayList(map.otherRings.size)
        for (i in map.otherRings.indices) otherPaths.add(Path())
        countryRingBounds = Array(map.countries.size) { i -> ringBoundsOf(map.countries[i].rings) }
        otherRingBounds = ringBoundsOf(map.otherRings)
    }

    private fun ringBoundsOf(rings: List<FloatArray>): FloatArray {
        val b = FloatArray(rings.size * 2)
        for (j in rings.indices) {
            val ring = rings[j]
            var mn = Float.MAX_VALUE
            var mx = -Float.MAX_VALUE
            var q = 0
            while (q + 1 < ring.size) {
                val lon = ring[q]
                if (lon < mn) mn = lon
                if (lon > mx) mx = lon
                q += 2
            }
            b[j * 2] = mn
            b[j * 2 + 1] = mx
        }
        return b
    }

    // ------------------------------------------------------------ 평면 지도(펼쳐보기) 그리기

    private fun drawFlat(canvas: Canvas, map: GlobeMap, w: Float, h: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val px = w / FLAT_LON_SPAN * zoom
        // 지도 띠(위도 -90..90)의 화면 세로 범위
        val topY = cy - (90f - lat0) * px
        val bottomY = cy + (90f + lat0) * px
        val leftX = cx - 180f * px
        val rightX = cx + 180f * px

        // 지도 바깥은 더 어두운 바다색, 지도 띠는 밝은 바다색
        canvas.drawColor(OCEAN_EDGE)
        fillPaint.shader = null
        fillPaint.color = OCEAN_MID
        canvas.drawRect(max(0f, leftX), max(0f, topY), min(w, rightX), min(h, bottomY), fillPaint)

        drawFlatGraticule(canvas, cx, cy, px, w, h, topY, bottomY, leftX, rightX)
        drawOtherLandFlat(canvas, map, cx, cy, px)
        buildCountryPathsFlat(map, cx, cy, px)
        drawCountryPass(canvas, 1)
        drawCountryPass(canvas, 2)
        if (silhouetteContinentId == null) drawMarkers(canvas, map, cx, cy, 0f, w, h)
        drawCountryPass(canvas, 3)

        // 지도 테두리(극선·날짜변경선 위치)
        strokePaint.shader = null
        strokePaint.color = 0x808FC6FF.toInt()
        strokePaint.strokeWidth = dp(1.2f)
        val x0 = max(0f, leftX)
        val x1 = min(w, rightX)
        if (topY in 0f..h) canvas.drawLine(x0, topY, x1, topY, strokePaint)
        if (bottomY in 0f..h) canvas.drawLine(x0, bottomY, x1, bottomY, strokePaint)
        val y0 = max(0f, topY)
        val y1 = min(h, bottomY)
        if (leftX in 0f..w) canvas.drawLine(leftX, y0, leftX, y1, strokePaint)
        if (rightX in 0f..w) canvas.drawLine(rightX, y0, rightX, y1, strokePaint)

        if (labelsEnabled && silhouetteContinentId == null) drawLabels(canvas, map, cx, cy, 0f, w, h)
    }

    private fun drawFlatGraticule(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        px: Float,
        w: Float,
        h: Float,
        topY: Float,
        bottomY: Float,
        leftX: Float,
        rightX: Float
    ) {
        strokePaint.shader = null
        strokePaint.color = 0x18FFFFFF
        strokePaint.strokeWidth = max(0.8f * density, 0.8f)
        val y0 = max(0f, topY)
        val y1 = min(h, bottomY)
        if (y1 <= y0) return
        val x0 = max(0f, leftX)
        val x1 = min(w, rightX)
        if (x1 <= x0) return
        // 경선: 20° 간격
        val startLon = kotlin.math.ceil((lon0 - 180f) / 20f) * 20f
        var lon = startLon
        while (lon <= lon0 + 180f + 0.01f) {
            val x = cx + (lon - lon0) * px
            if (x in x0..x1) canvas.drawLine(x, y0, x, y1, strokePaint)
            lon += 20f
        }
        // 위선: 20° 간격
        var lat = -80f
        while (lat <= 80f) {
            val y = cy - (lat - lat0) * px
            if (y in y0..y1) canvas.drawLine(x0, y, x1, y, strokePaint)
            lat += 20f
        }
    }

    private fun drawOtherLandFlat(canvas: Canvas, map: GlobeMap, cx: Float, cy: Float, px: Float) {
        val windowLeft = lon0 - 180f
        val windowRight = lon0 + 180f
        for (i in map.otherRings.indices) {
            val path = otherPaths[i]
            path.reset()
            val ring = map.otherRings[i]
            val bMin = otherRingBounds[i * 2]
            val bMax = otherRingBounds[i * 2 + 1]
            var k = kotlin.math.floor(((windowLeft - bMax) / 360f).toDouble()).toInt() - 1
            val kEnd = kotlin.math.ceil(((windowRight - bMin) / 360f).toDouble()).toInt() + 1
            while (k <= kEnd) {
                val off = k * 360f
                if (bMax + off > windowLeft && bMin + off < windowRight) {
                    val pts = GlobeMath.clipRingToLonWindow(ring, off, windowLeft, windowRight, scratchOut, scratchTmp)
                    if (pts >= 3) {
                        path.moveTo(cx + (scratchOut[0] - lon0) * px, cy - (scratchOut[1] - lat0) * px)
                        for (q in 1 until pts) {
                            path.lineTo(
                                cx + (scratchOut[2 * q] - lon0) * px,
                                cy - (scratchOut[2 * q + 1] - lat0) * px
                            )
                        }
                        path.close()
                    }
                }
                k++
            }
        }
        fillPaint.shader = null
        fillPaint.color = OTHER_LAND
        strokePaint.shader = null
        strokePaint.color = OTHER_BORDER
        strokePaint.strokeWidth = max(1f * density, 1f)
        for (path in otherPaths) {
            if (!path.isEmpty) {
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    private fun buildCountryPathsFlat(map: GlobeMap, cx: Float, cy: Float, px: Float) {
        val windowLeft = lon0 - 180f
        val windowRight = lon0 + 180f
        val count = map.countries.size
        for (i in 0 until count) {
            val c = map.countries[i]
            val path = paths[i]
            path.reset()
            catList[i] = 0
            pathFlags[i] = false
            val sub = GlobeRegions.subregionOf(c.code)
            val cont = sub?.let { GlobeRegions.continent(it.continentId) }
            val style = styleFor(c, sub, cont) ?: continue
            fillColors[i] = style.fill
            val bounds = countryRingBounds[i]
            var any = false
            for (r in c.rings.indices) {
                val ring = c.rings[r]
                val bMin = bounds[r * 2]
                val bMax = bounds[r * 2 + 1]
                var k = kotlin.math.floor(((windowLeft - bMax) / 360f).toDouble()).toInt() - 1
                val kEnd = kotlin.math.ceil(((windowRight - bMin) / 360f).toDouble()).toInt() + 1
                while (k <= kEnd) {
                    val off = k * 360f
                    if (bMax + off > windowLeft && bMin + off < windowRight) {
                        val pts = GlobeMath.clipRingToLonWindow(ring, off, windowLeft, windowRight, scratchOut, scratchTmp)
                        if (pts >= 3) {
                            path.moveTo(cx + (scratchOut[0] - lon0) * px, cy - (scratchOut[1] - lat0) * px)
                            for (q in 1 until pts) {
                                path.lineTo(
                                    cx + (scratchOut[2 * q] - lon0) * px,
                                    cy - (scratchOut[2 * q + 1] - lat0) * px
                                )
                            }
                            path.close()
                            any = true
                        }
                    }
                    k++
                }
            }
            if (any) {
                pathFlags[i] = true
                catList[i] = style.cat
            }
        }
    }

    private fun drawBackdropAndOcean(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        // 바깥 대기광
        if (glowPaint == null || glowGradR != r || glowGradCx != cx || glowGradCy != cy) {
            glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = RadialGradient(
                    cx, cy, r * 1.16f,
                    intArrayOf(0x00000000, 0x00000000, 0x3F5FA8FF.toInt(), 0x00000000),
                    floatArrayOf(0f, 0.84f, 0.92f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            glowGradR = r
            glowGradCx = cx
            glowGradCy = cy
        }
        glowPaint?.let { canvas.drawCircle(cx, cy, r * 1.16f, it) }

        // 바다(구체)
        if (oceanPaint == null || oceanGradR != r || oceanGradCx != cx || oceanGradCy != cy) {
            oceanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                shader = RadialGradient(
                    cx - r * 0.32f, cy - r * 0.36f, r * 1.7f,
                    intArrayOf(OCEAN_CENTER, OCEAN_MID, OCEAN_EDGE),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            oceanGradR = r
            oceanGradCx = cx
            oceanGradCy = cy
        }
        oceanPaint?.let { canvas.drawCircle(cx, cy, r, it) }
    }

    private fun drawGraticule(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        strokePaint.shader = null
        strokePaint.color = 0x18FFFFFF
        strokePaint.strokeWidth = max(0.8f * density, 0.8f)
        val path = graticulePath
        path.reset()
        // 경선
        var lon = -180
        while (lon < 180) {
            var started = false
            var lat = -84f
            while (lat <= 84f) {
                GlobeMath.project(lon.toFloat(), lat, lon0, lat0, viewVec)
                if (viewVec[2] >= 0f) {
                    val sx = cx + r * viewVec[0]
                    val sy = cy - r * viewVec[1]
                    if (!started) {
                        path.moveTo(sx, sy)
                        started = true
                    } else {
                        path.lineTo(sx, sy)
                    }
                } else {
                    started = false
                }
                lat += 4f
            }
            lon += 20
        }
        // 위선
        var lat = -80
        while (lat <= 80) {
            var started = false
            var l = -180f
            while (l <= 180f) {
                GlobeMath.project(l, lat.toFloat(), lon0, lat0, viewVec)
                if (viewVec[2] >= 0f) {
                    val sx = cx + r * viewVec[0]
                    val sy = cy - r * viewVec[1]
                    if (!started) {
                        path.moveTo(sx, sy)
                        started = true
                    } else {
                        path.lineTo(sx, sy)
                    }
                } else {
                    started = false
                }
                l += 4f
            }
            lat += 20
        }
        canvas.drawPath(path, strokePaint)
    }

    private val graticulePath = Path()

    private fun drawOtherLand(canvas: Canvas, map: GlobeMap, cx: Float, cy: Float, r: Float) {
        // 고리 모양은 카메라가 바뀔 때마다 다시 만든다.
        for (i in map.otherRings.indices) {
            val path = otherPaths[i]
            path.reset()
            val pts = GlobeMath.clipRingToFront(map.otherRings[i], lon0, lat0, scratchOut, scratchTmp)
            if (pts < 3) continue
            path.moveTo(cx + r * scratchOut[0], cy - r * scratchOut[1])
            for (k in 1 until pts) {
                path.lineTo(cx + r * scratchOut[2 * k], cy - r * scratchOut[2 * k + 1])
            }
            path.close()
        }
        fillPaint.shader = null
        fillPaint.color = OTHER_LAND
        strokePaint.color = OTHER_BORDER
        strokePaint.strokeWidth = max(1f * density, 1f)
        for (path in otherPaths) {
            if (!path.isEmpty) {
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    private fun buildCountryPaths(map: GlobeMap, cx: Float, cy: Float, r: Float) {
        val count = map.countries.size
        for (i in 0 until count) {
            val c = map.countries[i]
            val path = paths[i]
            path.reset()
            catList[i] = 0
            pathFlags[i] = false
            val sub = GlobeRegions.subregionOf(c.code)
            val cont = sub?.let { GlobeRegions.continent(it.continentId) }
            val style = styleFor(c, sub, cont) ?: continue
            fillColors[i] = style.fill
            // 고리 경로 만들기
            var any = false
            for (ring in c.rings) {
                val pts = GlobeMath.clipRingToFront(ring, lon0, lat0, scratchOut, scratchTmp)
                if (pts < 3) continue
                path.moveTo(cx + r * scratchOut[0], cy - r * scratchOut[1])
                for (k in 1 until pts) {
                    path.lineTo(cx + r * scratchOut[2 * k], cy - r * scratchOut[2 * k + 1])
                }
                path.close()
                any = true
            }
            if (any) {
                pathFlags[i] = true
                catList[i] = style.cat
            }
        }
    }

    /** 그려 둔 고리 경로를 범주별로 칠한다. 1=어두운 배경, 2=밝은 나라, 3=강조 나라. */
    private fun drawCountryPass(canvas: Canvas, pass: Int) {
        val count = catList.size
        val borderWidth = max(1f * density, 1f)
        for (i in 0 until count) {
            if (catList[i] != pass) continue
            val path = paths[i]
            if (pass == 3) {
                // 강조 나라: 채움 → 넓은 빛무리 테두리 → 흰 테두리
                fillPaint.color = fillColors[i]
                canvas.drawPath(path, fillPaint)
                strokePaint.color = withAlpha(HIGHLIGHT_GLOW, 0.45f)
                strokePaint.strokeWidth = dp(9f)
                canvas.drawPath(path, strokePaint)
                strokePaint.color = HIGHLIGHT_GLOW
                strokePaint.strokeWidth = dp(1.5f)
                canvas.drawPath(path, strokePaint)
                strokePaint.color = HIGHLIGHT_BORDER
                strokePaint.strokeWidth = dp(2.2f)
                canvas.drawPath(path, strokePaint)
            } else {
                fillPaint.color = fillColors[i]
                canvas.drawPath(path, fillPaint)
                strokePaint.color = if (pass == 2) NORMAL_BORDER else DIM_BORDER
                strokePaint.strokeWidth = borderWidth
                canvas.drawPath(path, strokePaint)
            }
        }
    }

    private data class Style(val fill: Int, val border: Int, val cat: Int)

    private fun styleFor(c: GlobeCountry, sub: SubRegionInfo?, cont: ContinentInfo?): Style? {
        if (sub == null || cont == null) return Style(OTHER_LAND, OTHER_BORDER, 1)

        silhouetteContinentId?.let { sid ->
            return if (cont.id == sid) Style(SILHOUETTE_FILL, SILHOUETTE_BORDER, 2) else null
        }

        if (highlightCode == c.code) {
            return Style(HIGHLIGHT_FILL, HIGHLIGHT_BORDER, 3)
        }

        // 퀴즈: 세부 지역(없으면 대륙)만 밝게
        focusSubregionId?.let { sid ->
            if (sub.id == sid) return Style(sub.color, NORMAL_BORDER, 2)
            if (cont.id == focusContinentId) return Style(blend(sub.color, DIM_LAND, 0.5f), DIM_BORDER, 1)
            return Style(DIM_LAND, DIM_BORDER, 1)
        }
        focusContinentId?.let { cid ->
            if (cont.id == cid) return Style(sub.color, NORMAL_BORDER, 2)
            return Style(DIM_LAND, DIM_BORDER, 1)
        }

        // 보기 화면에서 대륙 하나를 고른 상태: 그 대륙만 세부 지역 색으로
        activeContinentId?.let { cid ->
            return if (cont.id == cid) Style(sub.color, NORMAL_BORDER, 2)
            else Style(DIM_LAND, DIM_BORDER, 1)
        }

        return when (colorScheme) {
            ColorScheme.CONTINENT -> Style(cont.color, NORMAL_BORDER, 2)
            ColorScheme.SUBREGION -> Style(sub.color, NORMAL_BORDER, 2)
        }
    }

    private fun markerColorFor(code: String): Int? {
        val sub = GlobeRegions.subregionOf(code) ?: return OTHER_LAND
        val cont = GlobeRegions.continent(sub.continentId) ?: return OTHER_LAND
        silhouetteContinentId?.let { sid ->
            return if (cont.id == sid) SILHOUETTE_FILL else null
        }
        if (highlightCode == code) return HIGHLIGHT_FILL
        focusSubregionId?.let { sid ->
            return when {
                sub.id == sid -> sub.color
                cont.id == focusContinentId -> blend(sub.color, DIM_LAND, 0.5f)
                else -> DIM_LAND
            }
        }
        focusContinentId?.let { cid ->
            return if (cont.id == cid) sub.color else DIM_LAND
        }
        activeContinentId?.let { cid ->
            return if (cont.id == cid) sub.color else DIM_LAND
        }
        return when (colorScheme) {
            ColorScheme.CONTINENT -> cont.color
            ColorScheme.SUBREGION -> sub.color
        }
    }

    private fun drawMarkers(canvas: Canvas, map: GlobeMap, cx: Float, cy: Float, r: Float, w: Float, h: Float) {
        val flatPx = w / FLAT_LON_SPAN * zoom
        for (c in map.countries) {
            if (!isSmall(c)) continue
            val color = markerColorFor(c.code) ?: continue
            val sx: Float
            val sy: Float
            if (flatMode) {
                if (c.labelLat < -90f || c.labelLat > 90f) continue
                sx = cx + GlobeMath.wrapLonDelta(c.labelLon - lon0) * flatPx
                sy = cy - (c.labelLat - lat0) * flatPx
            } else {
                GlobeMath.project(c.labelLon, c.labelLat, lon0, lat0, viewVec)
                if (viewVec[2] <= 0.01f) continue
                sx = cx + r * viewVec[0]
                sy = cy - r * viewVec[1]
            }
            if (sx < -40f || sx > w + 40f || sy < -40f || sy > h + 40f) continue

            if (highlightCode == c.code) {
                fillPaint.color = withAlpha(HIGHLIGHT_GLOW, 0.30f)
                canvas.drawCircle(sx, sy, dp(17f), fillPaint)
                strokePaint.color = HIGHLIGHT_GLOW
                strokePaint.strokeWidth = dp(3.2f)
                canvas.drawCircle(sx, sy, dp(10.5f), strokePaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(sx, sy, dp(4.2f), fillPaint)
                strokePaint.color = HIGHLIGHT_FILL
                strokePaint.strokeWidth = dp(1.6f)
                canvas.drawCircle(sx, sy, dp(4.2f), strokePaint)
            } else {
                val rr = dp(markerRadiusDp(c))
                fillPaint.color = 0xCC08101C.toInt()
                canvas.drawCircle(sx, sy, rr + dp(1.4f), fillPaint)
                fillPaint.color = color
                canvas.drawCircle(sx, sy, rr, fillPaint)
                // 초소형 나라 점에 옅은 테두리
                strokePaint.color = 0x80FFFFFF.toInt()
                strokePaint.strokeWidth = dp(0.9f)
                canvas.drawCircle(sx, sy, rr, strokePaint)
            }
        }
    }

    // ------------------------------------------------------------ 라벨

    private fun drawLabels(
        canvas: Canvas,
        map: GlobeMap,
        cx: Float,
        cy: Float,
        r: Float,
        w: Float,
        h: Float
    ) {
        occupied.clear()
        val tier = tierFor(zoom)
        val flatPx = w / FLAT_LON_SPAN * zoom

        // 1) 대륙 이름
        val contSize = when (tier) {
            LabelTier.FAR -> if (flatMode) 15f else 18f
            LabelTier.MID -> 14f
            LabelTier.NEAR -> 13f
        }
        for (cont in GlobeRegions.continents) {
            // 대륙 하나를 고른 화면에서는 그 대륙 이름만 보여 준다.
            if (activeContinentId != null && cont.id != activeContinentId) continue
            var sx: Float
            var sy: Float
            if (flatMode) {
                if (cont.centerLat < -90f || cont.centerLat > 90f) continue
                sx = cx + GlobeMath.wrapLonDelta(cont.centerLon - lon0) * flatPx
                sy = cy - (cont.centerLat - lat0) * flatPx
            } else {
                GlobeMath.project(cont.centerLon, cont.centerLat, lon0, lat0, viewVec)
                if (viewVec[2] < 0.08f) continue
                sx = cx + r * viewVec[0]
                sy = cy - r * viewVec[1]
            }
            if (sx < -60f || sx > w + 60f || sy < -30f || sy > h + 30f) continue
            if (flatMode) {
                // 평면 지도: 가장자리에서 반쪽으로 잘리지 않게 안쪽으로 잡고,
                // 다른 대륙 이름과 겹치면 위·아래로 조금씩 비켜 놓는다.
                textPaint.textSize = sp(contSize)
                val tw = textPaint.measureText(cont.ko)
                val fm = textPaint.fontMetrics
                val th = fm.descent - fm.ascent
                val halfW = tw / 2f + dp(6f)
                if (w <= halfW * 2f) continue
                sx = sx.coerceIn(halfW, w - halfW)
                val step = th + dp(10f)
                var placed = false
                var attempt = 0
                var tryY = sy
                while (attempt <= 8 && !placed) {
                    val k = (attempt + 1) / 2
                    val shift = if (attempt == 0) 0f else if (attempt % 2 == 1) -k * step else k * step
                    val candY = sy + shift
                    val rect = RectF(sx - halfW, candY - th / 2f - dp(4f), sx + halfW, candY + th / 2f + dp(4f))
                    if (rect.top >= dp(2f) && rect.bottom <= h - dp(2f) && !overlapsOccupied(rect)) {
                        tryY = candY
                        occupied.add(rect)
                        placed = true
                    }
                    attempt++
                }
                if (!placed) continue
                sy = tryY
                drawLabelText(
                    canvas,
                    cont.ko,
                    sx,
                    sy,
                    contSize,
                    0xFFFFFFFF.toInt(),
                    center = true,
                    outlineDp = 3.2f,
                    boxOut = tmpRect
                )
            } else {
                drawLabelText(
                    canvas,
                    cont.ko,
                    sx,
                    sy,
                    contSize,
                    if (tier == LabelTier.FAR) 0xFFFFFFFF.toInt() else 0xF2FFFFFF.toInt(),
                    center = true,
                    outlineDp = 3.2f,
                    boxOut = tmpRect
                )
                if (tier != LabelTier.FAR) {
                    // 대륙 이름 자리는 비워 둔다(나라 라벨과 겹치지 않게).
                    occupied.add(RectF(tmpRect.left - dp(10f), tmpRect.top - dp(8f), tmpRect.right + dp(10f), tmpRect.bottom + dp(8f)))
                }
            }
        }

        if (tier == LabelTier.FAR) return

        // 2) 나라 이름(큰 나라부터 자리 잡기)
        val sorted = map.countries.sortedByDescending { it.areaDeg2 }
        val maxX = w
        val maxY = h
        for (c in sorted) {
            if (activeContinentId != null) {
                val cont = GlobeRegions.continentOf(c.code)
                if (cont?.id != activeContinentId) continue
            }
            val sx: Float
            val sy: Float
            if (flatMode) {
                if (c.labelLat < -90f || c.labelLat > 90f) continue
                sx = cx + GlobeMath.wrapLonDelta(c.labelLon - lon0) * flatPx
                sy = cy - (c.labelLat - lat0) * flatPx
            } else {
                GlobeMath.project(c.labelLon, c.labelLat, lon0, lat0, viewVec)
                if (viewVec[2] < 0.12f) continue
                sx = cx + r * viewVec[0]
                sy = cy - r * viewVec[1]
            }
            if (sx < -80f || sx > maxX + 80f || sy < -60f || sy > maxY + 60f) continue
            if (tier == LabelTier.MID) {
                drawCountryLabelMid(canvas, c, sx, sy, w, h)
            } else {
                drawCountryLabelNear(canvas, c, sx, sy, w, h)
            }
        }
    }

    private fun drawCountryLabelMid(canvas: Canvas, c: GlobeCountry, sx: Float, sy: Float, w: Float, h: Float) {
        val info = CountryBank.byCode[c.code] ?: return
        val sizeSp = 11.5f
        textPaint.textSize = sp(sizeSp)
        textPaint.textAlign = Paint.Align.LEFT
        val nameW = textPaint.measureText(info.ko)
        val flagH = dp(11f)
        val flagW = flagH * 1.5f
        val gap = dp(2.5f)
        val useEmoji = Flags.canUseEmoji(context, c.code)
        val totalW = flagW + gap + nameW
        val fmMid = textPaint.fontMetrics
        val totalH = max(flagH, fmMid.descent - fmMid.ascent)
        tmpRect.set(sx - totalW / 2f, sy - totalH / 2f, sx + totalW / 2f, sy + totalH / 2f)
        if (tmpRect.left < 0f || tmpRect.right > w || tmpRect.top < 0f || tmpRect.bottom > h) return
        if (overlapsOccupied(tmpRect)) return
        occupied.add(RectF(tmpRect))

        val left = sx - totalW / 2f
        val cyMid = sy
        if (useEmoji) {
            emojiPaint.textSize = sp(sizeSp + 2.5f)
            emojiPaint.textAlign = Paint.Align.LEFT
            val fm = emojiPaint.fontMetrics
            val base = cyMid - (fm.ascent + fm.descent) / 2f
            canvas.drawText(CountryBank.flagEmoji(c.code), left, base, emojiPaint)
        } else {
            drawFlagBitmap(canvas, c.code, left, cyMid - flagH / 2f, flagW, flagH)
        }
        textPaint.textAlign = Paint.Align.LEFT
        val fm = textPaint.fontMetrics
        val base = cyMid - (fm.ascent + fm.descent) / 2f
        drawOutlined(canvas, info.ko, left + flagW + gap, base, textPaint, 2.6f, 0xFFFFFFFF.toInt())
    }

    private fun drawCountryLabelNear(canvas: Canvas, c: GlobeCountry, sx: Float, sy: Float, w: Float, h: Float) {
        val info = CountryBank.byCode[c.code] ?: return
        val nameSp = 13f
        val capSp = 11f
        val contSp = 9.5f
        val gap = dp(2.5f)
        val flagH = dp(12.5f)
        val flagW = flagH * 1.5f

        textPaint.textSize = sp(nameSp)
        val nameW = textPaint.measureText(info.ko)
        val capText = "수도 " + info.capitalKo
        textPaint.textSize = sp(capSp)
        val capW = textPaint.measureText(capText)
        val cont = GlobeRegions.continentOf(c.code)
        val contText = cont?.ko ?: ""
        textPaint.textSize = sp(contSp)
        val contW = textPaint.measureText(contText)
        val useEmoji = Flags.canUseEmoji(context, c.code)

        textPaint.textSize = sp(nameSp)
        val fmN = textPaint.fontMetrics
        textPaint.textSize = sp(capSp)
        val fmC = textPaint.fontMetrics
        textPaint.textSize = sp(contSp)
        val fmK = textPaint.fontMetrics
        val line1H = max(flagH, fmN.descent - fmN.ascent)
        val line2H = fmC.descent - fmC.ascent
        val line3H = fmK.descent - fmK.ascent
        val totalW = maxOf(flagW + gap + nameW, capW, contW)
        val totalH = line1H + line2H + line3H + dp(2f)
        tmpRect.set(sx - totalW / 2f, sy - totalH / 2f, sx + totalW / 2f, sy + totalH / 2f)
        if (tmpRect.left < 0f || tmpRect.right > w || tmpRect.top < 0f || tmpRect.bottom > h) return
        if (overlapsOccupied(tmpRect)) return
        occupied.add(RectF(tmpRect))

        // 선행 1: 국기 + 나라 이름 (가운데 정렬)
        val line1Left = sx - (flagW + gap + nameW) / 2f
        val line1Cy = tmpRect.top + line1H / 2f
        if (useEmoji) {
            emojiPaint.textSize = sp(nameSp + 2.5f)
            emojiPaint.textAlign = Paint.Align.LEFT
            val fmE = emojiPaint.fontMetrics
            canvas.drawText(
                CountryBank.flagEmoji(c.code),
                line1Left,
                line1Cy - (fmE.ascent + fmE.descent) / 2f,
                emojiPaint
            )
        } else {
            drawFlagBitmap(canvas, c.code, line1Left, line1Cy - flagH / 2f, flagW, flagH)
        }
        textPaint.textSize = sp(nameSp)
        textPaint.textAlign = Paint.Align.LEFT
        val fm1 = textPaint.fontMetrics
        drawOutlined(
            canvas, info.ko, line1Left + flagW + gap,
            line1Cy - (fm1.ascent + fm1.descent) / 2f, textPaint, 3.0f, 0xFFFFFFFF.toInt()
        )

        // 선행 2: 수도 이름
        textPaint.textSize = sp(capSp)
        textPaint.textAlign = Paint.Align.CENTER
        val line2Cy = tmpRect.top + line1H + dp(1f) + line2H / 2f
        val fm2 = textPaint.fontMetrics
        drawOutlined(
            canvas, capText, sx,
            line2Cy - (fm2.ascent + fm2.descent) / 2f, textPaint, 2.6f, 0xFFFFE08A.toInt()
        )

        // 선행 3: 대륙 이름
        textPaint.textSize = sp(contSp)
        textPaint.textAlign = Paint.Align.CENTER
        val line3Cy = tmpRect.top + line1H + line2H + dp(1f) + line3H / 2f
        val fm3 = textPaint.fontMetrics
        drawOutlined(
            canvas, contText, sx,
            line3Cy - (fm3.ascent + fm3.descent) / 2f, textPaint, 2.2f, 0xFFB8C4D6.toInt()
        )
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun overlapsOccupied(rect: RectF): Boolean {
        val pad = dp(3f)
        for (r in occupied) {
            if (rect.left - pad < r.right && rect.right + pad > r.left &&
                rect.top - pad < r.bottom && rect.bottom + pad > r.top
            ) return true
        }
        return false
    }

    private fun drawLabelText(
        canvas: Canvas,
        text: String,
        cx: Float,
        cy: Float,
        sizeSp: Float,
        color: Int,
        center: Boolean,
        outlineDp: Float,
        boxOut: RectF
    ) {
        textPaint.textSize = sp(sizeSp)
        textPaint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
        val tw = textPaint.measureText(text)
        val fm = textPaint.fontMetrics
        val th = fm.descent - fm.ascent
        if (center) {
            boxOut.set(cx - tw / 2f, cy - th / 2f, cx + tw / 2f, cy + th / 2f)
        } else {
            boxOut.set(cx, cy - th / 2f, cx + tw, cy + th / 2f)
        }
        val base = cy - (fm.ascent + fm.descent) / 2f
        drawOutlined(canvas, text, cx, base, textPaint, outlineDp, color)
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawOutlined(
        canvas: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        paint: Paint,
        outlineDp: Float,
        color: Int
    ) {
        if (text.isEmpty()) return
        textOutline.textAlign = paint.textAlign
        textOutline.textSize = paint.textSize
        textOutline.typeface = paint.typeface
        textOutline.strokeWidth = dp(outlineDp)
        textOutline.color = 0xD9060C16.toInt()
        canvas.drawText(text, x, baseline, textOutline)
        paint.color = color
        canvas.drawText(text, x, baseline, paint)
    }

    private fun drawFlagBitmap(canvas: Canvas, code: String, left: Float, top: Float, w: Float, h: Float) {
        val bmp = flagBitmap(code) ?: return
        tmpFlagRect.set(left, top, left + w, top + h)
        canvas.drawBitmap(bmp, null, tmpFlagRect, null)
    }

    private val tmpFlagRect = RectF()

    private fun flagBitmap(code: String): Bitmap? {
        flagCache.get(code)?.let { return it }
        val id = Flags.thumbResId(context, code)
        if (id == 0) return null
        val bmp = try {
            BitmapFactory.decodeResource(resources, id)
        } catch (_: Throwable) {
            null
        } ?: return null
        flagCache.put(code, bmp)
        return bmp
    }

    private fun drawRim(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        strokePaint.shader = null
        strokePaint.color = 0x808FC6FF.toInt()
        strokePaint.strokeWidth = dp(1.4f)
        canvas.drawCircle(cx, cy, r, strokePaint)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).toInt()
        return (a shl 24) or (color and 0x00FFFFFF)
    }
}
