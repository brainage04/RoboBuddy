#!/usr/bin/env python3
"""Generates RoboBuddy's entity, block, item and particle textures. Standard library only.

The robot follows the AutoSleep v4/v5 design: a silver boxy chassis, a dark chest screen with a glowing pink pixel
heart, a cyan/amber face screen, teal ears and arm joints, red hip joints and an amber antenna bulb.

The entity texture layouts mirror RobotModel (64x64 texture units each). Change both together:
  robot.png       body cubes in the standard Minecraft box layout
  robot_glow.png  emissive overlay: heart cells, one face cell per RobotEmotion, and the bulb cube

    python3 tools/generate_assets.py
"""
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "common/src/main/resources/assets/robobuddy"

TEX = 64

METAL = (178, 190, 207)
METAL_LIGHT = (212, 221, 233)
METAL_DARK = (124, 137, 158)
SLATE = (92, 105, 128)
SLATE_DARK = (64, 74, 94)
TEAL = (52, 200, 210)
RED = (218, 70, 70)
SCREEN = (9, 20, 44)
CYAN = (92, 238, 255)
CYAN_DIM = (40, 150, 175)
HEART = (255, 74, 128)
HEART_HI = (255, 150, 180)
AMBER = (255, 196, 48)
AMBER_HI = (255, 236, 150)
AMBER_DARK = (232, 140, 20)
AMBER_DEEP = (140, 82, 10)
ORANGE_RED = (255, 84, 40)
PINK = (230, 96, 150)
WHITE = (255, 255, 255)
TEAR = (90, 150, 255)
CHAR_COLOURS = {
    "C": CYAN,
    "c": CYAN_DIM,
    "A": AMBER,
    "a": AMBER_DARK,
    "R": ORANGE_RED,
    "P": PINK,
    "W": WHITE,
    "B": TEAR,
    "H": HEART,
    "h": HEART_HI,
    "d": (150, 30, 70),
    # neutral: the renderer tints a dyed heart and its shine
    "N": WHITE,
    "n": (150, 150, 150),
}


class Image:
    def __init__(self, width, height, fill=(0, 0, 0, 0)):
        self.w, self.h = width, height
        self.px = [fill] * (width * height)

    def put(self, x, y, colour):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = colour if len(colour) == 4 else colour + (255,)

    def get(self, x, y):
        return self.px[y * self.w + x]

    def save(self, path):
        path.parent.mkdir(parents=True, exist_ok=True)
        raw = b"".join(b"\x00" + b"".join(bytes(self.get(x, y)) for x in range(self.w)) for y in range(self.h))

        def chunk(tag, data):
            body = tag + data
            return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

        png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
        png += chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b"")
        path.write_bytes(png)


def shade(colour, factor):
    return tuple(max(0, min(255, int(c * factor))) for c in colour)


class Noise:
    def __init__(self, seed):
        self.rng = random.Random(seed)

    def __call__(self, colour, amount=5):
        n = self.rng.randint(-amount, amount)
        return tuple(max(0, min(255, c + n)) for c in colour)


class Box:
    """Standard Minecraft box UV layout at (u, v): top and bottom above, left/front/right/back below."""

    def __init__(self, img, u, v, w, h, d):
        self.img, self.u, self.v, self.w, self.h, self.d = img, u, v, w, h, d

    def rect(self, face):
        u, v, w, h, d = self.u, self.v, self.w, self.h, self.d
        return {
            "up": (u + d, v, w, d),
            "down": (u + d + w, v, w, d),
            "east": (u, v + d, d, h),
            "north": (u + d, v + d, w, h),
            "west": (u + d + w, v + d, d, h),
            "south": (u + 2 * d + w, v + d, w, h),
        }[face]

    def paint(self, face, base, noise, edge=True, detail=None):
        x0, y0, fw, fh = self.rect(face)
        for y in range(fh):
            for x in range(fw):
                c = base
                if edge:
                    if x == 0 or y == 0:
                        c = shade(c, 1.10)
                    if x == fw - 1 or y == fh - 1:
                        c = shade(c, 0.82)
                self.img.put(x0 + x, y0 + y, noise(c))
        if detail:
            detail(x0, y0, fw, fh)


