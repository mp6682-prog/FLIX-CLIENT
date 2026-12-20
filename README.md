# FLIX CLIENT

This repository contains a Java desktop launcher and a Fabric client preview
for Minecraft 1.21.4, 1.21.3, 1.21.1, 1.20.6, 1.20.4, 1.19.4, 1.18.2, and
1.16.5. The preview includes a live FPS HUD on 1.21.4, downloads Minecraft
assets including audio, and can install compatible Fabric mods from Modrinth.
The first launch downloads the selected version's required sounds, music,
textures, and other resources; a count of thousands is expected on first setup.
The launcher opens to a Flix gradient sunset scene with a lightly animated,
translucent Play button and a translucent rocket launch sequence while setup
downloads are running.
The supplied Flix logo is used for the launcher window icon and sidebar.
Local/offline profiles are available; premium Microsoft sign-in is not yet
implemented.

## Current status

- Microsoft sign-in is not implemented. Selecting Premium will stop with an
  explanatory error instead of sending a placeholder token to Minecraft.
- Offline mode does not authenticate an account. Use it only for single-player
  or servers that explicitly allow offline-mode accounts; it does not bypass
  authentication on online-mode servers.
- Microsoft accounts require a separate implementation and application ID.
- The Premium account choice is shown but cannot launch until Microsoft OAuth
  is implemented and configured with an Entra public application ID.
- The FPS counter is shown in the top-right; press F8 to toggle it.
- Right Shift opens the in-game HUD menu. It includes FPS, CPS, a client TPS
  estimate, saturation, nearby TNT fuse time, and keystrokes. CPS/TPS are
  client-side estimates; the launcher cannot read a multiplayer server's TPS.
- Scene-wide motion blur is not included in this preview.
- Each Minecraft version uses its own instance/mods folder. The Flix HUD and
  local skin features in this release are built for 1.21.4 only.
- The Cosmetics page accepts a 64x64 PNG for a local-only skin preview. Other
  players will not see this skin.
- Telemetry is off by default. If enabled, it sends only the Minecraft version
  and a temporary session ID to a self-hosted stats server. See
  `stats-server/README.md`; no public server is deployed by this repository.
- Fabric API is installed automatically. The optional performance pack
  installs Sodium, Lithium, FerriteCore, ImmediatelyFast, and EntityCulling
  when compatible releases are available for the selected Minecraft version.
- The Mods page can search and install Fabric mods from Modrinth for the
  selected version, or add mod JAR files manually.
- Minecraft 1.8.9 is not included because it predates Fabric Loader.

## Build and test

Build the launcher and mod with Java 21:

```bash
gradle build
gradle :mod-reference:build
```

Run the launcher with:

```bash
java -jar build/libs/flix-client-launcher-3.2.1.jar
```

On Windows, double-click `run-launcher.bat`. The mod JAR is built at
`mod-reference/build/libs/mod-reference-0.1.0-dev.jar`. Keep the launcher and
mod JAR together in the same folder; the launcher detects the bundled mod.

## Run the launcher source

Requirements: JDK 21 or later and Gradle installed.

```bash
gradle run
```

The launcher downloads Minecraft and Fabric files from Mojang and Fabric
services. Modrinth downloads require an internet connection.

## Microsoft sign-in setup

Microsoft sign-in still needs to be implemented. It will require a Microsoft
Application (client) ID; do not put a client secret or account password in this
repository. Create an app registration in Microsoft Entra and enable public
client flows before configuring the launcher.
