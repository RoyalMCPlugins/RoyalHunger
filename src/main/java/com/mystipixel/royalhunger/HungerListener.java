package com.mystipixel.royalhunger;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.FoodProperties;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Pins the food level on {@link FoodLevelChangeEvent}. The join, respawn and world-change top-offs
 * cover a player who arrives low, since a still player fires no food event.
 *
 * <p>With allow-eating on, the bar stays at 20 until a player right-clicks with a food the client
 * won't eat at a full bar (no can_always_eat). The client refuses that click locally but still sends
 * the use packet, and repeats it every 4 ticks while right-click is held, so the first refused click
 * drops the bar to 19 and the next repeat starts eating. The bar goes back to 20 about
 * {@link EatingWindow#OPEN_TICKS} ticks after the last such click or bite. A food that is only
 * carried, in either hand, never leaves the bar at 19, so fast saturated regen is kept. Foods on the
 * eating-blacklist (by default the ones that are also planted: carrots, potatoes and berries) never open
 * the window unless a plugin changed their food or consumable component, so holding right-click along a
 * farm row plants them instead of eating them.
 *
 * <p>With full-saturation on, saturation is held near full, not only refilled when the bar would drop:
 * vanilla spends saturation before it fires any food event, so fast regen would otherwise fade.
 */
public final class HungerListener implements Listener {

    private static final float FULL_SATURATION = 20f;
    // how often a closed eating window is noticed, so the bar is back at 20 within a few ticks of it
    static final long REFRESH_TICKS = 4L;

    private final RoyalHungerPlugin plugin;
    private final EatingWindow eating = new EatingWindow();
    private final NaturalRegen.Limiter slowRegen = new NaturalRegen.Limiter();

    public HungerListener(RoyalHungerPlugin plugin) {
        this.plugin = plugin;
    }

    // HIGH so we override what most plugins set; a cancelled event means the bar isn't changing anyway.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFoodChange(FoodLevelChangeEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!plugin.hungerDisabledIn(player.getWorld())) {
            return;
        }
        event.setFoodLevel(targetFood(player));
        if (plugin.fullSaturation()) {
            player.setSaturation(FULL_SATURATION);
        }
    }

    // Not ignoreCancelled: a right-click in the air is created cancelled (no block to use), so check
    // only whether the item use itself was denied. The drop waits a tick so this click, which the
    // client already refused, also fails on the server instead of eating with no client animation.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.useItemInHand() == Event.Result.DENY || !plugin.settings().allowEating()) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.hungerDisabledIn(player.getWorld()) || !opensEatingWindow(event.getItem())) {
            return;
        }
        eating.open(player.getUniqueId(), Bukkit.getCurrentTick());
        if (player.getFoodLevel() != HungerSettings.EDIBLE_FOOD) {
            refreshNextTick(player);
        }
    }

    // keeps the bar at 19 between bites while right-click stays held; the bite's food event follows
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (plugin.settings().allowEating() && opensEatingWindow(event.getItem())) {
            eating.open(event.getPlayer().getUniqueId(), Bukkit.getCurrentTick());
        }
    }

    // Only the heal that comes from the food bar; potions, beacons, stats and plugins use other reasons.
    // HIGH so a later plugin can still see the result; a cancelled heal is left alone.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegain(EntityRegainHealthEvent event) {
        if (event.getRegainReason() != EntityRegainHealthEvent.RegainReason.SATIATED
                || !(event.getEntity() instanceof Player player) || !plugin.hungerDisabledIn(player.getWorld())) {
            return;
        }
        switch (plugin.settings().naturalRegen()) {
            case OFF -> event.setCancelled(true);
            case SLOW -> {
                if (!slowRegen.tryHeal(player.getUniqueId(), Bukkit.getCurrentTick())) {
                    event.setCancelled(true);
                } else if (event.getAmount() > 1.0) {
                    event.setAmount(1.0);
                }
            }
            case VANILLA -> { }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        eating.close(event.getPlayer().getUniqueId());
        slowRegen.forget(event.getPlayer().getUniqueId());
    }

    // A tick later at MONITOR, like respawn: a profile or inventory-sync plugin that restores saved food
    // on join (RoyalSkyblock does, at NORMAL) would otherwise undo the top-off.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        topOffNextTick(event.getPlayer());
    }

    // During the event the player is still in the world they died in, and vanilla resets their food
    // once it returns, so top off a tick later, when they are standing in the respawn world.
    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        topOffNextTick(event.getPlayer());
    }

    private void topOffNextTick(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                topOff(player);
            }
        });
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        topOff(event.getPlayer());
    }

    void topOff(Player player) {
        if (!plugin.hungerDisabledIn(player.getWorld())) {
            return;
        }
        player.setFoodLevel(targetFood(player));
        if (plugin.fullSaturation()) {
            player.setSaturation(FULL_SATURATION);
        }
        player.setExhaustion(0f);
    }

    // Returns the bar to 20 once a player's eating window has closed (no event marks that moment), and
    // with full-saturation keeps saturation full, since healing spends it without any food event.
    void refreshOnlinePlayers() {
        HungerSettings settings = plugin.settings();
        if (!settings.allowEating()) {
            eating.clear();
            if (!settings.fullSaturation()) {
                return;
            }
        }
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!plugin.hungerDisabledIn(player.getWorld())) {
                continue;
            }
            if (settings.allowEating()) {
                refresh(player, targetFood(player));
            }
            holdSaturation(player);
        }
        if (settings.allowEating()) {
            eating.prune(Bukkit.getCurrentTick());
        }
    }

    // Only at a full bar: at 19 the player is eating and vanilla heals at the slow rate anyway.
    private void holdSaturation(Player player) {
        if (plugin.fullSaturation() && player.getFoodLevel() == HungerSettings.FULL_FOOD
                && player.getSaturation() < FULL_SATURATION) {
            player.setSaturation(FULL_SATURATION);
        }
    }

    // On disable nothing would bring a player at 19 back up, so leave every managed bar full.
    void restoreFullBars() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            refresh(player, HungerSettings.FULL_FOOD);
        }
        eating.clear();
        slowRegen.clear();
    }

    private void refreshNextTick(Player player) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                refresh(player, targetFood(player));
            }
        });
    }

    // Only moves between 19 and 20, so a level another plugin set on purpose is left to the food event.
    private void refresh(Player player, int target) {
        if (!plugin.hungerDisabledIn(player.getWorld())) {
            return;
        }
        int level = player.getFoodLevel();
        if (level == target || (level != HungerSettings.FULL_FOOD && level != HungerSettings.EDIBLE_FOOD)) {
            return;
        }
        player.setFoodLevel(target);
        if (target == HungerSettings.FULL_FOOD && plugin.fullSaturation()) {
            player.setSaturation(FULL_SATURATION);
        }
    }

    private int targetFood(Player player) {
        if (!plugin.settings().allowEating()) {
            return HungerSettings.FULL_FOOD;
        }
        boolean tryingToEat = eating.isOpen(player.getUniqueId(), Bukkit.getCurrentTick())
                || (player.hasActiveItem() && opensEatingWindow(player.getActiveItem()));
        return plugin.settings().pinnedFoodLevel(tryingToEat);
    }

    // A food the bar would block, unless its material is on the eating-blacklist and no plugin changed how
    // it is eaten: a plain carrot is planted, a carrot with its own food or consumable component is a custom food.
    private boolean opensEatingWindow(ItemStack item) {
        if (!blocksEating(item)) {
            return false;
        }
        String key = HungerSettings.materialKey(item.getType().getKey().getKey());
        return !plugin.settings().eatingBlacklisted(key) || isCustomFood(item);
    }

    static boolean isCustomFood(ItemStack item) {
        return item.isDataOverridden(DataComponentTypes.FOOD) || item.isDataOverridden(DataComponentTypes.CONSUMABLE);
    }

    // Vanilla gates only items with both a consumable and a food component on the hunger bar.
    static boolean blocksEating(ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasData(DataComponentTypes.CONSUMABLE)) {
            return false;
        }
        FoodProperties food = item.getData(DataComponentTypes.FOOD);
        return food != null && !food.canAlwaysEat();
    }
}
