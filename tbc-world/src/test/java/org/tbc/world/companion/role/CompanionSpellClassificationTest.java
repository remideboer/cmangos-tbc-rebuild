package org.tbc.world.companion.role;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.tbc.world.companion.role.CompanionAbilityTags.SpellClass;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Companion spell classification (context pack companion-spell-classification). Rows come from
 * mangos-tbc sql/base/dbc/original_data/Spell.sql: Effect1-3, EffectApplyAuraName1-3,
 * RecoveryTime, CategoryRecoveryTime, and DurationIndex resolved to ms (-1 = 0, permanent).
 */
class CompanionSpellClassificationTest {

    static Stream<Arguments> spells() {
        return Stream.of(
                row("Power Word: Fortitude", 1243, SpellClass.BUFF, 6, 29, 0, 0, 1800000),
                row("Power Word: Fortitude r7", 25389, SpellClass.BUFF, 6, 29, 0, 0, 1800000),
                row("Mark of the Wild", 1126, SpellClass.BUFF, 6, 22, 0, 0, 1800000),
                row("Mark of the Wild r8", 26990, SpellClass.BUFF, 6, 22, 0, 0, 1800000, new int[] {6, 29}, new int[] {6, 143}),
                row("Arcane Intellect", 1459, SpellClass.BUFF, 6, 29, 0, 0, 1800000),
                row("Arcane Intellect r6", 27126, SpellClass.BUFF, 6, 29, 0, 0, 1800000),
                row("Blessing of Might", 19740, SpellClass.BUFF, 6, 99, 0, 0, 600000, new int[] {6, 124}),
                row("Blessing of Kings", 20217, SpellClass.BUFF, 6, 137, 0, 0, 600000),
                row("Battle Shout", 6673, SpellClass.BUFF, 6, 99, 0, 0, 120000),
                row("Battle Shout r3", 2048, SpellClass.BUFF, 6, 99, 0, 0, 120000),
                row("Thorns", 467, SpellClass.BUFF, 6, 15, 0, 0, 600000),
                row("Inner Fire", 588, SpellClass.BUFF, 6, 22, 0, 0, 600000),
                row("Demon Skin", 687, SpellClass.BUFF, 6, 22, 0, 0, 1800000, new int[] {6, 161}),
                row("Lightning Shield", 324, SpellClass.BUFF, 6, 42, 0, 0, 600000),
                row("Aspect of the Hawk", 13165, SpellClass.BUFF, 6, 124, 0, 0, 0, new int[] {6, 42}),
                row("Divine Spirit", 14752, SpellClass.BUFF, 6, 29, 0, 0, 1800000, new int[] {6, 174}, new int[] {6, 175}),
                row("Shadow Protection", 976, SpellClass.BUFF, 6, 143, 0, 0, 600000),
                row("Devotion Aura", 465, SpellClass.BUFF, 35, 22, 0, 0, 0),
                row("Frost Armor", 168, SpellClass.BUFF, 6, 22, 0, 0, 1800000, new int[] {6, 42}),
                row("Ice Armor", 7302, SpellClass.BUFF, 6, 22, 0, 0, 1800000, new int[] {6, 42}, new int[] {6, 22}),
                row("Gift of the Naaru", 28880, SpellClass.HEAL, 6, 8, 180000, 0, 15000),
                row("Renew", 139, SpellClass.HEAL, 6, 8, 0, 0, 15000, new int[] {6, 22}),
                row("Rejuvenation", 774, SpellClass.HEAL, 6, 8, 0, 0, 12000, new int[] {6, 189}),
                row("Regrowth", 8936, SpellClass.HEAL, 10, 0, 0, 0, 21000, new int[] {6, 8}),
                row("Lesser Heal", 2050, SpellClass.HEAL, 10, 0, 0, 0, 0),
                row("Holy Light", 635, SpellClass.HEAL, 10, 0, 0, 0, 0),
                row("Blood Fury", 20572, SpellClass.OTHER, 6, 99, 120000, 0, 15000, new int[] {6, 124}),
                row("Blood Fury (AP+SP)", 33697, SpellClass.OTHER, 6, 99, 120000, 0, 15000, new int[] {6, 13}, new int[] {6, 135}),
                row("Berserking", 26297, SpellClass.OTHER, 3, 0, 180000, 0, 0),
                row("Stoneform", 20594, SpellClass.OTHER, 6, 101, 180000, 0, 8000, new int[] {6, 41}),
                row("Will of the Forsaken", 7744, SpellClass.OTHER, 6, 77, 120000, 0, 5000, new int[] {6, 77}, new int[] {6, 77}),
                row("Arcane Torrent (mana)", 28730, SpellClass.OTHER, 6, 27, 120000, 0, 2000, new int[] {3, 0}),
                row("Arcane Torrent (energy)", 25046, SpellClass.OTHER, 6, 27, 120000, 0, 2000),
                row("Shadowmeld", 20580, SpellClass.OTHER, 6, 16, 0, 10000, 0),
                row("Perception", 20600, SpellClass.OTHER, 6, 17, 180000, 0, 20000),
                row("Escape Artist", 20589, SpellClass.OTHER, 108, 0, 105000, 0, 0, new int[] {108, 0}),
                row("War Stomp", 20549, SpellClass.OTHER, 6, 12, 120000, 0, 2000),
                row("Cannibalize", 20577, SpellClass.OTHER, 3, 0, 120000, 0, 0),
                row("Mana Tap", 28734, SpellClass.OTHER, 8, 0, 30000, 0, 600000, new int[] {6, 4}),
                row("Find Treasure", 2481, SpellClass.OTHER, 6, 45, 0, 0, 0),
                row("Power Word: Shield", 17, SpellClass.OTHER, 6, 69, 0, 4000, 30000),
                row("Innervate", 29166, SpellClass.OTHER, 6, 134, 360000, 0, 20000, new int[] {6, 110}),
                row("Evocation", 12051, SpellClass.OTHER, 6, 21, 480000, 0, 8000),
                row("Ice Block", 45438, SpellClass.OTHER, 6, 12, 0, 300000, 10000, new int[] {6, 39}, new int[] {6, 39}),
                row("Rapid Fire", 3045, SpellClass.OTHER, 6, 140, 0, 300000, 15000),
                row("Recklessness", 1719, SpellClass.OTHER, 6, 52, 0, 1800000, 15000, new int[] {6, 87}, new int[] {6, 77}),
                row("Bear Form", 5487, SpellClass.OTHER, 6, 36, 0, 0, 0, new int[] {6, 77}),
                row("Battle Stance", 2457, SpellClass.OTHER, 6, 36, 0, 1000, 0),
                row("Blessing of Wisdom", 19742, SpellClass.OTHER, 6, 85, 0, 0, 600000));
    }

