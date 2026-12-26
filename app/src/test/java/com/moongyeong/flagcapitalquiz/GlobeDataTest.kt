package com.moongyeong.flagcapitalquiz

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeData
import com.moongyeong.flagcapitalquiz.data.GlobeMap
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/** 내장 지구본 경계 데이터(assets/globe/countries.json)와 197개국 매핑 검사. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GlobeDataTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        GlobeData.resetForTest()
    }

    @After
    fun tearDown() {
        GlobeData.resetForTest()
    }

    @Test
    fun all197CountriesAreMappedAndComplete() {
        val map = GlobeData.get(context)
        assertEquals(197, map.countries.size)
        assertEquals(197, map.byCode.size)
        assertEquals(CountryBank.countries.map { it.code }.toSet(), map.byCode.keys)
        CountryBank.countries.forEach { c ->
            val g = map.country(c.code)
            assertNotNull("${c.code} globe data", g)
            assertTrue("${c.code} lon", g!!.labelLon in -180f..180f)
            assertTrue("${c.code} lat", g.labelLat in -90f..90f)
            assertTrue("${c.code} area", g.areaDeg2 >= 0f)
        }
    }

    @Test
    fun polygonMappingRateIsHighAndTinyStatesAreMarked() {
        val map = GlobeData.get(context)
        val withPolygon = map.countries.count { it.hasPolygon }
        val pointOnly = map.countries.filter { !it.hasPolygon }.map { it.code }.sorted()
        assertEquals(192, withPolygon)
        // 폴리곤이 0.01° 양자화에서 사라지는 도시국가·초소형 섬나라는 점 마커로 그린다.
        assertEquals(listOf("mc", "mv", "nr", "tv", "va"), pointOnly)
        pointOnly.forEach { code ->
            assertTrue("$code tiny flag", map.country(code)!!.tiny)
        }
        val tiny = map.countries.filter { it.tiny }
        assertTrue("tiny marker countries (${tiny.size})", tiny.size in 25..40)
        listOf("sg", "mt", "bh", "ad", "sm", "li", "lu", "tt").forEach { code ->
            assertTrue("$code tiny", map.country(code)!!.tiny)
        }
        assertFalse("kr not tiny", map.country("kr")!!.tiny)
    }

    @Test
    fun ringsAreValidClosedShapesWithinCoordinateRange() {
        val map = GlobeData.get(context)
        var totalPoints = 0
        map.countries.forEach { c ->
            c.rings.forEachIndexed { idx, ring ->
                assertTrue("${c.code}#$idx even", ring.size % 2 == 0)
                assertTrue("${c.code}#$idx >=3 pts", ring.size >= 6)
                totalPoints += ring.size / 2
                var i = 0
                while (i < ring.size) {
                    val lon = ring[i]
                    val lat = ring[i + 1]
                    assertTrue("${c.code}#$idx lon $lon", lon in -180f..180f)
                    assertTrue("${c.code}#$idx lat $lat", lat in -90f..90f)
                    i += 2
                }
                // 고리의 연속 점이 경도 ±180을 넘어 튀지 않는다(자료가 ±180에서 나뉘어 있음).
                var k = 0
                while (k < ring.size / 2) {
                    val nx = ring[((k + 1) % (ring.size / 2)) * 2]
                    val cx = ring[k * 2]
                    assertTrue("${c.code}#$idx lon jump ${abs(nx - cx)}", abs(nx - cx) <= 180f)
                    k++
                }
            }
        }
        // 메인 폴리곤의 대표 나라들은 좌표 범위가 맞다.
        val kr = map.country("kr")!!
        val kLon = kr.rings.flatMap { it.filterIndexed { i, _ -> i % 2 == 0 } }
        val kLat = kr.rings.flatMap { it.filterIndexed { i, _ -> i % 2 == 1 } }
        assertTrue(kLon.all { it in 124f..132f } && kLat.all { it in 32f..40f })
        assertTrue("total points reasonable ($totalPoints)", totalPoints in 8000..30000)
    }

    @Test
    fun otherLandLayerCoversGreenlandAndAntarctica() {
        val map = GlobeData.get(context)
        assertTrue("other rings", map.otherRings.size >= 20)
        val allLats = map.otherRings.flatMap { r -> r.filterIndexed { i, _ -> i % 2 == 1 } }
        val allLons = map.otherRings.flatMap { r -> r.filterIndexed { i, _ -> i % 2 == 0 } }
        assertTrue("Antarctica present", allLats.any { it < -70f })
        assertTrue("Greenland present", allLons.any { it in -60f..-20f } && allLats.any { it > 75f })
    }

    @Test
    fun continentFitZoomIsUsableForEveryContinent() {
        val map = GlobeData.get(context)
        GlobeRegions.continents.forEach { c ->
            val z = map.fitZoom(c)
            assertTrue("${c.id} fit zoom $z", z >= 1.15f && z <= 3.2f)
        }
        assertTrue("europe closer than asia", map.fitZoom(GlobeRegions.continent("europe")!!) >
            map.fitZoom(GlobeRegions.continent("asia")!!))
    }

    @Test
    fun parseReadsSyntheticCompactJson() {
        val text = """
            {"meta":{},"countries":[
              {"c":"aa","l":[1.5,2.25],"a":3.5,"t":0,"p":[[0,0,100,0,100,100]]},
              {"c":"bb","l":[-1.0,0.0],"a":0.0,"t":1,"p":[]}
            ],"other":[[0,0,100,0,100,100]]}
        """.trimIndent()
        val map = GlobeMap.parse(text)
        assertEquals(2, map.countries.size)
        val aa = map.country("aa")!!
        assertEquals(1.5f, aa.labelLon, 1e-4f)
        assertEquals(2.25f, aa.labelLat, 1e-4f)
        assertEquals(3.5f, aa.areaDeg2, 1e-4f)
        assertFalse(aa.tiny)
        assertEquals(1, aa.rings.size)
        assertEquals(floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f).toList(), aa.rings[0].toList())
        val bb = map.country("bb")!!
        assertTrue(bb.tiny)
        assertFalse(bb.hasPolygon)
        assertEquals(1, map.otherRings.size)
    }
}
