# BTW Locator Bar (Minecraft 1.6.4 · Legacy Fabric · BTW CE 3.1.1)

Player Locator Bar (Minecraft 1.21.6 style with live player skin heads) and personal Waypoints built specifically for **Minecraft 1.6.4** on **Legacy Fabric** and **Better Than Wolves Community Edition (BTW CE 3.1.1)**.

## Independent Modules

1. **`btw-locator-server`** (`environment: "*"`):
   - Install on Dedicated Servers or alongside the client for Integrated Server / Open to LAN.
   - Strict Opt-In protocol (`BTWLoc|Hello`, `BTWLoc|Names`, `BTWLoc|Sync`) — vanilla clients without the mod connect normally and never receive custom payload packets.
   - Privacy-safe sync every 5 ticks: transmits only `short playerId`, `float azimuth`, `byte distanceTier`, and `byte verticalState` (zero raw `X, Y, Z` coordinates).
   - Server-side `/gamerule locatorBar` (default `true`) and 100% server-side stealth filtering (same dimension, alive, not sneaking, not invisible, not wearing `Item.skull`, Vanilla pumpkins, or BTW CE 3.1.1 `BTWBlocks.carvedPumpkin` / `freshPumpkin` / `jackOLantern`).

2. **`btw-locator-client`** (`environment: "client"`):
   - Works standalone in Singleplayer or on servers without `btw-locator-server` (Waypoints only), and unlocks live player skin heads on servers with `btw-locator-server`.
   - Press **`B`** (rebindable in Controls) to open `GuiWaypointManager` — quick-save current spot with 4 icons (House, Mine, Star, Flag), 8 colors, pagination, per-world/per-server JSON persistence under `.minecraft/config/btw-locator/waypoints/`, and zero raw coordinates shown in UI.
   - Surgical `GuiIngame` Mixin swapping only the `182x5` XP bar (`y = height - 29`) without disturbing BTW status text, automatically restoring the XP bar + level for 100 ticks (5s) whenever XP changes.
   - Pure OpenGL 1.1 (`GL11` + `Tessellator`) rendering compatible with GL4ES / Mali-G68.

## Build Instructions

Requires **JDK 17**:

```bash
chmod +x gradlew
./gradlew build
```

Remapped output JARs:
- `btw-locator-server/build/libs/btw-locator-server-1.0.0.jar`
- `btw-locator-client/build/libs/btw-locator-client-1.0.0.jar`
