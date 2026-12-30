package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.PetBodies;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.StockPets;
import org.tbc.world.world.Teleports;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-362 to 369: the demon of a warlock follows, fights and casts by itself. */
class StockPetTest extends NpcScriptFixture {
    private static final int SUMMON_IMP = 688;
    private static final int SUMMON_VOIDWALKER = 697;
    private static final int IMP = 416;
    private static final int VOIDWALKER = 1860;
    private static final int FIREBOLT = 3110;
    private static final int TORMENT = 3716;
    private static final int STUN = 99_300;
    private static final int LEVEL = 20;
    private static final int BOAR = 113;
    private static final int BITE = 17253;
    private static final int FOCUS = 2;
    private static final int GRIMOIRE = 99_310;
    private static final int FIREBOLT_2 = 99_320;
    private static final int SHIELD = 99_330;
    private static final int NO_AUTOCAST = 0x20000;
    private static final int NO_PET = 0x4F;
    private static final int LOWLEVEL = 0x2D;
    private static final int TOO_MANY_SKILLS = 0x8E;
    private static final int CALL_PET = 883;
    private static final int REVIVE_PET = 982;
    private static final int PET_IS_DEAD = 10;
    private static final int NO_POWER = 0x50;
    private static final int STUNNED = 0x67;
    private static final int NOT_READY = SpellEngine.SPELL_FAILED_NOT_READY;

