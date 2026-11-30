import sys
import math
import random

# Wood 1 boss: sweeps its radar, remembers where it last saw you,
# leads its shots and strafes around you.
BULLET_SPEED = int(__import__('os').environ.get('TA_BULLET_SPEED', 100))
random.seed(11)
width, height = [int(i) for i in input().split()]
tanks_per_player = int(input())
obstacles = [input() for _ in range(int(input()))]
last_seen = None      # (x, y, vx, vy, turn)
prev = None
turn = 0
strafe = 1
wander = (width // 2, height // 2)
sweep_dir = 1

def clamp(v, lo, hi):
    return max(lo, min(hi, v))

while True:
    turn += 1
    me = None
    enemy = None
    for _ in range(int(input())):
        parts = input().split()
        if parts[1] != 'TANK':
            continue
        t = dict(x=int(parts[3]), y=int(parts[4]), angle=int(parts[5]), turret=int(parts[6]), cooldown=int(parts[8]))
        if parts[2] == '1':
            me = t
        elif int(parts[7]) > 0:
            enemy = t

    if enemy:
        vx = vy = 0
        if prev and prev[4] == turn - 1:
            vx, vy = enemy['x'] - prev[0], enemy['y'] - prev[1]
        last_seen = (enemy['x'], enemy['y'], vx, vy, turn)
        prev = last_seen
    cmd = []

    if last_seen and turn - last_seen[4] < 8:
        ex, ey, vx, vy, seen = last_seen
        age = turn - seen
        ex += vx * age
        ey += vy * age
        # lead the target
        aimx, aimy = ex, ey
        for _ in range(4):
            d = math.hypot(aimx - me['x'], aimy - me['y'])
            tt = max(0, d - 40) / BULLET_SPEED
            aimx, aimy = ex + vx * tt, ey + vy * tt
        cmd.append('AIM %d %d' % (aimx, aimy))
        wanted = math.degrees(math.atan2(aimy - me['y'], aimx - me['x']))
        diff = abs((wanted - me['turret'] + 180) % 360 - 180)
        if me['cooldown'] == 0 and diff < 5 and age == 0:
            cmd.append('FIRE')
        # strafe: move perpendicular to the enemy, keep a medium distance
        dx, dy = me['x'] - ex, me['y'] - ey
        d = math.hypot(dx, dy) or 1
        px, py = -dy / d * strafe, dx / d * strafe
        k = 0.6 if d > 500 else (-0.6 if d < 300 else 0)
        mx = me['x'] + (px - dx / d * k) * 150
        my = me['y'] + (py - dy / d * k) * 150
        if mx < 80 or mx > width - 80 or my < 80 or my > height - 80 or random.random() < 0.03:
            strafe = -strafe
        cmd.append('MOVE %d %d' % (clamp(mx, 40, width - 40), clamp(my, 40, height - 40)))
    else:
        if last_seen:
            # search around the last known bearing
            base = math.degrees(math.atan2(last_seen[1] - me['y'], last_seen[0] - me['x']))
            off = (me['turret'] - base + 180) % 360 - 180
            if off > 50: sweep_dir = -1
            if off < -50: sweep_dir = 1
            if turn - last_seen[4] > 30:
                last_seen = None
        a = math.radians(me['turret'] + 15 * sweep_dir)
        cmd.append('AIM %d %d' % (me['x'] + 1000 * math.cos(a), me['y'] + 1000 * math.sin(a)))
        if math.hypot(wander[0] - me['x'], wander[1] - me['y']) < 60:
            wander = (random.randint(200, width - 200), random.randint(150, height - 150))
        cmd.append('MOVE %d %d' % wander)
    out = ';'.join(cmd)
    for _ in range(tanks_per_player):
        print(out)
