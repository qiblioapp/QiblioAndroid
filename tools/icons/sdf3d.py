"""Small numpy ray-marching renderer for the Qıblio 3D icon set (§17).

Objects are signed distance fields (SDF) built from rounded primitives. Rendering: sphere tracing with per-part
bounding spheres, tetrahedral normals, soft shadows and ambient occlusion, a studio light set (soft key light from
the top left, fill from the right, rim from behind) with an environment of soft boxes for glossy reflections,
metals and clear-coat lacquer, ACES tone mapping. Silhouettes are anti-aliased with cone coverage and the final
image is supersampled. Everything is original geometry; no third-party models or textures are used.
"""
import math

import numpy as np

F = np.float32


# ----------------------------------------------------------------------------------------------- colour
def srgb_to_lin(c):
    c = np.asarray(c, F)
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4).astype(F)


def hexlin(h):
    h = h.lstrip("#")
    return srgb_to_lin([int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])


def lin_to_srgb(c):
    c = np.maximum(c, 0)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * np.power(c, 1 / 2.4) - 0.055)


def aces(x):
    return np.clip((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0, 1)


# ----------------------------------------------------------------------------------------------- vector helpers
def length3(x, y, z):
    return np.sqrt(x * x + y * y + z * z)


def mx0(a):
    return np.maximum(a, 0)


def rx(a):
    a = math.radians(a)
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]], F)


def ry(a):
    a = math.radians(a)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]], F)


def rz(a):
    a = math.radians(a)
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]], F)


def rot(*mats):
    m = np.eye(3, dtype=F)
    for r in mats:
        m = m @ r
    return m


def local(p, c=(0, 0, 0), R=None):
    """World point -> local frame of a part placed at c with rotation R (local -> world)."""
    x, y, z = p[0] - c[0], p[1] - c[1], p[2] - c[2]
    if R is None:
        return x, y, z
    return (R[0, 0] * x + R[1, 0] * y + R[2, 0] * z,
            R[0, 1] * x + R[1, 1] * y + R[2, 1] * z,
            R[0, 2] * x + R[1, 2] * y + R[2, 2] * z)


# ----------------------------------------------------------------------------------------------- 3D primitives
def sphere(p, r):
    return length3(*p) - r


def ellipsoid(p, r):
    x, y, z = p
    k0 = length3(x / r[0], y / r[1], z / r[2])
    k1 = length3(x / (r[0] * r[0]), y / (r[1] * r[1]), z / (r[2] * r[2]))
    return k0 * (k0 - 1.0) / np.maximum(k1, 1e-6)


def rbox(p, b, r=0.0):
    x, y, z = p
    qx, qy, qz = np.abs(x) - b[0] + r, np.abs(y) - b[1] + r, np.abs(z) - b[2] + r
    return length3(mx0(qx), mx0(qy), mx0(qz)) + np.minimum(np.maximum(qx, np.maximum(qy, qz)), 0) - r


def cyl(p, ra, h, rr=0.0):
    """Cylinder along y with radius ra, half height h and rounded edges rr."""
    x, y, z = p
    dx = np.sqrt(x * x + z * z) - ra + rr
    dy = np.abs(y) - h + rr
    return np.minimum(np.maximum(dx, dy), 0) + np.sqrt(mx0(dx) ** 2 + mx0(dy) ** 2) - rr


def torus(p, R, r):
    x, y, z = p
    q = np.sqrt(x * x + z * z) - R
    return np.sqrt(q * q + y * y) - r


def capped_torus(p, R, r, half_angle):
    """Torus arc in the xz plane, symmetric around +x, opening half_angle (degrees)."""
    x, y, z = p
    a = math.radians(half_angle)
    sc = (math.cos(a), math.sin(a))
    zz = np.abs(z)
    k = np.where(sc[0] * zz > sc[1] * x, x * sc[0] + zz * sc[1], np.sqrt(x * x + zz * zz))   # past the ends: distance to the end circle
    return np.sqrt(np.maximum(x * x + zz * zz + R * R - 2.0 * R * k, 0) + y * y) - r


