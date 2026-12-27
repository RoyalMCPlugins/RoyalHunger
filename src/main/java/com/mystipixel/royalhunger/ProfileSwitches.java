package com.mystipixel.royalhunger;

import com.mystipixel.royalcommon.profile.Skyblock;

import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/** Tells when a player's RoyalSkyblock profile has been loaded, which brings its own hunger with it. */
record ProfileSwitches(Consumer<UUID> loaded) implements Skyblock.Events {

    @Override
    public void switched(UUID player, UUID from, UUID to) {
        loaded.accept(player);
    }

    // the remembered hunger is part of the profile's own row, so RoyalSkyblock does the rest

    @Override
    public void started() { }

    @Override
    public void serverStarted() { }

    @Override
    public void stopped() { }

    @Override
    public void beforeSwitch(Skyblock.BeforeSwitch event) { }

    @Override
    public void created(UUID profile, UUID owner, String gamemode) { }

    @Override
    public void deleted(UUID profile, UUID owner, Set<UUID> formerMembers) { }

    @Override
    public void memberJoined(UUID profile, UUID member) { }

    @Override
    public void memberRemoved(UUID profile, UUID member, boolean forfeits) { }

    @Override
    public void payout(UUID player, UUID from, UUID to) { }

    @Override
    public void forfeitClaimed(UUID profile, UUID formerMember, UUID claimer) { }

    @Override
    public void forfeitExpired(UUID profile, UUID formerMember) { }

    @Override
    public void quit(UUID player) { }
}
