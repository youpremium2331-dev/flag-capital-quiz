package com.moongyeong.flagcapitalquiz

import com.moongyeong.flagcapitalquiz.data.CountryBank
import com.moongyeong.flagcapitalquiz.data.LEVEL_INFOS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 197개국 데이터와 6단계 구성 검사. */
class CountryDataTest {

    @Test
    fun totalIs197WithSixLevels() {
        assertEquals(197, CountryBank.countries.size)
        assertEquals(197, CountryBank.byCode.size)
        assertEquals(6, CountryBank.LEVEL_COUNT)
        val sizes = (1..6).map { CountryBank.level(it).size }
        assertEquals(listOf(30, 30, 30, 30, 30, 47), sizes)
        assertEquals(197, (1..6).sumOf { CountryBank.level(it).size })
        assertEquals(6, LEVEL_INFOS.size)
        assertEquals((1..6).toList(), LEVEL_INFOS.map { it.level })
    }

    @Test
    fun allFieldsFilled() {
        CountryBank.countries.forEach { c ->
            assertTrue("${c.code} ko", c.ko.isNotBlank())
            assertTrue("${c.code} en", c.en.isNotBlank())
            assertTrue("${c.code} capitalKo", c.capitalKo.isNotBlank())
            assertTrue("${c.code} capitalEn", c.capitalEn.isNotBlank())
            assertTrue("${c.code} level", c.level in 1..6)
            assertTrue("${c.code} code", Regex("^[a-z]{2}$").matches(c.code))
            assertTrue("${c.code} ko has no latin", c.ko.none { it in 'a'..'z' || it in 'A'..'Z' })
        }
    }

    @Test
    fun noDuplicateNamesOrCapitalsInsideLevel() {
        for (lv in 1..6) {
            val pool = CountryBank.level(lv)
            assertEquals("level $lv ko", pool.size, pool.map { it.ko }.distinct().size)
            assertEquals("level $lv en", pool.size, pool.map { it.en }.distinct().size)
            assertEquals("level $lv capKo", pool.size, pool.map { it.capitalKo }.distinct().size)
            assertEquals("level $lv capEn", pool.size, pool.map { it.capitalEn.lowercase() }.distinct().size)
        }
    }

    @Test
    fun flagEmojiIsTwoRegionalIndicators() {
        CountryBank.countries.forEach { c ->
            val emoji = c.flagEmoji
            assertEquals("${c.code} flag length", 4, emoji.length)
            val a = emoji.codePointAt(0)
            val b = emoji.codePointAt(2)
            assertEquals(0x1F1E6 + (c.code[0] - 'a'), a)
            assertEquals(0x1F1E6 + (c.code[1] - 'a'), b)
        }
        assertEquals("\uD83C\uDDEF\uD83C\uDDF5", CountryBank.flagEmoji("jp"))
        assertEquals("\uD83C\uDDF0\uD83C\uDDF7", CountryBank.flagEmoji("kr"))
        assertEquals("", CountryBank.flagEmoji("k"))
        assertEquals("", CountryBank.flagEmoji("j1"))
    }

    @Test
    fun levelOneIsTheMorningCallThirty() {
        val expected = mapOf(
            "일본" to "도쿄", "중국" to "베이징", "인도" to "뉴델리", "태국" to "방콕",
            "베트남" to "하노이", "튀르키예" to "앙카라", "프랑스" to "파리", "영국" to "런던",
            "독일" to "베를린", "이탈리아" to "로마", "스페인" to "마드리드", "스위스" to "베른",
            "러시아" to "모스크바", "네덜란드" to "암스테르담", "벨기에" to "브뤼셀", "그리스" to "아테네",
            "포르투갈" to "리스본", "오스트리아" to "빈", "폴란드" to "바르샤바", "스웨덴" to "스톡홀름",
            "미국" to "워싱턴 D.C.", "캐나다" to "오타와", "멕시코" to "멕시코시티", "브라질" to "브라질리아",
            "아르헨티나" to "부에노스아이레스", "페루" to "리마", "호주" to "캔버라", "뉴질랜드" to "웰링턴",
            "이집트" to "카이로", "케냐" to "나이로비"
        )
        val actual = CountryBank.level(1).associate { it.ko to it.capitalKo }
        assertEquals(expected, actual)
    }

