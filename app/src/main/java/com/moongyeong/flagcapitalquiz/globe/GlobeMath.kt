package com.moongyeong.flagcapitalquiz.globe

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 3D 지구본을 직접 그리기 위한 순수 수학(Android 클래스에 의존하지 않아 JVM 단위 테스트가 가능하다).
 *
 * 구면 위의 점을 카메라(중심 경도 [lon0], 중심 위도 [lat0]) 기준의 직교(정사) 투영으로 옮긴다.
 * 화면 좌표계는 x 오른쪽(+), y 위(+), z 카메라 쪽(+) 이고 구의 반지름은 1이다.
 * z >= 0 이면 보이는 반구, z < 0 이면 지구 뒤쪽이다.
 */
object GlobeMath {

    const val DEG_TO_RAD: Float = (PI / 180.0).toFloat()
    const val RAD_TO_DEG: Float = (180.0 / PI).toFloat()

    /** 경도·위도(도) → 단위 구 벡터. out = [gx, gy, gz]. */
    fun toVec(lonDeg: Float, latDeg: Float, out: FloatArray) {
        val lon = lonDeg * DEG_TO_RAD
        val lat = latDeg * DEG_TO_RAD
        val c = cos(lat)
        out[0] = c * cos(lon)
        out[1] = c * sin(lon)
        out[2] = sin(lat)
    }

    /**
     * 경도·위도(도)를 카메라 기준 화면 좌표로 옮긴다.
     * out = [x(오른쪽), y(위), z(앞쪽)]. z >= 0 이면 보이는 반구.
     */
    fun project(lonDeg: Float, latDeg: Float, lon0: Float, lat0: Float, out: FloatArray) {
        val cLat = latDeg * DEG_TO_RAD
        val cLon = lonDeg * DEG_TO_RAD
        val oLat = lat0 * DEG_TO_RAD
        val oLon = lon0 * DEG_TO_RAD
        val cosPhi = cos(cLat)
        val sinPhi = sin(cLat)
        val cosPhi0 = cos(oLat)
        val sinPhi0 = sin(oLat)
        val dLon = cLon - oLon
        val cosDLon = cos(dLon)
        val sinDLon = sin(dLon)
        out[0] = cosPhi * sinDLon
        out[1] = sinPhi * cosPhi0 - cosPhi * sinPhi0 * cosDLon
        out[2] = sinPhi * sinPhi0 + cosPhi * cosPhi0 * cosDLon
    }

    /**
     * 화면의 정규화 좌표(nx: 오른쪽 +, ny: 위 +, 원 반지름 = 1)를
     * 지구 표면의 경도·위도(도)로 되돌린다. 원(지구 원반) 밖이면 false.
     * out = [lonDeg, latDeg].
     */
    fun unproject(nx: Float, ny: Float, lon0: Float, lat0: Float, out: FloatArray): Boolean {
        val r2 = nx * nx + ny * ny
        if (r2 > 1f) return false
        val z = sqrt(max(0f, 1f - r2))
        val oLat = lat0 * DEG_TO_RAD
        val oLon = lon0 * DEG_TO_RAD
        val cosPhi0 = cos(oLat)
        val sinPhi0 = sin(oLat)
        val sinLon0 = sin(oLon)
        val cosLon0 = cos(oLon)
        // g = nx * right + ny * up + z * forward
        val gx = nx * (-sinLon0) + ny * (-sinPhi0 * cosLon0) + z * (cosPhi0 * cosLon0)
        val gy = nx * cosLon0 + ny * (-sinPhi0 * sinLon0) + z * (cosPhi0 * sinLon0)
        val gz = ny * cosPhi0 + z * sinPhi0
        val lat = asin(gz.coerceIn(-1f, 1f)) * RAD_TO_DEG
        val lon = atan2(gy, gx) * RAD_TO_DEG
        out[0] = lon
        out[1] = lat
        return true
    }

    /** 두 지점 사이의 구면 각거리(도). 가까울수록 0. */
    fun angularDistance(lon1: Float, lat1: Float, lon2: Float, lat2: Float): Float {
        val p1 = lat1 * DEG_TO_RAD
        val p2 = lat2 * DEG_TO_RAD
        val dl = (lon2 - lon1) * DEG_TO_RAD
        val c = sin(p1) * sin(p2) + cos(p1) * cos(p2) * cos(dl)
        return acos(c.coerceIn(-1f, 1f)) * RAD_TO_DEG
    }

    /** 경도 차(도)를 -180..180 으로 감는다(±180 은 -180 으로). */
    fun wrapLonDelta(delta: Float): Float {
        var v = delta
        while (v > 180f) v -= 360f
        while (v < -180f) v += 360f
        return v
    }

