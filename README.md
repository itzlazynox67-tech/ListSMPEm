# Empyrean

Empyrean is a Paper 1.21.11 plugin for the ListSMP elemental-book survival system.

## Requirements and build

- Paper 1.21.11
- Java 21
- Gradle 8.10.2 or newer

Build with:

```bash
gradle clean build
```

The plugin JAR is generated in `build/libs/`. GitHub Actions also builds the project on pushes and pull requests and uploads the JAR as an artifact.

## Install

1. Download the JAR from a successful GitHub Actions run (Actions → Build Empyrean → Artifacts), or build it locally.
2. Place the JAR in your server's `plugins/` directory.
3. Restart the Paper server.
4. Adjust `plugins/Empyrean/config.yml` if needed.

## Elements and progression

Players receive one permanent element on their first join: Fire, Water, Earth, Air, Demonic, or Divine.

Join book chances (configurable):
- No book: 70%
- Tier 1: 15%
- Tier 2: 8%
- Tier 3: 4%
- Tier 4: 2.9%
- Tier 5: 0.1%
- Tier 6: never rolled; quest-only

Any Tier 1–5 book can upgrade a player's tier if it is higher than their current tier. The book's element does not change the player's element. To upgrade, hold the book and right-click an enchanting table. Tier 6 books cannot upgrade players.

## Ability controls

Hold an Empyrean book in your main hand:
- Right-click: ability 1
- Sneak + right-click: ability 2
- Sneak + press F (swap hands): ability 3

The ability kit and passive are based on the player's own element and tier, not the element printed on the held book. The action bar shows the tier-specific ability name. Cooldowns are configurable.

## Tier 6 quests

Use `/empyrean quest` to see your element-specific objective. By default, it requires 10 player kills and 64 themed materials:
- Fire: Blaze Powder
- Water: Prismarine Shard
- Earth: Amethyst Shard
- Air: Phantom Membrane
- Demonic: Ghast Tear
- Divine: Glowstone Dust

When both requirements are complete, use `/empyrean quest claim`. This grants Tier 6 progression and a Tier 6 relic book.

## Lives

Players start with 2 lives. The first death reduces lives to 1 without dropping the book. On the final death, Empyrean books drop and the player is moved to spectator mode after respawning.

## Commands

- `/empyrean quest` — view Tier 6 quest progress
- `/empyrean quest claim` — claim completed Tier 6 quest
- `/empyrean give <player> <element> <tier>` — admin: give a book
- `/empyrean reload` — admin: reload config
- `/lives` — view your lives
- `/lives check <player>` — admin: check an online player's lives
- `/lives set <player> <amount>` — admin: set online player's lives
- `/lives revive <player>` — admin: restore starting lives

Elements: `fire`, `water`, `earth`, `air`, `demonic`, `divine`.

## Testing note

This is a functional first implementation of the full progression loop. It still needs a real Paper 1.21.11 server playtest and balancing with the SMP's other plugins. Region-protection integrations are not included yet; the current abilities use entity effects and do not intentionally place or break terrain.