def capsule(p, a, b, r):
    x, y, z = p
    pax, pay, paz = x - a[0], y - a[1], z - a[2]
    bax, bay, baz = b[0] - a[0], b[1] - a[1], b[2] - a[2]
    h = np.clip((pax * bax + pay * bay + paz * baz) / (bax * bax + bay * bay + baz * baz), 0, 1)
    return length3(pax - bax * h, pay - bay * h, paz - baz * h) - r


def cone(p, r1, r2, h, rr=0.0):
    """Rounded truncated cone along y from y=-h (radius r1) to y=+h (radius r2)."""
    x, y, z = p
    q = np.sqrt(x * x + z * z)
    pts = [(0, -h), (r1, -h), (r2, h), (0, h)]
    pts = [pt for k, pt in enumerate(pts) if pt != pts[k - 1]]
    return revolve_poly(q, y, pts, rr)


# ----------------------------------------------------------------------------------------------- 2D primitives
def c2(x, y, r):
    return np.sqrt(x * x + y * y) - r


def box2(x, y, bx, by, r=0.0):
    dx, dy = np.abs(x) - bx + r, np.abs(y) - by + r
    return np.sqrt(mx0(dx) ** 2 + mx0(dy) ** 2) + np.minimum(np.maximum(dx, dy), 0) - r


def seg2(x, y, a, b, r):
    pax, pay = x - a[0], y - a[1]
    bax, bay = b[0] - a[0], b[1] - a[1]
    h = np.clip((pax * bax + pay * bay) / (bax * bax + bay * bay), 0, 1)
    return np.sqrt((pax - bax * h) ** 2 + (pay - bay * h) ** 2) - r


def star2(x, y, r, n, m):
    """Regular star (iq): n points, m in [2, n] controls how sharp the points are."""
    an = math.pi / n
    en = math.pi / m
    acx, acy = math.cos(an), math.sin(an)
    ecx, ecy = math.cos(en), math.sin(en)
    bn = np.mod(np.arctan2(x, y), 2 * an) - an
    ln = np.sqrt(x * x + y * y)
    px, py = ln * np.cos(bn), ln * np.abs(np.sin(bn))
    px, py = px - r * acx, py - r * acy
    t = np.clip(-(px * ecx + py * ecy), 0, r * acy / ecy)
    px, py = px + ecx * t, py + ecy * t
    return np.sqrt(px * px + py * py) * np.sign(px)


def octagram2(x, y, r):
    """Eight-pointed star made of two overlapping squares (Ottoman/Seljuk star)."""
    s = r * 0.70
    a = box2(x, y, s, s)
    u, v = (x + y) * 0.70710677, (y - x) * 0.70710677
    b = box2(u, v, s, s)
    return np.minimum(a, b)


def poly2(x, y, v):
    """Signed distance to a closed polygon (iq)."""
    n = len(v)
    d = (x - v[0][0]) ** 2 + (y - v[0][1]) ** 2
    s = np.ones_like(x)
    j = n - 1
    for i in range(n):
        ex, ey = v[j][0] - v[i][0], v[j][1] - v[i][1]
        if ex == 0 and ey == 0:          # repeated vertex: no edge
            j = i
            continue
        wx, wy = x - v[i][0], y - v[i][1]
        h = np.clip((wx * ex + wy * ey) / (ex * ex + ey * ey), 0, 1)
        bx, by = wx - ex * h, wy - ey * h
        d = np.minimum(d, bx * bx + by * by)
        c1 = y >= v[i][1]
        c2_ = y < v[j][1]
        c3 = ex * wy > ey * wx
        flip = (c1 & c2_ & c3) | (~c1 & ~c2_ & ~c3)
        s = np.where(flip, -s, s)
        j = i
    return s * np.sqrt(d)


def crescent2(x, y, r, off, r2=None):
    """Crescent: disc of radius r minus a disc of radius r2 shifted by `off` along +x."""
    r2 = r * 0.86 if r2 is None else r2
    return np.maximum(c2(x, y, r), -c2(x - off, y, r2))


