package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-348 — SPELL_AURA_MOD_POSSESS (2). Mind Control 605.
 * CMaNGOS HandleModPossess → TakePossessOf / Uncharm:
 * UNIT_FLAG_POSSESSED, SMSG_CLIENT_CONTROL_UPDATE, possess SMSG_PET_SPELLS.
 */
class AuraEngineModPossessTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    /** Mind Control 605 — APPLY_AURA aura 2. */
    private static final SpellInfo MIND_CONTROL = new SpellInfo(
            605, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_POSSESS, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenModPossessOnCreatureShouldFlagAndSendClientControlAndPetBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Caster");
        Player caster = sink.session.player();
        Creature target = new Creature();
        target.guid = 0xF130000000000605L;
        target.setHealth(100);
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_POSSESS));

        eng.apply(caster, target, MIND_CONTROL);

        assertTrue(target.hasAura(605));
        assertEquals(Unit.UNIT_FLAG_POSSESSED,
                target.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(target.guid, caster.charms.charmGuid());
        WowBuffer ctrl = new WowBuffer(sink.last.get(Opcodes.SMSG_CLIENT_CONTROL_UPDATE));
        assertEquals(target.guid, ctrl.getPackedGuid());
        assertEquals(1, ctrl.getU8());
        assertEquals(0, ctrl.remaining());
        WowBuffer bar = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(target.guid, bar.getU64());
        assertEquals(0, bar.getU32()); // time
        assertEquals(0, bar.getU32()); // possess: react/command packed 0
        for (int i = 0; i < 10; i++) {
            assertEquals(0, bar.getU32());
        }
        assertEquals(0, bar.getU8()); // spellCount
        assertEquals(0, bar.getU8()); // cdCount
        assertEquals(0, bar.remaining());
    }

    @Test
    void unapplyWhenModPossessShouldClearFlagAndRevokeControl() {
        World world = World.inMemory();
        Sink sink = login(world, "Caster");
        Player caster = sink.session.player();
        Creature target = new Creature();
        target.guid = 0xF130000000000606L;
        target.setHealth(100);
        SpellEngine eng = new SpellEngine();
        eng.apply(caster, target, MIND_CONTROL);
        sink.last.clear();

        eng.auras().unapply(caster, target, MIND_CONTROL);

        assertEquals(0, target.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(0L, caster.charms.charmGuid());
        WowBuffer ctrl = new WowBuffer(sink.last.get(Opcodes.SMSG_CLIENT_CONTROL_UPDATE));
        assertEquals(target.guid, ctrl.getPackedGuid());
        assertEquals(0, ctrl.getU8());
        WowBuffer hide = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(0L, hide.getU64());
    }

    @Test
    void applyWhenSelfOrNonPlayerCasterOrDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player self = new Player();
        self.guid = 1L;
        self.setHealth(100);
        eng.apply(self, self, MIND_CONTROL);
        assertEquals(0, self.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(0L, self.charms.charmGuid());

        Creature mob = new Creature();
        mob.guid = 2L;
        mob.setHealth(100);
        Creature other = new Creature();
        other.guid = 3L;
        other.setHealth(100);
        eng.apply(mob, other, MIND_CONTROL);
        assertEquals(0, other.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);

        Creature dead = new Creature();
        dead.guid = 4L;
        dead.setHealth(0);
        Player caster = new Player();
        caster.guid = 5L;
        caster.setHealth(100);
        eng.apply(caster, dead, MIND_CONTROL);
        assertEquals(0, dead.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);

        Creature orphan = new Creature();
        orphan.guid = 6L;
        orphan.setHealth(100);
        eng.auras().apply(null, orphan, MIND_CONTROL);
        assertEquals(0, orphan.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        eng.auras().unapply(null, orphan, MIND_CONTROL);
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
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
