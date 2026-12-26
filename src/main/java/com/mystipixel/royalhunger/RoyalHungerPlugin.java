package com.mystipixel.royalhunger;

import com.mystipixel.royalcommon.config.BadYamlException;
import com.mystipixel.royalcommon.config.ConfigFile;
import com.mystipixel.royalcommon.config.MissingKeys;
import com.mystipixel.royalcommon.hooks.RoyalSkyblockHook;
import com.mystipixel.royalcommon.util.StartupLock;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Keeps the hunger bar full per world. No vanilla gamerule does this (peaceful also stops hostile
 * mob spawning), so {@link HungerListener} pins the food level on the food-change event.
 */
public final class RoyalHungerPlugin extends JavaPlugin {

    // identifies the plugin's bStats project, not the server, so it is fixed rather than configurable
    private static final int BSTATS_PLUGIN_ID = 32732;

    private static final List<String> SUBCOMMANDS = List.of("reload", "status");
    private static final String BYPASS = "royalhunger.bypass";

    // Replaced wholesale on reload; volatile because the bStats charts read it off the main thread.
    private volatile HungerSettings settings = HungerSettings.of("blacklist", false, List.of());
    private HungerListener listener;
    private MessageManager messages;
    private ConfigFile config;
    private StartupLock lock;

