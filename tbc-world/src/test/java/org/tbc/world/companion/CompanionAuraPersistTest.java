package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.PersistedAuraRestore;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Auras on a companion body are the character's auras: they change the body while it is out,
 * and the character still has them after dismiss and login.
 */
class CompanionAuraPersistTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int BLESSING = 19740;
    private static final int FORTITUDE = SpellEngine.POWER_WORD_FORTITUDE;
    private static final int MIRROR_IMAGE = WorldSession.SPELL_MIRROR_IMAGE;
    private static final int STAT_STAMINA = 2;

    @Test
    void blessingAndFortitudeOnCompanionShouldBuffTheBodyAndSurviveRelog() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        world.tick(1);
        Creature body = owner.companion.worldBody();
        int apBefore = body.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        int staBefore = body.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_STAMINA);

        world.spells.apply(owner, body, world.spells.catalog.info(BLESSING), world.nowMs());
        world.spells.apply(owner, body, world.spells.catalog.info(FORTITUDE), world.nowMs());

        assertEquals(apBefore + 20, body.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(staBefore + 3, body.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_STAMINA));
        // aura changes mark the snapshot; the deferred save runs from the companion tick (CompanionSaves)
        CompanionSaves.flush(world, owner, world.nowMs());
        Player stored = world.characters.load(ACC.id(), owner.companion.snapshot().guid, world.objectMgr);
        Unit.Aura might = aura(stored, BLESSING);
        Unit.Aura fort = aura(stored, FORTITUDE);
        assertNotNull(might);
        assertNotNull(fort);
        assertTrue(might.durationMs() > 0);
        assertTrue(might.expireAtMs() > world.nowMs());
        assertTrue(fort.durationMs() > 0);
        assertTrue(fort.expireAtMs() > world.nowMs());
        assertTrue(stored.auras.stream().noneMatch(a -> a.spellId() == MIRROR_IMAGE));

        AuraRemoval.cancel(body, BLESSING);
        AuraRemoval.unapply(world.spells, body, BLESSING);
        CompanionSaves.flush(world, owner, world.nowMs() + CompanionSaves.MIN_INTERVAL_MS);
        stored = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        assertTrue(stored.auras.stream().noneMatch(a -> a.spellId() == BLESSING));
        assertNotNull(aura(stored, FORTITUDE));

        world.spells.apply(owner, body, world.spells.catalog.info(BLESSING), world.nowMs());
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));
        stored = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        assertNotNull(aura(stored, BLESSING));
        assertNotNull(aura(stored, FORTITUDE));

        Player loggedIn = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        int loginAp = loggedIn.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        int loginSta = loggedIn.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_STAMINA);
        PersistedAuraRestore.restore(world.spells, loggedIn, world.nowMs());
        assertEquals(loginAp + 20, loggedIn.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(loginSta + 3, loggedIn.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_STAMINA));

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature again = owner.companion.worldBody();
        assertTrue(again.hasAura(BLESSING));
        assertTrue(again.hasAura(FORTITUDE));
        assertTrue(again.auras.stream().anyMatch(a -> a.spellId() == MIRROR_IMAGE));
        assertEquals(20, again.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS) - apBefore);
        assertEquals(3, again.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_STAMINA) - staBefore);
        Player after = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        assertTrue(after.auras.stream().noneMatch(a -> a.spellId() == MIRROR_IMAGE));
    }

    private static Unit.Aura aura(Player player, int spellId) {
        for (Unit.Aura a : player.auras) {
            if (a.spellId() == spellId) {
                return a;
            }
        }
        return null;
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
