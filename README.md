# FLIX CLIENT

This repository contains a Java desktop launcher and a small Fabric mod preview.
The launcher can launch offline-mode instances for testing; Microsoft account
authentication is not included.

## Current status

- Microsoft sign-in is not implemented. Selecting Microsoft will stop with an
  explanatory error instead of sending a placeholder token to Minecraft.
- Offline mode does not authenticate an account. Use it only for single-player
  or servers that explicitly allow offline-mode accounts; it does not bypass
  authentication on online-mode servers.
- Microsoft accounts require a separate implementation and application ID.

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
`mod-reference/build/libs/mod-reference-0.1.0-dev.jar`.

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
