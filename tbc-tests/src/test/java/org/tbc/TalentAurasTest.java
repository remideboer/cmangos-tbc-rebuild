package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Versus;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-454 to 468 without 464 and 465: spells for the pet, talents that last as long as the pet or stealth, and Cheat Death. */
class TalentAurasTest extends NpcScriptFixture {
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int PET_AND_OWNER = SpellEngine.EFFECT_APPLY_AREA_AURA_PET;
    private static final int SELF = 1;
    private static final int PET = 5;
    private static final int FOE = 6;
    private static final int ALL_SCHOOLS = 127;
    private static final int SUMMON_IMP = 688;
    private static final int SUMMON_VOIDWALKER = 697;
    private static final int IMP = 416;
    private static final int VOIDWALKER = 1860;
    private static final int LEVEL = 20;
    private static final int NO_PET = 0x4F;
    private static final int MEND = 71_000;
    private static final int TALENT = 71_010;
    private static final int BETTER_TALENT = 71_011;
    private static final int GIVEN = 71_020;
    private static final int BETTER = 71_021;

    @BeforeEach
    void demons() {
        p.clazz = 9;
        p.level = LEVEL;
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        demon(IMP, SUMMON_IMP);
        demon(VOIDWALKER, SUMMON_VOIDWALKER);
    }

    /** TP-SL34-454: Mend Pet and Bestial Wrath. */
    @Test
    void aSpellForThePetReachesThePetWhateverIsSelected() {
        put(MEND, SpellEngine.EFFECT_HEAL, 0, 100, 0, PET);
        p.setHealth(1_000);
        cast(MEND, p);
        assertEquals(NO_PET, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertEquals(1_000, p.health());

        Creature imp = summon(SUMMON_IMP);
        imp.setHealth(200);
        cast(MEND, p);
        assertEquals(300, imp.health());
        assertEquals(1_000, p.health(), "not for the owner");
        cast(MEND, npc(MONSTER, 10));
        assertEquals(400, imp.health(), "also with an enemy selected");
    }

    /** TP-SL34-455: Intimidation. */
    @Test
    void theNextBlowOfAnIntimidatingPetStuns() {
        int stun = 24394;
        put(19577, AURA, 4, 0, 0, PET);
        world.spells.catalog.putTemplate(stun, SpellEngine.EFFECT_THREAT, 0, 1, 0, 580, 580, 100f, 0, 0, 0, 3_000,
                AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Creature pet = summon(SUMMON_VOIDWALKER);
        Creature foe = npc(MONSTER, 3);
        cast(19577, p);
        assertTrue(pet.hasAura(19577));
        WowBuffer b = new WowBuffer(20);
        b.putU64(pet.guid);
        b.putU32(PetHandler.COMMAND_ATTACK | PetHandler.ACT_COMMAND << 24);
        b.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
        for (int i = 0; i < 40 && !foe.hasAura(stun); i++) {
            run(100);
        }
        assertTrue(foe.hasAura(stun));
        assertTrue((foe.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_STUNNED) != 0);
        assertFalse(pet.hasAura(19577), "one blow");
    }

    /** TP-SL34-456: Master Demonologist and Spirit Bond. */
    @Test
    void aPetTalentIsForThePetAndItsOwnerAndGoesByTheKindOfPet() {
        put(GIVEN, PET_AND_OWNER, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, -10, ALL_SCHOOLS, SELF);
        put(BETTER, PET_AND_OWNER, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, -50, ALL_SCHOOLS, SELF);
        world.spells.rules.talentAuras.put("Master Demonologist", TALENT, VOIDWALKER, GIVEN);
        world.spells.rules.talentAuras.put("Master Demonologist", BETTER_TALENT, VOIDWALKER, BETTER);
        Creature demon = summon(SUMMON_VOIDWALKER);
        step();
        assertFalse(p.hasAura(GIVEN), "not without the talent");
        p.spells.add(TALENT);
        step();
        assertTrue(demon.hasAura(GIVEN) && p.hasAura(GIVEN));
        assertEquals(0.9f, p.damageTaken.damageTakenPctMultiplier(1), 0.001f);
        p.spells.add(BETTER_TALENT);
        step();
        assertEquals(0.5f, p.damageTaken.damageTakenPctMultiplier(1), 0.001f, "the best rank alone");
        assertEquals(0.5f, demon.damageTaken.damageTakenPctMultiplier(1), 0.001f);

        summon(SUMMON_IMP);
        step();
        assertFalse(p.hasAura(BETTER), "it is for another demon");
        assertEquals(1f, p.damageTaken.damageTakenPctMultiplier(1), 0.001f);
    }

    /** TP-SL34-457: Soul Link. */
    @Test
    void soulLinkLetsTheDemonTakeAPartOfTheDamage() {
        put(19028, SpellEngine.EFFECT_DUMMY, 0, 0, 0, PET);
        put(25228, SpellEngine.EFFECT_APPLY_AREA_AURA_OWNER, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT, 20, ALL_SCHOOLS, SELF);
        world.spells.rules.talentAuras.put("Soul Link", 19028, 0, 25228);
        Creature demon = summon(SUMMON_VOIDWALKER);
        p.spells.add(19028);
        step();
        assertFalse(p.hasAura(25228), "only once it is cast");
        cast(19028, p);
        step();
        Creature foe = npc(MONSTER, 10);
        int mine = p.health();
        int its = demon.health();
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(mine - 16, p.health());
        assertEquals(its - 4, demon.health());

        Creature next = summon(SUMMON_IMP);
        step();
        assertFalse(p.hasAura(25228), "another demon has no link");
        mine = p.health();
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(mine - 20, p.health());
        assertEquals(next.maxHealth(), next.health());
    }

    /** TP-SL34-458: Demonic Knowledge. */
    @Test
    void demonicKnowledgeFollowsTheStatsOfTheDemon() {
        put(35696, PET_AND_OWNER, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 12, ALL_SCHOOLS, SELF);
        world.spells.rules.talentAuras.put("Demonic Knowledge", 35693, 0, 35696);
        p.spells.add(35693);
        Creature demon = summon(SUMMON_VOIDWALKER);
        step();
        assertEquals(knowledge(demon), p.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS));
        int before = knowledge(demon);
        demon.setInt(UpdateFields.UNIT_FIELD_STAT3, demon.getInt(UpdateFields.UNIT_FIELD_STAT3) + 100);
        step();
        assertEquals(before + 12, p.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS));
    }

