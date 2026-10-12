package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-347 — SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE (225).
 * CMaNGOS HandleRaidProcFromChargeWithValueAuraProc: damage (!heal) → CastCustomSpell heal amount;
 * charge expires. Raid jump: TP-SL26-351 / AuraEngineRaidProcJumpTest.
 */
class AuraEngineRaidProcFromChargeWithValueTest {
    private static final int POM_AURA = 41635;

    private static SpellEngine engineWithPom() {
        SpellEngine eng = new SpellEngine();
        eng.putTemplate(POM_AURA, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE,
                0, 0, 50, 50, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return eng;
    }

    @Test
    void applyAuraWhenRaidProcFromChargeWithValueShouldBeCataloged() {
        SpellEngine eng = engineWithPom();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE));
        Player player = new Player();
        eng.apply(player, player, eng.info(POM_AURA));
        assertTrue(player.hasAura(POM_AURA));
    }

    @Test
    void procTakenDamageWhenPomShouldHealAmountAndRemoveAura() {
        SpellEngine eng = engineWithPom();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        player.setHealth(100);
        eng.apply(player, player, eng.info(POM_AURA));
        SpellRaidProc.takenDamage(eng, player, 30);
        assertEquals(150, player.health());
        assertFalse(player.hasAura(POM_AURA));
    }

    @Test
    void procTakenDamageWhenZeroDamageShouldNotProc() {
        SpellEngine eng = engineWithPom();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        player.setHealth(100);
        eng.apply(player, player, eng.info(POM_AURA));
        SpellRaidProc.takenDamage(eng, player, 0);
        assertEquals(100, player.health());
        assertTrue(player.hasAura(POM_AURA));
    }

    @Test
    void procTakenDamageWhenNoAuraShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        player.setHealth(100);
        SpellRaidProc.takenDamage(eng, player, 30);
        assertEquals(100, player.health());
    }

    @Test
    void procTakenDamageWhenNullShouldNoOp() {
        SpellRaidProc.takenDamage(new SpellEngine(), null, 30);
    }
}