    @Test
    fun allCountriesAreTheExpected197() {
        val un193 = """
            AF AL DZ AD AO AG AR AM AU AT AZ BS BH BD BB BY BE BZ BJ BT BO BA BW BR BN BG BF BI
            CV KH CM CA CF TD CL CN CO KM CG CD CR CI HR CU CY CZ DK DJ DM DO EC EG SV GQ ER EE SZ ET
            FJ FI FR GA GM GE DE GH GR GD GT GN GW GY HT HN HU IS IN ID IR IQ IE IL IT JM JP JO
            KZ KE KI KP KR KW KG LA LV LB LS LR LY LI LT LU MG MW MY MV ML MT MH MR MU MX FM MD MC MN ME MA MZ MM NA NR NP NL NZ NI NE NG MK NO
            OM PK PW PA PG PY PE PH PL PT QA RO RU RW KN LC VC WS SM ST SA SN RS SC SL SG SK SI SB SO ZA SS ES LK SD SR SE CH SY
            TJ TZ TH TL TG TO TT TN TR TM TV UG UA AE GB US UY UZ VU VE VN YE ZM ZW
        """.trimIndent().split(Regex("\\s+")).filter { it.isNotBlank() }.map { it.lowercase() }.toSet()
        assertEquals(193, un193.size)
        val expected = un193 + setOf("va", "ps", "tw", "xk")
        assertEquals(197, expected.size)
        assertEquals(expected, CountryBank.countries.map { it.code }.toSet())
    }

    @Test
    fun capitalsAreAsExpected() {
        val checks = mapOf(
            "jp" to ("일본" to "도쿄"), "kr" to ("한국" to "서울"), "kp" to ("북한" to "평양"),
            "tw" to ("대만" to "타이베이"), "cn" to ("중국" to "베이징"), "us" to ("미국" to "워싱턴 D.C."),
            "ch" to ("스위스" to "베른"), "au" to ("호주" to "캔버라"), "tr" to ("튀르키예" to "앙카라"),
            "xk" to ("코소보" to "프리슈티나"), "ps" to ("팔레스타인" to "라말라"),
            "va" to ("바티칸" to "바티칸"), "gq" to ("적도 기니" to "시우다드데라파스"),
            "za" to ("남아프리카공화국" to "프리토리아"), "lk" to ("스리랑카" to "스리자야와르데네푸라코테")
        )
        checks.forEach { (code, pair) ->
            val c = CountryBank.byCode.getValue(code)
            assertEquals(code, pair.first, c.ko)
            assertEquals(code, pair.second, c.capitalKo)
        }
        assertEquals("Equatorial Guinea", CountryBank.byCode.getValue("gq").en)
        assertEquals("Ciudad de la Paz", CountryBank.byCode.getValue("gq").capitalEn)
        assertEquals("South Korea", CountryBank.byCode.getValue("kr").en)
        assertEquals("North Korea", CountryBank.byCode.getValue("kp").en)
        assertEquals("Taiwan", CountryBank.byCode.getValue("tw").en)
        assertEquals("Kosovo", CountryBank.byCode.getValue("xk").en)
        assertEquals("Türkiye", CountryBank.byCode.getValue("tr").en)
    }

    @Test
    fun turkeyIsRenamedToTuirkiyeWithOldNameNote() {
        val tr = CountryBank.byCode.getValue("tr")
        assertEquals("튀르키예", tr.ko)
        assertEquals("Türkiye", tr.en)
        assertEquals("옛 명칭: 터키", tr.note)
        // 옛 이름은 어느 나라의 이름·메모에도 남아 있지 않고, 메모로만 알려 준다.
        assertTrue(CountryBank.countries.none { it.ko == "터키" })
        assertTrue(CountryBank.countries.none { it.en == "Turkey" })
    }

    @Test
    fun ambiguousCapitalsCarryANote() {
        listOf("il", "za", "lk", "bo", "sz", "ye", "ps", "gq", "nr").forEach { code ->
            assertTrue("$code note", CountryBank.byCode.getValue(code).note.isNotBlank())
        }
    }
}
