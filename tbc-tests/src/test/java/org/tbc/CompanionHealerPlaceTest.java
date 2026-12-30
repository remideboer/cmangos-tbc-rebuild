package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-92: a healer keeps out of the blows. docs/features/companion-healer-stands-back.md. */
class CompanionHealerPlaceTest extends NpcScriptFixture {
    private static final int HEAL = 75_151;
    private static final int SMITE = 75_152;
    private static final int JAB = 75_153;
    private static final int POWER = 100_000;
    private static final int FULL = 20_000;
    private static final int COMMAND_FOLLOW = 1;
    private static final float OUT_OF_THE_BLOWS = 10f;

    private Creature boss;

    @BeforeEach
    void spells() {
        world.addSession(client.session());
        template(HEAL, SpellEngine.EFFECT_HEAL, 1_000, 40f, 1_500);
        template(SMITE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 5, 30f, 1_500);
        template(JAB, SpellEngine.EFFECT_SCHOOL_DAMAGE, 5, 30f, 0);
    }

    @Test
    @DisplayName("TP-SL34-1154: the player attacks from afar, and the healers do not follow into the blows")
    void healersDoNotRunAlong() {
        boss(30f);
        List<Companion> healers = List.of(summon("Helpera", HEAL), summon("Helperb", HEAL), summon("Helperc", HEAL));
        attackAndWalkUp();
        run(4_000);
        for (int s = 0; s < 20; s++) {
            hurt(p, FULL / 2);
            run(1_000);
            healers.forEach(c -> assertTrue(away(c) > OUT_OF_THE_BLOWS, "it stands at " + away(c)));
        }
        healers.forEach(c -> {
            assertFalse(swings(c), "it does not swing");
            assertTrue(casts(c.worldBody(), HEAL) > 0, "it heals");
            assertTrue(c.worldBody().inCombat);
        });
    }

    @Test
    @DisplayName("TP-SL34-1155: a healer beside the enemy steps back, to where it can still heal")
    void whoStandsTooCloseStepsBack() {
        boss(6f);
        Companion healer = summon("Helpera", HEAL);
        healer.worldBody().relocate(boss.x - 4f, boss.y, boss.z, 0f);
        attackAndWalkUp();
        run(5_000);
        assertTrue(away(healer) > 12f, "at " + away(healer));
        hurt(p, FULL / 2);
        int before = p.health();
        run(2_500);
        assertTrue(p.health() > before);
    }

    @Test
    @DisplayName("TP-SL34-1155: it does not step back into the next group of enemies")
    void whoSleepsIsLeftAlone() {
        boss(6f);
        Companion healer = summon("Helpera", HEAL);
        healer.worldBody().relocate(boss.x - 4f, boss.y, boss.z, 0f);
        Creature asleep = npc(MONSTER, -24f);
        attackAndWalkUp();
        run(5_000);
        assertTrue(away(healer) > OUT_OF_THE_BLOWS);
        assertTrue(healer.worldBody().distance2d(asleep) >= 20f, "at " + healer.worldBody().distance2d(asleep));
        assertFalse(asleep.inCombat);
    }

    @Test
    @DisplayName("TP-SL34-1155: a healer that is hit itself stays and heals")
    void whoIsHitStays() {
        boss(6f);
        Companion healer = summon("Helpera", HEAL);
        Creature body = healer.worldBody();
        body.relocate(boss.x - 4f, boss.y, boss.z, 0f);
        attackAndWalkUp();
        run(3_000);
        float x = body.x;
        for (int i = 0; i < 20; i++) {
            boss.victim = body.guid;
            run(100);
        }
        assertEquals(x, body.x, 0.01f);
    }

    @Test
    @DisplayName("TP-SL34-1155: a healer whose friends fight far away comes within reach of them")
    void itComesWithinReach() {
        boss(70f);
        Companion healer = summon("Helpera", HEAL);
        attackAndWalkUp();
        run(12_000);
        double toFriend = healer.worldBody().distance2d(p);
        assertTrue(toFriend <= 36f && away(healer) > OUT_OF_THE_BLOWS, "at " + toFriend);
    }

    @Test
    @DisplayName("TP-SL34-1155: it stays with the friend that most enemies hit, not with the one that its enemy hits")
    void itStaysWithWhoeverTakesMostBlows() {
        boss(30f);
        Companion healer = summon("Helpera", HEAL);
        Creature fighter = summon("Helperb").worldBody();
        List<Creature> others = List.of(npc(MONSTER, 38f), npc(MONSTER, 39f));
        attackAndWalkUp();
        run(3_000);
        // The fighter was thrown far to the south: near the one is out of reach of the other.
        for (int i = 0; i < 100; i++) {
            boss.relocate(p.x + 3f, p.y, p.z, 0f);
            fighter.relocate(p.x, p.y - 80f, p.z, 0f);
            boss.victim = fighter.guid;
            others.forEach(c -> world.engage(c, p));
            others.forEach(c -> c.victim = p.guid);
            run(100);
        }
        assertTrue(healer.worldBody().distance2d(p) <= 36f, "at " + healer.worldBody().distance2d(p));
    }

