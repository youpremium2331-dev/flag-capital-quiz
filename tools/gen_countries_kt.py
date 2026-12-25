#!/usr/bin/env python3
"""data/countries.json -> app/src/main/java/com/moongyeong/flagcapitalquiz/data/Countries.kt

data/countries.json 이 데이터의 원본이다. 이 스크립트는 그 내용을 Kotlin 상수로 옮기고,
같은 내용이 이미 있으면 아무것도 바꾸지 않는다.
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "data" / "countries.json"
OUT = ROOT / "app/src/main/java/com/moongyeong/flagcapitalquiz/data/Countries.kt"


def kstr(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def main() -> int:
    rows = json.loads(SRC.read_text(encoding="utf-8"))
    lines = []
    lines.append("package com.moongyeong.flagcapitalquiz.data")
    lines.append("")
    lines.append("/**")
    lines.append(" * 나라 하나. `data/countries.json` 에서 `tools/gen_countries_kt.py` 로 생성한 파일이라")
    lines.append(" * 이 파일을 손으로 고치지 말고 JSON 을 고친 뒤 다시 생성한다.")
    lines.append(" * [code] 는 ISO 3166-1 alpha-2 소문자(코소보는 비공식 코드 `xk`)이고")
    lines.append(" * `res/drawable-nodpi/flag_<code>.png` 이름과 같다.")
    lines.append(" */")
    lines.append("data class Country(")
    lines.append("    val code: String,")
    lines.append("    val level: Int,")
    lines.append("    val ko: String,")
    lines.append("    val en: String,")
    lines.append("    val capitalKo: String,")
    lines.append("    val capitalEn: String,")
    lines.append("    val note: String = \"\"")
    lines.append(") {")
    lines.append("    /** 유니코드 지역지표 문자 두 개로 만든 국기 이모지. */")
    lines.append("    val flagEmoji: String get() = CountryBank.flagEmoji(code)")
    lines.append("}")
    lines.append("")
    lines.append("/** 197개국(유엔 회원국 193 + 바티칸·팔레스타인 + 대만·코소보)과 6단계 난이도. */")
    lines.append("object CountryBank {")
    lines.append("    const val TOTAL = %d" % len(rows))
    lines.append("    const val LEVEL_COUNT = 6")
    lines.append("    const val QUESTION_COUNT = 10")
    lines.append("    const val OPTION_COUNT = 4")
    lines.append("")
    lines.append("    val countries: List<Country> = listOf(")
    for i, r in enumerate(rows):
        comma = "," if i < len(rows) - 1 else ""
        note = (", note = " + kstr(r["note"])) if r.get("note") else ""
        lines.append(
            "        Country(%s, %d, %s, %s, %s, %s%s)%s"
            % (
                kstr(r["code"]),
                r["level"],
                kstr(r["ko"]),
                kstr(r["en"]),
                kstr(r["capKo"]),
                kstr(r["capEn"]),
                note,
                comma,
            )
        )
    lines.append("    )")
    lines.append("")
    lines.append("    val byLevel: Map<Int, List<Country>> = countries.groupBy { it.level }")
    lines.append("    val byCode: Map<String, Country> = countries.associateBy { it.code }")
    lines.append("")
    lines.append("    fun level(level: Int): List<Country> = byLevel[level] ?: emptyList()")
    lines.append("")
    lines.append("    /** 알파벳 두 글자 코드를 유니코드 지역지표 문자(🇦~🇿) 두 개로 바꾼다. 예: `jp` -> 🇯🇵 */")
    lines.append("    fun flagEmoji(code: String): String {")
    lines.append("        val upper = code.trim().uppercase()")
    lines.append("        if (upper.length != 2) return \"\"")
    lines.append("        val sb = StringBuilder()")
    lines.append("        for (ch in upper) {")
    lines.append("            if (ch !in 'A'..'Z') return \"\"")
    lines.append("            sb.appendCodePoint(0x1F1E6 + (ch - 'A'))")
    lines.append("        }")
    lines.append("        return sb.toString()")
    lines.append("    }")
    lines.append("}")
    lines.append("")
    lines.append("/** 난이도 단계 이름과 힌트. */")
    lines.append("data class LevelInfo(val level: Int, val name: String, val hint: String)")
    lines.append("")
    lines.append("val LEVEL_INFOS: List<LevelInfo> = listOf(")
    infos = [
        (1, "아주 쉬움", "일본·프랑스·미국·호주 등"),
        (2, "쉬움", "노르웨이·체코·필리핀·칠레 등"),
        (3, "보통", "슬로바키아·몽골·탄자니아 등"),
        (4, "어려움", "보스니아·시리아·마다가스카르"),
        (5, "아주 어려움", "안도라·부탄·피지·바누아투 등"),
        (6, "최고 난이도", "투발루·나우루·세이셸·바티칸"),
    ]
    for i, (lv, name, hint) in enumerate(infos):
        comma = "," if i < len(infos) - 1 else ""
        lines.append("    LevelInfo(%d, %s, %s)%s" % (lv, kstr(name), kstr(hint), comma))
    lines.append(")")
    lines.append("")
    lines.append("fun levelInfo(level: Int): LevelInfo =")
    lines.append("    LEVEL_INFOS.firstOrNull { it.level == level } ?: LEVEL_INFOS.first()")
    lines.append("")

    text = "\n".join(lines)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    old = OUT.read_text(encoding="utf-8") if OUT.exists() else None
    if old != text:
        OUT.write_text(text, encoding="utf-8")
        print("wrote", OUT)
    else:
        print("unchanged", OUT)
    return 0


if __name__ == "__main__":
    sys.exit(main())