def arch2(x, y, w, h):
    """Pointed (Ottoman) arch opening, base at y=0, springing at h-w*0.9, apex at h."""
    spring = h - w * 0.95
    rect = box2(x, y - spring / 2, w, spring / 2)
    rr = w * 1.35
    a = c2(x - (w - rr), y - spring, rr)
    b = c2(x + (w - rr), y - spring, rr)
    top = np.maximum(np.maximum(a, b), -(y - spring))
    return np.minimum(rect, top)


def extrude(d2, z, h, r=0.0):
    wx = d2 + r
    wy = np.abs(z) - h + r
    return np.minimum(np.maximum(wx, wy), 0) + np.sqrt(mx0(wx) ** 2 + mx0(wy) ** 2) - r


def revolve_poly(q, y, verts, r=0.0):
    d = poly2(q, y, verts)
    return d - r


# ----------------------------------------------------------------------------------------------- operators
def smin(a, b, k):
    if k <= 0:
        return np.minimum(a, b)
    h = np.clip(0.5 + 0.5 * (b - a) / k, 0, 1)
    return b * (1 - h) + a * h - k * h * (1 - h)


def smax(a, b, k):
    return -smin(-a, -b, k)


def polar(x, z, n):
    """Polar repetition in the xz plane: returns coordinates of the nearest of n copies (copy 0 on +x)."""
    a = np.arctan2(z, x)
    sector = 2 * math.pi / n
    a = np.mod(a + sector / 2, sector) - sector / 2
    rr = np.sqrt(x * x + z * z)
    return rr * np.cos(a), rr * np.sin(a)


# ----------------------------------------------------------------------------------------------- materials
def M(color, metal=0.0, rough=0.4, cc=0.0, emit=None, emit_k=0.0, sss=0.0, spec=0.5):
    return dict(albedo=hexlin(color), metal=metal, rough=rough, cc=cc,
                emit=hexlin(emit) if emit else np.zeros(3, F), emit_k=emit_k, sss=sss, spec=spec)


MATERIALS = {
    # warm earth palette (§17): polished wood, copper, brass, terracotta, burnt orange, cream, soft gold
    "gold": M("#E8B64C", metal=1.0, rough=0.22),
    "gold_satin": M("#DDAA48", metal=1.0, rough=0.38),
    "brass": M("#D29A45", metal=1.0, rough=0.30),
    "copper": M("#D9875A", metal=1.0, rough=0.26),
    "wood": M("#6B3A1E", rough=0.32, cc=0.85),
    "wood_light": M("#9A5B2E", rough=0.34, cc=0.75),
    "terracotta": M("#A4422A", rough=0.42, cc=0.45),
    "burnt": M("#C9561A", rough=0.30, cc=0.75),
    "leather": M("#7A2C17", rough=0.45, cc=0.45),
    "cream": M("#E9D2A6", rough=0.38, cc=0.55),
    "ivory": M("#EFE0C2", rough=0.55, cc=0.15),
    "paper": M("#F4E7CC", rough=0.70, cc=0.05),
    "amber": M("#C9620F", rough=0.12, cc=1.0, sss=0.60),
    "ink": M("#2A1A12", rough=0.22, cc=0.9),
    "glass": M("#F6E7C8", rough=0.05, cc=1.0, spec=0.2),
    "sand": M("#E9C27A", rough=0.75),
    "flame": M("#F07A1E", emit="#FF6A10", emit_k=0.95),
    "glow": M("#EFA445", emit="#FF8C2A", emit_k=0.95),
    "cane": M("#D9B27A", rough=0.40, cc=0.6),
    "rose": M("#B5452E", rough=0.35, cc=0.75),
    "core": M("#FFE7A0", emit="#FFD27A", emit_k=1.1),
    "clay": M("#B9794A", rough=0.55, cc=0.25),
}


# ----------------------------------------------------------------------------------------------- scene
class Part:
    def __init__(self, fn, mat, k=0.0, bound=None):
        self.fn, self.mat, self.k, self.bound = fn, mat, k, bound

    def eval(self, x, y, z):
        if self.bound is None:
            return self.fn((x, y, z))
        (cx, cy, cz), r = self.bound
        db = length3(x - cx, y - cy, z - cz) - r
        near = db < 0.12
        if near.all():
            return self.fn((x, y, z))
        out = db.astype(F)
        if near.any():
            i = np.nonzero(near)[0]
            out[i] = self.fn((x[i], y[i], z[i]))
        return out