FACES = ("up", "down", "east", "west", "north", "south")

# ---- layout shared with RobotModel -------------------------------------------------------------------------------
TORSO = (0, 0, 9, 10, 5)
HEAD = (0, 16, 11, 8, 8)
ARM = (0, 33, 3, 8, 3)
LEG = (13, 33, 3, 6, 3)
EAR = (26, 33, 2, 4, 4)
STALK = (39, 33, 1, 3, 1)
BULB = (0, 45, 4, 4, 4)
HEART_CELL = (0, 0)
HEART_LOW_CELL = (8, 0)
DYED_HEART_CELL = (16, 0)
DYED_HEART_LOW_CELL = (24, 0)
DYED_HEART_SHINE_CELL = (32, 0)
FACE_W, FACE_H = 9, 6
FACE_CELLS = {
    "happy": (0, 8),
    "curious": (10, 8),
    "focused_working": (20, 8),
    "combat_alert": (30, 8),
    "worried_low_hp": (40, 8),
    "sleepy": (0, 15),
    "eating_ore": (10, 15),
    "idle": (20, 15),
    "idle_blink": (30, 15),
    "hurt": (40, 15),
}

HEART_ROWS = [
    ".HH.HH.",
    "HhHHHHH",
    "HHHHHHH",
    ".HHHHH.",
    "..HHH..",
    "...H...",
]
HEART_LOW_ROWS = [
    ".dd.dd.",
    "dddd.dd",
    "dddd.dd",
    ".dddd d",
    "..dd...",
    "...d...",
]

FACE_ROWS = {
    "idle": [
        ".........",
        ".CCC.CCC.",
        ".CWC.CWC.",
        ".CCC.CCC.",
        "...AAA...",
        ".........",
    ],
    "idle_blink": [
        ".........",
        ".........",
        ".........",
        ".CCC.CCC.",
        "...AAA...",
        ".........",
    ],
    "happy": [
        ".........",
        "..C...C..",
        ".C.C.C.C.",
        ".........",
        "P.A...A.P",
        "..AAAAA..",
    ],
    "curious": [
        ".........",
        ".CCC..CC.",
        ".CWC.....",
        ".CCC.CCC.",
        ".....A...",
        ".........",
    ],
    "focused_working": [
        ".........",
        ".........",
        ".AAA.AAA.",
        ".AaA.AaA.",
        ".........",
        "...aaa...",
    ],
    "combat_alert": [
        "RR.....RR",
        ".RRR.RRR.",
        "..RRRRR..",
        ".........",
        ".RRRRRRR.",
        "..R.R.R..",
    ],
    "worried_low_hp": [
        ".........",
        ".CCC.CCC.",
        ".CBC.CBC.",
        ".CCC.CCC.",
        ".B.....B.",
        "..a.a.a..",
    ],
    "sleepy": [
        ".........",
        ".........",
        ".c.c.c.c.",
        ".ccc.ccc.",
        "....a....",
        ".........",
    ],
    "eating_ore": [
        ".........",
        ".C.....C.",
        "..C...C..",
        ".C.....C.",
        ".AAAAAAA.",
        "..AAAAA..",
    ],
    "hurt": [
        "...c.c...",
        ".cc...cc.",
        ".cBc.cBc.",
        ".B.....B.",
        "...AAA...",
        "..A...A..",
    ],
}


def stamp(img, origin, rows):
    ox, oy = origin
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in CHAR_COLOURS:
                img.put(ox + x, oy + y, CHAR_COLOURS[ch])


