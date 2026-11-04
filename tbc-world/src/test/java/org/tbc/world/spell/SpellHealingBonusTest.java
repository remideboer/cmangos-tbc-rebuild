package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** CMaNGOS SpellHealingBonusDone/Taken for direct heals. */
class SpellHealingBonusTest {
    private static final int HOLY_MASK = 1 << 1;
    private static final SpellEngine.SpellInfo FLAT_DONE = aura(
            900_510, AuraEngine.SPELL_AURA_MOD_HEALING_DONE, HOLY_MASK, 100);
    private static final SpellEngine.SpellInfo PCT_DONE = aura(
            900_511, AuraEngine.SPELL_AURA_MOD_HEALING_DONE_PERCENT, 0, 10);
    private static final SpellEngine.SpellInfo FLAT_TAKEN = aura(
            900_512, AuraEngine.SPELL_AURA_MOD_HEALING, HOLY_MASK, 20);
    private static final SpellEngine.SpellInfo PCT_TAKEN = aura(
            900_513, AuraEngine.SPELL_AURA_MOD_HEALING_PCT, 0, 20);

    @Test
    void applyDirectHealWhenCasterAndTargetHaveHealingModsShouldScaleHealing() {
        SpellEngine spells = SpellEngine.alwaysHit();
        Player caster = new Player();
        caster.level = 70;
        caster.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        caster.setHealth(100);
        caster.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 140);
        Player target = new Player();
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500);
        target.setHealth(50);
        SpellEngine.SpellInfo heal = new SpellEngine.SpellInfo(
                900_514, SpellEngine.EFFECT_HEAL, 0,
                HOLY_MASK, 0, 20, 20, 30f)
                .withBonusScaling(0.5f, 0.1f, 60, 60);
        spells.apply(caster, caster, FLAT_DONE);
        spells.apply(caster, caster, PCT_DONE);
        spells.apply(target, target, FLAT_TAKEN);
        spells.apply(target, target, PCT_TAKEN);

        spells.apply(caster, target, heal);

        assertEquals(172, target.health());
    }

    private static SpellEngine.SpellInfo aura(int id, int aura, int misc, int amount) {
        return new SpellEngine.SpellInfo(
                id, SpellEngine.EFFECT_APPLY_AURA, aura,
                misc, 0, amount, amount, 0f, misc);
    }
}
