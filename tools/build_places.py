#!/usr/bin/env python3
"""Build app assets from ok_geo.csv (AreaCity-JsSpider-StatsGov, MIT). Coordinates are GCJ-02.

Usage: build_places.py ok_geo.csv app/src/main/assets
"""
import csv, sys, os

csv.field_size_limit(10**9)


def simplify(pts, eps):
    """Iterative Douglas-Peucker."""
    keep = {0, len(pts) - 1}
    stack = [(0, len(pts) - 1)]
    while stack:
        a, b = stack.pop()
        (x1, y1), (x2, y2) = pts[a], pts[b]
        dx, dy = x2 - x1, y2 - y1
        length = (dx * dx + dy * dy) ** 0.5
        best, idx = 0.0, None
        for i in range(a + 1, b):
            x, y = pts[i]
            if length == 0:
                d = ((x - x1) ** 2 + (y - y1) ** 2) ** 0.5
            else:
                d = abs(dy * x - dx * y + x2 * y1 - y2 * x1) / length
            if d > best:
                best, idx = d, i
        if idx is not None and best > eps:
            keep.add(idx)
            stack += [(a, idx), (idx, b)]
    return [pts[i] for i in sorted(keep)]


def main(src, out):
    with open(src, encoding="utf-8-sig") as f:
        rows = list(csv.DictReader(f))
    places, seen, rings = [], set(), []
    for r in rows:
        name, path, geo = r["name"], r["ext_path"], r["geo"]
        if geo != "EMPTY":
            lon, lat = geo.split()
            # ext_path is space separated; drop consecutive duplicates.
            parts = []
            for p in path.split():
                if not parts or parts[-1] != p:
                    parts.append(p)
            label = " ".join(parts)
            if label not in seen:
                seen.add(label)
                places.append(f"{label}\t{float(lon):.5f}\t{float(lat):.5f}")
        # Province outlines, used to decide whether GCJ-02 applies.
        if r["deep"] == "0" and r["polygon"] != "EMPTY":
            region = "X" if name.startswith(("香港", "澳门", "台湾")) else "M"
            if name.startswith("国外"):
                continue
            eps = 0.001 if name.startswith(("香港", "澳门", "广东")) else 0.02
            for block in r["polygon"].split(";"):
                for ring in block.split("~"):
                    pts = [tuple(map(float, p.split())) for p in ring.split(",")]
                    s = simplify(pts, eps)
                    if len(s) >= 4:
                        rings.append(region + "\t" + ",".join(f"{x:.4f} {y:.4f}" for x, y in s))
    os.makedirs(out, exist_ok=True)
    with open(os.path.join(out, "places.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(places) + "\n")
    with open(os.path.join(out, "regions.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(rings) + "\n")
    print(len(places), "places,", len(rings), "rings")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
