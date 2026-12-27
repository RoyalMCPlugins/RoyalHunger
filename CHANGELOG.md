## 2026.52.2 - 2026-12-26

This update only matters if you use RoyalSkyblock. Without it, nothing changes.

### Before you update
- There are no new settings, and no files or databases change. You can go back to 2026.52.1. A player's hunger bar can then be wrong once.
- If you use `restore-on-leave: true` with RoyalSkyblock, you need RoyalSkyblock 2026.52.2 or newer. With an older one, `restore-on-leave` does nothing and the console says so.
- Hunger that was remembered before the update goes to the first profile the player loads. This happens by itself.
- If you add or remove RoyalSkyblock later, there is nothing to do. A player's hunger bar can be wrong once.

### Features
- With RoyalSkyblock and `restore-on-leave: true`, every profile remembers its own hunger. It is kept through relogs and restarts, and follows the player to other servers that share the RoyalSkyblock database. `restore-on-leave` is still off by default.

### Fixes
- The hunger bar is set right after a profile switch, so it is full at once where hunger is off.

## 2026.52.1 - 2026-12-25

### Before you update
- `late-restore-seconds: 10` is added to your `config.yml` at startup, after a backup, and is on by default. If another plugin lowers a player's food on purpose right after they join, set it to 0.

### Features
- Messages take hex colours, written as `&#RRGGBB`.

### Fixes
- The hunger bar is filled again when an inventory-sync plugin loads a player's saved food a few seconds after they join. This happens once per join, in worlds where hunger is off. `late-restore-seconds` sets how long the plugin watches for it (0 to 300).
- A setting with a wrong value, such as `allow-eating: maybe`, is now named in the console together with the default that is used.

## 2026.52.0 - 2026-12-24

### Before you update
- `full-saturation` is now off by default. If your `config.yml` sets `full-saturation: true`, it stays on; a file without that line now means off.
- Where hunger is off, plain carrots, potatoes, sweet berries and glow berries can no longer be eaten. Set `eating-blacklist: []` to allow them again.
- New settings are added to your `config.yml` with their comments, after a backup.

### Features
- `natural-regen`: how much the full bar heals (`vanilla`, `slow` or `off`).
- `world-rules`: different settings per world.
- `restore-on-leave`: players get their own hunger back when they return to a world with normal hunger. Off by default.
- `bypass-permission`: normal hunger for players with `royalhunger.bypass`. Off by default.
- `/royalhunger status <player>` and `%royalhunger_disabled%`.

### Fixes
- Holding right-click along a farm row plants carrots, potatoes and berries instead of eating them (`eating-blacklist`).
- Saturation is really held full when `full-saturation` is on.
- A broken `config.yml` keeps the last settings on a reload, and at startup no bars are changed until it is fixed.

## 2026.50.0 - 2026-12-10

### Other
- Let players eat buff foods (#10) (`f58c174`)

## 2026.41.0 - 2026-10-10

### Refactors
- read all player-facing text from config (`52b4d59`)

### Documentation
- add AGENTS.md with the suite's development standards (`bab5860`)

## 2026.39.1 — 2026-09-24

### ✨ Features
- top off online players on reload, tab-complete, testable settings (`db4793e`)

### 🐛 Fixes
- top off respawning players in the world they respawn in (`6dde178`)
- use the ISO week-year for release versions (`08c4dfa`)

### 📝 Documentation
- document status, full-saturation and reload top-off (`71d3e07`)
- add MIT license (`8638bc6`)

## 2026.39.0 — 2026-09-23

### 🔧 Other
- paper-api 26.2.build.121-stable -> 26.2.build.123-stable (`6bf0228`)

## 2026.37.0 — 2026-09-13

### 🐛 Fixes
- release at 10:00 Central or later, not exactly 10:00 (`79b4cda`)

## 2026.36.0 — 2026-09-06

### ✨ Features
- /royalhunger status (`164f694`)
- full-saturation config - pin the bar without the fast regen (`806efac`)

### 📝 Documentation
- state the Paper 26.2-or-newer requirement (`5a1459e`)

## 2026.32.0 — 2026-08-07

### ✨ Features
- report anonymous usage stats via bStats (`46738eb`)

### ♻️ Refactors
- rename NoHunger to RoyalHunger (`bfc23f3`)

### 📝 Documentation
- add a README (`37be3f7`)

## 2026.29.0 — 2026-07-18

### ✨ Features
- RoyalHunger — keep hunger full, per-world whitelist/blacklist (`5e256a9`)

