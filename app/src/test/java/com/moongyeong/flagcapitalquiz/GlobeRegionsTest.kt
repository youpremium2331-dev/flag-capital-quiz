package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.GlobeRegions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.3.0 대륙·세부 지역 분류(UN geoscheme 기반, data/regions.json) 검사. */
class GlobeRegionsTest {

    @Test
    fun sixContinentsInTheAgreedOrder() {
        assertEquals(
            listOf("europe", "asia", "north-america", "south-america", "africa", "oceania"),
            GlobeRegions.continents.map { it.id }
        )
        assertEquals(
            listOf("유럽", "아시아", "북아메리카", "남아메리카", "아프리카", "오세아니아"),
            GlobeRegions.continents.map { it.ko }
        )
        GlobeRegions.continents.forEach { c ->
            assertTrue("${c.id} center lon", c.centerLon in -180f..180f)
            assertTrue("${c.id} center lat", c.centerLat in -85f..85f)
            assertTrue("${c.id} radius", c.radiusDeg in 5f..70f)
        }
    }

    @Test
    fun everyCountryBelongsToExactlyOneSubregionAndContinent() {
        val codes = CountryBank.countries.map { it.code }.toSet()
        assertEquals(197, codes.size)
        assertEquals(codes, GlobeRegions.subregionByCode.keys)
        CountryBank.countries.forEach { c ->
            val sub = GlobeRegions.subregionOf(c.code)
            assertNotNull("${c.code} subregion", sub)
            val cont = GlobeRegions.continentOf(c.code)
            assertNotNull("${c.code} continent", cont)
            assertEquals(sub!!.continentId, cont!!.id)
            assertTrue("subregion listed once", GlobeRegions.subregionsOf(cont.id).any { it.id == sub.id })
        }
        assertNull(GlobeRegions.subregionOf("zz"))
        assertNull(GlobeRegions.continentOf("zz"))
        assertNull(GlobeRegions.continent("nowhere"))
        assertNull(GlobeRegions.subregion("nowhere"))
    }

    @Test
    fun continentCountryCountsMatchThe197Set() {
        val expected = mapOf(
            "europe" to 45,
            "asia" to 49,
            "north-america" to 23,
            "south-america" to 12,
            "africa" to 54,
            "oceania" to 14
        )
        expected.forEach { (id, count) ->
            assertEquals(id, count, GlobeRegions.countriesInContinent(id).size)
            assertEquals(id, count, GlobeRegions.codesInContinent(id).size)
        }
        assertEquals(197, expected.values.sum())
    }

    @Test
    fun subregionsMatchUnGeoscheme() {
        val expected = mapOf(
            "europe" to listOf("northern-europe" to 10, "western-europe" to 9, "eastern-europe" to 10, "southern-europe" to 16),
            "asia" to listOf(
                "eastern-asia" to 6, "south-eastern-asia" to 11, "southern-asia" to 9,
                "central-asia" to 5, "western-asia" to 18
            ),
            "north-america" to listOf("northern-america" to 2, "central-america" to 8, "caribbean" to 13),
            "south-america" to listOf("south-america" to 12),
            "africa" to listOf(
                "northern-africa" to 6, "western-africa" to 16, "middle-africa" to 9,
                "eastern-africa" to 18, "southern-africa" to 5
            ),
            "oceania" to listOf(
                "australia-new-zealand" to 2, "melanesia" to 4, "micronesia" to 5, "polynesia" to 3
            )
        )
        assertEquals(22, GlobeRegions.subregions.size)
        expected.forEach { (contId, subs) ->
            val actual = GlobeRegions.subregionsOf(contId)
            assertEquals(contId, subs.map { it.first }, actual.map { it.id })
            subs.forEach { (subId, count) ->
                assertEquals(subId, count, GlobeRegions.codesIn(subId).size)
                assertEquals(subId, count, GlobeRegions.countriesIn(subId).size)
            }
        }
    }

    @Test
    fun knownCountriesAreClassifiedAsExpected() {
        val checks = mapOf(
            "kr" to ("asia" to "eastern-asia"),
            "jp" to ("asia" to "eastern-asia"),
            "cn" to ("asia" to "eastern-asia"),
            "kp" to ("asia" to "eastern-asia"),
            "tw" to ("asia" to "eastern-asia"),
            "mn" to ("asia" to "eastern-asia"),
            "vn" to ("asia" to "south-eastern-asia"),
            "th" to ("asia" to "south-eastern-asia"),
            "in" to ("asia" to "southern-asia"),
            "ir" to ("asia" to "southern-asia"),
            "kz" to ("asia" to "central-asia"),
            "tr" to ("asia" to "western-asia"),
            "cy" to ("asia" to "western-asia"),
            "ru" to ("europe" to "eastern-europe"),
            "pl" to ("europe" to "eastern-europe"),
            "fr" to ("europe" to "western-europe"),
            "de" to ("europe" to "western-europe"),
            "gb" to ("europe" to "northern-europe"),
            "no" to ("europe" to "northern-europe"),
            "it" to ("europe" to "southern-europe"),
            "gr" to ("europe" to "southern-europe"),
            "va" to ("europe" to "southern-europe"),
            "xk" to ("europe" to "southern-europe"),
            "us" to ("north-america" to "northern-america"),
            "ca" to ("north-america" to "northern-america"),
            "mx" to ("north-america" to "central-america"),
            "cu" to ("north-america" to "caribbean"),
            "jm" to ("north-america" to "caribbean"),
            "br" to ("south-america" to "south-america"),
            "ar" to ("south-america" to "south-america"),
            "eg" to ("africa" to "northern-africa"),
            "ng" to ("africa" to "western-africa"),
            "cd" to ("africa" to "middle-africa"),
            "ke" to ("africa" to "eastern-africa"),
            "za" to ("africa" to "southern-africa"),
            "au" to ("oceania" to "australia-new-zealand"),
            "nz" to ("oceania" to "australia-new-zealand"),
            "fj" to ("oceania" to "melanesia"),
            "pg" to ("oceania" to "melanesia"),
            "fm" to ("oceania" to "micronesia"),
            "pw" to ("oceania" to "micronesia"),
            "ws" to ("oceania" to "polynesia"),
            "to" to ("oceania" to "polynesia")
        )
        checks.forEach { (code, expected) ->
            val sub = GlobeRegions.subregionOf(code)!!
            assertEquals("$code continent", expected.first, sub.continentId)
            assertEquals("$code subregion", expected.second, sub.id)
        }
    }

    @Test
    fun eachContinentHasDistinctSubregionColors() {
        GlobeRegions.continents.forEach { c ->
            val colors = GlobeRegions.subregionsOf(c.id).map { it.color }
            assertEquals("${c.id} distinct subregion colors", colors.size, colors.distinct().size)
            val contColors = GlobeRegions.subregionsOf(c.id).map { it.color }
            assertTrue("${c.id} subregion colors differ from continent color", contColors.none { it == c.color })
        }
        val continentColors = GlobeRegions.continents.map { it.color }
        assertEquals("continent colors distinct", continentColors.size, continentColors.distinct().size)
    }
}