    /** name, id, expected, effect1, aura1, RecoveryTime, CategoryRecoveryTime, duration ms, {effect, aura} 2-3. */
    private static Arguments row(String name, int id, SpellClass expected, int effect, int aura,
                                 int recoveryMs, int categoryRecoveryMs, int durationMs, int[]... extras) {
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(id, effect, aura, 0, 0, 1, 1, 30f, 0, 0,
                0, 1_500, recoveryMs, durationMs, 0, 0, 0, 0, 0f, 0f, 0, 0);
        List<SpellEngine.SpellInfo> rest = new ArrayList<>();
        for (int[] e : extras) {
            rest.add(new SpellEngine.SpellInfo(id, e[0], e[1], 0, 0, 1, 1, 30f));
        }
        return Arguments.of(name, sp, rest, categoryRecoveryMs, expected);
    }

    @ParameterizedTest(name = "{0} -> {4}")
    @MethodSource("spells")
    void classifyWhenSpellDbcRowShouldMatchTheTable(String name, SpellEngine.SpellInfo sp,
                                                     List<SpellEngine.SpellInfo> extras, int categoryRecoveryMs,
                                                     SpellClass expected) {
        assertEquals(expected, CompanionAbilityTags.classify(sp, extras, categoryRecoveryMs), name);
        assertEquals(expected == SpellClass.BUFF, CompanionAbilityTags.isBuff(sp, extras, categoryRecoveryMs), name);
    }

    @Test
    void giftOfTheNaaruShouldBeAnEmergencyHealAndNeverABuff() {
        SpellEngine.SpellInfo gift = new SpellEngine.SpellInfo(28880, SpellEngine.EFFECT_APPLY_AURA, 8, 2, 0, 10, 10,
                40f, 0, 0, 1_500, 1_500, 180_000, 15_000, 3_000, 0, 0, 0, 0f, 0f, 0, 0);
        SpellEngine.SpellInfo renew = new SpellEngine.SpellInfo(139, SpellEngine.EFFECT_APPLY_AURA, 8, 2, 30, 9, 9,
                40f, 0, 0, 0, 1_500, 0, 15_000, 3_000, 0, 0, 0, 0f, 0f, 0, 0);

        assertFalse(CompanionAbilityTags.isBuff(gift));
        assertTrue(CompanionAbilityTags.has(gift, AbilityTag.HOT));
        assertFalse(CompanionAbilityTags.has(gift, AbilityTag.BUFF));
        assertTrue(CompanionAbilityTags.isEmergencyHeal(gift), "180 s RecoveryTime");
        assertFalse(CompanionAbilityTags.isEmergencyHeal(renew), "no cooldown: normal heal triage");
        assertFalse(CompanionAbilityTags.isEmergencyHeal(null));
        assertEquals(SpellClass.OTHER, CompanionAbilityTags.classify(null, null, 0));
    }
}
