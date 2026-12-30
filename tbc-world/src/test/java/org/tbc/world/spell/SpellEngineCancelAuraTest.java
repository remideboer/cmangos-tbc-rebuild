package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.script.ClassScripts;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellEngineCancelAuraTest {
    @Test
    void cancelAuraWhenUnstableAfflictionShouldRemoveAura() {
        SpellEngine eng = new SpellEngine();
        Creature c = new Creature();
        c.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        Player p = new Player();
        eng.apply(p, c, eng.catalog.info(ClassScripts.SPELL_UNSTABLE_AFFLICTION));
        assertEquals(1, c.auras.size());
        AuraRemoval.cancel(c, ClassScripts.SPELL_UNSTABLE_AFFLICTION);
        assertTrue(c.auras.isEmpty());
    }

    @Test
    void cancelAuraWhenNullOrUnknownShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        AuraRemoval.cancel(null, ClassScripts.SPELL_UNSTABLE_AFFLICTION);
        Creature c = new Creature();
        c.auras.add(new org.tbc.world.entity.Unit.Aura(ClassScripts.SPELL_UNSTABLE_AFFLICTION, 30_000, 1));
        AuraRemoval.cancel(c, 0);
        AuraRemoval.cancel(c, -1);
        assertEquals(1, c.auras.size());
        AuraRemoval.cancel(c, SpellEngine.FIREBALL);
        assertEquals(1, c.auras.size());
    }

    @Test
    void cancelAuraWhenSealShouldClearJudgementState() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        p.auras.add(new Unit.Aura(20154, 30_000, 1));
        p.setInt(UpdateFields.UNIT_FIELD_AURASTATE, Judgement.AURA_STATE_JUDGEMENT_FLAG);
        AuraRemoval.cancel(p, 20154);
        assertTrue(p.auras.isEmpty());
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_AURASTATE) & Judgement.AURA_STATE_JUDGEMENT_FLAG);
    }
}
