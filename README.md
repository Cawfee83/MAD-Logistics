# MAD-Logistics
MAD: Logistics — Warehouse management, physical item transportation, and courier-driven automation for Minecraft. Part of Modular Automated Design (MAD).


## Warehouse preview · 0.1.2

The Distribution Hall includes eight four-tier racks for 32 player-supplied double chests, a storage display and four basement backpack stations. Courier residents, deliveries and Refined Storage integration are planned.

Requires Minecraft 1.21.1, NeoForge 21.1.x and MAD Core 0.1.5 or later in the 0.1 series. MAD Farming is optional.

## Try the hall

In Creative, choose a flat test site with a 14 × 17 footprint and five layers of ordinary ground. Place a Warehouse Controller and three MAD Core corner foundations at the corners of a 5 × 5 square. Sneak and right-click the controller with an empty hand to preview, then use the arrows and Page Up or Page Down to move. Hold Shift for five-block steps. Use R or Shift+R to turn, H to toggle the roof, - or = to adjust opacity and Home to reset the offset. Enter builds and Esc cancels. Place a redstone block directly under the final controller to light it. Place double chests facing the aisle. Right-click the controller to inspect the racks.

## Build

Use JDK 21. Run `.\gradlew.bat clean build` on Windows or `./gradlew clean build` on Linux and macOS. The build runs the four-orientation hall checks and writes the mod to `build/libs/`. See [HANDOFF.md](HANDOFF.md) for the development checkpoint.
