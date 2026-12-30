package org.tbc.world.spell;

import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** JaCoCo: SpellEngine visibilityUpdater / affectsVisibility / stealth+invis stack. */
class SpellEngineVisibilityTest {
    @Test
    void affectsVisibilityWhenNullOrOtherAuraShouldBeFalse() {
        assertFalse(AuraLanding.affectsVisibility(null));
        assertFalse(AuraLanding.affectsVisibility(new SpellEngine().catalog.info(SpellEngine.FIREBALL)));
    }

    @Test
    void unapplyAuraWhenUnknownSpellShouldNotNotifyVisibility() {
        AtomicInteger calls = new AtomicInteger();
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withVisibilityUpdater(u -> calls.incrementAndGet()));
        AuraRemoval.unapply(eng, new Player(), 999_999);
        assertEquals(0, calls.get());
    }

    @Test
    void applyAndUnapplyStealthShouldNotifyVisibilityUpdater() {
        AtomicInteger calls = new AtomicInteger();
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withVisibilityUpdater(u -> calls.incrementAndGet()));
        Player p = new Player();
        eng.apply(p, p, eng.catalog.info(SpellEngine.SPELL_STEALTH));
        assertEquals(1, calls.get());
        AuraRemoval.unapply(eng, p, SpellEngine.SPELL_STEALTH);
        assertEquals(2, calls.get());
        assertEquals(Concealment.Visibility.ON, p.concealment.visibility());
    }

    @Test
    void unapplyStealthWhenInvisRemainsShouldKeepInvisibilityGroup() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        eng.apply(p, p, eng.catalog.info(SpellEngine.SPELL_INVISIBILITY));
        eng.apply(p, p, eng.catalog.info(SpellEngine.SPELL_STEALTH));
        assertEquals(Concealment.Visibility.GROUP_STEALTH, p.concealment.visibility());
        AuraRemoval.unapply(eng, p, SpellEngine.SPELL_STEALTH);
        assertEquals(Concealment.Visibility.GROUP_INVISIBILITY, p.concealment.visibility());
    }

    @Test
    void unapplyInvisWhenStealthRemainsShouldKeepStealthGroup() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        eng.apply(p, p, eng.catalog.info(SpellEngine.SPELL_STEALTH));
        eng.apply(p, p, eng.catalog.info(SpellEngine.SPELL_INVISIBILITY));
        assertEquals(Concealment.Visibility.GROUP_STEALTH, p.concealment.visibility());
        AuraRemoval.unapply(eng, p, SpellEngine.SPELL_INVISIBILITY);
        assertEquals(Concealment.Visibility.GROUP_STEALTH, p.concealment.visibility());
    }

    @Test
    void unapplyWhenStackedStealthShouldClearOnlyOnLast() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        eng.apply(p, p, eng.catalog.info(SpellEngine.SPELL_STEALTH));
        eng.catalog.putTemplate(900_1784, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH,
                0, 0, 0, 0, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        eng.apply(p, p, eng.catalog.info(900_1784));
        assertEquals(2, p.concealment.stealthAuraCount());
        AuraRemoval.unapply(eng, p, SpellEngine.SPELL_STEALTH);
        assertEquals(Concealment.Visibility.GROUP_STEALTH, p.concealment.visibility());
        assertEquals(1, p.concealment.stealthAuraCount());
        AuraRemoval.unapply(eng, p, 900_1784);
        assertEquals(Concealment.Visibility.ON, p.concealment.visibility());
    }

    @Test
    void unapplyAuraWhenNullTargetShouldNoOp() {
        AuraRemoval.unapply(new SpellEngine(), null, SpellEngine.SPELL_STEALTH);
    }

    @Test
    void unapplyWhenVisibilityExtraShouldNotifyEvenIfPrimaryDoesNot() {
        AtomicInteger calls = new AtomicInteger();
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withVisibilityUpdater(u -> calls.incrementAndGet()));
        eng.catalog.putTemplate(900_200, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_MOD_RESISTANCE,
                16, 0, 10, 10, 0f, 0, 0, 0, 30_000,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0);
        Player p = new Player();
        eng.apply(p, p, eng.catalog.info(900_200));
        eng.catalog.extraEffectsOf(900_200).forEach(e -> eng.apply(p, p, e));
        calls.set(0);
        AuraRemoval.unapply(eng, p, 900_200);
        assertEquals(1, calls.get());
    }

    @Test
    void unapplyWhenPrimaryVisibilityAndNonVisibilityExtraShouldShortCircuitOr() {
        AtomicInteger calls = new AtomicInteger();
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withVisibilityUpdater(u -> calls.incrementAndGet()));
        eng.catalog.putTemplate(900_201, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH,
                0, 0, 0, 0, 0f, 0, 0, 0, 30_000,
                SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_MOD_RESISTANCE, 16, 0,
                5, 5, 0, 0, 0, 0, 0, 1, 0);
        Player p = new Player();
        eng.apply(p, p, eng.catalog.info(900_201));
        calls.set(0);
        AuraRemoval.unapply(eng, p, 900_201);
        assertEquals(1, calls.get());
    }

    @Test
    void applyAreaAuraWhenStealthShouldNotifyVisibility() {
        AtomicInteger calls = new AtomicInteger();
        SpellEngine eng = new SpellEngine(SpellWiring.defaults().withVisibilityUpdater(u -> calls.incrementAndGet()));
        eng.catalog.putTemplate(900_202, SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY, AuraEngine.SPELL_AURA_MOD_STEALTH,
                0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Player p = new Player();
        p.setHealth(100);
        eng.apply(p, p, eng.catalog.info(900_202));
        assertEquals(1, calls.get());
        assertEquals(Concealment.Visibility.GROUP_STEALTH, p.concealment.visibility());
    }
}
