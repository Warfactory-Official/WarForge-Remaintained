# Changelog

## 2.6.0

- Menus and inventory buttons: stock look by default. Resource packs choose it in `assets/warforge/ui_theme.json` (`panelStyle`: `vanilla` or `plates`).
- New claim, reinforced claim, citadel and siege camp models in vanilla textures; they face the placer. Reinforced claim shows its flag.
- `Whole World Claim Map` defaults to false. Existing configs keep their value.
- Shared faction map: terrain explored by members, on JourneyMap and Xaero.
- Create Big Cannons: explosions, block edits and fluid fire respect claim protection.
- WF Chat: faction and ally channels. Optional dep `wfchat`.
- `/f fob establish|warp`.
- Bundled flags ship again.
- `Disable Ender Chest` (default false) back; the chest stays in place.
- Inventory buttons: configurable anchor (LEFT default, RIGHT, TOP, BOTTOM) and offsets in the client config; LEFT no longer sits under the potion-effect list.
- TOP-anchored HUD (siege, area, vein) starts below boss bars.
- 1.20.1/1.21.1: claim borders no longer visible through terrain under Sodium.
- Flashback: WarForge server logic inert on the replay server (replay crash, erased borders). Recordings store full claim state per snapshot: borders correct on open, after seeks, and away from the recorded player (needs `Whole World Claim Map`). Older recordings lack it.

## 2.4.3

- FTB Teams/FTB Quests: faction = FTB party team (same UUID); membership, leader, name, colour mirrored. Optional dep `ftbteams`.
