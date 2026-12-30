package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-213 — SPELL_AURA_DAMAGE_SHIELD (15).
 * CMaNGOS DealMeleeDamage: reflect amount + SMSG_SPELLDAMAGESHIELD (raw GUIDs).
 */
class AuraEngineDamageShieldTest {
    /** Thorns-style +10 nature (schoolMask 8). */
    private static final SpellInfo THORNS = new SpellInfo(
            467, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_DAMAGE_SHIELD, 8, 0, 10, 10, 0f);

    @Test
    void applyAuraWhenDamageShieldShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_DAMAGE_SHIELD));
        Player player = new Player();
        eng.apply(player, player, THORNS);
        assertTrue(player.hasAura(467));
        assertEquals(1, player.answers.damageShields().size());
        assertEquals(467, player.answers.damageShields().get(0).spellId());
        assertEquals(10, player.answers.damageShields().get(0).amount());
        assertEquals(8, player.answers.damageShields().get(0).schoolMask());
    }

    @Test
    void procWhenMeleeHitsShieldedShouldDamageAttackerAndSendLog() {
        SpellEngine eng = new SpellEngine();
        Player shielded = new Player();
        shielded.guid = 2L;
        shielded.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        shielded.setHealth(100);
        eng.apply(shielded, shielded, THORNS);

        Creature attacker = new Creature();
        attacker.guid = 10L;
        attacker.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        attacker.setHealth(100);
        Map<Integer, byte[]> last = new HashMap<>();

        DamageShields.proc(shielded, attacker, last::put);

        assertEquals(90, attacker.health());
        WowBuffer log = new WowBuffer(last.get(Opcodes.SMSG_SPELLDAMAGESHIELD));
        assertEquals(2L, log.getU64());
        assertEquals(10L, log.getU64());
        assertEquals(467, log.getU32());
        assertEquals(10, log.getU32());
        assertEquals(8, log.getU32());
    }

    @Test
    void unapplyWhenDamageShieldShouldStopReflect() {
        SpellEngine eng = new SpellEngine();
        Player shielded = new Player();
        shielded.guid = 2L;
        eng.apply(shielded, shielded, THORNS);
        eng.auras().unapply(shielded, THORNS);
        assertTrue(shielded.answers.damageShields().isEmpty());

        Creature attacker = new Creature();
        attacker.guid = 10L;
        attacker.setHealth(100);
        Map<Integer, byte[]> last = new HashMap<>();
        DamageShields.proc(shielded, attacker, last::put);
        assertEquals(100, attacker.health());
        assertFalse(last.containsKey(Opcodes.SMSG_SPELLDAMAGESHIELD));
    }

    @Test
    void procWhenDeadAttackerOrZeroAmountOrNullShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player shielded = new Player();
        shielded.guid = 2L;
        eng.apply(shielded, shielded, THORNS);

        Creature dead = new Creature();
        dead.guid = 10L;
        dead.setHealth(0);
        Map<Integer, byte[]> last = new HashMap<>();
        DamageShields.proc(shielded, dead, last::put);
        assertFalse(last.containsKey(Opcodes.SMSG_SPELLDAMAGESHIELD));

        DamageShields.proc(null, dead, last::put);
        DamageShields.proc(shielded, null, last::put);

        Player zero = new Player();
        zero.guid = 3L;
        eng.apply(zero, zero, new SpellInfo(
                468, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DAMAGE_SHIELD,
                8, 0, 0, 0, 0f));
        assertTrue(zero.answers.damageShields().isEmpty());
    }
}
