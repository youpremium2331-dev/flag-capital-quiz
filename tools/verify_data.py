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
"""
import json
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATA = ROOT / "data" / "countries.json"
REF = ROOT / "data" / "wikidata_reference.json"
FLAGS = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"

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

    for w in warnings:
        print("WARN ", w)
    if errors:
        for e in errors:
            print("ERROR", e)
        print("FAILED: %d error(s)" % len(errors))
        return 1
    print("OK: 197 countries, levels %s, flags %d, wikidata mismatches 0" % (
        [sum(1 for r in rows if r["level"] == lv) for lv in range(1, 7)], len(files)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
