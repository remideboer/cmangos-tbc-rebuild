package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Companion EFFECT_HEAL triage: OOC regen vs cast, self-first, mana reserve, overheal skip.
 */
class CompanionHealPolicyTest {

    /** Holy Light–shaped: mana 35, heal 42–51 → expected 46. */
    private static final SpellInfo HEAL =
            new SpellInfo(635, SpellEngine.EFFECT_HEAL, 0, 2, 35, 42, 51, 40f);

    @Test
    void decideWhenOocFivePercentMissingNoHostilesShouldSkip() {
        Creature body = unit(1L, 100, 95);
        Player owner = player(2L, 100, 100);
        assertNull(CompanionHealPolicy.decide(HEAL, body, owner, 200, false, 0, List.of()));
    }

    @Test
    void decideWhenOocTwentyPercentMissingNoHostilesShouldHealSelf() {
        // 20% of 300 = 60 missing ≥ half of expected heal 46 (overheal rule).
        Creature body = unit(1L, 300, 240);
        Player owner = player(2L, 300, 300);
        assertSame(body, CompanionHealPolicy.decide(HEAL, body, owner, 200, false, 0, List.of()));
    }

    @Test
    void decideWhenSelfAndOwnerInjuredShouldPreferSelf() {
        Creature body = unit(1L, 100, 50);
        Player owner = player(2L, 100, 45);
        assertSame(body, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
    }

    /** TP-SL34-650 */
    @Test
    void decideWhenOwnerIsInDangerAndSelfIsNotShouldHealOwner() {
        Creature body = unit(1L, 100, 50);
        Player owner = player(2L, 100, 40);
        assertSame(owner, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
    }

    @Test
    void decideWhenSelfCriticalShouldNotHealOwner() {
        Creature body = unit(1L, 100, 40);
        Player owner = player(2L, 100, 10);
        // Self at exactly 40% is critical — only self (or skip if self not eligible).
        // 40% missing is enough for combat path; heal self.
        assertSame(body, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 3, List.of()));
        body.setHealth(35);
        assertSame(body, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 3, List.of()));
    }

    @Test
    void decideWhenHighThreatLowManaShouldSkipAllyHealButAllowSelf() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 40);
        // One cast left (35 mana) under high threat — must not spend last cast on owner.
        assertNull(CompanionHealPolicy.decide(HEAL, body, owner, 35, true, 2, List.of()));
        body.setHealth(40);
        assertSame(body, CompanionHealPolicy.decide(HEAL, body, owner, 35, true, 2, List.of()));
    }

    @Test
    void decideWhenOverhealWouldWasteManaOocShouldSkip() {
        // Missing 10 HP but expected heal 46 → overheal > 50% of spell; OOC quiet.
        Creature body = unit(1L, 200, 190);
        Player owner = player(2L, 200, 200);
        assertNull(CompanionHealPolicy.decide(HEAL, body, owner, 200, false, 0, List.of()));
    }

    @Test
    void decideWhenOwnerInjuredAndSelfFullShouldHealOwner() {
        Creature body = unit(1L, 100, 100);
        Player owner = player(2L, 100, 50);
        assertSame(owner, CompanionHealPolicy.decide(HEAL, body, owner, 200, false, 0, List.of()));
    }

    @Test
    void decideWhenOtherCompanionInjuredAndOwnerFullShouldHealThatCompanion() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 1000);
        Creature mate = unit(3L, 1000, 500);
        mate.x = 1f;
        Companion other = new Companion(3L, new Player(), new org.tbc.world.entity.Pet());
        other.setWorldBody(mate);
        owner.companions[1] = other;
        assertSame(mate, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
    }

    @Test
    void decideWhenOwnerAndOtherCompanionInjuredShouldPreferOwner() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 500);
        Creature mate = unit(3L, 1000, 450);
        mate.x = 1f;
        Companion other = new Companion(3L, new Player(), new org.tbc.world.entity.Pet());
        other.setWorldBody(mate);
        owner.companions[1] = other;
        assertSame(owner, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
        mate.setHealth(400);
        assertSame(mate, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()), "in danger");
    }

    /** Combat chip damage (6%) with a large heal must not top off — efficiency gate. */
    @Test
    void decideWhenCombatSixPercentMissingLargeHealShouldSkip() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 940); // 6% missing, expected heal 46 → wasteful
        assertNull(CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
    }

    @Test
    void decideWhenCombatFifteenPercentMissingShouldHealOwner() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 850); // 15% missing ≥ floor; missing 150 ≥ 50% of 46
        assertSame(owner, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
    }

    @Test
    void decideWhenCombatMissingMeetsMaxOfPctAndEfficiencyFloorShouldAllow() {
        // Max 200 → floor = max(30, 23) = 30; missing 30 exactly.
        Creature body = unit(1L, 200, 200);
        Player owner = player(2L, 200, 170);
        assertSame(owner, CompanionHealPolicy.decide(HEAL, body, owner, 200, true, 1, List.of()));
    }

    private static Creature unit(long guid, int maxHp, int hp) {
        Creature c = new Creature();
        c.guid = guid;
        c.mapId = 0;
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        c.setHealth(hp);
        c.x = 0f;
        c.y = 0f;
        c.z = 0f;
        return c;
    }

    private static Player player(long guid, int maxHp, int hp) {
        Player p = new Player();
        p.guid = guid;
        p.mapId = 0;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        p.setHealth(hp);
        p.x = 1f;
        p.y = 0f;
        p.z = 0f;
        return p;
    }
}
