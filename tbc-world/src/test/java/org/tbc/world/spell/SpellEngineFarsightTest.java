package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL26-008 — SPELL_EFFECT_ADD_FARSIGHT (72). */
class SpellEngineFarsightTest {
    @Test
    void applyAddFarsightWhenPlayerShouldSetFarsightAndCamera() {
        SpellEngine eng = new SpellEngine();
        assertTrue(EffectTable.known(SpellEngine.EFFECT_ADD_FARSIGHT));
        Player p = new Player();
        p.guid = 10L;
        Creature focus = new Creature();
        focus.guid = 888L;
        SpellInfo sp = new SpellInfo(6197, SpellEngine.EFFECT_ADD_FARSIGHT, 0, 0, 0, 0, 0, 0f);
        eng.apply(p, focus, sp);
        assertEquals(888L, p.charms.farSightGuid());
        assertEquals(888L, p.charms.cameraViewGuid());
        assertEquals(888L, p.getGuid(UpdateFields.PLAYER_FARSIGHT));
    }

    @Test
    void applyAddFarsightWhenNonPlayerCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature caster = new Creature();
        Creature focus = new Creature();
        focus.guid = 1L;
        SpellInfo sp = new SpellInfo(6197, SpellEngine.EFFECT_ADD_FARSIGHT, 0, 0, 0, 0, 0, 0f);
        eng.apply(caster, focus, sp);
        Player p = new Player();
        eng.apply(p, null, sp);
        assertEquals(0L, p.charms.farSightGuid());
    }
}