    @Override
    public void onEnable() {
        config = ConfigFile.of(this, "config.yml").build();
        lock = new StartupLock(this);
        messages = new MessageManager(this);
        try {
            config.load();
            addMissingKeys();
            applySettings(getLogger()::warning);
        } catch (BadYamlException e) {
            // Never run on the shipped settings instead: they switch hunger off in every world.
            lock.lock(e.getMessage());
        }
        RoyalSkyblockHook skyblock = new RoyalSkyblockHook(this);
        listener = new HungerListener(this, skyblock);
        getServer().getPluginManager().registerEvents(listener, this);
        skyblock.listen(new ProfileSwitches(listener::profileLoaded));
        // Covers players already online when the plugin is enabled after startup (e.g. by a plugin manager).
        settleOnlinePlayers(Set.of(), true);
        getServer().getScheduler().runTaskTimer(this, listener::refreshOnlinePlayers,
                HungerListener.REFRESH_TICKS, HungerListener.REFRESH_TICKS);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new HungerExpansion(this).register();
        }
        setupMetrics();
        if (!isLocked()) {
            getLogger().info("RoyalHunger enabled: hunger disabled in " + settings.describeScope() + ".");
        }
    }

    @Override
    public void onDisable() {
        if (listener != null) {
            listener.restoreFullBars();
        }
    }

    // Bukkit's own methods, pointed at the strictly parsed file so nothing falls back to the shipped settings.
    @Override
    public FileConfiguration getConfig() {
        return config.yaml();
    }

    @Override
    public void reloadConfig() {
        config.reload();
    }

    @Override
    public void saveDefaultConfig() {
        // ConfigFile.load() copies the file out
    }

    // puts settings that are newer than the admin's file into it, with their comments
    private void addMissingKeys() {
        try {
            List<String> added = MissingKeys.in(config).apply().keys();
            if (!added.isEmpty()) {
                getLogger().info("Added new settings to config.yml with their default values: " + String.join(", ", added) + ".");
            }
        } catch (BadYamlException | IOException e) {
            getLogger().warning("Could not add new settings to config.yml, so their defaults apply: " + e.getMessage());
        }
    }

    /** Reads the settings from the loaded config.yml, reporting each value that can't be used. */
    private void applySettings(Consumer<String> problems) {
        String mode = getConfig().getString("mode", "blacklist");
        if (!HungerSettings.isKnownMode(mode)) {
            // at startup that is blacklist; on a reload, the mode that was running
            problems.accept("mode '" + mode + "' is not 'blacklist' or 'whitelist', using " + settings.modeName() + ".");
            mode = settings.modeName();
        }
        HungerSettings loaded = HungerSettings.of(mode,
                bool("full-saturation", false, problems),
                bool("allow-eating", true, problems),
                stringList("worlds"),
                stringList("eating-blacklist"));
        String regen = getConfig().getString("natural-regen", "vanilla");
        NaturalRegen naturalRegen = NaturalRegen.parse(regen);
        if (naturalRegen == null) {
            problems.accept("natural-regen '" + regen + "' is not 'vanilla', 'slow' or 'off', defaulting to vanilla.");
        }
        if (getConfig().isSet("world-rules") && !getConfig().isList("world-rules")) {
            problems.accept("world-rules is not a list (each entry starts with '- worlds:'), so it is ignored.");
        }
        // one write, so the bStats thread never sees a half-built copy
        this.settings = loaded.withNaturalRegen(naturalRegen)
                .withWorldRules(WorldRule.parse(getConfig().getMapList("world-rules"), problems))
                .withRestoreOnLeave(bool("restore-on-leave", false, problems))
                .withBypassPermission(bool("bypass-permission", false, problems))
                .withLateRestoreSeconds(lateRestoreSeconds(problems));
        for (String name : loaded.eatingBlacklist()) {
            Material material = Material.matchMaterial(name);
            if (material == null) {
                problems.accept("eating-blacklist entry '" + name + "' is not a known item.");
            } else if (!material.isEdible()) {
                problems.accept("eating-blacklist entry '" + name + "' is not a food, so it changes nothing.");
            }
        }
        // a blank "eating-blacklist:" is dropped by the YAML loader, so the shipped list applies without showing
        if (!getConfig().contains("eating-blacklist", true) && loaded.global().allowEating()) {
            getLogger().info("config.yml has no eating-blacklist, so the default applies: "
                    + String.join(", ", loaded.eatingBlacklist().stream().sorted().toList())
                    + " never drop the bar. Add 'eating-blacklist: []' to let them be eaten.");
        }
    }

    private boolean bool(String path, boolean fallback, Consumer<String> problems) {
        if (getConfig().isSet(path) && !getConfig().isBoolean(path)) {
            problems.accept(path + " '" + getConfig().get(path) + "' is not true or false, using " + fallback + ".");
        }
        return getConfig().getBoolean(path, fallback);
    }

    private int lateRestoreSeconds(Consumer<String> problems) {
        String path = "late-restore-seconds";
        int fallback = HungerSettings.DEFAULT_LATE_RESTORE_SECONDS;
        if (getConfig().isSet(path) && !getConfig().isInt(path)) {
            problems.accept(path + " '" + getConfig().get(path) + "' is not a whole number, using " + fallback + ".");
            return fallback;
        }
        int seconds = getConfig().getInt(path, fallback);
        if (seconds < 0 || seconds > HungerSettings.MAX_LATE_RESTORE_SECONDS) {
            problems.accept(path + " " + seconds + " is outside 0 to " + HungerSettings.MAX_LATE_RESTORE_SECONDS
                    + ", using the nearest of the two.");
        }
        return seconds;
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

    HungerSettings settings() {
        return settings;
    }

    public boolean hungerDisabledIn(World world) {
        return world != null && !isLocked() && settings.hungerDisabledIn(world.getName());
    }

    /** Whether hunger is off for this player where they are now. */
    public boolean manages(Player player) {
        return manages(player, player.getWorld());
    }

    boolean manages(Player player, World world) {
        return hungerDisabledIn(world) && !bypasses(player);
    }

    private boolean bypasses(Player player) {
        return settings.bypassPermission() && player.hasPermission(BYPASS);
    }

    /** True while config.yml has not loaded since startup, so which worlds are listed is unknown. */
    boolean isLocked() {
        return lock.isLocked();
    }

    // A standing-still player gets no food event, so one who was low at reload or late enable stays low.
    // The players in managed (or everyone) already had hunger off, so their bar isn't their own.
    private void settleOnlinePlayers(Set<UUID> managed, boolean everyone) {
        for (Player player : getServer().getOnlinePlayers()) {
            listener.settle(player, everyone || managed.contains(player.getUniqueId()));
        }
    }

    private void reload(CommandSender sender) {
        boolean wasLocked = isLocked();
        Set<UUID> managed = getServer().getOnlinePlayers().stream()
                .filter(this::manages).map(Player::getUniqueId).collect(Collectors.toSet());
        boolean messagesOk = ConfigFile.reloadAll(sender, messages.file());
        if (wasLocked && !config.file().exists()) {
            // the admin threw the broken file away: put the default one back, as a restart would
            try {
                config.load();
            } catch (BadYamlException e) {
                getLogger().severe(e.getMessage());
            }
        }
        if (!ConfigFile.reloadAll(sender, config)) {
            return; // the settings from before, or the lock, stay as they were
        }
        applySettings(problem -> {
            getLogger().warning(problem);
            if (sender instanceof Player) {
                messages.send(sender, "config-problem", "problem", problem);
            }
        });
        lock.unlock();
        settleOnlinePlayers(managed, wasLocked);
        if (messagesOk) {
            messages.send(sender, "reloaded", "scope", scope(settings));
        }
        List<String> unknown = unknownListedWorlds();
        if (!unknown.isEmpty()) {
            messages.send(sender, "unknown-worlds", "worlds", String.join(", ", unknown));
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!SUBCOMMANDS.contains(sub) || args.length > (sub.equals("status") ? 2 : 1)) {
            messages.send(sender, "usage", "label", label);
            return true;
        }
        if (!sender.hasPermission("royalhunger.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (sub.equals("reload")) {
            reload(sender);
            return true;
        }
        Player target = sender instanceof Player self ? self : null;
        if (args.length == 2) {
            target = getServer().getPlayerExact(args[1]);
            if (target == null) {
                messages.send(sender, "player-not-found", "player", args[1]);
                return true;
            }
        }
        status(sender, target);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("royalhunger.admin")) {
            return List.of();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("status")) {
            return null; // online player names
        }
        if (args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        return SUBCOMMANDS.stream().filter(s -> s.startsWith(prefix)).toList();
    }

    // the listed/not-listed line exposes the usual culprit: a world-name mismatch
    private void status(CommandSender sender, Player target) {
        String problem = lock.reason();
        if (problem != null) {
            messages.send(sender, "status.locked", "problem", problem);
            return;
        }
        HungerSettings s = settings;
        messages.send(sender, "status.settings", "mode", s.modeName(), "count", String.valueOf(s.listedCount()),
                "saturation", saturation(s.global()));
        messages.send(sender, "status.eating", "eating", eating(s.global()));
        messages.send(sender, "status.regen", "regen", regen(s.global()));
        if (target == null) {
            return;
        }
        String world = target.getWorld().getName();
        String state = s.hungerDisabledIn(world) ? messages.get("status.disabled") : messages.get("status.active");
        String listed = s.isListed(world) ? messages.get("status.listed") : messages.get("status.not-listed");
        if (target.equals(sender)) {
            messages.send(sender, "status.world", "world", world, "state", state, "listed", listed, "mode", s.modeName());
        } else {
            messages.send(sender, "status.player", "player", target.getName(),
                    "food", String.valueOf(target.getFoodLevel()),
                    "value", String.format(Locale.ROOT, "%.1f", target.getSaturation()));
            messages.send(sender, "status.player-world", "world", world, "state", state, "listed", listed,
                    "mode", s.modeName());
        }
        HungerSettings.Rules rules = s.rulesIn(world);
        if (s.hungerDisabledIn(world) && !rules.equals(s.global())) {
            messages.send(sender, "status.rules", "saturation", saturation(rules), "eating", eating(rules),
                    "regen", regen(rules));
        }
        if (bypasses(target)) {
            messages.send(sender, "status.bypass", "player", target.getName());
        }
    }

    private String saturation(HungerSettings.Rules rules) {
        return rules.fullSaturation() ? messages.get("status.saturation-pinned") : messages.get("status.saturation-vanilla");
    }

    private String eating(HungerSettings.Rules rules) {
        return rules.allowEating() ? messages.get("status.eating-allowed") : messages.get("status.eating-blocked");
    }

    private String regen(HungerSettings.Rules rules) {
        return switch (rules.naturalRegen()) {
            case VANILLA -> messages.get("status.regen-vanilla");
            case SLOW -> messages.get("status.regen-slow");
            case OFF -> messages.get("status.regen-off");
        };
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
        metrics.addCustomChart(new SimplePie("full_saturation", () -> String.valueOf(settings.global().fullSaturation())));
        metrics.addCustomChart(new SimplePie("worlds_listed", () -> String.valueOf(settings.listedCount())));
        metrics.addCustomChart(new SimplePie("natural_regen", () -> settings.global().naturalRegen().configName()));
    }

}
