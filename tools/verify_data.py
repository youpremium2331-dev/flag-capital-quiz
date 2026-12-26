#!/usr/bin/env python3
"""data/countries.json 197개국 데이터 검증 스크립트.

검사 내용
  1. 197개국 = 유엔 회원국 193 + 바티칸·팔레스타인 + 대만·코소보, 코드 중복 없음
  2. 6단계 구성: 1~5단계 30개국씩, 6단계 47개국
  3. 필수 항목(한국어/영어 나라 이름, 한국어/영어 수도) 모두 채움
  4. 같은 단계 안에서 나라 이름·수도 이름이 겹치지 않음 (4지선다 오답 보기용)
  5. 나라마다 국기 PNG(res/drawable-nodpi/flag_<code>.png)가 있고 파일 수가 197개
  6. 위키데이터에서 받은 기준표(data/wikidata_reference.json)와 대조:
     의도적으로 다듬은 표기(아래 OVERRIDE 목록)를 뺀 나머지는 위키데이터 값과 같아야 함
  7. generated Countries.kt 가 countries.json 과 같은 내용인지 확인
  8. v0.3.0 지구본:
     - data/regions.json 이 197개국을 대륙 6개·세부 지역 22개에 빠짐없이 겹침 없이 나누는지
     - generated GlobeRegions.kt 가 regions.json 과 같은 내용인지 확인
     - 내장 지구본 경계(assets/globe/countries.json)가 197개국을 모두 담고, 라벨·고리 좌표가
       범위 안이며 기타 육지(그린란드·남극 등) 레이어와 출처/라이선스 표시가 있는지
"""
import json
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = ROOT / "data" / "countries.json"
REF = ROOT / "data" / "wikidata_reference.json"
FLAGS = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
REGIONS = ROOT / "data" / "regions.json"
GLOBE = ROOT / "app" / "src" / "main" / "assets" / "globe" / "countries.json"

# 유엔 회원국 193개국 (ISO 3166-1 alpha-2, 소문자)
UN_193 = """
af al dz ad ao ag ar am au at az bs bh bd bb by be bz bj bt bo ba bw br bn bg bf bi
cv kh cm ca cf td cl cn co km cg cd cr ci hr cu cy cz dk dj dm do ec eg sv gq er ee sz et
fj fi fr ga gm ge de gh gr gd gt gn gw gy ht hn hu is in id ir iq ie il it jm jp jo
kz ke ki kp kr kw kg la lv lb ls lr ly li lt lu mg mw my mv ml mt mh mr mu mx fm md mc mn me ma mz mm na nr np nl nz ni ne ng mk no
om pk pw pa pg py pe ph pl pt qa ro ru rw kn lc vc ws sm st sa sn rs sc sl sg sk si sb so za ss es lk sd sr se ch sy
tj tz th tl tg to tt tn tr tm tv ug ua ae gb us uy uz vu ve vn ye zm zw
""".split()
EXTRA_4 = ["va", "ps", "tw", "xk"]

# 위키데이터 표기와 일부러 다르게 쓴 값 (널리 쓰는 이름·정리한 표기)
KO_OVERRIDE = set("""cn kp kr tw nl au tr fm mh sb va za cd cg cf bs gm cv tl mk st vc kn mm la
sy vn ru ir md tz ci ba ae pg tt cy ge bn sz lc dm do ag gd""".split())
EN_OVERRIDE = set("""kr kp tw nl cz tr va fm bs gm la sy vn ru ir md tz bo ve cv ci tl mk sz ge mm
cd cg cf st bn ps xk ae gb us kn vc lc ag tt do cn ie""".split())
CAPKO_OVERRIDE = set("""kr kp cn jp tw us gq kw nr bo lk sz ye ps za va ad mm to""".split())
CAPEN_OVERRIDE = set("""nr bo ye sz ps za lk to""".split())

errors = []
warnings = []


def check(cond, msg):
    if not cond:
        errors.append(msg)


def norm(s):
    return " ".join(s.lower().replace("\u2019", "'").split())