    /** 경도(도)를 -180..180 으로 감는다. */
    fun wrapLon(lon: Float): Float = wrapLonDelta(lon)

    /**
     * 평면 지도(정적원통/Equirectangular)용: 고리(경도·위도 도)를 경도 창 [left, right] 안으로 자른다.
     * [lonOffset] 은 고리에 더할 경도 이동량(±360 의 배수)이다. 잘린 결과는 [out] 에
     * `[lon, lat, lon, lat, ...]` 로 쓰고 점 개수를 돌려준다. 점이 3개 미만이면 0.
     *
     * 날짜변경선(±180°)을 지나는 고리는 창 경계에서 세로로 닫히므로 화면을 가로지르는
     * 가로줄이 생기지 않는다. 남극 고리처럼 극점(±90°)을 따라 경도가 180→-180 으로
     * 건너뛰는 변은 그대로 두어도 아래쪽 극선을 따라 자연스럽게 닫힌다.
     * [out] 과 [tmp] 는 (고리 점 수 * 2 + 8) 이상의 크기여야 한다.
     */
    fun clipRingToLonWindow(
        ring: FloatArray,
        lonOffset: Float,
        left: Float,
        right: Float,
        out: FloatArray,
        tmp: FloatArray
    ): Int {
        if (ring.size < 6) return 0
        val first = clipHalfPlane(ring, ring.size, lonOffset, left, true, tmp)
        if (first < 6) return 0
        val second = clipHalfPlane(tmp, first, 0f, right, false, out)
        if (second < 6) return 0
        return second / 2
    }

    /** 고리를 경도 반평면(x >= bound 또는 x <= bound)으로 자른다(Sutherland–Hodgman). */
    private fun clipHalfPlane(
        src: FloatArray,
        count: Int,
        xOffset: Float,
        bound: Float,
        keepGreater: Boolean,
        dst: FloatArray
    ): Int {
        val n = count / 2
        if (n < 3) return 0
        var out = 0
        var px = src[(n - 1) * 2] + xOffset
        var py = src[(n - 1) * 2 + 1]
        var prevIn = if (keepGreater) px >= bound else px <= bound
        for (i in 0 until n) {
            val cx = src[i * 2] + xOffset
            val cy = src[i * 2 + 1]
            val curIn = if (keepGreater) cx >= bound else cx <= bound
            if (curIn != prevIn) {
                // 한쪽은 안, 한쪽은 밖이므로 cx != px 가 보장된다.
                val t = (bound - px) / (cx - px)
                if (out + 2 <= dst.size) {
                    dst[out++] = bound
                    dst[out++] = py + (cy - py) * t
                }
            }
            if (curIn && out + 2 <= dst.size) {
                dst[out++] = cx
                dst[out++] = cy
            }
            px = cx
            py = cy
            prevIn = curIn
        }
        return out
    }

    /** 닫힌 고리 [lon,lat,lon,lat,...](도) 안에 점이 있는지(광선 교차). */
    fun pointInRing(lon: Float, lat: Float, ring: FloatArray): Boolean {
        var inside = false
        val n = ring.size
        if (n < 6) return false
        var j = n - 2
        var i = 0
        while (i < n) {
            val xi = ring[i]
            val yi = ring[i + 1]
            val xj = ring[j]
            val yj = ring[j + 1]
            if ((yi > lat) != (yj > lat) && lon < (xj - xi) * (lat - yi) / (yj - yi) + xi) {
                inside = !inside
            }
            j = i
            i += 2
        }
        return inside
    }

    /** 나라의 여러 고리 중 하나에 점이 있는지. */
    fun pointInPolygon(lon: Float, lat: Float, rings: List<FloatArray>): Boolean {
        for (ring in rings) if (pointInRing(lon, lat, ring)) return true
        return false
    }

    private const val LIMB_EPS = 1e-3f
    private const val ARC_STEP_RAD = 0.12f // 약 7°

