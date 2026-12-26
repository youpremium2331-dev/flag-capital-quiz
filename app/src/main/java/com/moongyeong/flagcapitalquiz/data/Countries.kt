package com.moongyeong.flagcapitalquiz.data

/**
 * 나라 하나. `data/countries.json` 에서 `tools/gen_countries_kt.py` 로 생성한 파일이라
 * 이 파일을 손으로 고치지 말고 JSON 을 고친 뒤 다시 생성한다.
 * [code] 는 ISO 3166-1 alpha-2 소문자(코소보는 비공식 코드 `xk`)이고
 * `res/drawable-nodpi/flag_<code>.png` 이름과 같다.
 */
data class Country(
    val code: String,
    val level: Int,
    val ko: String,
    val en: String,
    val capitalKo: String,
    val capitalEn: String,
    val note: String = ""
) {
    /** 유니코드 지역지표 문자 두 개로 만든 국기 이모지. */
    val flagEmoji: String get() = CountryBank.flagEmoji(code)
}

/** 197개국(유엔 회원국 193 + 바티칸·팔레스타인 + 대만·코소보)과 6단계 난이도. */
object CountryBank {
    const val TOTAL = 197
    const val LEVEL_COUNT = 6
    const val QUESTION_COUNT = 10
    const val OPTION_COUNT = 4