    @BeforeEach
    void demons() {
        p.clazz = 9;
        p.level = LEVEL;
        demon(IMP, SUMMON_IMP, FIREBOLT);
        demon(VOIDWALKER, SUMMON_VOIDWALKER, TORMENT);
        world.spells.catalog.putTemplate(FIREBOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 10, 50, 50, 30f, 2_000, 1_000, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(TORMENT, SpellEngine.EFFECT_THREAT, 0, 32, 15, 45, 45, 5f, 0, 1_500, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.categories.put(TORMENT, 36, 5_000);
        spell(STUN, SpellEngine.EFFECT_APPLY_AURA, 12, 0);
    }

    private void demon(int entry, int summon, int knows) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Demon", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(summon, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0);
        world.spells.rules.pets.put(entry, LEVEL, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        world.spells.rules.pets.teach(entry, knows);
        p.spells.add(summon);
    }

    private Creature summon(int spell) {
        client.castSpell(world, spell, 1, p.guid);
        return map.creatures.get(p.pet.guid);
    }

    private void order(int action, int type, long target) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(p.pet.guid);
        b.putU32(action | type << 24);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private void attack(Creature foe) {
        order(PetHandler.COMMAND_ATTACK, PetHandler.ACT_COMMAND, foe.guid);
    }

    private int refusal() {
        byte[] b = client.payload(Opcodes.SMSG_PET_CAST_FAILED);
        return b == null ? 0 : b[4] & 0xFF;
    }

    /** TP-SL34-362 */
    @Test
    void demonShouldHaveTheLevelOfTheWarlockItsOwnSpellAndABar() {
        Creature imp = summon(SUMMON_IMP);
        assertEquals(LEVEL, imp.level);
        assertEquals(700, imp.maxHealth());
        assertEquals(300, imp.power());
        assertEquals(p.pet.guid, WowClientDouble.u64le(client.payload(Opcodes.SMSG_PET_SPELLS), 0));
        assertEquals(FIREBOLT | PetHandler.ACT_ENABLED << 24, WowClientDouble.u32le(client.payload(Opcodes.SMSG_PET_SPELLS), 16 + 3 * 4));
        assertEquals((int) imp.guid, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON));
    }

    /** TP-SL34-394 */
    @Test
    void demonGrowsWithTheStaminaAndTheSpellDamageOfItsWarlock() {
        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 200);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 1_000);
        p.damageDone.applyFlatSpellDamageDoneMod(1 << 5, 700, true);
        Creature demon = summon(SUMMON_VOIDWALKER);
        float blow = demon.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        client.clear();
        run(100);
        assertEquals(700 + 400 + 20, demon.maxHealth(), "60 stamina: the first 20 give one health each");
        assertEquals(demon.maxHealth(), demon.health());
        assertEquals(demon.maxHealth(), client.valuesField(demon.guid, UpdateFields.UNIT_FIELD_MAXHEALTH));
        assertEquals(500 + 350, demon.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(blow + 399 / 14f, demon.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.1f);
        assertEquals(105, demon.spellBaseDamageBonusDone(1 << 5));

        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 100);
        p.damageDone.applyFlatSpellDamageDoneMod(1 << 5, 700, false);
        run(100);
        assertEquals(700 + 100 + 20, demon.maxHealth(), "without the gear");
        assertEquals(demon.maxHealth(), demon.health());
        assertEquals(blow, demon.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.1f);
        assertEquals(0, demon.spellBaseDamageBonusDone(1 << 5));
    }

    /** TP-SL34-394 */
    @Test
    void aStrongerOwnerDoesNotHealAHurtDemon() {
        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 100);
        Creature demon = summon(SUMMON_VOIDWALKER);
        run(100);
        demon.setHealth(300);
        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 200);
        run(100);
        assertEquals(1_120, demon.maxHealth());
        assertEquals(300, demon.health());
    }

    /** TP-SL34-395 */
    @Test
    void impShouldBurnHarderWithTheSpellDamageOfItsWarlock() {
        p.damageDone.applyFlatSpellDamageDoneMod(1 << 2, 1_000, true);
        Creature imp = summon(SUMMON_IMP);
        run(100);
        Creature foe = npc(MONSTER, 10);
        world.spells.apply(imp, foe, world.spells.catalog.info(FIREBOLT).withBonusScaling(1f, 0f, 0, 0), world.nowMs());
        assertEquals(foe.maxHealth() - 50 - 150, foe.health());
    }

    /** TP-SL34-395 */
    @Test
    void demonShouldGetManaBackFromTheGearOfItsWarlockWhileItCasts() {
        Creature demon = summon(SUMMON_VOIDWALKER);
        p.setFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN, 20f);
        demon.setPower(100);
        demon.manaPauseMs = 5_000;
        demon.manaRegenMs = 1_900;
        run(100);
        assertEquals(120, demon.power());
    }

    /** TP-SL34-396 */
    @Test
    void beastShouldGrowWithTheRangedAttackPowerOfItsHunter() {
        beast(LEVEL);
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        p.spells.add(CALL_PET);
        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 100);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + 2, 100);
        Creature boar = summon(CALL_PET);
        client.clear();
        run(100);
        assertEquals(484 + 100 + 20, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_MAXHEALTH));
        assertEquals(40, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_RESISTANCES + 2));

        int power = boar.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        int bite = boar.spellBaseDamageBonusDone(1 << 3);
        float blow = boar.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        p.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                p.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS) + 560);
        run(100);
        assertEquals(power + 140, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(blow + 10, boar.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.1f);
        assertEquals(bite + 70, boar.spellBaseDamageBonusDone(1 << 3));
        client.clear();
        run(100);
        assertFalse(client.opcodes.contains(Opcodes.SMSG_UPDATE_OBJECT), "nothing changed");
    }

    /** TP-SL34-396 */
    @Test
    void petShouldKeepTheHealthFromTheGearOfItsOwnerAfterLogin() {
        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 200);
        Creature pet = summon(SUMMON_VOIDWALKER);
        run(100);
        pet.setHealth(900);
        relog();
        p.setInt(UpdateFields.UNIT_FIELD_STAT2, 200);
        StockPets.attend(world, p);
        run(100);
        Creature again = map.creatures.get(p.pet.guid);
        assertEquals(1_120, again.maxHealth());
        assertEquals(900, again.health());
    }

    /** TP-SL34-397 */
    @Test
    void demonShouldLearnTheNextRankFromAGrimoireAndKeepIt() {
        grimoire(GRIMOIRE, FIREBOLT_2, 0);
        world.objectMgr.skillLineAbilities.put(FIREBOLT, 188, 0, 0, 0, 0, 0, FIREBOLT_2);
        client.castSpell(world, GRIMOIRE, 1, p.guid);
        assertEquals(NO_PET, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        summon(SUMMON_IMP);
        p.pet.actionBar[3] = FIREBOLT | PetHandler.ACT_DISABLED << 24;
        client.clear();
        client.castSpell(world, GRIMOIRE, 1, p.guid);
        assertEquals(List.of(FIREBOLT_2), p.pet.spells, "in the place of rank 1");
        assertEquals(FIREBOLT_2 | PetHandler.ACT_DISABLED << 24, bar(3), "not on automatic, as rank 1 was");
        assertFalse(p.spells.contains(FIREBOLT_2), "the warlock does not learn it");

        summon(SUMMON_VOIDWALKER);
        assertEquals(List.of(TORMENT), p.pet.spells);
        client.clear();
        summon(SUMMON_IMP);
        assertEquals(List.of(FIREBOLT_2), p.pet.spells);
        assertEquals(FIREBOLT_2 | PetHandler.ACT_DISABLED << 24, bar(3));
        summon(SUMMON_VOIDWALKER);
        relog();
        StockPets.attend(world, p);
        assertEquals(List.of(TORMENT), p.pet.spells);
        summon(SUMMON_IMP);
        assertEquals(List.of(FIREBOLT_2), p.pet.spells, "also when another demon was out at logout");
    }

    /** TP-SL34-397 */
    @Test
    void demonShouldRefuseAGrimoireAboveItsLevelAndAFifthSpell() {
        summon(SUMMON_IMP);
        grimoire(GRIMOIRE, FIREBOLT_2, 0);
        world.spells.catalog.putScaling(FIREBOLT_2, 0f, LEVEL + 1);
        client.clear();
        client.castSpell(world, GRIMOIRE, 1, p.guid);
        assertEquals(LOWLEVEL, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertEquals(List.of(FIREBOLT), p.pet.spells);

        for (int i = 1; i <= 3; i++) {
            grimoire(GRIMOIRE + i, FIREBOLT_2 + i, 0);
            client.castSpell(world, GRIMOIRE + i, 1, p.guid);
        }
        assertEquals(4, p.pet.spells.size());
        assertEquals(FIREBOLT_2 + 3 | PetHandler.ACT_ENABLED << 24, bar(6));
        grimoire(GRIMOIRE + 4, FIREBOLT_2 + 4, 0);
        client.clear();
        client.castSpell(world, GRIMOIRE + 4, 1, p.guid);
        assertEquals(TOO_MANY_SKILLS, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertEquals(4, p.pet.spells.size());
    }

    /** TP-SL34-398 */
    @Test
    void demonShouldBuffItselfAndItsWarlockByItself() {
        spell(SHIELD, SpellEngine.EFFECT_APPLY_AURA, 29, 5);
        Creature imp = summon(SUMMON_IMP);
        grimoire(GRIMOIRE, SHIELD, 0);
        client.castSpell(world, GRIMOIRE, 1, p.guid);
        run(5_000);
        assertTrue(imp.hasAura(SHIELD));
        assertTrue(p.hasAura(SHIELD));
        client.clear();
        run(5_000);
        assertEquals(0, casts(imp, SHIELD), "once is enough");
    }

    /** TP-SL34-400 */
    @Test
    void bloodPactShouldReachTheWarlockAndEndWithTheImp() {
        spell(SHIELD, SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY, 29, 5);
        world.spells.rules.area.putPartyAura(SHIELD, 20f);
        Creature imp = summon(SUMMON_IMP);
        grimoire(GRIMOIRE, SHIELD, 0);
        client.castSpell(world, GRIMOIRE, 1, p.guid);
        run(5_000);
        assertTrue(imp.hasAura(SHIELD));
        assertTrue(p.hasAura(SHIELD));
        summon(SUMMON_VOIDWALKER);
        run(200);
        assertFalse(p.hasAura(SHIELD), "no imp, no pact");
        assertTrue(p.auras.stream().noneMatch(aura -> aura.spellId() == SHIELD));
    }

    /** TP-SL34-398 */
    @Test
    void sacrificeShouldWaitForAClick() {
        spell(SHIELD, SpellEngine.EFFECT_APPLY_AURA, 29, 5);
        Creature demon = summon(SUMMON_VOIDWALKER);
        grimoire(GRIMOIRE, SHIELD, NO_AUTOCAST);
        client.clear();
        client.castSpell(world, GRIMOIRE, 1, p.guid);
        assertEquals(SHIELD | PetHandler.ACT_PASSIVE << 24, bar(4));
        run(3_000);
        assertFalse(demon.hasAura(SHIELD));
    }

    private void grimoire(int id, int teaches, int attributesEx) {
        spell(id, SpellEngine.EFFECT_LEARN_SPELL, 0, teaches);
        if (world.spells.catalog.info(teaches) == null) {
            spell(teaches, SpellEngine.EFFECT_THREAT, 0, 0);
        }
        world.spells.rules.petSpells.put(id, teaches, 0, attributesEx);
        p.spells.add(id);
    }

    private int bar(int button) {
        return WowClientDouble.u32le(client.payload(Opcodes.SMSG_PET_SPELLS), 16 + button * 4);
    }

    /** TP-SL34-363 */
    @Test
    void petShouldFollowItsOwnerAndStayWhenTold() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        client.heartbeat(world, p.x + 20, p.y, p.z, p.o);
        client.clear();
        run(5_000);
        assertTrue(pet.distance2d(p) < 3, "it came along: " + pet.distance2d(p));
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));

        order(PetHandler.COMMAND_STAY, PetHandler.ACT_COMMAND, 0);
        client.heartbeat(world, p.x + 20, p.y, p.z, p.o);
        run(5_000);
        assertTrue(pet.distance2d(p) > 15, "it stays");
    }

    /** TP-SL34-364 */
    @Test
    void petShouldWalkToItsEnemyBeforeItHitsAndPullIt() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        Creature foe = npc(MONSTER, 25);
        attack(foe);
        assertEquals(HEALTH, foe.health(), "not from where it stands");
        run(6_000);
        assertTrue(pet.distance2d(foe) < 6);
        assertTrue(foe.health() < HEALTH);
        assertTrue(foe.inCombat);
        assertEquals(pet.guid, foe.victim, "the enemy fights the pet, not the warlock");
        foe.setHealth(1);
        run(3_000);
        assertFalse(foe.alive());
        assertEquals(p.guid, foe.taggedBy);
        run(6_000);
        assertTrue(pet.distance2d(p) < 3, "and back to its owner");
    }

    /** TP-SL34-365 */
    @Test
    void impShouldShootFireboltsFromAfar() {
        Creature imp = summon(SUMMON_IMP);
        Creature foe = npc(MONSTER, 40);
        attack(foe);
        run(4_000);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START));
        run(6_000);
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertTrue(foe.health() < HEALTH);
        assertTrue(imp.power() < 300, "a spell costs mana");
        assertFalse(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE) && packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream()
                .anyMatch(b -> new WowBuffer(b).getU32() == -1));
    }

    /** TP-SL34-366 */
    @Test
    void petShouldHelpByItsStance() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        order(PetHandler.REACT_PASSIVE, PetHandler.ACT_REACTION, 0);
        Creature foe = npc(MONSTER, 3);
        hit(foe);
        run(4_000);
        assertEquals(0, p.pet.victim, "passive");
        order(PetHandler.REACT_DEFENSIVE, PetHandler.ACT_REACTION, 0);
        run(4_000);
        assertEquals(foe.guid, p.pet.victim);
        assertTrue(pet.inCombat);
        order(PetHandler.COMMAND_FOLLOW, PetHandler.ACT_COMMAND, 0);
        assertEquals(0, p.pet.victim);
    }

    /** TP-SL34-367 */
    @Test
    void spellOfThePetShouldNeedReachManaAndTime() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        order(TORMENT, PetHandler.ACT_DISABLED, 0);
        order(PetHandler.REACT_PASSIVE, PetHandler.ACT_REACTION, 0);
        p.pet.actionBar[3] = TORMENT | PetHandler.ACT_DISABLED << 24;
        p.pet.readyAt.clear();
        p.pet.globalUntilMs = 0;
        Creature foe = npc(MONSTER, 25);
        client.clear();
        order(TORMENT, PetHandler.ACT_DISABLED, foe.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO), "too far: it walks up first");
        run(6_000);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(5_000, WowClientDouble.u32le(client.payload(Opcodes.SMSG_SPELL_COOLDOWN), 13));
        client.clear();
        order(TORMENT, PetHandler.ACT_DISABLED, foe.guid);
        assertEquals(NOT_READY, refusal());

        run(6_000);
        client.clear();
        pet.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        order(TORMENT, PetHandler.ACT_DISABLED, foe.guid);
        assertEquals(NO_POWER, refusal());
        pet.setInt(UpdateFields.UNIT_FIELD_POWER1, 300);
        pet.setInt(UpdateFields.UNIT_FIELD_FLAGS, pet.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_STUNNED);
        client.clear();
        order(TORMENT, PetHandler.ACT_DISABLED, foe.guid);
        assertEquals(STUNNED, refusal());
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    /** TP-SL34-368 */
    @Test
    void demonThatDiesShouldBeGone() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        client.clear();
        pet.setHealth(0);
        StockPets.attend(world, p);
        assertNull(p.pet);
        assertFalse(map.creatures.containsKey(pet.guid));
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON));
    }

    /** TP-SL34-369 */
    @Test
    void petShouldComeAlongToAnotherMapAndLeaveWithItsOwner() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        client.heartbeat(world, p.x + 300, p.y, p.z, p.o);
        StockPets.attend(world, p);
        assertTrue(pet.distance2d(p) < 3, "too far to walk");
        Teleports.teleport(world, p, 1, 10311, 831, 1326, 0);
        client.worldportAck(world);
        client.clear();
        StockPets.attend(world, p);
        assertFalse(map.creatures.containsKey(pet.guid));
        assertTrue(world.map(1, p.instanceId).creatures.containsKey(pet.guid));
        assertTrue(client.sawCreateObject(pet.guid));
        assertEquals(p.x, pet.x);
        world.saveForExit(p);
        assertFalse(world.map(1, p.instanceId).creatures.containsKey(pet.guid));
    }

    /** TP-SL34-370 */
    @Test
    void nextDemonShouldTakeThePlaceOfTheFirst() {
        Creature imp = summon(SUMMON_IMP);
        client.clear();
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 1_000);
        run(1_500);
        Creature next = summon(SUMMON_VOIDWALKER);
        assertEquals(VOIDWALKER, next.entry);
        assertFalse(map.creatures.containsKey(imp.guid));
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
    }

    /** TP-SL34-371 */
    @Test
    void deadBeastShouldNotComeWhenCalledButStandUpWhenRevived() {
        Pet pet = beast(LEVEL);
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        world.spells.catalog.putTemplate(REVIVE_PET, SpellEngine.EFFECT_SUMMON_DEAD_PET, 0, 1, 0, 15, 15, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(CALL_PET);
        p.spells.add(REVIVE_PET);
        Creature boar = summon(CALL_PET);
        assertEquals(484, boar.maxHealth());

        boar.setHealth(0);
        StockPets.attend(world, p);
        assertEquals(pet, p.pet, "a beast is not lost");
        client.clear();
        client.castSpell(world, CALL_PET, 1, p.guid);
        assertEquals(PET_IS_DEAD, client.payload(Opcodes.SMSG_PET_TAME_FAILURE)[0]);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));

        client.castSpell(world, REVIVE_PET, 1, p.guid);
        Creature again = map.creatures.get(pet.guid);
        assertTrue(again.alive());
        assertEquals(484 * 15 / 100, again.health());
        assertEquals(LEVEL, again.level);
        assertTrue(client.sawCreateObject(pet.guid));
    }

    /** TP-SL34-372 */
    @Test
    void petShouldBeBackAfterLoginAsHurtAsItWas() {
        Creature pet = summon(SUMMON_VOIDWALKER);
        pet.setHealth(200);
        relog();
        StockPets.attend(world, p);
        Creature again = map.creatures.get(p.pet.guid);
        assertEquals(VOIDWALKER, again.entry);
        assertEquals(LEVEL, again.level);
        assertEquals(200, again.health());
        assertTrue(client.sawCreateObject(again.guid));
        assertEquals(TORMENT | PetHandler.ACT_ENABLED << 24,
                WowClientDouble.u32le(client.payload(Opcodes.SMSG_PET_SPELLS), 16 + 3 * 4));
        assertEquals(1, map.creatures.values().stream().filter(c -> c.playerControlledPet).count());
    }

    /** TP-SL34-373 */
    @Test
    void dismissedDemonShouldLeaveAndStayAwayAfterLogin() {
        Creature pet = summon(SUMMON_IMP);
        order(PetHandler.COMMAND_DISMISS, PetHandler.ACT_COMMAND, 0);
        assertFalse(map.creatures.containsKey(pet.guid));
        relog();
        StockPets.attend(world, p);
        assertNull(p.pet);
        assertFalse(map.creatures.values().stream().anyMatch(c -> c.playerControlledPet));
    }

    /** TP-SL34-376 */
    @Test
    void beastShouldGrowFromTheKillsOfItsHunterUpToHisLevel() {
        Pet pet = beast(LEVEL - 2);
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        p.spells.add(CALL_PET);
        Creature boar = summon(CALL_PET);
        int needed = world.objectMgr.levelStats.xpForLevel(LEVEL - 2) / 4;
        assertEquals(needed, boar.getInt(UpdateFields.UNIT_FIELD_PETNEXTLEVELEXP));
        pet.experience = needed - 4;
        client.clear();
        kill(LEVEL - 2);
        assertEquals(needed - 1, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_PETEXPERIENCE), "3 for a yellow one");
        kill(LEVEL - 2);
        assertEquals(LEVEL - 1, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_LEVEL));
        assertEquals(450, boar.maxHealth());
        assertEquals(2, pet.experience, "the rest counts for the next level");

        pet.experience = world.objectMgr.levelStats.xpForLevel(LEVEL - 1) / 4;
        kill(LEVEL);
        assertEquals(LEVEL, boar.level);
        kill(LEVEL);
        assertEquals(LEVEL, boar.level, "never above its hunter");
        assertEquals(0, pet.experience);
        relog();
        assertEquals(LEVEL, p.pet.level);
    }

    /** TP-SL34-378 */
    @Test
    void beastShouldUseTheSpellOfItsKindAndPayFocus() {
        world.spells.catalog.putTemplate(BITE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 35, 20, 20, 5f, 0, 1_500, 10_000, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, FOCUS);
        world.spells.rules.pets.teach(BOAR, BITE);
        beast(LEVEL);
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        p.spells.add(CALL_PET);
        Creature boar = summon(CALL_PET);
        assertEquals(BITE | PetHandler.ACT_ENABLED << 24,
                WowClientDouble.u32le(client.payload(Opcodes.SMSG_PET_SPELLS), 16 + 3 * 4));
        Creature foe = npc(MONSTER, 3);
        attack(foe);
        client.clear();
        run(1_000);
        assertEquals(1, casts(boar, BITE), "once for each cooldown");
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(65, boar.getInt(UpdateFields.UNIT_FIELD_POWER1 + FOCUS));
    }

    private void kill(int level) {
        Creature foe = npc(MONSTER, 3);
        foe.level = level;
        foe.setHealth(0);
        world.onCreatureKilled(p, foe);
    }

    private Pet beast(int level) {
        p.clazz = 3;
        Pet pet = new Pet();
        pet.entry = BOAR;
        pet.guid = PetBodies.nextPetGuid();
        pet.petType = Pet.HUNTER_PET;
        pet.level = level;
        p.pet = pet;
        world.objectMgr.creatures.put(BOAR, new CreatureTemplate(BOAR, "Boar", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.rules.pets.put(1, LEVEL, new PetStats.Level(484, 1, 861, 0, 45, 39, 72, 27, 33));
        world.spells.rules.pets.put(1, LEVEL - 1, new PetStats.Level(450, 1, 800, 0, 43, 38, 70, 27, 32));
        return pet;
    }

    private void relog() {
        long guid = p.guid;
        client.session().logout(world, true);
        client.clear();
        client.login(world, guid);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        client.clear();
    }
}
