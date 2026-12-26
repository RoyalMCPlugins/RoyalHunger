# RoyalHunger

Keeps players' hunger bars full so food never drains and nobody has to eat, with per-world control.

There is no vanilla gamerule for this. `saturatedRegeneration` and friends change how healing works,
not whether the bar empties, so the only way to switch hunger off is to pin the food level — which is
all this plugin does.

Part of the Royal plugin suite. Requires Paper 26.2 or newer.

---

## Behaviour

By default hunger is disabled in **every world**. The `worlds` list carves out exceptions, in whichever
direction you need:

| `mode` | Meaning |
|---|---|
| `blacklist` | Hunger is off everywhere **except** the listed worlds, which keep normal vanilla hunger |
| `whitelist` | Hunger is off **only** in the listed worlds; everywhere else is vanilla |

So a server that wants no hunger anywhere except a hardcore world uses `blacklist` with that world
listed. A server that wants vanilla hunger everywhere except its hub uses `whitelist` with the hub
listed.

Players in an affected world keep a full food bar, so they can always sprint and never need to eat. By
default only the bar is held, so health regenerates at vanilla's slower food-level rate, the better
choice for a world with combat. Set `full-saturation: true` to hold saturation full as well, which
means permanent fast (saturated) health regeneration, even while taking damage. That suits a hub.

`natural-regen` sets how much that full bar heals: `vanilla` (the default), `slow` (at most 1 HP every 4
seconds) or `off` (none, while potions, beacons, golden apples, stats and other plugins still heal). Use
`slow` or `off` when health regeneration comes from stats, so the pinned bar doesn't add vanilla healing
on top. With `full-saturation: true`, `slow` and `off` still apply.

Any of `full-saturation`, `allow-eating` and `natural-regen` can differ per world with `world-rules`, for
example fast healing in the hub and slow healing in dungeons.

Where hunger is disabled, the bar is set back to 20 whenever anything would lower it, so other
plugins' hunger effects (for example libreforge's `hunger_multiplier` or `lose_hunger`) have no effect
there.

### Eating

The client won't start eating most foods on a full bar, which would block buff foods (EcoItems custom
foods, suspicious stew, pufferfish and anything else whose effects trigger on eating). With
`allow-eating: true` (the default), the bar stays at 20 until a player right-clicks with such a food.
The client refuses that first click but still reports it, so the bar drops to 19; with right-click held,
the client retries a few ticks later and eating starts (a delay of about a fifth of a second). The bar
returns to 20 about half a second after the last bite or try. Always-edible foods (golden apples, chorus
fruit, honey, milk) work either way.