def robot_body():
    img = Image(TEX, TEX)
    noise = Noise(7)

    torso = Box(img, *TORSO)
    for face in ("up", "down", "east", "west", "south"):
        torso.paint(face, METAL, noise)

    def torso_front(x0, y0, fw, fh):
        # recessed screen bezel: the 7x6 heart sits on x1..7, y2..7
        for y in range(1, 9):
            for x in range(0, 9):
                if x in (0, 8) or y in (1, 8):
                    img.put(x0 + x, y0 + y, SLATE_DARK)
                else:
                    img.put(x0 + x, y0 + y, SCREEN)
        for x in range(fw):
            img.put(x0 + x, y0 + fh - 1, SLATE)
        for rx in (0, fw - 1):
            img.put(x0 + rx, y0, METAL_LIGHT)

    torso.paint("north", METAL, noise, detail=torso_front)

    head = Box(img, *HEAD)
    for face in ("up", "down", "east", "west", "south"):
        head.paint(face, METAL, noise)

    def head_front(x0, y0, fw, fh):
        for y in range(fh):
            for x in range(fw):
                if x in (0, fw - 1) or y in (0, fh - 1):
                    img.put(x0 + x, y0 + y, SLATE_DARK)
                else:
                    img.put(x0 + x, y0 + y, SCREEN)

    head.paint("north", METAL, noise, detail=head_front)

    def arm_band(x0, y0, fw, fh):
        for x in range(fw):
            img.put(x0 + x, y0, TEAL)
            img.put(x0 + x, y0 + fh - 1, SLATE_DARK)

    arm = Box(img, *ARM)
    for face in ("east", "west", "north", "south"):
        arm.paint(face, METAL_DARK, noise, detail=arm_band)
    for face in ("up", "down"):
        arm.paint(face, METAL_DARK, noise)

    def leg_band(x0, y0, fw, fh):
        for x in range(fw):
            img.put(x0 + x, y0, RED)
            img.put(x0 + x, y0 + fh - 1, SLATE_DARK)

    leg = Box(img, *LEG)
    for face in ("east", "west", "north", "south"):
        leg.paint(face, METAL_DARK, noise, detail=leg_band)
    for face in ("up", "down"):
        leg.paint(face, METAL_DARK, noise)

    def ear_stripe(x0, y0, fw, fh):
        for y in (1, 2):
            for x in range(fw):
                img.put(x0 + x, y0 + y, TEAL)

    ear = Box(img, *EAR)
    for face in ("up", "down", "north", "south"):
        ear.paint(face, SLATE, noise)
    for face in ("east", "west"):
        ear.paint(face, SLATE, noise, detail=ear_stripe)

    stalk = Box(img, *STALK)
    for face in FACES:
        stalk.paint(face, METAL_DARK, noise, edge=False)

    # unlit bulb glass: the emissive layer lights it
    bulb = Box(img, *BULB)
    for face in FACES:
        bulb.paint(face, AMBER_DEEP, noise, edge=True)
    return img


def robot_glow():
    img = Image(TEX, TEX)
    stamp(img, HEART_CELL, HEART_ROWS)
    stamp(img, HEART_LOW_CELL, HEART_LOW_ROWS)
    stamp(img, DYED_HEART_CELL, [row.replace("h", ".").replace("H", "N") for row in HEART_ROWS])
    stamp(img, DYED_HEART_LOW_CELL, [row.replace("d", "n") for row in HEART_LOW_ROWS])
    stamp(img, DYED_HEART_SHINE_CELL, [row.replace("H", ".").replace("h", "N") for row in HEART_ROWS])
    for name, origin in FACE_CELLS.items():
        stamp(img, origin, FACE_ROWS[name])

    bulb = Box(img, *BULB)
    for face in FACES:
        x0, y0, fw, fh = bulb.rect(face)
        for y in range(fh):
            for x in range(fw):
                # neutral white: the renderer tints the bulb per emotion
                colour = (235, 235, 235)
                if (x + y) <= 1:
                    colour = WHITE
                elif (x + y) >= fw + fh - 3:
                    colour = (170, 170, 170)
                img.put(x0 + x, y0 + y, colour)
    return img