    /** TP-SL34-459: The Beast Within. */
    @Test
    void theHunterRagesAsLongAsTheBeast() {
        put(19574, AURA, AuraEngine.SPELL_AURA_MOD_SCALE, 50, 0, PET);
        put(34471, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 10, ALL_SCHOOLS, SELF);
        Creature beast = summon(SUMMON_VOIDWALKER);
        cast(19574, p);
        step();
        assertTrue(beast.hasAura(19574));
        assertFalse(p.hasAura(34471), "not without the talent");
        p.spells.add(34692);
        step();
        assertTrue(p.hasAura(34471));
        AuraRemoval.cancel(beast, 19574);
        step();
        assertFalse(p.hasAura(34471));
    }

    /** TP-SL34-460: Master of Subtlety. */
    @Test
    void masterOfSubtletyLastsSixSecondsAfterStealth() {
        int stealth = 1784;
        put(stealth, AURA, AuraEngine.SPELL_AURA_MOD_STEALTH, 100, 0, SELF);
        put(31223, AURA, 4, 10, 0, SELF);
        world.spells.catalog.putTemplate(31665, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 1, 0, 1, 1, 0f, 0, 0, 0, -1,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ALL_SCHOOLS, 0, 0);
        world.spells.rules.noteDuration(31665, 21);
        p.spells.add(31223);
        cast(stealth, p);
        step();
        assertTrue(p.hasAura(31665));
        assertEquals(1.1f, p.getFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT), 0.001f);
        run(8_000);
        step();
        assertTrue(p.hasAura(31665), "as long as the stealth lasts");
        AuraRemoval.cancel(p, stealth);
        AuraRemoval.unapply(world.spells, p, stealth);
        step();
        run(5_500);
        assertTrue(p.hasAura(31665));
        run(1_000);
        assertFalse(p.hasAura(31665));
        assertEquals(1f, p.getFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT), 0.001f);
    }

    /** TP-SL34-461: Cheat Death. */
    @Test
    void cheatDeathLeavesATenthOfTheHealthOnceAMinute() {
        put(31230, AURA, 4, 100, 0, SELF);
        put(45182, AURA, 4, -90, ALL_SCHOOLS, SELF);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        p.setHealth(500);
        p.spells.add(31230);
        step();
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 400);
        Creature foe = npc(MONSTER, 10);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(100, p.health(), "a blow that is not deadly");
        p.setHealth(300);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(100, p.health());
        assertTrue(p.hasAura(45182));
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertFalse(p.alive(), "not twice in a minute");
    }

    /** TP-SL34-462: Nature's Guardian and Leader of the Pack. */
    @Test
    void someTalentsHealThePlayerForAPartOfTheHealth() {
        put(31616, SpellEngine.EFFECT_HEAL, 0, 1, 0, SELF);
        put(34299, SpellEngine.EFFECT_HEAL, 0, 0, 0, SELF);
        int procs = SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL;
        world.spells.rules.procRules.put(new ProcRules.Rule(30886, "Nature's Guardian:11", 5, true, ProcRules.TAKE_SWING,
                100, 0, 0, -1, 0, List.of(new ProcRules.Effect(procs, 18350, 10, 0L)), ProcRules.Event.NONE));
        p.spells.add(30886);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        Creature foe = npc(MONSTER, 3);
        foe.threatManager.add(p, 1_000f);
        p.setHealth(300);
        fire(foe, p, 0, ProcRules.TAKE_SWING);
        assertEquals(300, p.health(), "not below 30 percent");
        p.setHealth(299);
        fire(foe, p, 0, ProcRules.TAKE_SWING);
        assertEquals(399, p.health());
        assertEquals(900f, foe.threatManager.threatOf(p), 1f);

        world.spells.rules.procRules.put(new ProcRules.Rule(24932, "Leader of the Pack:7", 0, false, ProcRules.DEAL_SWING,
                100, 0, 0, -1, 0, List.of(new ProcRules.Effect(procs, 18350, 0, 0L)), ProcRules.Event.NONE));
        put(24932, AURA, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT, 5, 0, SELF);
        cast(24932, p);
        fire(p, foe, ProcRules.DEAL_SWING, 0);
        assertEquals(399, p.health(), "the improved one is a talent of its own");
    }

    /** TP-SL34-463: Improved Mend Pet. */
    @Test
    void improvedMendPetTakesPoisonOffThePet() {
        int poison = 71_030;
        put(24406, 38, 0, 1, 7, PET);
        put(poison, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, 10, ALL_SCHOOLS, FOE);
        world.spells.rules.procRules.put(new ProcRules.Rule(19573, "Improved Mend Pet:9", 2, true,
                ProcRules.DEAL_PERIODIC, 100, 0, 0, -1, 0, List.of(new ProcRules.Effect(112, 0, 101, 0L)),
                ProcRules.Event.NONE));
        p.spells.add(19573);
        Creature pet = summon(SUMMON_VOIDWALKER);
        fire(p, pet, ProcRules.DEAL_PERIODIC, 0);
        assertEquals(1, packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            b.getPackedGuid();
            return b.getU32() == 24406;
        }).count());
    }

    /** TP-SL34-466: the 50% of Bestial Wrath, and Enrage of an enemy. */
    @Test
    void moreDamageInPercentCountsForAPetAndAnEnemyInBlowsAndSpells() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        Creature foe = npc(MONSTER, 3);
        for (Creature c : List.of(pet, foe)) {
            assertEquals(100, Versus.blow(c, p, false, 2f, 100));
            put(GIVEN, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 50, ALL_SCHOOLS, SELF);
            world.spells.apply(c, c, world.spells.catalog.info(GIVEN), world.nowMs());
            assertEquals(150, Versus.blow(c, p, false, 2f, 100));
            int before = p.health();
            new CreatureCasts(world, map).cast(c == pet ? npc(MONSTER, 4) : c, p, BOLT);
            assertEquals(before - (c == pet ? 20 : 30), p.health());
            AuraRemoval.cancel(c, GIVEN);
            AuraRemoval.unapply(world.spells, c, GIVEN);
            assertEquals(100, Versus.blow(c, p, false, 2f, 100));
        }
    }

    /** TP-SL34-468: Enrage of beasts and Hex of Weakness. */
    @Test
    void anAuraWithAFlatAmountChangesTheBlowsOfAnEnemy() {
        Creature foe = npc(MONSTER, 3);
        put(GIVEN, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 25, 1, SELF);
        world.spells.apply(foe, foe, world.spells.catalog.info(GIVEN), world.nowMs());
        assertEquals(125, Versus.blow(foe, p, false, 2f, 100));
        put(BETTER, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, -35, 1, FOE);
        cast(BETTER, foe);
        assertEquals(90, Versus.blow(foe, p, false, 2f, 100));
        AuraRemoval.cancel(foe, GIVEN);
        AuraRemoval.unapply(world.spells, foe, GIVEN);
        assertEquals(65, Versus.blow(foe, p, false, 2f, 100));
        assertEquals(0, Versus.blow(foe, p, false, 2f, 20), "never less than nothing");
    }

    /** TP-SL34-467: Shadowform and Avenging Wrath. */
    @Test
    void aPlayerDoesMoreWithSpellsOfTheSchoolThatTheAuraNames() {
        int shadow = 71_040;
        int fire = 71_041;
        for (int id : List.of(shadow, fire)) {
            world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, id == shadow ? 32 : 4, 0, 100, 100, 100f,
                    0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        put(GIVEN, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 15, 32, SELF);
        Creature foe = npc(MONSTER, 10);
        assertEquals(100, harm(shadow, foe));
        cast(GIVEN, p);
        assertEquals(115, harm(shadow, foe));
        assertEquals(100, harm(fire, foe));
        AuraRemoval.cancel(p, GIVEN);
        AuraRemoval.unapply(world.spells, p, GIVEN);
        assertEquals(100, harm(shadow, foe));
    }

    private int harm(int spell, Creature foe) {
        int before = foe.health();
        cast(spell, foe);
        return before - foe.health();
    }

    private static int knowledge(Creature demon) {
        return (demon.getInt(UpdateFields.UNIT_FIELD_STAT2) + demon.getInt(UpdateFields.UNIT_FIELD_STAT3)) * 12 / 100;
    }

    private void fire(Unit from, Unit to, int deals, int takes) {
        world.spells.rules.procs.fire(world.spells, map, new Procs.Blow(from, to, null, deals, takes, ProcRules.HIT, 10, 0,
                Unit.BASE_ATTACK, false), world.nowMs());
    }

    private void demon(int entry, int summon) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Demon", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(summon, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0);
        world.spells.rules.pets.put(entry, LEVEL, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        p.spells.add(summon);
    }

    private Creature summon(int spell) {
        client.castSpell(world, spell, 1, p.guid);
        return map.creatures.get(p.pet.guid);
    }

    /** What SessionTicks does once per world step. */
    private void step() {
        run(100);
        world.spells.rules.talentAuras.tick(world.spells, map, p, world.nowMs());
    }

    private void put(int id, int effect, int aura, int amount, int misc, int target) {
        world.spells.catalog.putTemplate(id, effect, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
        world.spells.rules.put(id, new SpellRules.Row(0, 0L, 0, 1f, 0f, 0, 0));
    }

    private void cast(int spell, Unit at) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, at.guid);
    }
}
