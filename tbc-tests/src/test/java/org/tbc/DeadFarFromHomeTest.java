package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.zip.InflaterInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-123: an enemy that died away from its spawn, on patrol or lured, is back there after its respawn time. */
class DeadFarFromHomeTest extends NpcScriptFixture {
    private static final int RESPAWN_MS = 180_000;
    private static final float HOME = 3f;
    private float start;

    @BeforeEach
    void playerInTheWorld() {
        world.addSession(client.session());
        start = p.x;
    }

    @ParameterizedTest
    @ValueSource(floats = {40, 150, 400})
    @DisplayName("TP-SL34-1361: the player stays until the corpse is gone, then finds the enemy at its spawn")
    void afterTheCorpseIsGone(float away) {
        Creature c = fallen(away);
        run(RESPAWN_MS + 1_000);
        walkTo(0);
        run(2_000);
        assertBack(c);
    }

    /** The corpse is 80 yards from the spawn, and the player stands on the other side of it. */
    @ParameterizedTest
    @ValueSource(floats = {80, 150, 400})
    @DisplayName("TP-SL34-1362: the player leaves the corpse at once; the enemy is back in time, not earlier")
    void nobodyNearTheCorpse(float away) {
        Creature c = fallen(away);
        walkTo(-60);
        client.clear();
        run(RESPAWN_MS - 5_000);
        assertFalse(c.alive(), "too early");
        assertFalse(client.session().hasSeen(c.guid));
        run(6_000);
        assertBack(c);
        assertEquals(1, created(c), "it appears once, in front of the player");
    }

    @Test
    @DisplayName("TP-SL34-1362: also when the player was on another map in the meantime")
    void nobodyOnTheMap() {
        Creature c = fallen(400);
        map.remove(p);
        run(RESPAWN_MS * 3);
        assertFalse(c.alive(), "a map without players stands still");
        map.add(p);
        walkTo(0);
        run(2_000);
        assertBack(c);
    }

    @Test
    @DisplayName("TP-SL34-1363: back at its spawn it fights and dies as before, and comes back again")
    void aSecondTime() {
        Creature c = fallen(150);
        walkTo(0);
        run(RESPAWN_MS + 2_000);
        assertBack(c);
        kill(c);
        run(RESPAWN_MS + 2_000);
        assertBack(c);
    }

    @Test
    @DisplayName("TP-SL34-1363: a living enemy far from everybody stands still, as before")
    void theLivingWait() {
        Creature c = npc(MONSTER, HOME);
        move(c, 400);
        assertFalse(map.creaturesNearPlayers(90).contains(c));
        kill(c);
        assertTrue(map.creaturesNearPlayers(90).contains(c));
        c.respawnAtMs = 0;
        assertFalse(map.creaturesNearPlayers(90).contains(c), "one that does not come back costs nothing");
        c.respawnAtMs = world.nowMs();
        map.remove(c);
        assertFalse(map.creaturesNearPlayers(90).contains(c));
    }

    /** It walked {@code away} yards from its spawn with the player beside it, and died there. */
    private Creature fallen(float away) {
        Creature c = npc(MONSTER, HOME);
        move(c, away);
        walkTo(away);
        kill(c);
        run(1_000);
        return c;
    }

    private void kill(Creature c) {
        c.respawnDelayMs = RESPAWN_MS;
        c.setHealth(0);
        world.combat.creatureDied(c, p, world.nowMs(), EventAi.NOOP);
    }

    private void move(Creature c, float away) {
        float x = c.x;
        c.relocate(c.spawnX + away, c.y, c.z, c.o);
        map.reindex(c, x, c.y);
    }

    private void walkTo(float east) {
        float x = p.x;
        p.relocate(start + east, p.y, p.z, p.o);
        map.reindex(p, x, p.y);
    }

    private void assertBack(Creature c) {
        assertTrue(c.alive(), "it lives");
        assertEquals(c.maxHealth(), c.health());
        assertEquals(start + HOME, c.x, 0.1, "at its spawn");
        assertTrue(client.session().hasSeen(c.guid), "the client has it");
        assertTrue(map.creaturesNear(p, 90).contains(c), "and spells and blows find it");
    }

    /** How often the client was told to draw the creature. */
    private long created(Creature c) {
        return java.util.stream.IntStream.range(0, client.opcodes.size())
                .mapToObj(i -> update(client.opcodes.get(i), client.payloads.get(i))).filter(Objects::nonNull)
                .map(WowBuffer::new).filter(b -> {
                    b.getU32();
                    b.getU8();
                    int type = b.getU8();
                    return (type == UpdateBuilder.UPDATETYPE_CREATE_OBJECT || type == UpdateBuilder.UPDATETYPE_CREATE_OBJECT2)
                            && b.getPackedGuid() == c.guid;
                }).count();
    }

    private static byte[] update(int opcode, byte[] payload) {
        if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
            return payload;
        }
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
            return null;
        }
        try (var in = new InflaterInputStream(new ByteArrayInputStream(payload, 4, payload.length - 4))) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
