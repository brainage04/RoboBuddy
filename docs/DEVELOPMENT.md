# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The project is split into three Gradle modules:
  - `common` holds all mod logic: commands, config, mixins, the access widener, assets and data. It compiles against vanilla Minecraft and never imports `net.fabricmc.*` or `net.neoforged.*`
  - `fabric` holds the Fabric entrypoints (`src/main`, plus `src/client` for client-only code), `fabric.mod.json`, the Fabric GameTests and the unit tests
  - `neoforge` holds the NeoForge `@Mod` entrypoints, `META-INF/neoforge.mods.toml`, `META-INF/accesstransformer.cfg` (mirror every access widener entry there) and the NeoForge GameTest registration

Common code reaches loader services through the small contract in `common/src/main/java/io/github/brainage04/robobuddy/platform`: `IRoboBuddyPlatform` for both sides, and `IRoboBuddyClientPlatform` for the client (in `common/src/main/java/io/github/brainage04/robobuddy/client/platform`).
Each loader's entrypoint implements it by wiring the loader's own events, so the loader modules stay thin adapters.
GameTest bodies shared by both loaders live in `common/src/gametest/java`.

Code that uses Minecraft's client classes (`net.minecraft.client.*`) lives in `client` packages: `client` in `common` (the client entrypoint, its commands and the client platform contract), `mixin/client` in `common` (listed under `"client"` in `robobuddy.client.mixins.json`) and `neoforge/client` in `neoforge` (the NeoForge client entrypoint, because `neoforge/src/main` is not split by side).
A dedicated server has no client classes, so shared and server initialization must not reference them. A `client` package marks code for the check and does not itself keep a server from loading it.
MinecraftModConventions enforces this: `./gradlew check` and `./gradlew build` run `checkSideImports`.

The easiest way to use this is:

1. Click `Use this template` and create your new repo.
2. Open the new repo's `Actions` tab.
3. Run the `Initialize Template Repo` workflow.
4. Choose `both`, `server`, or `client` for the mod side.

On a Linux system you can also clone this repo and initialise it locally with the `init.sh` script:
Local initialization requires `jq`. Metadata changes are applied as validated JSON transformations rather than text substitutions.
The script ends with `./gradlew fixStyle`, because the renamed classes change where google-java-format wraps lines and `./gradlew build` fails on unformatted code, so a JDK of the `java_version` must be on the path. If that run fails the script warns and you run it yourself before the first build. `INIT_FORMAT=false ./init.sh ...` skips it.

```shell
./init.sh [--side=both|server|client] <mod_name>
```

Where `<mod_name>` is your GitHub repo name/mod name.
The optional `--side` flag defaults to `both`.
The script records the choice as `mod_side=both|client|server`, and the convention plugin derives the Fabric source sets and GameTest tasks from that property.
Use `--side=server` to generate a server-only repo: it removes the client entrypoints, client commands, client mixins, Mod Menu and the client GameTest.
Use `--side=client` to generate a client-only repo: it removes the server entrypoints, server command, server mixin and the server GameTests on both loaders.
When the GitHub Actions workflow initializes a template repo, it uses the repo name as `<mod_name>`.
Generated packages always use `io.github.brainage04.<mod_id>`, where `<mod_id>` is sanitized from `<mod_name>` so it is safe for Fabric/NeoForge mod IDs and Java package names.

The workflow and script are designed to be run once. After successful initialization, they safely delete:
  - Leftover unused folders that are not tracked by Git (such as `common/src/main/java/io/github/brainage04/robobuddy` and `common/src/main/resources/assets/robobuddy`)
  - The `init` script after successful execution

GitHub Actions initialization preserves files under `.github/workflows`.
The workflow uses GitHub's generated `GITHUB_TOKEN`, which can push normal repo content but cannot update workflow files.
This means repos initialized through Actions keep the one-shot `init` workflow file, but `init.sh` is deleted and the workflow should not be run again.
If you run `init.sh` locally and push with your own Git credentials, the script also removes the one-shot `init` workflow. The shared client-GameTest workflow remains in every generated repo and skips execution when `mod_side=server`.

For local development after initialisation:
  - Use the Java version configured by `java_version` in `gradle.properties` (`25` by default) or newer for Gradle and Minecraft
  - `./gradlew build` builds and tests both loaders and collects the Fabric JAR (`<archives_base_name>-<version>.jar`) and the NeoForge JAR (`<archives_base_name>-neoforge-<version>.jar`) in `build/libs`. Players install exactly one of them, matching their loader, plus [Cloth Config](https://modrinth.com/mod/cloth-config) (and Fabric API on Fabric)
  - The example config (`ModConfig` in `common`) uses Cloth Config's AutoConfig: it is saved to `config/<mod_id>.json` and the example commands read their message from it. It generates a config screen, opened from Mod Menu on Fabric (Mod Menu is included as a development dependency) and from the mod list on NeoForge
  - The template includes a server command example (`ExampleCommand`) and a client command example (`ExampleClientCommand`) in `common`, registered on each loader through the platform contract
  - `./gradlew build` also fails on unformatted code (Spotless with google-java-format), on Checkstyle findings and on deprecation, unchecked and rawtypes warnings, the conventions' strict quality policy. `./gradlew fixStyle` fixes the sources

## Testing

The template includes example tests under `fabric/src/test/java` that show two useful patterns:
  - Fabric-aware tests that boot Fabric Loader and inspect loaded mod metadata
  - Plain unit tests for your own code, such as command registration

The template includes a minimal server GameTest in `common/src/gametest/java` that checks the example command was registered on the server. Fabric runs it through the `@GameTest` method in `fabric/src/gametest`. NeoForge runs it through the test function registered in `neoforge/src/gametest` and its `test_instance` data.
The production runs don't use the development classpath: other mods the packaged mod needs go in `productionRuntimeMods` (Cloth Config in `fabric/build.gradle` and `neoforge/build.gradle`).

The template also includes a minimal Fabric client GameTest that boots the client, connects to an in-process dedicated server through MinecraftModConventions's defensive client-join helper, starts the recording handshake, and checks that the client initializer ran in an in-world context.
When you initialise with `--side=client`, the generated repo keeps this client GameTest path and removes the dedicated-server GameTest path.
