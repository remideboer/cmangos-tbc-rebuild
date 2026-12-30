package org.tbc.world.spell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-676 to 680: finishing moves over time, and those with a script, only did what one point is worth. */
class FinishingMovesTest {
    private static final int WARRIOR = 4;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final int RUPTURE = 26867;
    private static final int RIP = 27008;
    private static final int REND = 25208;
    private static final int EXPOSE_ARMOR = 26866;
    private static final int EVISCERATE = 2098;
    private static final int ENVENOM = 32684;
    private static final int DEADLY_POISON = 27187;
    private static final int BITE = 24248;
    private static final int IDOL = 34241;
    private static final int DEATHMANTLE = 37169;
    private static final int PERIODIC = SpellEngine.SPELL_AURA_PERIODIC_DAMAGE;
    private static final int FINISHER = ComboPoints.FINISHING_MOVE_DAMAGE;
    private static final int POWER = 1_000;
    private static final int HEALTH = 100_000;

    private final SpellEngine spells = SpellEngine.alwaysHit();
    private final Player p = new Player();
    private final Creature foe = new Creature();
    private final GameMap map = new GameMap(0, 0);
    private long now = 1_000;

    @BeforeEach
    void fighters() {
        p.guid = 7L;
        p.setHealth(100);
        p.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, POWER);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, 100);
        foe.guid = 20L;
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        foe.setHealth(HEALTH);
        map.add(p);
        map.add(foe);
    }

    /** TP-SL34-676 */
    @Test
    void ruptureLastsLongerAndHurtsMoreWithEachPoint() {
        overTime(RUPTURE, ROGUE, 0x100000L, 70, 6_000, 2_000);
        spells.combo.note(RUPTURE, FINISHER, 11f, 0x100000, 16_000);
        finish(RUPTURE, 1);
        assertEquals(8_000, lasts(RUPTURE));
        assertEquals(70 + 11 + 10, tick(RUPTURE));
        finish(RUPTURE, 5);
        assertEquals(16_000, lasts(RUPTURE));
        assertEquals(70 + 55 + 30, tick(RUPTURE), "only three points add attack power");
    }

    /** TP-SL34-677 */
    @Test
    void ripAndRendGrowWithAttackPower() {
        overTime(RIP, DRUID, 0x800000L, 24, 12_000, 2_000);
        spells.combo.note(RIP, FINISHER, 47f, 0x800000, 12_000);
        finish(RIP, 5);
        assertEquals(24 + 235 + 40, tick(RIP), "only four points add attack power");
        overTime(IDOL, 0, 0L, 7, 0, 0);
        p.gear.spells.add(IDOL);
        finish(RIP, 5);
        assertEquals(24 + 235 + 40 + 35, tick(RIP));

        overTime(REND, WARRIOR, 0x20L, 26, 21_000, 3_000);
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 400f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 800f);
        finish(REND, 0);
        assertEquals(26 + 4, tick(REND));
    }

    /** TP-SL34-678 */
    @Test
    void exposeArmorTakesArmorForEachPoint() {
        spells.catalog.putTemplate(EXPOSE_ARMOR, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1, 0, 0, 0,
                5f, 0, 0, 0, 30_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0);
        spells.combo.note(EXPOSE_ARMOR, FINISHER, -410f, 0x80000, 30_000);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 5_000);
        finish(EXPOSE_ARMOR, 3);
        assertEquals(5_000 - 3 * 410, foe.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(0, p.combo.comboPoints());
    }

    /** TP-SL34-679 */
    @Test
    void envenomNeedsPoisonOfTheRogueAndUsesADoseForEachPoint() {
        atOnce(ENVENOM, ROGUE, 0x800800000L, ConsumedAuras.AURA_STATE_DEADLY_POISON, 180, 1f);
        overTime(DEADLY_POISON, ROGUE, 0x10000L, 45, 12_000, 3_000);
        spells.rules.enchants.putStackLimit(DEADLY_POISON, 5);
        p.combo.addComboPoints(foe, 3);
        assertFalse(cast(ENVENOM), "nothing to use");
        poison(4);
        assertTrue(foe.states.hasAuraState(ConsumedAuras.AURA_STATE_DEADLY_POISON));
        assertEquals(3 * 180 + 90, finish(ENVENOM, 3));
        assertEquals(1, foe.auras.get(0).stacks());
        p.gear.spells.add(DEATHMANTLE);
        assertEquals(180 + 30 + 5 * 40, finish(ENVENOM, 5), "one dose left, but the set counts points");
        assertFalse(foe.hasAura(DEADLY_POISON));
        assertFalse(foe.states.hasAuraState(ConsumedAuras.AURA_STATE_DEADLY_POISON));
        assertEquals(3 + 5 * 2 + 60 + 2 * 40, finish(EVISCERATE, 2));
    }

    /** TP-SL34-680 */
    @Test
    void ferociousBiteTurnsTheEnergyThatIsLeftIntoDamage() {
        atOnce(BITE, DRUID, 0x800000L, 0, 60, 4f);
        spells.combo.note(BITE, FINISHER, 169f, 0x800000, 0);
        p.setInt(UpdateFields.UNIT_FIELD_POWER4, 50);
        assertEquals(60 + 2 * 169 + 60 + 50 * 4, finish(BITE, 2));
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_POWER4));
        assertEquals(60 + 2 * 169 + 60, finish(BITE, 2));
    }

    private void overTime(int id, int family, long flags, int amount, int lastsMs, int everyMs) {
        spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, PERIODIC, 1, 0, amount, amount, 5f, 0, 0, 0, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, everyMs, 0, 0);
        spells.rules.put(id, new SpellRules.Row(family, flags, 0, 1f, 0f, 0, 0));
    }

    private void atOnce(int id, int family, long flags, int state, int amount, float multiplier) {
        spells.catalog.putTemplate(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, amount, amount, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        spells.rules.put(id, new SpellRules.Row(family, flags, state, multiplier, 0f, 0, 0));
        spells.rules.putAbility(id, new SpellRules.Ability(true, 0, FINISHER, 0, 0, 2, 0, false));
        spells.combo.note(id, FINISHER, 0f, (int) flags, 0);
    }

    private void poison(int doses) {
        for (int i = 0; i < doses; i++) {
            spells.apply(p, foe, spells.catalog.info(DEADLY_POISON), now);
        }
    }

    /** Returns the damage it did at once. */
    private int finish(int spell, int points) {
        p.combo.clearComboPoints();
        if (points > 0) {
            p.combo.addComboPoints(foe, points);
        }
        int before = foe.health();
        assertTrue(cast(spell));
        return before - foe.health();
    }

    private boolean cast(int spell) {
        p.spells.add(spell);
        WowBuffer target = new WowBuffer(16);
        target.putU32(SpellCastTargets.UNIT);
        target.putPackedGuid(foe.guid);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 10_000);
        now += 2_000;
        return spells.cast(p, map, now, spell, 1, target, (op, payload) -> { });
    }

    private int lasts(int spell) {
        return foe.auras.stream().filter(a -> a.spellId() == spell).findFirst().orElseThrow().durationMs();
    }

    private int tick(int spell) {
        return foe.applied.tick(foe.applied.of(spell).get(0));
    }
}
