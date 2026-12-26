#!/usr/bin/env python3
"""v0.3.0 3D 지구본용 국가 경계 데이터 만들기.

내려받는 원본
  Natural Earth 1:50m Admin 0 – Countries (GeoJSON)
  - 저장소: https://github.com/nvkelso/natural-earth-vector (태그 v5.1.2 로 고정)
  - 파일:   geojson/ne_50m_admin_0_countries.geojson
  - 라이선스: Public Domain (Natural Earth, https://www.naturalearthdata.com/about/terms-of-use/)
    Natural Earth 데이터는 저작권이 없어(CC0 / Public Domain) 자유롭게 쓰고 고쳐 배포할 수 있다.

하는 일
  1. 원본이 없으면 위 URL 에서 내려받아 data/source/ 에 둔다(git 에는 넣지 않는다).
  2. data/countries.json 의 197개국 ISO alpha-2 코드에 맞는 나라를 고른다.
     - Natural Earth 의 ISO_A2_EH 값을 쓴다(프랑스·노르웨이 등 ISO_A2 가 -99 인 나라도 들어 있음).
     - 코드가 같은 조각(AU: Australia · Ashmore and Cartier Is. · Indian Ocean Ter.)은
       면적이 가장 큰 조각을 그 나라으로 쓴다.
     - ISO 코드가 없는 Somaliland → 소말리아(so), N. Cyprus → 키프로스(cy),
       Siachen Glacier → 인도(in) 로 합쳐 지도에 구멍이 없게 한다(스크립트 안에 적어 둔 판단).
  3. 각 나라의 폴리곤을 Douglas–Peucker 로 단순화하고 0.01°(정수 100배)로 양자화해
     app/src/main/assets/globe/countries.json 으로 쓴다.
     - 파일 형식(앱은 org.json 으로 읽는다):
       {"meta": {...},
        "countries": [{"c":"kr","l":[lon,lat],"a":area,"t":0,"p":[[lon100,lat100,...], ...]}, ...],
        "other": [[lon100,lat100,...], ...]}
       c=ISO alpha-2, l=라벨 기준점(경도,위도), a=가장 큰 조각의 근사 면적(deg²), t=1 이면 초소형(점 마커),
       p=바깥 고리 목록(닫는 점 없음, 경도·위도 100배 정수), other=197개국에 없는 육지(그린란드·남극 등)의 고리.
     - 197개국에 없는 육지(그린란드·서사하라·푸에르토리코·남극 등)는 중립 색 '기타 육지'로 그린다.
  4. 변환 결과 통계를 출력한다.

사용법
  python3 tools/build_globe_data.py            # data/source 에 없으면 내려받아 변환
  python3 tools/build_globe_data.py --offline  # 이미 받아 둔 원본만 사용
"""
import argparse
import json
import math
import pathlib
import sys
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
COUNTRIES = ROOT / "data" / "countries.json"
SOURCE_DIR = ROOT / "data" / "source"
SOURCE_FILE = SOURCE_DIR / "ne_50m_admin_0_countries.geojson"
OUT = ROOT / "app" / "src" / "main" / "assets" / "globe" / "countries.json"

NE_TAG = "v5.1.2"
NE_URL = (
    "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/%s/geojson/"
    "ne_50m_admin_0_countries.geojson" % NE_TAG
)

# ISO 코드가 없는 Natural Earth 조각을 어느 나라으로 합칠지(지도에 구멍이 생기지 않도록).
MERGE_UNCODED = {
    "Somaliland": "so",
    "N. Cyprus": "cy",
    "Siachen Glacier": "in",
}

# 단순화 허용 오차(도). 큰 나라는 넉넉히, 작은 섬·소국은 더 촘촘히 남긴다.
TOL_LARGE = 0.12
TOL_SMALL = 0.05
TOL_ANTARCTICA = 0.25
TOL_OTHER = 0.12
AREA_LARGE = 4.0          # deg²
MIN_RING_COUNTRY = 0.0008  # deg² — 이보다 작은 섬 고리는 버림(초소형 나라의 점 마커로 표시)
MIN_RING_OTHER = 0.03      # deg² — 기타 육지의 작은 섬은 버림
TINY_AREA = 0.45           # deg² — 이보다 작은 나라는 점 마커를 함께 그려 찾기 쉽게 한다


def ring_area(ring):
    s = 0.0
    for i in range(len(ring) - 1):
        x1, y1 = ring[i][0], ring[i][1]
        x2, y2 = ring[i + 1][0], ring[i + 1][1]
        s += x1 * y2 - x2 * y1
    return abs(s) / 2.0


