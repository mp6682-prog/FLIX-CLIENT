# FLIX CLIENT

This repository contains a Java desktop launcher and a Fabric client preview
for Minecraft 1.21.4. The preview includes a live FPS HUD, downloads Minecraft
assets including audio, and can install compatible Fabric mods from Modrinth.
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
- The Cosmetics page accepts a 64x64 PNG for a local-only skin preview. Other
  players will not see this skin.
- Telemetry is off by default. If enabled, it sends only the Minecraft version
  and a temporary session ID to a self-hosted stats server. See
  `stats-server/README.md`; no public server is deployed by this repository.
- Fabric API is installed automatically for the HUD. Sodium is installed when
  its optimization option is enabled.
- The Mods page can search and install Fabric mods from Modrinth for Minecraft
  1.21.4, or add mod JAR files manually.

## Build and test

Build the launcher and mod with Java 21:

```bash
gradle build
gradle :mod-reference:build
```

Run the launcher with:

```bash
java -jar build/libs/flix-client-launcher-3.1.0.jar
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
