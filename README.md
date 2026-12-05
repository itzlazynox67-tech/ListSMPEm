# Empyrean

A Paper plugin foundation for the ListSMP elemental-book survival system.

## Requirements
- Minecraft/Paper 1.21.11
- Java 21
- Gradle

## Build
Run:

```bash
gradle build
```

The plugin JAR will be in `build/libs/`. Put it in the server's `plugins/` folder and restart.

## Included in this first implementation
- Six permanent elements assigned once on first join: Fire, Water, Earth, Air, Demonic, Divine.
- One-time first-join book roll, with configurable chances in `config.yml`. Defaults: no book 70%, Tier 1 15%, Tier 2 8%, Tier 3 4%, Tier 4 2.9%, Tier 5 0.1%.
- Element identity is stored separately from book identity. Any Tier 1-5 book can raise a player's tier, but cannot change their element. Equal/lower books do nothing. Tier 6 books cannot be used to upgrade.
- Three active ability inputs: right-click, shift + right-click, and shift + swap-hand (F).
- Initial element passives and ability effects, cooldowns, basic lives tracking, final-life book drop, and admin commands.

## Commands
- `/lives` — show your lives.
- `/lives check <player>` — admin: check an online player's lives.
- `/lives set <player> <amount>` — admin: set online player's lives.
- `/lives revive <player>` — admin: restore starting lives to an online player.
- `/empyrean give <player> <element> <tier>` — admin: give an online player an element book.
- `/empyrean reload` — admin: reload configuration.

## Important development notes
This is an initial playable foundation, not the finished 36-book design. Ability effects are currently shared by element across tiers, with tier scaling, rather than 36 fully bespoke ability kits. The full quest chain for Tier 6, scoreboard, protected-region integration, persistent offline admin commands, balancing, and server-version compilation/runtime testing still need to be completed. The current final-life book drop is implemented as a normal death drop, so vanilla server drop/pickup rules apply.
