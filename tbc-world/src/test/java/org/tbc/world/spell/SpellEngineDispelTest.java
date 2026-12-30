package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL26-022 — SPELL_EFFECT_DISPEL (38). Priest Dispel Magic 527. Unapply reverses sheet mods. */
class SpellEngineDispelTest {
    private static final SpellEngine.SpellInfo DISPEL = new SpellEngine.SpellInfo(
                527, SpellEngine.EFFECT_DISPEL, 0, 0, 0, 1, 1, 30f);

    @Test
    void applyDispelWhenTargetHasAurasShouldRemoveUpToDamageCount() {
        SpellEngine eng = new SpellEngine();
        assertTrue(EffectTable.known(SpellEngine.EFFECT_DISPEL));
        Player t = new Player();
        t.auras.add(new Unit.Aura(133, 30_000, 1));
        t.auras.add(new Unit.Aura(2050, 30_000, 1));
        SpellEngine.SpellInfo dispel = new SpellEngine.SpellInfo(
                527, SpellEngine.EFFECT_DISPEL, 0, 0, 0, 1, 1, 30f);
        eng.apply(new Player(), t, dispel);
        assertEquals(1, t.auras.size());
        eng.apply(new Player(), t, dispel);
        assertEquals(0, t.auras.size());
    }

    @Test
    void applyDispelWhenNoAurasOrZeroDamageShouldRemoveOneIfPresent() {
        SpellEngine eng = new SpellEngine();
        Player empty = new Player();
        SpellEngine.SpellInfo dispel = new SpellEngine.SpellInfo(
                527, SpellEngine.EFFECT_DISPEL, 0, 0, 0, 1, 1, 30f);
        eng.apply(new Player(), empty, dispel);
        assertEquals(0, empty.auras.size());
        Player t = new Player();
        t.auras.add(new Unit.Aura(133, 30_000, 1));
        SpellEngine.SpellInfo zero = new SpellEngine.SpellInfo(
                527, SpellEngine.EFFECT_DISPEL, 0, 0, 0, 0, 0, 30f);
        eng.apply(new Player(), t, zero);
        assertEquals(0, t.auras.size());
    }

    @Test
    void dispelWhenBattleShoutShouldReverseAttackPowerMods() {
        SpellEngine eng = new SpellEngine();
        Player t = new Player();
        eng.apply(t, t, eng.info(SpellEngine.BATTLE_SHOUT));
        assertEquals(305, t.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertTrue(t.hasAura(SpellEngine.BATTLE_SHOUT));
        eng.apply(t, t, DISPEL);
        assertFalse(t.hasAura(SpellEngine.BATTLE_SHOUT));
        assertEquals(0, t.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    @Test
    void dispelWhenSendProvidedShouldPushAttackPowerModsValues() {
        SpellEngine eng = new SpellEngine();
        Player t = new Player();
        t.guid = 1;
        eng.apply(t, t, eng.info(SpellEngine.BATTLE_SHOUT));
        ArrayList<byte[]> payloads = new ArrayList<>();
        eng.effectSend = (op, payload) -> {
            if (op == Opcodes.SMSG_UPDATE_OBJECT || op == Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
                payloads.add(payload);
            }
        };
        eng.apply(t, t, DISPEL);
        assertEquals(0, t.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertFalse(payloads.isEmpty());
    }

    @Test
    void dispelWhenNullTargetShouldReturnZero() {
        assertEquals(0, new SpellEngine().apply(new Player(), null, DISPEL));
    }
}
