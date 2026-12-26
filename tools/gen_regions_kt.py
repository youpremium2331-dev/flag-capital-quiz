#!/usr/bin/env python3
"""data/regions.json -> app/src/main/java/com/moongyeong/flagcapitalquiz/data/GlobeRegions.kt

data/regions.json 이 지역 분류의 원본이다. 이 스크립트는 그 내용을 Kotlin 상수로 옮기고,
같은 내용이 이미 있으면 아무것도 바꾸지 않는다.
"""
import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
SRC = ROOT / "data" / "regions.json"
OUT = ROOT / "app/src/main/java/com/moongyeong/flagcapitalquiz/data/GlobeRegions.kt"


def kstr(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$") + '"'


def kcolor(hex_color: str) -> str:
    h = hex_color.lstrip("#").upper()
    return "0xFF%s.toInt()" % h


def main() -> int:
    data = json.loads(SRC.read_text(encoding="utf-8"))
    continents = data["continents"]
    subregions = data["subregions"]

    lines = []
    lines.append("package com.moongyeong.flagcapitalquiz.data")
    lines.append("")
    lines.append("/**")
    lines.append(" * 대륙·세부 지역 정보(v0.3.0 지구본). `data/regions.json` 에서 `tools/gen_regions_kt.py` 로")
    lines.append(" * 생성한 파일이라 손으로 고치지 말고 JSON 을 고친 뒤 다시 생성한다.")
    lines.append(" * 분류는 UN M49 geoscheme 을 따른다.")
    lines.append(" */")
    lines.append("data class ContinentInfo(")
    lines.append("    val id: String,")
    lines.append("    val ko: String,")
    lines.append("    val en: String,")
    lines.append("    val color: Int,")
    lines.append("    /** 지구본에서 이 대륙을 가운데에 둘 경도(도) */")
    lines.append("    val centerLon: Float,")
    lines.append("    /** 지구본에서 이 대륙을 가운데에 둘 위도(도) */")
    lines.append("    val centerLat: Float,")
    lines.append("    /** 이 대륙을 한 화면에 담는 각반지름(도) */")
    lines.append("    val radiusDeg: Float")
    lines.append(")")
    lines.append("")
    lines.append("data class SubRegionInfo(")
    lines.append("    val id: String,")
    lines.append("    val continentId: String,")
    lines.append("    val ko: String,")
    lines.append("    val en: String,")
    lines.append("    val color: Int")
    lines.append(")")
    lines.append("")
    lines.append("object GlobeRegions {")
    lines.append("    val continents: List<ContinentInfo> = listOf(")
    for i, c in enumerate(continents):
        comma = "," if i < len(continents) - 1 else ""
        lines.append("        ContinentInfo(%s, %s, %s, %s, %sf, %sf, %sf)%s" % (
            kstr(c["id"]), kstr(c["ko"]), kstr(c["en"]), kcolor(c["color"]),
            c["center"][0], c["center"][1], c["radius"], comma))
    lines.append("    )")
    lines.append("")
    lines.append("    val subregions: List<SubRegionInfo> = listOf(")
    for i, s in enumerate(subregions):
        comma = "," if i < len(subregions) - 1 else ""
        lines.append("        SubRegionInfo(%s, %s, %s, %s, %s)%s" % (
            kstr(s["id"]), kstr(s["continent"]), kstr(s["ko"]), kstr(s["en"]), kcolor(s["color"]), comma))
    lines.append("    )")
    lines.append("")
    lines.append("    private val subregionCodes: Map<String, List<String>> = mapOf(")
    for i, s in enumerate(subregions):
        comma = "," if i < len(subregions) - 1 else ""
        codes = ", ".join(kstr(c) for c in s["codes"])
        lines.append("        %s to listOf(%s)%s" % (kstr(s["id"]), codes, comma))
    lines.append("    )")
    lines.append("")
    lines.append("    /** 나라 코드 -> 세부 지역 id */")
    lines.append("    val subregionByCode: Map<String, String> = buildMap {")
    lines.append("        subregionCodes.forEach { (subId, codes) -> codes.forEach { put(it, subId) } }")
    lines.append("    }")
    lines.append("")
    lines.append("    private val continentById: Map<String, ContinentInfo> = continents.associateBy { it.id }")
    lines.append("    private val subregionById: Map<String, SubRegionInfo> = subregions.associateBy { it.id }")
    lines.append("    private val countryByCode: Map<String, Country> get() = CountryBank.byCode")
    lines.append("")
    lines.append("    fun continent(id: String): ContinentInfo? = continentById[id]")
    lines.append("")
    lines.append("    fun subregion(id: String): SubRegionInfo? = subregionById[id]")
    lines.append("")
    lines.append("    fun subregionsOf(continentId: String): List<SubRegionInfo> =")
    lines.append("        subregions.filter { it.continentId == continentId }")
    lines.append("")
    lines.append("    fun subregionOf(code: String): SubRegionInfo? = subregionByCode[code]?.let { subregionById[it] }")
    lines.append("")
    lines.append("    fun continentOf(code: String): ContinentInfo? =")
    lines.append("        subregionOf(code)?.let { continentById[it.continentId] }")
    lines.append("")
    lines.append("    fun codesIn(subregionId: String): List<String> = subregionCodes[subregionId] ?: emptyList()")
    lines.append("")
    lines.append("    fun countriesIn(subregionId: String): List<Country> =")
    lines.append("        codesIn(subregionId).mapNotNull { countryByCode[it] }")
    lines.append("")
    lines.append("    fun codesInContinent(continentId: String): List<String> =")
    lines.append("        subregionsOf(continentId).flatMap { codesIn(it.id) }")
    lines.append("")
    lines.append("    fun countriesInContinent(continentId: String): List<Country> =")
    lines.append("        codesInContinent(continentId).mapNotNull { countryByCode[it] }")
    lines.append("}")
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
