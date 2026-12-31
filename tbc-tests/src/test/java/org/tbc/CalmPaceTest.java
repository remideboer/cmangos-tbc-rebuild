package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.entity.KeepingStep;
import org.tbc.world.entity.Speeds;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.CalmPace;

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
        CalmPace.speed(CALM);
    }

    @AfterEach
    void settingsBack() {
        Deviation.reset();
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
        CalmPace.walk(Speeds.BASE_WALK_SPEED);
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

    /** TP-SL34-1036: a chosen speed reaches the client once, and a fight does not change it. */
    @Test
    void aFightDoesNotChangeTheSpeed() {
        run(100);
        assertEquals(CALM, told(), 0.001f);
        client.clear();
        p.inCombat = true;
        run(1_000);
        p.inCombat = false;
        run(1_000);
        assertEquals(CALM, p.runSpeed(), 0.001f);
        assertFalse(client.saw(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), "nothing to tell while nothing changes");
    }

    /** TP-SL34-1186: without a chosen speed a character runs as in 2.4.3, and its client hears nothing, in a fight either. */
    @Test
    void byDefaultARunIsANormalRun(@TempDir Path dir) throws Exception {
        configure(dir, "");
        client.clear();
        p.inCombat = true;
        run(1_000);
        p.inCombat = false;
        run(1_000);
        assertEquals(7f, p.runSpeed(), 0.001f);
        assertFalse(client.saw(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE));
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
        AuraRemoval.unapply(world.spells, p, CHEETAH);
        AuraRemoval.unapply(world.spells, p, BOOTS);
        aura(DAZED, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50);
        assertEquals(CALM / 2, p.runSpeed(), 0.001f);
        AuraRemoval.unapply(world.spells, p, DAZED);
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
        assertEquals(7f, chosen(dir, "fast"), 0.001f, "no number");
    }

    private float chosen(Path dir, String value) throws Exception {
        configure(dir, "CalmPace.Speed = " + value);
        return p.runSpeed();
    }

    private void configure(Path dir, String line) throws Exception {
        Path file = dir.resolve("mangosd.conf");
        Files.writeString(file, line + "\n");
        CalmPace.configure(Conf.load(file, null));
        run(100);
    }

    /** TP-SL34-1039: the block that creates a character has its real speeds, also for itself after a loading screen. */
    @Test
    void aLoadingScreenDoesNotBringTheFullSpeedBack() {
        run(100);
        WowBuffer b = speeds();
        assertEquals(UpdateBuilder.WALK * CALM / 7, b.getFloat(), 0.001f, "in proportion, so that it looks like a run");
        assertEquals(CALM, b.getFloat(), 0.001f);
    }

    /** The create block of the character, from its speeds on. */
    private WowBuffer speeds() {
        WowBuffer b = new WowBuffer(UpdateBuilder.createUnit(p, true, 0));
        b.getU32();
        b.getU8();
        b.getU8();
        b.getPackedGuid();
        b.skip(2);
        MovementInfo.readC2s(b);
        return b;
    }

    /** TP-SL34-1040: others see the character move at the speed that its client confirmed. */
    @Test
    void anotherPlayerGetsTheSpeedToo() {
        assertWatcherSees(Opcodes.CMSG_FORCE_RUN_SPEED_CHANGE_ACK, Opcodes.SMSG_SPLINE_SET_RUN_SPEED, CALM);
    }

    private void assertWatcherSees(int confirmed, int shown, float speed) {
        assertSees(watcher(), confirmed, shown, speed);
    }

    private WowClientDouble watcher() {
        WowClientDouble other = enter(new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"), "Watcher", 1);
        other.session().player().relocate(p.x + 2, p.y, p.z, 0);
        run(100);
        return other;
    }

    private void assertSees(WowClientDouble other, int confirmed, int shown, float speed) {
        other.clear();
        WowBuffer ack = new WowBuffer(64);
        ack.putU64(p.guid);
        ack.putU32(0);
        MovementInfo m = new MovementInfo();
        m.moveFlags = p.movement.moveFlags;
        m.x = p.x;
        m.y = p.y;
        m.z = p.z;
        m.write(ack, false, p.guid, 0);
        ack.putFloat(speed);
        client.handle(world, confirmed, ack.array());
        assertTrue(other.saw(shown));
        WowBuffer b = new WowBuffer(other.payload(shown));
        assertEquals(p.guid, b.getPackedGuid());
        assertEquals(speed, b.getFloat(), 0.001f);
    }

    /** TP-SL34-1120: by default nobody hears of a walking speed; a chosen one reaches the client once, also in a fight. */
    @Test
    void theWalkingSpeedCanBeChosen(@TempDir Path dir) throws Exception {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
        client.clear();
        run(1_000);
        assertFalse(client.saw(Opcodes.SMSG_FORCE_WALK_SPEED_CHANGE), "2.5 is what the client has");
        Deviation.CALM_PACE.set(false);
        Deviation.RUN_IN_COMBAT.set(false);
        walks(true);
        configure(dir, "CalmPace.WalkSpeed = 3.5");
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_FORCE_WALK_SPEED_CHANGE));
        assertEquals(p.guid, b.getPackedGuid());
        b.getU32();
        assertEquals(3.5f, b.getFloat(), 0.001f, "no byte before the speed, as there is for a run");
        assertEquals(0, b.remaining());
        client.clear();
        p.inCombat = true;
        run(1_000);
        assertFalse(client.saw(Opcodes.SMSG_FORCE_WALK_SPEED_CHANGE));
    }

    /** TP-SL34-1121: from 1 to 4.5, so that a walk is never faster than a run; what is no number counts as 2.5. */
    @Test
    void theWalkingSpeedHasLimits(@TempDir Path dir) throws Exception {
        assertEquals(1f, walking(dir, "0"), 0.001f);
        assertEquals(4.5f, walking(dir, "9"), 0.001f);
        assertEquals(2.5f, walking(dir, "slow"), 0.001f);
        assertEquals(2.5f, walking(dir, "NaN"), 0.001f);
    }

    private void walks(boolean walks) {
        p.movement.moveFlags = walks ? MovementInfo.MOVEFLAG_WALK_MODE : 0;
    }

    /** What the client shows for this speed on the ground: Wow.exe 006068c0. */
    private boolean showsARun(float speed) {
        return speed > 2 * speeds().getFloat();
    }

    /** TP-SL34-1300: a fast walk does not turn a run into a walk: the client has the fast walking speed only in walk mode. */
    @Test
    void aRunLooksLikeARunWithAFastWalk() {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
        CalmPace.walk(4.5f);
        run(100);
        assertTrue(showsARun(p.runSpeed()));
        client.clear();
        walks(true);
        run(100);
        assertEquals(4.5f, toldWalk(), 0.001f);
        assertFalse(showsARun(p.speeds.walkSpeed()));
        client.clear();
        walks(false);
        run(100);
        assertEquals(2.5f, toldWalk(), 0.001f, "the client chooses the animation again when it hears this");
        assertTrue(showsARun(p.runSpeed()));
    }

    /** TP-SL34-1300: the character goes as fast as before: 4.5 and 7, slowed, on a mount and when a fight makes it run. */
    @Test
    void theSpeedsThemselvesStayAsTheyWere() {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
        CalmPace.walk(4.5f);
        assertGoes(4.5f, 7f);
        aura(DAZED, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50);
        assertGoes(3.5f, 3.5f);
        AuraRemoval.unapply(world.spells, p, DAZED);
        p.mount(100, true);
        assertGoes(4.5f, 7f);
        p.mount(0, false);
        walks(true);
        run(100);
        p.inCombat = true;
        run(100);
        assertEquals(7f, KeepingStep.pace(p), 0.001f, "it runs in the fight");
        assertTrue(showsARun(7f));
        p.inCombat = false;
        run(100);
        assertEquals(4.5f, KeepingStep.pace(p), 0.001f, "and walks after it");
        assertFalse(showsARun(4.5f));
    }

    private void assertGoes(float walking, float running) {
        walks(true);
        run(100);
        assertEquals(walking, KeepingStep.pace(p), 0.001f);
        walks(false);
        run(100);
        assertEquals(running, KeepingStep.pace(p), 0.001f);
    }

    /** TP-SL34-1300: other players see the run at 7 as a run and the walk at 4.5 as a walk, at those speeds. */
    @Test
    void othersSeeTheSameRunAndWalk() {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
        CalmPace.walk(4.5f);
        WowClientDouble other = watcher();
        for (int time = 0; time < 2; time++) {
            walks(true);
            run(100);
            assertSees(other, Opcodes.CMSG_FORCE_WALK_SPEED_CHANGE_ACK, Opcodes.SMSG_SPLINE_SET_WALK_SPEED, 4.5f);
            walks(false);
            run(100);
            assertSees(other, Opcodes.CMSG_FORCE_WALK_SPEED_CHANGE_ACK, Opcodes.SMSG_SPLINE_SET_WALK_SPEED, 2.5f);
        }
        WowBuffer whenItComesIntoView = speeds();
        assertEquals(2.5f, whenItComesIntoView.getFloat(), 0.001f);
        assertEquals(7f, whenItComesIntoView.getFloat(), 0.001f);
    }

    private float toldWalk() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_FORCE_WALK_SPEED_CHANGE));
        assertEquals(p.guid, b.getPackedGuid());
        b.getU32();
        return b.getFloat();
    }

    /** TP-SL34-1301: a slower run that was chosen looks like a run too; one that something slows by half walks, as in 2.4.3. */
    @Test
    void aSlowerRunLooksLikeARunToo() {
        for (float chosen : new float[] {4.5f, 4.75f, 5f, 7f}) {
            CalmPace.speed(chosen);
            run(100);
            assertTrue(showsARun(p.runSpeed()), "at " + chosen);
        }
        aura(DAZED, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50);
        run(100);
        assertFalse(showsARun(p.runSpeed()));
    }

    private float walking(Path dir, String value) throws Exception {
        walks(true);
        configure(dir, "CalmPace.WalkSpeed = " + value);
        return p.speeds.walkSpeed();
    }

    /** TP-SL34-1122: walking is no way out of a slow. */
    @Test
    void aSlowHoldsAFastWalkerToo() {
        CalmPace.walk(4.5f);
        walks(true);
        aura(DAZED, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -40);
        run(100);
        assertEquals(CALM * 0.6f, p.speeds.walkSpeed(), 0.001f);
        AuraRemoval.unapply(world.spells, p, DAZED);
        run(100);
        assertEquals(4.5f, p.speeds.walkSpeed(), 0.001f);
    }

    /** TP-SL34-1123: after a loading screen, and for others that see the character walk. */
    @Test
    void theWalkingSpeedIsInTheCreateBlockAndForOthers() {
        CalmPace.walk(3.5f);
        walks(true);
        run(100);
        assertEquals(3.5f, speeds().getFloat(), 0.001f);
        assertWatcherSees(Opcodes.CMSG_FORCE_WALK_SPEED_CHANGE_ACK, Opcodes.SMSG_SPLINE_SET_WALK_SPEED, 3.5f);
    }
}
