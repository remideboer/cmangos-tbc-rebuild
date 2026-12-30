package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.Account;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** TP-SL34-474 to 479: the same loss of control lasts shorter each time, and in the end does nothing. */
class DiminishingTest extends NpcScriptFixture {
    private static final int HAMMER = 73_000;
    private static final int BASH = 73_001;
    private static final int FEAR = 73_002;
    private static final int CONCUSSION = 73_003;
    private static final int BLACKOUT = 73_004;
    private static final int CRIPPLE = 73_005;
    private static final int STUN = 12;
    private static final int AFRAID = 5;
    private static final int WARRIOR = 4;
    private static final int IMMUNE = 7;

    private Creature foe;

    @BeforeEach
    void scene() {
        foe = npc(MONSTER, 10);
        foe.setHealth(1_000_000);
        holds(HAMMER, AuraEngine.SPELL_AURA_MOD_STUN, STUN, 6_000);
        holds(BASH, AuraEngine.SPELL_AURA_MOD_STUN, STUN, 4_000);
        holds(BLACKOUT, AuraEngine.SPELL_AURA_MOD_STUN, STUN, 4_000);
        holds(FEAR, AuraEngine.SPELL_AURA_MOD_FEAR, AFRAID, 20_000);
    }

    /** TP-SL34-474 */
    @Test
    void theSecondStunLastsHalfTheThirdAQuarterAndTheFourthDoesNothing() {
        assertEquals(6_000, lasts(HAMMER, foe));
        assertEquals(6_000, shown());
        assertEquals(2_000, lasts(BASH, foe), "another stun counts along");
        assertEquals(2_000, shown(), "the client counts down the same time");
        assertEquals(1_500, lasts(HAMMER, foe));
        end(HAMMER, foe);
        assertEquals(0, lasts(HAMMER, foe));
        assertEquals(IMMUNE, miss());
        assertFalse(foe.hasAura(HAMMER));
    }

    /** TP-SL34-475 */
    @Test
    void fifteenSecondsAfterTheLastOneItStartsAnew() {
        assertEquals(6_000, lasts(HAMMER, foe));
        run(14_000);
        assertEquals(3_000, lasts(HAMMER, foe), "eight seconds after the first ended");
        run(17_000);
        assertEquals(1_500, lasts(HAMMER, foe), "fourteen after the second ended");
        run(17_000);
        assertEquals(6_000, lasts(HAMMER, foe));
        end(HAMMER, foe);
        run(15_500);
        assertEquals(6_000, lasts(HAMMER, foe), "also when something else ended it");
    }

    /** TP-SL34-476 */
    @Test
    void fearDiminishesBetweenPlayersOnly() {
        assertEquals(20_000, lasts(FEAR, foe));
        assertEquals(20_000, lasts(FEAR, foe));

        Player other = rival();
        assertEquals(10_000, lasts(FEAR, other), "never longer than ten seconds");
        assertEquals(5_000, lasts(FEAR, other));
        assertEquals(2_500, lasts(FEAR, other));
        assertEquals(0, lasts(FEAR, other));
        assertEquals(6_000, lasts(HAMMER, other), "a stun has a count of its own");
    }

    /** TP-SL34-477 */
    @Test
    void theStunOfACreatureNeverWearsOff() {
        for (int i = 0; i < 5; i++) {
            new CreatureCasts(world, map).cast(foe, p, HAMMER);
            assertEquals(6_000, held(HAMMER, p));
            end(HAMMER, p);
            run(100);
        }
    }

    /** TP-SL34-478 */
    @Test
    void aBlowStillHurtsWhenItsStunNoLongerTakes() {
        world.spells.catalog.putTemplate(CONCUSSION, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 100, 100, 100f, 0, 0, 0, 4_000,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, 0, 0, 0, 0, 0, 0, 0);
        target(CONCUSSION);
        world.spells.rules.immunity.putSpell(CONCUSSION, false, STUN);
        for (int part : List.of(4_000, 2_000, 1_000, 0)) {
            int before = foe.health();
            assertEquals(part, lasts(CONCUSSION, foe));
            assertEquals(before - 100, foe.health());
        }
    }

    /** TP-SL34-479 */
    @Test
    void aTalentHasItsOwnCountAndHamstringIsOnlyShortened() {
        world.spells.rules.diminishing.putTriggered(BLACKOUT);
        assertEquals(6_000, lasts(HAMMER, foe));
        assertEquals(4_000, lasts(BLACKOUT, foe));
        assertEquals(2_000, lasts(BLACKOUT, foe));
        assertEquals(3_000, lasts(HAMMER, foe));

        holds(CRIPPLE, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, 0, 15_000);
        world.spells.rules.put(CRIPPLE, new SpellRules.Row(WARRIOR, 0x2, 0, 1f, 0f, 0, 0));
        assertEquals(15_000, lasts(CRIPPLE, foe));
        Player other = rival();
        assertEquals(10_000, lasts(CRIPPLE, other));
        assertEquals(10_000, lasts(CRIPPLE, other));
    }

    private Player rival() {
        WowClientDouble c = enter(new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Rival", 1);
        Player other = c.session().player();
        other.relocate(p.x + 3, p.y, p.z, 0);
        p.duel.duelOpponent = other;
        other.duel.duelOpponent = p;
        return other;
    }

    /** How long the aura of this cast lasts; it is taken off right after. 0: it did not take. */
    private int lasts(int spell, Unit at) {
        run(100);
        client.clear();
        p.spells.add(spell);
        client.castSpell(world, spell, 1, at.guid);
        int ms = held(spell, at);
        if (ms > 0 && spell != HAMMER) {
            end(spell, at);
        }
        return ms;
    }

    private int held(int spell, Unit at) {
        return at.auras.stream().filter(a -> a.spellId() == spell).findFirst()
                .map(a -> (int) (a.expireAtMs() - world.nowMs())).orElse(0);
    }

    private void end(int spell, Unit at) {
        AuraRemoval.cancel(at, spell);
        AuraRemoval.unapply(world.spells, at, spell);
    }

    private int shown() {
        WowBuffer b = new WowBuffer(packets(Opcodes.SMSG_SET_EXTRA_AURA_INFO).getLast());
        b.getPackedGuid();
        b.getU8();
        b.getU32();
        assertEquals(b.getU32(), b.getU32());
        b = new WowBuffer(packets(Opcodes.SMSG_SET_EXTRA_AURA_INFO).getLast());
        b.getPackedGuid();
        b.getU8();
        b.getU32();
        return b.getU32();
    }

    /** The miss that SMSG_SPELL_GO names for its only target. */
    private int miss() {
        WowBuffer b = new WowBuffer(packets(Opcodes.SMSG_SPELL_GO).getLast());
        b.getPackedGuid();
        b.getPackedGuid();
        b.getU32();
        b.getU16();
        b.getU32();
        assertEquals(0, b.getU8(), "hits");
        assertEquals(1, b.getU8(), "misses");
        b.getU64();
        return b.getU8();
    }

    private void holds(int id, int aura, int mechanic, int ms) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, 0, 0, 100f, 0, 0, 0, ms,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.immunity.putSpell(id, false, mechanic);
        target(id);
    }

    private void target(int id) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {6, 0, 0}, new int[] {6, 0, 0},
                new int[3]));
    }
}
