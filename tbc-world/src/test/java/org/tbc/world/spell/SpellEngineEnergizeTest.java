package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;
import org.tbc.world.spell.effects.EffectTable;
import org.tbc.world.spell.effects.UnitEffects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellEngineEnergizeTest {
    @Test
    void energizeWhenPositiveShouldIncreasePower() {
        SpellEngine eng = new SpellEngine();
        Player p = drinker();
        p.setPower(10);
        UnitEffects.energize(p, 25, Player.POWER_MANA);
        assertEquals(35, p.power());
        assertTrue(EffectTable.known(SpellEngine.EFFECT_ENERGIZE));
    }

    @Test
    void energizeWhenNullOrNonPositiveShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        UnitEffects.energize(null, 10, Player.POWER_MANA);
        Player p = drinker();
        p.setPower(7);
        UnitEffects.energize(p, 0, Player.POWER_MANA);
        UnitEffects.energize(p, -1, Player.POWER_MANA);
        for (int noPower : new int[] {-2, AuraEngine.MAX_POWERS}) {
            UnitEffects.energize(p, 10, noPower);
            UnitEffects.energizePct(p, 10, noPower);
        }
        p.setHealth(0);
        UnitEffects.energize(p, 10, Player.POWER_MANA);
        assertEquals(7, p.power());
    }

    @Test
    void applyEnergizeEffectShouldRestorePower() {
        SpellEngine eng = new SpellEngine();
        Player p = drinker();
        p.setPower(5);
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(9999, SpellEngine.EFFECT_ENERGIZE, 0, 0, 0, 20, 20, 0f);
        eng.apply(p, p, sp);
        assertEquals(25, p.power());
        assertEquals(0, eng.apply(p, null, sp));
        assertEquals(0, eng.apply(p, p, null));
    }

    private static Player drinker() {
        Player p = new Player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100);
        return p;
    }
}
