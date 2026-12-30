package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rogue combo points on the 8606 wire.
 * Spell.dbc 1752 Sinister Strike effect 2 is +1. Eviscerate 2098 is a finishing
 * move (AttributesEx 0x100000): base roll 1..5 plus 5 per point, plus AP * points * 0.03.
 * Slice and Dice 5171 DurationIndex 185 is 6000..21000 across 5 points.
 * SMSG_UPDATE_COMBO_POINTS is packed target guid + uint8 points (Player::SendComboPoints).
 */
class RogueComboPointsTest {
    private static final int SINISTER_STRIKE = 1752;
    private static final int EVISCERATE = 2098;
    private static final int SLICE_AND_DICE = 5171;
    private static final int NO_COMBO_POINTS = 0x49;

    @Test
    void sinisterStrikeShouldGrantOnePointAndTellTheClient() {
        Fixture f = new Fixture();
        assertTrue(f.cast(0, SINISTER_STRIKE, f.mob.guid));
        assertEquals(1, f.rogue.combo.comboPoints());
        assertCombo(f.combos.get(f.combos.size() - 1), f.mob.guid, 1);

        assertTrue(f.cast(1_500, SINISTER_STRIKE, f.mob.guid));
        assertEquals(2, f.rogue.combo.comboPoints());
        assertCombo(f.combos.get(f.combos.size() - 1), f.mob.guid, 2);
    }

    @Test
    void sinisterStrikeOnANewTargetShouldResetAndDropTheOldHolder() {
        Fixture f = new Fixture();
        Creature other = f.mob(21L);
        assertTrue(f.cast(0, SINISTER_STRIKE, f.mob.guid));
        assertTrue(f.cast(1_500, SINISTER_STRIKE, f.mob.guid));
        assertTrue(f.cast(3_000, SINISTER_STRIKE, other.guid));
        assertEquals(1, f.rogue.combo.comboPoints());
        assertCombo(f.combos.get(f.combos.size() - 1), other.guid, 1);

        f.mob.setHealth(0);
        assertEquals(1, f.rogue.combo.comboPoints());
    }

    @Test
    void eviscerateWithoutPointsOrOnTheWrongTargetShouldFailBeforeTheGcd() {
        Fixture f = new Fixture();
        assertFalse(f.cast(5_000, EVISCERATE, f.mob.guid));
        assertEquals(NO_COMBO_POINTS, f.lastFail());
        assertEquals(0, f.rogue.combo.comboPoints());
        assertTrue(f.cast(5_000, SINISTER_STRIKE, f.mob.guid), "a refused finisher must not start the GCD");

        Creature other = f.mob(22L);
        assertFalse(f.cast(6_500, EVISCERATE, other.guid));
        assertEquals(NO_COMBO_POINTS, f.lastFail());
        assertEquals(1, f.rogue.combo.comboPoints());
    }

    @Test
    void sinisterStrikeThatAsksForTheBackOfTheTargetShouldBeRefusedBeforeItsCost() {
        Fixture f = new Fixture();
        f.spells.rules.posture.put(SINISTER_STRIKE, new CastPosture.Row(0, 0, 0, 0, true, false));
        f.mob.o = org.tbc.world.combat.MeleeReach.angleTo(f.mob.x, f.mob.y, f.rogue.x, f.rogue.y);
        assertFalse(f.cast(0, SINISTER_STRIKE, f.mob.guid));
        assertEquals(CastPosture.SPELL_FAILED_NOT_BEHIND, f.lastFail());
        assertEquals(10_000, f.rogue.getInt(UpdateFields.UNIT_FIELD_POWER4));
    }