class Scene:
    def __init__(self, parts, ground=0.0, center=(0, 0.5, 0), radius=1.6):
        self.parts, self.ground, self.center, self.radius = parts, ground, center, radius

    def dist(self, x, y, z):
        d = None
        for p in self.parts:
            dp = p.eval(x, y, z)
            d = dp if d is None else smin(d, dp, p.k)
        return d

    def dist_mat(self, x, y, z):
        ds = [p.eval(x, y, z) for p in self.parts]
        d = ds[0]
        for p, dp in zip(self.parts[1:], ds[1:]):
            d = smin(d, dp, p.k)
        mat = np.argmin(np.stack(ds), axis=0)
        return d, mat


# ----------------------------------------------------------------------------------------------- camera and lights
class Camera:
    def __init__(self, target, yaw=24.0, pitch=16.0, dist=7.0, fov=22.0):
        self.target = np.asarray(target, F)
        self.yaw, self.pitch, self.dist, self.fov = yaw, pitch, dist, fov
        self.update()

    def update(self):
        yw, pt = math.radians(self.yaw), math.radians(self.pitch)
        off = np.array([math.sin(yw) * math.cos(pt), math.sin(pt), math.cos(yw) * math.cos(pt)], F)
        self.eye = self.target + off * self.dist
        f = self.target - self.eye
        self.f = f / np.linalg.norm(f)
        r = np.cross(self.f, np.array([0, 1, 0], F))
        self.r = r / np.linalg.norm(r)
        self.u = np.cross(self.r, self.f)
        self.tan = math.tan(math.radians(self.fov) / 2)

    def rays(self, n):
        s = (np.arange(n, dtype=F) + 0.5) / n * 2 - 1
        xx, yy = np.meshgrid(s, -s)
        d = self.f[None, None, :] + (xx[..., None] * self.r + yy[..., None] * self.u) * self.tan
        d = d / np.linalg.norm(d, axis=-1, keepdims=True)
        return d.reshape(-1, 3).astype(F)

    def to_world(self, v):
        v = np.asarray(v, F)
        w = self.r * v[0] + self.u * v[1] - self.f * v[2]
        return w / np.linalg.norm(w)


LIGHTS = dict(
    key=((-0.62, 0.78, 0.42), (1.00, 0.96, 0.90), 2.6),     # soft studio light from the top left (camera space)
    fill=((0.80, 0.10, 0.60), (0.95, 0.96, 1.00), 0.55),
    rim=((0.35, 0.55, -0.80), (1.00, 0.95, 0.88), 0.85),
)


# ----------------------------------------------------------------------------------------------- tracing
def sphere_hit(ro, rd, c, r):
    oc = ro - np.asarray(c, F)
    b = rd @ oc
    cc = oc @ oc - r * r
    disc = b * b - cc
    ok = disc > 0
    sq = np.sqrt(np.maximum(disc, 0))
    return ok, np.maximum(-b - sq, 0.01), -b + sq


def march(scene, ro, rd, t0, t1, idx, pa, steps=220):
    n = rd.shape[0]
    t = t0.copy()
    hit = np.zeros(n, bool)
    minr = np.full(n, 1e9, F)
    tmin = t0.copy()
    act = idx.copy()
    for _ in range(steps):
        if act.size == 0:
            break
        tt = t[act]
        d = scene.dist(ro[0] + rd[act, 0] * tt, ro[1] + rd[act, 1] * tt, ro[2] + rd[act, 2] * tt)
        ratio = d / tt
        better = ratio < minr[act]
        minr[act[better]] = ratio[better]
        tmin[act[better]] = tt[better]
        h = d < 0.15 * pa * tt
        hit[act[h]] = True
        t[act] = tt + np.where(h, 0, np.maximum(d * 0.92, 2e-4))
        keep = ~h & (t[act] < t1[act])
        act = act[keep]
    return t, hit, minr, tmin