def block_textures():
    noise = Noise(11)
    side = Image(16, 16)
    for y in range(16):
        for x in range(16):
            c = METAL
            if x in (0, 15) or y in (0, 15):
                c = SLATE
            side.put(x, y, noise(c))
    for y in (4, 5):
        for x in range(1, 15):
            side.put(x, y, TEAL)
    for rx, ry in ((2, 2), (13, 2), (2, 13), (13, 13)):
        side.put(rx, ry, METAL_LIGHT)

    front = Image(16, 16)
    for y in range(16):
        for x in range(16):
            c = METAL
            if x in (0, 15) or y in (0, 15):
                c = SLATE
            front.put(x, y, noise(c))
    for y in range(2, 14):
        for x in range(2, 14):
            front.put(x, y, SLATE_DARK if x in (2, 13) or y in (2, 13) else SCREEN)
    # the 7x6 heart at 2x scale does not fit: draw it at x1 scale centred on the 10x10 screen
    stamp(front, (4, 4), [r.replace("h", "H") for r in HEART_ROWS])
    for rx, ry in ((1, 1), (14, 1), (1, 14), (14, 14)):
        front.put(rx, ry, METAL_LIGHT)

    top = Image(16, 16)
    for y in range(16):
        for x in range(16):
            c = METAL_LIGHT if x in (0, 15) or y in (0, 15) else METAL
            top.put(x, y, noise(c))
    for y in range(5, 11):
        for x in range(5, 11):
            ring = x in (5, 10) or y in (5, 10)
            top.put(x, y, AMBER_DARK if ring else AMBER)
    top.put(7, 7, AMBER_HI)
    top.put(8, 7, AMBER_HI)
    return {"robot_core_side": side, "robot_core_front": front, "robot_core_top": top}


def damaged_core_item():
    img = Image(16, 16)
    noise = Noise(13)
    for y in range(3, 14):
        for x in range(3, 14):
            c = METAL_DARK
            if x in (3, 13) or y in (3, 13):
                c = SLATE_DARK
            img.put(x, y, noise(c, 4))
    for y in range(5, 12):
        for x in range(5, 12):
            img.put(x, y, SCREEN)
    stamp(img, (4, 5), [r.replace("H", "d").replace("h", "d") for r in HEART_ROWS])
    # crack and scorch marks
    for i, (x, y) in enumerate(((8, 3), (7, 4), (8, 5), (9, 6), (8, 7), (7, 8), (8, 9), (9, 10), (8, 11), (8, 12))):
        img.put(x, y, (20, 22, 28))
    for x, y in ((3, 3), (4, 3), (3, 4), (13, 12), (12, 13), (13, 13)):
        img.put(x, y, (40, 38, 36))
    for x, y in ((11, 4), (12, 3), (12, 5)):
        img.put(x, y, AMBER)
    return img


def sleep_z_particle():
    img = Image(8, 8)
    rows = [
        "WWWWWW..",
        ".....W..",
        "....W...",
        "...W....",
        "..W.....",
        ".WWWWWW.",
        "........",
        "........",
    ]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == "W":
                img.put(x, y, (200, 225, 255))
    return img


def main():
    robot_body().save(ASSETS / "textures/entity/robot.png")
    robot_glow().save(ASSETS / "textures/entity/robot_glow.png")
    for name, img in block_textures().items():
        img.save(ASSETS / "textures/block" / f"{name}.png")
    damaged_core_item().save(ASSETS / "textures/item/damaged_robot_core.png")
    sleep_z_particle().save(ASSETS / "textures/particle/sleep_z.png")
    print("ok")


if __name__ == "__main__":
    main()
