import math
input()
tpp = int(input())
[input() for _ in range(int(input()))]
while True:
    me = enemy = None
    for _ in range(int(input())):
        p = input().split()
        if p[1] != 'TANK': continue
        if p[2] == '1': me = p
        elif int(p[7]) > 0: enemy = p
    if enemy:
        out = 'AIM %s %s;FIRE' % (enemy[3], enemy[4])
    else:
        out = 'AIM 800 450;FIRE'
    for _ in range(tpp): print(out)
