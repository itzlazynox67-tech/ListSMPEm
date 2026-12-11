# PvP Lives

A Paper plugin for a two-life PvP SMP.

## Features
- Players start with two lives. Their remaining lives appear as hardcore-style heart icons below their nametag.
- Each death removes one life; players become spectators after their final death.
- Lives persist across restarts in `plugins/PvpLives/lives.yml`.
- Weapon abilities, custom sound cues, and distinct particle effects for every ability:
  - Sword: **Shift + right-click** fires three consecutive Blade Barrage slash waves with sharp attack/chime audio, critical-hit sparks, and bright slash trails. 12-second cooldown.
  - Axe: **Hit a player with an axe** to apply Frost Lock, briefly freezing them with icy particles and a glassy freeze sound. 24-second cooldown per attacker.
  - Special mace: **Right-click** to Sky Dash in the direction you look, leaving electric sparks and wind trails with a riptide sound. 8-second cooldown.
  - Trident: **Shift + right-click** activates Tidal Crash, a water-themed damaging knockback wave with splashes, bubbles, and a conduit sound. 18-second cooldown.
  - Bow: **Right-click** to charge Explosive Shot, then fire an arrow. The next arrow impact damages nearby entities without breaking blocks, with a fiery impact burst. 25-second cooldown; charge expires after 8 seconds.
  - Crossbow: **Right-click** activates Rapid Reload, temporarily applying Quick Charge III with an enchantment shimmer and crossbow sound. 20-second cooldown.
  - Shield: **Shift + right-click** activates Last Stand, briefly granting invulnerability with a totem-like burst and bright particles. 50-second cooldown. Works in either hand.
- Creator armor is assigned separate Minecraft 1.21.11 equipment asset IDs:
  - Helmet: `listsmp:creators_helmet`
  - Chestplate: `listsmp:creators_chestplate`
  - Leggings: `listsmp:creators_leggings`
  - Boots: `listsmp:creators_boots`
- Player command `/list lives toggle` switches the below-nametag heart display **globally** ON or OFF for every player. The setting is saved in the plugin config and persists across restarts.
- Public command `/listSMP items` opens a weapon menu. Clicking a weapon gives it to the player; each menu item describes its ability and activation.
- Admin command `/pvpitems mace` gives an unbreakable mace with Density V and Wind Burst II.
- Admin command `/pvpitems reset <player>` restores an online player's two lives.

## Creator armor resource-pack files

The plugin assigns the equipment asset IDs above. Add one equipment definition for each ID in the resource pack at:

```text
assets/listsmp/equipment/creators_helmet.json
assets/listsmp/equipment/creators_chestplate.json
assets/listsmp/equipment/creators_leggings.json
assets/listsmp/equipment/creators_boots.json
```

The texture images are referenced by those equipment definitions and belong under the corresponding entity equipment texture folders in `assets/listsmp/textures/`. The helmet, chestplate, and boots use the humanoid layer; leggings use the humanoid_leggings layer.

## Build
Run `gradle build` with Java 21. The jar is generated in `build/libs`.

## Notes
This is an initial implementation and has not yet been confirmed by a successful build or in-game test. Test it on a staging server before using it on a live world. Cooldowns and ability values can be tuned after PvP playtesting.
