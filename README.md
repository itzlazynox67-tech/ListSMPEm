# PvP Lives

A Paper plugin for a two-life PvP SMP.

## Features
- Players start with two lives, shown as heart icons in the action bar rather than a numeric counter.
- Each death removes one life; players become spectators after their final death.
- Lives persist across restarts in `plugins/PvpLives/lives.yml`.
- Weapon abilities:
  - Sword: Blade Breaker, a short-range damaging slash.
  - Axe: Frost Lock, briefly freezes the targeted player or mob.
  - Special mace: Sky Dash, launches the holder in the direction they look.
  - Trident: Tidal Crash, a water-themed damaging knockback wave.
  - Bow: Explosive Shot, damages nearby entities on impact without breaking blocks.
  - Crossbow: Rapid Reload, temporarily applies Quick Charge III.
  - Shield: Last Stand, briefly grants invulnerability with a long cooldown.
- Admin command `/pvpitems mace` gives an unbreakable mace with Density V and Wind Burst II.
- Admin command `/pvpitems reset <player>` restores an online player's two lives.

## Build
Run `gradle build` with Java 21. The jar is generated in `build/libs`.

## Notes
This is an initial implementation. Test it on a staging server before using it on a live world. Cooldowns and ability values can be tuned after PvP playtesting.
