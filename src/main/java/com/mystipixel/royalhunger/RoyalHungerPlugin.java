package com.mystipixel.royalhunger;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;

/**
 * Keeps the hunger bar full per world. No vanilla gamerule does this (peaceful also stops hostile
 * mob spawning), so {@link HungerListener} pins the food level on the food-change event.
 */
public final class RoyalHungerPlugin extends JavaPlugin {

    // identifies the plugin's bStats project, not the server, so it is fixed rather than configurable
    private static final int BSTATS_PLUGIN_ID = 32732;

    private static final List<String> SUBCOMMANDS = List.of("reload", "status");

    // Replaced wholesale on reload; volatile because the bStats charts read it off the main thread.
    private volatile HungerSettings settings = HungerSettings.of("blacklist", false, List.of());
    private HungerListener listener;
    private MessageManager messages;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        messages = new MessageManager(this);
        reloadSettings();
        listener = new HungerListener(this);
        getServer().getPluginManager().registerEvents(listener, this);
        // Covers players already online when the plugin is enabled after startup (e.g. by a plugin manager).
        topOffOnlinePlayers();
        getServer().getScheduler().runTaskTimer(this, listener::refreshOnlinePlayers,
                HungerListener.REFRESH_TICKS, HungerListener.REFRESH_TICKS);
        setupMetrics();
        getLogger().info("RoyalHunger enabled: hunger disabled in " + settings.describeScope() + ".");
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            listener.restoreFullBars();
        }
    }

    public void reloadSettings() {
        reloadConfig();
        String mode = getConfig().getString("mode", "blacklist");
        if (!HungerSettings.isKnownMode(mode)) {
            getLogger().warning("mode '" + mode + "' is not 'blacklist' or 'whitelist', defaulting to blacklist.");
        }
        HungerSettings loaded = HungerSettings.of(mode,
                getConfig().getBoolean("full-saturation", false),
                getConfig().getBoolean("allow-eating", true),
                stringList("worlds"),
                stringList("eating-blacklist"));
        String regen = getConfig().getString("natural-regen", "vanilla");
        NaturalRegen naturalRegen = NaturalRegen.parse(regen);
        if (naturalRegen == null) {
            getLogger().warning("natural-regen '" + regen + "' is not 'vanilla', 'slow' or 'off', defaulting to vanilla.");
        }
        // one write, so the bStats thread never sees a half-built copy
        this.settings = loaded.withNaturalRegen(naturalRegen);
        for (String name : loaded.eatingBlacklist()) {
            Material material = Material.matchMaterial(name);
            if (material == null) {
                getLogger().warning("eating-blacklist entry '" + name + "' is not a known item.");
            } else if (!material.isEdible()) {
                getLogger().warning("eating-blacklist entry '" + name + "' is not a food, so it changes nothing.");
            }
        }
        // a config.yml from before the list existed gets the shipped list without showing it; a blank
        // "eating-blacklist:" is dropped by the YAML loader, so it lands here too
        if (!getConfig().contains("eating-blacklist", true) && loaded.allowEating()) {
            getLogger().info("config.yml has no eating-blacklist, so the default applies: "
                    + String.join(", ", loaded.eatingBlacklist().stream().sorted().toList())
                    + " never drop the bar. Add 'eating-blacklist: []' to let them be eaten.");
        }
    }

    // also takes a single value ("worlds: world_hardcore"), which getStringList would read as an empty list
    private List<String> stringList(String path) {
        if (getConfig().isList(path)) {
            return getConfig().getStringList(path);
        }
        String single = getConfig().getString(path);
        return single == null || single.isBlank() || single.trim().equals("[]") ? List.of() : List.of(single);
    }

    /** Exact (non-glob) world names in the list that match no loaded world, a common typo source. */
    List<String> unknownListedWorlds() {
        return settings.exactWorldNames().stream()
                .filter(name -> getServer().getWorlds().stream().noneMatch(w -> w.getName().equalsIgnoreCase(name)))
                .sorted()
                .toList();
    }

    /** Full saturation also grants fast saturated regen permanently, so it is a combat-balance choice. */
    public boolean fullSaturation() {
        return settings.fullSaturation();
    }

    HungerSettings settings() {
        return settings;
    }

    public boolean hungerDisabledIn(World world) {
        return world != null && settings.hungerDisabledIn(world.getName());
    }

    // a standing-still player gets no food event, so one who was low at reload or late enable stays low
    private void topOffOnlinePlayers() {
        for (Player player : getServer().getOnlinePlayers()) {
            listener.topOff(player);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1 || !SUBCOMMANDS.contains(args[0].toLowerCase(Locale.ROOT))) {
            messages.send(sender, "usage", "label", label);
            return true;
        }
        if (!sender.hasPermission("royalhunger.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            reloadSettings();
            messages.reload();
            topOffOnlinePlayers();
            messages.send(sender, "reloaded", "scope", scope(settings));
            List<String> unknown = unknownListedWorlds();
            if (!unknown.isEmpty()) {
                messages.send(sender, "unknown-worlds", "worlds", String.join(", ", unknown));
            }
        } else {
            status(sender);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1 || !sender.hasPermission("royalhunger.admin")) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return SUBCOMMANDS.stream().filter(s -> s.startsWith(prefix)).toList();
    }

    // the listed/not-listed line exposes the usual culprit: a world-name mismatch
    private void status(CommandSender sender) {
        HungerSettings s = settings;
        messages.send(sender, "status.settings", "mode", s.modeName(), "count", String.valueOf(s.listedCount()),
                "saturation", s.fullSaturation() ? messages.get("status.saturation-pinned")
                        : messages.get("status.saturation-vanilla"));
        messages.send(sender, "status.eating", "eating", s.allowEating() ? messages.get("status.eating-allowed")
                : messages.get("status.eating-blocked"));
        String regen = switch (s.naturalRegen()) {
            case VANILLA -> messages.get("status.regen-vanilla");
            case SLOW -> messages.get("status.regen-slow");
            case OFF -> messages.get("status.regen-off");
        };
        messages.send(sender, "status.regen", "regen", regen);
        if (!(sender instanceof Player player)) {
            return;
        }
        World world = player.getWorld();
        boolean disabled = s.hungerDisabledIn(world.getName());
        messages.send(sender, "status.world", "world", world.getName(),
                "state", disabled ? messages.get("status.disabled") : messages.get("status.active"),
                "listed", s.isListed(world.getName()) ? messages.get("status.listed") : messages.get("status.not-listed"),
                "mode", s.modeName());
    }

    private String scope(HungerSettings s) {
        String count = String.valueOf(s.listedCount());
        if (s.whitelist()) {
            return s.listedCount() == 0 ? messages.get("scope.whitelist-empty") : messages.get("scope.whitelisted", "count", count);
        }
        return s.listedCount() == 0 ? messages.get("scope.all-worlds") : messages.get("scope.all-except", "count", count);
    }

    // opt-out is global (plugins/bStats/config.yml); charts read parsed settings so typos don't skew them
    private void setupMetrics() {
        Metrics metrics = new Metrics(this, BSTATS_PLUGIN_ID);
        metrics.addCustomChart(new SimplePie("mode", () -> settings.modeName()));
        metrics.addCustomChart(new SimplePie("full_saturation", () -> String.valueOf(settings.fullSaturation())));
        metrics.addCustomChart(new SimplePie("worlds_listed", () -> String.valueOf(settings.listedCount())));
        metrics.addCustomChart(new SimplePie("natural_regen", () -> settings.naturalRegen().configName()));
    }

}