    @Test
    @DisplayName("TP-SL34-1156: an order to attack sends a healer in, until Follow")
    void anOrderToAttackCounts() {
        boss(20f);
        Companion healer = summon("Helpera", HEAL);
        attackAndWalkUp();
        run(3_000);
        assertFalse(swings(healer));
        command(healer, PetHandler.COMMAND_ATTACK);
        run(6_000);
        assertTrue(away(healer) < 5f, "at " + away(healer));
        assertTrue(swings(healer));
        command(healer, COMMAND_FOLLOW);
        run(1_000);
        client.clear();
        run(4_000);
        assertFalse(swings(healer));
    }

    @Test
    @DisplayName("TP-SL34-1156: an ordered attack spell is cast from range, without a swing")
    void anOrderedSpellIsNoOrderToFight() {
        boss(20f);
        Companion healer = summon("Helpera", HEAL, JAB);
        healer.pet().actionBar[4] = JAB | PetHandler.ACT_DISABLED << 24;
        attackAndWalkUp();
        run(2_000);
        assertEquals(0, casts(healer.worldBody(), JAB));
        order(healer, JAB);
        run(4_000);
        assertEquals(1, casts(healer.worldBody(), JAB));
        assertTrue(away(healer) > OUT_OF_THE_BLOWS);
        assertFalse(swings(healer));
    }

    @Test
    @DisplayName("TP-SL34-1157: a healer with an attack spell casts it from range, as before")
    void aHealerWithAnAttackSpellIsTheSame() {
        boss(20f);
        Companion healer = summon("Helpera", HEAL, SMITE);
        attackAndWalkUp();
        run(6_000);
        assertTrue(casts(healer.worldBody(), SMITE) > 0);
        assertTrue(attackStarted(healer), "the client is told that it attacks");
    }

    @Test
    @DisplayName("TP-SL34-1157: in another role the same companion fights")
    void otherRolesFight() {
        boss(20f);
        Companion fighter = summon("Helpera", HEAL);
        Companion tank = summon("Helperb", HEAL);
        fighter.setRole(CompanionRole.DPS);
        tank.setRole(CompanionRole.TANK);
        attackAndWalkUp();
        run(8_000);
        assertTrue(swings(fighter));
        assertTrue(swings(tank));
    }

    private void boss(float away) {
        boss = npc(MONSTER, away);
        boss.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        boss.setHealth(1_000_000);
    }

    /** Attack from where the player stands, as with key 1, and then the walk to the enemy. */
    private void attackAndWalkUp() {
        hurt(p, FULL);
        client.clear();
        hit(boss);
        run(500);
        float to = boss.x - 3f;
        while (p.x < to) {
            client.heartbeat(world, Math.min(to, p.x + 0.7f), p.y, p.z, 0f);
            run(100);
        }
        world.engage(boss, p);
        // A tank that keeps the enemy, however much the healers heal.
        boss.threatManager.add(p, 10_000_000f);
    }

    private double away(Companion c) {
        return c.worldBody().distance2d(boss);
    }

    private boolean swings(Companion c) {
        return attackStarted(c) || packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().anyMatch(b -> {
            WowBuffer in = new WowBuffer(b);
            in.getU32();
            return in.getPackedGuid() == c.worldBody().guid;
        });
    }

    private boolean attackStarted(Companion c) {
        return packets(Opcodes.SMSG_ATTACKSTART).stream().anyMatch(b -> new WowBuffer(b).getU64() == c.worldBody().guid);
    }

    private void command(Companion c, int command) {
        action(c, command | 7 << 24, boss.guid);
    }

    private void order(Companion c, int spell) {
        action(c, spell | PetHandler.ACT_ENABLED << 24, boss.guid);
    }

    private void action(Companion c, int packed, long target) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(c.worldBody().guid);
        b.putU32(packed);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private static void hurt(Unit unit, int now) {
        unit.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        unit.setHealth(now);
    }

    private Companion summon(String name, int... spells) {
        Player alt = world.characters.create(ACC.id(), name, 1, Player.CLASS_PRIEST, 0, 1, 1, 1, 1, 0, world.objectMgr);
        for (int i = 0; i < spells.length; i++) {
            alt.spells.add(spells[i]);
            alt.actionButtons[i] = spells[i];
        }
        world.characters.save(alt);
        int slot = (int) IntStream.range(0, p.companions.length).filter(i -> p.companions[i] != null).count();
        world.companions.summon(world, p, name);
        Companion c = p.companions[slot];
        c.setRole(CompanionRole.HEALER);
        for (Unit u : new Unit[] {c.worldBody(), c.snapshot()}) {
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, POWER);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, POWER);
        }
        hurt(c.worldBody(), FULL);
        for (int i = 3; i < 7; i++) {
            int at = i - 3;
            c.pet().actionBar[i] = at < spells.length ? spells[at] | PetHandler.ACT_ENABLED << 24 : 0;
        }
        return c;
    }

    private void template(int id, int effect, int amount, float range, int castMs) {
        world.spells.catalog.putTemplate(id, effect, 0, 2, 10, amount, amount, range, castMs, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0);
    }
}
