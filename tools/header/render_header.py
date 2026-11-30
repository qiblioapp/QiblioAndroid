"""Procedural renderer for the home-screen header scene (§16).

One fixed scene — an Ottoman mosque in Istanbul (central dome, cascading semi-domes, exactly four minarets) in the
right half, an old stone arch with a hanging brass lantern in the left foreground, ivy with jasmine from the top-left,
a stone balustrade and dark tree silhouettes below — rendered under seven light presets, one per header period
(İmsak, Sabah, Güneş, Öğle, İkindi, Akşam, Yatsı). Geometry, camera and composition are shared; only light, sky,
atmosphere and colours change, so all seven images line up. Trees and ivy come from the same random sequence in
every preset (see `sample_stars`), clouds and extra stars use their own generator.

This is an original procedural illustration made with numpy/Pillow (no photo, no third-party artwork, no text,
people or birds). It is not a photorealistic 3D render.

Usage:  python3 tools/header/render_header.py <preset|all> [out.png|out_dir] [width]
"""
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter

RATIO = 5 / 3
ORDER = ["imsak", "sabah", "gunes", "ogle", "ikindi", "aksam", "yatsi"]


# ----------------------------------------------------------------------------------------------- helpers
def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)], dtype=np.float32)


def lerp(a, b, t):
    return a + (b - a) * t


def smooth(t):
    t = np.clip(t, 0.0, 1.0)
    return t * t * (3 - 2 * t)


def blur(a, sigma):
    """Float Gaussian blur through an 8-bit image (same precision as the masks)."""
    return np.asarray(Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(sigma)),
                      dtype=np.float32) / 255


class Canvas:
    def __init__(self, w):
        self.W = w
        self.H = int(round(w / RATIO))
        self.img = np.zeros((self.H, self.W, 3), dtype=np.float32)
        yy, xx = np.mgrid[0:self.H, 0:self.W].astype(np.float32)
        self.X = xx / self.W
        self.Y = yy / self.H

    def mask(self, draw_fn, blur=1.2):
        m = Image.new("L", (self.W, self.H), 0)
        draw_fn(ImageDraw.Draw(m), self.W, self.H)
        if blur:
            m = m.filter(ImageFilter.GaussianBlur(blur * self.W / 4000))
        return np.asarray(m, dtype=np.float32) / 255.0

    def paint(self, mask, color, alpha=1.0):
        a = (mask * alpha)[..., None]
        c = color if isinstance(color, np.ndarray) and color.ndim == 3 else np.asarray(color, dtype=np.float32)
        self.img = self.img * (1 - a) + c * a

    def add(self, light, color, strength=1.0):
        self.img = self.img + light[..., None] * np.asarray(color, dtype=np.float32) * strength

    def radial(self, cx, cy, r, aspect=1.0):
        d = np.sqrt(((self.X - cx) * self.W) ** 2 + ((self.Y - cy) * self.H / aspect) ** 2) / (r * self.W)
        return d


def pointed_arch(cx, spring_y, apex_y, half_w, steps=60):
    """Points of an Ottoman pointed (two-centred) arch from left springing to right springing."""
    pts = []
    rise = spring_y - apex_y
    for i in range(steps + 1):
        t = i / steps
        # left half: from (cx-half_w, spring) to (cx, apex) along a circle-like curve
        if t <= 0.5:
            u = t / 0.5
            x = cx - half_w + half_w * (1 - math.cos(u * math.pi / 2)) ** 0.85
            y = spring_y - rise * math.sin(u * math.pi / 2) ** 1.25
        else:
            u = (t - 0.5) / 0.5
            x = cx + (half_w - half_w * (1 - math.cos((1 - u) * math.pi / 2)) ** 0.85)
            y = spring_y - rise * math.sin((1 - u) * math.pi / 2) ** 1.25
        pts.append((x, y))
    return pts


# ----------------------------------------------------------------------------------------------- scene geometry (fixed)
GROUND = 0.690          # mosque terrace line
CX = 0.735              # centre of the main dome
MINARETS = [            # (x, tip_y, balconies)
    (0.545, 0.165, 2), (0.598, 0.105, 3), (0.872, 0.105, 3), (0.925, 0.165, 2),
]


def mosque_masks(cv):
    W, H = cv.W, cv.H
    px = lambda v: v * W
    py = lambda v: v * H

    def body(d, W, H):
        g = py(GROUND)
        # courtyard arcades (low, with small domes) on both sides
        for x0, x1 in ((0.553, 0.615), (0.855, 0.917)):
            d.rectangle([px(x0), py(0.640), px(x1), g], fill=255)
            n = 4
            for i in range(n):
                cx = px(x0) + (i + 0.5) * (px(x1) - px(x0)) / n
                r = (px(x1) - px(x0)) / n * 0.42
                d.pieslice([cx - r, py(0.640) - r * 0.9, cx + r, py(0.640) + r * 0.9], 180, 360, fill=255)
        # prayer hall
        d.rectangle([px(0.615), py(0.560), px(0.855), g], fill=255)
        # side domes on the hall flanks
        for x in (0.640, 0.830):
            r = px(0.026)
            d.rectangle([px(x) - r * 1.05, py(0.545), px(x) + r * 1.05, py(0.565)], fill=255)
            d.pieslice([px(x) - r, py(0.545) - r * 0.95, px(x) + r, py(0.545) + r * 0.95], 180, 360, fill=255)
        # cascading semi-domes: outer (low) and inner (high)
        for sx in (-1, 1):
            r2 = px(0.046)
            cx2 = px(CX + sx * 0.112)
            d.pieslice([cx2 - r2, py(0.560) - r2 * 0.85, cx2 + r2, py(0.560) + r2 * 0.85], 180, 360, fill=255)
            r1 = px(0.064)
            cx1 = px(CX + sx * 0.068)
            d.pieslice([cx1 - r1, py(0.522) - r1 * 0.85, cx1 + r1, py(0.522) + r1 * 0.85], 180, 360, fill=255)
        # drum and weight towers
        d.rectangle([px(CX - 0.078), py(0.470), px(CX + 0.078), py(0.565)], fill=255)
        for sx in (-1, 1):
            tx = px(CX + sx * 0.086)
            tw = px(0.0085)
            d.rectangle([tx - tw, py(0.455), tx + tw, py(0.560)], fill=255)
            d.pieslice([tx - tw * 1.25, py(0.455) - tw * 1.3, tx + tw * 1.25, py(0.455) + tw * 1.3], 180, 360, fill=255)
            d.line([tx, py(0.455) - tw * 1.3, tx, py(0.455) - tw * 2.6], fill=255, width=max(2, int(W / 1300)))
        # main dome
        rx, ry = px(0.080), px(0.071)
        d.pieslice([px(CX) - rx, py(0.470) - ry, px(CX) + rx, py(0.470) + ry], 180, 360, fill=255)
        # alem (finial) on the main dome
        d.line([px(CX), py(0.470) - ry, px(CX), py(0.470) - ry - px(0.020)], fill=255, width=max(3, int(W / 900)))
        d.ellipse([px(CX) - px(0.0032), py(0.470) - ry - px(0.020) - px(0.0032), px(CX) + px(0.0032), py(0.470) - ry - px(0.020) + px(0.0032)], fill=255)

    def minarets(d, W, H):
        g = py(GROUND)
        for x, tip, balconies in MINARETS:
            sw = px(0.0042)                      # half width of the shaft
            cap_h = py(0.085)
            cap_base = py(tip) + cap_h
            # base (kürsü) and shaft, slightly tapering
            d.rectangle([px(x) - sw * 1.6, py(0.600), px(x) + sw * 1.6, g], fill=255)
            d.polygon([(px(x) - sw * 1.25, py(0.600)), (px(x) + sw * 1.25, py(0.600)), (px(x) + sw, cap_base), (px(x) - sw, cap_base)], fill=255)
            # balconies (şerefe) with corbelled undersides
            top_b = cap_base + py(0.030)
            span = (py(0.560) - top_b)
            for i in range(balconies):
                by = top_b + span * (i / max(1, balconies)) * (0.62 if balconies == 3 else 0.55)
                bw = sw * 2.35
                d.rectangle([px(x) - bw, by - py(0.0045), px(x) + bw, by + py(0.0035)], fill=255)
                d.polygon([(px(x) - bw * 0.95, by + py(0.0035)), (px(x) + bw * 0.95, by + py(0.0035)), (px(x) + sw * 1.1, by + py(0.016)), (px(x) - sw * 1.1, by + py(0.016))], fill=255)
            # upper drum and pencil cap (külah)
            d.rectangle([px(x) - sw * 1.15, cap_base - py(0.004), px(x) + sw * 1.15, cap_base + py(0.012)], fill=255)
            d.polygon([(px(x) - sw * 1.3, cap_base), (px(x) + sw * 1.3, cap_base), (px(x), py(tip))], fill=255)
            d.line([px(x), py(tip), px(x), py(tip) - py(0.016)], fill=255, width=max(2, int(W / 1400)))

    return cv.mask(body, 1.0), cv.mask(minarets, 0.8)


