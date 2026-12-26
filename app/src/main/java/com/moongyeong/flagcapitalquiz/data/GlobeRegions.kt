package com.moongyeong.flagcapitalquiz.data

/**
 * 대륙·세부 지역 정보(v0.3.0 지구본). `data/regions.json` 에서 `tools/gen_regions_kt.py` 로
 * 생성한 파일이라 손으로 고치지 말고 JSON 을 고친 뒤 다시 생성한다.
 * 분류는 UN M49 geoscheme 을 따른다.
 */
data class ContinentInfo(
    val id: String,
    val ko: String,
    val en: String,
    val color: Int,
    /** 지구본에서 이 대륙을 가운데에 둘 경도(도) */
    val centerLon: Float,
    /** 지구본에서 이 대륙을 가운데에 둘 위도(도) */
    val centerLat: Float,
    /** 이 대륙을 한 화면에 담는 각반지름(도) */
    val radiusDeg: Float
)

data class SubRegionInfo(
    val id: String,
    val continentId: String,
    val ko: String,
    val en: String,
    val color: Int
)

object GlobeRegions {
    val continents: List<ContinentInfo> = listOf(
        ContinentInfo("europe", "유럽", "Europe", 0xFF4F7DF0.toInt(), 15.0f, 50.0f, 22.0f),
        ContinentInfo("asia", "아시아", "Asia", 0xFFE89B3C.toInt(), 85.0f, 35.0f, 42.0f),
        ContinentInfo("north-america", "북아메리카", "North America", 0xFF8D6FE8.toInt(), -100.0f, 45.0f, 34.0f),
        ContinentInfo("south-america", "남아메리카", "South America", 0xFFE2607F.toInt(), -58.0f, -15.0f, 24.0f),
        ContinentInfo("africa", "아프리카", "Africa", 0xFF46A56A.toInt(), 20.0f, 3.0f, 34.0f),
        ContinentInfo("oceania", "오세아니아", "Oceania", 0xFF32A9C4.toInt(), 134.0f, -25.0f, 34.0f)
    )

    val subregions: List<SubRegionInfo> = listOf(
        SubRegionInfo("northern-europe", "europe", "북유럽", "Northern Europe", 0xFF5C93F2.toInt()),
        SubRegionInfo("western-europe", "europe", "서유럽", "Western Europe", 0xFF7C6BF2.toInt()),
        SubRegionInfo("eastern-europe", "europe", "동유럽", "Eastern Europe", 0xFF3E9BD6.toInt()),
        SubRegionInfo("southern-europe", "europe", "남유럽", "Southern Europe", 0xFF4EB8C9.toInt()),
        SubRegionInfo("eastern-asia", "asia", "동아시아", "Eastern Asia", 0xFFF5C542.toInt()),
        SubRegionInfo("south-eastern-asia", "asia", "동남아시아", "South-Eastern Asia", 0xFFF08A3E.toInt()),
        SubRegionInfo("southern-asia", "asia", "남아시아", "Southern Asia", 0xFFE0603F.toInt()),
        SubRegionInfo("central-asia", "asia", "중앙아시아", "Central Asia", 0xFFB99A5B.toInt()),
        SubRegionInfo("western-asia", "asia", "서아시아", "Western Asia", 0xFFE9A23B.toInt()),
        SubRegionInfo("northern-america", "north-america", "북아메리카", "Northern America", 0xFF9B7BF0.toInt()),
        SubRegionInfo("central-america", "north-america", "중앙아메리카", "Central America", 0xFFB56BE0.toInt()),
        SubRegionInfo("caribbean", "north-america", "카리브해", "Caribbean", 0xFF7D8BF2.toInt()),
        SubRegionInfo("south-america", "south-america", "남아메리카", "South America", 0xFFE86A8A.toInt()),
        SubRegionInfo("northern-africa", "africa", "북아프리카", "Northern Africa", 0xFF57B36A.toInt()),
        SubRegionInfo("western-africa", "africa", "서아프리카", "Western Africa", 0xFF3E9E5B.toInt()),
        SubRegionInfo("middle-africa", "africa", "중아프리카", "Middle Africa", 0xFF2F8C6E.toInt()),
        SubRegionInfo("eastern-africa", "africa", "동아프리카", "Eastern Africa", 0xFF6FC46A.toInt()),
        SubRegionInfo("southern-africa", "africa", "남아프리카", "Southern Africa", 0xFF8BBF4E.toInt()),
        SubRegionInfo("australia-new-zealand", "oceania", "오스트레일리아·뉴질랜드", "Australia and New Zealand", 0xFF3FB7D9.toInt()),
        SubRegionInfo("melanesia", "oceania", "멜라네시아", "Melanesia", 0xFF2FA7B5.toInt()),
        SubRegionInfo("micronesia", "oceania", "미크로네시아", "Micronesia", 0xFF5CC9E0.toInt()),
        SubRegionInfo("polynesia", "oceania", "폴리네시아", "Polynesia", 0xFF48A8C9.toInt())
    )

