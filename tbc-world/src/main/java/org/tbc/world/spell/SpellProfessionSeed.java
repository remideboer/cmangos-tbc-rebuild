package org.tbc.world.spell;

import org.tbc.world.content.CreateSecondaries;

import java.util.Map;

/**
 * Cooking / First Aid craft-menu casts (TRADE_SKILL), starter CREATE_ITEM recipes,
 * Fishing / Riding openers (DUMMY no-op), and Basic Campfire (TRANS_DOOR GO 29784).
 */
final class SpellProfessionSeed {
    static final int GO_BASIC_CAMPFIRE = 29784;
    static final int CAMPFIRE_CAST_MS = 10_000;
    static final int CAMPFIRE_RECOVERY_MS = 300_000;
    /** Spell.dbc EffectItemType for starter recipes. */
    static final int ITEM_CHARRED_WOLF_MEAT = 2679;
    static final int ITEM_ROASTED_BOAR_MEAT = 2681;
    static final int ITEM_HERB_BAKED_EGG = 6888;
    static final int ITEM_COOKED_CRAB_CLAW = 2682;
    static final int ITEM_LINEN_BANDAGE = 1251;

    private SpellProfessionSeed() {}

    /** SpellFocusObject.dbc Cooking Fire — RequiredSpellFocus for starter cook recipes. */
    static final int SPELL_FOCUS_COOKING = 4;
    /** spell_template reagents for starter cook recipes. */
    static final int REAGENT_STRINGY_WOLF_MEAT = 2672;
    static final int REAGENT_CHUNK_OF_BOAR_MEAT = 769;
    static final int REAGENT_SMALL_EGG = 6889;
    static final int REAGENT_MILD_SPICES = 2678;

    static void catalog(Map<Integer, SpellEngine.SpellInfo> spells, Map<Integer, Integer> requiresSpellFocus,
                        SpellReagents reagents) {
        spells.put(CreateSecondaries.SPELL_APPRENTICE_COOKING, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_APPRENTICE_COOKING, SpellEngine.EFFECT_TRADE_SKILL,
                0, 0, 0, 0, 0, 0f));
        spells.put(CreateSecondaries.SPELL_APPRENTICE_FIRST_AID, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_APPRENTICE_FIRST_AID, SpellEngine.EFFECT_TRADE_SKILL,
                0, 0, 0, 0, 0, 0f));
        spells.put(CreateSecondaries.SPELL_APPRENTICE_FISHING, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_APPRENTICE_FISHING, SpellEngine.EFFECT_DUMMY,
                0, 0, 0, 0, 0, 0f));
        spells.put(CreateSecondaries.SPELL_APPRENTICE_RIDING, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_APPRENTICE_RIDING, SpellEngine.EFFECT_DUMMY,
                0, 0, 0, 0, 0, 0f));
        spells.put(CreateSecondaries.SPELL_BASIC_CAMPFIRE, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_BASIC_CAMPFIRE, SpellEngine.EFFECT_TRANS_DOOR,
                0, 0, 0, 0, 0, 0f, GO_BASIC_CAMPFIRE)
                .withCastTime(CAMPFIRE_CAST_MS).withRecovery(CAMPFIRE_RECOVERY_MS));
        createItem(spells, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, ITEM_CHARRED_WOLF_MEAT);
        createItem(spells, CreateSecondaries.SPELL_ROASTED_BOAR_MEAT, ITEM_ROASTED_BOAR_MEAT);
        createItem(spells, CreateSecondaries.SPELL_HERB_BAKED_EGG, ITEM_HERB_BAKED_EGG);
        createItem(spells, CreateSecondaries.SPELL_COOKED_CRAB_CLAW, ITEM_COOKED_CRAB_CLAW);
        createItem(spells, CreateSecondaries.SPELL_LINEN_BANDAGE, ITEM_LINEN_BANDAGE);
        if (requiresSpellFocus != null) {
            requiresSpellFocus.put(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, SPELL_FOCUS_COOKING);
            requiresSpellFocus.put(CreateSecondaries.SPELL_ROASTED_BOAR_MEAT, SPELL_FOCUS_COOKING);
            requiresSpellFocus.put(CreateSecondaries.SPELL_HERB_BAKED_EGG, SPELL_FOCUS_COOKING);
            requiresSpellFocus.put(CreateSecondaries.SPELL_COOKED_CRAB_CLAW, SPELL_FOCUS_COOKING);
        }
        if (reagents != null) {
            reagents.put(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, REAGENT_STRINGY_WOLF_MEAT, 1);
            reagents.put(CreateSecondaries.SPELL_ROASTED_BOAR_MEAT, REAGENT_CHUNK_OF_BOAR_MEAT, 1);
            reagents.put(CreateSecondaries.SPELL_HERB_BAKED_EGG, REAGENT_SMALL_EGG, 1);
            reagents.put(CreateSecondaries.SPELL_HERB_BAKED_EGG, REAGENT_MILD_SPICES, 1);
        }
    }

    private static void createItem(Map<Integer, SpellEngine.SpellInfo> spells, int spellId, int itemId) {
        spells.put(spellId, new SpellEngine.SpellInfo(
                spellId, SpellEngine.EFFECT_CREATE_ITEM, 0, 0, 0, 1, 1, 0f, itemId));
    }
}
