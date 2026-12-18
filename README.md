<p align="center">
  <img src="docs/images/banner.jpg" alt="PlanCraft" width="100%">
</p>

<p align="center">
  <a href="https://github.com/Drastix235/plancraft/releases/latest"><img src="https://img.shields.io/github/v/release/Drastix235/plancraft?label=download&color=2f6fb3&style=for-the-badge" alt="Download"></a>
  <img src="https://img.shields.io/badge/Minecraft-26.3-62b47a?style=for-the-badge" alt="Minecraft 26.3">
  <img src="https://img.shields.io/badge/Fabric-0.20.1+-dbd0b4?style=for-the-badge" alt="Fabric">
  <img src="https://img.shields.io/badge/side-client%20only-8a63d2?style=for-the-badge" alt="Client only">
</p>

<p align="center">
  <b>Pick a build, it appears as a ghost in front of you, and all you have to do is place the blocks.</b><br>
  Like Litematica, but with <b>its own library of 41 builds</b>: nothing to download, nothing to look up online.
</p>

> The mod is in English and French: screens, build names and descriptions follow your game language (French if the game is in French, English otherwise).

---

## ✨ At a glance

<p align="center">
  <img src="docs/images/chantier.jpg" alt="A chalet under construction, shown as a ghost" width="100%">
</p>

- 🏠 **Built-in library**: houses, towers, farms, Nether portal, level 30 enchanting table, beacons, pixel art…
- 👻 **Ghost rendering** of the blocks to place, right in the world.
- 📋 **Block list on the side of the screen**, updated in real time as you build.
- 🎒 **Colors based on your inventory**: <span>🟢 you have enough · 🟡 you're short · 🔴 you have none</span>.
- 🟥 **Mistakes highlighted**: a wrong block shows in red, a wrong orientation in orange. A correctly placed block disappears from the ghost.
- ⌨️ **One key to show, one key to hide.**
- 💾 The build is **remembered for each world, server and dimension**.
- ⚡ **Highly optimized** (see below).

---

## 📚 The library

<p align="center">
  <img src="docs/images/bibliotheque.jpg" alt="Library screen" width="100%">
</p>

Search, category filter, **top and front previews**, size, block count and the **full list of materials** before you even start.

| Category | Builds |
|---|---|
| 🏡 **Houses** | Survivor's cabin · Village house · Stone chalet · Birch house · Large farmhouse · Modern house · Desert house · Igloo |
| 🗼 **Towers** | Watchtower · Lighthouse · Castle tower · Mage tower |
| 🌾 **Farms** | Wheat field · Sugar cane · Pumpkins and melons · Vegetable garden · Animal pen |
| 🛠️ **Utilities** | Nether portal (plain and decorated) · Level 30 enchanting table · Level 1 to 4 beacons · Full workshop · Storage room · Brewing station |
| 🏰 **Structures** | Well · Fountain · Stone bridge · Castle rampart · Pyramid |
| 🌳 **Decoration** | Lamppost · Flower garden · Giant oak · Entrance arch |
| 🎨 **Pixel art** | Creeper head · Heart · Diamond sword · Mushroom · Smiley |

> Already have files? Drop your **`.litematic`**, **`.schem`** (WorldEdit) or **`.nbt`** (structure block) files into `.minecraft/config/plancraft/schematics/`, then click **Reload**: they show up in the *My schematics* category.

---

## 🧱 Build layer by layer

<table>
  <tr>
    <td width="50%"><img src="docs/images/couches.jpg" alt="Layer by layer view"></td>
    <td width="50%"><img src="docs/images/tour.jpg" alt="Half-built castle tower"></td>
  </tr>
  <tr>
    <td align="center">"Up to layer" mode: you only see what needs to be placed now. The misplaced gold block is shown in red.</td>
    <td align="center">A 784-block castle tower at 38%. The list tells you exactly what's left.</td>
  </tr>
</table>

## 🎛️ Build settings

<p align="center">
  <img src="docs/images/reglages.jpg" alt="Settings screen" width="100%">
</p>

Move the build block by block (<kbd>Shift</kbd> + click = 10 blocks), place it on the block you're looking at, rotate it, mirror it, choose which layer to show… The game stays visible behind, so you see the build move live.

---

## ⌨️ Keys

All of them can be changed in *Options → Controls → PlanCraft*.

| Key | Action |
|:---:|---|
| <kbd>B</kbd> | Open the library |
| <kbd>V</kbd> | **Show** the build |
| <kbd>N</kbd> | **Hide** the build |
| <kbd>K</kbd> | Build settings |
| <kbd>G</kbd> | Move the build to the targeted block |
| <kbd>R</kbd> | Rotate 90° |
| <kbd>↑</kbd> <kbd>↓</kbd> <kbd>←</kbd> <kbd>→</kbd> | Forward / back / left / right (relative to where you look) |
| <kbd>Page ↑</kbd> <kbd>Page ↓</kbd> | Up / down |
| *(unbound)* | Mirror |

---

## 📦 Installation

1. Install **[Fabric Loader](https://fabricmc.net/use/)** 0.20.1 or later for **Minecraft 26.3**.
2. Put **[Fabric API](https://modrinth.com/mod/fabric-api)** in your `mods` folder.
3. Download **`plancraft-1.1.0.jar`** from the [Releases](https://github.com/Drastix235/plancraft/releases/latest) and put it in `mods` too.
4. Launch the game and press <kbd>B</kbd>.

The mod is **100% client-side**: it works in single player and on any server, with nothing to install on the server.

---

## ⚡ Why it doesn't lag

- **Compact storage**: each build fits in a palette and an array of `short`. All 41 builds load in ~30 ms.
- **Progressive checking**: at most 20,000 blocks compared with the world per tick, starting **around the player** (instant feedback when you place a block). Material counters are updated **incrementally**, never fully recomputed.
- **Rendering in 16×16×16 sections**: each section keeps its mesh ready to use and **is only rebuilt when one of its blocks changes**.
- **Hidden faces removed** between solid blocks, **already placed blocks not drawn**, sections out of view or too far away skipped.
- **3 ms per frame budget** for rebuilds: no stutter, even on a large build.

---

## 🛠️ Building from source

Java 25 required.

```bash
./gradlew build                 # → build/libs/plancraft-1.1.0.jar
./gradlew runClientGameTest     # automated in-game test (creates a world, places a build, takes screenshots)
python tools/gen_library.py     # regenerates the built-in library
```

The built-in builds use the **`.plan`** format (readable JSON: palette + character layers), generated by [`tools/gen_library.py`](tools/gen_library.py). Adding a build takes a few lines of Python. Built-in builds are written in French; their English names and descriptions are in [`library_en.json`](src/main/resources/assets/plancraft/library_en.json).

## 📄 License

[MIT](LICENSE)
