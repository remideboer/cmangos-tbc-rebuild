package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-1329 to 1333, D-110: after a charm the player can strike again. The 8606 client does nothing with /startattack
 * while it thinks that it attacks, and only SMSG_ATTACKSTOP takes that thought away.
 */
class AttackAfterCharmTest extends NpcScriptFixture {
    private static final int DOMINATE = 99_420;
    private static final int POSSESS = 99_421;
    private static final int FEAR = 99_422;
    private static final int SHEEP = 99_423;
    private static final int LONG_CAST = 99_424;

    private Creature boss;
    private WowClientDouble bystander;

    @BeforeEach
    void fight() {
        world.addSession(client.session());
        spell(DOMINATE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CHARM, 0);
        spell(POSSESS, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_POSSESS, 0);
        spell(FEAR, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FEAR, 0);
        spell(SHEEP, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CONFUSE, 0);
        spell(LONG_CAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 5_000);
        p.spells.add(LONG_CAST);
        bystander = enter(new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"), "Second", 1);
        boss = npc(PACK, 2);
        client.heartbeat(world, p.x, p.y, p.z, 0);
        hit(boss);
        run(200);
        assertTrue(attacking(client), "the fight began");
        assertEquals(boss.guid, p.victim);
    }

    /** What the client thinks of its own attack, by the last packet about it: 0062E8D0 and 0062FE10. */
    private boolean attacking(WowClientDouble who) {
        boolean on = false;
        for (int i = 0; i < who.opcodes.size(); i++) {
            WowBuffer b = new WowBuffer(who.payloads.get(i));
            if (who.opcodes.get(i) == Opcodes.SMSG_ATTACKSTART && b.getU64() == p.guid) {
                on = true;
            } else if (who.opcodes.get(i) == Opcodes.SMSG_ATTACKSTOP && b.getPackedGuid() == p.guid) {
                on = false;
            }
        }
        return on;
    }

    /** /startattack, 004A3E00: nothing leaves the client while it attacks. */
    private void startAttack(Creature whom) {
        if (!attacking(client)) {
            hit(whom);
        }
    }

    private void cast(Unit by, Unit on, int spell) {
        world.spells.apply(by, on, world.spells.catalog.info(spell), world.nowMs());
    }

    private void end(int spell) {
        AuraRemoval.cancel(p, spell);
        AuraRemoval.unapply(world.spells, p, spell);
    }

    private void charm() {
        cast(boss, p, DOMINATE);
        assertTrue(p.hasAura(DOMINATE));
    }

    private void release() {
        end(DOMINATE);
    }

    private long swings() {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().map(WowBuffer::new)
                .filter(b -> {
            b.getU32();
            return b.getPackedGuid() == p.guid;
        }).count();
    }

    /** TP-SL34-1329 */
    @Test
    void shouldStrikeAgainAfterTheCharm() {
        charm();
        run(3_000);
        release();
        run(200);
        client.heartbeat(world, p.x, p.y, p.z, 0);
        long before = swings();

        startAttack(boss);
        run(4_000);

        assertEquals(boss.guid, p.victim);
        assertTrue(swings() > before, "the player strikes");
    }

    /** TP-SL34-1330: Unit::AttackStop, first the cancel for the own client and then the stop for everybody near. */
    @Test
    void shouldTellTheOwnClientAndWhoStandsNearThatTheAttackIsOver() {
        assertTrue(attacking(bystander));
        client.opcodes.clear();
        client.payloads.clear();

        charm();

        List<Integer> told = client.opcodes.stream().filter(o -> o == Opcodes.SMSG_CANCEL_COMBAT
                || o == Opcodes.SMSG_ATTACKSTOP).toList();
        assertEquals(List.of(Opcodes.SMSG_CANCEL_COMBAT, Opcodes.SMSG_ATTACKSTOP), told);
        WowBuffer stop = new WowBuffer(client.payload(Opcodes.SMSG_ATTACKSTOP));
        assertEquals(List.of(p.guid, boss.guid, 0), List.of(stop.getPackedGuid(), stop.getPackedGuid(), stop.getU32()));
        assertFalse(attacking(bystander));
        assertFalse(bystander.opcodes.contains(Opcodes.SMSG_CANCEL_COMBAT));
    }

    /** TP-SL34-1331: AttackStop(true, true) takes the cast along. */
    @Test
    void shouldLoseTheCastThatWasUnderWay() {
        client.castSpell(world, LONG_CAST, 1, boss.guid);
        assertTrue(world.spells.busy(p));

        charm();
        run(200);

        assertFalse(world.spells.busy(p));
    }

    /** TP-SL34-1332: who takes over the creature that it strikes stops striking it, and its client hears that. */
    @Test
    void shouldStrikeAgainAfterTakingOverTheEnemyItself() {
        cast(p, boss, POSSESS);
        run(300);
        assertEquals(0L, p.victim);
        assertFalse(attacking(client));
    }

    /** TP-SL34-1333: fear and Polymorph only take the control away; CMaNGOS leaves the attack as it is. */
    @Test
    void shouldGoOnAttackingAfterFearAndPolymorph() {
        for (int spell : List.of(FEAR, SHEEP)) {
            cast(boss, p, spell);
            run(1_000);
            end(spell);
            run(200);
            assertTrue(attacking(client));
            assertEquals(boss.guid, p.victim);
        }
        assertFalse(client.opcodes.contains(Opcodes.SMSG_CANCEL_COMBAT));
    }
}
