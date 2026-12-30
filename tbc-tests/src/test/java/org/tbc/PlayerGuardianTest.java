package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.PlayerSummons;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.PlayerGuardians;
import org.tbc.world.world.StockPets;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-514 to 522: treants, elementals, a Shadowfiend, an Infernal and small pets of a player. */
class PlayerGuardianTest extends NpcScriptFixture {
    private static final int GUARDIAN = 61;
    private static final int WILD = 64;
    private static final int INFERNO = 66;
    private static final int PET = 67;
    private static final int SMALL = 41;
    private static final int FIRE_TOTEM = 63;
    private static final int TREANTS = 33831;
    private static final int WATER = 31687;
    private static final int WATERBOLT = 31707;
    private static final int FIEND = 34433;
    private static final int INFERNAL = 1122;
    private static final int CAT = 10673;
    private static final int TOTEM = 2894;
    private static final int TOTEM_CALLS = 32982;
    private static final int TOTEM_ENTRY = 15439;
    private static final int CAT_ENTRY = 7385;
    private static final int FIRE_NOVA = 12470;
    private static final int LASTS_MS = 30_000;
    private static final int LEVEL = 70;
    private static final int ALREADY_HAVE_SUMMON = 0x06;
    private static final int SMALLEST_BLOW = 40;

    @BeforeEach
    void summons() {
        p.level = LEVEL;
        var kinds = world.spells.rules.summons;
        kinds.put(GUARDIAN, 1, 2);
        kinds.put(WILD, 0, 0);
        kinds.put(INFERNO, 0, 0);
        kinds.put(PET, 2, 1);
        kinds.put(SMALL, 1, 5);
        summon(TREANTS, PlayerSummons.TREANT, GUARDIAN, 3, LASTS_MS);
        summon(WATER, PlayerSummons.WATER_ELEMENTAL, PET, 1, LASTS_MS);
        summon(FIEND, PlayerSummons.SHADOWFIEND, PET, 1, LASTS_MS);
        summon(INFERNAL, PlayerSummons.INFERNAL, INFERNO, 1, LASTS_MS);
        summon(CAT, CAT_ENTRY, SMALL, 1, 0);
        world.spells.catalog.putTemplate(WATERBOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 16, 0, 50, 50, 30f, 1_000, 1_000, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.pets.teach(PlayerSummons.WATER_ELEMENTAL, WATERBOLT);
    }

    private void summon(int spell, int entry, int property, int count, int lastsMs) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Helper " + entry, 1, 35, 100, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_SUMMON, 0, 8, 0, count, count, 30f, 0, 0, 0, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0, 0, 0, 0, 0);
        world.spells.rules.summons.bind(spell, entry, property);
        world.spells.rules.pets.putGuardian(entry, LEVEL, new PetStats.Level(4_000, 1_000, 500, SMALLEST_BLOW, 0, 0, 0, 0, 0));
        p.spells.add(spell);
    }

