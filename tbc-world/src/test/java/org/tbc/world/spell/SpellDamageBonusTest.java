package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** CMaNGOS SpellDamageBonusDone + SpellBonusWithCoeffs for direct magic damage. */
class SpellDamageBonusTest {
    private static final int FIRE_MASK = 1 << 2;
    private static final SpellEngine.SpellInfo FIRE_POWER = new SpellEngine.SpellInfo(
            900_500, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE,
            FIRE_MASK, 0, 100, 100, 0f, FIRE_MASK, -1);

    @Test
    void applyDirectDamageWhenCasterHasSpellPowerShouldUseCatalogCoefficients() {
        SpellEngine spells = SpellEngine.alwaysHit();
        Player caster = new Player();
        caster.level = 70;
        caster.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 140);
        Creature target = target();
        SpellEngine.SpellInfo fire = new SpellEngine.SpellInfo(
                900_501, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0,
                FIRE_MASK, 0, 20, 20, 30f)
                .withBonusScaling(0.5f, 0.1f, 60, 60);

        spells.apply(caster, caster, FIRE_POWER);

        assertEquals(84, spells.apply(caster, target, fire));

        spells.auras().unapply(caster, FIRE_POWER);
        target.setHealth(200);
        assertEquals(34, spells.apply(caster, target, fire));
    }

    @Test
    void applyDirectDamageWhenSpellIsDownrankedShouldApplyLevelPenalty() {
        SpellEngine spells = SpellEngine.alwaysHit();
        Player caster = new Player();
        caster.level = 70;
        Creature target = target();
        SpellEngine.SpellInfo rankOne = new SpellEngine.SpellInfo(
                900_502, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0,
                FIRE_MASK, 0, 20, 20, 30f)
                .withBonusScaling(0.5f, 0f, 6, 1);
        spells.apply(caster, caster, FIRE_POWER);

        assertEquals(22, spells.apply(caster, target, rankOne));
    }

    private static Creature target() {
        Creature target = new Creature();
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(200);
        return target;
    }
}
