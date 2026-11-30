"""Generates the statement diagrams (language-neutral) into src/main/resources/view/assets/.

They are shipped with the viewer assets: CodinGame hosts every asset at
https://cdn-games.codingame.com/community/<prefix>/<sha256>.png, and the statements link to that URL
(tools/gen_statements.py computes the hash). Rendering uses headless Chrome through playwright.
"""
import asyncio, math, os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, 'src/main/resources/view/assets')

BG = '#1d2329'
GRID = '#2a323a'
TXT = '#e8eef3'
DIM = '#8b98a5'
RED = '#e8334a'
BLUE = '#2f8fe0'
GREEN = '#5ad16a'
CROSS = '#ff6b6b'
FONT = "font-family='Segoe UI, Helvetica, Arial, sans-serif'"


def tank(x, y, body, turret, color, scale=1.0):
    """Top-down tank, body/turret angles in degrees (0 = east, 90 = south)."""
    s = scale
    return f"""
  <g transform='translate({x},{y}) rotate({body})'>
    <rect x='{-19*s}' y='{-17*s}' width='{38*s}' height='{8*s}' rx='{2*s}' fill='#3c4248'/>
    <rect x='{-19*s}' y='{9*s}' width='{38*s}' height='{8*s}' rx='{2*s}' fill='#3c4248'/>
    <rect x='{-16*s}' y='{-11*s}' width='{32*s}' height='{22*s}' rx='{3*s}' fill='{color}'/>
  </g>
  <g transform='translate({x},{y}) rotate({turret})'>
    <rect x='0' y='{-2.6*s}' width='{24*s}' height='{5.2*s}' rx='{1.5*s}' fill='#c9ced3'/>
    <circle r='{8.5*s}' fill='{color}' stroke='#0006' stroke-width='{1.2*s}'/>
  </g>"""


def arrow(x1, y1, x2, y2, color, width=2.2, head=9):
    a = math.atan2(y2 - y1, x2 - x1)
    hx1 = x2 - head * math.cos(a - 0.45); hy1 = y2 - head * math.sin(a - 0.45)
    hx2 = x2 - head * math.cos(a + 0.45); hy2 = y2 - head * math.sin(a + 0.45)
    return (f"<line x1='{x1}' y1='{y1}' x2='{x2 - 4*math.cos(a)}' y2='{y2 - 4*math.sin(a)}' stroke='{color}' stroke-width='{width}'/>"
            f"<polygon points='{x2},{y2} {hx1},{hy1} {hx2},{hy2}' fill='{color}'/>")


def text(x, y, s, size=15, color=TXT, anchor='middle', weight='normal'):
    return f"<text x='{x}' y='{y}' {FONT} font-size='{size}' fill='{color}' text-anchor='{anchor}' font-weight='{weight}' dominant-baseline='middle'>{s}</text>"


def check(x, y):
    return (f"<circle cx='{x}' cy='{y}' r='10' fill='{GREEN}'/>"
            f"<polyline points='{x-5},{y} {x-1.5},{y+4} {x+5.5},{y-4}' fill='none' stroke='{BG}' stroke-width='2.6' stroke-linecap='round' stroke-linejoin='round'/>")


def cross(x, y):
    return (f"<circle cx='{x}' cy='{y}' r='10' fill='{CROSS}'/>"
            f"<path d='M{x-4.5},{y-4.5} L{x+4.5},{y+4.5} M{x+4.5},{y-4.5} L{x-4.5},{y+4.5}' stroke='{BG}' stroke-width='2.6' stroke-linecap='round'/>")


def frame(w, h, body):
    grid = ''.join(f"<line x1='{x}' y1='0' x2='{x}' y2='{h}' stroke='{GRID}' stroke-width='1'/>" for x in range(40, w, 40))
    grid += ''.join(f"<line x1='0' y1='{y}' x2='{w}' y2='{y}' stroke='{GRID}' stroke-width='1'/>" for y in range(40, h, 40))
    return (f"<svg xmlns='http://www.w3.org/2000/svg' width='{w}' height='{h}' viewBox='0 0 {w} {h}'>"
            f"<rect width='{w}' height='{h}' rx='10' fill='{BG}'/>{grid}{body}</svg>")


