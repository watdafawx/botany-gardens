<p align="center">
  <img src="docs/banner.gif" alt="Botany Gardens" width="100%" />
</p>

<h1 align="center">Botany Gardens</h1>

<p align="center">
  <strong>9 Botany Pots in the footprint of 1 block.</strong><br/>
  NeoForge 1.21.1 addon for <a href="https://github.com/Darkhax-Minecraft/BotanyPots">BotanyPots</a>.
</p>

<p align="center">
  <a href="https://github.com/watdafawx/botany-gardens/releases/latest">
    <img src="https://img.shields.io/github/v/release/watdafawx/botany-gardens?style=flat-square&color=4c9a2a" alt="Latest Release" />
  </a>
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-52a535?style=flat-square" alt="Minecraft 1.21.1" />
  <img src="https://img.shields.io/badge/Loader-NeoForge-d96b27?style=flat-square" alt="NeoForge" />
  <img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT License" />
</p>

---

## Overview

<table>
  <tr>
    <td width="160" align="center">
      <img src="docs/icon.gif" alt="Botany Gardens Icon" width="140" />
    </td>
    <td>
      <strong>Botany Gardens</strong> adds a shallow 3&times;3 planter tray that houses <strong>9 virtual Botany Pots</strong> in a single block space.<br/><br/>
      Insert any pot item you own into each cell — vanilla Basic or Hopper pots, <em>Botany Pots Tiers</em> (Elite / Ultra / Mega), or <em>PowerPots</em> — and each cell grows, renders, and harvests just like the real block.
    </td>
  </tr>
</table>

---

## Blocks

### Garden Pot
- **3&times;3 Grid in 1 Block**: Houses up to 9 independent cells, each with its own pot kind, soil, seed, tool, and enable/disable toggle.
- **Single FE Port**: One energy connection powers every Power-Pot cell inside the garden. Cells automatically stop drawing power when idle or when the output bank is full.
- **15-Slot Output Bank**: Shared harvest output with hopper/pipe extraction (pipes can only pull from output slots, never steal seeds, soil, pots, or upgrades).
- **Modern GUI (Fox UI)**: Clean light & dark themes (using AE2 textures when Applied Energistics 2 is installed), per-screen GUI scale, live FE &amp; FE/t readout, cell status overview, and a dedicated upgrade column.

### Dimensional Garden Pot
- Same 3&times;3 planter tray with a dark obsidian-slate &amp; cyan/violet dimensional look.
- Right-click to bind to a **[Dim Storage](https://modrinth.com/mod/dimstorage)** frequency — every hopper-kind cell redirects its harvests straight into your bound dimensional storage instead of filling the local output bank.

---

## Global Upgrades

Upgrades apply across all 9 cells in a garden regardless of pot tier. All modifiers are configurable in `config/botanygardens-common.toml`.

| Icon | Upgrade | Effect |
| :---: | :--- | :--- |
| <img src="src/main/resources/assets/botanygardens/textures/item/speed_upgrade.png" width="32" /> | **Speed Upgrade** | Increases crop growth speed across all cells. |
| <img src="src/main/resources/assets/botanygardens/textures/item/output_upgrade.png" width="32" /> | **Output Upgrade** | Multiplies harvest output drops. |
| <img src="src/main/resources/assets/botanygardens/textures/item/energy_upgrade.png" width="32" /> | **Energy Upgrade** | Reduces FE/t consumption for Power-Pot cells. |
| <img src="src/main/resources/assets/botanygardens/textures/item/fortune_upgrade.png" width="32" /> | **Fortune Upgrade** | Grants bonus Fortune rolls on harvest (capped in config). |

---

## Dependencies & Integrations

| Mod | Requirement | Integration |
| :--- | :---: | :--- |
| **[BotanyPots](https://github.com/Darkhax-Minecraft/BotanyPots)** + **Bookshelf** | **Required** | Core crop, soil, and pot recipe rules. |
| **[Botany Pots Tiers](https://github.com/starforcraft/Botany-Pots-Tiers)** | Optional | Use Elite, Ultra, and Mega pots inside any cell. |
| **[PowerPots](https://github.com/Absenteewings90/PowerPots)** | Optional | Use Power Pots inside cells, powered by the garden's FE port. |
| **[Dim Storage](https://modrinth.com/mod/dimstorage)** | Optional | Enables Dimensional Garden Pot frequency binding &amp; direct export. |
| **Jade** | Optional | Hover tooltip showing active cells, seed names/progress, and FE + FE/t. |
| **Applied Energistics 2** | Optional | Automatically uses AE2's light/dark textures in the Garden Pot GUI. |

---

## Configuration

Balance settings (energy capacity, max receive, export period, all 4 upgrade modifiers, and Fortune cap) live in `config/botanygardens-common.toml` (generated on first launch). See [`ModConfig.java`](src/main/java/dev/mikey/botanygardens/config/ModConfig.java) for defaults.

---

## Building

```bash
# Windows (auto-detects JDK 21 in toolchain\ or sibling projects)
build.bat build

# Or directly with Gradle (JDK 21)
./gradlew build
```

For full technical details on how virtual cells, rendering, and mod compat work under the hood, see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
