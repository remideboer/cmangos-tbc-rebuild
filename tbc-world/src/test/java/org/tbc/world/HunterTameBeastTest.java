package org.tbc.world;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tame Beast 1515 — 20 s channel, dummy threat so the beast attacks, then trigger 13481
 * {@code SPELL_EFFECT_TAMECREATURE}. CMaNGOS Hunter.cpp {@code TameBeast} OnApply AddThreat 1000;
 * Spell.cpp CheckCast TAMECREATURE → {@code SMSG_PET_TAME_FAILURE}.
 */
class HunterTameBeastTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    /** Creature.dbc family Wolf; CreatureTypeFlags::TAMEABLE. */
    private static final int WOLF = 90001;
    private static final int TAMEABLE = 0x00000001;
    private static final int CREATURE_TYPE_BEAST = 1;
    private static final int FAMILY_WOLF = 1;
    private static final int TAME_MS = 20_000;
    private static final int PETTAME_NOTTAMEABLE = 4;
    private static final int PETTAME_ANOTHERSUMMONACTIVE = 5;
    private static final int SPELL_FAILED_HIGHLEVEL = 0x22;
    private static final int SPELL_FAILED_DONT_REPORT = 0x19;

    @Test
    void castTameBeastWhenTameableShouldChannelAndBeastAttackHunter() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        sink.clear();
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);

        assertTrue(sink.ops.contains(Opcodes.MSG_CHANNEL_START), "Tame Beast is a 20 s channel");
        WowBuffer start = new WowBuffer(sink.last.get(Opcodes.MSG_CHANNEL_START));
        assertEquals(hunter.guid, start.getPackedGuid());
        assertEquals(HunterBeastControl.TAME_BEAST, start.getU32());
        assertEquals(TAME_MS, start.getU32());
        assertNull(hunter.pet, "pet appears only after the channel completes");
        assertEquals(hunter.guid, wolf.victim, "dummy OnApply AddThreat 1000: beast attacks the hunter");
        assertEquals(0L, hunter.victim, "CMaNGOS TameBeast OnApply does not AttackStart the hunter");
        assertTrue(sink.attackStartsFrom(wolf.guid), "client sees the beast start melee");
        assertFalse(sink.attackStartsFrom(hunter.guid), "hunter does not auto-attack during the channel");
        assertTrue(wolf.threatManager.threatOf(hunter) >= 1000f);
        assertTrue(wolf.alive());
        world.tick(50);
        assertEquals(0L, hunter.victim, "channel skips hunter melee (IsNonMeleeSpellCasted)");
    }

    @Test
    void channelWhenTameBeastCompletesShouldTamePetAndDespawnBeast() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        long wolfGuid = wolf.guid;
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        sink.clear();
        world.advanceMs(TAME_MS);
        world.tick(50);

        assertNotNull(hunter.pet);
        assertEquals(WOLF, hunter.pet.entry);
        assertEquals(wolf.level, hunter.pet.level);
        assertTrue(hunter.pet.summoned);
        assertEquals(Pet.HUNTER_PET, hunter.pet.petType);
        assertTrue(sink.ops.contains(Opcodes.SMSG_PET_SPELLS), "PetSpellInitialize after tame");
        WowBuffer bar = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(hunter.pet.guid, bar.getU64());
        assertEquals(hunter.pet.guid, hunter.getGuid(UpdateFields.UNIT_FIELD_SUMMON),
                "tamed pet is the current summon");
        assertPetIsNotHunter(hunter);
        assertEquals(hunter.pet.guid, decodeSummonGuid(sink),
                "VALUES must write both UNIT_FIELD_SUMMON dwords so the client does not see the hunter");
        Creature body = world.map(hunter.mapId, hunter.instanceId).creatures.get(hunter.pet.guid);
        assertNotNull(body, "tamed pet body is in the world");
        assertEquals(WOLF, body.entry);
        assertEquals(hunter.guid, body.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY));
        assertEquals(hunter.guid, body.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_PETNUMBER) != 0, "UNIT_FIELD_PETNUMBER");
        assertTrue(hunter.isControllingPet(), "PLAYER_FIELD_BYTE_CONTROLLING_PET");
        assertTrue(org.tbc.world.content.SpawnGroupRotation.away(
                world.map(hunter.mapId, hunter.instanceId).creatures.get(wolfGuid)),
                "ForcedDespawn the tamed beast");
    }

    /**
     * CMaNGOS Pet::CreateBaseAtCreature + InitPetCreateSpells: hunter pet uses POWER_FOCUS,
     * happiness POWER5, rename flags, XP bar, and CharmInfo::InitPetActionBar.
     */
    @Test
    void tameWhenCompleteShouldShowFocusHappinessAndDefaultPetBar() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        sink.clear();
        world.advanceMs(TAME_MS);
        world.tick(50);

        assertNotNull(hunter.pet);
        WowBuffer bar = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(hunter.pet.guid, bar.getU64());
        assertEquals(0, bar.getU32());
        assertEquals(PetHandler.REACT_DEFENSIVE, bar.getU8());
        assertEquals(PetHandler.COMMAND_FOLLOW, bar.getU8());
        assertEquals(0, bar.getU16());
        int[] expectedBar = new int[PetHandlerBar.MAX];
        PetHandlerBar.seedDefaults(expectedBar);
        for (int i = 0; i < PetHandlerBar.MAX; i++) {
            assertEquals(expectedBar[i], bar.getU32(), "SMSG_PET_SPELLS action " + i);
        }

        Creature body = world.map(hunter.mapId, hunter.instanceId).creatures.get(hunter.pet.guid);
        assertNotNull(body, "tamed pet body is in the world");
        int bytes0 = body.getInt(UpdateFields.UNIT_FIELD_BYTES_0);
        assertEquals(Player.CLASS_WARRIOR, (bytes0 >> 8) & 0xFF, "hunter pet class byte is CLASS_WARRIOR");
        assertEquals(2, (bytes0 >> 16) & 0xFF, "GENDER_NONE");
        assertEquals(2, (bytes0 >> 24) & 0xFF, "POWER_FOCUS");
        assertEquals(166500, body.getInt(UpdateFields.UNIT_FIELD_POWER5));
        assertEquals(1_000_000, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER5));
        assertEquals(100, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER3), "POWER_FOCUS_DEFAULT");
        int bytes2 = body.getInt(UpdateFields.UNIT_FIELD_BYTES_2);
        int petFlags = (bytes2 >> 16) & 0xFF;
        assertEquals(Pet.UNIT_CAN_BE_RENAMED | Pet.UNIT_CAN_BE_ABANDONED,
                petFlags & (Pet.UNIT_CAN_BE_RENAMED | Pet.UNIT_CAN_BE_ABANDONED),
                "UNIT_CAN_BE_RENAMED | UNIT_CAN_BE_ABANDONED");
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_PETEXPERIENCE));
        int nextXp = world.objectMgr.levelStats.xpForLevel(hunter.pet.level) / 4;
        assertEquals(nextXp, body.getInt(UpdateFields.UNIT_FIELD_PETNEXTLEVELEXP),
                "GetXPForPetLevel is player XP / 4");
        assertTrue(nextXp > 0, "in-memory XP table has a row for this pet level");
    }

    @Test
    void callPetWhenHunterDismissedTamedPetShouldResummonAsCurrent() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        world.advanceMs(TAME_MS);
        world.tick(50);
        assertNotNull(hunter.pet);
        long petGuid = hunter.pet.guid;
        int entry = hunter.pet.entry;
        sink.clear();
        cast(sink, world, HunterBeastControl.DISMISS_PET, hunter.guid);
        assertNotNull(hunter.pet, "Dismiss keeps the saved hunter pet");
        assertFalse(hunter.pet.summoned);
        assertEquals(0L, hunter.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
        world.advanceMs(1500);
        world.tick(50);
        sink.clear();
        cast(sink, world, HunterBeastControl.CALL_PET, hunter.guid);
        assertNotNull(hunter.pet);
        assertTrue(hunter.pet.summoned);
        assertEquals(entry, hunter.pet.entry);
        assertEquals(petGuid, hunter.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
        assertPetIsNotHunter(hunter);
        assertEquals(petGuid, decodeSummonGuid(sink), "Call Pet VALUES summon guid is the pet");
        Creature body = world.map(hunter.mapId, hunter.instanceId).creatures.get(petGuid);
        assertNotNull(body, "Call Pet resummons the creature body");
        assertEquals(WOLF, body.entry);
        assertTrue(hunter.isControllingPet());
        assertTrue(sink.ops.contains(Opcodes.SMSG_PET_SPELLS), "Call Pet shows the pet bar");
        WowBuffer bar = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(petGuid, bar.getU64());
        assertEquals(petGuid, barGuidNotHunter(petGuid, hunter.guid));
    }

    @Test
    void channelWhenHunterMovesShouldInterruptTameBeast() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        finishCastBar(world);
        assertTrue(hunter.channeling);
        sink.clear();
        move(sink, world, hunter.x + 3f, hunter.y, hunter.z);
        assertFalse(hunter.channeling, "XYZ move cancels ChannelInterruptFlags MOVING");
        assertTrue(sink.ops.contains(Opcodes.MSG_CHANNEL_UPDATE));
        world.advanceMs(TAME_MS);
        world.tick(50);
        assertNull(hunter.pet, "interrupted tame does not create a pet");
        assertTrue(wolf.alive());
        assertEquals(0L, hunter.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
    }

    @Test
    void channelWhenHunterStandsStillShouldFinishTameWithoutHunterMelee() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        finishCastBar(world);
        hunter.victim = wolf.guid;
        world.tick(50);
        assertEquals(wolf.guid, hunter.victim, "channel does not AttackStop; swings are skipped");
        world.advanceMs(TAME_MS);
        world.tick(50);
        assertNotNull(hunter.pet);
        assertPetIsNotHunter(hunter);
        assertTrue(wolf.threatManager.threatOf(hunter) >= 1000f || !wolf.alive());
    }

    @Test
    void loadWhenHunterHadCurrentPetShouldKeepSavedPetForCallPet() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        world.advanceMs(TAME_MS);
        world.tick(50);
        assertNotNull(hunter.pet);
        int entry = hunter.pet.entry;
        world.characters.save(hunter);
        world.characters.setOnline(hunter, false);
        Player loaded = world.characters.load(ACC.id(), hunter.guid, world.objectMgr);
        assertNotNull(loaded);
        assertNotNull(loaded.pet, "current hunter pet persists");
        assertEquals(entry, loaded.pet.entry);
        assertEquals(Pet.HUNTER_PET, loaded.pet.petType);
    }

    @Test
    void castTameBeastWhenKoboldShouldFailBadTargets() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature kobold = spawnKobold(world, hunter);
        sink.clear();
        cast(sink, world, HunterBeastControl.TAME_BEAST, kobold.guid);

        assertTrue(sink.ops.contains(Opcodes.SMSG_CAST_RESULT));
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, sink.last.get(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(sink.ops.contains(Opcodes.MSG_CHANNEL_START));
        assertNull(hunter.pet);
        assertEquals(0L, kobold.victim);
    }

    @Test
    void castTameBeastWhenBeastHigherLevelShouldFailHighlevel() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level + 1, TAMEABLE);
        sink.clear();
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);

        assertTrue(sink.ops.contains(Opcodes.SMSG_CAST_RESULT));
        assertEquals(SPELL_FAILED_HIGHLEVEL, sink.last.get(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(sink.ops.contains(Opcodes.MSG_CHANNEL_START));
        assertNull(hunter.pet);
    }

    @Test
    void channelWhenBeastNotTameableShouldSendPetTameFailure() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        Creature wolf = spawnWolf(world, hunter, hunter.level, 0);
        sink.clear();
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);
        world.advanceMs(TAME_MS);
        world.tick(50);

        assertTrue(sink.ops.contains(Opcodes.SMSG_PET_TAME_FAILURE));
        assertEquals(PETTAME_NOTTAMEABLE, sink.last.get(Opcodes.SMSG_PET_TAME_FAILURE)[0] & 0xFF);
        assertNull(hunter.pet);
        assertTrue(wolf.alive());
    }

    @Test
    void castTameBeastWhenPetAlreadyActiveShouldSendAnotherSummonActive() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        Player hunter = sink.session.player();
        hunter.pet = new Pet();
        hunter.pet.summoned = true;
        hunter.pet.entry = WOLF;
        Creature wolf = spawnWolf(world, hunter, hunter.level, TAMEABLE);
        sink.clear();
        cast(sink, world, HunterBeastControl.TAME_BEAST, wolf.guid);

        assertTrue(sink.ops.contains(Opcodes.SMSG_PET_TAME_FAILURE));
        assertEquals(PETTAME_ANOTHERSUMMONACTIVE, sink.last.get(Opcodes.SMSG_PET_TAME_FAILURE)[0] & 0xFF);
        assertTrue(sink.ops.contains(Opcodes.SMSG_CAST_RESULT));
        assertEquals(SPELL_FAILED_DONT_REPORT, sink.last.get(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(sink.ops.contains(Opcodes.MSG_CHANNEL_START));
    }

    private static Creature spawnWolf(World world, Player hunter, int level, int typeFlags) {
        world.objectMgr.creatures.put(WOLF, new CreatureTemplate(WOLF, "Young Wolf", 447, 7, 42, level, 0,
                "", "", 0, "", "", 0, 0, 0, typeFlags, CREATURE_TYPE_BEAST, FAMILY_WOLF, 0, 0, 1f, 1f, 0));
        Creature wolf = new Creature();
        wolf.guid = 0xF13000000000BEEFL;
        wolf.applyTemplate(WOLF, "Young Wolf", 447, 7, 42, level);
        wolf.mapId = hunter.mapId;
        wolf.relocate(hunter.x + 2f, hunter.y, hunter.z, 0f);
        world.map(hunter.mapId, hunter.instanceId).add(wolf);
        return wolf;
    }

    private static Creature spawnKobold(World world, Player hunter) {
        Creature kobold = new Creature();
        kobold.guid = 0xF13000000000BEEEL;
        kobold.applyTemplate(6, "Kobold Vermin", 10913, 7, 42, 1);
        kobold.mapId = hunter.mapId;
        kobold.relocate(hunter.x + 2f, hunter.y, hunter.z, 0f);
        world.map(hunter.mapId, hunter.instanceId).add(kobold);
        return kobold;
    }

    private static void assertPetIsNotHunter(Player hunter) {
        assertNotEquals(hunter.guid, hunter.pet.guid, "pet GUID is not the hunter");
        assertEquals(0xF140, (int) (hunter.pet.guid >>> 48), "HIGHGUID_PET");
        assertNotEquals(hunter.guid, hunter.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
    }

    private static long barGuidNotHunter(long petGuid, long hunterGuid) {
        assertNotEquals(hunterGuid, petGuid);
        return petGuid;
    }

    private static void finishCastBar(World world) {
        world.advanceMs(1500);
        world.tick(50);
    }

    private static void move(Sink sink, World world, float x, float y, float z) {
        WowBuffer b = new WowBuffer(32);
        b.putU32(0);
        b.putU8(0);
        b.putU32(1);
        b.putFloat(x);
        b.putFloat(y);
        b.putFloat(z);
        b.putFloat(0f);
        b.putU32(0);
        sink.session.handle(world, Opcodes.MSG_MOVE_START_FORWARD, b.array());
    }

    /** Inflate player VALUES and read UNIT_FIELD_SUMMON (fields 8 and 9). */
    private static long decodeSummonGuid(Sink sink) {
        Long found = null;
        for (byte[] compressed : sink.compressedUpdates) {
            Long guid = summonFromUpdate(inflateUpdate(compressed));
            if (guid != null) {
                found = guid;
            }
        }
        for (byte[] raw : sink.updates) {
            Long guid = summonFromUpdate(raw);
            if (guid != null) {
                found = guid;
            }
        }
        assertNotNull(found, "both SUMMON GUID dwords on the wire");
        return found;
    }

    private static Long summonFromUpdate(byte[] raw) {
        if (raw == null || raw.length < 8) {
            return null;
        }
        WowBuffer in = new WowBuffer(raw);
        in.getU32();
        in.getU8();
        if (in.getU8() != UpdateBuilder.UPDATETYPE_VALUES) {
            return null;
        }
        in.getPackedGuid();
        int nblocks = in.getU8();
        int[] mask = new int[nblocks];
        for (int i = 0; i < nblocks; i++) {
            mask[i] = in.getU32();
        }
        int count = Math.min(UpdateFields.PLAYER_END, nblocks * 32);
        long guid = 0;
        boolean sawLow = false;
        boolean sawHigh = false;
        for (int i = 0; i < count; i++) {
            if ((mask[i / 32] & (1 << (i % 32))) == 0) {
                continue;
            }
            int v = in.getU32();
            if (i == UpdateFields.UNIT_FIELD_SUMMON) {
                guid |= v & 0xFFFFFFFFL;
                sawLow = true;
            } else if (i == UpdateFields.UNIT_FIELD_SUMMON + 1) {
                guid |= (long) v << 32;
                sawHigh = true;
            }
        }
        return sawLow && sawHigh ? guid : null;
    }

    private static byte[] inflateUpdate(byte[] compressed) {
        WowBuffer in = new WowBuffer(compressed);
        int size = in.getU32();
        byte[] z = new byte[compressed.length - 4];
        System.arraycopy(compressed, 4, z, 0, z.length);
        byte[] out = new byte[size];
        Inflater inf = new Inflater();
        inf.setInput(z);
        try {
            inf.inflate(out);
        } catch (Exception e) {
            throw new AssertionError(e);
        } finally {
            inf.end();
        }
        return out;
    }

    private static void cast(Sink sink, World world, int spellId, long target) {
        WowBuffer b = new WowBuffer(24);
        b.putU32(spellId);
        b.putU8(1);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(target);
        sink.session.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
        if (spellId == HunterBeastControl.TAME_BEAST) {
            finishCastBar(world);
        }
    }

    private static Sink loginHunter(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        void clear() {
            ops.clear();
            last.clear();
            attackStarts.clear();
            compressedUpdates.clear();
            updates.clear();
        }

        boolean attackStartsFrom(long attacker) {
            for (byte[] payload : attackStarts) {
                WowBuffer b = new WowBuffer(payload);
                if (b.getU64() == attacker) {
                    return true;
                }
            }
            return false;
        }

        final List<byte[]> attackStarts = new ArrayList<>();
        final List<byte[]> compressedUpdates = new ArrayList<>();
        final List<byte[]> updates = new ArrayList<>();

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
            if (opcode == Opcodes.SMSG_ATTACKSTART) {
                attackStarts.add(payload);
            }
            if (opcode == Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
                compressedUpdates.add(payload);
            }
            if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
                updates.add(payload);
            }
        }

        @Override
        public void close() {
        }
    }
}