A food that is only carried, in the main hand or the off-hand, leaves the bar at 20, so fast saturated
regeneration is kept. It pauses (health regenerates at vanilla's slow rate) only during the moments a
player is actually eating. Set `allow-eating: false` to keep the bar pinned at 20 at all times.

Foods listed in `eating-blacklist` never drop the bar, so holding right-click with carrots, potatoes or
berries along a farm row plants them instead of eating them (that is the default list). A listed food is
still edible when a plugin changed its food or consumable component, so a custom buff food built on a
carrot works, while a compacted crop item that only reuses the vanilla carrot stays uneaten.

Players are topped off when they join, respawn, change world, and when the config is reloaded.

Inventory-sync plugins can load a player's saved food some seconds after they join. For
`late-restore-seconds` after a join (10 by default, 0 switches it off), the first food level below 19 is taken
for that, and the bar is filled again. It happens once per join, and outside that time a level another plugin
sets is left alone until the player's hunger next changes. With `restore-on-leave` on, that first level is also
remembered as the player's own hunger. If a plugin lowers food on purpose right after a join, set it to 0.

### Worlds with normal hunger

By default a player who goes back to a world with normal hunger arrives with a full bar, which makes a trip
to the hub a free meal. With `restore-on-leave: true` they come back as hungry as they left. That is
remembered through relogs and restarts, and dying resets it as in vanilla.

With [RoyalSkyblock](https://github.com/RoyalMCPlugins/RoyalSkyblock) (2026.52.2 or newer) this is kept per
profile: switching gives a player the hunger of the profile they switch to. There is nothing to set up, and
without RoyalSkyblock it is kept per player.

With `bypass-permission: true`, players with `royalhunger.bypass` keep normal hunger everywhere.

---

## Commands

```text
/royalhunger reload     Re-read config.yml and messages.yml, rebuild the world list and top off online players
/royalhunger status     Show the mode, the list, and whether hunger is off in your current world
/royalhunger status <player>   The same for another player's world, with their food and saturation
```

Aliases: `/nohunger`, `/nh`, `/rh`.

## Permissions

```text
royalhunger.admin    default: op      /royalhunger reload, /royalhunger status
royalhunger.bypass   default: false   normal hunger everywhere, only with bypass-permission: true
```

## Placeholders

With PlaceholderAPI installed, `%royalhunger_disabled%` is `true` where the player's hunger is switched off
and `false` elsewhere, so a HUD can hide the food bar.

---

## Configuration

```yaml
# blacklist - hunger off in ALL worlds except those listed
# whitelist - hunger off ONLY in the worlds listed
mode: blacklist

# false - keep only the food bar full (vanilla-speed regeneration)
# true  - also hold saturation full (permanent fast health regeneration)
full-saturation: false

# true  - drop the bar to 19 while a player eats, so buff foods can be eaten
# false - always pin at 20 (only always-edible foods can be eaten)
allow-eating: true

# foods that never drop the bar (planted, not eaten), unless a plugin made them a custom food
eating-blacklist: [carrot, potato, sweet_berries, glow_berries]

# vanilla | slow (1 HP per 4 s at most) | off - healing from the full bar
natural-regen: vanilla

# World names, case-insensitive. Empty list + blacklist = hunger off everywhere.
# * is a wildcard: garden_* matches garden_1, garden_spawn, ...
worlds: []

# settings that differ in some of the worlds where hunger is off; the first entry that lists the world
# and sets a value wins, then the values above
world-rules:
  - worlds: [hub, spawn]
    full-saturation: true
  - worlds: garden_*
    allow-eating: false
    natural-regen: slow

# true - players come back to a normal-hunger world as hungry as they left it
restore-on-leave: false

# seconds after a join in which a low bar loaded late by a sync plugin is filled again, 0 = off
late-restore-seconds: 10

# true - players with royalhunger.bypass keep normal hunger everywhere
bypass-permission: false
```

World names are matched case-insensitively, `*` matches any run of characters, and the list is re-read by `/royalhunger reload` without a
restart. A single world can also be given as `worlds: world_hardcore`. After a reload, names without `*`
that match no loaded world are listed, to catch typos.

Upgrading from an earlier version: a `config.yml` that sets `full-saturation: true` keeps it, and new
installs start with it off (a file with no `full-saturation` line now means off). At startup, settings that
your `config.yml` doesn't have yet are added to it with their comments and default values, after a backup of
the file. The default `eating-blacklist` is among them; set it to `[]` to let every food be eaten as before.

If `config.yml` has a mistake that stops it from being read, `/royalhunger reload` names the line and keeps
the settings that were running. At startup there are none to keep, so the plugin locks instead: no food bar
drops or is topped up in any world until the file is fixed and reloaded. An empty `config.yml` counts as
broken too. A mistyped `mode` keeps the mode that was running, and `blacklist` applies at startup.

The command output is in `messages.yml`. A line missing from your copy uses the plugin's built-in default.

---

## Upgrading from NoHunger

This plugin was previously called **NoHunger**. If you are upgrading:

1. Rename `plugins/NoHunger/` to `plugins/RoyalHunger/` to keep your settings. A plugin's data folder
   follows its name, so without this it starts on defaults (hunger off everywhere).
2. Delete the old `NoHunger.jar`, or both will load and fight over the same events.
3. The permission is now `royalhunger.admin`; `nohunger.admin` no longer exists.

`/nohunger` still works as a command alias, so existing macros and scripts don't need changing.

## Metrics

Reports anonymous usage to [bStats](https://bstats.org/plugin/bukkit/RoyalHunger/32732). Turn it off
for the whole server in `plugins/bStats/config.yml`.
