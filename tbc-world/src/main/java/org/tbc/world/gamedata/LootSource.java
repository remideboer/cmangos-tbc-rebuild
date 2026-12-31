package org.tbc.world.gamedata;

import java.util.Locale;

/** Where loot comes from: every source numbers its own loot tables. The second name is the table of CMaNGOS. */
public enum LootSource {
    CREATURE("creature"), OBJECT("gameobject"), SKINNING("skinning"), ITEM("item"), DISENCHANTING("disenchant"),
    PROSPECTING("prospecting"), PICKPOCKETING("pickpocketing"), FISHING("fishing"), MAIL("mail"),
    /** Lists that the others roll, such as the greens of a level range. */
    SHARED("reference");

    final String cmangosTable;

    LootSource(String cmangos) {
        this.cmangosTable = cmangos + "_loot_template";
    }

    /** As in {@code loot_table.source}. */
    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }
}
