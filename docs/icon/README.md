# RoboBuddy icon

The icon is the front of the robot's head on a 16x16 grid, one icon pixel per model pixel. It is drawn only from the mod's own `robot.png` and `robot_glow.png`.

## Files

| File | Size | Bytes | sha256 |
|---|---|---|---|
| `icon.png` | 1024x1024 | 13071 | `d2b63c0977cfd2a1afa8e5c3a9824c541fa0ebdfcea206f33578642a54cff9de` |
| `icon-128.png` (in-jar) | 128x128 | 559 | `1eb11b40d695db6b74789c820d5ed051a5f35c573b680e364e13c0d45d5bb3cc` |

`common/src/main/resources/assets/robobuddy/icon.png` is byte identical to `icon-128.png` and goes into the Fabric jar.

## How to regenerate

The script reads both textures from `common/src/main/resources/assets/robobuddy/textures/entity` and writes all three files:

```sh
python3 docs/icon/provenance/render.py
```

## Where it is declared

- `fabric/src/main/resources/fabric.mod.json`: `"icon": "assets/robobuddy/icon.png"`

The GameTest mod (`fabric/src/gametest/resources/fabric.mod.json`) is a separate test-only mod and gets no icon.