def ring_perim(ring):
    p = 0.0
    for i in range(len(ring) - 1):
        p += math.hypot(ring[i + 1][0] - ring[i][0], ring[i + 1][1] - ring[i][1])
    return p


def dp_open(points, tol):
    """Douglas–Peucker (열린 점 목록)."""
    if len(points) < 3:
        return points
    keep = [False] * len(points)
    keep[0] = keep[-1] = True
    stack = [(0, len(points) - 1)]
    while stack:
        a, b = stack.pop()
        if b <= a + 1:
            continue
        ax, ay = points[a]
        bx, by = points[b]
        dx, dy = bx - ax, by - ay
        den = dx * dx + dy * dy
        max_d = -1.0
        idx = -1
        for i in range(a + 1, b):
            px, py = points[i]
            if den == 0:
                d = math.hypot(px - ax, py - ay)
            else:
                t = ((px - ax) * dx + (py - ay) * dy) / den
                t = max(0.0, min(1.0, t))
                d = math.hypot(px - (ax + t * dx), py - (ay + t * dy))
            if d > max_d:
                max_d = d
                idx = i
        if max_d > tol and idx > 0:
            keep[idx] = True
            stack.append((a, idx))
            stack.append((idx, b))
    return [p for p, k in zip(points, keep) if k]


def simplify_ring(ring, tol):
    """닫힌 고리 단순화. 시작점은 가장 먼 두 점으로 잡아 시작/끝이 겹치지 않게 한다."""
    if len(ring) > 1 and ring[0] == ring[-1]:
        ring = ring[:-1]
    if len(ring) < 4:
        return ring + [ring[0]]
    # 시작점에서 가장 먼 점을 찾아 두 조각으로 나눠 단순화한다.
    x0, y0 = ring[0]
    far = max(range(1, len(ring)), key=lambda i: (ring[i][0] - x0) ** 2 + (ring[i][1] - y0) ** 2)
    a = dp_open(ring[: far + 1], tol)
    b = dp_open(ring[far:] + [ring[0]], tol)
    out = a[:-1] + b
    return out


def quantize_ring(ring):
    """0.01° 정수 [lon100, lat100, ...] 로 바꾸고 겹치는 점을 정리한다. 점이 3개 미만이면 None."""
    pts = []
    for lon, lat in ring[:-1] if ring[0] == ring[-1] else ring:
        q = (int(round(lon * 100)), int(round(lat * 100)))
        if not pts or pts[-1] != q:
            pts.append(q)
    if len(pts) > 1 and pts[0] == pts[-1]:
        pts.pop()
    # 고리가 아닌(면적 0) 조각은 버린다.
    if len(pts) < 3:
        return None
    s = 0
    for i in range(len(pts)):
        x1, y1 = pts[i]
        x2, y2 = pts[(i + 1) % len(pts)]
        s += x1 * y2 - x2 * y1
    if s == 0:
        return None
    flat = []
    for x, y in pts:
        flat.append(x)
        flat.append(y)
    return flat


