package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.PersistedAuraRestore;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellGrowth;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-469 to 473: a spell is worth more at a higher level of its caster, as the tooltip in the client says. */
class SpellGrowthTest extends NpcScriptFixture {
    private static final int STRIKE = 72_000;
    private static final int HEAL = 72_001;
    private static final int SHOUT = 72_002;
    private static final int BURN = 72_003;
    private static final int WARRIOR = 1;

    private Creature foe;

    @BeforeEach
    void scene() {
        foe = npc(MONSTER, 10);
        p.level = 14;
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
    }

    /** TP-SL34-469 */
    @Test
    void damageGrowsUpToTheHighestLevelOfTheRank() {
        put(STRIKE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 4);
        world.spells.rules.growth.put(STRIKE, new SpellGrowth.Row(10, 10, 16, false, 2.5f));
        assertEquals(110, harm());
        p.level = 40;
        assertEquals(115, harm());
        p.level = 5;
        assertEquals(100, harm(), "never less than at its own level");
    }

    /** TP-SL34-470 */
    @Test
    void healingAndBuffsGrowAndComeOffWhole() {
        put(HEAL, SpellEngine.EFFECT_HEAL, 0, 50, 2);
        world.spells.rules.growth.put(HEAL, new SpellGrowth.Row(10, 10, 0, false, 3f));
        p.setHealth(1_000);
        cast(HEAL, p);
        assertEquals(1_062, p.health());

        put(SHOUT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 20, 1);
        world.spells.rules.growth.put(SHOUT, new SpellGrowth.Row(10, 10, 0, false, 1f));
        int before = p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        cast(SHOUT, p);
        assertEquals(before + 24, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        p.level = 20;
        AuraRemoval.cancel(p, SHOUT);
        AuraRemoval.unapply(world.spells, p, SHOUT);
        assertEquals(before, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    /** TP-SL34-471 */
    @Test
    void everyTickGrows() {
        world.spells.catalog.putTemplate(BURN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 4, 0, 10, 10,
                100f, 0, 0, 0, 9_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
        world.spells.rules.growth.put(BURN, new SpellGrowth.Row(10, 10, 0, false, 1.5f));
        cast(BURN, foe);
        int before = foe.health();
        run(3_100);
        assertEquals(before - 16, foe.health());
    }

    /** TP-SL34-472 */
    @Test
    void aSpellForCreaturesFollowsTheDamageOfTheCreature() {
        world.spells.rules.growth.putDamage(WARRIOR, 10, 4f, 4f);
        world.spells.rules.growth.putDamage(WARRIOR, 20, 10f, 10f);
        world.spells.rules.growth.putDamage(WARRIOR, 60, 35f, 55f);
        world.spells.rules.growth.put(BOLT, new SpellGrowth.Row(20, 20, 0, true, 0f));
        foe.unitClass = WARRIOR;
        assertEquals(20, bolt(20));
        assertEquals(8, bolt(10));
        assertEquals(70, bolt(60));
        assertEquals(20, bolt(61), "a level without a row");
    }

    /** TP-SL34-473 */
    @Test
    void anOwnBuffIsWorthTheSameAfterLoggingIn() {
        put(SHOUT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 20, 1);
        world.spells.rules.growth.put(SHOUT, new SpellGrowth.Row(10, 10, 0, false, 1f));
        int before = p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        p.auras.add(new Unit.Aura(SHOUT, 60_000, 1, 0, world.nowMs() + 60_000, 0, 0, p.guid));
        PersistedAuraRestore.restore(world.spells, p, world.nowMs());
        assertEquals(before + 24, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    private int bolt(int level) {
        foe.level = level;
        p.level = level;
        int before = p.health();
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        return before - p.health();
    }

    private int harm() {
        int before = foe.health();
        cast(STRIKE, foe);
        return before - foe.health();
    }

    private void put(int id, int effect, int aura, int amount, int school) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private void cast(int spell, Unit at) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, at.guid);
    }
}