    /**
     * 고리(경도·위도 도)를 보이는 반구(z >= 0)로 잘라 화면 정규화 좌표 [x0,y0,x1,y1,...] 로 [out] 에 쓴다.
     * 지구 가장자리(림)에 걸친 부분은 원 위를 따라 호로 이어 준다.
     * 모두 뒤쪽이면 0을 돌려준다.
     * [out] 과 [tmp] 는 (고리 점 수 * 2 + 400) 이상의 크기여야 한다(프레임마다 재사용).
     */
    fun clipRingToFront(
        ring: FloatArray,
        lon0: Float,
        lat0: Float,
        out: FloatArray,
        tmp: FloatArray
    ): Int {
        val n = ring.size / 2
        if (n < 3) return 0

        val oLat = lat0 * DEG_TO_RAD
        val oLon = lon0 * DEG_TO_RAD
        val cosPhi0 = cos(oLat)
        val sinPhi0 = sin(oLat)
        val sinLon0 = sin(oLon)
        val cosLon0 = cos(oLon)
        val rx = -sinLon0
        val ry = cosLon0
        val ux = -sinPhi0 * cosLon0
        val uy = -sinPhi0 * sinLon0
        val uz = cosPhi0
        val fx = cosPhi0 * cosLon0
        val fy = cosPhi0 * sinLon0
        val fz = sinPhi0

        var count = 0
        var prevX = 0f
        var prevY = 0f
        var prevZ = 0f
        var firstX = 0f
        var firstY = 0f
        var firstZ = 0f
        var anyFront = false
        var cx = 0f
        var cy = 0f
        var cz = 0f

        fun computeAt(idx: Int): Float {
            val cLat = ring[idx * 2 + 1] * DEG_TO_RAD
            val cLon = ring[idx * 2] * DEG_TO_RAD
            val cosC = cos(cLat)
            val gx = cosC * cos(cLon)
            val gy = cosC * sin(cLon)
            val gz = sin(cLat)
            cx = gx * rx + gy * ry
            cy = gx * ux + gy * uy + gz * uz
            cz = gx * fx + gy * fy + gz * fz
            return cz
        }

        fun addCrossing(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float) {
            if (count + 2 > out.size) return
            val t = az / (az - bz)
            var vx = ax + (bx - ax) * t
            var vy = ay + (by - ay) * t
            val vz = az + (bz - az) * t
            val len = sqrt(vx * vx + vy * vy + vz * vz)
            if (len > 0f) {
                vx /= len
                vy /= len
            }
            out[count++] = vx
            out[count++] = vy
        }

        var i = 0
        while (i < n) {
            computeAt(i)
            if (i == 0) {
                firstX = cx; firstY = cy; firstZ = cz
            } else {
                val prevIn = prevZ >= 0f
                val curIn = cz >= 0f
                if (curIn) {
                    if (!prevIn) addCrossing(prevX, prevY, prevZ, cx, cy, cz)
                    if (count + 2 <= out.size) {
                        out[count++] = cx
                        out[count++] = cy
                    }
                    anyFront = true
                } else if (prevIn) {
                    addCrossing(prevX, prevY, prevZ, cx, cy, cz)
                    anyFront = true
                }
            }
            prevX = cx; prevY = cy; prevZ = cz
            i++
        }
        // 마지막 점 → 첫 점 닫는 변
        val prevIn = prevZ >= 0f
        val firstIn = firstZ >= 0f
        if (firstIn) {
            if (!prevIn) addCrossing(prevX, prevY, prevZ, firstX, firstY, firstZ)
            if (count + 2 <= out.size) {
                out[count++] = firstX
                out[count++] = firstY
            }
            anyFront = true
        } else if (prevIn) {
            addCrossing(prevX, prevY, prevZ, firstX, firstY, firstZ)
            anyFront = true
        }

        if (!anyFront || count < 6) return 0

        // 림(원 위)에 놓인 연속 점 사이를 호로 채운다.
        val nPts = count / 2
        System.arraycopy(out, 0, tmp, 0, count)
        var written = 0
        var k = 0
        while (k < nPts) {
            val ax = tmp[k * 2]
            val ay = tmp[k * 2 + 1]
            val nx = tmp[((k + 1) % nPts) * 2]
            val ny = tmp[((k + 1) % nPts) * 2 + 1]
            if (written + 2 <= out.size) {
                out[written++] = ax
                out[written++] = ay
            }
            val aOnLimb = abs(ax * ax + ay * ay - 1f) < LIMB_EPS
            val bOnLimb = abs(nx * nx + ny * ny - 1f) < LIMB_EPS
            if (aOnLimb && bOnLimb) {
                val a = atan2(ay, ax)
                val b = atan2(ny, nx)
                var d = b - a
                while (d > PI.toFloat()) d -= (2 * PI).toFloat()
                while (d < -PI.toFloat()) d += (2 * PI).toFloat()
                if (abs(d) > ARC_STEP_RAD) {
                    val steps = ceil(abs(d) / ARC_STEP_RAD).toInt()
                    for (s in 1 until steps) {
                        val ang = a + d * s / steps
                        if (written + 2 <= out.size) {
                            out[written++] = cos(ang)
                            out[written++] = sin(ang)
                        }
                    }
                }
            }
            k++
        }
        return written / 2
    }
}
