import sys
import math
import random

# Obstacle-aware bot used for the Bronze and Silver bosses (CFG is replaced per league).
CFG = dict(lead=True, dodge=True, kits=False, focus=False, wanted_range=450)  # Bronze boss

random.seed(5)
R = 30
BULLET_SPEED = int(__import__('os').environ.get('TA_BULLET_SPEED', 100))
W, H = [int(i) for i in input().split()]
TANKS_PER_PLAYER = int(input())
OBS = [tuple(int(j) for j in input().split()) for _ in range(int(input()))]


def seg_rect(ax, ay, bx, by, r):
    x, y, w, h = r
    dx, dy = bx - ax, by - ay
    t0, t1 = 0.0, 1.0
    for p, q in ((-dx, ax - x), (dx, x + w - ax), (-dy, ay - y), (dy, y + h - ay)):
        if p == 0:
            if q < 0:
                return -1
        else:
            t = q / p
            if p < 0:
                if t > t1:
                    return -1
                t0 = max(t0, t)
            else:
                if t < t0:
                    return -1
                t1 = min(t1, t)
    return t0


def los(ax, ay, bx, by):
    return all(seg_rect(ax, ay, bx, by, r) < 0 for r in OBS)


def dist_rect(px, py, r):
    x, y, w, h = r
    dx = max(x - px, 0, px - (x + w))
    dy = max(y - py, 0, py - (y + h))
    return math.hypot(dx, dy)


def free(px, py, margin=4):
    if px < R or py < R or px > W - R or py > H - R:
        return False
    return all(dist_rect(px, py, r) >= R + margin for r in OBS)


def path_free(ax, ay, bx, by):
    d = math.hypot(bx - ax, by - ay)
    n = max(1, int(d / 20))
    for i in range(1, n + 1):
        if not free(ax + (bx - ax) * i / n, ay + (by - ay) * i / n):
            return False
    return True


def angle_diff(a, b):
    return abs((a - b + 180) % 360 - 180)


memory = {}       # enemy id -> [x, y, vx, vy, seen_turn, health]
waypoint = {}     # tank id -> exploration goal
history = {}      # tank id -> recent positions
sweep_dir = {}
my_ids = None
turn = 0