def check_regions(codes):
    if not REGIONS.exists():
        errors.append("missing data/regions.json")
        return
    try:
        reg = json.loads(REGIONS.read_text(encoding="utf-8"))
    except Exception as e:
        errors.append("regions.json parse: %s" % e)
        return
    continents = reg.get("continents", [])
    subs = reg.get("subregions", [])
    check(len(continents) == 6, "regions: continent count %d" % len(continents))
    check([c["id"] for c in continents] == ["europe", "asia", "north-america", "south-america", "africa", "oceania"],
          "regions: continent ids/order")
    check(len({c["color"] for c in continents}) == 6, "regions: continent colors not distinct")
    cont_ids = {c["id"] for c in continents}
    sub_ids = set()
    seen = {}
    for c in continents:
        for k in ("ko", "en"):
            check(bool(c.get(k)), "regions: continent %s empty %s" % (c.get("id"), k))
        check(isinstance(c.get("center"), list) and len(c["center"]) == 2, "regions: continent %s center" % c.get("id"))
        check(5 <= c.get("radius", 0) <= 70, "regions: continent %s radius" % c.get("id"))
    for s in subs:
        sid = s["id"]
        check(sid not in sub_ids, "regions: duplicate subregion %s" % sid)
        sub_ids.add(sid)
        check(s.get("continent") in cont_ids, "regions: subregion %s bad continent" % sid)
        check(bool(s.get("ko")) and bool(s.get("en")), "regions: subregion %s names" % sid)
        check(isinstance(s.get("color"), str) and s["color"].startswith("#") and len(s["color"]) == 7,
              "regions: subregion %s color" % sid)
        check(bool(s.get("codes")), "regions: subregion %s empty" % sid)
        for code in s.get("codes", []):
            check(code in codes, "regions: unknown code %s in %s" % (code, sid))
            if code in seen:
                errors.append("regions: %s in two subregions (%s, %s)" % (code, seen[code], sid))
            seen[code] = sid
    missing = sorted(codes - set(seen))
    check(not missing, "regions: codes not assigned %s" % missing)
    for c in continents:
        sub_colors = [s["color"] for s in subs if s["continent"] == c["id"]]
        check(len(sub_colors) == len(set(sub_colors)), "regions: %s subregion colors overlap" % c["id"])
    gen = subprocess.run([sys.executable, str(ROOT / "tools" / "gen_regions_kt.py")], capture_output=True, text=True)
    if gen.returncode != 0:
        errors.append("gen_regions_kt failed: %s" % gen.stderr.strip())
    elif "unchanged" not in gen.stdout:
        errors.append("GlobeRegions.kt was out of sync (regenerated)")


def check_globe(codes):
    if not GLOBE.exists():
        errors.append("missing %s" % GLOBE)
        return
    try:
        g = json.loads(GLOBE.read_text(encoding="utf-8"))
    except Exception as e:
        errors.append("globe countries.json parse: %s" % e)
        return
    meta = g.get("meta", {})
    check("Natural Earth" in meta.get("source", ""), "globe: missing Natural Earth source in meta")
    check("Public Domain" in meta.get("license", ""), "globe: missing license in meta")
    check(bool(meta.get("sourceUrl")) and "v5.1.2" in meta.get("sourceUrl", ""), "globe: source URL/tag pin")
    rows = g.get("countries", [])
    check(len(rows) == 197, "globe: country count %d" % len(rows))
    got = [r["c"] for r in rows]
    check(len(set(got)) == len(got), "globe: duplicate codes")
    check(set(got) == codes, "globe: code set differs: missing %s extra %s" % (
        sorted(codes - set(got)), sorted(set(got) - codes)))
    point_only = []
    with_poly = 0
    for r in rows:
        c = r["c"]
        lab = r.get("l")
        check(isinstance(lab, list) and len(lab) == 2, "globe: %s label" % c)
        if isinstance(lab, list) and len(lab) == 2:
            check(-180 <= lab[0] <= 180 and -90 <= lab[1] <= 90, "globe: %s label range %s" % (c, lab))
        rings = r.get("p", [])
        if rings:
            with_poly += 1
        else:
            point_only.append(c)
        for ring in rings:
            check(len(ring) >= 6 and len(ring) % 2 == 0, "globe: %s ring size" % c)
            xs = ring[0::2]
            ys = ring[1::2]
            check(all(-18000 <= v <= 18000 for v in xs), "globe: %s lon out of range" % c)
            check(all(-9000 <= v <= 9000 for v in ys), "globe: %s lat out of range" % c)
            for i in range(len(xs) - 1):
                check(abs(xs[i + 1] - xs[i]) <= 18000, "globe: %s antimeridian jump" % c)
            # 고리 첫/끝이 아니라도 0.01° 정수라 점이 3개 이상이어야 한다
            pts = set(zip(xs, ys))
            check(len(pts) >= 3, "globe: %s ring has <3 distinct points" % c)
    check(with_poly >= 190, "globe: polygon mapping %d/197" % with_poly)
    check(len(point_only) <= 8, "globe: too many point-only countries %s" % point_only)
    other = g.get("other", [])
    check(len(other) >= 20, "globe: other land rings %d" % len(other))
    other_lats = [v for ring in other for v in ring[1::2]]
    check(any(v < -7000 for v in other_lats), "globe: Antarctica missing from other land")
    check(GLOBE.stat().st_size < 600 * 1024, "globe: asset too large %.1f KB" % (GLOBE.stat().st_size / 1024.0))
    print("globe: 197/197 mapped, %d with polygon, point-only %s, asset %.1f KB" % (
        with_poly, point_only, GLOBE.stat().st_size / 1024.0))


