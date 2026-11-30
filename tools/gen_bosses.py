"""Builds the Bronze and Silver bosses from bots/smart.py.  Run: python3 tools/gen_bosses.py"""
src = open('bots/smart.py').read()
marker = src[src.index('CFG = dict('):src.index('# @@CFG@@') + len('# @@CFG@@')]
CFGS = {
    3: "CFG = dict(lead=True, dodge=True, kits=False, focus=False, wanted_range=450)  # Bronze boss",
    4: "CFG = dict(lead=True, dodge=True, kits=True, focus=True, wanted_range=420)  # Silver boss",
}
for level, cfg in CFGS.items():
    open('bots/boss%d.py' % level, 'w').write(src.replace(marker, cfg))
# league 2 boss = Bronze-style smart bot; leagues 3 and 4 use the C++ boss (gold/gold.cpp)
open('config/level2/Boss.py3', 'w').write(src.replace(marker, CFGS[3]))
print('ok')