while True:
    turn += 1
    mine, bullets, kits = [], [], []
    zone = None
    seen = {}
    for _ in range(int(input())):
        p = input().split()
        eid, kind, owner = int(p[0]), p[1], int(p[2])
        x, y, a, ta, hp, cd = (int(v) for v in p[3:])
        if kind == 'TANK':
            t = dict(id=eid, x=x, y=y, angle=a, turret=ta, health=hp, cooldown=cd)
            if owner == 1:
                if hp > 0:
                    mine.append(t)
            elif hp > 0:
                seen[eid] = t
            else:
                memory.pop(eid, None)  # destroyed enemy tank (always listed with health 0)
        elif kind == 'SHELL':
            bullets.append((x, y, a, owner))
        elif kind == 'REPAIR':
            kits.append((x, y, cd))
        elif kind == 'ZONE':
            zone = (x, y, hp, cd)
    if my_ids is None:
        my_ids = [t['id'] for t in mine]

    for eid, e in seen.items():
        old = memory.get(eid)
        vx = vy = 0
        if old and old[4] == turn - 1:
            vx, vy = e['x'] - old[0], e['y'] - old[1]
        memory[eid] = [e['x'], e['y'], vx, vy, turn, e['health']]
    for eid in list(memory):
        m = memory[eid]
        age = turn - m[4]
        if age > 25:
            del memory[eid]
            continue
        if age > 0:
            # we should see it if it were still there: forget it
            for t in mine:
                if math.hypot(t['x'] - m[0], t['y'] - m[1]) < 250 and los(t['x'], t['y'], m[0], m[1]):
                    del memory[eid]
                    break

    enemy_bullets = [b for b in bullets if b[3] == 0]

    def zone_radius_ahead(k):
        """Safe radius k turns from now (the zone shrinks by about 13.3 per turn once started)."""
        if zone is None:
            return 10 ** 9
        zx, zy, r, cd = zone
        shrinking_turns = max(0, k - cd)
        return max(120, r - 13.4 * shrinking_turns)
    orders = {}
    for t in mine:
        tx, ty = t['x'], t['y']
        cmd = []
        # ---------------- target
        target = None
        best = None
        for eid, m in memory.items():
            age = turn - m[4]
            ex, ey = m[0] + m[2] * age, m[1] + m[3] * age
            d = math.hypot(ex - tx, ey - ty)
            score = d + (m[5] * 3 if CFG['focus'] else 0) + age * 40
            if age == 0 and los(tx, ty, ex, ey):
                score -= 300
            if best is None or score < best:
                best, target = score, (eid, ex, ey, m[2], m[3], age)

        if target:
            eid, ex, ey, vx, vy, age = target
            ax, ay = ex, ey
            if CFG['lead']:
                for _ in range(5):
                    d = max(0, math.hypot(ax - tx, ay - ty) - 40)
                    k = d / BULLET_SPEED
                    ax, ay = ex + vx * k, ey + vy * k
            cmd.append('AIM %d %d' % (ax, ay))
            want = math.degrees(math.atan2(ay - ty, ax - tx))
            d = math.hypot(ax - tx, ay - ty) or 1
            tol = max(2.0, math.degrees(math.atan2(R * 0.8, d)))
            if t['cooldown'] == 0 and age == 0 and angle_diff(want, t['turret']) <= tol and los(tx, ty, ax, ay):
                cmd.append('FIRE')
            goal = (ex, ey)
        else:
            dir_ = sweep_dir.get(t['id'], 1 if t['id'] % 2 == 0 else -1)
            a = math.radians(t['turret'] + 15 * dir_)
            cmd.append('AIM %d %d' % (tx + 1000 * math.cos(a), ty + 1000 * math.sin(a)))
            wp = waypoint.get(t['id'])
            hist = history.get(t['id'], [])
            stuck = len(hist) >= 8 and math.hypot(hist[-8][0] - tx, hist[-8][1] - ty) < 25
            if wp is None:
                wp = (W - tx, H - ty)  # the enemy started at the mirror of our spawn
            zr = zone_radius_ahead(8) - 40
            out_of_zone = zone is not None and math.hypot(wp[0] - zone[0], wp[1] - zone[1]) > zr
            if math.hypot(wp[0] - tx, wp[1] - ty) < 100 or stuck or out_of_zone:
                for _ in range(80):
                    cand = (random.randint(100, W - 100), random.randint(100, H - 100))
                    if zone is not None and math.hypot(cand[0] - zone[0], cand[1] - zone[1]) > max(60, zr * 0.8):
                        continue
                    if free(*cand):
                        wp = cand
                        break
                history[t['id']] = []
            waypoint[t['id']] = wp
            goal = wp

        # ---------------- movement
        kit_goal = None
        if CFG['kits'] and kits and t['health'] <= 60:
            kx, ky, kcd = min(kits, key=lambda k: math.hypot(k[0] - tx, k[1] - ty))
            dk = math.hypot(kx - tx, ky - ty)
            eta = dk / 20
            safe = zone is None or math.hypot(kx - zone[0], ky - zone[1]) < zone_radius_ahead(int(eta) + 2) - 30
            # only if we get there first and it is not a trap outside the zone
            closer = all(math.hypot(kx - m[0], ky - m[1]) > dk for m in memory.values())
            if kcd <= eta + 2 and safe and closer and dk < 600:
                kit_goal = (kx, ky)

        best_score, best_p, best_back = None, (tx, ty), False
        for i in range(17):
            if i == 16:
                px, py = tx, ty
            else:
                ang = i * math.pi / 8
                px, py = tx + 120 * math.cos(ang), ty + 120 * math.sin(ang)
                if not free(px, py) or not path_free(tx, ty, px, py):
                    continue
            score = 0.0
            back = False
            if i < 16:
                turn_needed = angle_diff(math.degrees(math.atan2(py - ty, px - tx)), t['angle'])
                back = turn_needed > 110  # faster to reverse than to turn around
            speed = 12 if back else 20
            if target:
                d = math.hypot(px - goal[0], py - goal[1])
                score -= abs(d - CFG['wanted_range']) * 0.5
                if los(px, py, goal[0], goal[1]):
                    score += 60 if t['cooldown'] <= 2 else 10
            else:
                score -= math.hypot(px - goal[0], py - goal[1]) * 0.4
            if kit_goal:
                score -= math.hypot(px - kit_goal[0], py - kit_goal[1]) * 1.5
            if CFG['dodge']:
                dx, dy = px - tx, py - ty
                dl = math.hypot(dx, dy) or 1
                for bx, by, ba, _ in enemy_bullets:
                    bvx, bvy = BULLET_SPEED * math.cos(math.radians(ba)), BULLET_SPEED * math.sin(math.radians(ba))
                    for k in range(1, 9):
                        mx = tx + dx / dl * min(speed * k, dl)
                        my = ty + dy / dl * min(speed * k, dl)
                        if math.hypot(bx + bvx * k - mx, by + bvy * k - my) < R + 10:
                            if los(bx, by, mx, my):
                                score -= 400 / k
                            break
            for o in mine:
                if o is not t:
                    dd = math.hypot(px - o['x'], py - o['y'])
                    if dd < 180:
                        score -= (180 - dd) * 1.5
            if i < 16:
                score -= (180 - turn_needed if back else turn_needed) * 0.25 + (12 if back else 0)
            if px < 80 or px > W - 80 or py < 80 or py > H - 80:
                score -= 30
            if zone is not None:
                zr = zone_radius_ahead(4) - 25
                dz = math.hypot(px - zone[0], py - zone[1])
                if dz > zr:
                    score -= (dz - zr) * 4
            if best_score is None or score > best_score:
                best_score, best_p, best_back = score, (px, py), back
        if best_p != (tx, ty):
            cmd.append(('BACK %d %d' if best_back else 'MOVE %d %d') % best_p)
        orders[t['id']] = ';'.join(cmd) if cmd else 'WAIT'
        history.setdefault(t['id'], []).append((tx, ty))

    for i in my_ids:
        print(orders.get(i, 'WAIT'))
