# Sable for Minecraft 26.1.2

This build targets Minecraft 26.1.2, NeoForge 26.1.2.122, and Java 25. Upstream attribution and the original license are preserved in the repository and packaged artifact.

## Build

Set `JAVA_HOME` to a Java 25 installation, then run from the repository root:

```sh
./port-26.1.2/gradlew -p port-26.1.2 jar
```

The artifact is `port-26.1.2/build/libs/sable-port-2.0.6-port26.1.2-perf1.jar`.

Compile-time dependencies are read from the ignored `.local-deps` and `.local-deps/bootstrap` directories inside this build project. The build also uses the native Veil artifact built in the sibling `veil-port` project. Optional integration APIs are compile-only; they are not bundled as runtime mods.

## Runtime dependencies

Install the matching 26.1.2 builds of:

- Sable Companion 1.6.0-port26.1.2 or a compatible newer version.
- Veil 4.5.2-port26.1.2 or a compatible newer version.
- ImGuiMC on clients, as required by Veil.

The Sable artifact includes its Rapier physics natives and both native/static physics-provider registrations. It excludes validation fixtures and development logs. Create, Sodium, Iris, and Jade remain optional integrations; install their matching Minecraft and loader builds when using them.

## Isolated verification

The full verification modes use disposable worlds and separate runtime directories. The dedicated-server fixture binds loopback on an ephemeral port. They do not use a launcher instance or a remote gameplay server.

```sh
# Complete source build, native physics, block transfer, tracking and mesh checks
./port-26.1.2/gradlew -p port-26.1.2 -PportFullCheck -PportStructureCheck runPortClient

# Verify the production JAR after building it
./port-26.1.2/gradlew -p port-26.1.2 -PportFullCheck -PportPackagedCheck -PportStructureCheck runPortClient

# Dedicated server
./port-26.1.2/gradlew -p port-26.1.2 -PportFullCheck -PportDedicatedCheck runPortServer
```

Additional integration switches are `portCreateCheck`, `portSodiumCheck`, `portIrisCheck`, and `portJadeCheck`. Their corresponding runtime dependency JARs must be available locally. `portReloadCheck`, together with `portStructureCheck`, reopens the previously generated fixture world and verifies its saved structure and inventory.

Runtime verification also requires an available Java 21 toolchain for ModDev's asset utility. Configure Gradle toolchain discovery when it is installed outside the usual locations. Verification source sets are explicitly blocked from production packaging.

## Attribution

Sable was created by [RyanHCode](https://github.com/ryanhcode/sable). This is an unofficial port. See `LICENSE.md`, `LICENSES/UPSTREAM.md`, and the bundled Rapier license for the original terms and credits.

## Optimization candidate

The perf1 candidate passed an isolated packaged client test with native physics, structure transfer, player collision, client meshes and buffer-pool disposal. In a matched Sodium-only fixture, Sable-owned GPU arena reservations decreased from 416 MiB to 98 MiB and native entity render extraction allocations decreased from 5913.49 to 5024.88 bytes per extraction (5000 samples after 2000 warmup iterations, both versions tested as packaged JARs). These measurements describe reserved GPU memory and render-thread allocations, not total process RAM or an FPS improvement. The same packaged candidate also passed dedicated-server startup and saved-world reload checks, restoring the moving structure, chest inventory and player collision state. The previously tested baseline remains available separately.

The pool and renderer lifecycle changes preserve Minecraft-owned buffers and safely dispose idle and late-returned Sable-owned buffers. No experimental multithreaded renderer is enabled by these changes.

For isolated verification of a different compatible native Veil artifact, pass `-PportVeilJar=<path-to-veil-jar>`. The default remains the previously verified sibling baseline artifact.

A paired packaged run of optimized Sable and optimized Veil also passed with Create, Sodium, Iris (shaderpacks disabled), and Jade. This verified native physics, structure transfer, player standing collision, client meshes and owned-pool disposal.
