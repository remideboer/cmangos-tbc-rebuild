package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-768 to 773: a demon that a warlock enslaved obeys until the spell ends, and then turns on the warlock. */
class EnslaveDemonTest extends NpcScriptFixture {
    private static final int ENSLAVE = 1098;
    private static final int SUMMON_IMP = 688;
    private static final int IMP = 416;
    private static final int CLEAVE = 99_400;
    private static final int LIMIT = 40;
    private static final int LASTS_MS = 300_000;
    private static final int ALREADY_HAVE_CHARM = 0x05;
    private static final int ALREADY_HAVE_SUMMON = 0x06;
    private static final int HIGHLEVEL = 0x22;
    private static final int FIRST_SPELL = 16 + 3 * 4;

    private Creature demon;

    @BeforeEach
    void warlock() {
        p.clazz = 9;
        p.level = LIMIT;
        world.addSession(client.session());
        run(100);
        world.spells.catalog.putTemplate(ENSLAVE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CHARM, 32, 0, LIMIT,
                LIMIT, 30f, 0, 0, 0, LASTS_MS, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(SUMMON_IMP, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, IMP, 0, 0);
        world.spells.rules.pets.put(IMP, LIMIT, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        spell(CLEAVE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 25);
        p.spells.add(ENSLAVE);
        p.spells.add(SUMMON_IMP);
        demon = npc(PACK, 10);
        demon.level = LIMIT;
        world.spells.rules.totems.put(demon.entry, CLEAVE);
    }

    private void enslave(Creature whom) {
        client.castSpell(world, ENSLAVE, 1, whom.guid);
        run(200);
    }

    private void order(int command, long target) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(demon.guid);
        b.putU32(command | PetHandler.ACT_COMMAND << 24);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private int refusal() {
        byte[] b = client.payload(Opcodes.SMSG_CAST_RESULT);
        return b == null ? 0 : b[4] & 0xFF;
    }

    /** TP-SL34-768 */
    @Test
    void shouldFollowTheWarlockWithItsOwnSpellsOnTheBar() {
        enslave(demon);

        byte[] bar = client.payload(Opcodes.SMSG_PET_SPELLS);
        assertEquals(demon.guid, WowClientDouble.u64le(bar, 0));
        assertEquals(CLEAVE | PetHandler.ACT_ENABLED << 24, WowClientDouble.u32le(bar, FIRST_SPELL));
        assertEquals((int) demon.guid, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_CHARM));
        assertEquals((int) p.guid, client.valuesField(demon.guid, UpdateFields.UNIT_FIELD_CHARMEDBY));
        assertEquals(p.faction, client.valuesField(demon.guid, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));

        client.heartbeat(world, p.x - 25, p.y, p.z, p.o);
        run(8_000);
        assertTrue(demon.distance2d(p) < 5, "distance " + demon.distance2d(p));
        assertFalse(p.inCombat);
        assertEquals(500_000, p.health());
    }

    /** TP-SL34-769 */
    @Test
    void shouldFightWhomTheWarlockPointsAt() {
        enslave(demon);
        Creature foe = npc(PACK, 15);

        order(PetHandler.COMMAND_ATTACK, foe.guid);
        run(6_000);

        assertTrue(casts(demon, CLEAVE) > 0);
        assertTrue(foe.health() < HEALTH);
        assertEquals(demon.guid, foe.victim);
        assertTrue(demon.alive());
    }

    /** TP-SL34-770 */
    @Test
    void shouldTurnOnTheWarlockWhenTheSpellEnds() {
        enslave(demon);
        client.clear();

        world.advanceMs(LASTS_MS);
        run(1_000);

        assertFalse(demon.hasAura(ENSLAVE));
        assertEquals(p.guid, demon.victim);
        assertEquals(PACK, demon.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(0L, WowClientDouble.u64le(client.payload(Opcodes.SMSG_PET_SPELLS), 0));
        assertEquals(0L, p.getGuid(UpdateFields.UNIT_FIELD_CHARM));
        assertNull(p.pet);
        run(5_000);
        assertTrue(p.health() < 500_000);
    }

    /** TP-SL34-770: the red cross of the pet window. */
    @Test
    void shouldTurnOnTheWarlockWhenItIsSentAway() {
        enslave(demon);

        order(PetHandler.COMMAND_DISMISS, 0);
        run(200);

        assertFalse(demon.hasAura(ENSLAVE));
        assertEquals(p.guid, demon.victim);
        assertTrue(map.creatures.containsKey(demon.guid));
    }

    /** TP-SL34-771 */
    @Test
    void shouldRefuseADemonAboveTheLimitOfTheSpell() {
        demon.level = LIMIT + 1;
        enslave(demon);

        assertEquals(HIGHLEVEL, refusal());
        assertFalse(demon.hasAura(ENSLAVE));
    }

    /** TP-SL34-771: a companion has the place on the bar. */
    @Test
    void shouldRefuseWhileACompanionIsOut() {
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        world.companions.summon(world, p, "Helper");
        client.clear();

        enslave(demon);

        assertEquals(ALREADY_HAVE_SUMMON, refusal());
        assertFalse(demon.hasAura(ENSLAVE));
    }

    /** TP-SL34-772: a companion that comes later takes that place. */
    @Test
    void shouldLetGoOfTheDemonForACompanion() {
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        enslave(demon);

        world.companions.summon(world, p, "Helper");
        run(200);

        assertFalse(demon.hasAura(ENSLAVE));
        assertFalse(demon.playerControlledPet);
        assertNotEquals(demon.guid, p.pet.guid);
        assertNull(p.waitingPet);
    }

    /** TP-SL34-772 */
    @Test
    void shouldTakeThePlaceOfTheOwnDemonAndBlockANewOne() {
        client.castSpell(world, SUMMON_IMP, 1, p.guid);
        long imp = p.pet.guid;
        assertNotNull(map.creatures.get(imp));

        enslave(demon);
        assertNull(map.creatures.get(imp));
        assertEquals(demon.guid, p.pet.guid);

        client.clear();
        client.castSpell(world, SUMMON_IMP, 2, p.guid);
        assertEquals(ALREADY_HAVE_CHARM, refusal());
        assertEquals(demon.guid, p.pet.guid);
    }

    /** TP-SL34-772: the second demon takes the place of the first. */
    @Test
    void shouldLetGoOfTheFirstDemonForTheSecond() {
        enslave(demon);
        Creature second = npc(PACK, 12);
        second.level = LIMIT;

        enslave(second);

        assertEquals(second.guid, p.pet.guid);
        assertFalse(demon.hasAura(ENSLAVE));
        assertNotEquals(p.faction, demon.faction);
    }

    /** TP-SL34-773 */
    @Test
    void shouldLeaveLootAndComeBackAfterItDied() {
        demon.respawnDelayMs = 60_000;
        enslave(demon);

        world.combat.creatureDied(demon, null, world.nowMs(), null);
        demon.setHealth(0);
        run(200);

        assertNull(p.pet);
        assertTrue(demon.lootable);
        assertTrue(demon.respawnAtMs > world.nowMs());
        assertEquals(0L, p.getGuid(UpdateFields.UNIT_FIELD_CHARM));
    }

    /** TP-SL34-773 */
    @Test
    void shouldBeFreeWhenTheWarlockDies() {
        enslave(demon);

        p.setHealth(0);
        run(500);

        assertFalse(demon.hasAura(ENSLAVE));
        assertNull(p.pet);
        assertEquals(PACK, demon.faction);
    }

    /** TP-SL34-773 */
    @Test
    void shouldStayBehindWhenTheWarlockLogsOut() {
        enslave(demon);

        world.saveForExit(p);

        assertTrue(map.creatures.containsKey(demon.guid));
        assertFalse(demon.playerControlledPet);
        assertEquals(PACK, demon.faction);
    }
}
