package org.tbc.editor.quest;



/** The types of a creature (creature_template.CreatureType) as the editor offers them; ANY is only for a search. */
enum CreatureTypeChoice {
    ANY(-1, "Any type"),
    NONE(0, "None"),
    BEAST(1, "Beast"),
    DRAGONKIN(2, "Dragonkin"),
    DEMON(3, "Demon"),
    ELEMENTAL(4, "Elemental"),
    GIANT(5, "Giant"),
    UNDEAD(6, "Undead"),
    HUMANOID(7, "Humanoid"),
    CRITTER(8, "Critter"),
    MECHANICAL(9, "Mechanical"),
    TOTEM(11, "Totem"),
    PET(12, "Non-combat Pet"),
    GAS(13, "Gas Cloud");

    final int type;
    final String label;

    CreatureTypeChoice(int type, String label) {
        this.type = type;
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
