package org.tbc.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;

/**
 * Where this server differs from 2.4.3 on purpose, with a setting to go back. All are on unless mangosd.conf turns them
 * off, and are read when the world starts. docs/features/deviation-settings.md
 */
public enum Deviation {
    /** Every weapon master teaches every kind of weapon. */
    WEAPON_MASTERS("WeaponMasters.TeachAll"),
    /** Any number of primary professions instead of two. */
    UNLIMITED_PROFESSIONS("UnlimitedProfessions.Enable"),
    /** The seal of a paladin stays when it is judged. */
    LASTING_SEALS("LastingSeals.Enable"),
    /** No quest asks for a level. */
    QUESTS_WITHOUT_LEVEL("QuestsWithoutLevel.Enable"),
    /** With a companion out, corpses close by are looted without a click. */
    COMPANION_LOOT("CompanionLoot.Enable"),
    /** Companions drink potions in need, and take elixirs, scrolls and food that suit their role. */
    COMPANION_CONSUMABLES("CompanionConsumables.Enable"),
    /** Companions put on better gear that they get, and gear that binds goes to whom it helps most. */
    COMPANION_UPGRADES("CompanionUpgrades.Enable"),
    /** Companions sell their gray items when the player opens a vendor. */
    COMPANION_SELL_JUNK("CompanionSellJunk.Enable"),
    /** A new character knows Cooking, First Aid, Fishing and Riding, and a hunter Skinning. */
    STARTING_PROFESSIONS("StartingProfessions.Enable"),
    /** A smith turns ore into money at a forge. */
    COIN_FROM_ORE("CoinFromOre.Enable"),
    /** The flying animals know the way: every flight master of the own side or a neutral one flies everywhere. */
    ALL_FLIGHT_PATHS("AllFlightPaths.Enable"),
    /** On foot a character runs at the chosen speed, by default that of 2.4.3. */
    CALM_PACE("CalmPace.Enable"),
    /** A character in walk mode runs as long as it is in combat. */
    RUN_IN_COMBAT("RunInCombat.Enable");

    private static final Logger log = LoggerFactory.getLogger(Deviation.class);

    public final String key;
    private volatile boolean on = true;

    Deviation(String key) {
        this.key = key;
    }

    public boolean on() {
        return on;
    }

    public void set(boolean enabled) {
        on = enabled;
    }

    /** The client tests read these lines: their expectation depends on them. */
    public static void configure(Conf conf) {
        for (Deviation each : values()) {
            each.on = conf.getBool(each.key, true);
            log.info("Setting: {} is {}", each.key, each.on ? "on" : "off");
        }
    }

    /** Back to the default, for tests. */
    public static void reset() {
        for (Deviation each : values()) {
            each.on = true;
        }
    }
}
