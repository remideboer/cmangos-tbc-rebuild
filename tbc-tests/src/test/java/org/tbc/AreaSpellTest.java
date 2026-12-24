package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-153 to 157: spells that reach more than one unit, as spell_template stores them. */
class AreaSpellTest extends NpcScriptFixture {
    private static final int AREA = 99_701;
    private static final int CLEAVE = 845;
    private static final int CLEAVE_LAST_RANK = 25_231;
    /** SpellTargetDefines.h. */
    private static final int ENEMY = 6;
    private static final int FOES_AT_DEST = 16;
    private static final int PARTY = 20;
    private static final int CASTER_SRC = 22;
    private static final int FOES_AT_SRC = 15;
    private static final int CONE = 24;
    private static final int CHAIN_HEAL = 45;

    /** Arcane Explosion, Frost Nova: everyone around the caster, never the caster. */
    @Test
    void aBlastAroundTheCasterHitsEveryEnemyInTheRadius() {
        Creature near = npc(MONSTER, 3f);
        Creature behind = npc(MONSTER, -8f);
        Creature far = npc(MONSTER, 30f);
        blast(20);
        int mine = p.health();

        client.castSpell(world, AREA, 1, 0);

        assertEquals(List.of(HEALTH - 20, HEALTH - 20, HEALTH), healths(near, behind, far));
        assertEquals(mine, p.health());
        assertEquals(List.of(Set.of(near.guid, behind.guid)), hits());
        assertEquals(2, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(HEALTH - 20, client.valuesField(behind.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(near.inCombat && behind.inCombat);
        assertFalse(far.inCombat);
    }

    /** Frost Nova: the root lands on the enemies, so the mage can walk away. */
    @Test
    void theRootOfABlastHoldsTheEnemiesAndNotTheCaster() {
        Creature near = npc(MONSTER, 3f);
        Creature other = npc(MONSTER, 5f);
        spell(AREA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 0);
        row(CASTER_SRC, FOES_AT_SRC, 10f, 0, 0, false);

        client.castSpell(world, AREA, 1, 0);

        assertTrue(near.rooted() && other.rooted());
        assertFalse(p.rooted());
    }

    /** An empty blast still goes off. */
    @Test
    void aBlastWithNobodyAroundHitsNobody() {
        blast(20);
        int mine = p.health();

        client.castSpell(world, AREA, 1, 0);

        assertEquals(List.of(Set.of()), hits());
        assertEquals(mine, p.health());
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT));
    }

    /** Neither a wall nor a friendly face gets hit. */
    @Test
    void aBlastSparesWhoStandsBehindAWallAndWhoIsFriendly() {
        Creature near = npc(MONSTER, 3f);
        Creature walled = npc(MONSTER, 5f);
        Creature guard = npc(p.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE), 4f);
        blast(20);
        world.spells.rules.area.sight = (x, y, z, unit) -> unit != walled;

        client.castSpell(world, AREA, 1, 0);

        assertEquals(List.of(HEALTH - 20, HEALTH, HEALTH), healths(near, walled, guard));
    }

