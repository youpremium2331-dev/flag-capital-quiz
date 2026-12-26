package com.moongyeong.flagcapitalquiz.data

import android.content.Context
import org.json.JSONObject
import kotlin.math.sin

/**
 * 3D 지구본에 그릴 나라 하나.
 * [rings] 는 바깥 고리 목록이고 각 고리는 `[lon,lat, lon,lat, ...]`(도) 이다.
 * [labelLon]/[labelLat] 은 라벨과 점 마커·탭 판정에 쓰는 기준점이다.
 */
class GlobeCountry(
    val code: String,
    val labelLon: Float,
    val labelLat: Float,
    val areaDeg2: Float,
    val tiny: Boolean,
    val rings: List<FloatArray>
) {
    val hasPolygon: Boolean get() = rings.isNotEmpty()
}

/** 지구본 경계 데이터 전체(`assets/globe/countries.json`). */
class GlobeMap(
    val countries: List<GlobeCountry>,
    /** 197개국에 없는 육지(그린란드·남극·서사하라 등)의 고리. 중립 색으로 그린다. */
    val otherRings: List<FloatArray>
) {
    val byCode: Map<String, GlobeCountry> = countries.associateBy { it.code }

    fun country(code: String): GlobeCountry? = byCode[code]

    /** 대륙을 한 화면에 담는 배율(지구본 기본 크기 = 1). */
    fun fitZoom(continent: ContinentInfo): Float {
        val s = sin(continent.radiusDeg * GlobeMathBridge.DEG_TO_RAD).coerceAtLeast(0.25f)
        return (0.80f / s).coerceIn(1.15f, 3.2f)
    }

    companion object {
        /** `assets/globe/countries.json` 문자열을 읽는다. 좌표는 100배 정수라 100으로 나눠 도로 바꾼다. */
        fun parse(text: String): GlobeMap {
            val root = JSONObject(text)
            val arr = root.getJSONArray("countries")
            val list = ArrayList<GlobeCountry>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val code = o.getString("c")
                val label = o.getJSONArray("l")
                val area = o.optDouble("a", 0.0).toFloat()
                val tiny = o.optInt("t", 0) == 1
                val ringsJson = o.getJSONArray("p")
                val rings = ArrayList<FloatArray>(ringsJson.length())
                for (r in 0 until ringsJson.length()) {
                    val flat = ringsJson.getJSONArray(r)
                    val pts = FloatArray(flat.length())
                    for (k in 0 until flat.length()) {
                        pts[k] = flat.getInt(k) / 100f
                    }
                    if (pts.size >= 6) rings.add(pts)
                }
                list.add(
                    GlobeCountry(
                        code = code,
                        labelLon = label.getDouble(0).toFloat(),
                        labelLat = label.getDouble(1).toFloat(),
                        areaDeg2 = area,
                        tiny = tiny,
                        rings = rings
                    )
                )
            }
            val otherJson = root.optJSONArray("other")
            val other = ArrayList<FloatArray>()
            if (otherJson != null) {
                for (r in 0 until otherJson.length()) {
                    val flat = otherJson.getJSONArray(r)
                    val pts = FloatArray(flat.length())
                    for (k in 0 until flat.length()) {
                        pts[k] = flat.getInt(k) / 100f
                    }
                    if (pts.size >= 6) other.add(pts)
                }
            }
            return GlobeMap(list, other)
        }
    }
}

/** [GlobeData] 가 [com.moongyeong.flagcapitalquiz.globe.GlobeMath] 의 상수를 쓰기 위한 다리. */
internal object GlobeMathBridge {
    const val DEG_TO_RAD: Float = (Math.PI / 180.0).toFloat()
}

/** 앱에 넣어 둔 지구본 경계 데이터를 한 번만 읽어 둔다. */
object GlobeData {
    const val ASSET = "globe/countries.json"

    @Volatile
    private var cached: GlobeMap? = null

    fun get(context: Context): GlobeMap {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val text = context.applicationContext.assets.open(ASSET).bufferedReader().use { it.readText() }
            val map = GlobeMap.parse(text)
            cached = map
            return map
        }
    }

    /** 테스트에서 강제로 다른 맵을 넣거나 비울 때. */
    fun setForTest(map: GlobeMap?) {
        cached = map
    }

    fun resetForTest() {
        cached = null
    }
}