def normals(scene, x, y, z, e=0.0012):
    ks = ((1, -1, -1), (-1, -1, 1), (-1, 1, -1), (1, 1, 1))
    nx = ny = nz = 0
    for k in ks:
        d = scene.dist(x + k[0] * e, y + k[1] * e, z + k[2] * e)
        nx = nx + k[0] * d
        ny = ny + k[1] * d
        nz = nz + k[2] * d
    ln = np.maximum(length3(nx, ny, nz), 1e-8)
    return nx / ln, ny / ln, nz / ln


def soft_shadow(scene, x, y, z, L, k=9.0, steps=72, tmax=4.0, hmax=0.15):
    """Soft shadow (iq's improved estimate, which avoids banding in the penumbra)."""
    n = x.shape[0]
    res = np.ones(n, F)
    t = np.full(n, 0.02, F)
    ph = np.full(n, 1e10, F)
    act = np.arange(n)
    for _ in range(steps):
        if act.size == 0:
            break
        tt = t[act]
        h = scene.dist(x[act] + L[0] * tt, y[act] + L[1] * tt, z[act] + L[2] * tt)
        yv = h * h / (2.0 * ph[act])
        dv = np.sqrt(np.maximum(h * h - yv * yv, 0))
        res[act] = np.minimum(res[act], k * dv / np.maximum(tt - yv, 1e-4))
        ph[act] = h
        t[act] = tt + np.clip(h, 0.008, hmax)
        keep = (res[act] > 0.002) & (t[act] < tmax)
        act = act[keep]
    res = np.clip(res, 0, 1)
    return res * res * (3 - 2 * res)


def ambient_occlusion(scene, x, y, z, nx, ny, nz):
    occ = np.zeros_like(x)
    sca = 1.0
    for i in range(5):
        h = 0.012 + 0.16 * i / 4
        d = scene.dist(x + nx * h, y + ny * h, z + nz * h)
        occ += (h - d) * sca
        sca *= 0.85
    return np.clip(1 - 2.2 * occ, 0, 1)


def studio_env(Rx, Ry, Rz, rough, lights):
    """Soft studio environment for reflections: bright ceiling, warm floor, three soft boxes."""
    w = 0.03 + rough * rough * 0.8
    top = np.array([1.00, 0.98, 0.95], F) * 0.95
    hor = np.array([0.80, 0.76, 0.72], F) * 0.75
    flo = np.array([0.62, 0.55, 0.47], F) * 0.45
    t = np.clip(Ry, -1, 1)
    up = np.clip(t, 0, 1)[:, None]
    dn = np.clip(-t * 2.5, 0, 1)[:, None]
    base = hor * (1 - up) + top * up
    base = base * (1 - dn) + flo * dn
    out = base
    for name, gain, width in (("key", 3.4, 0.10), ("fill", 1.1, 0.18), ("rim", 1.8, 0.10)):
        L, col, _ = lights[name]
        lobe = np.exp((Rx * L[0] + Ry * L[1] + Rz * L[2] - 1) / (width + w))
        out = out + lobe[:, None] * (np.asarray(col, F) * gain)
    return out


