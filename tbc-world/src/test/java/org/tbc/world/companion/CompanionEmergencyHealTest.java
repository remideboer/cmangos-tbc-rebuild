package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Gift of the Naaru 28880 as Spell.dbc has it: APPLY_AURA + PERIODIC_HEAL, 15 s, RecoveryTime 180 s.
 * Context pack companion-spell-classification: an emergency heal below the threshold, never a top-off.
 */
class CompanionEmergencyHealTest {
    private static final SpellEngine.SpellInfo GIFT = new SpellEngine.SpellInfo(28880,
            SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 2, 0, 10, 10, 40f, 0, 0,
            0, 1_500, 180_000, 15_000, 3_000, 0, 0, 0, 0f, 0f, 0, 0);

    @Test
    void decideEmergencyWhenEveryoneIsHealthyShouldSkip() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 100);
        assertNull(CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(), 0.5f));
        owner.setHealth(60);
        assertNull(CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(), 0.5f), "60% is above 50%");
    }

    @Test
    void decideEmergencyWhenOwnerBelowThresholdShouldHealOwner() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 40);
        assertSame(owner, CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(), 0.5f));
        assertNull(CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(), 0.3f),
                "role YAML emergencyHealPct 0.3");
    }

    @Test
    void decideEmergencyWhenSelfAndOwnerLowShouldPreferSelf() {
        Creature body = unit(1L, 100, 30);
        Player owner = player(2L, 100, 20);
        assertSame(body, CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(), 0.5f));
    }

    @Test
    void decideEmergencyWhenGroupMemberLowShouldPickTheLowest() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 100);
        Player a = player(3L, 100, 45);
        Player b = player(4L, 100, 25);
        assertSame(b, CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(a, b), 0.5f));
        b.x = 100f;
        assertSame(a, CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(a, b), 0.5f), "range");
    }

    @Test
    void decideEmergencyWhenTheHotIsAlreadyTickingShouldSkip() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 40);
        new SpellEngine().apply(body, owner, GIFT, 1_000L);
        owner.setHealth(40);
        assertTrue(owner.hasAura(GIFT.id()));
        assertNull(CompanionHealPolicy.decideEmergency(GIFT, body, owner, 0, List.of(), 0.5f));
    }

    @Test
    void decideEmergencyWhenCostCannotBePaidShouldSkip() {
        SpellEngine.SpellInfo costly = new SpellEngine.SpellInfo(28880, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_HEAL, 2, 50, 10, 10, 40f, 0, 0,
                0, 1_500, 180_000, 15_000, 3_000, 0, 0, 0, 0f, 0f, 0, 0);
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 40);
        assertNull(CompanionHealPolicy.decideEmergency(costly, body, owner, 10, List.of(), 0.5f));
        assertSame(owner, CompanionHealPolicy.decideEmergency(costly, body, owner, 60, List.of(), 0f),
                "0 falls back to EMERGENCY_HEAL_BELOW_PCT");
    }

    @Test
    void decideWhenEmergencyHealShouldStayOutOfNormalTriage() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 70);
        assertNull(CompanionHealPolicy.decide(GIFT, body, owner, 200, true, 1, List.of()),
                "30% missing would pass the combat floor; Gift waits for the threshold");
    }

    private static Creature unit(long guid, int maxHp, int hp) {
        Creature c = new Creature();
        c.guid = guid;
        c.mapId = 0;
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        c.setHealth(hp);
        return c;
    }

    private static Player player(long guid, int maxHp, int hp) {
        Player p = new Player();
        p.guid = guid;
        p.mapId = 0;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        p.setHealth(hp);
        p.x = 1f;
        return p;
    }
}
