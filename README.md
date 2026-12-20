# FLIX CLIENT

This repository currently contains the Flix launcher source code. It is an early
source preview, not a ready-to-play client download.

## Current status

- The Flix client mod JAR is not included, so the launcher cannot install or run
  the Flix client yet.
- Microsoft sign-in is not implemented. Selecting Microsoft will stop with an
  explanatory error instead of sending a placeholder token to Minecraft.
- Offline mode does not authenticate an account. Use it only for single-player
  or servers that explicitly allow offline-mode accounts; it does not bypass
  authentication on online-mode servers.
- No installable release has been published. A release can be prepared after
  the mod JAR and working Microsoft sign-in are available.

## Run the launcher source

Requirements: JDK 21 or later and Gradle installed.

```bash
gradle run
```

The launcher downloads Minecraft and Fabric files from Mojang and Fabric
services. The Flix mod itself must be supplied separately as a JAR.

## Microsoft sign-in setup

Microsoft sign-in still needs to be implemented. It will require a Microsoft
Application (client) ID; do not put a client secret or account password in this
repository. Create an app registration in Microsoft Entra and enable public
client flows before configuring the launcher.
