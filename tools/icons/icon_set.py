"""The 34 Qıblio feature icons (§17, docs/IKON_ENVANTERI.md) as 3D scenes for sdf3d.py.

Every scene is original geometry in the shared style: chunky, rounded forms, warm earth materials (polished wood,
copper, brass, terracotta, burnt orange, cream, soft gold), soft studio light from the top left, a slight 3/4 view.
No text, letters, frames, people, faces or hands. Objects stand on the ground plane y = 0.

Usage:  python3 tools/icons/icon_set.py <name|all> [out_dir] [size] [supersampling]
"""
import math
import os
import sys
import time

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from sdf3d import (Camera, Part, Scene, arch2, box2, c2, capped_torus, capsule, cone, crescent2, cyl, ellipsoid,  # noqa: E402
                   extrude, length3, local, mx0, octagram2, poly2, polar, rbox, render, revolve_poly, rot, rx, ry, rz,
                   seg2, smax, smin, sphere, torus)

FACE = ry(14)          # objects modelled facing +z turn a little towards the camera (slight 3/4 view)


def P(fn, mat, k=0.0, bound=None):
    return Part(fn, mat, k, bound)


def at(c, R=None):
    """Decorator-free helper: returns a function mapping world points into a local frame."""
    return lambda p: local(p, c, R)


def half(d, y, y0=0.0):
    """Keep only the part above y0 (cuts domes and mounds flat)."""
    return np.maximum(d, -(y - y0))


def xy_polar(x, y, n, phase=0.0):
    """Polar repetition in the xy plane (copy 0 points along angle `phase`)."""
    a = np.arctan2(y, x) - phase
    s = 2 * math.pi / n
    a = np.mod(a + s / 2, s) - s / 2
    r = np.sqrt(x * x + y * y)
    return r * np.cos(a), r * np.sin(a)


def star_part(c, R, r, thick, mat, rounding=0.03):
    def f(p):
        x, y, z = local(p, c, R)
        return extrude(octagram2(x, y, r), z, thick, rounding)
    return P(f, mat)


# ----------------------------------------------------------------------------------------------- 1 home
def home():
    R = ry(-16)
    c = (0, 0, 0)

    def body(p):
        x, y, z = local(p, c, R)
        d = rbox((x, y - 0.42, z), (0.62, 0.42, 0.46), 0.07)
        door = extrude(arch2(x, y - 0.0, 0.19, 0.64), z - 0.46, 0.06)
        wins = np.minimum(extrude(arch2(x - 0.40, y - 0.30, 0.075, 0.24), z - 0.46, 0.04),
                          extrude(arch2(x + 0.40, y - 0.30, 0.075, 0.24), z - 0.46, 0.04))
        return smax(d, -np.minimum(door, wins), 0.012)

    def door(p):
        x, y, z = local(p, c, R)
        return extrude(arch2(x, y, 0.175, 0.62), z - 0.415, 0.02, 0.01)

    def windows(p):
        x, y, z = local(p, c, R)
        return np.minimum(extrude(arch2(x - 0.40, y - 0.31, 0.06, 0.22), z - 0.43, 0.015),
                          extrude(arch2(x + 0.40, y - 0.31, 0.06, 0.22), z - 0.43, 0.015))

    def cornice(p):
        x, y, z = local(p, c, R)
        return rbox((x, y - 0.87, z), (0.68, 0.05, 0.52), 0.035)

    def drum(p):
        x, y, z = local(p, c, R)
        return cyl((x, y - 0.95, z), 0.40, 0.05, 0.02)

    def dome(p):
        x, y, z = local(p, c, R)
        return half(sphere((x, y - 0.98, z), 0.40), y, 0.98)

    def finial(p):
        x, y, z = local(p, c, R)
        return np.minimum(capsule((x, y, z), (0, 1.36, 0), (0, 1.50, 0), 0.022), sphere((x, y - 1.47, z), 0.04))

    def moon(p):
        x, y, z = local(p, (0, 1.60, 0), R)
        return extrude(crescent2(x, y, 0.085, 0.045, 0.072), z, 0.02, 0.01)

    return Scene([P(body, "cream"), P(door, "wood"), P(windows, "wood"), P(cornice, "terracotta"), P(drum, "terracotta"),
                  P(dome, "copper"), P(finial, "gold"), P(moon, "gold")], center=(0, 0.85, 0), radius=1.3)


# ----------------------------------------------------------------------------------------------- 2 Qur'an on a rahle
def quran():
    R = rot(ry(18), rx(-14))
    c = (0, 1.27, 0.0)
    H, Wd, T = 0.62, 0.50, 0.15

    def boards(p):
        x, y, z = local(p, c, R)
        front = rbox((x, y, z - (T - 0.025)), (Wd, H, 0.028), 0.022)
        back = rbox((x, y, z + (T - 0.025)), (Wd, H, 0.028), 0.022)
        spine = rbox((x + Wd - 0.02, y, z), (0.05, H, T), 0.045)
        return np.minimum(np.minimum(front, back), spine)

    def pages(p):
        x, y, z = local(p, c, R)
        return rbox((x - 0.03, y, z), (Wd - 0.06, H - 0.035, T - 0.035), 0.01)

    def gold(p):
        x, y, z = local(p, c, R)
        zf = z - T - 0.005
        semse = extrude(np.maximum(c2(x / 0.62, y, 0.30) * 0.62, -c2(x / 0.62, y, 0.22) * 0.62), zf, 0.02, 0.008)
        center = extrude(octagram2(x, y, 0.12), zf, 0.022, 0.008)
        corners = 1e9
        inside = box2(x, y, Wd - 0.02, H - 0.02)
        for sx in (-1, 1):
            for sy in (-1, 1):
                q = np.maximum(c2(x - sx * Wd, y - sy * H, 0.19), inside)
                corners = np.minimum(corners, extrude(q, zf, 0.018, 0.006))
        bands = 1e9
        for by in (-0.40, 0.0, 0.40):
            bands = np.minimum(bands, rbox((x + Wd + 0.025, y - by, z), (0.03, 0.035, T + 0.005), 0.012))
        return np.minimum(np.minimum(semse, center), np.minimum(corners, bands))

    def rahle(p):
        x, y, z = local(p, (0, 0, 0), ry(18))
        a = rbox(local((x, y, z), (0, 0.27, 0), rz(34)), (0.07, 0.36, 0.26), 0.03)
        b = rbox(local((x, y, z), (0, 0.27, 0), rz(-34)), (0.07, 0.36, 0.26), 0.03)
        return np.maximum(np.minimum(a, b), -(y - 0.0))

    def peg(p):
        x, y, z = local(p, (0, 0, 0), ry(18))
        return cyl(local((x, y, z), (0, 0.27, 0), rx(90)), 0.045, 0.30, 0.015)

    return Scene([P(boards, "leather"), P(pages, "paper"), P(gold, "gold"), P(rahle, "wood"), P(peg, "gold")],
                 center=(0, 1.0, 0), radius=1.5)


