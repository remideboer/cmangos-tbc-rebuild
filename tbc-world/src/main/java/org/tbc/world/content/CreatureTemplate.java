package org.tbc.world.content;

/**
 * One kind of creature, as {@code creature_template} describes it: name, looks, level, side, and what it can do for a
 * player. Each creature on the map is made from one.
 */
public record CreatureTemplate(int entry, String name, int display, int faction, int hp, int level, int npcFlags,
                               String scriptName, String gossip, int trainerType,
                               String subName, String iconName, int display2, int display3, int display4,
                               int typeFlags, int type, int family, int rank, int petSpellDataId,
                               float healthMultiplier, float powerMultiplier, int racialLeader,
                               String aiName, int extraFlags, float minMeleeDmg, float maxMeleeDmg,
                               int meleeAttackTime, float combatReach, int lootId, int minLootGold, int maxLootGold,
                               int inhabitType) {
    public CreatureTemplate(int entry, String name, int display, int faction, int hp, int level, int npcFlags,
                            String scriptName, String gossip, int trainerType) {
        this(entry, name, display, faction, hp, level, npcFlags, scriptName, gossip, trainerType,
                "", "", 0, 0, 0, 0, 0, 0, 0, 0, 1f, 1f, 0);
    }

    public CreatureTemplate(int entry, String name, int display, int faction, int hp, int level, int npcFlags,
                            String scriptName, String gossip, int trainerType,
                            String subName, String iconName, int display2, int display3, int display4,
                            int typeFlags, int type, int family, int rank, int petSpellDataId,
                            float healthMultiplier, float powerMultiplier, int racialLeader) {
        this(entry, name, display, faction, hp, level, npcFlags, scriptName, gossip, trainerType,
                subName, iconName, display2, display3, display4, typeFlags, type, family, rank, petSpellDataId,
                healthMultiplier, powerMultiplier, racialLeader,
                "", 0, 1f, 3f, 2000, 1.5f, 0, 0, 0,
                org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT);
    }

    /** Same template with a new name and primary display. Other columns stay as loaded. */
    public CreatureTemplate withNameAndDisplay(String name, int display) {
        return withEdited(name, display, type, faction);
    }

    /** Same template with other npcFlags. Other columns stay as loaded. */
    CreatureTemplate withNpcFlags(int flags) {
        return new CreatureTemplate(entry, name, display, faction, hp, level, flags, scriptName, gossip,
                trainerType, subName, iconName, display2, display3, display4, typeFlags, type, family, rank,
                petSpellDataId, healthMultiplier, powerMultiplier, racialLeader, aiName, extraFlags,
                minMeleeDmg, maxMeleeDmg, meleeAttackTime, combatReach, lootId, minLootGold, maxLootGold,
                inhabitType);
    }

    /** Name, primary display, creature type, and faction. Other columns stay as loaded. */
    public CreatureTemplate withEdited(String name, int display, int type, int faction) {
        return new CreatureTemplate(entry, name, display, faction, hp, level, npcFlags, scriptName, gossip,
                trainerType, subName, iconName, display2, display3, display4, typeFlags, type, family, rank,
                petSpellDataId, healthMultiplier, powerMultiplier, racialLeader, aiName, extraFlags,
                minMeleeDmg, maxMeleeDmg, meleeAttackTime, combatReach, lootId, minLootGold, maxLootGold,
                inhabitType);
    }
}

