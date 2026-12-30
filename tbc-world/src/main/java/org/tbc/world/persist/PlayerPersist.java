package org.tbc.world.persist;

import org.tbc.world.content.Content;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Makes a copy of everything of a player that is saved, so that the writer thread can work on it while the game goes
 * on. Buyback is not copied, because it is not saved.
 *
 * <p>Changes when: a character remembers something new that has to be saved. Forget it here, and it is lost at logout.
 * <p>Works with: {@link CharacterStore} (asks for the copy at a save), {@link Item} and {@link Pet} (copied along),
 * {@link PetPersist} (which pets are worth it).
 */
public final class PlayerPersist {
    private PlayerPersist() {}

    public static Player copy(Player src) {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            return copyNow(src);
        } finally {
            org.tbc.world.world.TickMetrics.end(src.session == null ? "save.copy.offline" : "save.copy.online", metric);
        }
    }

    private static Player copyNow(Player src) {
        Player d = new Player();
        d.guid = src.guid;
        d.accountId = src.accountId;
        d.name = src.name;
        d.race = src.race;
        d.clazz = src.clazz;
        d.gender = src.gender;
        d.skin = src.skin;
        d.face = src.face;
        d.hairStyle = src.hairStyle;
        d.hairColor = src.hairColor;
        d.facialHair = src.facialHair;
        d.money = src.money;
        d.talentResetCost = src.talentResetCost;
        d.talentResetSec = src.talentResetSec;
        d.experience.xp = src.experience.xp;
        d.cinematic = src.cinematic;
        d.atLogin = src.atLogin;
        d.difficulty = src.difficulty;
        d.guildId = src.guildId;
        d.level = src.level;
        d.faction = src.faction;
        d.displayId = src.displayId;
        d.team = src.team;
        d.powerType = src.powerType;
        d.bindMap = src.bindMap;
        d.bindZone = src.bindZone;
        d.bindX = src.bindX;
        d.bindY = src.bindY;
        d.bindZ = src.bindZ;
        d.mapId = src.mapId;
        d.zoneId = src.zoneId;
        d.relocate(src.x, src.y, src.z, src.o);
        d.lineupIndex = src.lineupIndex;
        d.lineupSet = src.lineupSet;
        d.online = src.online;
        d.rest.resting = src.rest.resting;
        d.rest.restBonus = src.rest.restBonus;
        d.rest.logoutTimeSec = src.rest.logoutTimeSec;
        d.rest.restType = src.rest.restType;
        d.rest.innTriggerId = src.rest.innTriggerId;
        d.deleteDateMs = src.deleteDateMs;
        d.watchedFaction = src.watchedFaction;
        d.reputations.copyFrom(src.reputations);
        d.reputationBackfillFromQuests = src.reputationBackfillFromQuests;
        System.arraycopy(src.questLogId, 0, d.questLogId, 0, src.questLogId.length);
        System.arraycopy(src.questLogState, 0, d.questLogState, 0, src.questLogState.length);
        System.arraycopy(src.questLogEvent, 0, d.questLogEvent, 0, src.questLogEvent.length);
        for (int i = 0; i < src.questLogCounts.length; i++) {
            System.arraycopy(src.questLogCounts[i], 0, d.questLogCounts[i], 0, src.questLogCounts[i].length);
            System.arraycopy(src.questLogItemCount[i], 0, d.questLogItemCount[i], 0, src.questLogItemCount[i].length);
        }
        d.rewardedQuests.addAll(src.rewardedQuests);
        d.dailyQuestDone.addAll(src.dailyQuestDone);
        d.honorPoints = src.honorPoints;
        System.arraycopy(src.actionButtons, 0, d.actionButtons, 0, 132);
        System.arraycopy(src.tut, 0, d.tut, 0, 8);
        System.arraycopy(src.taxiMask, 0, d.taxiMask, 0, src.taxiMask.length);
        d.copyCreateStatsFrom(src);
        d.spells.addAll(src.spells);
        d.cooldowns.copyFrom(src.cooldowns);
        if (!src.items.isEmpty()) {
            for (Item it : src.items.values()) {
                Item c = copyItem(it);
                d.items.put(Guid.low(c.guid), c);
            }
        }
        d.applyCreateFields();
        Content.syncQuestLogFields(d);
        d.setInt(UpdateFields.PLAYER_FLAGS, src.getInt(UpdateFields.PLAYER_FLAGS));
        // CMaNGOS characters.ammoId — PLAYER_AMMO_ID (equipped arrows / bullets).
        d.setInt(UpdateFields.PLAYER_AMMO_ID, src.getInt(UpdateFields.PLAYER_AMMO_ID));
        // CMaNGOS characters.actionBars — PLAYER_FIELD_BYTES byte 2 (action-bar toggles).
        d.setInt(UpdateFields.PLAYER_FIELD_BYTES, src.getInt(UpdateFields.PLAYER_FIELD_BYTES));
        if (src.ghost) {
            d.setGhost(true);
            d.setInt(UpdateFields.UNIT_FIELD_HEALTH, Math.max(1, src.health()));
        } else if (src.health() <= 0) {
            d.setInt(UpdateFields.UNIT_FIELD_HEALTH, 0);
        } else {
            d.setInt(UpdateFields.UNIT_FIELD_HEALTH, src.health());
        }
        d.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(1, src.maxHealth()));
        d.setInt(UpdateFields.UNIT_FIELD_POWER1, src.getInt(UpdateFields.UNIT_FIELD_POWER1));
        d.setInt(UpdateFields.UNIT_FIELD_POWER4, src.getInt(UpdateFields.UNIT_FIELD_POWER4));
        d.pools.rememberPoolsOf(src);
        copySkills(src, d);
        copyExploredZones(src, d);
        copyAuras(src, d);
        PetPersist.copyPets(src, d);
        return d;
    }

    static Pet copyPet(Pet src) {
        if (src == null) {
            return null;
        }
        Pet d = new Pet();
        d.guid = src.guid;
        d.entry = src.entry;
        d.name = src.name;
        d.level = src.level;
        d.slot = src.slot;
        d.petType = src.petType;
        d.canRename = src.canRename;
        d.nameTimestamp = src.nameTimestamp;
        System.arraycopy(src.actionBar, 0, d.actionBar, 0, src.actionBar.length);
        if (src.summoned) {
            src.remember();
        }
        d.happiness = src.happiness;
        d.savedHealth = src.savedHealth;
        d.savedPower = src.savedPower;
        d.experience = src.experience;
        d.loyalty = src.loyalty;
        d.loyaltyPoints = src.loyaltyPoints;
        d.loyaltyXp = src.loyaltyXp;
        d.trainingPoints = src.trainingPoints;
        d.unlearnCost = src.unlearnCost;
        d.unlearnSec = src.unlearnSec;
        d.commandState = src.commandState;
        d.reactState = src.reactState;
        d.alive = src.alive;
        d.spells.addAll(src.spells);
        return d;
    }

    /** PLAYER_SKILL_INFO_1_1 — 127 slots × 3 ints (id/step, value/max, bonus). Whatever gave the bonus gives it anew. */
    static void copySkills(Player src, Player d) {
        int base = UpdateFields.PLAYER_SKILL_INFO_1_1;
        for (int i = 0; i < 127 * 3; i++) {
            d.setInt(base + i, i % 3 == 2 ? 0 : src.getInt(base + i));
        }
    }

    /** PLAYER_EXPLORED_ZONES_1 — fog-of-war bitmask (128 ints). */
    static void copyExploredZones(Player src, Player d) {
        int base = UpdateFields.PLAYER_EXPLORED_ZONES_1;
        for (int i = 0; i < Player.PLAYER_EXPLORED_ZONES_SIZE; i++) {
            d.setInt(base + i, src.getInt(base + i));
        }
    }

    /** character_aura holders — spell, remaintime (expireAtMs), stacks, amplitude, caster. */
    static void copyAuras(Player src, Player d) {
        for (org.tbc.world.entity.Unit.Aura a : src.auras) {
            d.auras.add(new org.tbc.world.entity.Unit.Aura(
                    a.spellId(), a.durationMs(), a.stacks(), a.mechanic(),
                    a.expireAtMs(), a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
            d.applied.remember(a.spellId(), src.shields.worthOf(a));
        }
        d.charges.putAll(src.charges);
    }

    static Item copyItem(Item src) {
        Item d = new Item(src.guid, src.entry);
        d.count = src.count;
        d.bag = src.bag;
        d.slot = src.slot;
        System.arraycopy(src.charges, 0, d.charges, 0, d.charges.length);
        d.durability = src.durability;
        d.maxDurability = src.maxDurability;
        d.ownerGuid = src.ownerGuid;
        d.displayId = src.displayId;
        d.inventoryType = src.inventoryType;
        d.itemClass = src.itemClass;
        d.containerSlots = src.containerSlots;
        d.subClass = src.subClass;
        d.copyEnchants(src);
        d.quality = src.quality;
        d.soulbound = src.soulbound;
        return d;
    }
}
