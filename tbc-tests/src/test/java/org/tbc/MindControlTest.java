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
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.Channels;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-777 to 782: under Mind Control the player walks and fights as the creature, until the channel ends. */
class MindControlTest extends NpcScriptFixture {
    private static final int MIND_CONTROL = 605;
    private static final int EYES = 1002;
    private static final int MIND_VISION = 2096;
    private static final int SUMMON_IMP = 688;
    private static final int IMP = 416;
    private static final int SMITE = 99_410;
    private static final int LIMIT = 40;
    private static final int LASTS_MS = 60_000;
    private static final int IS_CHANNELED = 0x4;
    private static final int ENEMY = 6;
    private static final int HIGHLEVEL = 0x22;
    private static final int BAR = 16;
    private static final int FIRST_SPELL = BAR + 3 * 4;

    private Creature guard;

    @BeforeEach
    void priest() {
        p.clazz = 5;
        p.level = LIMIT;
        world.addSession(client.session());
        run(100);
        channel(MIND_CONTROL, AuraEngine.SPELL_AURA_MOD_POSSESS);
        spell(SMITE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 25);
        guard = npc(PACK, 10);
        guard.level = LIMIT;
        world.spells.rules.totems.put(guard.entry, SMITE);
    }

    private void channel(int id, int aura) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 32, 0, LIMIT, LIMIT, 100f, 0, 0, 0, LASTS_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.noteChannel(id, IS_CHANNELED);
        world.spells.rules.channels.put(id, Channels.BY_MOVEMENT, ENEMY);
        p.spells.add(id);
    }

    /** The 8606 client names the unit that its camera follows, once it may move it. */
    private void mover(long guid) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(guid);
        client.handle(world, Opcodes.CMSG_SET_ACTIVE_MOVER, b.array());
    }

    private void control() {
        client.castSpell(world, MIND_CONTROL, 1, guard.guid);
        run(200);
        mover(guard.guid);
    }

    private void stopChannel(int spell) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(spell);
        client.handle(world, Opcodes.CMSG_CANCEL_CHANNELLING, b.array());
    }

    private void press(int action, long target) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(guard.guid);
        b.putU32(action);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    /** TP-SL34-777 */
    @Test
    void shouldGiveTheClientTheCameraTheControlAndTheBar() {
        client.castSpell(world, MIND_CONTROL, 1, guard.guid);
        assertEquals((int) guard.guid, client.valuesField(p.guid, UpdateFields.PLAYER_FARSIGHT));
        WowBuffer control = new WowBuffer(client.payload(Opcodes.SMSG_CLIENT_CONTROL_UPDATE));
        assertEquals(guard.guid, control.getPackedGuid());
        assertEquals(1, control.getU8());

        run(200);
        byte[] bar = client.payload(Opcodes.SMSG_PET_SPELLS);
        assertEquals(guard.guid, WowClientDouble.u64le(bar, 0));
        assertEquals(PetHandler.COMMAND_ATTACK | PetHandler.ACT_COMMAND << 24, WowClientDouble.u32le(bar, BAR));
        assertEquals(SMITE | PetHandler.ACT_PASSIVE << 24, WowClientDouble.u32le(bar, FIRST_SPELL));
        assertEquals(0, WowClientDouble.u32le(bar, FIRST_SPELL + 4));
        assertEquals(p.faction, client.valuesField(guard.guid, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertFalse(p.inCombat);
    }

    /** TP-SL34-777: the database has other spells for some creatures under control; 2 stands for the attack. */
    @Test
    void shouldHaveTheSpellsThatAreMeantForAPlayer() {
        int strike = 99_411;
        spell(strike, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 30);
        world.spells.rules.petSpells.putUnderControl(guard.entry, 2);
        world.spells.rules.petSpells.putUnderControl(guard.entry, strike);
        control();

        assertEquals(strike | PetHandler.ACT_PASSIVE << 24,
                WowClientDouble.u32le(client.payload(Opcodes.SMSG_PET_SPELLS), FIRST_SPELL));
    }

    /** TP-SL34-778 */
    @Test
    void shouldWalkAsTheCreatureWhileThePriestStays() {
        WowClientDouble other = enter(new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Watcher", 1);
        control();
        float x = p.x;
        client.clear();
        other.clear();

        client.heartbeat(world, x + 25, p.y + 3, p.z, 1f);
        run(1_000);

        assertEquals(x, p.x);
        assertEquals(x + 25, guard.x);
        assertEquals(1f, guard.o);
        assertTrue(guard.hasAura(MIND_CONTROL));
        assertEquals(guard.guid, new WowBuffer(other.payload(Opcodes.MSG_MOVE_HEARTBEAT)).getPackedGuid());
        assertTrue(packets(Opcodes.MSG_MOVE_HEARTBEAT).isEmpty());
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty());
    }

    /** TP-SL34-778: until the client says so, it still moves the priest. */
    @Test
    void shouldMoveThePriestUntilTheClientTakesTheCreature() {
        world.spells.rules.channels.put(MIND_CONTROL, 0, ENEMY);
        client.castSpell(world, MIND_CONTROL, 1, guard.guid);
        float x = guard.x;

        client.heartbeat(world, p.x - 1, p.y, p.z, p.o);

        assertEquals(x, guard.x);
        assertEquals(x - 11, p.x, 0.01f);
    }

    /** TP-SL34-778 */
    @Test
    void shouldNotMoveACreatureThatFlees() {
        control();
        float x = guard.x;
        guard.control.setFleeing(true);

        client.heartbeat(world, x + 5, p.y, p.z, 0f);

        assertEquals(x, guard.x);
        assertEquals(x - 10, p.x, 0.01f);
    }

    /** TP-SL34-779 */
    @Test
    void shouldFightOnlyWhenItIsTold() {
        control();
        Creature foe = npc(PACK, 12);
        client.heartbeat(world, p.x + 10, p.y, p.z, 0f);
        run(200);
        assertEquals(HEALTH, foe.health());

        press(SMITE | PetHandler.ACT_PASSIVE << 24, foe.guid);
        assertEquals(1, casts(guard, SMITE));
        int before = foe.health();
        assertTrue(before < HEALTH);

        press(PetHandler.COMMAND_ATTACK | PetHandler.ACT_COMMAND << 24, foe.guid);
        run(5_000);
        assertTrue(foe.health() < before);
        assertEquals(guard.guid, foe.victim);
        assertEquals(1, casts(guard, SMITE));
    }

    /** TP-SL34-779: it does not follow and has no stance. */
    @Test
    void shouldStayWhereThePlayerPutIt() {
        npc(PACK, 25);
        control();
        float x = guard.x;

        press(PetHandler.COMMAND_FOLLOW | PetHandler.ACT_COMMAND << 24, 0);
        press(PetHandler.REACT_AGGRESSIVE | PetHandler.ACT_REACTION << 24, 0);
        run(2_000);

        assertEquals(x, guard.x);
        assertEquals(PetHandler.REACT_PASSIVE, p.pet.reactState);
    }

    /** TP-SL34-780 */
    @Test
    void shouldGiveThePriestTheOwnBodyBackWhenTheChannelEnds() {
        control();
        float x = p.x;
        client.heartbeat(world, x + 15, p.y, p.z, 0f);
        client.clear();

        stopChannel(MIND_CONTROL);
        // What the client sent before it heard of the end.
        client.heartbeat(world, x + 16, p.y, p.z, 0f);
        assertEquals(x, p.x);
        assertEquals(x + 15, guard.x);

        assertEquals(0, client.valuesField(p.guid, UpdateFields.PLAYER_FARSIGHT));
        WowBuffer control = new WowBuffer(client.payload(Opcodes.SMSG_CLIENT_CONTROL_UPDATE));
        assertEquals(guard.guid, control.getPackedGuid());
        assertEquals(0, control.getU8());
        run(200);
        assertEquals(0L, WowClientDouble.u64le(client.payload(Opcodes.SMSG_PET_SPELLS), 0));
        assertEquals(p.guid, guard.victim);
        assertEquals(PACK, guard.faction);
        assertNull(p.pet);

        mover(p.guid);
        client.heartbeat(world, x - 1, p.y, p.z, 0f);
        assertEquals(x - 1, p.x);
    }

    /** TP-SL34-780: the red cross ends the channel too. */
    @Test
    void shouldEndTheChannelWhenTheCreatureIsLetGo() {
        control();

        press(PetHandler.COMMAND_DISMISS | PetHandler.ACT_COMMAND << 24, 0);
        run(200);

        assertFalse(p.channeling);
        assertFalse(guard.hasAura(MIND_CONTROL));
        assertEquals(p.guid, guard.victim);
    }

    /** TP-SL34-780 */
    @Test
    void shouldEndWhenTheCreatureDies() {
        control();

        world.combat.creatureDied(guard, null, world.nowMs(), null);
        guard.setHealth(0);
        run(300);

        assertFalse(p.channeling);
        assertNull(p.pet);
        assertEquals(0L, p.charms.farSightGuid());
        assertEquals(0L, p.charms.charmGuid());
    }

    /** TP-SL34-781 */
    @Test
    void shouldRefuseACreatureAboveTheLimitOfTheSpell() {
        guard.level = LIMIT + 1;
        client.castSpell(world, MIND_CONTROL, 1, guard.guid);

        assertEquals(HIGHLEVEL, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(p.channeling);
        assertEquals(0L, p.charms.charmGuid());
    }

    /** TP-SL34-782: Eyes of the Beast moves the own pet, which is a pet again afterwards. */
    @Test
    void shouldWalkAsTheOwnPet() {
        world.spells.catalog.putTemplate(SUMMON_IMP, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, IMP, 0, 0);
        world.spells.rules.pets.put(IMP, LIMIT, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        p.spells.add(SUMMON_IMP);
        client.castSpell(world, SUMMON_IMP, 1, p.guid);
        Creature pet = map.creatures.get(p.pet.guid);
        map.remove(guard);
        int flags = pet.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        channel(EYES, AuraEngine.SPELL_AURA_MOD_POSSESS_PET);
        client.castSpell(world, EYES, 1, pet.guid);
        mover(pet.guid);
        float x = p.x;

        client.heartbeat(world, x + 30, p.y, p.z, 0f);
        run(2_000);
        assertEquals(x + 30, pet.x);
        assertEquals(x, p.x);

        stopChannel(EYES);
        run(8_000);
        assertTrue(pet.distance2d(p) < 5, "distance " + pet.distance2d(p));
        assertEquals(pet.guid, p.pet.guid);
        assertEquals(flags, pet.getInt(UpdateFields.UNIT_FIELD_FLAGS));
        assertEquals(0L, p.charms.farSightGuid());
    }

    /** TP-SL34-782: the eyes of Mind Vision are the own eyes again afterwards. */
    @Test
    void shouldLookThroughTheEyesOfAnotherWhileItLasts() {
        channel(MIND_VISION, AuraEngine.SPELL_AURA_BIND_SIGHT);
        client.castSpell(world, MIND_VISION, 1, guard.guid);
        run(500);
        assertEquals((int) guard.guid, client.valuesField(p.guid, UpdateFields.PLAYER_FARSIGHT));
        client.heartbeat(world, p.x, p.y, p.z, 1f);
        assertEquals(1f, p.o);

        stopChannel(MIND_VISION);
        run(200);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.PLAYER_FARSIGHT));
    }

    /** TP-SL34-780: a dispel. */
    @Test
    void shouldEndTheChannelWhenTheAuraIsTakenAway() {
        control();

        AuraRemoval.cancel(guard, MIND_CONTROL);
        AuraRemoval.unapply(world.spells, guard, MIND_CONTROL);
        run(300);

        assertFalse(p.channeling);
        assertEquals(0L, p.charms.farSightGuid());
        assertEquals(p.guid, guard.victim);
    }
}