def angles_svg():
    w, h = 640, 290
    b = ''
    # left: coordinate system of the arena
    ox, oy = 50, 50
    b += f"<rect x='{ox}' y='{oy}' width='220' height='190' fill='none' stroke='#5b6670' stroke-width='2' stroke-dasharray='6 5'/>"
    b += f"<circle cx='{ox}' cy='{oy}' r='4' fill='{TXT}'/>" + text(ox, oy - 20, '(0, 0)', 15)
    b += arrow(ox, oy, ox + 180, oy, TXT) + text(ox + 196, oy, 'x', 17, weight='bold')
    b += arrow(ox, oy, ox, oy + 160, TXT) + text(ox, oy + 178, 'y', 17, weight='bold')
    b += text(ox + 220, oy + 210, '(1600, 900)', 14, DIM, 'end')
    b += f"<circle cx='{ox + 220}' cy='{oy + 190}' r='3.5' fill='{DIM}'/>"
    # right: compass around a tank
    cx, cy, r = 470, 145, 92
    b += f"<circle cx='{cx}' cy='{cy}' r='{r}' fill='none' stroke='#3a444e' stroke-width='1.5'/>"
    for ang, label, dx, dy in ((0, '0°', 26, 0), (90, '90°', 0, 18), (180, '180°', -30, 0), (270, '270°', 0, -18)):
        ex, ey = cx + r * math.cos(math.radians(ang)), cy + r * math.sin(math.radians(ang))
        b += arrow(cx + 34 * math.cos(math.radians(ang)), cy + 34 * math.sin(math.radians(ang)), ex, ey, DIM if ang else TXT, 1.8, 8)
        b += text(ex + dx, ey + dy, label, 15, TXT if ang in (0, 90) else DIM, weight='bold' if ang in (0, 90) else 'normal')
    # clockwise arrow: positive angles
    a0, a1, rr = -165, -118, 62
    p0 = (cx + rr * math.cos(math.radians(a0)), cy + rr * math.sin(math.radians(a0)))
    p1 = (cx + rr * math.cos(math.radians(a1)), cy + rr * math.sin(math.radians(a1)))
    b += f"<path d='M{p0[0]:.1f},{p0[1]:.1f} A{rr},{rr} 0 0 1 {p1[0]:.1f},{p1[1]:.1f}' fill='none' stroke='{GREEN}' stroke-width='2.6'/>"
    t = math.radians(a1)
    tx, ty = -math.sin(t), math.cos(t)  # tangent, clockwise
    b += f"<polygon points='{p1[0]+tx*9:.1f},{p1[1]+ty*9:.1f} {p1[0]-ty*6:.1f},{p1[1]+tx*6:.1f} {p1[0]+ty*6:.1f},{p1[1]-tx*6:.1f}' fill='{GREEN}'/>"
    b += text(cx + 74 * math.cos(math.radians(-125)), cy + 74 * math.sin(math.radians(-125)) - 4, '+', 20, GREEN, weight='bold')
    b += tank(cx, cy, 0, 0, RED, 1.15)
    return frame(w, h, b)


