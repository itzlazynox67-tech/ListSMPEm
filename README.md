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

The plugin JAR is generated in `build/libs/`. GitHub Actions builds pull requests and uploads the JAR as an artifact.

## Elements and tiers

There are 10 elements, each with six tiers and three active abilities per tier:

- Fire — Fireborn
- Water — Aquatic
- Earth — Unbreakable
- Wind — Airborne (double jump)
- Lightning — Charged
- Shadow — Nightwalker
- Light — Blessed
- Ice — Frostborn
- Nature — Natural Growth
- Blood — Bloodlust

Each element has 18 tier-specific active ability names and one passive. The passive stays the same across all six tiers and improves as the tier rises. Passives have no cooldowns.

Tiers and default roll odds (configurable in `config.yml`):

| Tier | Roll chance |
|---|---:|
| Common (1) | 50% |
| Rare (2) | 25% |
| Epic (3) | 15% |
| Legendary (4) | 7% |
| Mythic (5) | 2.5% |
| Divine (6) | 0.5% |

Elements are rolled with equal probability. A successful roll assigns the element and tier and gives the player its matching Empyrean book.

## Ability controls

Hold an Empyrean book in your main hand:
- Right-click: ability 1
- Sneak + right-click: ability 2
- Sneak + press F (swap hands): ability 3

Abilities use Paper/Bukkit entity effects, projectiles, particles, sounds, movement, and potion effects. Active ability cooldowns are configurable. Passive abilities do not have cooldowns.

## Books

Use an Empyrean book on an enchanting table to apply its element and tier if it is a valid upgrade. Admins can create individual books or give all 60 element/tier combinations.

## Tier 6 quests

Use `/listsmp quest` to view your element-specific objective. By default, it requires 10 player kills and 64 themed materials. Completing the quest also grants Divine progression and a Divine book.

## Lives

Players start with 2 lives. The first death reduces lives to 1 without dropping the book. On the final death, Empyrean books drop and the player is moved to spectator mode after respawning.

## Commands

- `/roll` — assign yourself a random element and tier
- `/roll <player>` — admin-only secret roll for an online player; no public announcement
- `/listsmp help` — command help
- `/listsmp give <player> <element> <tier>` — admin: give one book
- `/listsmp giveall <player>` — admin: give all 60 books
- `/listsmp elements` — list elements
- `/listsmp tiers` — list tiers
- `/listsmp ability` — show your current three abilities and passive
- `/listsmp stats [player]` — view element, tier, and lives
- `/listsmp reset <player>` — admin: reset an online player to Fire Tier 0
- `/listsmp reload` — admin: reload config
- `/listsmp quest [claim]` — view or claim your Tier 6 quest
- `/lives`, `/lives check <player>`, `/lives set <player> <amount>`, `/lives revive <player>`

Elements: `fire`, `water`, `earth`, `wind`, `lightning`, `shadow`, `light`, `ice`, `nature`, `blood`.

## Testing note

This build needs a real Paper 1.21.11 server playtest and balancing with the SMP's other plugins. Abilities use entity effects and do not intentionally place or break terrain.