    @Test
    void eviscerateShouldAddPerPointAndAttackPowerThenSpendThePoints() {
        Fixture f = new Fixture();
        f.rogue.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 100);
        for (int i = 0; i < 3; i++) {
            assertTrue(f.cast(i * 1_500L, SINISTER_STRIKE, f.mob.guid));
        }
        assertEquals(3, f.rogue.combo.comboPoints());
        int before = f.mob.health();
        assertTrue(f.cast(4_500, EVISCERATE, f.mob.guid));
        // Spell.dbc base 1..5 averages 3, plus 5 * 3, plus 100 * 3 * 0.03.
        assertEquals(27, before - f.mob.health());
        assertEquals(0, f.rogue.combo.comboPoints());
        assertCombo(f.combos.get(f.combos.size() - 1), f.mob.guid, 0);
    }

    @Test
    void missedEviscerateShouldKeepComboPoints() {
        Fixture f = new Fixture(() -> 0.0);
        f.rogue.combo.addComboPoints(f.mob, 3);
        int before = f.mob.health();
        assertTrue(f.cast(0, EVISCERATE, f.mob.guid));
        assertEquals(before, f.mob.health());
        assertEquals(3, f.rogue.combo.comboPoints());
    }

    /** TP-SL34-656 */
    @Test
    void kidneyShotThatTheTargetAvoidedShouldKeepComboPoints() {
        SpellEngine engine = new SpellEngine();
        SpellInfo kidneyShot = new SpellInfo(8643, SpellEngine.EFFECT_APPLY_AURA, 12, 1, 25, 0, 0, 5f);
        engine.combo.note(8643, ComboPoints.FINISHING_MOVE_DURATION, 0f, 0, 6_000);
        Player rogue = new Player();
        rogue.setHealth(100);
        Creature mob = new Creature();
        mob.guid = 0xF130000000000077L;
        ComboPoints.add(rogue, mob, 3);
        engine.combo.consume(rogue, kidneyShot, true);
        assertEquals(3, rogue.combo.comboPoints());
        engine.combo.consume(rogue, kidneyShot, false);
        assertEquals(0, rogue.combo.comboPoints());
    }

    @Test
    void sliceAndDiceAtFivePointsShouldLastTheFullDurationOnTheRogue() {
        Fixture f = new Fixture();
        f.rogue.combo.addComboPoints(f.mob, 5);
        assertTrue(f.cast(0, SLICE_AND_DICE, f.mob.guid));
        Unit.Aura haste = null;
        for (Unit.Aura aura : f.rogue.auras) {
            if (aura.spellId() == SLICE_AND_DICE) {
                haste = aura;
            }
        }
        assertTrue(haste != null, "haste lands on the caster");
        assertEquals(21_000, haste.durationMs());
        assertEquals(0, f.rogue.combo.comboPoints());
        assertTrue(f.mob.auras.stream().noneMatch(a -> a.spellId() == SLICE_AND_DICE));
    }

    @Test
    void killingTheComboTargetShouldClearPointsAndTellTheClient() {
        Fixture f = new Fixture();
        assertTrue(f.cast(0, SINISTER_STRIKE, f.mob.guid));
        f.mob.setHealth(0);
        assertEquals(0, f.rogue.combo.comboPoints());
        assertCombo(f.combos.get(f.combos.size() - 1), f.mob.guid, 0);
    }

    @Test
    void warriorFinisherShouldNeedThePointOfADodge() {
        Fixture f = new Fixture();
        f.rogue.clazz = Player.CLASS_WARRIOR;
        assertFalse(f.cast(0, EVISCERATE, f.mob.guid));
        f.rogue.reactives.targetDodged(f.mob, 0);
        assertEquals(1, f.rogue.combo.comboPoints());
        assertTrue(f.cast(0, EVISCERATE, f.mob.guid));
        assertEquals(0, f.rogue.combo.comboPoints());
    }

    private static void assertCombo(byte[] payload, long guid, int points) {
        WowBuffer pkt = new WowBuffer(payload);
        assertEquals(guid, pkt.getPackedGuid());
        assertEquals(points, pkt.getU8());
    }

    private static final class Fixture {
        final SpellEngine spells;
        final Player rogue = new Player();
        final GameMap map = new GameMap(0, 0);
        final Creature mob;
        final List<byte[]> combos = new ArrayList<>();
        final List<byte[]> fails = new ArrayList<>();

        Fixture() {
            this(null);
        }

        Fixture(java.util.function.DoubleSupplier miss) {
            spells = miss == null ? SpellEngine.alwaysHit() : new SpellEngine(miss);
            rogue.guid = 7L;
            rogue.setHealth(100);
            rogue.clazz = Player.CLASS_ROGUE;
            rogue.spells.add(SINISTER_STRIKE);
            rogue.spells.add(EVISCERATE);
            rogue.spells.add(SLICE_AND_DICE);
            rogue.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 10_000);
            rogue.setInt(UpdateFields.UNIT_FIELD_POWER1, 10_000);
            rogue.setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, 10_000);
            rogue.setInt(UpdateFields.UNIT_FIELD_POWER4, 10_000);
            rogue.session = new WorldSession(new PacketSink() {
                @Override
                public void send(int opcode, byte[] payload) {
                    if (opcode == Opcodes.SMSG_UPDATE_COMBO_POINTS) {
                        combos.add(payload);
                    }
                    if (opcode == Opcodes.SMSG_CAST_RESULT) {
                        fails.add(payload);
                    }
                }

                @Override
                public void close() {
                }
            }, 1);
            map.add(rogue);
            mob = mob(20L);
        }

        Creature mob(long guid) {
            Creature c = new Creature();
            c.guid = guid;
            c.setHealth(10_000);
            map.add(c);
            return c;
        }

        boolean cast(long nowMs, int spellId, long targetGuid) {
            return spells.cast(rogue, map, nowMs, spellId, 1, unitTarget(targetGuid), (op, payload) -> {
                if (op == Opcodes.SMSG_CAST_RESULT) {
                    fails.add(payload);
                }
            });
        }

        int lastFail() {
            assertFalse(fails.isEmpty());
            WowBuffer b = new WowBuffer(fails.get(fails.size() - 1));
            b.getU32();
            return b.getU8();
        }
    }

    private static WowBuffer unitTarget(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(guid);
        return b;
    }
}
