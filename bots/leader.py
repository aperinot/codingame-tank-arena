import math, random
random.seed(3)
W, H = map(int, input().split())
tpp = int(input())
[input() for _ in range(int(input()))]
prev = None; strafe = 1; turn = 0
while True:
    turn += 1
    me = enemy = None
    bullets = []
    for _ in range(int(input())):
        p = input().split()
        if p[1] in ('REPAIR', 'ZONE'): continue
        if p[1] == 'SHELL':
            if p[2] == '0': bullets.append(tuple(map(int, (p[3], p[4], p[5]))))
            continue
        t = tuple(map(int, (p[3], p[4], p[5], p[6], p[7], p[8])))
        if p[2] == '1':
            if me is None and t[4] > 0: me = t
        elif t[4] > 0: enemy = t
    mx, my = me[0], me[1]
    cmd = []
    if enemy:
        ex, ey = enemy[0], enemy[1]
        vx = vy = 0
        if prev and prev[2] == turn - 1: vx, vy = ex - prev[0], ey - prev[1]
        prev = (ex, ey, turn)
        ax, ay = ex, ey
        for _ in range(5):
            d = math.hypot(ax - mx, ay - my); tt = max(0, d - 40) / 100
            ax, ay = ex + vx * tt, ey + vy * tt
        cmd.append('AIM %d %d' % (ax, ay))
        want = math.degrees(math.atan2(ay - my, ax - mx))
        if me[5] == 0 and abs((want - me[3] + 180) % 360 - 180) < 4: cmd.append('FIRE')
        dx, dy = mx - ex, my - ey; d = math.hypot(dx, dy) or 1
        px, py = -dy / d * strafe, dx / d * strafe
        k = 0.5 if d > 600 else (-0.5 if d < 350 else 0)
        tx, ty = mx + (px - dx / d * k) * 150, my + (py - dy / d * k) * 150
        if tx < 80 or tx > W - 80 or ty < 80 or ty > H - 80 or random.random() < 0.04: strafe = -strafe
        cmd.append('MOVE %d %d' % (min(W - 40, max(40, tx)), min(H - 40, max(40, ty))))
    else:
        a = math.radians(me[3] + 15)
        cmd.append('AIM %d %d;MOVE 800 450' % (mx + 1000 * math.cos(a), my + 1000 * math.sin(a)))
    for _ in range(tpp): print(';'.join(cmd))
