package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-227 — SPELL_AURA_SCHOOL_ABSORB (69).
 * CMaNGOS HandleSchoolAbsorb (no immediate); Unit::CalculateAbsorbAndResist depletes amount
 * for matching schoolMask (misc); SMSG_SPELLNONMELEEDAMAGELOG absorb field; break removes aura.
 */
class AuraEngineSchoolAbsorbTest {
    /** Power Word: Shield–style +40 all schools (mask 127). */
    private static final SpellInfo PWS = new SpellInfo(
            17, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 1, 0, 40, 40, 0f, 127);

    /** Fire-only absorb (mask 4). */
    private static final SpellInfo FIRE_ABSORB = new SpellInfo(
            999169, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 4, 0, 20, 20, 0f, 4);

    @Test
    void applyAuraWhenSchoolAbsorbShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_SCHOOL_ABSORB));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PWS);
        assertTrue(player.hasAura(17));
        assertEquals(1, player.shields.schoolAbsorbs().size());
        assertEquals(17, player.shields.schoolAbsorbs().get(0).spellId());
        assertEquals(40, player.shields.schoolAbsorbs().get(0).amount());
        assertEquals(127, player.shields.schoolAbsorbs().get(0).schoolMask());
    }

    @Test
    void consumeWhenSchoolMatchesShouldAbsorbAndDeplete() {
        SpellEngine eng = new SpellEngine();
        Player shielded = new Player();
        shielded.setHealth(100);
        eng.apply(shielded, shielded, PWS);

        assertEquals(25, SchoolAbsorbs.consume(shielded, 4, 25));
        assertEquals(15, shielded.shields.schoolAbsorbs().get(0).amount());
        assertTrue(shielded.hasAura(17));
    }

    @Test
    void consumeWhenSchoolMismatchShouldNotAbsorb() {
        SpellEngine eng = new SpellEngine();
        Player shielded = new Player();
        shielded.setHealth(100);
        eng.apply(shielded, shielded, FIRE_ABSORB);

        assertEquals(0, SchoolAbsorbs.consume(shielded, 1, 30));
        assertEquals(20, shielded.shields.schoolAbsorbs().get(0).amount());
    }

    @Test
    void consumeWhenShieldBreaksShouldRemoveAura() {
        SpellEngine eng = new SpellEngine();
        Player shielded = new Player();
        shielded.setHealth(100);
        eng.apply(shielded, shielded, PWS);

        assertEquals(40, SchoolAbsorbs.consume(shielded, 4, 50));
        assertTrue(shielded.shields.schoolAbsorbs().isEmpty());
        assertFalse(shielded.hasAura(17));
    }

    @Test
    void castFireballWhenAbsorbedShouldKeepHpAndLogAbsorb() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player caster = new Player();
        caster.setHealth(100);
        caster.guid = 1L;
        caster.spells.add(SpellEngine.FIREBALL);
        caster.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        caster.setPower(200);
        caster.relocate(0, 0, 0, 0);
        Player target = new Player();
        target.guid = 2L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(100);
        target.relocate(0, 0, 0, 0);
        eng.apply(target, target, PWS);
        GameMap map = new GameMap(0, 0);
        map.add(caster);
        map.add(target);

        Map<Integer, byte[]> last = new HashMap<>();
        WowBuffer targets = new WowBuffer(16);
        targets.putU32(SpellCastTargets.UNIT);
        targets.putPackedGuid(target.guid);
        eng.cast(caster, map, 0, SpellEngine.FIREBALL, 1, targets, last::put);
        eng.update(1500, 0);

        // Fireball avg (8+12)/2 = 10 fully absorbed
        assertEquals(100, target.health());
        assertEquals(30, target.shields.schoolAbsorbs().get(0).amount());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(2L, log.getPackedGuid());
        assertEquals(1L, log.getPackedGuid());
        assertEquals(SpellEngine.FIREBALL, log.getU32());
        assertEquals(0, log.getU32());
        assertEquals(4, log.getU8());
        assertEquals(10, log.getU32());
    }

    @Test
    void unapplyWhenSchoolAbsorbShouldClearShield() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PWS);
        eng.auras().unapply(player, PWS);
        assertTrue(player.shields.schoolAbsorbs().isEmpty());
    }

    @Test
    void schoolMaskOrNormalWhenZeroShouldBeNormalMask() {
        assertEquals(1, SchoolAbsorbs.schoolMaskOrNormal(0));
        assertEquals(4, SchoolAbsorbs.schoolMaskOrNormal(4));
        assertEquals(0, SchoolAbsorbs.deal(null, 0, 10, null));
    }

    @Test
    void applyWhenDeadOrZeroAmountOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, PWS);
        assertTrue(dead.shields.schoolAbsorbs().isEmpty());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999170, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB,
                1, 0, 0, 0, 0f, 127));
        assertTrue(player.shields.schoolAbsorbs().isEmpty());
        eng.apply(player, player, new SpellInfo(
                999171, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB,
                1, 0, 10, 10, 0f, 0));
        assertTrue(player.shields.schoolAbsorbs().isEmpty());
        assertEquals(0, SchoolAbsorbs.consume(null, 4, 10));
        assertEquals(0, SchoolAbsorbs.consume(player, 4, 0));
        new AuraEngine().apply(null, PWS);
        new AuraEngine().unapply(null, PWS);
    }
}
