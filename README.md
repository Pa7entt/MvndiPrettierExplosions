# MvndiPrettierExplosions

Stunning realistic tnt &amp; explosion visuals. A visual overhaul to explosions with respect for fps, lag, and protection plugins.

Vanilla Minecraft explosions are anticlimactic and pretty lackluster. This plugin overhauls visuals on tnt, creepers, exploding beds, and more. Blocks launch away from the explosion and then smash to bits when they land. Drops remain the same and the explosions themselves are not modified.

![showcase gif](https://media4.giphy.com/media/v1.Y2lkPTc5MGI3NjExZjIxYmM1N2EwMTM3YjZhZjQwMzU4ZDQyZmZlYTVlMzg5MjdjNzdjZSZlcD12MV9pbnRlcm5hbF9naWZzX2dpZklkJmN0PWc/EkeFuFUnjW1OSmqENU/giphy.gif)

## Compatibility

* Paper &amp; Folia on versions **1.21.x**
* Java 21 or newer
* Optional soft-dependency integration with **MvndiSiege** (MvndiSiegeWeapons)

## Features

* **Plug and play**; just drop the plugin into your server, no need to spend time configuring things if you don't want to
* **Ultra customizable**; choose which types of explosions are affected, set a world whitelist/blacklist (or affect all worlds), and more
* **Mindful of lag**; the plugins visuals will cap themselves to prevent fps and server lag with from big explosions
* **Respects protection plugins**; the actual explosions remain up to your server to handle, the plugin just creates the pretty visuals. If another plugin blocks the explosion, KPE won't create any visuals
* **MvndiSiege integration**; automatically turns MvndiSiege cannonball, trebuchet boulder, and catapult stone impacts into realistic flying debris when MvndiSiege is installed

## Commands & Permissions

- **/prettierexplosions** (pe): base command for the plugin, shows version
- **/pe reload**: reload & update changes to the config file [permission: *prettierexplosions.reload*]

## Config

```yaml
prettify:
  tnt-explosions: true
  bed-explosions: true
  creeper-explosions: true
  windcharge-explosions: false
  other-explosions: true

extra-visuals: true
realistic-trajectories: true
visual-cap-in-blocks: 185
remain-as-blocks-percentage: 60

list-type: whitelist
world-list:
  - "world"
  - "world_nether"
  - "world_the_end"

siege-weapons:
  enabled: true
  velocity-multiplier: 1.25
  max-affected-blocks: 512
  max-debris-per-explosion: 120
  blocks-per-tick: 40
```

## MvndiSiege Integration Notes

`PrettierExplosions` soft-depends on `MvndiSiege` (`softdepend: [MvndiSiege]`) and activates the siege hook only when `MvndiSiege` is enabled. Both plugins remain fully functional standalone if the other is absent.

### How It Works
`MvndiSiege`'s `ProjectileUtil` breaks blocks directly via `Block#breakNaturally()` inside `ProjectileHitEvent` (`EventPriority.LOW`) instead of firing `EntityExplodeEvent` or `BlockExplodeEvent`. To keep `MvndiSiege` unmodified while respecting Towny/SiegeWar protection and `MvndiSiege`'s own break RNG:
1. At `ProjectileHitEvent` (`EventPriority.LOWEST`, `ignoreCancelled = true`), `PrettierExplosions` snapshots solid candidate blocks inside `MvndiSiege`'s directional slice volume (capped by `siege-weapons.max-affected-blocks` and Folia region ownership).
2. At `ProjectileHitEvent` (`EventPriority.MONITOR`), `PrettierExplosions` diffs that snapshot and spawns `FallingBlock` debris (`setDropItem(false)`) only for blocks that actually turned to air, launching wall/crater debris outward into open air (or out both sides when punching cleanly through thin walls) while spreading large impacts across ticks (`blocks-per-tick`) and sharing the global `visual-cap-in-blocks` cap.

### Coupling & Diagnostics
If a future `MvndiSiege` update breaks the integration, check these contracts in `MvndiSiege`'s `ProjectileUtil`:
- **Event & priority**: `ProjectileHitEvent` must run after `LOWEST` and before `MONITOR` (currently `EventPriority.LOW`).
- **Projectile PDC keys**:
  - `mvndiequipment-projectile:tag` (`STRING`: `"cannonball"`, `"boulder"`, `"stones"`)
  - `mvndiequipment-projectile:explode` (`FLOAT`)
  - `mvndisiege:ship_explosion` (`BOOLEAN`, optional `4.0x` ship multiplier flag)
- **`MvndiSiege` `config.yml` keys read dynamically**: `disable_explosions`, `ship_weapons_destruction_multiplier`, and `cannonball|boulder|stones.{radius, penetration}` (missing/invalid keys log a single warning and fall back to defaults).

## Compile

Requires Java 21 & Maven

```
1. git clone https://github.com/Pa7entt/MvndiPrettierExplosions
2. mvn clean package
```

Compiled jar will be in the `/target` directory.

## Support

If you have any questions, suggestions, or just want to say hi you can join my Discord server here: https://discord.com/invite/HKnDTRj
