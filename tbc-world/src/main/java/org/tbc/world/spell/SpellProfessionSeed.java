package org.tbc.world.spell;

import org.tbc.world.content.CreateSecondaries;

import java.util.Map;

/**
 * Cooking / First Aid craft-menu casts (TRADE_SKILL) and Basic Campfire (TRANS_DOOR GO 29784).
 */
final class SpellProfessionSeed {
    static final int GO_BASIC_CAMPFIRE = 29784;
    static final int CAMPFIRE_CAST_MS = 10_000;
    static final int CAMPFIRE_RECOVERY_MS = 300_000;

    private SpellProfessionSeed() {}

    static void catalog(Map<Integer, SpellEngine.SpellInfo> spells) {
        spells.put(CreateSecondaries.SPELL_APPRENTICE_COOKING, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_APPRENTICE_COOKING, SpellEngine.EFFECT_TRADE_SKILL,
                0, 0, 0, 0, 0, 0f));
        spells.put(CreateSecondaries.SPELL_APPRENTICE_FIRST_AID, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_APPRENTICE_FIRST_AID, SpellEngine.EFFECT_TRADE_SKILL,
                0, 0, 0, 0, 0, 0f));
        spells.put(CreateSecondaries.SPELL_BASIC_CAMPFIRE, new SpellEngine.SpellInfo(
                CreateSecondaries.SPELL_BASIC_CAMPFIRE, SpellEngine.EFFECT_TRANS_DOOR,
                0, 0, 0, 0, 0, 0f, GO_BASIC_CAMPFIRE)
                .withCastTime(CAMPFIRE_CAST_MS).withRecovery(CAMPFIRE_RECOVERY_MS));
    }
}
