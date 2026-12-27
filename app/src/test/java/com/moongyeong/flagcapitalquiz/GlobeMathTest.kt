package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.globe.GlobeMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** 3D 지구본 투영·역투영·가림선 자르기·점 포함 판정의 순수 수학 검사. */
class GlobeMathTest {

    private fun proj(lon: Float, lat: Float, lon0: Float, lat0: Float): FloatArray {
        val o = FloatArray(3)
        GlobeMath.project(lon, lat, lon0, lat0, o)
        return o
    }

    @Test
    fun centerProjectsToDiskCenterFront() {
        val v = proj(15f, 50f, 15f, 50f)
        assertEquals(0f, v[0], 1e-4f)
        assertEquals(0f, v[1], 1e-4f)
        assertEquals(1f, v[2], 1e-4f)
    }

    @Test
    fun oppositePointIsBehindTheGlobe() {
        val v = proj(-165f, -50f, 15f, 50f)
        assertEquals(-1f, v[2], 1e-4f)
        // 오른쪽으로 90° 떨어진 점은 정확히 림(원 위)에 있다
        val rim = proj(105f, 0f, 15f, 0f)
        assertEquals(1f, rim[0], 1e-4f)
        assertEquals(0f, rim[2], 1e-4f)
    }

    @Test
    fun projectThenUnprojectRoundTripsVisiblePoints() {
        val geo = FloatArray(2)
        val cases = listOf(
            floatArrayOf(127f, 37f, 100f, 20f),
            floatArrayOf(-70f, -30f, -60f, -20f),
            floatArrayOf(2.5f, 46.7f, 15f, 50f),
            floatArrayOf(139.7f, 35.7f, 120f, 25f),
            floatArrayOf(0f, 0f, 0f, 0f),
            floatArrayOf(180f, 60f, 170f, 55f)
        )
        cases.forEach { (lon, lat, lon0, lat0) ->
            val v = proj(lon, lat, lon0, lat0)
            assertTrue("visible $lon,$lat", v[2] > 0f)
            assertTrue(GlobeMath.unproject(v[0], v[1], lon0, lat0, geo))
            var dLon = geo[0] - lon
            while (dLon > 180f) dLon -= 360f
            while (dLon < -180f) dLon += 360f
            assertEquals("lon $lon", 0f, dLon, 0.01f)
            assertEquals("lat $lat", lat, geo[1], 0.01f)
        }
    }

    @Test
    fun unprojectOutsideDiskFails() {
        val geo = FloatArray(2)
        assertFalse(GlobeMath.unproject(1.1f, 0f, 0f, 0f, geo))
        assertFalse(GlobeMath.unproject(0.8f, 0.8f, 0f, 0f, geo))
        assertTrue(GlobeMath.unproject(0.3f, -0.4f, 0f, 0f, geo))
    }

    @Test
    fun angularDistanceIsZeroForSamePointAnd180ForOpposite() {
        assertEquals(0f, GlobeMath.angularDistance(10f, 20f, 10f, 20f), 0.05f)
        assertEquals(180f, GlobeMath.angularDistance(0f, 0f, 180f, 0f), 0.05f)
        assertEquals(90f, GlobeMath.angularDistance(0f, 0f, 0f, 90f), 0.05f)
    }

    @Test
    fun pointInRingAndPolygon() {
        // (0,0)-(10,0)-(10,10)-(0,10) 사각형
        val square = floatArrayOf(0f, 0f, 10f, 0f, 10f, 10f, 0f, 10f)
        assertTrue(GlobeMath.pointInRing(5f, 5f, square))
        assertFalse(GlobeMath.pointInRing(15f, 5f, square))
        assertFalse(GlobeMath.pointInRing(5f, -1f, square))
        assertTrue(GlobeMath.pointInPolygon(5f, 5f, listOf(square)))

        // 작은 나라 고리를 품은 큰 나라 고리(레소토-남아공처럼)에서 둘 다 포함
        val big = floatArrayOf(0f, 0f, 20f, 0f, 20f, 20f, 0f, 20f)
        val small = floatArrayOf(5f, 5f, 8f, 5f, 8f, 8f, 5f, 8f)
        assertTrue(GlobeMath.pointInPolygon(6f, 6f, listOf(big)))
        assertTrue(GlobeMath.pointInPolygon(6f, 6f, listOf(small)))
        assertFalse(GlobeMath.pointInPolygon(12f, 12f, listOf(small)))
    }

    @Test
    fun clipKeepsFullyVisibleRingAndDropsHiddenRing() {
        val ring = floatArrayOf(10f, 40f, 20f, 40f, 20f, 50f, 10f, 50f)
        val out = FloatArray(ring.size * 2 + 400)
        val tmp = FloatArray(out.size)
        val n = GlobeMath.clipRingToFront(ring, 15f, 45f, out, tmp)
        assertEquals(4, n)
        for (i in 0 until n) {
            val x = out[i * 2]
            val y = out[i * 2 + 1]
            assertTrue("inside disk", hypot(x, y) <= 1.001f)
        }

        val hidden = floatArrayOf(-170f, -40f, -160f, -40f, -160f, -50f, -170f, -50f)
        assertEquals(0, GlobeMath.clipRingToFront(hidden, 15f, 45f, out, tmp))
    }

