package org.tbc.world.spell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-690: a tooltip gives a range, and the server always did the middle of it. */
class SpellAmountTest {
    private static final int FIREBALL = 38692;
    private static final int HOLY_LIGHT = 27136;
    private static final int MANA_POTION = 28499;
    private static final int CORRUPTION = 27216;
    private static final int ABSORB = 28538;
    private static final int LOW = 717;
    private static final int HIGH = 913;
    private static final int HEALTH = 100_000;

    private double roll;
    private int logged;
    private final SpellEngine spells = new SpellEngine(() -> 1.0,
            SpellWiring.defaults().alwaysSucceedSkillRolls().withAmountRoll(() -> roll));
    private final Player p = new Player();
    private final Creature foe = new Creature();
    private final GameMap map = new GameMap(0, 0);
    private long now = 1_000;

    @BeforeEach
    void fighters() {
        p.guid = 7L;
        p.setHealth(100);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, HEALTH);
        foe.guid = 20L;
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        foe.setHealth(HEALTH);
        map.add(p);
        map.add(foe);
        spell(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 4);
        spell(HOLY_LIGHT, SpellEngine.EFFECT_HEAL, 2);
        spell(MANA_POTION, SpellEngine.EFFECT_ENERGIZE, 1);
    }

    @Test
    void aSpellDoesAnythingWithinTheRangeOfItsTooltip() {
        assertEquals(LOW, harm(0));
        assertEquals(LOW, logged, "the client shows the same number");
        assertEquals(LOW + 98, harm(0.5));
        assertEquals(HIGH, harm(Math.nextDown(1.0)));
        assertEquals(HIGH, logged);
    }

    @Test
    void healsAndPotionsVaryToo() {
        for (double r : new double[] {0, Math.nextDown(1.0)}) {
            int expected = r == 0 ? LOW : HIGH;
            roll = r;
            p.setHealth(1_000);
            p.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
            spells.apply(p, p, spells.catalog.info(HOLY_LIGHT), now);
            spells.apply(p, p, spells.catalog.info(MANA_POTION), now);
            assertEquals(1_000 + expected, p.health());
            assertEquals(expected, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        }
    }

    @Test
    void everyNumberInTheRangeCanCome() {
        TreeSet<Integer> seen = new TreeSet<>();
        for (roll = 0; roll < 1; roll += 0.001) {
            seen.add(SpellMods.rolled(spells, spells.catalog.info(FIREBALL)));
        }
        assertEquals(LOW, seen.first());
        assertEquals(HIGH, seen.last());
        assertEquals(HIGH - LOW + 1, seen.size());
    }

    /** TP-SL34-708 */
    @Test
    void ticksKeepTheAmountTheirAuraLandedWith() {
        spells.catalog.putTemplate(CORRUPTION, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 5, 0,
                LOW, HIGH, 40f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        for (double r : new double[] {0, Math.nextDown(1.0)}) {
            roll = r;
            spells.apply(p, foe, spells.catalog.info(CORRUPTION), now);
            roll = 0.5;
            assertEquals(r == 0 ? LOW : HIGH, foe.applied.tick(spells.catalog.info(CORRUPTION)));
            assertEquals(r == 0 ? LOW : HIGH, foe.applied.tick(spells.catalog.info(CORRUPTION)));
        }
    }

    /** TP-SL34-709 */
    @Test
    void aShieldAbsorbsAnythingWithinItsRange() {
        p.setHealth(HEALTH);
        spells.catalog.putTemplate(ABSORB, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 1, 0,
                LOW, HIGH, 40f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 127, 0, 0);
        for (double r : new double[] {0, Math.nextDown(1.0)}) {
            roll = r;
            spells.apply(p, p, spells.catalog.info(ABSORB), now);
            roll = 0.5;
            assertEquals(r == 0 ? LOW : HIGH, p.shields.absorbSchoolDamage(1, HEALTH));
        }
    }

    private int harm(double at) {
        roll = at;
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 1_000);
        now += 2_000;
        int before = foe.health();
        WowBuffer target = new WowBuffer(16);
        target.putU32(SpellCastTargets.UNIT);
        target.putPackedGuid(foe.guid);
        spells.cast(p, map, now, FIREBALL, 1, target, (op, payload) -> {
            if (op == Opcodes.SMSG_SPELLNONMELEEDAMAGELOG) {
                WowBuffer b = new WowBuffer(payload);
                b.getPackedGuid();
                b.getPackedGuid();
                b.getU32();
                logged = b.getU32();
            }
        });
        return before - foe.health();
    }

    private void spell(int id, int effect, int school) {
        spells.catalog.putTemplate(id, effect, 0, school, 0, LOW, HIGH, 40f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(id);
    }
}
