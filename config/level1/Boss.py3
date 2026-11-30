import sys
import math
import random

# Wood boss: drives between random waypoints and shoots straight at you.
random.seed(7)
width, height = [int(i) for i in input().split()]
tanks_per_player = int(input())
obstacles = [input() for _ in range(int(input()))]
target = (random.randint(100, width - 100), random.randint(100, height - 100))
pause = 0

while True:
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

    if math.hypot(target[0] - me['x'], target[1] - me['y']) < 40:
        target = (random.randint(100, width - 100), random.randint(100, height - 100))
        pause = random.randint(5, 15)

    cmd = []
    if pause > 0:
        pause -= 1
    else:
        cmd.append('MOVE %d %d' % target)
    if enemy:
        cmd.append('AIM %d %d' % (enemy['x'], enemy['y']))
        wanted = math.degrees(math.atan2(enemy['y'] - me['y'], enemy['x'] - me['x']))
        diff = abs((wanted - me['turret'] + 180) % 360 - 180)
        if me['cooldown'] == 0 and diff < 6:
            cmd.append('FIRE')
    out = ';'.join(cmd) if cmd else 'WAIT'
    for _ in range(tanks_per_player):
        print(out)