    private val subregionCodes: Map<String, List<String>> = mapOf(
        "northern-europe" to listOf("dk", "ee", "fi", "gb", "ie", "is", "lt", "lv", "no", "se"),
        "western-europe" to listOf("at", "be", "ch", "de", "fr", "li", "lu", "mc", "nl"),
        "eastern-europe" to listOf("bg", "by", "cz", "hu", "md", "pl", "ro", "ru", "sk", "ua"),
        "southern-europe" to listOf("ad", "al", "ba", "es", "gr", "hr", "it", "me", "mk", "mt", "pt", "rs", "si", "sm", "va", "xk"),
        "eastern-asia" to listOf("cn", "jp", "kp", "kr", "mn", "tw"),
        "south-eastern-asia" to listOf("bn", "id", "kh", "la", "mm", "my", "ph", "sg", "th", "tl", "vn"),
        "southern-asia" to listOf("af", "bd", "bt", "in", "ir", "lk", "mv", "np", "pk"),
        "central-asia" to listOf("kg", "kz", "tj", "tm", "uz"),
        "western-asia" to listOf("ae", "am", "az", "bh", "cy", "ge", "il", "iq", "jo", "kw", "lb", "om", "ps", "qa", "sa", "sy", "tr", "ye"),
        "northern-america" to listOf("ca", "us"),
        "central-america" to listOf("bz", "cr", "gt", "hn", "mx", "ni", "pa", "sv"),
        "caribbean" to listOf("ag", "bb", "bs", "cu", "dm", "do", "gd", "ht", "jm", "kn", "lc", "tt", "vc"),
        "south-america" to listOf("ar", "bo", "br", "cl", "co", "ec", "gy", "pe", "py", "sr", "uy", "ve"),
        "northern-africa" to listOf("dz", "eg", "ly", "ma", "sd", "tn"),
        "western-africa" to listOf("bf", "bj", "ci", "cv", "gh", "gm", "gn", "gw", "lr", "ml", "mr", "ne", "ng", "sn", "sl", "tg"),
        "middle-africa" to listOf("ao", "cd", "cf", "cg", "cm", "ga", "gq", "st", "td"),
        "eastern-africa" to listOf("bi", "dj", "er", "et", "ke", "km", "mg", "mu", "mw", "mz", "rw", "sc", "so", "ss", "tz", "ug", "zm", "zw"),
        "southern-africa" to listOf("bw", "ls", "na", "sz", "za"),
        "australia-new-zealand" to listOf("au", "nz"),
        "melanesia" to listOf("fj", "pg", "sb", "vu"),
        "micronesia" to listOf("fm", "ki", "mh", "nr", "pw"),
        "polynesia" to listOf("to", "tv", "ws")
    )

    /** 나라 코드 -> 세부 지역 id */
    val subregionByCode: Map<String, String> = buildMap {
        subregionCodes.forEach { (subId, codes) -> codes.forEach { put(it, subId) } }
    }

    private val continentById: Map<String, ContinentInfo> = continents.associateBy { it.id }
    private val subregionById: Map<String, SubRegionInfo> = subregions.associateBy { it.id }
    private val countryByCode: Map<String, Country> get() = CountryBank.byCode

    fun continent(id: String): ContinentInfo? = continentById[id]

    fun subregion(id: String): SubRegionInfo? = subregionById[id]

    fun subregionsOf(continentId: String): List<SubRegionInfo> =
        subregions.filter { it.continentId == continentId }

    fun subregionOf(code: String): SubRegionInfo? = subregionByCode[code]?.let { subregionById[it] }

    fun continentOf(code: String): ContinentInfo? =
        subregionOf(code)?.let { continentById[it.continentId] }

    fun codesIn(subregionId: String): List<String> = subregionCodes[subregionId] ?: emptyList()

    fun countriesIn(subregionId: String): List<Country> =
        codesIn(subregionId).mapNotNull { countryByCode[it] }

    fun codesInContinent(continentId: String): List<String> =
        subregionsOf(continentId).flatMap { codesIn(it.id) }

    fun countriesInContinent(continentId: String): List<Country> =
        codesInContinent(continentId).mapNotNull { countryByCode[it] }
}