    /** Another player is only a target in a duel, or when both are flagged. */
    @Test
    void aBlastSparesAnotherPlayerOutsidePvp() {
        Player other = enter(new World.Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Other", 1)
                .session().player();
        other.relocate(p.x + 3, p.y, p.z, 0);
        blast(20);
        int before = other.health();
        client.castSpell(world, AREA, 1, 0);
        assertEquals(before, other.health());

        p.duelOpponent = other;
        other.duelOpponent = p;
        client.castSpell(world, AREA, 2, 0);
        assertTrue(other.health() < before);
    }

    /** Whirlwind stops at four. */
    @Test
    void aLimitOfTargetsHolds() {
        List<Creature> pack = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            pack.add(npc(MONSTER, 2f + i));
        }
        spell(AREA, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        row(CASTER_SRC, FOES_AT_SRC, 10f, 0, 4, false);

        client.castSpell(world, AREA, 1, 0);

        assertEquals(4, pack.stream().filter(c -> c.health() < HEALTH).count());
        assertEquals(4, hits().getFirst().size());
    }

    /** Cone of Cold: only who stands in front. */
    @Test
    void aConeReachesOnlyTheFront() {
        Creature front = npc(MONSTER, 4f);
        Creature back = npc(MONSTER, -4f);
        p.relocate(p.x, p.y, p.z, 0f);
        spell(AREA, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        row(CONE, 0, 10f, 0, 0, false);

        client.castSpell(world, AREA, 1, 0);

        assertEquals(List.of(HEALTH - 20, HEALTH), healths(front, back));
    }

    /** Flamestrike: the spot under the cursor counts, not the caster. */
    @Test
    void aBlastOnASpotHitsWhoStandsThere() {
        Creature atCaster = npc(MONSTER, 3f);
        Creature there = npc(MONSTER, 25f);
        spell(AREA, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        row(FOES_AT_DEST, 0, 5f, 0, 0, false);

        WowBuffer cast = new WowBuffer(32);
        cast.putU32(AREA);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.DEST_LOCATION);
        cast.putFloat(p.x + 24);
        cast.putFloat(p.y);
        cast.putFloat(p.z);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());

        assertEquals(List.of(HEALTH, HEALTH - 20), healths(atCaster, there));
    }

    /** Chain Lightning: each jump goes to the nearest one left and does 70% of the last. */
    @Test
    void aChainJumpsAndLosesStrength() {
        Creature first = npc(MONSTER, 5f);
        Creature third = npc(MONSTER, 20f);
        Creature second = npc(MONSTER, 12f);
        Creature fourth = npc(MONSTER, 28f);
        Creature lonely = npc(MONSTER, -20f);
        spell(AREA, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100);
        row(ENEMY, 0, 0f, 3, 0, false);

        client.castSpell(world, AREA, 1, first.guid);

        assertEquals(List.of(HEALTH - 100, HEALTH - 70, HEALTH, HEALTH), healths(first, second, fourth, lonely));
        assertEquals(HEALTH - 49, third.health(), 1);
        assertEquals(List.of(Set.of(first.guid, second.guid, third.guid)), hits());
    }

    /** Prayer of Healing: the whole party in range, and nobody else. */
    @Test
    void aPartyHealReachesTheParty() {
        WowClientDouble mate = enter(new World.Account(2, "MATE", new byte[40], 3, 1, "Win", "x86"), "Mate", 1);
        WowClientDouble stranger = enter(new World.Account(3, "STRANGER", new byte[40], 3, 1, "Win", "x86"),
                "Stranger", 1);
        client.groupInvite(world, "Mate");
        mate.groupAccept(world);
        Player friend = mate.session().player();
        Player other = stranger.session().player();
        for (Player each : List.of(p, friend, other)) {
            each.setHealth(100);
        }
        spell(AREA, SpellEngine.EFFECT_HEAL, 0, 50);
        row(PARTY, 0, 30f, 0, 0, false);
        client.clear();

        client.castSpell(world, AREA, 1, 0);

        assertEquals(List.of(150, 150, 100), List.of(p.health(), friend.health(), other.health()));
        assertEquals(List.of(Set.of(p.guid, friend.guid)), hits());
    }

    /** Chain Heal goes to the friend who needs it most, for half. */
    @Test
    void aChainHealPicksTheWeakest() {
        WowClientDouble mate = enter(new World.Account(2, "MATE", new byte[40], 3, 1, "Win", "x86"), "Mate", 1);
        client.groupInvite(world, "Mate");
        mate.groupAccept(world);
        Player friend = mate.session().player();
        p.setHealth(1_000);
        friend.setHealth(100);
        spell(AREA, SpellEngine.EFFECT_HEAL, 0, 50);
        world.spells.rules.area.put(AREA, new AreaTargets.Row(new int[] {CHAIN_HEAL, 0, 0}, new int[3], new float[3],
                new int[] {3, 0, 0}, new float[] {0.5f, 1f, 1f}, 0, false, false));
        p.spells.add(AREA);

        client.castSpell(world, AREA, 1, p.guid);

        assertEquals(1_050, p.health());
        assertEquals(125, friend.health());
    }

    /** Cleave waits for the swing and then hits the one next to the target as well, at every rank. */
    @Test
    void cleaveHitsTheNeighbourToo() {
        for (int rank : new int[] {CLEAVE, CLEAVE_LAST_RANK}) {
            map.creatures.values().stream().toList().forEach(map::remove);
            Creature target = npc(MONSTER, 2f);
            Creature neighbour = npc(MONSTER, 3f);
            Creature third = npc(MONSTER, 4f);
            spell(rank, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 40);
            world.spells.rules.putAbility(rank, new SpellRules.Ability(true, 4, 0, 0, 0, 2, 0, true));
            world.spells.rules.area.put(rank, new AreaTargets.Row(new int[] {ENEMY, 0, 0}, new int[3], new float[3],
                    new int[] {2, 0, 0}, new float[] {1f, 1f, 1f}, 0, false, true));
            p.spells.add(rank);

            client.castSpell(world, rank, 1, target.guid);
            assertTrue(p.hasNextMeleeSpellQueued());
            assertEquals(HEALTH, neighbour.health());
            hit(target);
            run(6_000);

            WowBuffer go = new WowBuffer(packets(Opcodes.SMSG_SPELL_GO).stream()
                    .filter(b -> spellOf(b) == rank).findFirst().orElseThrow());
            assertEquals(2, reached(go), "one cast names both, hit or missed");
            assertTrue(neighbour.inCombat);
            assertEquals(HEALTH, third.health());
        }
    }

    /** An enemy's Arcane Explosion hits every player around it. */
    @Test
    void anEnemyBlastHitsEveryPlayerAround() {
        Player other = enter(new World.Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Other", 1)
                .session().player();
        blast(20);
        Creature foe = npc(MONSTER, 3f, row(EventAi.EVENT_TIMER_IN_COMBAT, 1, 0, 0, 60_000, 60_000,
                act(EventAi.ACTION_CAST, AREA, 0, 0)));
        Creature ally = npc(MONSTER, 4f);
        world.engage(foe, p);
        client.clear();
        run(1_000);

        assertEquals(List.of(Set.of(p.guid, other.guid)), hits());
        assertTrue(other.health() < other.maxHealth());
        assertEquals(HEALTH, ally.health());
    }

    private void blast(int damage) {
        spell(AREA, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, damage);
        row(CASTER_SRC, FOES_AT_SRC, 10f, 0, 0, false);
    }

    private void row(int a, int b, float radius, int chain, int limit, boolean melee) {
        world.spells.rules.area.put(AREA, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {radius, 0, 0}, new int[] {chain, 0, 0}, new float[] {0.7f, 1f, 1f}, limit, false, melee));
        p.spells.add(AREA);
    }

    private static List<Integer> healths(Unit... units) {
        return List.of(units).stream().map(Unit::health).toList();
    }

    private static int spellOf(byte[] go) {
        WowBuffer b = new WowBuffer(go);
        b.getPackedGuid();
        b.getPackedGuid();
        return b.getU32();
    }

    /** The units that each SMSG_SPELL_GO of {@link #AREA} names as hit. */
    private List<Set<Long>> hits() {
        return packets(Opcodes.SMSG_SPELL_GO).stream().filter(g -> spellOf(g) == AREA).map(g -> {
            WowBuffer b = afterTime(new WowBuffer(g));
            Set<Long> guids = new HashSet<>();
            for (int left = b.getU8(); left > 0; left--) {
                guids.add(b.getU64());
            }
            return guids;
        }).toList();
    }

    /** Hits and misses together. */
    private static int reached(WowBuffer go) {
        int hits = afterTime(go).getU8();
        for (int i = 0; i < hits; i++) {
            go.getU64();
        }
        return hits + go.getU8();
    }

    private static WowBuffer afterTime(WowBuffer go) {
        go.getPackedGuid();
        go.getPackedGuid();
        go.getU32();
        go.getU16();
        go.getU32();
        return go;
    }
}