def windows_mask(cv):
    W, H = cv.W, cv.H
    px = lambda v: v * W
    py = lambda v: v * H

    def draw(d, W, H):
        def arch_window(cx, top, w, h):
            d.rectangle([cx - w / 2, top + w / 2, cx + w / 2, top + h], fill=255)
            d.pieslice([cx - w / 2, top, cx + w / 2, top + w], 180, 360, fill=255)
        # drum windows
        n = 11
        for i in range(n):
            cx = px(CX - 0.070) + i * px(0.140) / (n - 1)
            arch_window(cx, py(0.488), px(0.0062), py(0.040))
        # hall windows (two rows)
        for row, (top, h) in enumerate(((0.585, 0.030), (0.630, 0.034))):
            n = 14
            for i in range(n):
                cx = px(0.628) + i * px(0.214) / (n - 1)
                arch_window(cx, py(top), px(0.0068), py(h))
        # arcade openings
        for x0, x1 in ((0.553, 0.615), (0.855, 0.917)):
            n = 4
            for i in range(n):
                cx = px(x0) + (i + 0.5) * (px(x1) - px(x0)) / n
                arch_window(cx, py(0.652), px(0.0095), py(0.032))
        # balcony lights on the minarets
        for x, tip, balconies in MINARETS:
            cap_base = py(tip) + py(0.085)
            top_b = cap_base + py(0.030)
            span = (py(0.560) - top_b)
            for i in range(balconies):
                by = top_b + span * (i / max(1, balconies)) * (0.62 if balconies == 3 else 0.55)
                d.rectangle([px(x) - px(0.0085), by - py(0.003), px(x) + px(0.0085), by + py(0.0015)], fill=255)

    return cv.mask(draw, 0.7)


def arch_masks(cv):
    """Left foreground stone arch: wall + piers (solid) and the opening (sky shows through)."""
    W, H = cv.W, cv.H
    px = lambda v: v * W
    py = lambda v: v * H
    left_in, right_in = 0.040, 0.300
    pier = 0.036
    spring, apex = 0.330, 0.085
    band = 0.030

    def opening(d, W, H):
        pts = pointed_arch(px((left_in + right_in) / 2), py(spring), py(apex), px((right_in - left_in) / 2))
        poly = [(px(left_in), py(0.835))] + pts + [(px(right_in), py(0.835))]
        d.polygon(poly, fill=255)

    def outer(d, W, H):
        d.rectangle([-10, -10, px(right_in + pier), py(0.840)], fill=255)

    def band_shape(d, W, H):
        pts_o = pointed_arch(px((left_in + right_in) / 2), py(spring), py(apex - band * RATIO), px((right_in - left_in) / 2 + band))
        poly = [(px(left_in - band), py(spring + 0.02))] + pts_o + [(px(right_in + band), py(spring + 0.02))]
        d.polygon(poly, fill=255)

    o = cv.mask(opening, 1.0)
    wall = np.clip(cv.mask(outer, 1.0) - o, 0, 1)
    voussoir = np.clip(cv.mask(band_shape, 1.0) - o, 0, 1) * wall
    return wall, o, voussoir


def balustrade_mask(cv):
    W, H = cv.W, cv.H
    px = lambda v: v * W
    py = lambda v: v * H

    def draw(d, W, H):
        d.rectangle([-5, py(0.835), W + 5, py(0.862)], fill=255)            # handrail
        d.rectangle([-5, py(0.948), W + 5, py(0.972)], fill=255)            # base rail
        d.rectangle([-5, py(0.972), W + 5, H + 5], fill=255)                # terrace floor
        step = px(0.030)
        x = px(0.012)
        while x < W:
            # vase-shaped baluster
            top, bot = py(0.862), py(0.948)
            mid = (top + bot) / 2
            w0, w1 = px(0.0045), px(0.0085)
            d.polygon([(x - w0, top), (x + w0, top), (x + w1, mid + py(0.012)), (x + w0 * 1.2, bot), (x - w0 * 1.2, bot), (x - w1, mid + py(0.012))], fill=255)
            x += step
        for xp in (0.18, 0.52, 0.86):                                     # posts
            d.rectangle([px(xp) - px(0.013), py(0.830), px(xp) + px(0.013), py(0.972)], fill=255)

    return cv.mask(draw, 1.0)


def trees_mask(cv, rng):
    W, H = cv.W, cv.H

    def draw(d, W, H):
        # cypresses (selvi) and rounded trees between the terrace and the balustrade
        for i in range(40):
            x = -0.01 + i * 0.026 + rng.uniform(-0.008, 0.008)
            far_left = x < 0.36
            top = (0.700 + rng.uniform(0.0, 0.05)) if far_left else (0.612 + rng.uniform(0.0, 0.07) if i % 3 else 0.66 + rng.uniform(0, 0.03))
            w = rng.uniform(0.010, 0.016)
            if i % 3 == 0:  # rounded tree: canopy plus dense lower foliage down to the ground band
                r = w * 2.2
                d.ellipse([(x - r) * W, top * H, (x + r) * W, (top + r * RATIO * 1.5) * H], fill=255)
                d.rectangle([(x - r * 0.85) * W, (top + r * RATIO * 0.7) * H, (x + r * 0.85) * W, 0.815 * H], fill=255)
            else:           # cypress: tall flame shape
                pts = []
                for k in range(21):
                    t = k / 20
                    yy = top + t * (0.86 - top)
                    ww = w * math.sin(min(1.0, t * 1.35) * math.pi / 2) ** 0.8
                    pts.append(((x - ww) * W, yy * H))
                pts += [((x + (p[0] / W - x) * -1) * W, p[1]) for p in reversed(pts)]
                d.polygon(pts, fill=255)
        # dark ground behind the balustrade (balusters stand out against it; bottom third stays low-contrast)
        d.rectangle([0, 0.80 * H, W, H], fill=255)

    return cv.mask(draw, 1.4)


