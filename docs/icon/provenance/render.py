#!/usr/bin/env python3
"""Draws the RoboBuddy icon from the mod's own robot textures: the front of the head, one icon pixel per model pixel.

    python3 render.py
"""
from pathlib import Path

from pngio import Img, decode_png, scale, write_png

ROOT = Path(__file__).resolve().parents[3]
ENTITY = ROOT / "common/src/main/resources/assets/robobuddy/textures/entity"
SIZE = 16
BULB_TINT = (0x5C / 255, 0xEE / 255, 1.0)
OUTPUTS = {
    "docs/icon/icon.png": 1024,
    "docs/icon/icon-128.png": 128,
    "common/src/main/resources/assets/robobuddy/icon.png": 128,
}


def put(icon, texture, source, size, target, mirror=False, tint=(1, 1, 1)):
    """Copies the drawn pixels of a texture rectangle. Coordinates are x, y."""
    width, height = size
    for y in range(height):
        for x in range(width):
            *rgb, alpha = texture.get(source[0] + (width - 1 - x if mirror else x), source[1] + y)
            if alpha:
                icon.set(target[0] + x, target[1] + y, (*(int(c * t) for c, t in zip(rgb, tint)), alpha))


def draw():
    body = decode_png((ENTITY / "robot.png").read_bytes())[0]
    glow = decode_png((ENTITY / "robot_glow.png").read_bytes())[0]
    icon = Img(SIZE, SIZE)
    put(icon, body, (8, 24), (11, 8), (2, 7))
    put(icon, glow, (0, 8), (9, 6), (3, 8))
    put(icon, body, (30, 37), (2, 4), (0, 9))
    put(icon, body, (30, 37), (2, 4), (13, 9), mirror=True)
    put(icon, body, (40, 34), (1, 3), (7, 4))
    put(icon, glow, (4, 49), (4, 4), (5, 0), tint=BULB_TINT)
    return icon


def main():
    icon = draw()
    for path, size in OUTPUTS.items():
        write_png(ROOT / path, scale(icon, size // SIZE))


if __name__ == "__main__":
    main()