def geometry_polys(geom):
    if geom["type"] == "Polygon":
        return [geom["coordinates"]]
    if geom["type"] == "MultiPolygon":
        return geom["coordinates"]
    return []


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--offline", action="store_true", help="이미 받아 둔 원본만 사용")
    args = ap.parse_args()

    if not SOURCE_FILE.exists():
        if args.offline:
            print("ERROR: source missing: %s" % SOURCE_FILE)
            return 1
        SOURCE_DIR.mkdir(parents=True, exist_ok=True)
        print("downloading", NE_URL)
        req = urllib.request.Request(NE_URL, headers={"User-Agent": "flag-capital-quiz-globe-builder"})
        with urllib.request.urlopen(req, timeout=120) as r, open(SOURCE_FILE, "wb") as f:
            f.write(r.read())

    src = json.loads(SOURCE_FILE.read_text(encoding="utf-8"))
    rows = json.loads(COUNTRIES.read_text(encoding="utf-8"))
    codes = [r["code"] for r in rows]
    code_set = set(codes)

    # 코드별로 후보 feature 모으기(면적이 가장 큰 조각을 그 나라으로).
    candidates = {c: [] for c in codes}
    uncoded = []
    other_features = []
    for f in src["features"]:
        p = f["properties"]
        iso = (p.get("ISO_A2_EH") or "").strip().lower()
        admin = p.get("ADMIN") or p.get("NAME") or ""
        polys = geometry_polys(f["geometry"])
        if not polys:
            continue
        area = sum(ring_area(poly[0]) for poly in polys)
        if iso in code_set:
            candidates[iso].append((area, f, admin))
        elif admin in MERGE_UNCODED:
            uncoded.append((MERGE_UNCODED[admin], f, admin))
        else:
            other_features.append((f, polys))
    for c, f, admin in uncoded:
        polys = geometry_polys(f["geometry"])
        area = sum(ring_area(poly[0]) for poly in polys)
        candidates[c].append((area, f, admin))

    out_countries = []
    total_pts = 0
    point_only = []
    mapped = 0
    tiny_codes = []

    for c in codes:
        cands = candidates[c]
        if not cands:
            print("ERROR: no Natural Earth feature for %s" % c)
            return 1
        cands.sort(key=lambda t: t[0], reverse=True)
        main_area, feat, admin = cands[0]
        p = feat["properties"]
        label_x = p.get("LABEL_X")
        label_y = p.get("LABEL_Y")
        polys = geometry_polys(feat["geometry"])

        # 모든 조각의 바깥 고리(내부 구멍은 무시 — 구멍 안에는 다른 나라(레소토·바티칸 등)가 그려진다).
        rings_out = []
        for poly in polys:
            ring = poly[0]
            if ring_area(ring) < MIN_RING_COUNTRY:
                continue
            tol = TOL_LARGE if ring_area(ring) >= AREA_LARGE else TOL_SMALL
            simp = simplify_ring(ring, tol)
            flat = quantize_ring(simp)
            if flat is not None:
                rings_out.append(flat)

        if not rings_out and label_x is None:
            # 라벨 점도 없으면 폴리곤 중심을 쓴다.
            best = max(polys, key=lambda poly: ring_area(poly[0]))[0]
            label_x = sum(pt[0] for pt in best[:-1]) / max(1, len(best) - 1)
            label_y = sum(pt[1] for pt in best[:-1]) / max(1, len(best) - 1)

        if not rings_out:
            point_only.append(c)

        tiny = 1 if main_area < TINY_AREA else 0
        if tiny:
            tiny_codes.append(c)

        pts = sum(len(r) // 2 for r in rings_out)
        total_pts += pts
        mapped += 1
        out_countries.append({
            "c": c,
            "l": [round(float(label_x), 2), round(float(label_y), 2)],
            "a": round(main_area, 3),
            "t": tiny,
            "p": rings_out,
        })

    # 197개국에 없는 육지(그린란드·남극·서사하라 등)는 중립 '기타 육지' 레이어로.
    other_out = []
    other_pts = 0
    for f, polys in other_features:
        admin = f["properties"].get("ADMIN") or f["properties"].get("NAME") or ""
        is_antarctica = (f["properties"].get("ISO_A2_EH") or "").lower() == "aq"
        for poly in polys:
            ring = poly[0]
            a = ring_area(ring)
            if a < MIN_RING_OTHER:
                continue
            tol = TOL_ANTARCTICA if is_antarctica else (TOL_LARGE if a >= AREA_LARGE else TOL_SMALL)
            flat = quantize_ring(simplify_ring(ring, tol))
            if flat is not None:
                other_out.append(flat)
                other_pts += len(flat) // 2

    data = {
        "meta": {
            "version": 1,
            "source": "Natural Earth 1:50m Admin 0 - Countries",
            "sourceUrl": NE_URL,
            "sourceTag": NE_TAG,
            "license": "Public Domain (Natural Earth)",
            "simplified": "Douglas-Peucker %.2f/%.2f deg, quantized 0.01 deg" % (TOL_LARGE, TOL_SMALL),
            "countries": len(out_countries),
            "note": "Somaliland->so, N. Cyprus->cy, Siachen Glacier->in; other land = neutral",
        },
        "countries": out_countries,
        "other": other_out,
    }

    OUT.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    OUT.write_text(text, encoding="utf-8")

    print("OK  countries mapped: %d / %d" % (mapped, len(codes)))
    print("    with polygon: %d, point-only: %d %s" % (len(codes) - len(point_only), len(point_only), point_only))
    print("    tiny marker countries: %d" % len(tiny_codes))
    print("    country points: %d, other land rings: %d (%d pts)" % (total_pts, len(other_out), other_pts))
    print("    wrote %s (%.1f KB)" % (OUT, OUT.stat().st_size / 1024.0))
    return 0


if __name__ == "__main__":
    sys.exit(main())
