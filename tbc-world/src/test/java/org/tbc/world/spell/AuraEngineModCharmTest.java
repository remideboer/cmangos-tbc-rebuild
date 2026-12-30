package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.PetHandler;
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
 * TP-SL26-349 — SPELL_AURA_MOD_CHARM (6). Enslave Demon 1098.
 * CMaNGOS HandleModCharm → TakeCharmOf / Uncharm: charmGuid + CharmSpellInitialize pet bar
 * (no UNIT_FLAG_POSSESSED / no CLIENT_CONTROL enable).
 */
class AuraEngineModCharmTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final SpellInfo ENSLAVE = new SpellInfo(
            1098, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CHARM, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenModCharmOnCreatureShouldSetCharmAndSendPetBarWithoutPossess() {
        World world = World.inMemory();
        Sink sink = login(world, "Caster");
        Player caster = sink.session.player();
        Creature target = new Creature();
        target.guid = 0xF130000000001098L;
        target.setHealth(100);
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_CHARM));

        eng.apply(caster, target, ENSLAVE);

        assertTrue(target.hasAura(1098));
        assertEquals(0, target.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_POSSESSED);
        assertEquals(target.guid, caster.charms.charmGuid());
        assertFalse(sink.last.containsKey(Opcodes.SMSG_CLIENT_CONTROL_UPDATE),
                "charm does not hand client control to the target");
        WowBuffer bar = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(target.guid, bar.getU64());
        assertEquals(0, bar.getU32());
        assertEquals(PetHandler.REACT_DEFENSIVE, bar.getU8());
        assertEquals(PetHandler.COMMAND_FOLLOW, bar.getU8());
        assertEquals(0, bar.getU16());
        for (int i = 0; i < 10; i++) {
            bar.getU32();
        }
        assertEquals(0, bar.getU8());
        assertEquals(0, bar.getU8());
        assertEquals(0, bar.remaining());
    }

    @Test
    void unapplyWhenModCharmShouldClearCharmAndHidePetBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Caster");
        Player caster = sink.session.player();
        Creature target = new Creature();
        target.guid = 0xF130000000001099L;
        target.setHealth(100);
        SpellEngine eng = new SpellEngine();
        eng.apply(caster, target, ENSLAVE);
        sink.last.clear();

        eng.auras().unapply(caster, target, ENSLAVE);

        assertEquals(0L, caster.charms.charmGuid());
        WowBuffer hide = new WowBuffer(sink.last.get(Opcodes.SMSG_PET_SPELLS));
        assertEquals(0L, hide.getU64());
    }

    @Test
    void applyWhenSelfOrNonPlayerOrDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player self = new Player();
        self.guid = 1L;
        self.setHealth(100);
        eng.apply(self, self, ENSLAVE);
        assertEquals(0L, self.charms.charmGuid());

        Creature mob = new Creature();
        mob.guid = 2L;
        mob.setHealth(100);
        Creature other = new Creature();
        other.guid = 3L;
        other.setHealth(100);
        eng.apply(mob, other, ENSLAVE);
        assertEquals(0, other.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_PLAYER_CONTROLLED);

        Creature dead = new Creature();
        dead.guid = 4L;
        dead.setHealth(0);
        Player caster = new Player();
        caster.guid = 5L;
        caster.setHealth(100);
        eng.apply(caster, dead, ENSLAVE);
        assertEquals(0L, caster.charms.charmGuid());

        Creature orphan = new Creature();
        orphan.guid = 6L;
        orphan.setHealth(100);
        eng.auras().apply(null, orphan, ENSLAVE);
        eng.auras().unapply(null, orphan, ENSLAVE);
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