    @Override
    void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            super.run(100);
            StockPets.attend(world, p);
            PlayerGuardians.attend(world, p);
        }
    }

    private List<Creature> bodies(int entry) {
        return map.creatures.values().stream().filter(c -> c.entry == entry).toList();
    }

    private Creature only(int entry) {
        assertEquals(1, bodies(entry).size());
        return bodies(entry).get(0);
    }

    private void cast(int spell, long target) {
        client.clear();
        client.castSpell(world, spell, 1, target);
    }

    private long swings(Creature c) {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().map(WowBuffer::new).filter(b -> {
            b.getU32();
            return b.getPackedGuid() == c.guid;
        }).count();
    }

    private boolean vanished(Creature c) {
        return packets(Opcodes.SMSG_DESTROY_OBJECT).stream().anyMatch(b -> WowClientDouble.u64le(b, 0) == c.guid);
    }

    /** TP-SL34-514 */
    @Test
    void threeTreantsShouldFightWhoeverIsNearAndLeaveWhenTheirTimeIsUp() {
        Creature foe = npc(MONSTER, 12);
        cast(TREANTS, p.guid);
        List<Creature> treants = bodies(PlayerSummons.TREANT);
        assertEquals(3, treants.size());
        for (Creature treant : treants) {
            assertEquals(LEVEL, treant.level);
            assertEquals(4_000, treant.maxHealth());
            assertEquals(p.guid, treant.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY), "the client shows whose it is");
        }
        assertNull(p.pet, "nobody gets a bar for them");
        run(8_000);
        for (Creature treant : treants) {
            assertTrue(swings(treant) > 1, "it hits");
        }
        assertTrue(foe.health() < HEALTH);
        run(LASTS_MS - 8_000);
        assertTrue(bodies(PlayerSummons.TREANT).isEmpty());
        assertTrue(treants.stream().allMatch(this::vanished));
    }

    /** TP-SL34-515 */
    @Test
    void killOfAGuardianShouldBeTheKillOfItsOwner() {
        Creature foe = npc(MONSTER, 6);
        foe.setHealth(60);
        cast(TREANTS, p.guid);
        run(5_000);
        assertFalse(foe.alive());
        assertEquals(p.guid, foe.taggedBy);
    }

    /** TP-SL34-516 */
    @Test
    void waterElementalShouldObeyItsBarAndCastFromAfar() {
        Creature foe = npc(35, 20);
        foe.setFaction(MONSTER);
        foe.immobilized = true;
        cast(WATER, p.guid);
        Creature elemental = only(PlayerSummons.WATER_ELEMENTAL);
        assertEquals(elemental.guid, p.pet.guid);
        assertTrue(client.payload(Opcodes.SMSG_PET_SPELLS).length > 8, "the bar appears");
        cast(FIEND, foe.guid);
        assertEquals(ALREADY_HAVE_SUMMON, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        p.pet.victim = foe.guid;
        run(4_000);
        assertTrue(casts(elemental, WATERBOLT) > 1);
        assertEquals(0, swings(elemental));
        assertTrue(elemental.distance2d(foe) > 10);
        client.clear();
        run(LASTS_MS);
        assertNull(p.pet);
        assertTrue(vanished(elemental));
        assertEquals(8, client.payload(Opcodes.SMSG_PET_SPELLS).length, "the bar goes away");
        assertTrue(p.demons.isEmpty(), "it is not saved");
    }

    /** TP-SL34-517 */
    @Test
    void shadowfiendShouldGoForTheTargetAtOnceAndGiveMana() {
        Creature foe = npc(35, 10);
        foe.setFaction(MONSTER);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        cast(FIEND, foe.guid);
        Creature fiend = only(PlayerSummons.SHADOWFIEND);
        run(4_000);
        assertTrue(swings(fiend) > 0);
        byte[] log = client.payload(Opcodes.SMSG_SPELLENERGIZELOG);
        assertNotNull(log);
        WowBuffer b = new WowBuffer(log);
        assertEquals(p.guid, b.getPackedGuid());
        assertEquals(fiend.guid, b.getPackedGuid());
        assertEquals(34650, b.getU32());
        int lost = HEALTH - foe.health();
        int mana = p.getInt(UpdateFields.UNIT_FIELD_POWER1);
        assertTrue(mana >= lost * 2 && mana <= lost * 5 / 2, lost + " damage, " + mana + " mana");
    }

    /** TP-SL34-518 */
    @Test
    void fireElementalShouldComeWithItsTotemAndGoWithIt() {
        world.objectMgr.creatures.put(TOTEM_ENTRY, new CreatureTemplate(TOTEM_ENTRY, "Totem", 1, 35, 200, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(TOTEM, SpellEngine.EFFECT_SUMMON, 0, 8, 0, 5, 5, 0f, 0, 0, 0, LASTS_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, TOTEM_ENTRY, 0, 0, 0, 0, 0, 0);
        world.spells.rules.summons.bind(TOTEM, TOTEM_ENTRY, FIRE_TOTEM);
        world.spells.rules.totems.put(TOTEM_ENTRY, TOTEM_CALLS);
        p.spells.add(TOTEM);
        summon(TOTEM_CALLS, PlayerSummons.FIRE_ELEMENTAL, GUARDIAN, 1, LASTS_MS);
        nova();
        Creature foe = npc(MONSTER, 8);
        cast(TOTEM, p.guid);
        Creature elemental = only(PlayerSummons.FIRE_ELEMENTAL);
        run(6_000);
        assertEquals(1, casts(elemental, FIRE_NOVA));
        assertTrue(foe.health() < HEALTH);
        assertTrue(swings(elemental) > 0);
        world.spells.rules.totems.dismiss(world.spells, p, 0);
        run(200);
        assertTrue(bodies(PlayerSummons.FIRE_ELEMENTAL).isEmpty());
    }

    private void nova() {
        world.spells.catalog.putTemplate(FIRE_NOVA, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 100, 100, 0f, 2_000, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(FIRE_NOVA, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0}, new int[] {22, 0, 0}, new int[] {15, 0, 0}));
        world.spells.rules.area.put(FIRE_NOVA, new AreaTargets.Row(new int[] {22, 0, 0}, new int[] {15, 0, 0},
                new float[] {10, 0, 0}, new int[3], new float[] {1, 1, 1}, 0, false, false));
    }

    /** TP-SL34-519 */
    @Test
    void infernalShouldObeyForFiveMinutesAndThenTurnOnItsWarlock() {
        cast(INFERNAL, p.guid);
        Creature infernal = only(PlayerSummons.INFERNAL);
        world.objectMgr.creatures.put(PlayerSummons.INFERNAL, new CreatureTemplate(PlayerSummons.INFERNAL, "Infernal", 1,
                MONSTER, 100, 1, 0, "", "", 0));
        assertEquals(infernal.guid, p.pet.guid);
        run(299_000);
        assertFalse(infernal.inCombat);
        run(2_000);
        assertNull(p.pet);
        Creature wild = only(PlayerSummons.INFERNAL);
        assertEquals(p.guid, wild.victim);
        assertTrue(wild.inCombat);
    }

    /** TP-SL34-520 */
    @Test
    void smallPetShouldFollowAndLeaveAtTheSecondCast() {
        cast(CAT, p.guid);
        Creature cat = only(CAT_ENTRY);
        client.heartbeat(world, p.x + 25, p.y, p.z, p.o);
        Creature foe = npc(MONSTER, 5);
        run(8_000);
        assertTrue(cat.distance2d(p) < 4, "it follows");
        assertEquals(p.guid, foe.victim, "nobody attacks it");
        assertEquals(0, swings(cat));
        cast(CAT, p.guid);
        run(200);
        assertTrue(bodies(CAT_ENTRY).isEmpty());
    }

    /** TP-SL34-521 */
    @Test
    void guardiansShouldLeaveWithTheirOwner() {
        cast(TREANTS, p.guid);
        p.setHealth(0);
        run(200);
        assertTrue(bodies(PlayerSummons.TREANT).isEmpty(), "their owner died");
        p.setHealth(1_000);
        cast(CAT, p.guid);
        only(CAT_ENTRY);
        client.session().logout(world, true);
        assertTrue(bodies(CAT_ENTRY).isEmpty(), "their owner logged out");
    }

    /** TP-SL34-522 */
    @Test
    void creatureThatIsNoGuardianShouldBeItself() {
        summon(99_400, 99_401, WILD, 2, LASTS_MS);
        cast(99_400, p.guid);
        assertEquals(2, bodies(99_401).size());
        for (Creature c : bodies(99_401)) {
            assertEquals(35, c.faction);
            assertEquals(1, c.level);
        }
        run(LASTS_MS + 1_000);
        assertTrue(bodies(99_401).isEmpty());
    }

    /** TP-SL34-933 */
    @Test
    void theWaterElementalHasTheBarWithACompanionAlong() {
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        world.companions.summon(world, p, "Helper");
        long helper = p.pet.guid;
        cast(WATER, p.guid);
        run(200);
        Creature elemental = only(PlayerSummons.WATER_ELEMENTAL);
        assertEquals(elemental.guid, p.pet.guid);
        assertTrue(p.guardians.isEmpty());
        run(LASTS_MS);
        org.tbc.world.companion.CompanionService.settle(p);
        assertTrue(vanished(elemental));
        assertEquals(helper, p.pet.guid);
    }
}