    @Test
    fun clipRingCrossingLimbStaysInDiskAndFollowsLimbArc() {
        // 카메라 중심 lon0=0, lat0=0 에서 경도 -30..60, 위도 -15..15 (일부만 앞쪽? 60까지는 앞쪽, -30도 앞쪽).
        // 경도 60..150, 위도 -20..20 → 오른쪽 림(lon 90)을 넘어간다.
        val ring = floatArrayOf(60f, -20f, 150f, -20f, 150f, 20f, 60f, 20f)
        val out = FloatArray(ring.size * 2 + 400)
        val tmp = FloatArray(out.size)
        val n = GlobeMath.clipRingToFront(ring, 0f, 0f, out, tmp)
        assertTrue("clipped has points: $n", n >= 4)
        var onLimb = 0
        for (i in 0 until n) {
            val x = out[i * 2]
            val y = out[i * 2 + 1]
            val r = hypot(x, y)
            assertTrue("within disk r=$r", r <= 1.001f)
            if (abs(r - 1f) < 0.01f) onLimb++
        }
        // 림을 따라 호 점들이 채워져야 한다
        assertTrue("limb arc points: $onLimb", onLimb >= 4)
    }

    // ------------------------------------------------------------ v0.4.0 평면 지도(펼쳐보기)

    @Test
    fun wrapLonDeltaWrapsAcrossDateLine() {
        assertEquals(-10f, GlobeMath.wrapLonDelta(350f), 0.001f)
        assertEquals(10f, GlobeMath.wrapLonDelta(-350f), 0.001f)
        assertEquals(170f, GlobeMath.wrapLonDelta(170f), 0.001f)
        assertEquals(-170f, GlobeMath.wrapLonDelta(-170f), 0.001f)
    }

    @Test
    fun clipRingToLonWindowKeepsInsideAndSplitsAtSeam() {
        // 경도 160..200(날짜변경선을 넘는 연속 좌표) 고리
        val ring = floatArrayOf(160f, 20f, 200f, 20f, 200f, 30f, 160f, 30f)
        val out = FloatArray(64)
        val tmp = FloatArray(64)

        // 창 [0, 360](lon0 = 180) 에서는 160..200 그대로
        val n = GlobeMath.clipRingToLonWindow(ring, 0f, 0f, 360f, out, tmp)
        assertTrue("kept points: $n", n >= 4)
        var minLon = 999f
        var maxLon = -999f
        for (i in 0 until n) {
            val lon = out[i * 2]
            assertTrue("in window: $lon", lon in -0.001f..360.001f)
            minLon = minOf(minLon, lon)
            maxLon = maxOf(maxLon, lon)
        }
        assertEquals(160f, minLon, 0.01f)
        assertEquals(200f, maxLon, 0.01f)

        // 창 [-180, 180] 에서는 180 에서 잘리고, -360 옮긴 복사본과 합쳐야 양쪽에 그려진다
        val right = GlobeMath.clipRingToLonWindow(ring, 0f, -180f, 180f, out, tmp)
        assertTrue("right piece: $right", right >= 3)
        for (i in 0 until right) {
            val lon = out[i * 2]
            assertTrue("right inside: $lon", lon in 159.99f..180.001f)
        }
        val left = GlobeMath.clipRingToLonWindow(ring, -360f, -180f, 180f, out, tmp)
        assertTrue("left piece: $left", left >= 3)
        for (i in 0 until left) {
            val lon = out[i * 2]
            assertTrue("left inside: $lon", lon in -180.001f..-159.99f)
        }
    }

    @Test
    fun clipRingAtPoleEdgeStaysAtBottomWithoutCrossingLine() {
        // 남극 고리처럼 극선(위도 -90)을 따라 180 → -180 을 건너뛰는 고리.
        val ring = floatArrayOf(
            -60f, -65f, 0f, -70f, 90f, -75f, 180f, -80f,
            180f, -90f, -180f, -90f, -180f, -75f, -90f, -70f
        )
        val out = FloatArray(128)
        val tmp = FloatArray(128)
        val n = GlobeMath.clipRingToLonWindow(ring, 0f, -180f, 180f, out, tmp)
        assertTrue("antarctica points: $n", n >= 6)
        for (i in 0 until n) {
            val lon = out[i * 2]
            val lat = out[i * 2 + 1]
            assertTrue("lon in window: $lon", lon in -180.001f..180.001f)
            assertTrue("no line across the map: lat=$lat", lat <= -64.9f)
            val j = (i + 1) % n
            val dLon = abs(out[j * 2] - lon)
            if (dLon > 180f) {
                // 경도를 건너뛰는 변은 극선(위도 ±90)에서만 허용
                assertTrue("jump only at pole: $lat, ${out[j * 2 + 1]}", lat <= -89.9f && out[j * 2 + 1] <= -89.9f)
            }
        }
    }
}
