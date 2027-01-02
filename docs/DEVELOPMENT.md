# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The project has three Gradle modules:

- `common` holds all mod logic, assets and data, plus the GameTest bodies in `common/src/gametest/java`
- `fabric` holds the entrypoints, `fabric.mod.json`, the GameTest wrappers and the unit tests
- `neoforge` holds the entrypoints, `neoforge.mods.toml` and the list of the same GameTests

`./gradlew :fabric:runProductionClientGameTest` plays the showcase film in a real client. Every scene checks what it shows. The film and the store pictures are in `fabric/src/recording`.

`tools/generate_assets.py` draws the robot, glow, block, item and particle textures into `common/src/main/resources/assets/robobuddy`.

`./gradlew :fabric:runVanillaServerClientGameTest` joins a plain vanilla server, which has no RoboBuddy, and checks that the client connects, that no RoboBuddy item is offered in creative there and that taking one does not get the player kicked. It is not part of `runAllGameTests`.

## Journey navigation

Start the game with `-Drobobuddy.journey=true` and companions find their way with Journey instead of the game's path finder. It is off by default. Goals that compute a path themselves, such as fighting and fleeing, use the game's path finder either way.

- `common/src/main/java/io/github/brainage04/pathfinding` is a copy of a separate project. Change it there and copy it over, not here. It has its own style, so Checkstyle skips it.
- `robot/navigation` connects it to the companion.

Two client GameTests compare both kinds of navigation. They do nothing unless asked for:

- `JOURNEY_COURSES=all ./gradlew :fabric:runProductionClientGameTest` races them on built courses. A list such as `doors,gaps,follow` picks some.
- `JOURNEY_TERRAIN=all ./gradlew :fabric:runProductionClientGameTest` sends ten companions on errands over generated terrain. A list such as `village,river` picks some.