def ivy_layers(cv, rng):
    """Ivy strands hanging from the top-left with small white jasmine flowers."""
    W, H = cv.W, cv.H
    leaves = Image.new("L", (W, H), 0)
    leaves_hi = Image.new("L", (W, H), 0)
    flowers = Image.new("L", (W, H), 0)
    stems = Image.new("L", (W, H), 0)
    dl, dh, df, ds = (ImageDraw.Draw(i) for i in (leaves, leaves_hi, flowers, stems))
    unit = W / 4000

    def leaf(x, y, s, ang, draw):
        pts = []
        for k in range(10):
            a = k / 10 * 2 * math.pi
            # three-lobed ivy leaf in polar form
            r = s * (0.62 + 0.38 * abs(math.cos(1.5 * a))) * (0.85 + 0.15 * math.sin(a))
            pts.append((x + r * math.cos(a + ang), y + r * math.sin(a + ang)))
        draw.polygon(pts, fill=255)

    strands = 13
    for i in range(strands):
        x0 = rng.uniform(-0.01, 0.36) * W
        length = rng.uniform(0.10, 0.30) * H
        sway = rng.uniform(-0.03, 0.03) * W
        pts = []
        for k in range(40):
            t = k / 39
            pts.append((x0 + sway * math.sin(t * math.pi) + rng.uniform(-2, 2) * unit, -5 + t * length))
        ds.line(pts, fill=255, width=max(2, int(4 * unit)))
        for k in range(2, 40, 2):
            px_, py_ = pts[k]
            s = rng.uniform(20, 42) * unit * (1.0 - k / 70)
            side = 1 if (k // 2) % 2 else -1
            lx, ly = px_ + side * s * 0.8, py_ + rng.uniform(-6, 6) * unit
            near = math.hypot(lx / W - 0.17, ly / H - 0.24) < 0.17
            leaf(lx, ly, s, rng.uniform(0, math.pi), dh if near else dl)
            if rng.random() < 0.22:
                fx, fy = px_ - side * s * 0.6, py_ + rng.uniform(-8, 8) * unit
                fr = rng.uniform(7, 11) * unit
                for p in range(5):
                    a = p / 5 * 2 * math.pi + rng.uniform(0, 1)
                    df.ellipse([fx + fr * 0.9 * math.cos(a) - fr * 0.55, fy + fr * 0.9 * math.sin(a) - fr * 0.55,
                                fx + fr * 0.9 * math.cos(a) + fr * 0.55, fy + fr * 0.9 * math.sin(a) + fr * 0.55], fill=255)
    # dense mat along the top edge of the wall
    for i in range(170):
        x = rng.uniform(-0.01, 0.40) * W
        y = rng.uniform(-0.01, 0.055) * H
        s = rng.uniform(22, 40) * unit
        leaf(x, y, s, rng.uniform(0, math.pi), dl)
    f = lambda im: np.asarray(im.filter(ImageFilter.GaussianBlur(0.9 * unit)), dtype=np.float32) / 255.0
    return f(stems), f(leaves), f(leaves_hi), f(flowers)


def lantern_masks(cv):
    """Ornate Ottoman brass lantern hanging from the arch apex: frame, glowing glass and pierced pattern."""
    W, H = cv.W, cv.H
    cx, top = 0.170, 0.170
    px = lambda v: v * W
    py = lambda v: v * H

    def frame(d, W, H):
        # chain
        y = py(0.088)
        while y < py(top):
            d.ellipse([px(cx) - px(0.0018), y, px(cx) + px(0.0018), y + py(0.008)], outline=255, width=max(2, int(W / 1800)))
            y += py(0.0065)
        # onion cap
        d.pieslice([px(cx) - px(0.024), py(top), px(cx) + px(0.024), py(top) + px(0.040)], 180, 360, fill=255)
        d.polygon([(px(cx) - px(0.006), py(top) + px(0.002)), (px(cx) + px(0.006), py(top) + px(0.002)), (px(cx), py(top) - py(0.012))], fill=255)
        # body: hexagonal cage
        bt, bb = py(top) + px(0.020), py(top) + px(0.020) + py(0.090)
        d.polygon([(px(cx) - px(0.026), bt), (px(cx) + px(0.026), bt), (px(cx) + px(0.021), bb), (px(cx) - px(0.021), bb)], fill=255)
        # bottom cone and finial
        d.polygon([(px(cx) - px(0.021), bb), (px(cx) + px(0.021), bb), (px(cx), bb + py(0.030))], fill=255)
        d.ellipse([px(cx) - px(0.0035), bb + py(0.028), px(cx) + px(0.0035), bb + py(0.028) + px(0.007)], fill=255)

    def glass(d, W, H):
        bt, bb = py(top) + px(0.020), py(top) + px(0.020) + py(0.090)
        inset = px(0.0045)
        # three glass panes separated by brass ribs
        for k, (a, b) in enumerate(((-0.022, -0.009), (-0.007, 0.007), (0.009, 0.022))):
            d.polygon([(px(cx + a) + inset * 0.2, bt + inset), (px(cx + b) - inset * 0.2, bt + inset),
                       (px(cx + b * 0.82) - inset * 0.2, bb - inset), (px(cx + a * 0.82) + inset * 0.2, bb - inset)], fill=255)

    def pattern(d, W, H):
        # pierced eight-pointed stars on the cap and panes (brass between the holes stays dark)
        for (sx, sy, r) in ((0.0, 0.010, 0.0042), (-0.0155, 0.052, 0.0035), (0.0, 0.052, 0.0040), (0.0155, 0.052, 0.0035),
                            (-0.0150, 0.075, 0.0030), (0.0, 0.078, 0.0034), (0.0150, 0.075, 0.0030)):
            ccx, ccy = px(cx + sx), py(top) + px(sy)
            pts = []
            for i in range(16):
                a = math.radians(i * 22.5 - 90)
                rr = px(r) if i % 2 == 0 else px(r) * 0.6
                pts.append((ccx + rr * math.cos(a), ccy + rr * math.sin(a)))
            d.polygon(pts, fill=255)

    return cv.mask(frame, 0.8), cv.mask(glass, 0.8), cv.mask(pattern, 0.6), (cx, top + 0.020 * RATIO + 0.045)


# ----------------------------------------------------------------------------------------------- daylight helpers
def shape_normals(cv, minarets):
    """Approximate surface normals for daylight shading (x right, y up, z towards the viewer): hemispherical domes,
    cylindrical minarets (from the width of their own silhouette, row by row) and flat walls. Also returns a mask of
    the lead-covered parts (domes and minaret caps)."""
    W, H = cv.W, cv.H
    X, Y = cv.X, cv.Y
    nx = np.zeros((H, W), np.float32)
    ny = np.zeros((H, W), np.float32)
    nz = np.ones((H, W), np.float32)
    lead = np.zeros((H, W), np.float32)

    def dome(cx, cy, rx, ry):          # radii as fractions of the width
        u = (X - cx) / rx
        v = (cy - Y) * (H / W) / ry
        inside = (u * u + v * v <= 1.0) & (v >= -0.01)
        w = np.sqrt(np.clip(1.0 - u * u - v * v, 0.0, 1.0))
        nx[inside], ny[inside], nz[inside], lead[inside] = u[inside], v[inside], w[inside], 1.0

    def flat(x0, y0, x1, y1):
        inside = (X >= x0) & (X <= x1) & (Y >= y0) & (Y <= y1)
        nx[inside], ny[inside], nz[inside], lead[inside] = 0.0, 0.0, 1.0, 0.0

    for x0, x1 in ((0.553, 0.615), (0.855, 0.917)):
        for i in range(4):
            c = x0 + (i + 0.5) * (x1 - x0) / 4
            r = (x1 - x0) / 4 * 0.42
            dome(c, 0.640, r, r * 0.9)
    for x in (0.640, 0.830):
        dome(x, 0.545, 0.026, 0.026 * 0.95)
    for sx in (-1, 1):
        dome(CX + sx * 0.112, 0.560, 0.046, 0.046 * 0.85)
    for sx in (-1, 1):
        dome(CX + sx * 0.068, 0.522, 0.064, 0.064 * 0.85)
    flat(CX - 0.078, 0.470, CX + 0.078, 0.565)
    for sx in (-1, 1):
        tx = CX + sx * 0.086
        flat(tx - 0.0085, 0.455, tx + 0.0085, 0.560)
    dome(CX, 0.470, 0.080, 0.071)

    # minarets: per row, centre and half width of the silhouette -> cylinder normal
    for x, tip, _ in MINARETS:
        c0, c1 = int((x - 0.014) * W), int((x + 0.014) * W) + 1
        sub = minarets[:, c0:c1] > 0.5
        rows = sub.any(axis=1)
        left = np.argmax(sub, axis=1)
        right = (c1 - c0 - 1) - np.argmax(sub[:, ::-1], axis=1)
        centre = (left + right) / 2.0
        half = np.maximum((right - left) / 2.0 + 0.5, 1.0)
        cols = np.arange(c1 - c0, dtype=np.float32)[None, :]
        u = np.clip((cols - centre[:, None]) / half[:, None], -1, 1)
        m = sub & rows[:, None]
        w = np.sqrt(np.clip(1 - u * u, 0, 1))
        blk = (slice(None), slice(c0, c1))
        nx[blk] = np.where(m, u, nx[blk])
        ny[blk] = np.where(m, 0.0, ny[blk])
        nz[blk] = np.where(m, w, nz[blk])
        cap = (Y[blk] < tip + 0.085) & m
        lead[blk] = np.where(cap, 1.0, np.where(m, 0.0, lead[blk]))
    return nx, ny, nz, lead


def cast_shadows(cv, dl, lead):
    """Soft shadows on the walls: under the cornices (short, high sun) and of the minarets (long, low sun)."""
    X, Y = cv.X, cv.Y
    s = np.zeros_like(X)
    k = dl.get("cornice", 0.0)
    if k:
        for y0, x0, x1, h in ((0.470, CX - 0.078, CX + 0.078, 0.012), (0.560, 0.615, 0.855, 0.010), (0.640, 0.553, 0.615, 0.008),
                              (0.640, 0.855, 0.917, 0.008), (0.565, CX - 0.078, CX + 0.078, 0.008)):
            band = smooth((Y - y0) / (h * 0.2)) * (1 - smooth((Y - y0 - h) / (h * 0.8)))
            s = np.maximum(s, band * ((X >= x0) & (X <= x1)) * k)
    m = dl.get("minaret_shadow")
    if m:
        off, width, strength = m
        for x, tip, _ in MINARETS:
            stripe = np.exp(-((X - (x + off)) / width) ** 2) * smooth((Y - 0.56) / 0.01) * (Y < GROUND)
            s = np.maximum(s, stripe * strength)
    return np.clip(s * (1 - lead), 0, 1)


def draw_sun(cv, s, rng):
    X, Y = cv.X, cv.Y
    dx = X - s["x"]
    dy = (Y - s["y"]) / RATIO
    dist = np.sqrt(dx * dx + dy * dy)
    cv.add(np.exp(-dist / s["glow_r"]), hexc(s["glow_color"]), s["glow"])
    if s.get("rays"):
        ang = np.arctan2(dy, dx)
        ph = [rng.uniform(0, 2 * math.pi) for _ in range(3)]
        n = s.get("rays_n", 24)
        rays = ((0.5 + 0.5 * np.sin(ang * n + ph[0])) ** 3 * 0.55 + (0.5 + 0.5 * np.sin(ang * n * 0.63 + ph[1])) ** 5 * 0.30
                + (0.5 + 0.5 * np.sin(ang * n * 1.71 + ph[2])) ** 8 * 0.15)
        rays = rays * np.exp(-dist / s["rays_len"]) * smooth((dist - s["r"] * 1.2) / 0.04)
        rays = rays * smooth((X - 0.30) / 0.35)          # beams fade before the text area on the left
        cv.add(rays, hexc(s["rays_color"]), s["rays"])
    if s.get("disc", True):
        core = smooth((s["r"] - dist) / (s["r"] * 0.10))
        cv.add(np.exp(-dist / (s["r"] * 1.6)), hexc(s["core"]), 0.55)
        cv.paint(core, hexc(s["core"]) * s.get("core_gain", 2.5), 1.0)       # stays brighter than the glare around it
        if s.get("streak"):
            # faint anamorphic streak with a cyan fringe ("holographic" light detail)
            streak = np.exp(-((Y - s["y"]) / 0.004) ** 2) * np.exp(-np.abs(X - s["x"]) / 0.16)
            cv.add(streak, hexc("#FFE2B0"), s["streak"])
            cv.add(streak * np.exp(-((Y - s["y"] - 0.003) / 0.0025) ** 2), hexc("#9FE8FF"), s["streak"] * 0.5)


def fbm(rng, H, W, cells=(48, 24, 12)):
    """Value noise; a cell can be a (height, width) pair for streaky noise."""
    out = np.zeros((H, W), np.float32)
    amp, total = 1.0, 0.0
    for c in cells:
        ch, cw = c if isinstance(c, tuple) else (c, c)
        g = rng.random((max(2, H // ch), max(2, W // cw))).astype(np.float32)
        layer = np.asarray(Image.fromarray((g * 255).astype(np.uint8)).resize((W, H), Image.BICUBIC), dtype=np.float32) / 255
        out += layer * amp
        total += amp
        amp *= 0.5
    return out / total


def draw_clouds(cv, c, seed):
    """Soft clouds lit from one side: 'puffy' small cumulus or 'wispy' thin streaks. Kept out of the text area."""
    W, H = cv.W, cv.H
    rng = random.Random(seed)
    nrng = np.random.default_rng(seed)
    unit = W / 4000
    dens = np.zeros((H, W), np.float32)
    for (cx, cy, cw, ch) in c["items"]:
        layer = Image.new("L", (W, H), 0)
        d = ImageDraw.Draw(layer)
        if c["style"] == "puffy":
            n = max(5, int(cw / ch * 2.2))
            for i in range(n):
                t = (i + 0.5) / n
                r = ch * H * (0.40 + 0.60 * math.sin(math.pi * t)) * rng.uniform(0.75, 1.05)
                x = (cx - cw / 2 + cw * t) * W + rng.uniform(-0.25, 0.25) * r
                y = cy * H - r * 0.45 + rng.uniform(-0.12, 0.12) * r
                d.ellipse([x - r, y - r, x + r, y + r], fill=255)
            d.rectangle([0, cy * H + ch * H * 0.22, W, H], fill=0)          # flat base
        else:
            n = rng.randint(5, 8)
            for i in range(n):
                t = (i + 0.5) / n
                x = (cx - cw / 2 + cw * t + rng.uniform(-0.06, 0.06) * cw) * W
                y = (cy + rng.uniform(-0.6, 0.6) * ch) * H
                rx = cw * W * rng.uniform(0.18, 0.34)
                ry = ch * H * rng.uniform(0.25, 0.55)
                d.ellipse([x - rx, y - ry, x + rx, y + ry], fill=255)
        layer = layer.filter(ImageFilter.GaussianBlur(c.get("blur", 8) * unit))
        dens = np.maximum(dens, np.asarray(layer, dtype=np.float32) / 255)
    noise = fbm(nrng, H, W)
    if c["style"] == "wispy":
        streaks = fbm(nrng, H, W, cells=((int(80 * unit), int(640 * unit)), (int(40 * unit), int(320 * unit))))
        dens = dens * smooth((noise * 0.4 + streaks * 0.8 - 0.20) / 0.55)
    else:
        dens = dens * (0.80 + 0.35 * noise)
        dens = smooth((dens - 0.15) / 0.55)
    dens = gaussian_filter(dens, 3 * unit)
    # keep the left-middle sky (text area) plain
    protect = np.exp(-(((cv.X - 0.17) / 0.20) ** 2 + ((cv.Y - 0.52) / 0.20) ** 2))
    dens = dens * (1 - protect)
    # light the cloud from one side; lighting comes from a softened copy so edges glow instead of crackling
    soft = gaussian_filter(dens, c.get("soft", 9) * unit)
    lx, ly = c["light"]
    sh = int(c.get("edge", 10) * unit)
    toward = np.roll(np.roll(soft, -int(round(ly * sh)), axis=0), -int(round(lx * sh)), axis=1)
    away = np.roll(np.roll(soft, int(round(ly * sh)), axis=0), int(round(lx * sh)), axis=1)
    lit = np.clip((soft - toward) * c.get("lit_gain", 2.5), 0, 1)
    shade = np.clip((soft - away) * 1.5, 0, 1)
    col = hexc(c["base"])[None, None, :] * (1 - 0.5 * shade[..., None]) + hexc(c["shade"]) * (0.5 * shade[..., None])
    col = col + hexc(c["lit"]) * lit[..., None]
    cv.paint(dens, np.clip(col, 0, 1.2), c.get("alpha", 0.9))


def draw_full_moon(cv, m):
    d = cv.radial(m["x"], m["y"], m["r"])
    disc = smooth((1.0 - d) / 0.03)
    cv.add(np.exp(-np.clip(d - 1.0, 0, None) * 1.1) * (d > 0.97), hexc("#AFC2F0"), m["glow"])
    cv.add(np.exp(-np.clip(d - 1.0, 0, None) * 4.0) * (d > 0.97), hexc("#E8EEFF"), m["glow"] * 0.6)
    limb = 1.0 - 0.16 * np.clip(d, 0, 1) ** 2
    col = hexc("#F7F2DF")[None, None, :] * limb[..., None]
    maria = np.zeros_like(d)
    for (ox, oy, rr, k) in ((-0.30, -0.25, 0.32, 0.20), (0.22, -0.30, 0.26, 0.16), (0.05, 0.20, 0.30, 0.14),
                            (-0.38, 0.18, 0.20, 0.10), (0.35, 0.10, 0.18, 0.10)):
        mm = cv.radial(m["x"] + ox * m["r"], m["y"] + oy * m["r"] * RATIO, m["r"] * rr)
        maria = np.maximum(maria, np.exp(-mm ** 2 * 1.6) * k)
    col = col * (1 - maria[..., None])
    cv.paint(disc, col)


def sample_stars(prng, count, moon, star_bright, width, W, H):
    """Star positions; the random sequence matters (trees and ivy use the same generator afterwards)."""
    out = []
    n = 0
    while n < count:
        sx, sy = prng.uniform(0.32, 0.99), prng.uniform(0.02, 0.42)
        if math.hypot(sx - moon["x"], (sy - moon["y"]) / RATIO) < 0.06:
            continue
        r = prng.uniform(0.6, 1.6) * width / 4000
        b = prng.uniform(0.35, 1.0) * star_bright * (1 - sy * 1.2)
        ix, iy = int(sx * W), int(sy * H)
        rr = int(math.ceil(r * 3))
        if iy - rr < 0 or ix - rr < 0 or iy + rr + 1 > H or ix + rr + 1 > W:
            continue
        out.append((ix, iy, r, b, rr))
        n += 1
    return out


# ----------------------------------------------------------------------------------------------- light presets
DEFAULTS = dict(
    sky_left_dark=0.0, sun=None, clouds=None, stars_mode="imsak", star_points=(), star_color="#DDE6FF",
    daylight=None, glass="#2A2F38", glass_reflect=0.15, window_glow=0.0, lantern_frame=None, lantern_glass_off="#3B2C1D",
    lamp_amt=1.0, dome_light=0.0, arch_grad=0.0, arch_soffit=0.0, tree=None, bal=None, stem="#1A2A1E", text_dark=0.35, finial_glints=0.0,
)

PRESETS = {
    "imsak": dict(
        sky=[(0.00, "#060A1C"), (0.28, "#0C1433"), (0.52, "#1A1A47"), (0.64, "#33295A"), (0.70, "#4A3A6E")],
        horizon_band=("#3FB7B2", 0.38, 0.695, 0.040),   # thin turquoise light on the horizon (right side stronger)
        horizon_violet=("#7A5AA6", 0.35),
        stars=48, star_bright=0.55,
        moon=dict(x=0.640, y=0.150, r=0.017, phase="waning", glow=0.30),
        stone="#2A3046", dome="#283149", rim="#7FD6D2", rim_strength=0.28,
        flood="#E0A04F", flood_strength=0.55, windows="#FFC46A", window_strength=1.15,
        lantern_on=True, lantern="#FFC867", lantern_strength=1.0,
        fog="#4E4E82", fog_strength=0.30,
        foliage="#1C3326", foliage_hi="#5E7F43", jasmine="#E9E6DC", jasmine_dim=0.62,
        arch_stone="#2B2A34", arch_lit="#C08A4A",
        bottom_dark=0.55,
    ),
    # pastel dawn: pink and peach, light orange on the horizon, deep blue above; lights balanced with daylight
    "sabah": dict(
        sky=[(0.00, "#1B2F66"), (0.20, "#2E4785"), (0.38, "#6B6FA6"), (0.50, "#C690B0"), (0.60, "#F4AFA6"), (0.70, "#FFC690")],
        sky_left_dark=0.58,
        horizon_band=("#FFA866", 0.50, 0.690, 0.050),
        horizon_violet=("#F28DAE", 0.55),
        stars_mode="own", stars=5, star_bright=0.22,
        moon=None,
        clouds=dict(style="wispy", base="#B98FB4", shade="#6C5E92", lit="#FFB9A8", light=(0.8, 0.55), alpha=0.85, blur=10,
                    edge=14, lit_gain=2.8,
                    items=[(0.50, 0.17, 0.20, 0.022), (0.70, 0.08, 0.26, 0.020), (0.93, 0.24, 0.18, 0.018),
                           (0.42, 0.33, 0.12, 0.014), (0.20, 0.17, 0.14, 0.016)]),
        daylight=dict(dir=(0.70, 0.12, 0.70), sun="#FFC3A0", strength=0.38, sky="#B9A3D0", ground="#E6A48E", ambient=0.72,
                      stone="#D6BEAE", lead="#8B8CA4", haze="#F0B2AE", haze_amt=0.06, wrap=0.55, rim=0.22, finial=0.55),
        rim="#FFB49A", windows="#FFC46A", window_glow=0.42, glass="#3A3446", glass_reflect=0.20,
        lantern_on=True, lantern="#FFC46E", lantern_strength=0.45, lamp_amt=0.45,
        fog="#E8AEB6", fog_strength=0.20,
        foliage="#2B4632", foliage_hi="#7F9A62", jasmine="#F7EFEA", jasmine_dim=0.92, stem="#2A3324",
        arch_stone="#6E5A66", arch_lit="#C99A7A", arch_soffit=0.30,
        tree="#191726", bal="#463A48",
        bottom_dark=0.58, text_dark=0.12,
    ),
    # sunrise: the sun rises on the horizon at the right, golden-orange beams, morning light on domes and minarets
    "gunes": dict(
        sky=[(0.00, "#386AAE"), (0.22, "#6593C6"), (0.42, "#B9B9B6"), (0.55, "#F2C98E"), (0.64, "#FFB061"), (0.70, "#FF9A48")],
        sky_left_dark=0.60,
        horizon_band=("#FFB04F", 0.55, 0.660, 0.060),
        horizon_violet=("#FFD08A", 0.25),
        stars_mode="none", moon=None,
        sun=dict(x=0.982, y=0.612, r=0.021, core="#FFF5DA", glow=0.60, glow_r=0.11, glow_color="#FFAE45",
                 rays=0.34, rays_n=26, rays_len=0.42, rays_color="#FFC266", streak=0.16),
        clouds=dict(style="wispy", base="#D5B39C", shade="#8E87A6", lit="#FFD08A", light=(1.0, 0.25), alpha=0.75, blur=9,
                    edge=12, lit_gain=2.6,
                    items=[(0.62, 0.30, 0.18, 0.012), (0.88, 0.40, 0.16, 0.012), (0.48, 0.16, 0.16, 0.012)]),
        daylight=dict(dir=(0.86, 0.10, 0.50), sun="#FFB874", strength=1.15, sky="#9DB6D6", ground="#E59C66", ambient=0.50,
                      stone="#E2CBAA", lead="#8E939E", haze="#FFCF98", haze_amt=0.10, wrap=0.22, rim=0.38, finial=0.95,
                      minaret_shadow=(-0.030, 0.006, 0.40)),
        rim="#FFC27A", glass="#2E2A2C", glass_reflect=0.22,
        lantern_on=False, lantern_frame="#7E6238",
        fog="#FFD6A4", fog_strength=0.36,
        foliage="#2B4728", foliage_hi="#A8A04E", jasmine="#FFF6E8", jasmine_dim=0.95, stem="#2B3420",
        arch_stone="#7E6452", arch_lit="#C99A6A", arch_grad=0.30, arch_soffit=0.30,
        tree="#1A1714", bal="#55463C", finial_glints=0.8,
        bottom_dark=0.60, text_dark=0.12,
    ),
    # noon: bright saturated blue, small white clouds, sun overhead, short shadows, cream stone, vivid ivy
    "ogle": dict(
        sky=[(0.00, "#124CA6"), (0.22, "#2266BE"), (0.42, "#3A80CF"), (0.58, "#64A2DE"), (0.70, "#98C6EE")],
        sky_left_dark=0.50,
        horizon_band=("#DDEBF7", 0.30, 0.690, 0.050),
        horizon_violet=("#BFD9F2", 0.10),
        stars_mode="none", moon=None,
        sun=dict(x=0.70, y=-0.42, r=0.03, disc=False, glow=0.30, glow_r=0.22, glow_color="#FFF3D6"),
        clouds=dict(style="puffy", base="#F3F6FA", shade="#B7C6D9", lit="#FFFFFF", light=(0.15, -1.0), alpha=0.96, blur=7,
                    edge=12, lit_gain=1.5,
                    items=[(0.44, 0.13, 0.075, 0.030), (0.64, 0.075, 0.060, 0.024), (0.975, 0.21, 0.060, 0.024),
                           (0.405, 0.335, 0.045, 0.018), (0.80, 0.27, 0.040, 0.016), (0.25, 0.135, 0.050, 0.020)]),
        daylight=dict(dir=(0.18, 0.94, 0.30), sun="#FFF5E2", strength=1.00, sky="#9CC3EE", ground="#E6D6B4", ambient=0.62,
                      stone="#EADDC4", lead="#9AA2AD", haze="#CFE1F3", haze_amt=0.10, wrap=0.20, rim=0.10, finial=0.85,
                      cornice=0.42),
        rim="#FFFFFF", glass="#283039", glass_reflect=0.14,
        lantern_on=False, lantern_frame="#8A6A38",
        fog="#D9E8F5", fog_strength=0.16,
        foliage="#2E6A2B", foliage_hi="#86C24E", jasmine="#FFFFFF", jasmine_dim=1.0, stem="#2E4A24",
        arch_stone="#B9A585", arch_lit="#E0C99A", arch_soffit=0.38,
        tree="#13221A", bal="#73674F", finial_glints=1.0,
        bottom_dark=0.62, text_dark=0.14,
    ),
    # afternoon: declining sun, warm golden light from the right, long soft shadows, honey stone, pale gold horizon
    "ikindi": dict(
        sky=[(0.00, "#346CB4"), (0.22, "#5F90C6"), (0.42, "#A2B6C6"), (0.56, "#E3D4A8"), (0.64, "#F1E0B4"), (0.70, "#F6EACB")],
        sky_left_dark=0.66,
        horizon_band=("#F5DFA8", 0.40, 0.680, 0.060),
        horizon_violet=("#FFE6B0", 0.18),
        stars_mode="none", moon=None,
        sun=dict(x=1.10, y=0.26, r=0.03, disc=False, glow=0.55, glow_r=0.26, glow_color="#FFCF72",
                 rays=0.10, rays_n=20, rays_len=0.55, rays_color="#FFD486"),
        clouds=dict(style="wispy", base="#E6D3B6", shade="#A3A2B4", lit="#FFE29C", light=(1.0, -0.20), alpha=0.75, blur=9,
                    edge=12, lit_gain=2.4,
                    items=[(0.55, 0.12, 0.20, 0.014), (0.83, 0.07, 0.22, 0.014), (0.47, 0.31, 0.12, 0.010)]),
        daylight=dict(dir=(0.88, 0.30, 0.36), sun="#FFC66C", strength=1.15, sky="#A4BCD6", ground="#E2B474", ambient=0.50,
                      stone="#E1C08A", lead="#99948C", haze="#F2DDAE", haze_amt=0.10, wrap=0.20, rim=0.32, finial=1.0,
                      minaret_shadow=(-0.024, 0.009, 0.46), cornice=0.22),
        rim="#FFD27A", glass="#2E2A26", glass_reflect=0.16,
        lantern_on=False, lantern_frame="#8B6A36",
        fog="#F0DCAE", fog_strength=0.22,
        foliage="#2D5628", foliage_hi="#AAB04A", jasmine="#FFF8EA", jasmine_dim=0.96, stem="#2E3E22",
        arch_stone="#A07E52", arch_lit="#E3C08A", arch_grad=0.36, arch_soffit=0.34,
        tree="#1D1912", bal="#66533E", finial_glints=0.9,
        bottom_dark=0.58, text_dark=0.22,
    ),
    # sunset: orange, crimson, purple and dusty-rose sky, gold-edged clouds, mosque in silhouette, first lights, first star
    "aksam": dict(
        sky=[(0.00, "#251B4A"), (0.20, "#4D2A66"), (0.38, "#8C3D6C"), (0.52, "#CC5246"), (0.62, "#F08A44"), (0.70, "#FFB86A")],
        sky_left_dark=0.58,
        horizon_band=("#FF8A3A", 0.45, 0.670, 0.060),
        horizon_violet=("#C24F7A", 0.35),
        stars_mode="none", moon=None, star_points=[(0.468, 0.115, 2.4, 1.0)], star_color="#FFF2D8",
        clouds=dict(style="wispy", base="#7E3F68", shade="#3E2650", lit="#FFC862", light=(0.9, 0.45), alpha=0.85, blur=10,
                    edge=14, lit_gain=4.5,
                    items=[(0.56, 0.20, 0.22, 0.020), (0.80, 0.11, 0.26, 0.022), (0.97, 0.30, 0.14, 0.016),
                           (0.44, 0.36, 0.10, 0.012)]),
        stone="#2E2236", dome="#2A2038", rim="#FF9A55", rim_strength=0.55,
        flood="#E8A250", flood_strength=0.28, windows="#FFC867", window_strength=0.85,
        lantern_on=True, lantern="#FFC060", lantern_strength=1.0,
        fog="#9A5578", fog_strength=0.24,
        foliage="#1C2A22", foliage_hi="#5E6A3C", jasmine="#F0E4DA", jasmine_dim=0.60,
        arch_stone="#33262E", arch_lit="#C9874A",
        tree="#120C14", bal="#2C2230",
        bottom_dark=0.52, text_dark=0.16,
    ),
    # night: deep navy sky, bright full moon top right, thin scattered clouds, golden-amber floodlit mosque
    "yatsi": dict(
        sky=[(0.00, "#03071A"), (0.30, "#081131"), (0.55, "#0E1C47"), (0.70, "#172A58")],
        horizon_band=("#2C4A8A", 0.20, 0.695, 0.050),
        horizon_violet=("#33357A", 0.18),
        stars_mode="own", stars=30, star_bright=0.48,
        moon=dict(x=0.808, y=0.110, r=0.022, phase="full", glow=0.42),
        clouds=dict(style="wispy", base="#1B2A52", shade="#0A1230", lit="#AFC0EA", light=(0.55, -0.85), alpha=0.62, blur=10,
                    edge=12, lit_gain=2.2,
                    items=[(0.62, 0.15, 0.22, 0.014), (0.92, 0.27, 0.16, 0.012), (0.47, 0.28, 0.14, 0.012)]),
        stone="#2A3048", dome="#283152", rim="#8FA6E0", rim_strength=0.20,
        flood="#F0AC4E", flood_strength=1.0, dome_light=0.42, windows="#FFC46A", window_strength=1.25,
        lantern_on=True, lantern="#FFC867", lantern_strength=1.0,
        fog="#2A3A6A", fog_strength=0.22,
        foliage="#18281F", foliage_hi="#4E6E40", jasmine="#E9E6DC", jasmine_dim=0.60,
        arch_stone="#262634", arch_lit="#C08A4A",
        tree="#080C14", bal="#22222E",
        bottom_dark=0.48,
    ),
}


# ----------------------------------------------------------------------------------------------- renderer
def render(preset_name, width=4000, seed=7):
    p = dict(DEFAULTS)
    p.update(PRESETS[preset_name])
    rng = np.random.default_rng(seed)
    prng = random.Random(seed)
    xseed = seed * 1000 + ORDER.index(preset_name) * 17          # clouds, sun rays, extra stars
    xrng = random.Random(xseed)
    cv = Canvas(width)
    X, Y = cv.X, cv.Y

    # sky gradient
    stops = p["sky"]
    sky = np.zeros_like(cv.img)
    for (y0, c0), (y1, c1) in zip(stops, stops[1:]):
        t = np.clip((Y - y0) / (y1 - y0), 0, 1)[..., None]
        inside = ((Y >= y0) & (Y <= y1))[..., None]
        sky = np.where(inside, lerp(hexc(c0), hexc(c1), t), sky)
    sky = np.where((Y > stops[-1][0])[..., None], hexc(stops[-1][1]), sky)
    cv.img = sky
    if p["sky_left_dark"]:
        # the sky away from the light (left, behind the arch) is deeper
        cv.img = cv.img * (1 - p["sky_left_dark"] * (1 - smooth((X - 0.08) / 0.62)))[..., None]
    # horizon glow: band stronger on the right (behind the mosque), faint secondary colour above it
    hc, hs, hy, hw = p["horizon_band"]
    side = smooth((X - 0.20) / 0.6)
    band = np.exp(-((Y - hy) / hw) ** 2) * side
    cv.add(band, hexc(hc), hs)
    viol = np.exp(-((Y - (hy - 0.07)) / 0.09) ** 2) * side
    cv.add(viol, hexc(p["horizon_violet"][0]), p["horizon_violet"][1] * 0.5)
    if p["sun"]:
        draw_sun(cv, p["sun"], xrng)

    # stars: few and faint, kept out of the text area (left-middle) and away from the moon. The İmsak sampling always
    # runs first so that the shared generator is in the same state for the trees and the ivy in every preset.
    im = PRESETS["imsak"]
    star_list = sample_stars(prng, im["stars"], im["moon"], im["star_bright"], width, cv.W, cv.H)
    if p["stars_mode"] == "own":
        moon = p["moon"] or dict(x=-1.0, y=-1.0)
        star_list = sample_stars(xrng, p["stars"], moon, p["star_bright"], width, cv.W, cv.H)
    elif p["stars_mode"] == "none":
        star_list = []
    stars = np.zeros((cv.H, cv.W), dtype=np.float32)
    for ix, iy, r, b, rr in star_list:
        ys, xs = np.mgrid[-rr:rr + 1, -rr:rr + 1]
        spot = np.exp(-(xs ** 2 + ys ** 2) / (2 * r * r)) * b
        stars[iy - rr:iy + rr + 1, ix - rr:ix + rr + 1] = np.maximum(stars[iy - rr:iy + rr + 1, ix - rr:ix + rr + 1], spot)
    for sx, sy, r, b in p["star_points"]:
        r = r * width / 4000
        stars = np.maximum(stars, np.exp(-(((X - sx) * cv.W) ** 2 + ((Y - sy) * cv.H) ** 2) / (2 * r * r)) * b)
        glow = np.exp(-np.sqrt(((X - sx) * cv.W) ** 2 + ((Y - sy) * cv.H) ** 2) / (r * 5)) * 0.25 * b
        stars = np.maximum(stars, glow)
    cv.add(stars, hexc(p["star_color"]), 1.0)

    if p["clouds"]:
        draw_clouds(cv, p["clouds"], xseed + 5)

    m = p["moon"]
    if m is not None and m.get("phase") == "waning":
        # waning moon: thin crescent lit towards the (still hidden) sun
        d = cv.radial(m["x"], m["y"], m["r"])
        disc = smooth((1.0 - d) / 0.06)
        off = cv.radial(m["x"] + m["r"] * 0.55, m["y"] - m["r"] * 0.15 * RATIO, m["r"] * 0.95)
        crescent = disc * (1 - smooth((1.0 - off) / 0.06))
        glow = np.exp(-(d - 1.0).clip(0) * 1.6) * m["glow"] * (d > 0.9)
        cv.add(glow * 0.5, hexc("#9FB4E8"), 0.6)
        cv.paint(crescent, hexc("#F3E9C8"), 0.95)
        cv.paint(disc * (1 - crescent), hexc("#1C2448"), 0.25)   # earthshine on the dark part
    elif m is not None and m.get("phase") == "full":
        draw_full_moon(cv, m)

    # mosque
    body, minarets = mosque_masks(cv)
    struct = np.clip(body + minarets, 0, 1)
    blurred = np.asarray(Image.fromarray((struct * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(3 * width / 4000)), dtype=np.float32) / 255
    rim = np.clip(struct - blurred, 0, 1) * 2.2 * (Y < GROUND)
    # low-frequency stone/lead texture so surfaces are not flat
    tex = np.asarray(Image.fromarray((rng.random((cv.H // 8 + 1, cv.W // 8 + 1)) * 255).astype(np.uint8)).resize((cv.W, cv.H), Image.BICUBIC)
                     .filter(ImageFilter.GaussianBlur(2 * width / 4000)), dtype=np.float32) / 255
    dl = p["daylight"]
    if dl is None:
        base = np.zeros_like(cv.img) + hexc(p["stone"])
        dome_zone = (Y < 0.565).astype(np.float32)[..., None]
        base = lerp(base, hexc(p["dome"]), dome_zone * 0.6)
        # floodlight: warm from below, fading upwards; spot strips on the minaret shafts
        flood = smooth((Y - 0.40) / (GROUND - 0.40)) ** 1.3
        shafts = np.zeros_like(flood)
        for x, tip, _ in MINARETS:
            shafts = np.maximum(shafts, np.exp(-((X - x) / 0.004) ** 2) * smooth((Y - (tip + 0.09)) / 0.30))
        lit = base + hexc(p["flood"]) * (flood * p["flood_strength"] + shafts * 0.45 * p["flood_strength"])[..., None]
        if p["dome_light"]:
            # floodlights washing up the domes and the drum
            up = smooth((Y - 0.33) / 0.20) * (Y < 0.567)
            lit = lit + hexc(p["flood"]) * (up * p["dome_light"])[..., None] * dome_zone
        # dome shading: brighter towards the lower centre, darker at the edges
        dd = cv.radial(CX, 0.470, 0.080, aspect=RATIO * 0.071 / 0.080)
        lit = lit * (1.0 - 0.35 * np.clip(dd, 0, 1) ** 2)[..., None] * (1 - dome_zone * 0.0) + 0
        lit = lit * (0.93 + 0.14 * tex)[..., None]
        cv.paint(struct, lit)
        cv.add(rim * struct, hexc(p["rim"]), p["rim_strength"])
        edge_col, edge_strength = hexc(p["rim"]) * 0.6 + hexc(p["flood"]) * 0.4, 0.22
        fin_strength = 0.8
    else:
        L = np.asarray(dl["dir"], dtype=np.float32)
        L = L / np.linalg.norm(L)
        nx, ny, nz, lead = shape_normals(cv, minarets)
        wrap = dl.get("wrap", 0.25)
        diff = np.clip((nx * L[0] + ny * L[1] + nz * L[2] + wrap) / (1 + wrap), 0, 1)
        diff = diff * (1 - cast_shadows(cv, dl, lead))
        albedo = lerp(hexc(dl["stone"]), hexc(dl["lead"]), lead[..., None])
        amb = lerp(hexc(dl["ground"]), hexc(dl["sky"]), (0.5 + 0.5 * ny)[..., None]) * dl["ambient"]
        lit = albedo * (amb + hexc(dl["sun"]) * (diff * dl["strength"])[..., None])
        lit = lit * (0.97 + 0.06 * tex)[..., None]
        lit = lerp(lit, hexc(dl["haze"]), dl.get("haze_amt", 0.08))          # aerial perspective
        cv.paint(struct, lit)
        sun_side = smooth(0.5 + 2.0 * (nx * L[0] + ny * L[1]))
        cv.add(rim * struct * sun_side, hexc(p.get("rim", dl["sun"])), dl.get("rim", 0.15))
        edge_col, edge_strength = hexc(dl["lead"]) * 0.45, -0.25          # lead seams read darker in daylight
        fin_strength = dl.get("finial", 0.8)

    # separate the domes: thin edges on every dome and lead ribs on the main dome (daylight: main dome and cornices)
    def dome_lines(d, W, H):
        lw = max(2, int(3 * width / 4000))
        rx, ry = 0.080 * W, 0.071 * W
        d.arc([CX * W - rx, 0.470 * H - ry, CX * W + rx, 0.470 * H + ry], 180, 360, fill=255, width=lw)
        for k in range(1, 12):
            a = math.pi * k / 12
            x = CX * W - rx * math.cos(a)
            d.line([(x, 0.470 * H - ry * math.sin(a) * 0.98), (CX * W - rx * math.cos(a) * 0.985, 0.470 * H - 2)], fill=150, width=max(1, lw // 2))
        for sx in (-1, 1) if dl is None else ():      # in daylight the shading already separates the domes
            r1 = 0.064 * W
            c1 = (CX + sx * 0.068) * W
            d.arc([c1 - r1, 0.522 * H - r1 * 0.85, c1 + r1, 0.522 * H + r1 * 0.85], 180 if sx < 0 else 270, 270 if sx < 0 else 360, fill=255, width=lw)
            r2 = 0.046 * W
            c2 = (CX + sx * 0.112) * W
            d.arc([c2 - r2, 0.560 * H - r2 * 0.85, c2 + r2, 0.560 * H + r2 * 0.85], 180 if sx < 0 else 270, 270 if sx < 0 else 360, fill=255, width=lw)
            for x in (0.640, 0.830):
                r = 0.026 * W
                d.arc([x * W - r, 0.545 * H - r * 0.95, x * W + r, 0.545 * H + r * 0.95], 180, 360, fill=200, width=max(1, lw - 1))
        # cornice lines under the drum and along the hall
        d.line([((CX - 0.078) * W, 0.470 * H), ((CX + 0.078) * W, 0.470 * H)], fill=200, width=lw)
        d.line([(0.615 * W, 0.560 * H), (0.855 * W, 0.560 * H)], fill=170, width=lw)
    edges = cv.mask(dome_lines, 0.8) * struct
    if edge_strength >= 0:
        cv.add(edges, edge_col, edge_strength)
    else:
        cv.img = cv.img * (1 + edge_strength * edges[..., None])
    # golden finials
    fin = np.zeros_like(struct)
    for x, tip, _ in MINARETS:
        fin = np.maximum(fin, np.exp(-(((X - x) * cv.W) ** 2 + ((Y - tip + 0.008) * cv.H) ** 2) / (2 * (5 * width / 4000) ** 2)))
    fin = np.maximum(fin, np.exp(-(((X - CX) * cv.W) ** 2 + ((Y - 0.470 + 0.071 * RATIO + 0.016) * cv.H) ** 2) / (2 * (7 * width / 4000) ** 2)))
    cv.add(fin, hexc("#F2C45A"), fin_strength)
    if p["finial_glints"]:
        # tiny four-pointed glints of sunlight on the gilded finials
        g = np.zeros_like(struct)
        for x, y in [(m_[0], m_[1] - 0.008) for m_ in MINARETS] + [(CX, 0.470 - 0.071 * RATIO - 0.016)]:
            ddx, ddy = (X - x) * cv.W, (Y - y) * cv.H
            u = width / 4000
            g = np.maximum(g, np.exp(-np.abs(ddx) / (22 * u)) * np.exp(-(ddy / (1.6 * u)) ** 2)
                           + np.exp(-np.abs(ddy) / (22 * u)) * np.exp(-(ddx / (1.6 * u)) ** 2))
        cv.add(np.clip(g, 0, 1), hexc("#FFF1C8"), 0.45 * p["finial_glints"])
    # windows: glowing at night, dark glass with a little sky in daylight (optionally a faint warm glow)
    win = windows_mask(cv) * struct
    if dl is None:
        bloom = np.asarray(Image.fromarray((win * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(10 * width / 4000)), dtype=np.float32) / 255
        cv.paint(win, hexc(p["windows"]), 0.95)
        cv.add(bloom, hexc(p["windows"]), 0.55 * p["window_strength"])
    else:
        cv.paint(win, lerp(hexc(p["glass"]), hexc(dl["sky"]), p["glass_reflect"]), 0.92)
        if p["window_glow"]:
            bloom = blur(win, 8 * width / 4000)
            cv.paint(win, hexc(p["windows"]), 0.85 * p["window_glow"])
            cv.add(bloom, hexc(p["windows"]), 0.45 * p["window_glow"])

    # atmospheric fog in front of the mosque base, gently lifting the silhouette
    fog = np.exp(-((Y - 0.665) / 0.060) ** 2) * smooth((X - 0.30) / 0.30)
    cv.img = cv.img * (1 - (fog * p["fog_strength"])[..., None]) + hexc(p["fog"]) * (fog * p["fog_strength"])[..., None]

    # tree silhouettes
    trees = trees_mask(cv, prng)
    tree_col = hexc(p["tree"]) + hexc(p["fog"]) * 0.10 if p["tree"] else hexc("#0B1016") + hexc(p["fog"]) * 0.10
    cv.paint(trees, tree_col)

    # left foreground arch
    wall, opening, voussoir = arch_masks(cv)
    lcx, lcy = 0.170, 0.255
    lamp = np.exp(-cv.radial(lcx, lcy, 0.16, aspect=0.85) ** 2 * 1.3) if p["lantern_on"] else 0 * X
    if p["lamp_amt"] != 1.0:
        lamp = lamp * p["lamp_amt"]
    stone = hexc(p["arch_stone"]) + (hexc(p["arch_lit"]) - hexc(p["arch_stone"])) * (lamp * 0.55)[..., None]
    if p["arch_grad"]:
        stone = stone * (1 + p["arch_grad"] * smooth((X - 0.02) / 0.32))[..., None]
    # block joints on the wall and voussoirs (subtle)
    joints = ((np.abs(np.sin(Y * cv.H / (34 * width / 4000))) < 0.06) | (np.abs(np.sin((X + (np.floor(Y * cv.H / (68 * width / 4000)) % 2) * 0.006) * cv.W / (55 * width / 4000))) < 0.05)).astype(np.float32)
    stone = stone * (1 - 0.18 * joints[..., None])
    vous = np.abs(np.sin(np.arctan2((Y - 0.33) * cv.H, (X - 0.17) * cv.W) * 23)) < 0.08
    stone = stone * (1 - 0.22 * (vous * (voussoir > 0.5))[..., None])
    stone = stone * (1 + 0.15 * voussoir[..., None])
    if p["arch_soffit"]:
        # depth: the stone next to the opening lies in the shade of the soffit
        soffit = np.clip(blur(opening, 26 * width / 4000) - opening, 0, 1) * 2.2
        stone = stone * (1 - p["arch_soffit"] * np.clip(soffit, 0, 1))[..., None]
    cv.paint(wall, stone)

    # balustrade
    bal = balustrade_mask(cv)
    if p["bal"]:
        bal_col = hexc(p["bal"]) + hexc(p["arch_lit"]) * (lamp * 0.25)[..., None]
    else:
        bal_col = hexc("#2A2833") + hexc(p["arch_lit"]) * (lamp * 0.25)[..., None] + hexc(p["rim"]) * 0.02
    cv.paint(bal, bal_col)

    # ivy and jasmine
    stems, leaves, leaves_hi, flowers = ivy_layers(cv, prng)
    cv.paint(stems, hexc(p["stem"]))
    cv.paint(leaves, hexc(p["foliage"]))
    cv.paint(leaves_hi, hexc(p["foliage"]) * 0.6 + hexc(p["foliage_hi"]) * 0.5)
    cv.paint(flowers, hexc(p["jasmine"]) * p["jasmine_dim"])
    cv.add(np.asarray(Image.fromarray((flowers * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(4 * width / 4000)), dtype=np.float32) / 255,
           hexc(p["jasmine"]), 0.12)

    # lantern
    frame, glass, pattern, (gx, gy) = lantern_masks(cv)
    if p["lantern_frame"]:
        cv.paint(frame, hexc(p["lantern_frame"]) + hexc("#E2BA66") * 0.30)
    else:
        cv.paint(frame, hexc("#6A4A22") + hexc("#C9963F") * 0.35)
    if p["lantern_on"]:
        cv.paint(glass, hexc(p["lantern"]), 0.95)
        cv.paint(pattern * frame, hexc("#FFE2A0"), 0.9)
        halo = np.exp(-cv.radial(0.170, 0.235, 0.055) ** 2 * 1.4)
        cv.add(halo, hexc(p["lantern"]), 0.42 * p["lantern_strength"])
        # faint anamorphic streak ("holographic" light detail)
        streak = np.exp(-((Y - 0.235) / 0.0035) ** 2) * np.exp(-np.abs(X - 0.170) / 0.09)
        cv.add(streak, hexc("#FFD9A0"), 0.10 * p["lantern_strength"] if p["lantern_strength"] != 1.0 else 0.10)
        cv.add(streak * np.exp(-((Y - 0.2385) / 0.002) ** 2), hexc("#9FE8FF"), 0.05)
    else:
        # unlit: dark amber glass with a soft daylight reflection down the panes
        cv.paint(glass, hexc(p["lantern_glass_off"]), 0.92)
        sheen = glass * np.exp(-((X - 0.162) / 0.006) ** 2)
        cv.add(sheen, hexc("#FFE6B8"), 0.25)
        cv.paint(pattern * frame, hexc("#2A2016"), 0.75)

    # keep the left-middle sky (text area) dark and plain
    text_area = np.exp(-(((X - 0.17) / 0.17) ** 2 + ((Y - 0.50) / 0.15) ** 2)) * opening
    cv.img = cv.img * (1 - p["text_dark"] * text_area[..., None])

    # bottom third: darker and low contrast
    bt = smooth((Y - 0.66) / 0.34)[..., None]
    blur_img = np.asarray(Image.fromarray(np.clip(cv.img * 255, 0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(6 * width / 4000)), dtype=np.float32) / 255
    cv.img = lerp(cv.img, blur_img, bt * 0.35)
    cv.img = cv.img * (1 - bt * (1 - p["bottom_dark"]))

    # vignette and fine grain against banding
    vig = 1 - 0.22 * smooth(cv.radial(0.55, 0.45, 0.75) - 0.35)
    cv.img = cv.img * vig[..., None]
    cv.img = cv.img + rng.normal(0, 0.006, cv.img.shape).astype(np.float32)
    out = np.clip(cv.img, 0, 1)
    return Image.fromarray((out * 255 + 0.5).astype(np.uint8), "RGB"), cv


def text_area_luminance(img):
    a = np.asarray(img, dtype=np.float32) / 255
    h, w = a.shape[:2]
    region = a[int(0.38 * h):int(0.62 * h), int(0.06 * w):int(0.28 * w)]
    lin = np.where(region <= 0.04045, region / 12.92, ((region + 0.055) / 1.055) ** 2.4)
    lum = 0.2126 * lin[..., 0] + 0.7152 * lin[..., 1] + 0.0722 * lin[..., 2]
    return float(lum.mean()), float(lum.max())


def render_to(name, out, width):
    image, _ = render(name, width)
    image.save(out, optimize=True)
    mean, peak = text_area_luminance(image)
    print(f"wrote {out} {image.size[0]}x{image.size[1]}; text-area luminance mean {mean:.4f} max {peak:.4f} "
          f"(white text contrast ≥ {(1.05) / (peak + 0.05):.1f}:1)")


if __name__ == "__main__":
    name = sys.argv[1] if len(sys.argv) > 1 else "imsak"
    width = int(sys.argv[3]) if len(sys.argv) > 3 else 4000
    if name == "all":
        out_dir = sys.argv[2] if len(sys.argv) > 2 else "."
        os.makedirs(out_dir, exist_ok=True)
        for i, n in enumerate(ORDER, 1):
            render_to(n, os.path.join(out_dir, f"{i:02d}_{n}.png"), width)
    else:
        render_to(name, sys.argv[2] if len(sys.argv) > 2 else f"{name}.png", width)
