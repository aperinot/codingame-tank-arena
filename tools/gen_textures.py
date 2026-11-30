"""Generates the viewer textures (all original, procedural, seamless where tiled).

Run from the project root:  python3 tools/gen_textures.py
Output: src/main/resources/view/assets/*.png
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

OUT = 'src/main/resources/view/assets'
rng = np.random.default_rng(2026)


def periodic_noise(size, scale, octaves=4):
    """Tileable fractal noise in [0,1] built in the frequency domain (periodic by construction)."""
    h, w = size
    total = np.zeros((h, w))
    amp = 1.0
    for o in range(octaves):
        white = rng.standard_normal((h, w))
        fy = np.fft.fftfreq(h)[:, None]
        fx = np.fft.fftfreq(w)[None, :]
        f = np.sqrt(fx * fx + fy * fy)
        cutoff = scale * (2 ** o) / max(h, w)
        filt = np.exp(-(f / (cutoff + 1e-9)) ** 2)
        layer = np.real(np.fft.ifft2(np.fft.fft2(white) * filt))
        layer = (layer - layer.min()) / (layer.max() - layer.min() + 1e-9)
        total += amp * layer
        amp *= 0.5
    total = (total - total.min()) / (total.max() - total.min())
    return total


def to_img(arr):
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8))


def floor():
    """Riveted steel deck plates, 256x256, seamless."""
    S, P = 256, 128
    n = periodic_noise((S, S), 6)
    grime = periodic_noise((S, S), 3, 3)
    base = np.array([52, 60, 64], float)
    img = base[None, None, :] * (0.85 + 0.3 * n[..., None])
    img *= (0.8 + 0.3 * grime[..., None])
    # subtle diamond tread pattern
    yy, xx = np.mgrid[0:S, 0:S]
    tread = ((xx + yy) % 16 < 2) | ((xx - yy) % 16 < 2)
    img[tread] *= 1.08
    im = to_img(img)
    d = ImageDraw.Draw(im)
    for oy in range(0, S, P):
        for ox in range(0, S, P):
            # seams: dark line + light bevel
            d.line([(ox, oy), (ox + P - 1, oy)], fill=(22, 26, 28), width=2)
            d.line([(ox, oy), (ox, oy + P - 1)], fill=(22, 26, 28), width=2)
            d.line([(ox + 2, oy + 2), (ox + P - 2, oy + 2)], fill=(92, 102, 108), width=1)
            d.line([(ox + 2, oy + 2), (ox + 2, oy + P - 2)], fill=(92, 102, 108), width=1)
            for rx, ry in [(10, 10), (P - 11, 10), (10, P - 11), (P - 11, P - 11)]:
                cx, cy = ox + rx, oy + ry
                d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill=(30, 34, 36))
                d.ellipse([cx - 3, cy - 3, cx + 2, cy + 2], fill=(110, 120, 124))
    # a few scratches
    for _ in range(14):
        x0, y0 = rng.integers(8, S - 8, 2)
        ang = rng.uniform(0, np.pi)
        L = rng.integers(10, 40)
        x1 = int(np.clip(x0 + L * np.cos(ang), 4, S - 4))
        y1 = int(np.clip(y0 + L * np.sin(ang), 4, S - 4))
        d.line([(int(x0), int(y0)), (x1, y1)], fill=(80, 88, 92), width=1)
    im.save(os.path.join(OUT, 'floor.png'))


def ground():
    """Dark rocky dirt outside the arena, 256x256, seamless."""
    S = 256
    n = periodic_noise((S, S), 10, 5)
    big = periodic_noise((S, S), 2, 2)
    base = np.array([34, 30, 26], float)
    img = base[None, None, :] * (0.7 + 0.6 * n[..., None]) * (0.8 + 0.35 * big[..., None])
    pebbles = rng.random((S, S)) > 0.995
    img[pebbles] = [70, 64, 56]
    im = to_img(img).filter(ImageFilter.SMOOTH)
    im.save(os.path.join(OUT, 'ground.png'))


def hazard(horizontal=True):
    """Hazard-striped steel wall segment, tiles along its length."""
    L, T = 64, 20
    yy, xx = np.mgrid[0:T, 0:L]
    stripe = ((xx + yy) // 16) % 2 == 0
    img = np.where(stripe[..., None], np.array([214, 168, 32], float), np.array([30, 30, 32], float))
    wear = periodic_noise((T, L), 8, 3)
    img *= (0.75 + 0.35 * wear[..., None])
    scuffs = rng.random((T, L)) > 0.97
    img[scuffs] = img[scuffs] * 0.6 + 40
    # bevel: light top edge, dark bottom edge
    img[0:2] = img[0:2] * 0.6 + 90
    img[-3:] = img[-3:] * 0.45
    im = to_img(img)
    if not horizontal:
        im = im.transpose(Image.Transpose.ROTATE_90)
    im.save(os.path.join(OUT, 'wall_h.png' if horizontal else 'wall_v.png'))


def corner():
    S = 28
    n = periodic_noise((S, S), 6, 2)
    img = np.array([70, 76, 80], float)[None, None, :] * (0.8 + 0.4 * n[..., None])
    im = to_img(img)
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, S - 1, S - 1], outline=(20, 22, 24), width=2)
    d.line([(2, 2), (S - 3, 2)], fill=(130, 138, 142))
    d.ellipse([S // 2 - 5, S // 2 - 5, S // 2 + 5, S // 2 + 5], fill=(28, 30, 32))
    d.ellipse([S // 2 - 3, S // 2 - 3, S // 2 + 2, S // 2 + 2], fill=(140, 146, 150))
    im.save(os.path.join(OUT, 'corner.png'))


def scorch():
    """Blast mark decal with transparency, 128x128."""
    S = 128
    yy, xx = np.mgrid[0:S, 0:S]
    r = np.hypot(xx - S / 2, yy - S / 2) / (S / 2)
    n = periodic_noise((S, S), 10, 3)
    a = np.clip(1.15 - r - 0.45 * (n - 0.5) * 2 * r, 0, 1) ** 1.6
    rgba = np.zeros((S, S, 4))
    rgba[..., :3] = np.array([12, 10, 8])
    rgba[..., 3] = a * 210
    Image.fromarray(rgba.astype(np.uint8), 'RGBA').filter(ImageFilter.GaussianBlur(1.2)).save(os.path.join(OUT, 'scorch.png'))


def block():
    """Armored concrete block for obstacles, 80x80, seamless."""
    S = 80
    n = periodic_noise((S, S), 7, 4)
    base = np.array([88, 84, 74], float)
    img = base[None, None, :] * (0.7 + 0.45 * n[..., None])
    # embedded steel bands every 40 units, seamless
    yy, xx = np.mgrid[0:S, 0:S]
    bands = (yy % 40 < 3)
    img[bands] = img[bands] * 0.55
    pits = rng.random((S, S)) > 0.985
    img[pits] *= 0.6
    to_img(img).save(os.path.join(OUT, 'block.png'))


def repair():
    """Repair kit icon, 64x64 with transparency."""
    S = 64
    im = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([4, 8, S - 5, S - 5], radius=10, fill=(20, 60, 30, 255))
    d.rounded_rectangle([6, 10, S - 7, S - 7], radius=9, fill=(60, 170, 80, 255))
    d.rounded_rectangle([6, 10, S - 7, 24], radius=9, fill=(95, 205, 110, 255))
    d.rectangle([22, 2, 41, 9], outline=(20, 60, 30, 255), width=3)
    cx, cy = S // 2, 36
    d.rectangle([cx - 5, cy - 15, cx + 5, cy + 15], fill=(255, 255, 255, 255))
    d.rectangle([cx - 15, cy - 5, cx + 15, cy + 5], fill=(255, 255, 255, 255))
    im.save(os.path.join(OUT, 'repair.png'))


# ------------------------------------------------------------------ tank sprites
# Drawn at 4 px per world unit, then downsampled to 2 px per unit (anti-aliasing).
# Tinted parts are drawn in light grays: the viewer multiplies them by the team color.
SS = 4


def _canvas(w, h):
    return Image.new('RGBA', (int(w * SS), int(h * SS)), (0, 0, 0, 0))


def _down(im):
    return im.resize((im.width // 2, im.height // 2), Image.LANCZOS)


def _u(v):
    return int(round(v * SS))


TRACK_FRAMES = 4


def tank_tracks():
    """Tracks + wheels, untinted. Canvas 72x56 world units, tank facing +x.
    tank_tracks_<k>.png: the tread links shifted by k/TRACK_FRAMES of a link (animation frames)."""
    for k in range(TRACK_FRAMES):
        im = _canvas(72, 56)
        d = ImageDraw.Draw(im)
        for y0 in (0, 41):
            d.rounded_rectangle([_u(0), _u(y0), _u(72), _u(y0 + 15)], radius=_u(6), fill=(34, 35, 37, 255), outline=(10, 10, 12, 255), width=_u(1.2))
            off = 5.0 * k / TRACK_FRAMES
            x = -2 + off
            while x < 72:  # tread links (they move forward on the top run when the tank drives forward)
                if 1.5 < x < 70.5:
                    d.line([_u(x), _u(y0 + 1), _u(x), _u(y0 + 14)], fill=(16, 16, 18, 255), width=_u(1.3))
                    d.line([_u(x + 1.6), _u(y0 + 2), _u(x + 1.6), _u(y0 + 13)], fill=(52, 53, 56, 255), width=_u(0.6))
                x += 5
            for wx in range(9, 66, 11):  # road wheels
                d.ellipse([_u(wx - 4), _u(y0 + 3.5), _u(wx + 4), _u(y0 + 11.5)], fill=(78, 80, 84, 255), outline=(20, 20, 22, 255), width=_u(0.8))
                d.ellipse([_u(wx - 1.5), _u(y0 + 6), _u(wx + 1.5), _u(y0 + 9)], fill=(120, 122, 126, 255))
        _down(im).save(os.path.join(OUT, 'tank_tracks_%d.png' % k))


def tank_hull():
    """Hull, tinted. Light grays with a top-left light."""
    im = _canvas(72, 56)
    w, h = im.size
    # shaded body
    yy, xx = np.mgrid[0:h, 0:w]
    shade = 255 - 70 * ((xx / w) * 0.4 + (yy / h) * 0.6)
    body = Image.fromarray(np.dstack([shade, shade, shade, np.full_like(shade, 255)]).astype(np.uint8), 'RGBA')
    mask = Image.new('L', im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([_u(6), _u(10), _u(68), _u(46)], radius=_u(5), fill=255)
    im.paste(body, (0, 0), mask)
    d = ImageDraw.Draw(im)
    # front glacis (lighter) and rear engine deck (darker)
    d.rounded_rectangle([_u(52), _u(12), _u(66), _u(44)], radius=_u(3), fill=(250, 250, 250, 255), outline=(120, 120, 120, 255), width=_u(0.8))
    d.rectangle([_u(9), _u(14), _u(21), _u(42)], fill=(150, 150, 150, 255), outline=(95, 95, 95, 255), width=_u(0.8))
    for y in range(16, 41, 4):  # engine grille slats
        d.line([_u(11), _u(y), _u(19), _u(y)], fill=(80, 80, 80, 255), width=_u(1.2))
    # panel lines, rivets, headlights
    d.line([_u(24), _u(12), _u(24), _u(44)], fill=(130, 130, 130, 255), width=_u(0.7))
    d.line([_u(48), _u(12), _u(48), _u(44)], fill=(130, 130, 130, 255), width=_u(0.7))
    for x, y in ((27, 14), (45, 14), (27, 42), (45, 42)):
        d.ellipse([_u(x - 0.9), _u(y - 0.9), _u(x + 0.9), _u(y + 0.9)], fill=(110, 110, 110, 255))
    for y in (14, 42):
        d.ellipse([_u(63), _u(y - 2), _u(67), _u(y + 2)], fill=(255, 255, 230, 255), outline=(90, 90, 90, 255), width=_u(0.6))
    d.rounded_rectangle([_u(6), _u(10), _u(68), _u(46)], radius=_u(5), outline=(35, 35, 35, 255), width=_u(1.4))
    _down(im).save(os.path.join(OUT, 'tank_hull.png'))


def tank_turret():
    """Turret dome, tinted. Canvas 34x34 world units, centered."""
    im = _canvas(34, 34)
    w, h = im.size
    yy, xx = np.mgrid[0:h, 0:w]
    r = np.hypot(xx - w * 0.38, yy - h * 0.38) / (w * 0.6)
    shade = np.clip(255 - 90 * r, 150, 255)
    body = Image.fromarray(np.dstack([shade, shade, shade, np.full_like(shade, 255)]).astype(np.uint8), 'RGBA')
    mask = Image.new('L', im.size, 0)
    md = ImageDraw.Draw(mask)
    md.regular_polygon((_u(17), _u(17), _u(15)), n_sides=8, rotation=22.5, fill=255)
    im.paste(body, (0, 0), mask)
    d = ImageDraw.Draw(im)
    d.regular_polygon((_u(17), _u(17), _u(15)), n_sides=8, rotation=22.5, outline=(35, 35, 35, 255), width=_u(1.4))
    d.ellipse([_u(8), _u(13), _u(17), _u(22)], fill=(200, 200, 200, 255), outline=(70, 70, 70, 255), width=_u(0.9))  # hatch
    d.ellipse([_u(10.5), _u(15.5), _u(14.5), _u(19.5)], fill=(150, 150, 150, 255))
    d.rectangle([_u(20), _u(9), _u(24), _u(12)], fill=(90, 90, 90, 255))  # periscope
    _down(im).save(os.path.join(OUT, 'tank_turret.png'))


def tank_barrel():
    """Gun barrel, untinted. Canvas 48x12 world units; the left edge is the turret center."""
    im = _canvas(48, 12)
    d = ImageDraw.Draw(im)
    for i in range(_u(6)):
        t = i / _u(6)
        c = int(170 - 110 * t)
        d.line([_u(4), _u(3) + i, _u(40), _u(3) + i], fill=(c, c, c + 4, 255))
    d.rectangle([_u(4), _u(3), _u(40), _u(9)], outline=(15, 15, 17, 255), width=_u(0.9))
    d.rectangle([_u(38), _u(1), _u(46), _u(11)], fill=(55, 56, 60, 255), outline=(12, 12, 14, 255), width=_u(0.9))
    for x in (40.5, 43.5):  # muzzle brake slots
        d.rectangle([_u(x), _u(2.5), _u(x + 1.2), _u(9.5)], fill=(20, 20, 22, 255))
    _down(im).save(os.path.join(OUT, 'tank_barrel.png'))


def tank_marks():
    """White markings of the second tank of a team (untinted)."""
    im = _canvas(72, 56)
    d = ImageDraw.Draw(im)
    for x in (30, 37):
        d.rectangle([_u(x), _u(11), _u(x + 4), _u(45)], fill=(255, 255, 255, 235))
    _down(im).save(os.path.join(OUT, 'tank_marks.png'))
    # white hatch on the turret
    im = _canvas(34, 34)
    d = ImageDraw.Draw(im)
    d.ellipse([_u(8), _u(13), _u(17), _u(22)], fill=(255, 255, 255, 255), outline=(60, 60, 60, 255), width=_u(0.9))
    d.ellipse([_u(10.5), _u(15.5), _u(14.5), _u(19.5)], fill=(215, 215, 215, 255))
    _down(im).save(os.path.join(OUT, 'turret_marks.png'))
def tank_shadow():
    im = Image.new('RGBA', (_u(84), _u(68)), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([_u(6), _u(6), _u(78), _u(62)], radius=_u(10), fill=(0, 0, 0, 150))
    im = im.filter(ImageFilter.GaussianBlur(_u(3)))
    _down(im).save(os.path.join(OUT, 'tank_shadow.png'))


def shell():
    """Shell: a soft glow (tinted) and a hot core (untinted). Canvas 30x16 world units, flying towards +x."""
    w, h = _u(30), _u(16)
    yy, xx = np.mgrid[0:h, 0:w]
    # glow: elongated ellipse with a tail
    nx = (xx - w * 0.62) / (w * 0.40)
    ny = (yy - h * 0.5) / (h * 0.36)
    tail = np.where(nx < 0, nx * 0.55, nx)
    r = np.hypot(tail, ny)
    a = np.clip(1 - r, 0, 1) ** 0.9 * 255
    glow = np.dstack([np.full_like(a, 255)] * 3 + [a]).astype(np.uint8)
    _down(Image.fromarray(glow, 'RGBA')).save(os.path.join(OUT, 'shell_glow.png'))
    im = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([_u(13), _u(5), _u(25), _u(11)], radius=_u(3), fill=(255, 250, 225, 255))
    _down(im.filter(ImageFilter.GaussianBlur(_u(0.4)))).save(os.path.join(OUT, 'shell_core.png'))


# ------------------------------------------------------------------ final zone pad
# Circular landing pad drawn at the center of the arena (leagues with the safe zone): its hazard ring
# matches the final zone radius (120), so players see at once where the game will end.
PAD_R = 132          # world units, rim included
PAD_ZONE = 120       # final zone radius


def _pad_grid():
    n = 2 * PAD_R * SS
    yy, xx = np.mgrid[0:n, 0:n].astype(float)
    c = n / 2.0
    dx, dy = (xx - c) / SS, (yy - c) / SS
    return n, np.hypot(dx, dy), np.arctan2(dy, dx)


def center_pad():
    n, r, th = _pad_grid()
    img = np.zeros((n, n, 4), float)
    noise = periodic_noise((n, n), 10)
    # inner steel plate, a bit darker and bluer than the deck, lighter in the middle
    plate = np.array([44, 54, 62], float)[None, None, :] * (0.9 + 0.22 * noise[..., None])
    plate *= (1.08 - 0.18 * np.clip(r / 106, 0, 1))[..., None]
    inner = r <= 106
    img[inner, :3] = plate[inner]
    img[inner, 3] = 255
    # concentric grooves and radial seams
    for gr in (40, 72):
        m = np.abs(r - gr) < 0.6
        img[m, :3] = (20, 24, 28)
        m = np.abs(r - (gr + 0.9)) < 0.35
        img[m, :3] = (92, 106, 114)
    seams = (np.abs(((th + np.pi / 8) % (np.pi / 4)) - np.pi / 8) * r < 0.45) & (r > 40) & (r < 106)
    img[seams, :3] = (22, 26, 30)
    # hazard band (yellow / black chevrons) up to the final zone radius
    band = (r > 106) & (r <= PAD_ZONE)
    stripes = ((th / (2 * np.pi) * 36 + (r - 106) / 14 * 0.6) % 1.0) < 0.5
    yellow = np.array([226, 178, 44], float) * (0.85 + 0.25 * noise[..., None])
    dark = np.array([30, 30, 32], float)[None, None, :] * np.ones_like(yellow)
    col = np.where(stripes[..., None], yellow, dark)
    img[band, :3] = col[band]
    img[band, 3] = 255
    for lr in (106, PAD_ZONE):
        m = np.abs(r - lr) < 0.7
        img[m, :3] = (16, 18, 20)
        img[m, 3] = 255
    # beveled steel rim, lit from the top-left
    rim = (r > PAD_ZONE + 0.7) & (r <= 128)
    light = 0.5 + 0.5 * np.cos(th - (-3 * np.pi / 4))
    rimcol = np.array([70, 80, 86], float)[None, None, :] * (0.7 + 0.6 * light[..., None]) * (0.92 + 0.12 * noise[..., None])
    img[rim, :3] = rimcol[rim]
    img[rim, 3] = 255
    # soft shadow outside
    sh = (r > 128) & (r <= PAD_R)
    img[sh, :3] = 0
    img[sh, 3] = 110 * (1 - (r[sh] - 128) / (PAD_R - 128))
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGBA')
    d = ImageDraw.Draw(im)
    c = n / 2.0
    # rivets on the plate edge
    for k in range(24):
        a = 2 * np.pi * k / 24 + np.pi / 24
        x, y = c + 100 * SS * np.cos(a), c + 100 * SS * np.sin(a)
        d.ellipse([x - _u(2.2), y - _u(2.2), x + _u(2.2), y + _u(2.2)], fill=(24, 28, 32, 255))
        d.ellipse([x - _u(1.6), y - _u(1.6), x + _u(1.0), y + _u(1.0)], fill=(120, 132, 138, 255))
    # landing lights (dim when off; center_glow.png lights them up)
    for k in range(8):
        a = 2 * np.pi * k / 8
        x, y = c + 88 * SS * np.cos(a), c + 88 * SS * np.sin(a)
        d.ellipse([x - _u(4), y - _u(4), x + _u(4), y + _u(4)], fill=(18, 20, 22, 255))
        d.ellipse([x - _u(3), y - _u(3), x + _u(3), y + _u(3)], fill=(110, 72, 34, 255))
    # center emblem: a target
    for rr, w in ((22, 2.2), (12, 1.6)):
        d.ellipse([c - _u(rr), c - _u(rr), c + _u(rr), c + _u(rr)], outline=(170, 182, 188, 200), width=_u(w))
    for k in range(4):
        a = np.pi / 2 * k
        x0, y0 = c + _u(26) * np.cos(a), c + _u(26) * np.sin(a)
        x1, y1 = c + _u(34) * np.cos(a), c + _u(34) * np.sin(a)
        d.line([(x0, y0), (x1, y1)], fill=(170, 182, 188, 200), width=_u(2.2))
    d.ellipse([c - _u(3), c - _u(3), c + _u(3), c + _u(3)], fill=(226, 178, 44, 255))
    _down(im).save(os.path.join(OUT, 'center_pad.png'))

    # glow layer, faded in by the viewer while the zone shrinks
    g = np.zeros((n, n, 4), float)
    g[..., :3] = (255, 176, 64)
    halo = np.zeros((n, n))
    for k in range(8):
        a = 2 * np.pi * k / 8
        lx, ly = 88 * np.cos(a), 88 * np.sin(a)
        dd = np.hypot(r * np.cos(th) - lx, r * np.sin(th) - ly)
        halo = np.maximum(halo, np.exp(-(dd / 7.0) ** 2))
        core = dd < 2.6
        g[core, :3] = (255, 236, 190)
    ring = np.exp(-((r - 113) / 6.0) ** 2) * 0.55
    g[..., 3] = 255 * np.clip(np.maximum(halo, ring), 0, 1)
    _down(Image.fromarray(np.clip(g, 0, 255).astype(np.uint8), 'RGBA')).save(os.path.join(OUT, 'center_glow.png'))


if __name__ == '__main__':
    tank_tracks()
    tank_hull()
    tank_turret()
    tank_barrel()
    tank_marks()
    tank_shadow()
    shell()
    block()
    repair()
    os.makedirs(OUT, exist_ok=True)
    floor()
    ground()
    hazard(True)
    hazard(False)
    corner()
    scorch()
    center_pad()
    print('ok')