# ----------------------------------------------------------------------------------------------- 3 qibla compass
def qibla():
    R = rot(ry(10), rx(62))
    c = (0, 0.92, 0)
    ang = math.radians(28)
    ca, sa = math.cos(ang), math.sin(ang)

    def body(p):
        x, y, z = local(p, c, R)
        d = cyl((x, y, z), 0.86, 0.12, 0.06)
        recess = cyl((x, y - 0.12, z), 0.70, 0.05, 0.01)
        return smax(d, -recess, 0.015)

    def dial(p):
        x, y, z = local(p, c, R)
        return cyl((x, y - 0.075, z), 0.71, 0.02, 0.01)

    def needle(sign):
        def f(p):
            x, y, z = local(p, c, R)
            u, v = x * ca + z * sa, -x * sa + z * ca
            pts = [(0, -0.50 * sign), (0.085, 0.0), (-0.085, 0.0)]
            return extrude(poly2(u, v, pts), y - 0.115, 0.022, 0.012)
        return f

    def cap(p):
        x, y, z = local(p, c, R)
        return sphere((x, y - 0.13, z), 0.065)

    def ticks(p):
        x, y, z = local(p, c, R)
        u, v = polar(x, z, 8)
        return sphere((u - 0.63, y - 0.10, v), 0.03)

    kx, kz = 0.60 * sa, -0.60 * ca            # the needle's north tip points at the Kaaba

    def kaaba(p):
        x, y, z = local(p, c, R)
        return rbox((x - kx, y - 0.17, z - kz), (0.075, 0.075, 0.075), 0.012)

    def band(p):
        x, y, z = local(p, c, R)
        return rbox((x - kx, y - 0.20, z - kz), (0.082, 0.014, 0.082), 0.006)

    def bow(p):
        x, y, z = local(p, c, R)
        return np.minimum(torus(local((x, y, z), (0, 0, -1.0), rz(90)), 0.12, 0.03), cyl(local((x, y, z), (0, 0, -0.89), rx(90)), 0.05, 0.06, 0.02))

    return Scene([P(body, "brass"), P(dial, "cream"), P(needle(1), "burnt"), P(needle(-1), "ivory"), P(cap, "gold"),
                  P(ticks, "gold"), P(kaaba, "ink"), P(band, "gold"), P(bow, "brass")],
                 center=(0, 0.95, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 4 duas: crescent in a ring of beads
def duas():
    R = rot(FACE, rx(-8))
    c = (0, 1.47, 0)

    def moon(p):
        x, y, z = local(p, c, R)
        u, v = x * math.cos(0.45) + y * math.sin(0.45), -x * math.sin(0.45) + y * math.cos(0.45)
        return extrude(crescent2(u, v, 0.56, 0.30, 0.47), z, 0.12, 0.06)

    def beads(p):
        x, y, z = local(p, c, R)
        u, v = xy_polar(x, y, 26, math.pi / 2)
        gap = np.abs(np.arctan2(y, x) + math.pi / 2) < 0.16          # leave room for the imame at the bottom
        d = sphere((u - 0.86, v, z), 0.085)
        return np.where(gap, 1.0, d)

    def cord(p):
        x, y, z = local(p, c, R)
        return torus(local((x, y, z), (0, 0, 0), rx(90)), 0.86, 0.016)

    def imame(p):
        x, y, z = local(p, c, R)
        return np.minimum(ellipsoid((x, y + 0.92, z), (0.06, 0.12, 0.06)), sphere((x, y + 1.06, z), 0.05))

    def tassel(p):
        x, y, z = local(p, c, R)
        return cone((x, y + 1.28, z), 0.12, 0.03, 0.18, 0.02)

    return Scene([P(moon, "gold"), P(beads, "wood", bound=((0, 1.47, 0), 1.05)), P(cord, "cream"), P(imame, "gold"),
                  P(tassel, "terracotta")], center=(0, 0.95, 0), radius=1.6)


# ----------------------------------------------------------------------------------------------- 5 education: open book, star, pen
def education():
    R = ry(-12)

    def cover(p):
        x, y, z = local(p, (0, 0, 0), R)
        l = rbox(local((x, y, z), (-0.45, 0.16, 0), rz(9)), (0.47, 0.03, 0.62), 0.025)
        r = rbox(local((x, y, z), (0.45, 0.16, 0), rz(-9)), (0.47, 0.03, 0.62), 0.025)
        return np.minimum(l, r)

    def pages(p):
        x, y, z = local(p, (0, 0, 0), R)
        bulge = 0.05 * np.cos(np.clip(np.abs(x) / 0.9, 0, 1) * math.pi / 2)
        l = rbox(local((x, y - bulge, z), (-0.44, 0.27, 0), rz(9)), (0.42, 0.09, 0.57), 0.05)
        r = rbox(local((x, y - bulge, z), (0.44, 0.27, 0), rz(-9)), (0.42, 0.09, 0.57), 0.05)
        return np.minimum(l, r)

    def ribbon(p):
        x, y, z = local(p, (0, 0, 0), R)
        return rbox((x - 0.02, y - 0.14, z - 0.62), (0.035, 0.16, 0.01), 0.008)

    def star(p):
        x, y, z = local(p, (0, 1.02, 0.02), rot(FACE, rx(-6), rz(12)))
        return extrude(octagram2(x, y, 0.36), z, 0.075, 0.035)

    def pen(p):
        return capsule(p, (0.80, 0.42, 0.30), (0.14, 0.47, -0.42), 0.045)

    def nib(p):
        return capsule(p, (0.88, 0.41, 0.39), (0.80, 0.42, 0.30), 0.036)

    sc = Scene([P(cover, "terracotta"), P(pages, "paper"), P(ribbon, "burnt"), P(star, "gold"), P(pen, "cane"),
                P(nib, "ink")], center=(0, 0.6, 0), radius=1.45)
    sc.pitch = 30
    return sc


# ----------------------------------------------------------------------------------------------- 6 profile medallion
def medal_frame(c, R):
    return lambda p: local(p, c, rot(R, rx(90)))


def profile():
    c = (0, 0.83, 0)
    R = rot(FACE, rx(-6))

    def disc(p):
        x, y, z = local(p, c, rot(R, rx(90)))
        d = cyl((x, y, z), 0.80, 0.11, 0.06)
        groove = torus((x, y - 0.11, z), 0.64, 0.025)
        return smax(d, -groove, 0.01)

    def star(p):
        x, y, z = local(p, c, R)
        return extrude(octagram2(x, y, 0.44), z - 0.11, 0.05, 0.03)

    def dot(p):
        x, y, z = local(p, c, R)
        return sphere((x, y, z - 0.15), 0.09)

    def bail(p):
        x, y, z = local(p, c, R)
        return torus(local((x, y, z), (0, 0.90, 0), rx(90)), 0.10, 0.032)

    return Scene([P(disc, "gold"), P(star, "cream"), P(dot, "copper"), P(bail, "gold")], center=(0, 0.9, 0), radius=1.2)


# ----------------------------------------------------------------------------------------------- 7 tesbih (33 beads)
def tesbih():
    R = rot(FACE, rx(-10))
    c = (0, 1.46, 0)
    centres = []
    n = 33
    for i in range(n):
        t = -math.pi / 2 + 0.24 + (2 * math.pi - 0.48) * i / (n - 1)
        centres.append((0.60 * math.cos(t), 0.70 * math.sin(t) + 0.04 * math.cos(2 * t)))

    def beads(p):
        x, y, z = local(p, c, R)
        d = None
        for k, (bx, by) in enumerate(centres):
            if k in (11, 22):
                continue
            dd = sphere((x - bx, y - by, z), 0.082)
            d = dd if d is None else np.minimum(d, dd)
        return d

    def markers(p):
        x, y, z = local(p, c, R)
        d = None
        for k in (11, 22):
            bx, by = centres[k]
            dd = cyl(local((x, y, z), (bx, by, 0), rz(math.degrees(math.atan2(by, bx)))), 0.07, 0.06, 0.03)
            d = dd if d is None else np.minimum(d, dd)
        return d

    def imame(p):
        x, y, z = local(p, c, R)
        return np.minimum(capsule((x, y, z), (0, -0.70, 0), (0, -0.92, 0), 0.07), sphere((x, y + 1.0, z), 0.055))

    def tassel(p):
        x, y, z = local(p, c, R)
        return cone((x, y + 1.24, z), 0.15, 0.04, 0.20, 0.03)

    return Scene([P(beads, "amber", bound=((0, 1.46, 0), 0.85)), P(markers, "wood"), P(imame, "gold"), P(tassel, "terracotta")],
                 center=(0, 1.0, 0), radius=1.6)


# ----------------------------------------------------------------------------------------------- 8 prayer times: pocket watch
def watch():
    c = (0, 0.92, 0)
    R = rot(FACE, rx(-8))
    RR = rot(R, rx(90))           # cylinder axis -> facing the viewer; local -z is 12 o'clock

    def case(p):
        x, y, z = local(p, c, RR)
        return cyl((x, y, z), 0.80, 0.13, 0.08)

    def bezel(p):
        x, y, z = local(p, c, RR)
        return torus((x, y - 0.12, z), 0.72, 0.045)

    def dial(p):
        x, y, z = local(p, c, RR)
        return cyl((x, y - 0.11, z), 0.69, 0.025, 0.01)

    def marks(p):
        x, y, z = local(p, c, RR)
        u, v = polar(x, z, 12)
        return sphere((u - 0.57, y - 0.14, v), 0.035)

    def hands(p):
        x, y, z = local(p, c, RR)
        hour = capsule((x, y, z), (0, 0.15, 0), (-0.22, 0.15, -0.24), 0.03)
        minute = capsule((x, y, z), (0, 0.16, 0), (0.30, 0.16, -0.36), 0.022)
        return np.minimum(hour, minute)

    def cap(p):
        x, y, z = local(p, c, RR)
        return cyl((x, y - 0.15, z), 0.05, 0.03, 0.02)

    def moon(p):
        x, y, z = local(p, c, R)
        return extrude(crescent2(x, y + 0.36, 0.13, 0.065, 0.11), z - 0.13, 0.02, 0.01)

    def crown(p):
        x, y, z = local(p, c, R)
        stem = cyl((x, y - 0.88, z), 0.06, 0.07, 0.02)
        knob = cyl((x, y - 0.98, z), 0.10, 0.05, 0.03)
        ring = torus(local((x, y, z), (0, 1.15, 0), rx(90)), 0.14, 0.035)
        return np.minimum(np.minimum(stem, knob), ring)

    return Scene([P(case, "gold"), P(bezel, "gold"), P(dial, "cream"), P(marks, "copper"), P(hands, "ink"), P(cap, "gold"),
                  P(moon, "gold"), P(crown, "gold")], center=(0, 1.1, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 9 esma: ring of 99 beads
def esma():
    c = (0, 0.88, 0)
    R = rot(FACE, rx(-6))

    def ring(radius, br):
        def f(p):
            x, y, z = local(p, c, R)
            u, v = xy_polar(x, y, 33, math.pi / 2)
            return sphere((u - radius, v, z), br)
        return f

    def star(p):
        x, y, z = local(p, c, R)
        return extrude(octagram2(x, y, 0.36), z, 0.08, 0.04)

    def inner(p):
        x, y, z = local(p, c, R)
        return ellipsoid((x, y, z - 0.07), (0.13, 0.13, 0.06))

    # 99 = three rings of 33 golden beads
    return Scene([P(ring(0.82, 0.062), "gold", bound=((0, 0.88, 0), 0.92)), P(ring(0.66, 0.052), "gold_satin", bound=((0, 0.88, 0), 0.74)),
                  P(ring(0.52, 0.042), "gold", bound=((0, 0.88, 0), 0.58)), P(star, "gold"), P(inner, "cream")],
                 center=(0, 0.88, 0), radius=1.1)


# ----------------------------------------------------------------------------------------------- 10 hijri calendar
def calendar():
    c = (0, 0.70, 0)
    R = rot(FACE, rx(-10))

    def page(p):
        x, y, z = local(p, c, R)
        return rbox((x, y, z), (0.62, 0.66, 0.12), 0.07)

    def head(p):
        x, y, z = local(p, c, R)
        return rbox((x, y - 0.60, z), (0.65, 0.13, 0.16), 0.06)

    def rings(p):
        x, y, z = local(p, c, R)
        d = None
        for rxp in (-0.32, 0.32):
            dd = torus(local((x, y, z), (rxp, 0.76, 0.0), rz(90)), 0.10, 0.028)
            d = dd if d is None else np.minimum(d, dd)
        return d

    def grid(p):
        x, y, z = local(p, c, R)
        d = 1e9
        for i in range(4):
            for j in range(3):
                if (i, j) == (2, 1):
                    continue
                gx, gy = -0.39 + i * 0.26, 0.20 - j * 0.24
                d = np.minimum(d, rbox((x - gx, y - gy, z - 0.12), (0.085, 0.075, 0.02), 0.02))
        return d

    def today(p):
        x, y, z = local(p, c, R)
        return rbox((x - 0.13, y + 0.04, z - 0.12), (0.085, 0.075, 0.03), 0.02)

    def moon(p):
        x, y, z = local(p, (0.54, 1.38, 0.10), FACE)
        u, v = x * math.cos(0.5) + y * math.sin(0.5), -x * math.sin(0.5) + y * math.cos(0.5)
        return extrude(crescent2(u, v, 0.26, 0.13, 0.22), z, 0.06, 0.035)

    return Scene([P(page, "paper"), P(head, "terracotta"), P(rings, "gold"), P(grid, "copper"), P(today, "gold"), P(moon, "gold")],
                 center=(0, 0.85, 0), radius=1.3)


# ----------------------------------------------------------------------------------------------- 11 ramadan: lantern and crescent
def lantern_parts(c, scale=1.0, mat_frame="brass"):
    s = scale

    def L(p):
        x, y, z = p[0] - c[0], p[1] - c[1], p[2] - c[2]
        return x / s, y / s, z / s

    def frame(p):
        x, y, z = L(p)
        base = cyl((x, y - 0.06, z), 0.30, 0.06, 0.03)
        foot = cone((x, y - 0.16, z), 0.28, 0.22, 0.05, 0.02)
        ring_b = torus((x, y - 0.24, z), 0.25, 0.03)
        ring_t = torus((x, y - 0.74, z), 0.25, 0.03)
        u, v = polar(x, z, 6)
        ribs = capsule((u - 0.25, y, v), (0, 0.24, 0), (0, 0.74, 0), 0.028)
        roof = cone((x, y - 0.90, z), 0.34, 0.08, 0.15, 0.03)
        knob = sphere((x, y - 1.10, z), 0.08)
        loop = torus(local((x, y, z), (0, 1.24, 0), rx(90)), 0.09, 0.025)
        d = np.minimum(np.minimum(base, foot), np.minimum(ring_b, ring_t))
        d = np.minimum(d, np.minimum(ribs, roof))
        return np.minimum(d, np.minimum(knob, loop)) * s

    def glass(p):
        x, y, z = L(p)
        return cyl((x, y - 0.49, z), 0.235, 0.25, 0.04) * s

    return [P(frame, mat_frame), P(glass, "glow")]


def ramadan():
    def moon(p):
        x, y, z = local(p, (0.42, 1.18, -0.35), FACE)
        u, v = x * math.cos(0.6) + y * math.sin(0.6), -x * math.sin(0.6) + y * math.cos(0.6)
        return extrude(crescent2(u, v, 0.55, 0.28, 0.46), z, 0.10, 0.05)

    return Scene(lantern_parts((-0.28, 0.0, 0.18), 1.05) + [P(moon, "gold")], center=(0, 0.85, 0), radius=1.5)


# ----------------------------------------------------------------------------------------------- 12 worship tracking: rug and check
def tracking():
    c = (-0.10, 0.92, -0.15)
    R = rot(FACE, rx(-8))

    def rug(p):
        x, y, z = local(p, c, R)
        return rbox((x, y, z), (0.55, 0.82, 0.035), 0.03)

    def border(p):
        x, y, z = local(p, c, R)
        frame = np.abs(box2(x, y, 0.46, 0.73, 0.04)) - 0.025
        mihrab = np.abs(arch2(x, y + 0.40, 0.30, 0.95)) - 0.02
        return extrude(np.minimum(frame, mihrab), z - 0.04, 0.012, 0.006)

    def fringe(p):
        x, y, z = local(p, c, R)
        xx = np.mod(x + 0.55, 0.11) - 0.055
        d = capsule((xx, y, z), (0, -0.84, 0), (0, -0.96, 0), 0.02)
        return np.maximum(d, np.abs(x) - 0.55)

    def check(p):
        x, y, z = local(p, (0.34, 0.50, 0.32), rot(FACE, rx(-6)))
        d = np.minimum(seg2(x, y, (-0.30, 0.05), (-0.08, -0.18), 0.085), seg2(x, y, (-0.08, -0.18), (0.34, 0.32), 0.085))
        return extrude(d, z, 0.08, 0.05)

    return Scene([P(rug, "terracotta"), P(border, "cream"), P(fringe, "cream"), P(check, "gold")], center=(0, 0.9, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 13-18 the six prayer times
def mound():
    return P(lambda p: half(ellipsoid(local(p, (0, 0, 0)), (0.98, 0.40, 0.60)), p[1]), "terracotta")


def sun_disc(c, r, mat, rays=0, ray_len=0.16, ray_from=0.0, ray_to=math.pi):
    def disc(p):
        x, y, z = local(p, c, FACE)
        return extrude(c2(x, y, r), z, 0.10, 0.06)

    parts = [P(disc, mat)]
    if rays:
        def rays_fn(p):
            x, y, z = local(p, c, FACE)
            d = 1e9
            for i in range(rays):
                a = ray_from + (ray_to - ray_from) * i / (rays - 1 if rays > 1 else 1)
                a0, a1 = r + 0.10, r + 0.10 + ray_len
                d = np.minimum(d, capsule((x, y, z), (a0 * math.cos(a), a0 * math.sin(a), 0), (a1 * math.cos(a), a1 * math.sin(a), 0), 0.045))
            return d
        parts.append(P(rays_fn, "gold"))
    return parts


def small_star(c, r, mat="gold"):
    return P(lambda p: extrude(octagram2(*local(p, c, FACE)[:2], r), local(p, c, FACE)[2], r * 0.28, r * 0.2), mat)


def moon_at(c, r, off, r2, angle, thick=0.09, mat="gold"):
    def f(p):
        x, y, z = local(p, c, FACE)
        u, v = x * math.cos(angle) + y * math.sin(angle), -x * math.sin(angle) + y * math.cos(angle)
        return extrude(crescent2(u, v, r, off, r2), z, thick, thick * 0.55)
    return P(f, mat)


def t_imsak():
    glow = P(lambda p: half(extrude(c2(*local(p, (0.05, 0.05, -0.18), FACE)[:2], 0.52), local(p, (0.05, 0.05, -0.18), FACE)[2], 0.05, 0.03), p[1], 0.0), "glow")
    return Scene([mound(), glow, moon_at((-0.18, 0.98, 0.0), 0.40, 0.20, 0.33, 0.55), small_star((0.42, 1.30, 0.0), 0.15)],
                 center=(0, 0.75, 0), radius=1.5)


def t_gunes():
    return Scene([mound()] + sun_disc((0.0, 0.30, -0.12), 0.50, "sun", rays=7, ray_len=0.17, ray_from=0.15, ray_to=math.pi - 0.15),
                 center=(0, 0.6, 0), radius=1.5)


def t_ogle():
    return Scene([mound()] + sun_disc((0.0, 1.02, -0.05), 0.34, "sun_noon", rays=8, ray_len=0.15, ray_from=0.0, ray_to=2 * math.pi * 7 / 8),
                 center=(0, 0.85, 0), radius=1.5)


def t_ikindi():
    cloud = P(lambda p: min_spheres(p, [((-0.30, 0.70, 0.18), 0.22), ((-0.05, 0.78, 0.18), 0.27), ((0.22, 0.68, 0.18), 0.20),
                                        ((-0.10, 0.62, 0.20), 0.20)], 0.08), "cloud")
    return Scene([mound()] + sun_disc((0.30, 0.96, -0.10), 0.32, "sun", rays=5, ray_len=0.13, ray_from=-0.6, ray_to=1.5) + [cloud],
                 center=(0, 0.8, 0), radius=1.5)


def basis_y(v):
    """Rotation whose local +y axis points along v."""
    v = np.asarray(v, np.float32)
    yv = v / np.linalg.norm(v)
    helper = np.array([0, 0, 1], np.float32) if abs(yv[2]) < 0.9 else np.array([1, 0, 0], np.float32)
    xv = np.cross(yv, helper)
    xv /= np.linalg.norm(xv)
    zv = np.cross(xv, yv)
    return np.stack([xv, yv, zv], axis=1).astype(np.float32)


def min_spheres(p, items, k):
    d = None
    for c, r in items:
        dd = sphere(local(p, c), r)
        d = dd if d is None else smin(d, dd, k)
    return d


def t_aksam():
    return Scene([mound()] + sun_disc((0.0, 0.14, -0.12), 0.46, "sun_set") + [small_star((-0.45, 1.05, 0.0), 0.14), small_star((0.40, 1.25, -0.05), 0.09)],
                 center=(0, 0.65, 0), radius=1.5)


def t_yatsi():
    return Scene([mound(), moon_at((-0.10, 0.92, 0.0), 0.46, 0.24, 0.38, 0.45), small_star((0.46, 1.32, 0.0), 0.14),
                  small_star((0.62, 0.88, -0.05), 0.09), small_star((-0.55, 1.42, -0.05), 0.08)], center=(0, 0.8, 0), radius=1.5)


# ----------------------------------------------------------------------------------------------- 19 mosques: map pin
def mosques():
    R = FACE

    def pin(p):
        x, y, z = local(p, (0, 0, 0), R)
        head = sphere((x, y - 1.02, z), 0.56)
        tip = cone((x, y - 0.52, z), 0.03, 0.40, 0.48, 0.02)
        return smin(head, tip, 0.18)

    def plate(p):
        x, y, z = local(p, (0, 1.02, 0.50), R)
        return extrude(c2(x, y, 0.38), z, 0.04, 0.03)

    def mosque(p):
        x, y, z = local(p, (0, 1.02, 0.56), R)
        dome = half(sphere((x, y + 0.02, z), 0.15), y, -0.02)
        base = rbox((x, y + 0.12, z), (0.20, 0.10, 0.03), 0.02)
        m1 = np.minimum(capsule((x, y, z), (-0.26, -0.20, 0), (-0.26, 0.12, 0), 0.028), cone((x + 0.26, y - 0.20, z), 0.04, 0.0, 0.08, 0.005))
        m2 = np.minimum(capsule((x, y, z), (0.26, -0.20, 0), (0.26, 0.12, 0), 0.028), cone((x - 0.26, y - 0.20, z), 0.04, 0.0, 0.08, 0.005))
        fin = sphere((x, y - 0.17, z), 0.025)
        return np.minimum(np.minimum(dome, base), np.minimum(np.minimum(m1, m2), fin))

    return Scene([P(pin, "burnt"), P(plate, "cream"), P(mosque, "gold")], center=(0, 0.85, 0), radius=1.3)


# ----------------------------------------------------------------------------------------------- 20 special days: oil lamp
def special_days():
    R = ry(-24)

    def lamp(p):
        x, y, z = local(p, (0, 0, 0), R)
        body = ellipsoid((x, y - 0.34, z), (0.56, 0.26, 0.42))
        spout = capsule((x, y, z), (0.35, 0.36, 0), (0.86, 0.46, 0), 0.075)
        foot = cyl((x, y - 0.07, z), 0.22, 0.07, 0.03)
        return smin(smin(body, spout, 0.10), foot, 0.06)

    def rim(p):
        x, y, z = local(p, (0, 0, 0), R)
        return torus((x + 0.05, y - 0.58, z), 0.13, 0.035)

    def handle(p):
        x, y, z = local(p, (0, 0, 0), R)
        return capped_torus(local((x, y, z), (-0.62, 0.40, 0), rot(rx(90), rz(180))), 0.17, 0.035, 120)

    def flame(p):
        x, y, z = local(p, (0, 0, 0), R)
        return smin(ellipsoid((x - 0.90, y - 0.68, z), (0.085, 0.19, 0.085)), sphere((x - 0.90, y - 0.59, z), 0.08), 0.04)

    def core(p):
        x, y, z = local(p, (0, 0, 0), R)
        return ellipsoid((x - 0.90, y - 0.62, z - 0.045), (0.045, 0.10, 0.05))

    return Scene([P(lamp, "brass"), P(rim, "gold"), P(handle, "brass"), P(flame, "flame"), P(core, "core"),
                  small_star((-0.30, 1.12, 0.05), 0.16), small_star((0.30, 1.38, -0.10), 0.10)], center=(0, 0.7, 0), radius=1.5)


# ----------------------------------------------------------------------------------------------- 21 favourites: star badge
def favourites():
    c = (0, 0.84, 0)
    R = rot(FACE, rx(-8))

    def star(p):
        x, y, z = local(p, c, R)
        d = extrude(octagram2(x, y, 0.82), z, 0.13, 0.08)
        return smin(d, ellipsoid((x, y, z), (0.62, 0.62, 0.20)), 0.05)

    def disc(p):
        x, y, z = local(p, c, R)
        return extrude(c2(x, y, 0.34), z - 0.15, 0.05, 0.035)

    def gem(p):
        x, y, z = local(p, c, R)
        return extrude(octagram2(x, y, 0.20), z - 0.21, 0.03, 0.02)

    return Scene([P(star, "gold"), P(disc, "terracotta"), P(gem, "gold")], center=(0, 0.84, 0), radius=1.2)


# ----------------------------------------------------------------------------------------------- 22 make-up prayers: hourglass and arrow
def qada():
    R = rot(ry(-10), rz(-14))
    c = (0.05, 0.0, 0)

    def wood(p):
        x, y, z = local(p, c, R)
        top = cyl((x, y - 1.15, z), 0.44, 0.065, 0.03)
        bot = cyl((x, y - 0.065, z), 0.44, 0.065, 0.03)
        u, v = polar(x, z, 3)
        post = cyl((u - 0.35, y - 0.61, v), 0.035, 0.50, 0.015)
        return np.minimum(np.minimum(top, bot), post)

    def upper(p):
        x, y, z = local(p, c, R)
        q = np.sqrt(x * x + z * z)
        return np.maximum(revolve_poly(q, y, [(0, 0.60), (0.06, 0.60), (0.22, 0.70), (0.30, 0.88), (0.27, 1.06), (0, 1.08)], 0.02), -(y - 0.60))

    def lower(p):
        x, y, z = local(p, c, R)
        q = np.sqrt(x * x + z * z)
        return np.maximum(revolve_poly(q, y, [(0, 0.13), (0.27, 0.15), (0.30, 0.32), (0.22, 0.50), (0.06, 0.60), (0, 0.60)], 0.02), y - 0.60)

    def arrow(p):
        x, y, z = local(p, (0.0, 0.62, 0.0), rot(FACE, rx(90)))
        x, y, z = local((x, y, z), (0, 0, 0), ry(-40))
        arc = capped_torus((x, y, z), 0.86, 0.05, 125)
        phi = math.radians(-125)
        end = (0.86 * math.cos(phi), 0.0, 0.86 * math.sin(phi))
        tang = (math.sin(phi), 0.0, -math.cos(phi))          # direction of travel past the end of the arc
        cpos = (end[0] + tang[0] * 0.07, 0.0, end[2] + tang[2] * 0.07)
        head = cone(local((x, y, z), cpos, basis_y(tang)), 0.14, 0.0, 0.12, 0.01)
        return np.minimum(arc, head)

    return Scene([P(wood, "wood"), P(upper, "glass"), P(lower, "sand"), P(arrow, "copper")], center=(0, 0.62, 0), radius=1.5)


# ----------------------------------------------------------------------------------------------- 23 khatm: 30 volumes in a ring
def khatm():
    def tray(p):
        return cyl((p[0], p[1] - 0.05, p[2]), 0.98, 0.05, 0.03)

    def books(phase, mat):
        def f(p):
            x, y, z = p
            a = math.radians(phase)
            xr, zr = x * math.cos(a) + z * math.sin(a), -x * math.sin(a) + z * math.cos(a)
            u, v = polar(xr, zr, 15)
            return rbox((u - 0.68, y - 0.40, v), (0.17, 0.30, 0.055), 0.025)
        return P(f, mat, bound=((0, 0.4, 0), 0.95))

    def band(p):
        return torus((p[0], p[1] - 0.52, p[2]), 0.85, 0.022)

    def star(p):
        x, y, z = local(p, (0, 0.55, 0), rot(FACE, rx(-6)))
        return extrude(octagram2(x, y, 0.26), z, 0.06, 0.03)

    sc = Scene([P(tray, "wood"), books(0, "terracotta"), books(12, "leather"), P(band, "gold"), P(star, "gold")],
               center=(0, 0.45, 0), radius=1.3)
    sc.pitch = 28
    return sc


# ----------------------------------------------------------------------------------------------- 24 goals: flag on a hill
def goals():
    def hill(p):
        x, y, z = p
        return half(smin(ellipsoid((x, y, z), (0.90, 0.44, 0.62)), ellipsoid((x + 0.35, y, z - 0.1), (0.55, 0.30, 0.5)), 0.2), y)

    def pole(p):
        return capsule(p, (0.0, 0.30, 0.0), (0.0, 1.45, 0.0), 0.04)

    def knob(p):
        return sphere(local(p, (0, 1.50, 0)), 0.07)

    def flag(p):
        x, y, z = local(p, (0.0, 1.20, 0.0), ry(-18))
        zz = z - 0.07 * np.sin((x - 0.0) * 6.0) * np.clip(x / 0.2, 0, 1)
        d = rbox((x - 0.38, y, zz), (0.38, 0.22, 0.025), 0.02)
        return d * 0.75

    return Scene([P(hill, "clay"), P(pole, "wood"), P(knob, "gold"), P(flag, "gold")], center=(0, 0.75, 0), radius=1.5)


# ----------------------------------------------------------------------------------------------- 25 statistics: tile columns
def statistics():
    R = ry(-14)

    def base(p):
        x, y, z = local(p, (0, 0, 0), R)
        return rbox((x, y - 0.05, z), (0.86, 0.05, 0.42), 0.04)

    def column(xc, h, mat):
        def f(p):
            x, y, z = local(p, (0, 0, 0), R)
            return rbox((x - xc, y - 0.10 - h, z), (0.19, h, 0.19), 0.06)
        return P(f, mat)

    def caps(p):
        x, y, z = local(p, (0, 0, 0), R)
        d = 1e9
        for xc, h in ((-0.52, 0.28), (0.0, 0.50), (0.52, 0.76)):
            d = np.minimum(d, rbox((x - xc, y - 0.10 - 2 * h - 0.02, z), (0.21, 0.035, 0.21), 0.03))
            d = np.minimum(d, rbox((x - xc, y - 0.10 - h, z), (0.20, 0.025, 0.20), 0.02))
        return d

    return Scene([P(base, "cream"), column(-0.52, 0.28, "terracotta"), column(0.0, 0.50, "copper"), column(0.52, 0.76, "burnt"),
                  P(caps, "gold")], center=(0, 0.8, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 26 quiz: medallion with three options
def quiz():
    c = (0, 0.83, 0)
    R = rot(FACE, rx(-6))

    def disc(p):
        x, y, z = local(p, c, rot(R, rx(90)))
        return cyl((x, y, z), 0.80, 0.10, 0.06)

    def pills(sel):
        def f(p):
            x, y, z = local(p, c, R)
            d = 1e9
            for i, yy in enumerate((0.30, 0.0, -0.30)):
                if (i == 1) != sel:
                    continue
                d = np.minimum(d, capsule((x, y - yy, z - 0.12), (-0.18, 0, 0), (0.40, 0, 0), 0.075))
            return d
        return f

    def dots(p):
        x, y, z = local(p, c, R)
        d = 1e9
        for yy in (0.30, 0.0, -0.30):
            d = np.minimum(d, sphere((x + 0.42, y - yy, z - 0.12), 0.065))
        return d

    return Scene([P(disc, "gold"), P(pills(False), "cream"), P(pills(True), "terracotta"), P(dots, "copper")],
                 center=(0, 0.83, 0), radius=1.1)


# ----------------------------------------------------------------------------------------------- 27 zakat: pouch and coin
def zakat():
    def pouch(p):
        x, y, z = local(p, (-0.18, 0, -0.05))
        body = ellipsoid((x, y - 0.48, z), (0.52, 0.48, 0.50))
        neck = cyl((x, y - 0.98, z), 0.15, 0.08, 0.04)
        top = ellipsoid((x, y - 1.10, z), (0.28, 0.10, 0.28))
        return smin(smin(body, neck, 0.10), top, 0.06)

    def string(p):
        x, y, z = local(p, (-0.18, 0, -0.05))
        return torus((x, y - 0.97, z), 0.17, 0.03)

    def coin(p):
        x, y, z = local(p, (0.42, 0.40, 0.40), rot(FACE, rx(-4)))
        d = extrude(c2(x, y, 0.38), z, 0.06, 0.03)
        rim = np.abs(c2(x, y, 0.30)) - 0.022
        d = smax(d, -extrude(rim, z - 0.07, 0.02), 0.005)
        # a 1/40 slice (2.5 %) pressed into the face
        a0, h = 0.70, math.pi / 40
        u, v = x * math.cos(a0) + y * math.sin(a0), -x * math.sin(a0) + y * math.cos(a0)
        wedge = np.maximum(np.maximum(v * math.cos(h) - u * math.sin(h), -v * math.cos(h) - u * math.sin(h)), c2(x, y, 0.27))
        return smax(d, -extrude(wedge, z - 0.07, 0.035), 0.004)

    return Scene([P(pouch, "leather"), P(string, "cream"), P(coin, "gold")], center=(0, 0.6, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 28 announcements: scroll with seal
def announcements():
    R = rot(FACE, rx(-10))
    c = (0, 0, 0)

    def roll(p):
        x, y, z = local(p, c, R)
        return cyl(local((x, y, z), (0, 1.20, 0), rz(90)), 0.15, 0.62, 0.05)

    def knobs(p):
        x, y, z = local(p, c, R)
        return np.minimum(sphere((x - 0.70, y - 1.20, z), 0.11), sphere((x + 0.70, y - 1.20, z), 0.11))

    def sheet(p):
        x, y, z = local(p, c, R)
        zz = z - 0.03 * np.sin(y * 4.0)
        d = rbox((x, y - 0.66, zz - 0.06), (0.55, 0.55, 0.018), 0.012)
        curl = cyl(local((x, y, z), (0, 0.11, 0.10), rz(90)), 0.07, 0.55, 0.02)
        return smin(d * 0.8, curl, 0.04)

    def border(p):
        x, y, z = local(p, c, R)
        zz = z - 0.03 * np.sin(y * 4.0)
        fr = np.abs(box2(x, y - 0.68, 0.45, 0.43, 0.03)) - 0.014
        return extrude(fr, zz - 0.085, 0.008, 0.004) * 0.8

    def seal(p):
        x, y, z = local(p, (0.12, 0.42, 0.14), R)
        d = extrude(c2(x, y, 0.17) + 0.01 * np.sin(np.arctan2(y, x) * 9), z, 0.035, 0.02)
        return smax(d, -extrude(octagram2(x, y, 0.09), z - 0.04, 0.012), 0.005)

    def ribbons(p):
        x, y, z = local(p, (0.12, 0.42, 0.10), R)
        a = rbox(local((x, y, z), (-0.07, -0.20, 0), rz(-14)), (0.05, 0.17, 0.012), 0.01)
        b = rbox(local((x, y, z), (0.07, -0.20, 0), rz(14)), (0.05, 0.17, 0.012), 0.01)
        return np.minimum(a, b)

    return Scene([P(roll, "ivory"), P(knobs, "wood"), P(sheet, "paper"), P(border, "gold"), P(ribbons, "terracotta"), P(seal, "rose")],
                 center=(0, 0.75, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 29 premium: star medal with ribbon
def premium():
    R = rot(FACE, rx(-6))

    def ribbon(p):
        x, y, z = local(p, (0, 0, -0.05), R)
        d = 1e9
        for s in (-1, 1):
            q = local((x, y, z), (s * 0.20, 0.40, 0), rz(s * 16))
            tail = poly2(q[0], q[1], [(-0.14, 0.38), (0.14, 0.38), (0.14, -0.38), (0.0, -0.26), (-0.14, -0.38)])
            d = np.minimum(d, extrude(tail, q[2], 0.025, 0.015))
        return d

    def medal(p):
        x, y, z = local(p, (0, 1.00, 0.05), R)
        return extrude(octagram2(x, y, 0.60), z, 0.10, 0.05)

    def disc(p):
        x, y, z = local(p, (0, 1.00, 0.05), R)
        return extrude(c2(x, y, 0.25), z - 0.11, 0.04, 0.03)

    def gem(p):
        x, y, z = local(p, (0, 1.00, 0.05), R)
        return extrude(octagram2(x, y, 0.14), z - 0.16, 0.03, 0.02)

    return Scene([P(ribbon, "terracotta"), P(medal, "gold"), P(disc, "cream"), P(gem, "gold")], center=(0, 0.75, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 30 mevlid: ney on a book
def mevlid():
    R = ry(26)

    def cover(p):
        x, y, z = local(p, (0, 0, 0), R)
        top = rbox((x, y - 0.33, z), (0.62, 0.03, 0.80), 0.025)
        bot = rbox((x, y - 0.03, z), (0.62, 0.03, 0.80), 0.025)
        spine = rbox((x + 0.60, y - 0.18, z), (0.06, 0.18, 0.80), 0.055)
        return np.minimum(np.minimum(top, bot), spine)

    def pages(p):
        x, y, z = local(p, (0, 0, 0), R)
        return rbox((x + 0.02, y - 0.18, z), (0.58, 0.13, 0.76), 0.012)

    def semse(p):
        x, y, z = local(p, (0, 0, 0), R)
        e = np.maximum(c2(x, z / 1.5, 0.25), -c2(x, z / 1.5, 0.17))
        return np.minimum(extrude(e, y - 0.365, 0.016, 0.006), extrude(octagram2(x, z, 0.12), y - 0.365, 0.018, 0.006))

    a, b = (-0.78, 0.47, 0.52), (0.70, 0.52, -0.42)

    def ney(p):
        return capsule(p, a, b, 0.065)

    def caps(p):
        e1 = capsule(p, a, (a[0] + 0.10, a[1] + 0.003, a[2] - 0.064), 0.078)
        e2 = capsule(p, b, (b[0] - 0.10, b[1] - 0.003, b[2] + 0.064), 0.078)
        return np.minimum(e1, e2)

    def holes(p):
        d = 1e9
        for i in range(5):
            t = 0.34 + i * 0.08
            cx, cy, cz = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t + 0.062, a[2] + (b[2] - a[2]) * t
            d = np.minimum(d, sphere(local(p, (cx, cy, cz)), 0.024))
        return d

    sc = Scene([P(cover, "leather"), P(pages, "paper"), P(semse, "gold"), P(ney, "cane"), P(caps, "brass"), P(holes, "ink")],
               center=(0, 0.35, 0), radius=1.5)
    sc.pitch = 34
    return sc


# ----------------------------------------------------------------------------------------------- 31 adhan voices: minaret and rings
def adhan():
    def minaret(p):
        x, y, z = p[0] + 0.30, p[1], p[2]
        q = np.sqrt(x * x + z * z)
        return revolve_poly(q, y, [(0, 0), (0.30, 0), (0.30, 0.22), (0.19, 0.34), (0.165, 1.02), (0.15, 1.42), (0, 1.42)], 0.025)

    def balcony(p):
        x, y, z = p[0] + 0.30, p[1], p[2]
        q = np.sqrt(x * x + z * z)
        return revolve_poly(q, y, [(0, 0.96), (0.17, 0.96), (0.29, 1.08), (0.29, 1.14), (0, 1.14)], 0.018)

    def cap(p):
        x, y, z = p[0] + 0.30, p[1], p[2]
        return cone((x, y - 1.66, z), 0.18, 0.0, 0.24, 0.018)

    def fin(p):
        x, y, z = p[0] + 0.30, p[1], p[2]
        return np.minimum(sphere((x, y - 1.93, z), 0.04), capsule((x, y, z), (0, 1.88, 0), (0, 2.02, 0), 0.015))

    def rings(p):
        x, y, z = local(p, (-0.30, 1.10, 0.0), rot(FACE, rx(90)))
        d = 1e9
        for r in (0.42, 0.62, 0.82):
            d = np.minimum(d, capped_torus((x, y, z), r, 0.04, 34))
        return d

    return Scene([P(minaret, "cream"), P(balcony, "gold"), P(cap, "copper"), P(fin, "gold"), P(rings, "burnt")],
                 center=(0, 1.0, 0), radius=1.6)


# ----------------------------------------------------------------------------------------------- 32 language: globe
def language():
    tilt = rz(-23)
    c = (0, 0.98, 0)

    def globe(p):
        return sphere(local(p, c), 0.56)

    def lines(p):
        x, y, z = local(p, c, tilt)
        eq = torus((x, y, z), 0.565, 0.016)
        lat = np.minimum(torus((x, y - 0.28, z), 0.49, 0.013), torus((x, y + 0.28, z), 0.49, 0.013))
        m1 = torus(local((x, y, z), (0, 0, 0), rx(90)), 0.565, 0.014)
        m2 = torus(local((x, y, z), (0, 0, 0), rot(ry(60), rx(90))), 0.565, 0.014)
        m3 = torus(local((x, y, z), (0, 0, 0), rot(ry(-60), rx(90))), 0.565, 0.014)
        return np.minimum(np.minimum(eq, lat), np.minimum(m1, np.minimum(m2, m3)))

    def stand(p):
        x, y, z = local(p, c, tilt)
        return torus(local((x, y, z), (0, 0, 0), rx(90)), 0.68, 0.035)

    def base(p):
        x, y, z = p
        foot = cyl((x, y - 0.06, z), 0.40, 0.06, 0.03)
        stem = cyl((x, y - 0.21, z), 0.06, 0.11, 0.02)
        return np.minimum(foot, stem)

    def moon(p):
        x, y, z = local(p, (0.30, 1.66, 0.12), FACE)
        u, v = x * math.cos(0.5) + y * math.sin(0.5), -x * math.sin(0.5) + y * math.cos(0.5)
        return extrude(crescent2(u, v, 0.16, 0.08, 0.135), z, 0.04, 0.025)

    return Scene([P(globe, "cream"), P(lines, "gold"), P(stand, "wood"), P(base, "wood"), P(moon, "gold")], center=(0, 0.9, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- 33 notifications: bell
def notifications():
    R = rz(10)

    def bell(p):
        x, y, z = local(p, (0, 0, 0), R)
        q = np.sqrt(x * x + z * z)
        return revolve_poly(q, y, [(0, 0.24), (0.55, 0.24), (0.52, 0.32), (0.40, 0.44), (0.32, 0.72), (0.27, 0.98), (0.18, 1.12), (0, 1.16)], 0.03)

    def lip(p):
        x, y, z = local(p, (0, 0, 0), R)
        return torus((x, y - 0.27, z), 0.53, 0.045)

    def clapper(p):
        x, y, z = local(p, (0, 0, 0), R)
        return sphere((x, y - 0.13, z - 0.05), 0.10)

    def top(p):
        x, y, z = local(p, (0, 0, 0), R)
        return torus(local((x, y, z), (0, 1.24, 0), rx(90)), 0.09, 0.03)

    def moon(p):
        x, y, z = local(p, (0, 0, 0), R)
        u, v, w = local((x, y, z), (0, 1.48, 0), FACE)
        return extrude(crescent2(u, v, 0.13, 0.065, 0.11), w, 0.03, 0.02)

    return Scene([P(bell, "brass"), P(lip, "gold"), P(clapper, "wood"), P(top, "gold"), P(moon, "gold")],
                 center=(0, 0.75, 0), radius=1.3)


# ----------------------------------------------------------------------------------------------- 34 Islamic history: arcade
def history():
    R = ry(-14)

    def block(p):
        x, y, z = local(p, (0, 0, 0), R)
        d = rbox((x, y - 0.50, z), (0.96, 0.40, 0.26), 0.04)
        holes = 1e9
        for xc in (-0.62, 0.0, 0.62):
            holes = np.minimum(holes, extrude(arch2(x - xc, y - 0.14, 0.19, 0.62), z, 0.40))
        return smax(d, -holes, 0.015)

    def voussoirs(p):
        x, y, z = local(p, (0, 0, 0), R)
        d = 1e9
        for xc in (-0.62, 0.0, 0.62):
            ring = np.maximum(np.abs(arch2(x - xc, y - 0.14, 0.235, 0.70)) - 0.035, -(y - 0.50))
            d = np.minimum(d, extrude(ring, z - 0.26, 0.02, 0.01))
        return d

    def plinth(p):
        x, y, z = local(p, (0, 0, 0), R)
        return rbox((x, y - 0.06, z), (1.02, 0.06, 0.32), 0.03)

    def cornice(p):
        x, y, z = local(p, (0, 0, 0), R)
        return rbox((x, y - 0.93, z), (1.02, 0.05, 0.31), 0.03)

    def domes(p):
        x, y, z = local(p, (0, 0, 0), R)
        d = 1e9
        for xc in (-0.62, 0.0, 0.62):
            d = np.minimum(d, half(sphere((x - xc, y - 0.98, z), 0.20), y, 0.98))
        return d

    def finials(p):
        x, y, z = local(p, (0, 0, 0), R)
        d = 1e9
        for xc in (-0.62, 0.0, 0.62):
            d = np.minimum(d, np.minimum(capsule((x - xc, y, z), (0, 1.16, 0), (0, 1.26, 0), 0.016), sphere((x - xc, y - 1.24, z), 0.03)))
        return d

    return Scene([P(block, "cream"), P(voussoirs, "terracotta"), P(plinth, "cream"), P(cornice, "terracotta"), P(domes, "copper"),
                  P(finials, "gold")], center=(0, 0.6, 0), radius=1.4)


# ----------------------------------------------------------------------------------------------- registry
ICONS = [
    ("ic3d_home", "Ana sayfa", home),
    ("ic3d_quran", "Kur'an-ı Kerim", quran),
    ("ic3d_qibla", "Kıble", qibla),
    ("ic3d_duas", "Dualar", duas),
    ("ic3d_education", "Eğitim", education),
    ("ic3d_profile", "Profil", profile),
    ("ic3d_tesbih", "Tesbih", tesbih),
    ("ic3d_prayer_times", "Namaz vakitleri", watch),
    ("ic3d_esma", "Esmâ-ül Hüsnâ", esma),
    ("ic3d_hijri", "Hicrî takvim", calendar),
    ("ic3d_ramadan", "Ramazan", ramadan),
    ("ic3d_tracker", "İbadet takibi", tracking),
    ("ic3d_time_imsak", "İmsak", t_imsak),
    ("ic3d_time_gunes", "Güneş", t_gunes),
    ("ic3d_time_ogle", "Öğle", t_ogle),
    ("ic3d_time_ikindi", "İkindi", t_ikindi),
    ("ic3d_time_aksam", "Akşam", t_aksam),
    ("ic3d_time_yatsi", "Yatsı", t_yatsi),
    ("ic3d_mosques", "Yakındaki camiler", mosques),
    ("ic3d_special_days", "Mübarek gün ve geceler", special_days),
    ("ic3d_favorites", "Favoriler", favourites),
    ("ic3d_qada", "Kaza takibi", qada),
    ("ic3d_khatm", "Hatim", khatm),
    ("ic3d_goals", "Hedefler", goals),
    ("ic3d_stats", "İbadet istatistikleri", statistics),
    ("ic3d_quiz", "Bilgi yarışması", quiz),
    ("ic3d_zakat", "Zekât", zakat),
    ("ic3d_announcements", "Duyurular", announcements),
    ("ic3d_premium", "Premium", premium),
    ("ic3d_mevlid", "Mevlid-i Şerif", mevlid),
    ("ic3d_adhan", "Ezan sesleri", adhan),
    ("ic3d_language", "Dil", language),
    ("ic3d_notifications", "Bildirimler", notifications),
    ("ic3d_history", "İslam tarihi", history),
]

EXTRA_MATERIALS = {}


def materials():
    from sdf3d import MATERIALS, M
    mats = dict(MATERIALS)
    mats.update({
        "sun": M("#F29A2E", rough=0.25, cc=0.8, emit="#FF9A30", emit_k=0.45),
        "sun_noon": M("#F5B83A", rough=0.25, cc=0.8, emit="#FFC04A", emit_k=0.50),
        "sun_set": M("#D9502A", rough=0.25, cc=0.8, emit="#FF6A3A", emit_k=0.40),
        "cloud": M("#FBF4E8", rough=0.55, cc=0.25),
    })
    return mats


def render_icon(key, size=1024, ss=2):
    fn = dict((k, f) for k, _, f in ICONS)[key]
    scene = fn()
    cam = Camera(scene.center, pitch=getattr(scene, "pitch", 16.0))
    white, rgba = render(scene, size=size, ss=ss, cam=cam, mats=materials())
    w = Image.fromarray((np.clip(white, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB")
    a = Image.fromarray((np.clip(rgba, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA")
    if ss > 1:
        w = w.resize((size, size), Image.LANCZOS)
        a = a.resize((size, size), Image.LANCZOS)
    return w, a


if __name__ == "__main__":
    which = sys.argv[1] if len(sys.argv) > 1 else "all"
    out = sys.argv[2] if len(sys.argv) > 2 else "."
    size = int(sys.argv[3]) if len(sys.argv) > 3 else 1024
    ss = int(sys.argv[4]) if len(sys.argv) > 4 else 2
    os.makedirs(out, exist_ok=True)
    keys = [k for k, _, _ in ICONS] if which == "all" else which.split(",")
    for i, k in enumerate(keys, 1):
        t = time.time()
        w, a = render_icon(k, size, ss)
        num = [kk for kk, _, _ in ICONS].index(k) + 1
        w.save(os.path.join(out, f"{num:02d}_{k}.png"), optimize=True)
        a.save(os.path.join(out, f"{num:02d}_{k}_transparent.png"), optimize=True)
        print(f"{num:02d} {k}: {time.time() - t:.1f}s", flush=True)
