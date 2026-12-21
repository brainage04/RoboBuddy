# RoboBuddy

RoboBuddy is a Fabric and NeoForge example mod for Minecraft 26.3 that new mods are generated from, building a Fabric JAR and a NeoForge JAR from one codebase.

## Features

- **Three modules**: `common` for mod logic, `fabric` and `neoforge` for thin loader entrypoints
- **Example mod**: example commands, a Cloth Config config screen, mixins and an access widener
- **GameTests**: example server and client GameTests for the sides the mod has
- **One-shot setup**: a GitHub Actions workflow or `init.sh` renames everything to your mod and chooses `both`, `server` or `client`
- **Release workflows**: build, GameTests and GitHub, Modrinth and CurseForge releases through MinecraftModConventions

## Requirements

- Minecraft 26.3
- Java 25+
- Fabric Loader 0.19.5+ w/ [Fabric API](https://modrinth.com/mod/fabric-api) or NeoForge 26.3.0.99+
- [Cloth Config](https://modrinth.com/mod/cloth-config) 26.3.159+
- [Mod Menu](https://modrinth.com/mod/modmenu) (recommended: config button in the mods list)

## Credits

Workflow and script based on [nea89o](https://github.com/nea89o)'s [workflow](https://github.com/nea89o/Forge1.8.9Template/blob/master/.github/workflows/init.yml) and [script](https://github.com/nea89o/Forge1.8.9Template/blob/master/make-my-own.sh)

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - modules, template setup and tests
