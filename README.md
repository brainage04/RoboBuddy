# RoboBuddy

RoboBuddy is a Fabric and NeoForge mod for Minecraft 26.3 that adds a craftable robot companion which follows you, sorts your chests and shows how it feels on its face screen.

## Features

- **Robot Core**: crafted from 2 Amethyst Shards, Redstone Block, 2 Iron Blocks, Diamond, 2 Copper Ingots and Glowstone
- **Assembly**: place a Robot Core on an Iron Block or any Copper Block (or use the core on the block) to build a companion that you own
- **Taming**: a companion nobody owns joins whoever clicks it with an empty hand
- **Modes**: Follow, Stay and Work, switched with an empty hand or sneak + use on your companion
- **Healing**: hold an ore, ingot or gem on your companion to heal it (health points: redstone/lapis 2, amethyst/raw copper 3, raw iron/gold 4, copper ingot 4.5, iron/gold ingot 6, emerald/netherite scrap 8, diamond 12, netherite ingot 20)
- **Sorting**: in Work mode it carries items from chests and barrels within 12 blocks to the container that already holds the same item or item group, and puts everything else in an empty chest, or in one with room when none is empty
- **Farming**: in Work mode it harvests fully grown crops and replants each for one seed
- **Done signal**: when no work is left it chimes, waves, tells you above the hotbar what it did, and presses a button or flicks a lever on and off beside a chest it filled (at most once a minute)
- **Pouch**: 9 slots, shown in its hand while it carries something
- **Guard**: in Work mode it attacks hostile mobs inside its work area, creepers excepted
- **Emotions**: face screen, antenna color and poses for happy, curious, worried, working, sleeping and angry moods
- **Damaged Robot Core**: a destroyed companion drops its core with name and mode, and fire, explosions, lightning and cacti cannot destroy the dropped core
- **Core repair**: Damaged Robot Core + 2 Iron or Copper Ingots in a crafting grid or an anvil

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - modules, GameTests and generated textures
- [Icon](docs/icon/README.md) - artwork source and credits
