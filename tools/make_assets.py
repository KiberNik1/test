#!/usr/bin/env python3
"""Generates every model, texture and sound of the mod. All shapes and colours are original to this project."""
import json, os, random
import numpy as np, soundfile as sf
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources")
A = os.path.join(ROOT, "assets/ninefold")
def path(p):
    f = os.path.join(A, p); os.makedirs(os.path.dirname(f), exist_ok=True); return f
def dump(p, d):
    with open(path(p), "w") as f: json.dump(d, f, indent=1)

PAL = dict(steel=(120,128,138), dark=(48,50,58), wood=(134,92,52), brass=(202,160,72), red=(190,60,50),
           green=(70,160,90), glass=(130,200,190), skin=(214,164,128), white=(228,228,220), blue=(70,100,180),
           violet=(120,90,170), orange=(230,130,40))
NAMES = list(PAL)
img = Image.new("RGBA", (16, 16))
d = ImageDraw.Draw(img)
rnd = random.Random(9)
for i, n in enumerate(NAMES):
    x, y = (i % 4) * 4, (i // 4) * 4
    for dx in range(4):
        for dy in range(4):
            k = 1.12 if dy == 0 else 0.82 if dy == 3 else rnd.uniform(.94, 1.04)
            d.point((x+dx, y+dy), tuple(min(255, int(c*k)) for c in PAL[n]) + (255,))
img.save(path("textures/item/palette.png"))

def box(c, x1, y1, z1, x2, y2, z2):
    i = NAMES.index(c); u, v = (i % 4) * 4, (i // 4) * 4
    face = {"uv": [u, v, u+4, v+4], "texture": "#p"}
    return {"from": [x1,y1,z1], "to": [x2,y2,z2], "faces": {f: face for f in ("north","south","east","west","up","down")}}

B = box
def grip(z=10, c="wood"): return B(c, 7,3,z, 9,8,z+2.5)
def blade(head): return [B("wood",7.3,1,7.3, 8.7,13,8.7), B("dark",7.1,1,7.1, 8.9,4,8.9)] + head

M = {
 # guns point towards -z
 "splitter":   [B("steel",5.8,8,0,7.8,10,9), B("steel",8.2,8,0,10.2,10,9), B("wood",6,6.5,3,10,8,8), B("dark",6,7,9,10,10.5,12), grip(11)],
 "sidearm":    [B("steel",7,8,4,9,10.5,12), B("dark",7.3,9,3,8.7,10,4), grip(10,"dark"), B("brass",7.5,6,8.5,8.5,8,10)],
 "skytube":    [B("green",5,7,-4,11,13,18), B("dark",4.5,6.5,-6,11.5,13.5,-4), B("brass",4.5,6.5,16,11.5,13.5,18), grip(4,"dark"), grip(10), B("glass",11,11,2,12.5,13,6)],
 "pumpgun":    [B("dark",7,9,-4,9,11,8), B("steel",7,7,-2,9,8.8,8), B("wood",6.5,6.5,0,9.5,8.5,5), B("steel",6.5,7,8,9.5,11,12), B("wood",7,5,12,9,9,18)],
 "kiln":       [B("steel",6.5,8,-4,9.5,11,10), B("dark",6,7.5,-6,10,11.5,-4), B("orange",7.5,6,-6,8.5,7.5,-4), B("red",5,4,4,11,8,14), B("brass",7,11,2,9,12,8), grip(11,"dark")],
 "lobber":     [B("dark",6,9,-2,10,13,8), B("brass",5,6,6,11,12,11), B("wood",6.5,7,11,9.5,10,17), grip(9)],
 "tacker":     [B("steel",5.5,8,-1,10.5,12,7), B("dark",4,6,6,12,13,12), B("red",3.5,8.5,8,4,10.5,10), B("red",12,8.5,8,12.5,10.5,10), B("wood",7,7,12,9,10,18), grip(9,"dark")],
 "rotary":     [B("steel",5,10,-8,6.5,11.5,8), B("steel",9.5,10,-8,11,11.5,8), B("steel",7.2,12,-8,8.8,13.5,8), B("steel",7.2,8,-8,8.8,9.5,8), B("dark",4.5,7.5,-3,11.5,14,-2), B("dark",3.5,6,7,12.5,15,17), B("brass",12.5,6,9,15,10,15), grip(14,"dark")],
 "darter":     [B("white",6.5,8,0,9.5,11,11), B("steel",7.4,9,-6,8.6,10.2,0), B("glass",6.8,11,3,9.2,14,8), grip(9,"dark")],
 "lifeline":   [B("white",5.5,7,1,10.5,12,12), B("brass",6,7.5,-2,10,11.5,1), B("glass",7,8.5,-5,9,10.5,-2), B("green",6.5,12,4,9.5,13,9), grip(9,"dark")],
 "longbarrel": [B("dark",7.3,9,-10,8.7,10.5,8), B("wood",6.5,7,4,9.5,10,12), B("dark",7,11.5,1,9,13.5,11), B("glass",7.2,11.7,0,8.8,13.3,1), B("wood",7,5,12,9,9.5,19), grip(10)],
 "buzz_smg":   [B("steel",6.5,8,2,9.5,11,12), B("dark",7.3,9,-2,8.7,10,2), B("dark",7.2,2,4,8.8,8,6.5), grip(9,"dark"), B("steel",7.5,8,12,8.5,10,16)],
 "sixshooter": [B("steel",7.2,9,0,8.8,10.6,8), B("brass",6.3,8,7,9.7,11,10.5), B("steel",7,8,10.5,9,10.5,12), grip(10.5)],
 # melee and tools stand upright
 "driftwood":  blade([B("wood",6.3,9,6.3,9.7,16,9.7)]),
 "spade":      blade([B("steel",4.5,11,7.4,11.5,17,8.6)]),
 "hearth_axe": blade([B("red",4,10,7.2,9,14,8.8), B("steel",2.5,9,7.4,4,15,8.6)]),
 "flask":      [B("glass",5.5,2,5.5,10.5,10,10.5), B("glass",7,10,7,9,14,9), B("wood",7.2,14,7.2,8.8,15.5,8.8), B("white",5.4,4,5.4,10.6,7,10.6)],
 "knuckles":   [B("skin",4,5,5,12,10,11), B("brass",3.8,10,5,12.2,11.5,8), B("dark",5,1,6,11,5,10)],
 "spanner":    blade([B("steel",5,12,7,11,14,9), B("steel",5,14,7,7,17,9), B("steel",9,14,7,11,17,9)]),
 "surgical_saw": [grip(11,"white"), B("steel",7.6,7,-2,8.4,10,11), B("dark",7.6,6,-2,8.4,7,9)],
 "machete":    blade([B("steel",7.5,6,5,8.5,17,8), B("steel",7.5,14,3.5,8.5,17,5)]),
 "stiletto":   [B("dark",7.3,2,7.3,8.7,6,8.7), B("brass",5.5,6,7.2,10.5,7,8.8), B("steel",7.4,7,7.6,8.6,14,8.4)],
 "jammer":     [B("dark",4,5,6,12,11,10), B("red",6,11,7,7,14,8), B("red",9,11,7,10,13,8), B("green",5,7,5.6,8,9,6), B("brass",9,6,5.6,11,8,6)],
 "build_tablet": [B("brass",3,3,7,13,13,9), B("blue",4,4,6.6,12,12,7), B("white",5,8,6.3,11,9,6.6)],
 "scrap_tablet": [B("dark",3,3,7,13,13,9), B("red",4,4,6.6,12,12,7), B("white",5,7.5,6.3,11,8.5,6.6)],
 "mask_kit":   [B("violet",3,6,6,13,10,10), B("white",4,7,5.5,7,9,6), B("white",9,7,5.5,12,9,6), B("brass",3,5,6,13,6,10)],
 "veil_watch": [B("brass",5,5,7,11,11,9), B("white",6,6,6.6,10,10,7), B("dark",7.6,8,6.3,8.4,10,6.6), B("wood",6,1,7.5,10,5,8.5), B("wood",6,11,7.5,10,15,8.5)],
 "shot_rocket": [B("green",6.5,6.5,2,9.5,9.5,12), B("red",7,7,0,9,9,2), B("orange",7,7,12,9,9,15)],
 "shot_grenade": [B("dark",5,5,5,11,11,11), B("brass",7,11,7,9,13,9)],
 "shot_sticky": [B("violet",5,5,5,11,11,11)] + [B("steel",*p) for p in [(7,11,7,9,14,9),(7,2,7,9,5,9),(11,7,7,14,9,9),(2,7,7,5,9,9),(7,7,11,9,9,14),(7,7,2,9,9,5)]],
 "shot_dart":  [B("steel",7.6,7.6,3,8.4,8.4,12), B("glass",7,7,12,9,9,14)],
}
DISPLAY = {
 "thirdperson_righthand": {"rotation": [0,0,0], "translation": [0,1.5,0], "scale": [.6,.6,.6]},
 "firstperson_righthand": {"rotation": [0,4,0], "translation": [1,2,-1], "scale": [.65,.65,.65]},
 "gui": {"rotation": [20,-65,0], "translation": [0,0,0], "scale": [.65,.65,.65]},
 "ground": {"translation": [0,2,0], "scale": [.4,.4,.4]},
 "fixed": {"rotation": [0,180,0], "scale": [1,1,1]},
}
for name, els in M.items():
    dump(f"models/item/{name}.json", {"textures": {"p": "ninefold:item/palette", "particle": "ninefold:item/palette"},
                                      "elements": els, "display": DISPLAY})

TEAMS = {"amber": (232,150,46), "teal": (31,167,160), "none": (130,130,130)}
for t, c in TEAMS.items():
    im = Image.new("RGBA", (64, 64)); d = ImageDraw.Draw(im)
    for x in range(0, 64, 4):
        for y in range(0, 64, 4):
            k = rnd.uniform(.55, .8)
            d.rectangle((x, y, x+3, y+3), tuple(int(v*k) for v in c) + (255,))
            d.line((x, y, x+3, y), tuple(min(255, int(v*k*1.35)) for v in c) + (255,))
    im.save(path(f"textures/entity/building_{t}.png"))

CLASSES = ["runner","bombardier","torch","blaster","bulwark","builder","mender","marksman","shade"]
def glyph(d, i, ox, oy, col):
    g = [["..##....","...##...","#######.","...##..."], ["...##...","..####..","..####..","..#..#.."], ["...#....","..##.#..",".######.","..####.."],
         ["....#...","...#....",".####...",".####..."], [".######.",".######.","..####..","...##..."], [".##.....",".###....","...###..","....##.."],
         ["...##...",".######.",".######.","...##..."], ["...#....",".#####..","...#....","..###..."], ["........",".######.","#..##..#",".##..##."]][i]
    for y, row in enumerate(g[:4]):
        for x, ch in enumerate(row):
            if ch == "#": d.rectangle((ox+x*2, oy+y*3, ox+x*2+1, oy+y*3+2), col)

for i, c in enumerate(CLASSES):
    im = Image.new("RGBA", (24, 24)); d = ImageDraw.Draw(im)
    d.ellipse((0,0,23,23), (36,36,40,255), (210,200,170,255))
    glyph(d, i, 4, 6, (240,230,200,255))
    im.save(path(f"textures/gui/class_{c}.png"))
    for t in ("amber", "teal"):
        base = TEAMS[t]; im = Image.new("RGBA", (64, 64)); d = ImageDraw.Draw(im)
        shade = lambda k: tuple(min(255, int(v*k)) for v in base) + (255,)
        d.rectangle((16,16,39,31), shade(.85))
        for x, y in ((40,16),(32,48)):
            d.rectangle((x,y,x+15,y+15), shade(.7)); d.rectangle((x,y+13,x+15,y+15), (60,45,35,255))
        for x, y in ((0,16),(16,48)):
            d.rectangle((x,y,x+15,y+15), (62,58,66,255)); d.rectangle((x,y+12,x+15,y+15), (35,30,28,255))
        d.rectangle((16,29,39,30), (40,32,28,255))
        d.line((20,20,20,28), shade(1.25)); d.line((27,20,27,28), shade(1.25))
        for y in range(4):  # small chest emblem
            for x in range(8):
                if (x*7 + y*3 + i*5) % (2 + i % 3) == 0 and 1 <= x <= 6: d.point((20+x, 22+y), (240,232,205,255))
        im.save(path(f"textures/entity/uniform_{c}_{t}.png"))

# ---- sounds ----
SR = 22050
def env(n, decay): return np.exp(-np.linspace(0, decay, n))
def noise(sec, smooth, decay, seed):
    r = np.random.default_rng(seed); n = int(SR*sec)
    x = np.convolve(r.uniform(-1,1,n), np.ones(smooth)/smooth, "same")
    return x/np.abs(x).max()*env(n, decay)
def tone(f0, f1, sec, decay=3):
    n = int(SR*sec); return np.sin(2*np.pi*np.cumsum(np.linspace(f0, f1, n))/SR)*env(n, decay)
def mix(a, b):
    n = max(len(a), len(b)); o = np.zeros(n); o[:len(a)] += a; o[:len(b)] += b; return o

W = ["splitter","sidearm","driftwood","skytube","pumpgun","spade","kiln","hearth_axe","lobber","tacker","flask","rotary",
     "knuckles","spanner","build_tablet","scrap_tablet","darter","lifeline","surgical_saw","longbarrel","buzz_smg",
     "machete","sixshooter","jammer","stiletto","mask_kit","veil_watch"]
melee = {"driftwood","spade","hearth_axe","flask","knuckles","spanner","surgical_saw","machete","stiletto"}
S = {}
for i, w in enumerate(W):
    if w in melee: S["fire_"+w] = noise(.16, 6+i % 7, 5, i)*np.sin(np.linspace(0, np.pi, int(SR*.16)))
    else: S["fire_"+w] = mix(noise(.14 + (i % 5)*.04, 2 + i % 9, 6, i), tone(220 - i*5, 50, .12)*.7)
S.update(fire_kiln=noise(.25, 14, 1.5, 40), fire_lifeline=tone(520, 640, .2, 1)*.4,
         fire_build_tablet=tone(700, 900, .1), fire_scrap_tablet=tone(500, 300, .1), fire_mask_kit=tone(300, 800, .2),
         fire_veil_watch=tone(900, 200, .4), fire_jammer=mix(tone(120,110,.4,1), noise(.4,2,3,41)*.4),
         reload=np.concatenate([noise(.04,3,6,42), np.zeros(1800), noise(.05,5,6,43)]),
         explode=mix(noise(.9, 30, 6, 44), tone(90, 25, .7)), hit=tone(1400, 1100, .07),
         crit=mix(tone(1800, 2400, .2), tone(1200, 1600, .2)), jump=tone(250, 520, .14),
         airblast=noise(.35, 8, 4, 45), build=mix(tone(330, 330, .09), np.concatenate([np.zeros(2400), tone(495,495,.15)])),
         surge=tone(300, 1200, .9, 1), empty=noise(.03, 2, 4, 46))
for n, x in S.items():
    sf.write(path(f"sounds/{n}.ogg"), (x/max(1e-6, np.abs(x).max())*.7).astype("float32"), SR, format="OGG", subtype="VORBIS")
dump("sounds.json", {n: {"sounds": [f"ninefold:{n}"]} for n in S})

lang = {"key.categories.ninefold": "Ninefold Arena", "key.ninefold.reload": "Reload", "key.ninefold.last_weapon": "Previous weapon",
        "key.ninefold.team_menu": "Team menu", "key.ninefold.loadout_menu": "Loadout menu",
        "entity.ninefold.building": "Building", "entity.ninefold.shot": "Projectile"}
dump("lang/en_us.json", lang)
dump("lang/ru_ru.json", {**lang, "key.ninefold.reload": "Перезарядка", "key.ninefold.last_weapon": "Предыдущее оружие",
     "key.ninefold.team_menu": "Выбор команды", "key.ninefold.loadout_menu": "Снаряжение",
     "entity.ninefold.building": "Постройка", "entity.ninefold.shot": "Снаряд"})
with open(os.path.join(ROOT, "pack.mcmeta"), "w") as f:
    json.dump({"pack": {"pack_format": 15, "description": "Ninefold Arena"}}, f)
print("models", len(M), "sounds", len(S))
