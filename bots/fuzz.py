"""Robustness test bot: valid but unusual outputs, and sanity checks on the inputs (reported on stderr)."""
import random
import sys

rnd = random.Random(1)


def warn(msg):
    print('ANOMALY ' + msg, file=sys.stderr, flush=True)


w, h = map(int, input().split())
tpp = int(input())
for _ in range(int(input())):
    input()
turn = 0
while True:
    turn += 1
    n = int(input())
    mine = []
    for _ in range(n):
        p = input().split()
        eid, kind, owner = int(p[0]), p[1], int(p[2])
        x, y, a, ta, hp, cd = map(int, p[3:])
        if kind == 'TANK' and owner == 1:
            mine.append((eid, hp))
        if kind == 'SHELL' and not (0 <= x <= w and 0 <= y <= h):
            warn('turn %d: shell %d outside the arena at %d %d' % (turn, eid, x, y))
        if kind == 'TANK' and hp > 0 and not (30 <= x <= w - 30 and 30 <= y <= h - 30):
            warn('turn %d: tank %d outside the arena at %d %d' % (turn, eid, x, y))
        if kind not in ('TANK', 'SHELL', 'REPAIR', 'ZONE'):
            warn('turn %d: unknown type %s' % (turn, kind))
    if len(mine) != tpp:
        warn('turn %d: %d own tanks listed, expected %d' % (turn, len(mine), tpp))
    ids = [m[0] for m in mine]
    if ids != sorted(ids):
        warn('turn %d: own tanks not sorted %s' % (turn, ids))
    for eid, hp in mine:
        choice = rnd.randrange(10)
        if choice == 0:
            line = 'move %.3f %.7f;aim %d %d;fire;FIRE;  ;fire' % (rnd.uniform(-500, 2100), rnd.uniform(-500, 1400), rnd.randint(0, 1600), rnd.randint(0, 900))
        elif choice == 1:
            line = '  DRIVE   999 -999 ;TURN 720;MSG hello world this is a long message'
        elif choice == 2:
            line = 'WAIT;MOVE 800 450;WAIT'
        elif choice == 3:
            line = 'BACK 0 0;AIM 0 0;FIRE'
        elif choice == 4:
            line = ';;'
        elif choice == 5:
            line = 'MOVE 800 450;BACK 1600 900;DRIVE 3 5;AIM 10 10;TURN -3;FIRE;MSG a;MSG b'
        elif choice == 6:
            line = 'AIM %d %d;FIRE;MOVE %d %d' % (rnd.randint(-100000000, 100000000), 5, rnd.randint(0, 1600), rnd.randint(0, 900))
        elif choice == 7:
            line = 'DRIVE 10 20;TURN 15;FIRE'
        elif choice == 8:
            line = 'DRIVE -10 -12;TURN -15;FIRE'
        else:
            line = 'MOVE 1.5e2 300;FIRE'
        print(line)
    sys.stdout.flush()
