package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-350 — SPELL_AURA_MOD_POSSESS_PET (128). Eyes of the Beast 1002.
 * CMaNGOS HandleModPossessPet → TakePossessOf only when target IsPet(); own pet
 * keeps existing bar (no PossessSpellInitialize).
 */
class AuraEngineModPossessPetTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final SpellInfo EYES = new SpellInfo(
            1002, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_POSSESS_PET, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenModPossessPetOnOwnPetShouldFlagAndControlWithoutRewritingBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Hunter");
        Player caster = sink.session.player();
        long petGuid = 0xF140000000001002L;
        Pet pet = new Pet();
        pet.guid = petGuid;
        pet.petType = Pet.HUNTER_PET;
        caster.pet = pet;
        Creature body = new Creature();
        body.guid = petGuid;
        body.pet = true;
        body.setHealth(100);
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_POSSESS_PET));

        eng.apply(caster, body, EYES);

        assertTrue(body.hasAura(1002));
        assertEquals(Unit.UNIT_FLAG_POSSESSED,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(petGuid, caster.charms.charmGuid());
        WowBuffer ctrl = new WowBuffer(sink.last.get(Opcodes.SMSG_CLIENT_CONTROL_UPDATE));
        assertEquals(petGuid, ctrl.getPackedGuid());
        assertEquals(1, ctrl.getU8());
        assertFalse(sink.last.containsKey(Opcodes.SMSG_PET_SPELLS),
                "own-pet possess must not rewrite the pet action bar");
    }

    @Test
    void unapplyWhenModPossessPetShouldClearFlagAndRevokeControl() {
        World world = World.inMemory();
        Sink sink = login(world, "Hunter");
        Player caster = sink.session.player();
        long petGuid = 0xF140000000001003L;
        Pet pet = new Pet();
        pet.guid = petGuid;
        caster.pet = pet;
        Creature body = new Creature();
        body.guid = petGuid;
        body.pet = true;
        body.setHealth(100);
        SpellEngine eng = new SpellEngine();
        eng.apply(caster, body, EYES);
        sink.last.clear();

        eng.auras().unapply(caster, body, EYES);

        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(0L, caster.charms.charmGuid());
        WowBuffer ctrl = new WowBuffer(sink.last.get(Opcodes.SMSG_CLIENT_CONTROL_UPDATE));
        assertEquals(petGuid, ctrl.getPackedGuid());
        assertEquals(0, ctrl.getU8());
    }

    @Test
    void applyWhenNonPetOrSelfOrDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature npc = new Creature();
        npc.guid = 2L;
        npc.pet = false;
        npc.setHealth(100);
        eng.apply(caster, npc, EYES);
        assertEquals(0, npc.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(0L, caster.charms.charmGuid());

        Creature deadPet = new Creature();
        deadPet.guid = 3L;
        deadPet.pet = true;
        deadPet.setHealth(0);
        eng.apply(caster, deadPet, EYES);
        assertEquals(0L, caster.charms.charmGuid());

        Creature other = new Creature();
        other.guid = 4L;
        other.pet = true;
        other.setHealth(100);
        eng.apply(new Creature(), other, EYES);
        assertEquals(0, other.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);

        eng.auras().apply(null, other, EYES);
        eng.auras().unapply(null, other, EYES);
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 3, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
