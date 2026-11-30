<p align="center">
  <img src="docs/banner.jpg" alt="EmoteStage Banner" width="100%">
</p>

<h1 align="center">EmoteStage</h1>

<p align="center">
  <strong>Sleek dark-translucent 3D Gallery, Split-View interactive preview, and performance optimization addon for <a href="https://github.com/KosmX/emotes">Emotecraft</a>.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-1.20.1-brightgreen" alt="Minecraft 1.20.1">
  <img src="https://img.shields.io/badge/Loaders-Fabric%20%7C%20Forge-blue" alt="Fabric & Forge">
  <img src="https://img.shields.io/badge/Side-Client--Only-orange" alt="Client-Only">
  <img src="https://img.shields.io/badge/License-GPL--3.0--or--later-lightgrey" alt="License GPL-3.0">
</p>

---

## Features

- **Dark-Translucent Gallery UI:** Replaces the default Emotecraft emote list with a clean, 80% black translucent multi-column card gallery with smooth hover animations.
- **Interactive Split-View 3D Stage:** Click any emote to smoothly transition into a 3-column gallery on the left and a rotatable, looping 3D character preview stage with emote details on the right.
- **Config Corner 3D Preview:** Adds a live 3D corner preview overlay inside the Emotecraft configuration menu.
- **Performance Optimizations:** Uses cached emote indexing (`EmoteCacheManager`) and a pooled 3D preview renderer (`PooledEmotePreviewRenderer`) to keep large emote libraries smooth and responsive.
- **Client-Side Only:** Works on both Fabric and Forge `1.20.1` without needing to be installed on the server.

## Requirements

- **Minecraft:** `1.20.1`
- **Mod Loader:** Fabric Loader `>= 0.15.0` (with Fabric API) **or** Forge `>= 47`
- **Required Dependency:** [Emotecraft](https://github.com/KosmX/emotes) `>= 2.2.0`

## Installation

1. Download the appropriate `.jar` for your loader (`fabric` or `forge`) from the [Releases](https://github.com/Maskbuild/EmoteStage/releases) page.
2. Place it into your `.minecraft/mods` folder alongside **Emotecraft** (and Fabric API if using Fabric).
3. Launch Minecraft and open your Emotecraft menu!

## Building from Source

```bash
./gradlew build
```

Built jars will be located in:
- `fabric/build/libs/emotestage-<version>-fabric.jar` (or `emotestage-<version>.jar`)
- `forge/build/libs/emotestage-<version>-forge.jar` (or `emotestage-<version>.jar`)

## Credits & License

- Built as a client-side UI addon for **[Emotecraft](https://github.com/KosmX/emotes)** by KosmX.
- Licensed under the **GNU General Public License v3.0 or later (GPL-3.0-or-later)**. See [LICENSE](LICENSE) for full details.