def shade(scene, mats, px, py, pz, nx, ny, nz, vx, vy, vz, mid, lights):
    names = list(mats.keys())
    albedo = np.stack([mats[n]["albedo"] for n in names])[mid]
    metal = np.array([mats[n]["metal"] for n in names], F)[mid][:, None]
    rough = np.array([mats[n]["rough"] for n in names], F)[mid]
    cc = np.array([mats[n]["cc"] for n in names], F)[mid][:, None]
    emit = np.stack([mats[n]["emit"] * mats[n]["emit_k"] for n in names])[mid]
    sss = np.array([mats[n]["sss"] for n in names], F)[mid][:, None]
    spec_lvl = np.array([mats[n]["spec"] for n in names], F)[mid][:, None]

    ox, oy, oz = px + nx * 0.003, py + ny * 0.003, pz + nz * 0.003
    nv = np.clip(nx * vx + ny * vy + nz * vz, 0, 1)
    Lk, ck, ik = lights["key"]
    ndl_k = nx * Lk[0] + ny * Lk[1] + nz * Lk[2]
    sh = np.ones_like(px)
    lit = ndl_k > -0.1
    if lit.any():
        i = np.nonzero(lit)[0]
        sh[i] = soft_shadow(scene, ox[i], oy[i], oz[i], Lk)
    ao = ambient_occlusion(scene, px, py, pz, nx, ny, nz)

    diff = np.zeros((px.shape[0], 3), F)
    spec = np.zeros((px.shape[0], 3), F)
    f0 = 0.04 * (1 - metal) + albedo * metal
    for name in ("key", "fill", "rim"):
        L, col, inten = lights[name]
        col = np.asarray(col, F) * inten
        ndl = nx * L[0] + ny * L[1] + nz * L[2]
        wrap = np.clip((ndl + 0.22) / 1.22, 0, 1)
        s = sh if name == "key" else 1.0
        diff += (wrap * s)[:, None] * col * (1.0 if name != "rim" else 0.45)
        hx, hy, hz = L[0] + vx, L[1] + vy, L[2] + vz
        hl = np.maximum(length3(hx, hy, hz), 1e-6)
        nh = np.clip((nx * hx + ny * hy + nz * hz) / hl, 0, 1)
        vh = np.clip((vx * hx + vy * hy + vz * hz) / hl, 0, 1)
        shin = np.clip(2.0 / np.maximum(rough, 0.04) ** 4 - 2, 4, 3000)
        fr = f0 + (1 - f0) * ((1 - vh) ** 5)[:, None]
        sp = (nh ** shin) * (shin + 8) / (8 * math.pi) * np.clip(ndl, 0, 1) * s
        spec += np.minimum(sp, 60)[:, None] * col * fr * spec_lvl * 2
    hemi = (0.5 + 0.5 * ny)[:, None]
    amb = (np.array([0.80, 0.78, 0.76], F) * hemi + np.array([0.45, 0.40, 0.34], F) * (1 - hemi)) * 0.55
    diff += amb * ao[:, None]

    # environment reflection
    rx_, ry_, rz_ = 2 * nv * nx - vx, 2 * nv * ny - vy, 2 * nv * nz - vz
    env = studio_env(rx_, ry_, rz_, rough, lights)
    fe = f0 + (1 - f0) * ((1 - nv) ** 5)[:, None] * (1 - rough[:, None]) ** 2
    refl = env * fe * (0.55 + 0.45 * ao[:, None])
    color = albedo * diff * (1 - metal) + spec + refl * (metal + (1 - metal) * spec_lvl)
    # clear coat (lacquer, enamel): sharp reflection of the soft boxes
    if (cc > 0).any():
        env_c = studio_env(rx_, ry_, rz_, np.full_like(rough, 0.06), lights)
        fc = (0.04 + 0.96 * (1 - nv) ** 5)[:, None]
        color += cc * env_c * fc * (0.5 + 0.5 * sh[:, None]) * 0.9
    color += albedo * sss * (0.35 + 0.65 * np.clip(-ndl_k * 0.5 + 0.5, 0, 1))[:, None] * 0.6
    color += emit
    return color