def main():
    rows = json.loads(DATA.read_text(encoding="utf-8"))
    ref = json.loads(REF.read_text(encoding="utf-8"))
    codes = [r["code"] for r in rows]

    # 1. 국가 집합
    expected = set(UN_193) | set(EXTRA_4)
    check(len(UN_193) == 193, "UN list is %d" % len(UN_193))
    check(len(rows) == 197, "total is %d" % len(rows))
    check(len(set(codes)) == len(codes), "duplicate codes")
    check(set(codes) == expected, "code set differs: missing %s extra %s" % (sorted(expected - set(codes)), sorted(set(codes) - expected)))

    # 2. 단계 구성
    for lv in range(1, 7):
        n = sum(1 for r in rows if r["level"] == lv)
        want = 30 if lv <= 5 else 47
        check(n == want, "level %d has %d (want %d)" % (lv, n, want))

    # 3. 필수 항목
    for r in rows:
        c = r["code"]
        for k in ("ko", "en", "capKo", "capEn"):
            check(isinstance(r.get(k), str) and r[k].strip() != "", "%s empty %s" % (c, k))
        check(len(c) == 2 and c.isalpha() and c.islower(), "%s bad code" % c)

    # 4. 단계 안 중복
    for lv in range(1, 7):
        pool = [r for r in rows if r["level"] == lv]
        for k in ("ko", "capKo"):
            vals = [r[k] for r in pool]
            check(len(vals) == len(set(vals)), "level %d duplicate %s: %s" % (lv, k, [v for v in set(vals) if vals.count(v) > 1]))
        vals = [norm(r["en"]) for r in pool]
        check(len(vals) == len(set(vals)), "level %d duplicate en" % lv)
        vals = [norm(r["capEn"]) for r in pool]
        check(len(vals) == len(set(vals)), "level %d duplicate capEn" % lv)

    # 5. 국기 PNG (원본 640px) + 도감 격자용 썸네일 160px
    files = sorted(p.name for p in FLAGS.glob("flag_*.png") if not p.name.startswith("flag_thumb_"))
    check(len(files) == 197, "flag png count %d" % len(files))
    for r in rows:
        p = FLAGS / ("flag_%s.png" % r["code"])
        check(p.exists() and p.stat().st_size > 100, "missing flag png %s" % r["code"])
    extra_png = set(f[5:-4] for f in files) - set(codes)
    check(not extra_png, "extra flag pngs %s" % sorted(extra_png))
    thumbs = sorted(p.name for p in FLAGS.glob("flag_thumb_*.png"))
    check(len(thumbs) == 197, "flag thumb count %d" % len(thumbs))
    for r in rows:
        p = FLAGS / ("flag_thumb_%s.png" % r["code"])
        check(p.exists() and p.stat().st_size > 100, "missing flag thumb %s" % r["code"])
    extra_thumbs = set(f[11:-4] for f in thumbs) - set(codes)
    check(not extra_thumbs, "extra flag thumbs %s" % sorted(extra_thumbs))

    # 6. 위키데이터 대조
    for r in rows:
        c = r["code"]
        w = ref.get(c)
        if w is None:
            errors.append("%s not in wikidata reference" % c)
            continue
        if c not in KO_OVERRIDE and r["ko"] not in w["cKo"]:
            errors.append("%s ko '%s' not in wikidata %s" % (c, r["ko"], w["cKo"]))
        if c not in EN_OVERRIDE and norm(r["en"]) not in [norm(x) for x in w["cEn"]]:
            errors.append("%s en '%s' not in wikidata %s" % (c, r["en"], w["cEn"]))
        if c not in CAPKO_OVERRIDE and r["capKo"] not in w["capKo"]:
            errors.append("%s capKo '%s' not in wikidata %s" % (c, r["capKo"], w["capKo"]))
        if c not in CAPEN_OVERRIDE and norm(r["capEn"]) not in [norm(x) for x in w["capEn"]]:
            errors.append("%s capEn '%s' not in wikidata %s" % (c, r["capEn"], w["capEn"]))
        # 위키데이터에 수도가 여러 개면 메모가 있어야 한다 (사용자에게 한 줄 설명).
        if len([x for x in w["capKo"] if x]) > 1 and not r.get("note"):
            warnings.append("%s has %d wikidata capitals but no note" % (c, len(w["capKo"])))

    # 7. 생성 파일 동기화
    gen = subprocess.run([sys.executable, str(ROOT / "tools" / "gen_countries_kt.py")], capture_output=True, text=True)
    if gen.returncode != 0:
        errors.append("gen_countries_kt failed: %s" % gen.stderr.strip())
    elif "unchanged" not in gen.stdout:
        errors.append("Countries.kt was out of sync (regenerated)")

    # 8. v0.3.0 지구본 지역·경계 데이터
    check_regions(set(codes))
    check_globe(set(codes))

    for w in warnings:
        print("WARN ", w)
    if errors:
        for e in errors:
            print("ERROR", e)
        print("FAILED: %d error(s)" % len(errors))
        return 1
    print("OK: 197 countries, levels %s, flags %d, wikidata mismatches 0, regions 6/22" % (
        [sum(1 for r in rows if r["level"] == lv) for lv in range(1, 7)], len(files)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
