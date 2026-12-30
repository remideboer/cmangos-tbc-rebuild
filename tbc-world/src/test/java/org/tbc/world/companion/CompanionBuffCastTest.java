package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.Deviation;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.tbc.common.WowBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-024 — a companion tick casts Fortitude on itself and the owner sees the aura slot.
 * A cast-time buff waits out the cast, then applies on the ally.
 */
class CompanionBuffCastTest {
    @Test
    void tickWhenCompanionHasASealShouldCastJudgement() {
        assertTrue(judges().hasAura(SpellEngine.SEAL_OF_RIGHTEOUSNESS));
    }

    /** TP-SL34-1016 */
    @Test
    void tickWhenSealsDoNotLastShouldTakeTheSealOfTheCompanion() {
        Deviation.LASTING_SEALS.set(false);
        try {
            assertFalse(judges().hasAura(SpellEngine.SEAL_OF_RIGHTEOUSNESS));
        } finally {
            Deviation.reset();
        }
    }

    private static Player judges() {
        World world = World.inMemory();
        Capture sink = new Capture();
        Player owner = ownerWithSession(sink);
        Creature body = summonCaster(owner, 500);
        world.map(0, 0).add(owner);
        world.map(0, 0).add(body);
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000B1L;
        mob.applyTemplate(6, "Prey", 1, 7, 200, 1);
        mob.setHealth(200);
        mob.mapId = 0;
        mob.relocate(2f, 0f, 0f, 0f);
        world.map(0, 0).add(mob);
        world.spells.catalog.putTemplate(20271, SpellEngine.EFFECT_SCRIPT, 0, 2, 0, 0, 0, 30f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0);
        world.spells.catalog.putTemplate(20187, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2, 0, 15, 15, 30f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0);
        enable(owner, 20271);
        CompanionAuraMirror.watch(body, owner.companion.snapshot());
        body.auras.add(new org.tbc.world.entity.Unit.Aura(SpellEngine.SEAL_OF_RIGHTEOUSNESS, 1_800_000, 1));
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(mob.health() < 200, "companion judgement should hit the owner's target");
        int log = sink.ops.indexOf(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        assertTrue(log >= 0);
        WowBuffer damage = new WowBuffer(sink.payloads.get(log));
        damage.getPackedGuid();
        damage.getPackedGuid();
        assertEquals(20187, damage.getU32(), "the client names it after the seal");
        return owner.companion.snapshot();
    }

    @Test
    void tickWhenFortitudeReadyShouldBuffSelfAndSendAuraSlot() {
        World world = World.inMemory();
        Capture sink = new Capture();
        Player owner = ownerWithSession(sink);
        Creature body = summonCaster(owner, 500);
        enable(owner, SpellEngine.POWER_WORD_FORTITUDE);

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(body.hasAura(SpellEngine.POWER_WORD_FORTITUDE));
        assertTrue(updateFor(sink, body.guid, SpellEngine.POWER_WORD_FORTITUDE),
                "owner session missing companion aura slot");
        assertEquals(440, owner.companion.snapshot().getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void tickWhenBuffHasCastTimeShouldApplyAfterTheCastFinishes() {
        World world = World.inMemory();
        Capture sink = new Capture();
        Player owner = ownerWithSession(sink);
        Creature body = summonCaster(owner, 500);
        world.spells.catalog.putTemplate(SpellEngine.POWER_WORD_FORTITUDE, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STAT, 2, 60, 3, 3, 30f,
                1_500, 1_500, 0, 1_800_000,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 2, 0, 0);
        enable(owner, SpellEngine.POWER_WORD_FORTITUDE);
        assertEquals(1_500, world.spells.catalog.info(SpellEngine.POWER_WORD_FORTITUDE).castTimeMs());

        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.companion.isCasting());
        assertFalse(body.hasAura(SpellEngine.POWER_WORD_FORTITUDE));

        sink.clear();
        CompanionBehavior.tick(world, owner, 1_500);
        assertTrue(body.hasAura(SpellEngine.POWER_WORD_FORTITUDE));
        assertTrue(updateFor(sink, body.guid, SpellEngine.POWER_WORD_FORTITUDE));
    }

    @Test
    void summonWhenSecondariesFillBarShouldBuffSelfThenOwnerThenMate() {
        World world = World.inMemory();
        Player owner = loginOwner(world, "Owner");
        summonPriest(world, owner, "Healer", 500, true);
        summonPriest(world, owner, "Mate", 500, false);
        Creature self = owner.companions[0].worldBody();
        Creature mate = owner.companions[1].worldBody();
        fillMana(owner.companions[0], 500);
        fillMana(owner.companions[1], 500);

        CompanionBehavior.tick(world, owner, 50);
        assertTrue(self.hasAura(SpellEngine.POWER_WORD_FORTITUDE), "self first");
        assertFalse(owner.hasAura(SpellEngine.POWER_WORD_FORTITUDE));
        assertFalse(mate.hasAura(SpellEngine.POWER_WORD_FORTITUDE));

        CompanionBehavior.tick(world, owner, 1_500);
        assertTrue(owner.hasAura(SpellEngine.POWER_WORD_FORTITUDE), "owner second");
        assertFalse(mate.hasAura(SpellEngine.POWER_WORD_FORTITUDE));

        CompanionBehavior.tick(world, owner, 1_500);
        assertTrue(mate.hasAura(SpellEngine.POWER_WORD_FORTITUDE), "other companion third");
    }

    @Test
    void tickWhenManaShortShouldSkipBuffThenCastAfterPowerReturns() {
        World world = World.inMemory();
        Player owner = loginOwner(world, "Owner");
        summonPriest(world, owner, "Healer", 10, true);
        Creature self = owner.companion.worldBody();

        CompanionBehavior.tick(world, owner, 50);
        assertFalse(self.hasAura(SpellEngine.POWER_WORD_FORTITUDE), "not enough mana");

        fillMana(owner.companion, 500);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(self.hasAura(SpellEngine.POWER_WORD_FORTITUDE), "buff after mana returns");
    }

    @Test
    void castWhenImmolateHitsShouldShowTheBurnDebuff() {
        World world = World.inMemory();
        Capture sink = new Capture();
        Player owner = ownerWithSession(sink);
        Creature body = summonCaster(owner, 500);
        int immolate = HeroClassUnlock.SPELL_IMMOLATE;
        world.spells.catalog.putTemplate(immolate, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2, 25, 20, 20, 30f,
                0, 1_500, 0, 15_000,
                SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 8, 8,
                0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, 3_000, 0);
        Creature prey = new Creature();
        prey.guid = 20;
        prey.mapId = 0;
        prey.relocate(2f, 0f, 0f, 0f);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        prey.setHealth(200);
        world.map(0, 0).add(owner);
        world.map(0, 0).add(prey);
        SpellInfo sp = world.spells.catalog.info(immolate);
        assertTrue(CompanionCasting.tryAutoCast(world, owner, body, prey,
                new CompanionSpellChoice.AutoCastChoice(immolate, sp, true)));
        assertTrue(prey.hasAura(immolate));
        assertEquals(immolate, prey.getInt(UpdateFields.UNIT_FIELD_AURA + AuraSlots.slotOf(prey, immolate)));
        assertTrue(updateFor(sink, prey.guid, immolate), "owner session missing immolate debuff");
    }

    private static Player loginOwner(World world, String name) {
        Capture sink = new Capture();
        Account acc = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
        WorldSession session = new WorldSession(sink, acc.id());
        session.injectAccount(acc);
        Player created = world.characters.create(acc.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer login = new WowBuffer(8);
        login.putU64(created.guid);
        session.handle(world, Opcodes.CMSG_PLAYER_LOGIN, login.array());
        return session.player();
    }

    private static void summonPriest(World world, Player owner, String name, int mana, boolean fortitude) {
        Player alt = world.characters.create(owner.accountId, name, 1, Player.CLASS_PRIEST, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.actionButtons[0] = CreateSecondaries.SPELL_APPRENTICE_COOKING;
        alt.actionButtons[1] = CreateSecondaries.SPELL_BASIC_CAMPFIRE;
        alt.actionButtons[2] = CreateSecondaries.SPELL_APPRENTICE_FIRST_AID;
        alt.actionButtons[3] = CreateSecondaries.SPELL_LINEN_BANDAGE;
        if (fortitude) {
            alt.spells.add(SpellEngine.POWER_WORD_FORTITUDE);
            alt.actionButtons[4] = SpellEngine.POWER_WORD_FORTITUDE;
        }
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, name));
        fillMana(owner.companion, mana);
    }

    private static void fillMana(Companion companion, int mana) {
        companion.snapshot().setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
        companion.snapshot().setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        Creature body = companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
    }

    private static Player ownerWithSession(Capture sink) {
        Player owner = new Player();
        owner.guid = 1;
        owner.mapId = 0;
        owner.session = new WorldSession(sink, 1);
        owner.relocate(0f, 0f, 0f, 0f);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        owner.setHealth(100);
        return owner;
    }

    private static Creature summonCaster(Player owner, int mana) {
        Player snap = new Player();
        snap.guid = 1_010;
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        Pet pet = new Pet();
        pet.guid = 10;
        pet.alive = true;
        Creature body = new Creature();
        body.guid = 10;
        body.mapId = 0;
        body.pet = true;
        body.playerControlledPet = true;
        body.relocate(1f, 0f, 0f, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, owner.guid);
        Companion companion = new Companion(snap.guid, snap, pet);
        companion.setWorldBody(body);
        pet.bindBody(body);
        owner.companions[0] = companion;
        owner.companion = companion;
        owner.pet = pet;
        return body;
    }

    private static void enable(Player owner, int spellId) {
        owner.pet.spells.add(spellId);
        owner.pet.actionBar[PetHandlerBar.SPELL_SLOT_START] =
                spellId | (PetHandler.ACT_ENABLED << 24);
    }

    private static boolean updateFor(Capture sink, long guid, int spellId) {
        byte[] packed = packedGuid(guid);
        for (int i = 0; i < sink.ops.size(); i++) {
            byte[] raw = updatePayload(sink.ops.get(i), sink.payloads.get(i));
            if (raw != null && indexOf(raw, packed) >= 0 && containsLe32(raw, spellId)) {
                return true;
            }
        }
        return false;
    }

    private static byte[] updatePayload(int opcode, byte[] payload) {
        if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
            return payload;
        }
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT || payload == null || payload.length < 4) {
            return null;
        }
        int size = (payload[0] & 0xFF) | ((payload[1] & 0xFF) << 8)
                | ((payload[2] & 0xFF) << 16) | ((payload[3] & 0xFF) << 24);
        if (size <= 0 || size > 1_000_000) {
            return null;
        }
        try {
            Inflater inflater = new Inflater();
            inflater.setInput(payload, 4, payload.length - 4);
            byte[] out = new byte[size];
            inflater.inflate(out);
            inflater.end();
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] packedGuid(long guid) {
        int mask = 0;
        int n = 0;
        byte[] bytes = new byte[8];
        for (int i = 0; i < 8; i++) {
            int b = (int) ((guid >>> (8 * i)) & 0xFF);
            if (b != 0) {
                mask |= 1 << i;
                bytes[n++] = (byte) b;
            }
        }
        byte[] packed = new byte[n + 1];
        packed[0] = (byte) mask;
        System.arraycopy(bytes, 0, packed, 1, n);
        return packed;
    }

    private static boolean containsLe32(byte[] data, int value) {
        if (data == null) {
            return false;
        }
        for (int i = 0; i + 3 < data.length; i++) {
            int v = (data[i] & 0xFF)
                    | ((data[i + 1] & 0xFF) << 8)
                    | ((data[i + 2] & 0xFF) << 16)
                    | ((data[i + 3] & 0xFF) << 24);
            if (v == value) {
                return true;
            }
        }
        return false;
    }

    private static int indexOf(byte[] data, byte[] needle) {
        if (data == null || needle.length == 0 || data.length < needle.length) {
            return -1;
        }
        for (int i = 0; i <= data.length - needle.length; i++) {
            boolean match = true;
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return i;
            }
        }
        return -1;
    }

    private static final class Capture implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();

        void clear() {
            ops.clear();
            payloads.clear();
        }

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload);
        }

        @Override
        public void close() {
        }
    }
}
