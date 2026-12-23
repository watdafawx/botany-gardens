# Changelog

## Unreleased

- Bundles [Fox UI 1.4.0](https://github.com/watdafawx/Fox-UI/releases/tag/v1.4.0). Your theme and GUI scale carry over.
- New Frosted Glass switch in the Display popover: see-through panels in light or dark, with the world blurred behind the Garden Pot screen.
- The popover uses Fox UI's shared look, without a drop shadow. Clicking outside it only closes it; a stack on the cursor is no longer at risk from that click's release.

## 0.6.3

- Bundle the animated `botanygardens.gif` mod icon in the JAR and point `logoFile` to it so launchers (such as Hopper) play the animated icon.

## 0.6.2

- New mod icon matching the 3x3 planter tray Garden Pot model and textures (plus an animated icon showing both Garden Pot and Dimensional Garden Pot growth, harvest, and dimensional poof).
- New animated README hero banner featuring both the Garden Pot and Dimensional Garden Pot.

## 0.6.1

- Bundles [Fox UI 1.0.0](https://github.com/watdafawx/Fox-UI/releases/tag/v1.0.0). No separate library download is needed.
- The Garden Pot screen gets the open settings gear, thinner icons, and improved alignment. Your theme and scale preferences carry over.
- The interface takes inspiration from Applied Energistics 2 by Team AppliedEnergistics and the AE2 Darkmode 1.4 resource pack. Both are optional.

## 0.6.0

- New Garden Pot screen: AE2-style look with light and dark themes (uses AE2's own textures when AE2 is installed). A display cog in the corner opens a Display popover with the theme and a per-screen GUI scale; Ctrl+click flips light/dark and Shift+click steps the scale.
- New screen layout: energy readout with a full-width bar, upgrades beside your inventory, a 15-wide output bank, and a cell status map (growing, paused, empty, output full) with how full the output bank is. The panel is shorter and fits 1080p at GUI scale 4.
- Each cell's enable toggle is now a tick box.
- New Garden Pot and Dimensional Garden Pot look: a shallow planter tray with a 3x3 grid of wells, each holding its mini pot and plant. The block is now 5/16 tall, and its outline and collision match.
- New upgrade item icons and empty-slot hints, readable on light and dark themes.

## 0.5.5

- Fixed: seeds whose crop depends on the stack's data now grow in the Garden Pot, e.g. Mystical Everything's Everything Crop seed (each cell grows and harvests its own resource, matching a regular Botany Pot). The Garden Pot now resolves crops and soils through Botany Pots' per-stack crop/soil override, and caches them per seed/soil item *and* data instead of by item alone.
- Fixed: shift-clicking such a seed into the Garden Pot now works.

## 0.5.4

- The mod's author is now watdafawx (it was mikey).

## 0.5.3

- New mod icon: a 3x3 grid of Botany Pots, based on the Botany Pots logo.

## 0.5.2

- Added Botany Pots crops for 29 more Mystical Overgrowth seeds (antimony, bauxite, titanium, tungsten, time crystal, spawner, shulker and more).
- Added support for Roost chicken food seeds, tiers 1 to 9.
- Hoppers and pipes can now only pull from a Garden's output slots. They can no longer insert items or take seeds, soil, pots, tools or upgrades out.
- Cells pause growing (and stop using FE) while the output bank is full, then resume as soon as a slot frees up. Nothing is lost.
- Fixed Power Pot cells using FE with nothing planted.
- FE per tick usage now shows in the GUI and the Jade tooltip, and Jade shows each cell's seed name.
- Added a common config file (`config/botanygardens-common.toml`).
- Renamed the mod from Garden Pots to Botany Gardens.