# ----------------------------------------------------------------------------------------------- render
def render(scene, size=1024, ss=2, cam=None, mats=MATERIALS, fit=0.80, shadow=0.13, contact=0.10, lights=LIGHTS):
    cam = cam or Camera(scene.center)
    # auto-framing: the object fills `fit` of the frame and is centred
    for _ in range(3):
        n = 128
        ro = cam.eye
        rd = cam.rays(n)
        ok, t0, t1 = sphere_hit(ro, rd, scene.center, scene.radius)
        idx = np.nonzero(ok)[0]
        pa = 2 * cam.tan / n
        _, hit, _, _ = march(scene, ro, rd, t0, t1, idx, pa, steps=160)
        m = hit.reshape(n, n)
        if not m.any():
            raise RuntimeError("nothing visible")
        ys, xs = np.nonzero(m)
        x0, x1 = xs.min() / n * 2 - 1, (xs.max() + 1) / n * 2 - 1
        y0, y1 = 1 - (ys.max() + 1) / n * 2, 1 - ys.min() / n * 2
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        ext = max(x1 - x0, y1 - y0) / 2
        cam.target = cam.target + (cam.r * cx + cam.u * cy) * cam.tan * cam.dist
        cam.update()
        cam.fov = math.degrees(2 * math.atan(cam.tan * ext / fit))
        cam.update()

    N = size * ss
    ro = cam.eye
    rd = cam.rays(N)
    pa = 2 * cam.tan / N
    ok, t0, t1 = sphere_hit(ro, rd, scene.center, scene.radius)
    idx = np.nonzero(ok)[0]
    t, hit, minr, tmin = march(scene, ro, rd, t0, t1, idx, pa)
    cov = np.zeros(N * N, F)
    cov[hit] = 1.0
    edge = (~hit) & ok & (minr < 0.5 * pa)
    cov[edge] = np.clip(0.5 - minr[edge] / pa, 0, 1)

    # shading points: hits, and for silhouette pixels the nearest surface point
    sel = np.nonzero(hit | (edge & (cov > 0)))[0]
    tt = np.where(hit[sel], t[sel], tmin[sel])
    px, py, pz = ro[0] + rd[sel, 0] * tt, ro[1] + rd[sel, 1] * tt, ro[2] + rd[sel, 2] * tt
    nx, ny, nz = normals(scene, px, py, pz)
    d, mid = scene.dist_mat(px, py, pz)
    names = list(mats.keys())
    mid = np.array([names.index(p.mat) for p in scene.parts])[mid]      # part index -> material index
    px, py, pz = px - nx * d, py - ny * d, pz - nz * d
    vx, vy, vz = -rd[sel, 0], -rd[sel, 1], -rd[sel, 2]
    L = {k: (cam.to_world(v[0]), v[1], v[2]) for k, v in lights.items()}
    col = shade(scene, mats, px, py, pz, nx, ny, nz, vx, vy, vz, mid, L)
    rgb = np.zeros((N * N, 3), F)
    rgb[sel] = aces(col * 0.92)
    rgb = lin_to_srgb(rgb)

    # very faint ground shadow on the white background
    gy = scene.ground
    sh_alpha = np.zeros(N * N, F)
    down = rd[:, 1] < -1e-4
    tg = np.where(down, (gy - ro[1]) / np.where(down, rd[:, 1], -1), -1)
    gx, gz = ro[0] + rd[:, 0] * tg, ro[2] + rd[:, 2] * tg
    near = down & (np.sqrt((gx - scene.center[0]) ** 2 + (gz - scene.center[2]) ** 2) < scene.radius * 1.6) & (cov < 1)
    gi = np.nonzero(near)[0]
    if gi.size:
        Lk = L["key"][0]
        gyv = np.full(gi.size, gy + 0.002, F)
        s = soft_shadow(scene, gx[gi], gyv, gz[gi], Lk, k=4.0, steps=110, tmax=5, hmax=0.07)
        d0 = scene.dist(gx[gi], gyv, gz[gi])
        cont = np.exp(-np.maximum(d0, 0) / 0.18)
        sh_alpha[gi] = np.clip(shadow * (1 - s) + contact * cont, 0, 0.32)
        # fade the shadow out well before the frame, so the background is pure white at the edges
        q = (np.arange(N, dtype=F) + 0.5) / N * 2 - 1
        qx, qy = np.meshgrid(q, q)
        edge = np.maximum(np.abs(qx), np.abs(qy)).reshape(-1)
        t = np.clip((edge - 0.80) / (0.95 - 0.80), 0, 1)
        sh_alpha *= 1 - t * t * (3 - 2 * t)
        # a little dither keeps the very light gradient free of steps after 8-bit quantisation
        sh_alpha = np.clip(sh_alpha + (np.random.default_rng(7).random(sh_alpha.shape).astype(F) - 0.5) * 0.004 * (sh_alpha > 0.003), 0, 1)

    a_obj = cov
    a_all = a_obj + (1 - a_obj) * sh_alpha
    white = (rgb * a_obj[:, None] + (1 - a_obj)[:, None] * (1 - sh_alpha)[:, None])
    prem = rgb * a_obj[:, None]                    # shadow colour is black
    rgba = np.zeros((N * N, 4), F)
    rgba[:, :3] = np.where(a_all[:, None] > 1e-6, prem / np.maximum(a_all[:, None], 1e-6), 0)
    rgba[:, 3] = a_all
    return white.reshape(N, N, 3), rgba.reshape(N, N, 4)
