package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellGrowth;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellModifiers;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-488 to 494: stacks, how some auras end, and what a buff is worth after logging in again. */
class AuraFarewellsTest extends NpcScriptFixture {
    private static final int DISPEL = 73_200;
    private static final int SUNDER = 73_201;
    private static final int LIFEBLOOM = 73_202;
    private static final int UNSTABLE = 73_203;
    private static final int AGONY = 73_204;
    private static final int RENEW = 73_205;
    private static final int WARD = 73_206;
    private static final int TALENT = 73_207;
    private static final int BACKLASH = 31117;
    private static final int BLOOM = 33778;
    private static final int MAGIC = 1;
    private static final int DRUID = 7;
    private static final int WARLOCK = 5;
    private static final int FRIEND = 21;
    private static final int ENEMY = 6;
    private static final int COVERED = 0x10;

    private Creature foe;

    @BeforeEach
    void scene() {
        foe = npc(MONSTER, 40);
        world.spells.catalog.putTemplate(DISPEL, SpellEngine.EFFECT_DISPEL, 0, 1, 0, 1, 1, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, MAGIC, 0, 0);
        world.spells.catalog.putTemplate(BACKLASH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 32, 0, 1, 1, 100f, 0, 0, 0, 5_000,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SILENCE, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** TP-SL34-488 */
    @Test
    void aDispelTakesOneApplicationOfAStack() {
        int bare = armor(p);
        aura(SUNDER, AuraEngine.SPELL_AURA_MOD_RESISTANCE, -10, 1, 0, ENEMY);
        world.spells.rules.enchants.putStackLimit(SUNDER, 5);
        for (int i = 0; i < 3; i++) {
            wear(foe, p, SUNDER);
        }
        assertEquals(bare - 30, armor(p));
        int icon = UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + AuraSlots.slotOf(p, SUNDER) / 4;
        int before = p.getInt(icon);
        cast(DISPEL, p);
        assertEquals(bare - 20, armor(p));
        assertEquals(1, before - p.getInt(icon) >> 8 * (AuraSlots.slotOf(p, SUNDER) % 4), "one less on the icon");
        assertEquals(p.getInt(icon), client.valuesField(p.guid, icon));
        cast(DISPEL, p);
        cast(DISPEL, p);
        assertEquals(bare, armor(p));
        assertFalse(p.hasAura(SUNDER));
    }

    /** TP-SL34-489 */
    @Test
    void aTalentOfTheCasterKeepsItsAuraFromADispel() {
        aura(WARD, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 40, 1, 0, FRIEND);
        world.spells.rules.put(WARD, new SpellRules.Row(DRUID, COVERED, 0, 1f, 0f, 0, 0));
        world.spells.catalog.putTemplate(TALENT, SpellEngine.EFFECT_APPLY_AURA, SpellModifiers.SPELLMOD_FLAT, 1, 0, 101, 101,
                0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, SpellModifiers.SPELLMOD_RESIST_DISPEL_CHANCE, 0, 0);
        world.spells.rules.put(TALENT, new SpellRules.Row(DRUID, 0, 0, 1f, 0f, 0, 0));
        world.spells.rules.mods.put(TALENT, 0, COVERED);
        world.spells.rules.passives.put(TALENT, new Passives.Row("Subtlety", 1, -1, 0, 0));
        p.spells.add(TALENT);
        run(100);
        wear(p, p, WARD);
        client.clear();
        new CreatureCasts(world, map).cast(foe, p, DISPEL);
        assertTrue(p.hasAura(WARD));
        assertTrue(client.saw(Opcodes.SMSG_DISPEL_FAILED));
    }

    /** TP-SL34-490 */
    @Test
    void lifebloomStacksItsTicksAndBloomsOnceAtTheEnd() {
        lifebloom();
        p.setHealth(1_000);
        p.inCombat = true;
        wear(p, p, LIFEBLOOM);
        wear(p, p, LIFEBLOOM);
        client.clear();
        run(1_100);
        assertEquals(List.of(40), ticks(), "twenty for each application");
        run(6_200);
        assertFalse(p.hasAura(LIFEBLOOM));
        WowBuffer heal = new WowBuffer(packets(Opcodes.SMSG_SPELLHEALLOG).getLast());
        assertEquals(p.guid, heal.getPackedGuid());
        assertEquals(p.guid, heal.getPackedGuid());
        assertEquals(BLOOM, heal.getU32());
        assertEquals(600, heal.getU32(), "not for each application");
        assertEquals(1, packets(Opcodes.SMSG_SPELLHEALLOG).size());
        assertTrue(p.health() >= 1_600);
    }

    /** TP-SL34-491 */
    @Test
    void lifebloomDoesNotBloomWhenItIsClickedAway() {
        lifebloom();
        p.setHealth(1_000);
        wear(p, p, LIFEBLOOM);
        client.clear();
        AuraRemoval.cancel(p, LIFEBLOOM);
        AuraRemoval.unapply(world.spells, p, LIFEBLOOM);
        run(8_000);
        assertEquals(0, packets(Opcodes.SMSG_SPELLHEALLOG).size());
    }

    /** TP-SL34-492 */
    @Test
    void whoDispelsUnstableAfflictionIsStruckAndSilenced() {
        aura(UNSTABLE, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 30, 32, 3_000, ENEMY);
        world.spells.rules.put(UNSTABLE, new SpellRules.Row(WARLOCK, 0x10000000000L, 0, 1f, 0f, 0, 0));
        wear(foe, p, UNSTABLE);
        int before = p.health();
        cast(DISPEL, p);
        assertFalse(p.hasAura(UNSTABLE));
        assertEquals(before - 270, p.health());
        assertTrue(p.hasAura(BACKLASH));
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
    }

    /** TP-SL34-493 */
    @Test
    void curseOfAgonyGrowsWhileItLasts() {
        aura(AGONY, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 20, 32, 2_000, ENEMY);
        world.spells.catalog.putTemplate(AGONY, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 32, 0,
                20, 20, 100f, 0, 0, 0, 24_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2_000, 0, 0);
        world.spells.rules.put(AGONY, new SpellRules.Row(WARLOCK, 0x400L, 0, 1f, 0f, 0, 0));
        client.clear();
        cast(AGONY, foe);
        run(25_000);
        assertEquals(List.of(10, 10, 10, 10, 20, 20, 20, 20, 30, 30, 30, 30), ticks());
    }

    /** TP-SL34-494 */
    @Test
    void whatSomeoneElseGaveIsWorthTheSameAfterLoggingIn() {
        aura(WARD, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 100, 1, 0, FRIEND);
        world.spells.catalog.putTemplate(WARD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 1, 0,
                100, 100, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 127, 0, 0);
        aura(SUNDER, AuraEngine.SPELL_AURA_MOD_RESISTANCE, -10, 1, 0, ENEMY);
        world.spells.rules.enchants.putStackLimit(SUNDER, 5);
        aura(RENEW, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 20, 1, 3_000, FRIEND);
        int bare = armor(p);
        wear(foe, p, SUNDER);
        wear(foe, p, SUNDER);
        world.spells.rules.growth.put(WARD, new SpellGrowth.Row(1, 1, 0, false, 10f));
        world.spells.rules.growth.put(RENEW, new SpellGrowth.Row(1, 1, 0, false, 1f));
        foe.level = 21;
        wear(foe, p, WARD);
        p.shields.absorbSchoolDamage(1, 120);
        wear(foe, p, RENEW);

        long guid = p.guid;
        client.session().logout(world, true);
        client.login(world, guid);
        p = client.session().player();

        assertEquals(bare - 20, armor(p), "both applications");
        assertEquals(180, p.shields.schoolAbsorbs().getFirst().amount(), "what was left of the shield");
        end(SUNDER);
        assertEquals(bare, armor(p));
        end(WARD);
        assertEquals(List.of(), p.shields.schoolAbsorbs());
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        p.setHealth(1_000);
        client.clear();
        run(3_100);
        assertEquals(List.of(40), ticks());
    }

    private void lifebloom() {
        world.spells.catalog.putTemplate(LIFEBLOOM, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 8, 0,
                20, 20, 100f, 0, 0, 0, 7_000, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 600, 600,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        world.spells.rules.put(LIFEBLOOM, new SpellRules.Row(DRUID, 0x1000000000L, 0, 1f, 0f, 0, 0));
        world.spells.rules.enchants.putStackLimit(LIFEBLOOM, 3);
    }

    /** The amounts of the periodic log. */
    private List<Integer> ticks() {
        List<Integer> out = new ArrayList<>();
        for (byte[] payload : packets(Opcodes.SMSG_PERIODICAURALOG)) {
            WowBuffer b = new WowBuffer(payload);
            b.getPackedGuid();
            b.getPackedGuid();
            b.getU32();
            b.getU32();
            b.getU32();
            out.add(b.getU32());
        }
        return out;
    }

    private void end(int spell) {
        AuraRemoval.cancel(p, spell);
        AuraRemoval.unapply(world.spells, p, spell);
    }

    private static int armor(Unit unit) {
        return unit.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
    }

    private void wear(Unit caster, Unit target, int spell) {
        world.spells.apply(caster, target, world.spells.catalog.info(spell), world.nowMs());
        List<SpellInfo> extras = world.spells.catalog.extraEffectsOf(spell);
        if (extras != null) {
            extras.forEach(x -> world.spells.apply(caster, target, x, world.nowMs()));
        }
    }

    private void aura(int id, int aura, int amount, int school, int everyMs, int target) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, school, 0, amount, amount, 100f, 0, 0, 0,
                60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, everyMs, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {6, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
        world.spells.rules.immunity.putDispel(id, MAGIC);
    }

    private void cast(int spell, Unit at) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, at.guid);
    }
}
