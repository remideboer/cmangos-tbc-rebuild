package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;
import org.tbc.world.spell.effects.LearningEffects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellEngineLearnTest {
    @Test
    void applyWhenLearnSpellShouldAddTriggerSpellToBook() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(
                1, SpellEngine.EFFECT_LEARN_SPELL, 0, 0, 0, 0, 0, 0f, SpellEngine.FIREBALL);
        assertEquals(0, eng.apply(p, p, sp));
        assertTrue(p.spells.contains(SpellEngine.FIREBALL));
        assertTrue(EffectTable.known(SpellEngine.EFFECT_LEARN_SPELL));
    }

    @Test
    void learnSpellWhenCreatureOrNonPositiveShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        LearningEffects.learnSpell(eng, null, SpellEngine.FIREBALL);
        Creature c = new Creature();
        LearningEffects.learnSpell(eng, c, SpellEngine.FIREBALL);
        Player p = new Player();
        LearningEffects.learnSpell(eng, p, 0);
        LearningEffects.learnSpell(eng, p, -1);
        assertFalse(p.spells.contains(SpellEngine.FIREBALL));
        assertEquals(0, p.spells.size());
        assertEquals(0, eng.apply(p, c, new SpellEngine.SpellInfo(
                1, SpellEngine.EFFECT_LEARN_SPELL, 0, 0, 0, 0, 0, 0f, SpellEngine.FIREBALL)));
    }

    @Test
    void applyWhenLearnSpellAlreadyKnownShouldNotDuplicate() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        p.spells.add(SpellEngine.FIREBALL);
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(
                1, SpellEngine.EFFECT_LEARN_SPELL, 0, 0, 0, 0, 0, 0f, SpellEngine.FIREBALL);
        eng.apply(p, p, sp);
        LearningEffects.learnSpell(eng, p, SpellEngine.FIREBALL);
        assertEquals(1, p.spells.size());
    }
}
