# FLIX CLIENT

This repository contains a Java desktop launcher and a Fabric client preview
for Minecraft 1.21.4. The preview includes a live FPS HUD and can install
compatible Fabric mods from Modrinth. Microsoft account authentication is not
included.

## Current status

- Microsoft sign-in is not implemented. Selecting Microsoft will stop with an
  explanatory error instead of sending a placeholder token to Minecraft.
- Offline mode does not authenticate an account. Use it only for single-player
  or servers that explicitly allow offline-mode accounts; it does not bypass
  authentication on online-mode servers.
- Microsoft accounts require a separate implementation and application ID.
- The FPS counter is shown in the top-right; press F8 to toggle it.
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
java -jar build/libs/flix-client-launcher-3.0.0.jar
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