    val countries: List<Country> = listOf(
        Country("ar", 1, "아르헨티나", "Argentina", "부에노스아이레스", "Buenos Aires"),
        Country("at", 1, "오스트리아", "Austria", "빈", "Vienna"),
        Country("au", 1, "호주", "Australia", "캔버라", "Canberra"),
        Country("be", 1, "벨기에", "Belgium", "브뤼셀", "Brussels"),
        Country("br", 1, "브라질", "Brazil", "브라질리아", "Brasília"),
        Country("ca", 1, "캐나다", "Canada", "오타와", "Ottawa"),
        Country("ch", 1, "스위스", "Switzerland", "베른", "Bern", note = "법률상 '수도'는 없지만 베른이 사실상 수도예요."),
        Country("cn", 1, "중국", "China", "베이징", "Beijing"),
        Country("de", 1, "독일", "Germany", "베를린", "Berlin"),
        Country("eg", 1, "이집트", "Egypt", "카이로", "Cairo"),
        Country("es", 1, "스페인", "Spain", "마드리드", "Madrid"),
        Country("fr", 1, "프랑스", "France", "파리", "Paris"),
        Country("gb", 1, "영국", "United Kingdom", "런던", "London"),
        Country("gr", 1, "그리스", "Greece", "아테네", "Athens"),
        Country("in", 1, "인도", "India", "뉴델리", "New Delhi"),
        Country("it", 1, "이탈리아", "Italy", "로마", "Rome"),
        Country("jp", 1, "일본", "Japan", "도쿄", "Tokyo"),
        Country("ke", 1, "케냐", "Kenya", "나이로비", "Nairobi"),
        Country("mx", 1, "멕시코", "Mexico", "멕시코시티", "Mexico City"),
        Country("nl", 1, "네덜란드", "Netherlands", "암스테르담", "Amsterdam", note = "헌법상 수도는 암스테르담, 정부 청사는 헤이그에 있어요."),
        Country("nz", 1, "뉴질랜드", "New Zealand", "웰링턴", "Wellington"),
        Country("pe", 1, "페루", "Peru", "리마", "Lima"),
        Country("pl", 1, "폴란드", "Poland", "바르샤바", "Warsaw"),
        Country("pt", 1, "포르투갈", "Portugal", "리스본", "Lisbon"),
        Country("ru", 1, "러시아", "Russia", "모스크바", "Moscow"),
        Country("se", 1, "스웨덴", "Sweden", "스톡홀름", "Stockholm"),
        Country("th", 1, "태국", "Thailand", "방콕", "Bangkok"),
        Country("tr", 1, "튀르키예", "Türkiye", "앙카라", "Ankara", note = "옛 명칭: 터키"),
        Country("us", 1, "미국", "United States", "워싱턴 D.C.", "Washington, D.C."),
        Country("vn", 1, "베트남", "Vietnam", "하노이", "Hanoi"),
        Country("ae", 2, "아랍에미리트", "United Arab Emirates", "아부다비", "Abu Dhabi"),
        Country("cl", 2, "칠레", "Chile", "산티아고", "Santiago", note = "수도는 산티아고, 입법부는 발파라이소에 있어요."),
        Country("co", 2, "콜롬비아", "Colombia", "보고타", "Bogotá"),
        Country("cu", 2, "쿠바", "Cuba", "아바나", "Havana"),
        Country("cz", 2, "체코", "Czech Republic", "프라하", "Prague"),
        Country("dk", 2, "덴마크", "Denmark", "코펜하겐", "Copenhagen"),
        Country("et", 2, "에티오피아", "Ethiopia", "아디스아바바", "Addis Ababa"),
        Country("fi", 2, "핀란드", "Finland", "헬싱키", "Helsinki"),
        Country("hr", 2, "크로아티아", "Croatia", "자그레브", "Zagreb"),
        Country("hu", 2, "헝가리", "Hungary", "부다페스트", "Budapest"),
        Country("id", 2, "인도네시아", "Indonesia", "자카르타", "Jakarta"),
        Country("ie", 2, "아일랜드", "Ireland", "더블린", "Dublin"),
        Country("il", 2, "이스라엘", "Israel", "예루살렘", "Jerusalem", note = "예루살렘은 분쟁 지역이라 국제적으로 입장이 갈리는 수도예요."),
        Country("ir", 2, "이란", "Iran", "테헤란", "Tehran"),
        Country("is", 2, "아이슬란드", "Iceland", "레이캬비크", "Reykjavík"),
        Country("kp", 2, "북한", "North Korea", "평양", "Pyongyang"),
        Country("kr", 2, "한국", "South Korea", "서울", "Seoul"),
        Country("ma", 2, "모로코", "Morocco", "라바트", "Rabat"),
        Country("my", 2, "말레이시아", "Malaysia", "쿠알라룸푸르", "Kuala Lumpur", note = "공식 수도는 쿠알라룸푸르, 행정 수도는 푸트라자야예요."),
        Country("ng", 2, "나이지리아", "Nigeria", "아부자", "Abuja"),
        Country("no", 2, "노르웨이", "Norway", "오슬로", "Oslo"),
        Country("ph", 2, "필리핀", "Philippines", "마닐라", "Manila"),
        Country("pk", 2, "파키스탄", "Pakistan", "이슬라마바드", "Islamabad"),
        Country("qa", 2, "카타르", "Qatar", "도하", "Doha"),
        Country("ro", 2, "루마니아", "Romania", "부쿠레슈티", "Bucharest"),
        Country("sa", 2, "사우디아라비아", "Saudi Arabia", "리야드", "Riyadh"),
        Country("sg", 2, "싱가포르", "Singapore", "싱가포르", "Singapore", note = "도시 국가라 나라 이름이 곧 수도 이름이에요."),
        Country("tw", 2, "대만", "Taiwan", "타이베이", "Taipei"),
        Country("ua", 2, "우크라이나", "Ukraine", "키이우", "Kyiv"),
        Country("za", 2, "남아프리카공화국", "South Africa", "프리토리아", "Pretoria", note = "수도가 3개예요. 행정 프리토리아 · 입법 케이프타운 · 사법 블룸폰테인"),
        Country("al", 3, "알바니아", "Albania", "티라나", "Tirana"),
        Country("am", 3, "아르메니아", "Armenia", "예레반", "Yerevan"),
        Country("az", 3, "아제르바이잔", "Azerbaijan", "바쿠", "Baku"),
        Country("bg", 3, "불가리아", "Bulgaria", "소피아", "Sofia"),
        Country("by", 3, "벨라루스", "Belarus", "민스크", "Minsk"),
        Country("cy", 3, "키프로스", "Cyprus", "니코시아", "Nicosia"),
        Country("dz", 3, "알제리", "Algeria", "알제", "Algiers"),
        Country("ec", 3, "에콰도르", "Ecuador", "키토", "Quito"),
        Country("ee", 3, "에스토니아", "Estonia", "탈린", "Tallinn"),
        Country("ge", 3, "조지아", "Georgia", "트빌리시", "Tbilisi"),
        Country("iq", 3, "이라크", "Iraq", "바그다드", "Baghdad"),
        Country("kg", 3, "키르기스스탄", "Kyrgyzstan", "비슈케크", "Bishkek"),
        Country("kh", 3, "캄보디아", "Cambodia", "프놈펜", "Phnom Penh"),
        Country("kz", 3, "카자흐스탄", "Kazakhstan", "아스타나", "Astana", note = "2019~2022년에는 누르술탄으로 불렸어요."),
        Country("la", 3, "라오스", "Laos", "비엔티안", "Vientiane"),
        Country("lt", 3, "리투아니아", "Lithuania", "빌뉴스", "Vilnius"),
        Country("lu", 3, "룩셈부르크", "Luxembourg", "룩셈부르크", "Luxembourg", note = "나라 이름이 곧 수도 이름이에요."),
        Country("lv", 3, "라트비아", "Latvia", "리가", "Riga"),
        Country("md", 3, "몰도바", "Moldova", "키시너우", "Chișinău"),
        Country("mm", 3, "미얀마", "Myanmar", "네피도", "Naypyidaw", note = "2005년 양곤에서 네피도로 천도했어요."),
        Country("mn", 3, "몽골", "Mongolia", "울란바타르", "Ulaanbaatar"),
        Country("mt", 3, "몰타", "Malta", "발레타", "Valletta"),
        Country("rs", 3, "세르비아", "Serbia", "베오그라드", "Belgrade"),
        Country("si", 3, "슬로베니아", "Slovenia", "류블랴나", "Ljubljana"),
        Country("sk", 3, "슬로바키아", "Slovakia", "브라티슬라바", "Bratislava"),
        Country("tn", 3, "튀니지", "Tunisia", "튀니스", "Tunis"),
        Country("tz", 3, "탄자니아", "Tanzania", "도도마", "Dodoma", note = "공식 수도는 도도마, 최대 도시는 다르에스살람이에요."),
        Country("uy", 3, "우루과이", "Uruguay", "몬테비데오", "Montevideo"),
        Country("uz", 3, "우즈베키스탄", "Uzbekistan", "타슈켄트", "Tashkent"),
        Country("ve", 3, "베네수엘라", "Venezuela", "카라카스", "Caracas"),
        Country("af", 4, "아프가니스탄", "Afghanistan", "카불", "Kabul"),
        Country("ao", 4, "앙골라", "Angola", "루안다", "Luanda"),
        Country("ba", 4, "보스니아 헤르체고비나", "Bosnia and Herzegovina", "사라예보", "Sarajevo"),
        Country("bd", 4, "방글라데시", "Bangladesh", "다카", "Dhaka"),
        Country("bo", 4, "볼리비아", "Bolivia", "수크레", "Sucre", note = "헌법상 수도는 수크레, 정부가 있는 행정 수도는 라파스예요."),
        Country("ci", 4, "코트디부아르", "Ivory Coast", "야무수크로", "Yamoussoukro", note = "공식 수도는 야무수크로, 경제 중심지는 아비장이에요."),
        Country("cm", 4, "카메룬", "Cameroon", "야운데", "Yaoundé"),
        Country("cr", 4, "코스타리카", "Costa Rica", "산호세", "San José"),
        Country("gt", 4, "과테말라", "Guatemala", "과테말라시티", "Guatemala City"),
        Country("jo", 4, "요르단", "Jordan", "암만", "Amman"),
        Country("kw", 4, "쿠웨이트", "Kuwait", "쿠웨이트", "Kuwait City"),
        Country("lb", 4, "레바논", "Lebanon", "베이루트", "Beirut"),
        Country("lk", 4, "스리랑카", "Sri Lanka", "스리자야와르데네푸라코테", "Sri Jayawardenepura Kotte", note = "콜롬보가 최대 도시이고, 공식 입법 수도는 스리자야와르데네푸라코테예요."),
        Country("ly", 4, "리비아", "Libya", "트리폴리", "Tripoli"),
        Country("me", 4, "몬테네그로", "Montenegro", "포드고리차", "Podgorica"),
        Country("mg", 4, "마다가스카르", "Madagascar", "안타나나리보", "Antananarivo"),
        Country("mk", 4, "북마케도니아", "North Macedonia", "스코페", "Skopje"),
        Country("mz", 4, "모잠비크", "Mozambique", "마푸투", "Maputo"),
        Country("na", 4, "나미비아", "Namibia", "빈트후크", "Windhoek"),
        Country("np", 4, "네팔", "Nepal", "카트만두", "Kathmandu"),
        Country("om", 4, "오만", "Oman", "무스카트", "Muscat"),
        Country("pa", 4, "파나마", "Panama", "파나마시티", "Panama City"),
        Country("py", 4, "파라과이", "Paraguay", "아순시온", "Asunción"),
        Country("rw", 4, "르완다", "Rwanda", "키갈리", "Kigali"),
        Country("sn", 4, "세네갈", "Senegal", "다카르", "Dakar"),
        Country("sy", 4, "시리아", "Syria", "다마스쿠스", "Damascus"),
        Country("tj", 4, "타지키스탄", "Tajikistan", "두샨베", "Dushanbe"),
        Country("xk", 4, "코소보", "Kosovo", "프리슈티나", "Pristina"),
        Country("ye", 4, "예멘", "Yemen", "사나", "Sanaa", note = "헌법상 수도는 사나, 내전 중 임시 수도는 아덴이에요."),
        Country("zm", 4, "잠비아", "Zambia", "루사카", "Lusaka"),
        Country("ad", 5, "안도라", "Andorra", "안도라라벨랴", "Andorra la Vella"),
        Country("bf", 5, "부르키나파소", "Burkina Faso", "와가두구", "Ouagadougou"),
        Country("bh", 5, "바레인", "Bahrain", "마나마", "Manama"),
        Country("bn", 5, "브루나이", "Brunei", "반다르스리브가완", "Bandar Seri Begawan"),
        Country("bt", 5, "부탄", "Bhutan", "팀부", "Thimphu"),
        Country("bw", 5, "보츠와나", "Botswana", "가보로네", "Gaborone"),
        Country("cd", 5, "콩고민주공화국", "Democratic Republic of the Congo", "킨샤사", "Kinshasa"),
        Country("cg", 5, "콩고공화국", "Republic of the Congo", "브라자빌", "Brazzaville"),
        Country("do", 5, "도미니카 공화국", "Dominican Republic", "산토도밍고", "Santo Domingo"),
        Country("fj", 5, "피지", "Fiji", "수바", "Suva"),
        Country("ga", 5, "가봉", "Gabon", "리브르빌", "Libreville"),
        Country("hn", 5, "온두라스", "Honduras", "테구시갈파", "Tegucigalpa"),
        Country("ht", 5, "아이티", "Haiti", "포르토프랭스", "Port-au-Prince"),
        Country("jm", 5, "자메이카", "Jamaica", "킹스턴", "Kingston"),
        Country("mc", 5, "모나코", "Monaco", "모나코", "Monaco", note = "도시 국가라 나라 이름이 곧 수도 이름이에요."),
        Country("ml", 5, "말리", "Mali", "바마코", "Bamako"),
        Country("mr", 5, "모리타니", "Mauritania", "누악쇼트", "Nouakchott"),
        Country("mv", 5, "몰디브", "Maldives", "말레", "Malé"),
        Country("mw", 5, "말라위", "Malawi", "릴롱궤", "Lilongwe"),
        Country("ne", 5, "니제르", "Niger", "니아메", "Niamey"),
        Country("ni", 5, "니카라과", "Nicaragua", "마나과", "Managua"),
        Country("pg", 5, "파푸아뉴기니", "Papua New Guinea", "포트모르즈비", "Port Moresby"),
        Country("sm", 5, "산마리노", "San Marino", "산마리노", "San Marino", note = "도시 국가라 나라 이름이 곧 수도 이름이에요."),
        Country("so", 5, "소말리아", "Somalia", "모가디슈", "Mogadishu"),
        Country("ss", 5, "남수단", "South Sudan", "주바", "Juba"),
        Country("td", 5, "차드", "Chad", "은자메나", "N'Djamena"),
        Country("tl", 5, "동티모르", "Timor-Leste", "딜리", "Dili"),
        Country("tm", 5, "투르크메니스탄", "Turkmenistan", "아시가바트", "Ashgabat"),
        Country("vu", 5, "바누아투", "Vanuatu", "포트빌라", "Port Vila"),
        Country("ws", 5, "사모아", "Samoa", "아피아", "Apia"),
        Country("ag", 6, "앤티가 바부다", "Antigua and Barbuda", "세인트존스", "St. John's"),
        Country("bb", 6, "바베이도스", "Barbados", "브리지타운", "Bridgetown"),
        Country("bi", 6, "부룬디", "Burundi", "기테가", "Gitega", note = "2019년 부줌부라에서 기테가로 천도했어요."),
        Country("bj", 6, "베냉", "Benin", "포르토노보", "Porto-Novo"),
        Country("bs", 6, "바하마", "Bahamas", "나소", "Nassau"),
        Country("bz", 6, "벨리즈", "Belize", "벨모판", "Belmopan"),
        Country("cf", 6, "중앙아프리카공화국", "Central African Republic", "방기", "Bangui"),
        Country("cv", 6, "카보베르데", "Cabo Verde", "프라이아", "Praia"),
        Country("dj", 6, "지부티", "Djibouti", "지부티", "Djibouti", note = "나라 이름이 곧 수도 이름이에요."),
        Country("dm", 6, "도미니카 연방", "Dominica", "로조", "Roseau"),
        Country("er", 6, "에리트레아", "Eritrea", "아스마라", "Asmara"),
        Country("fm", 6, "미크로네시아", "Micronesia", "팔리키르", "Palikir"),
        Country("gd", 6, "그레나다", "Grenada", "세인트조지스", "St. George's"),
        Country("gh", 6, "가나", "Ghana", "아크라", "Accra"),
        Country("gm", 6, "감비아", "Gambia", "반줄", "Banjul"),
        Country("gn", 6, "기니", "Guinea", "코나크리", "Conakry"),
        Country("gq", 6, "적도 기니", "Equatorial Guinea", "시우다드데라파스", "Ciudad de la Paz", note = "2026년 1월 말라보에서 시우다드데라파스로 천도했어요. 말라보는 여전히 실질 행정 중심지예요."),
        Country("gw", 6, "기니비사우", "Guinea-Bissau", "비사우", "Bissau"),
        Country("gy", 6, "가이아나", "Guyana", "조지타운", "Georgetown"),
        Country("ki", 6, "키리바시", "Kiribati", "사우스타라와", "South Tarawa"),
        Country("km", 6, "코모로", "Comoros", "모로니", "Moroni"),
        Country("kn", 6, "세인트키츠 네비스", "Saint Kitts and Nevis", "바스테르", "Basseterre"),
        Country("lc", 6, "세인트루시아", "Saint Lucia", "캐스트리스", "Castries"),
        Country("li", 6, "리히텐슈타인", "Liechtenstein", "파두츠", "Vaduz"),
        Country("lr", 6, "라이베리아", "Liberia", "몬로비아", "Monrovia"),
        Country("ls", 6, "레소토", "Lesotho", "마세루", "Maseru"),
        Country("mh", 6, "마셜제도", "Marshall Islands", "마주로", "Majuro"),
        Country("mu", 6, "모리셔스", "Mauritius", "포트루이스", "Port Louis"),
        Country("nr", 6, "나우루", "Nauru", "야렌", "Yaren", note = "공식 수도는 없고 야렌이 사실상 수도예요."),
        Country("ps", 6, "팔레스타인", "Palestine", "라말라", "Ramallah", note = "행정 중심은 라말라이고, 팔레스타인이 표방하는 수도는 동예루살렘이에요."),
        Country("pw", 6, "팔라우", "Palau", "응게룰무드", "Ngerulmud"),
        Country("sb", 6, "솔로몬제도", "Solomon Islands", "호니아라", "Honiara"),
        Country("sc", 6, "세이셸", "Seychelles", "빅토리아", "Victoria"),
        Country("sd", 6, "수단", "Sudan", "하르툼", "Khartoum"),
        Country("sl", 6, "시에라리온", "Sierra Leone", "프리타운", "Freetown"),
        Country("sr", 6, "수리남", "Suriname", "파라마리보", "Paramaribo"),
        Country("st", 6, "상투메 프린시페", "São Tomé and Príncipe", "상투메", "São Tomé"),
        Country("sv", 6, "엘살바도르", "El Salvador", "산살바도르", "San Salvador"),
        Country("sz", 6, "에스와티니", "Eswatini", "음바바네", "Mbabane", note = "행정 수도는 음바바네, 왕실·입법 수도는 로밤바예요."),
        Country("tg", 6, "토고", "Togo", "로메", "Lomé"),
        Country("to", 6, "통가", "Tonga", "누쿠알로파", "Nuku'alofa"),
        Country("tt", 6, "트리니다드 토바고", "Trinidad and Tobago", "포트오브스페인", "Port of Spain"),
        Country("tv", 6, "투발루", "Tuvalu", "푸나푸티", "Funafuti"),
        Country("ug", 6, "우간다", "Uganda", "캄팔라", "Kampala"),
        Country("va", 6, "바티칸", "Vatican City", "바티칸", "Vatican City", note = "바티칸 시국은 도시 국가라 나라 이름이 곧 수도 이름이에요."),
        Country("vc", 6, "세인트빈센트 그레나딘", "Saint Vincent and the Grenadines", "킹스타운", "Kingstown"),
        Country("zw", 6, "짐바브웨", "Zimbabwe", "하라레", "Harare")
    )

