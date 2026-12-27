package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CalmPace;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/calm-pace.md: the running speed that the client gets. */
class CalmPaceTest extends NpcScriptFixture {
    private static final int BOOTS = 960_001;
    private static final int CHEETAH = 960_002;
    private static final int DAZED = 960_003;
    private static final float CALM = 4.75f;

    @BeforeEach
    void theWorldTicksThisPlayer() {
        world.addSession(client.session());
    }

    @AfterEach
    void settingsBack() {
        Deviation.reset();
        CalmPace.speed(CalmPace.DEFAULT_SPEED);
    }

    /** What the last speed packet tells the client. */
    private float told() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE));
        assertEquals(p.guid, b.getPackedGuid());
        b.getU32();
        b.getU8();
        return b.getFloat();
    }

    private void aura(int id, int aura, int amount) {
        spell(id, SpellEngine.EFFECT_APPLY_AURA, aura, amount);
        p.spells.add(id);
        client.castSpell(world, id, 1, p.guid);
        assertTrue(p.hasAura(id));
    }

    /** TP-SL34-1036: calm out of combat, the full speed from the first step of a fight, calm again after it. */
    @Test
    void aFightBringsBackTheFullSpeed() {
        run(100);
        assertEquals(CALM, p.runSpeed(), 0.001f);
        client.clear();
        p.inCombat = true;
        run(100);
        assertEquals(7f, told(), 0.001f);
        p.inCombat = false;
        run(100);
        assertEquals(CALM, told(), 0.001f);
        client.clear();
        run(1_000);
        assertFalse(client.saw(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), "nothing to tell while nothing changes");
    }

    /** TP-SL34-1037: a mount, Aspect of the Cheetah and a ghost keep their speed; boots and a slow count from the calm one. */
    @Test
    void whatIsMadeForTravelKeepsItsSpeed() {
        run(100);
        p.mount(100, true);
        assertEquals(7f, p.runSpeed(), 0.001f, "a mount adds to the full speed");
        p.mount(0, false);
        assertEquals(CALM, p.runSpeed(), 0.001f);
        aura(BOOTS, AuraEngine.SPELL_AURA_MOD_INCREASE_SPEED, 8);
        assertEquals(CALM * 1.08f, p.runSpeed(), 0.001f);
        aura(CHEETAH, AuraEngine.SPELL_AURA_MOD_INCREASE_SPEED, 30);
        assertEquals(9.1f, p.runSpeed(), 0.001f);
        world.spells.unapplyAura(p, CHEETAH);
        world.spells.unapplyAura(p, BOOTS);
        aura(DAZED, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50);
        assertEquals(CALM / 2, p.runSpeed(), 0.001f);
        world.spells.unapplyAura(p, DAZED);
        p.setGhost(true);
        run(100);
        assertEquals(7f, p.runSpeed(), 0.001f, "the way back to the body is long enough");
    }

    /** TP-SL34-1038: with the setting off nothing is sent and the speed is that of 2.4.3; the speed can be chosen. */
    @Test
    void theSpeedCanBeChosen(@TempDir Path dir) throws Exception {
        Deviation.CALM_PACE.set(false);
        run(100);
        assertEquals(7f, p.runSpeed(), 0.001f);
        Deviation.CALM_PACE.set(true);
        assertEquals(6f, chosen(dir, "6"), 0.001f);
        assertEquals(4.5f, chosen(dir, "1"), 0.001f, "not slower than backwards");
        assertEquals(7f, chosen(dir, "20"), 0.001f);
        assertEquals(CALM, chosen(dir, "fast"), 0.001f);
    }

    private float chosen(Path dir, String value) throws Exception {
        Path file = dir.resolve("mangosd.conf");
        Files.writeString(file, "CalmPace.Speed = " + value + "\n");
        CalmPace.configure(Conf.load(file, null));
        run(100);
        return p.runSpeed();
    }

    /** TP-SL34-1039: the block that creates a character has its real speeds, also for itself after a loading screen. */
    @Test
    void aLoadingScreenDoesNotBringTheFullSpeedBack() {
        run(100);
        WowBuffer b = new WowBuffer(UpdateBuilder.createUnit(p, true, 0));
        b.getU32();
        b.getU8();
        b.getU8();
        b.getPackedGuid();
        b.skip(2);
        MovementInfo.readC2s(b);
        assertEquals(UpdateBuilder.WALK, b.getFloat(), 0.001f);
        assertEquals(CALM, b.getFloat(), 0.001f);
    }

    /** TP-SL34-1040: others see the character move at the speed that its client confirmed. */
    @Test
    void anotherPlayerGetsTheSpeedToo() {
        WowClientDouble other = enter(new World.Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"), "Watcher", 1);
        other.session().player().relocate(p.x + 2, p.y, p.z, 0);
        run(100);
        other.clear();
        WowBuffer ack = new WowBuffer(64);
        ack.putU64(p.guid);
        ack.putU32(0);
        MovementInfo m = new MovementInfo();
        m.x = p.x;
        m.y = p.y;
        m.z = p.z;
        m.write(ack, false, p.guid, 0);
        ack.putFloat(CALM);
        client.handle(world, Opcodes.CMSG_FORCE_RUN_SPEED_CHANGE_ACK, ack.array());
        assertTrue(other.saw(Opcodes.SMSG_SPLINE_SET_RUN_SPEED));
        WowBuffer b = new WowBuffer(other.payload(Opcodes.SMSG_SPLINE_SET_RUN_SPEED));
        assertEquals(p.guid, b.getPackedGuid());
        assertEquals(CALM, b.getFloat(), 0.001f);
    }
}