def radar_svg():
    w, h = 640, 330
    b = ''
    mx, my = 175, 165          # our tank
    turret = -8
    k = 0.42                   # px per world unit
    disc = 300 * k
    # cone (60°), long rays
    L = 560
    a1, a2 = math.radians(turret - 30), math.radians(turret + 30)
    b += f"<polygon points='{mx},{my} {mx + L*math.cos(a1):.1f},{my + L*math.sin(a1):.1f} {mx + L*math.cos(a2):.1f},{my + L*math.sin(a2):.1f}' fill='{RED}' fill-opacity='0.13' stroke='{RED}' stroke-opacity='0.55' stroke-width='1.5'/>"
    b += f"<circle cx='{mx}' cy='{my}' r='{disc:.1f}' fill='{RED}' fill-opacity='0.10' stroke='{RED}' stroke-opacity='0.35' stroke-width='1.2' stroke-dasharray='5 4'/>"
    # obstacle and its shadow (part of the cone that is hidden)
    ox, oy, ow, oh = 352, 40, 34, 96
    b += f"<rect x='{ox}' y='{oy}' width='{ow}' height='{oh}' rx='3' fill='#7b6f5f' stroke='#4b4238' stroke-width='2'/>"
    # labels: 30° arc, 300 radius
    ra = 70
    p1 = (mx + ra * math.cos(math.radians(turret)), my + ra * math.sin(math.radians(turret)))
    p2 = (mx + ra * math.cos(a2), my + ra * math.sin(a2))
    b += f"<line x1='{mx}' y1='{my}' x2='{mx + 250*math.cos(math.radians(turret)):.1f}' y2='{my + 250*math.sin(math.radians(turret)):.1f}' stroke='{TXT}' stroke-opacity='0.5' stroke-width='1.2' stroke-dasharray='3 4'/>"
    b += f"<path d='M{p1[0]:.1f},{p1[1]:.1f} A{ra},{ra} 0 0 1 {p2[0]:.1f},{p2[1]:.1f}' fill='none' stroke='{TXT}' stroke-width='1.5'/>"
    mid = math.radians(turret + 15)
    b += text(mx + (ra + 20) * math.cos(mid), my + (ra + 20) * math.sin(mid), '30°', 14)
    rad = math.radians(200)
    b += f"<line x1='{mx}' y1='{my}' x2='{mx + disc*math.cos(rad):.1f}' y2='{my + disc*math.sin(rad):.1f}' stroke='{TXT}' stroke-width='1.5'/>"
    b += text(mx + disc * 0.55 * math.cos(rad), my + disc * 0.55 * math.sin(rad) - 13, '300', 14)
    # enemies
    enemies = [
        (520, 150, 200, True, 'cone'),      # far in the cone, visible
        (110, 230, 30, True, 'disc'),       # behind, inside 300: visible
        (470, 70, 160, False, 'wall'),      # in the cone but behind the obstacle
        (290, 300, 250, False, 'out'),      # outside both
    ]
    for ex, ey, ang, ok, kind in enemies:
        if kind == 'wall':
            b += f"<line x1='{mx}' y1='{my}' x2='{ex}' y2='{ey}' stroke='{CROSS}' stroke-width='1.6' stroke-dasharray='5 4'/>"
        if kind == 'cone':
            b += f"<line x1='{mx}' y1='{my}' x2='{ex}' y2='{ey}' stroke='{GREEN}' stroke-width='1.4' stroke-opacity='0.8' stroke-dasharray='5 4'/>"
    for ex, ey, ang, ok, kind in enemies:
        b += tank(ex, ey, ang, ang + 20, BLUE, 0.9)
        b += check(ex + 24, ey - 22) if ok else cross(ex + 24, ey - 22)
    b += tank(mx, my, -20, turret, RED, 1.0)
    return frame(w, h, b)


async def render(svgs):
    from playwright.async_api import async_playwright
    async with async_playwright() as p:
        br = await p.chromium.launch(executable_path='/usr/bin/google-chrome', args=['--no-sandbox'])
        for name, svg in svgs:
            w = int(svg.split("width='")[1].split("'")[0]); h = int(svg.split("height='")[1].split("'")[0])
            pg = await br.new_page(viewport={'width': w, 'height': h}, device_scale_factor=2)
            await pg.set_content(f"<html><body style='margin:0;background:transparent'>{svg}</body></html>")
            await pg.screenshot(path=os.path.join(OUT, name), omit_background=True, clip={'x': 0, 'y': 0, 'width': w, 'height': h})
            await pg.close()
        await br.close()


if __name__ == '__main__':
    asyncio.run(render([('diagram_angles.png', angles_svg()), ('diagram_radar.png', radar_svg())]))
    print('ok')