    val byLevel: Map<Int, List<Country>> = countries.groupBy { it.level }
    val byCode: Map<String, Country> = countries.associateBy { it.code }

    fun level(level: Int): List<Country> = byLevel[level] ?: emptyList()

    /** 알파벳 두 글자 코드를 유니코드 지역지표 문자(🇦~🇿) 두 개로 바꾼다. 예: `jp` -> 🇯🇵 */
    fun flagEmoji(code: String): String {
        val upper = code.trim().uppercase()
        if (upper.length != 2) return ""
        val sb = StringBuilder()
        for (ch in upper) {
            if (ch !in 'A'..'Z') return ""
            sb.appendCodePoint(0x1F1E6 + (ch - 'A'))
        }
        return sb.toString()
    }
}

/** 난이도 단계 이름과 힌트. */
data class LevelInfo(val level: Int, val name: String, val hint: String)

val LEVEL_INFOS: List<LevelInfo> = listOf(
    LevelInfo(1, "아주 쉬움", "일본·프랑스·미국·호주 등"),
    LevelInfo(2, "쉬움", "노르웨이·체코·필리핀·칠레 등"),
    LevelInfo(3, "보통", "슬로바키아·몽골·탄자니아 등"),
    LevelInfo(4, "어려움", "보스니아·시리아·마다가스카르"),
    LevelInfo(5, "아주 어려움", "안도라·부탄·피지·바누아투 등"),
    LevelInfo(6, "최고 난이도", "투발루·나우루·세이셸·바티칸")
)

fun levelInfo(level: Int): LevelInfo =
    LEVEL_INFOS.firstOrNull { it.level == level } ?: LEVEL_INFOS.first()
