package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-435 to 440: Seed of Corruption, and talents that reach a party or answer every target of a spell. */
class SeedOfCorruptionTest extends NpcScriptFixture {
    private static final int SEED = 27243;
    private static final int BURST = 27285;
    private static final int NPC_SEED = 32863;
    private static final int NPC_BURST = 32865;
    private static final int TICK = 7;
    private static final int THRESHOLD = 1_000;
    private static final int DAMAGE = 300;
    private static final int NPC_DAMAGE = 2_000;
    private static final int SHADOW = 32;
    private static final int FOE = 6;
    private static final int FOES_AT_DEST = 16;
    private static final int AT_TARGET = 53;
    private static final int PARTY = 20;
    private static final int CLEAVE = 845;
    private static final int RAGE_TALENT = 30_802;
    private static final int RAGE_BUFF = 30_803;
    private static final int TALENT = 70_800;
    private static final int TALENT_BUFF = 70_801;

    private Creature holder;
    private Creature near;
    private Creature far;

    @BeforeEach
    void seeds() {
        seed(SEED);
        seed(NPC_SEED);
        world.spells.catalog.putTemplate(BURST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 0, DAMAGE, DAMAGE, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(NPC_BURST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        area(BURST, FOES_AT_DEST, 0, 15f, 0);
        area(NPC_BURST, AT_TARGET, FOES_AT_DEST, 15f, 0);
        p.spells.add(SEED);
        holder = enemy(20);
        near = enemy(28);
        far = enemy(45);
    }

    /** TP-SL34-435 */
    @Test
    void theSeedBurstsOnceItsHolderHasLostEnoughHealth() {
        plant(holder);
        lose(holder, THRESHOLD - 100);
        run(100);
        assertTrue(holder.hasAura(SEED), "too little so far");
        assertEquals(0, bursts());

        lose(holder, 100);
        run(100);
        assertFalse(holder.hasAura(SEED));
        assertEquals(1, bursts());
        assertEquals(HEALTH - THRESHOLD - DAMAGE, client.valuesField(holder.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(HEALTH - DAMAGE, client.valuesField(near.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(HEALTH, far.health());
        assertTrue(near.inCombat, "the burst pulls whoever it hits");
        assertEquals(2, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
    }

    /** TP-SL34-435: its own ticks count, and a new cast begins at the full amount. */
    @Test
    void theTicksOfTheSeedCountAndANewCastStartsOver() {
        plant(holder);
        lose(holder, THRESHOLD - TICK);
        run(100);
        assertEquals(0, bursts());
        run(3_000);
        assertEquals(1, bursts());

        plant(holder);
        lose(holder, THRESHOLD - 1);
        plant(holder);
        run(100);
        lose(holder, THRESHOLD - 1);
        run(100);
        assertEquals(1, bursts());
    }

    /** TP-SL34-436 */
    @Test
    void theSeedBurstsWhenItsHolderDies() {
        plant(holder);
        holder.setHealth(TICK);
        run(3_100);
        assertFalse(holder.alive());
        assertEquals(1, bursts());
        assertEquals(HEALTH - DAMAGE, near.health());
        run(1_000);
        assertEquals(1, bursts());
    }

    /** TP-SL34-436: without its warlock nothing bursts, and neither does a seed that has run out. */
    @Test
    void aSeedWithoutItsWarlockOrOutOfTimeDoesNotBurst() {
        plant(holder);
        plant(near);
        run(19_000);
        assertFalse(holder.hasAura(SEED));
        lose(holder, THRESHOLD);
        run(100);
        assertEquals(0, bursts());

        plant(holder);
        p.setHealth(0);
        lose(holder, THRESHOLD);
        run(100);
        assertEquals(0, bursts());
    }

    /** TP-SL34-437 */
    @Test
    void aBurstDoesNotCountForAnotherSeedButADeathDoes() {
        plant(holder);
        plant(near);
        lose(near, THRESHOLD - 1);
        lose(holder, THRESHOLD);
        run(200);
        assertEquals(1, bursts());
        assertTrue(near.hasAura(SEED));

        near.setHealth(DAMAGE);
        plant(near);
        plant(holder);
        lose(holder, THRESHOLD);
        run(300);
        assertFalse(near.alive(), "died of the burst");
        assertEquals(3, bursts());
    }

    /** TP-SL34-438 */
    @Test
    void theSeedOfAnEnemyBurstsAmongTheParty() {
        Player ally = friend();
        near.x = p.x + 5;
        CreatureCasts casts = new CreatureCasts(world, map);
        casts.cast(near, p, NPC_SEED);
        assertTrue(p.hasAura(NPC_SEED));
        int mine = p.health();
        int its = ally.health();
        p.setHealth(mine - THRESHOLD);
        run(100);
        assertFalse(p.hasAura(NPC_SEED));
        assertEquals(mine - THRESHOLD - NPC_DAMAGE, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(its - NPC_DAMAGE, ally.health());
        assertEquals(1, casts(near, NPC_BURST));

        casts.cast(near, near, NPC_SEED);
        near.setHealth(0);
        run(100);
        assertEquals(1, casts(near, NPC_BURST), "only the seed of a warlock answers a death");
    }

    /** TP-SL34-438: Life Tap is no damage. */
    @Test
    void healthThatIsPaidDoesNotCount() {
        new CreatureCasts(world, map).cast(near, p, NPC_SEED);
        p.payHealth(THRESHOLD);
        run(100);
        assertTrue(p.hasAura(NPC_SEED));
    }

    /** TP-SL34-439 */
    @Test
    void aTalentWithAPartyBuffReachesTheWholeParty() {
        Player ally = friend();
        world.spells.catalog.putTemplate(RAGE_BUFF, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1, 0,
                50, 50, 0f, 0, 0, 0, 10_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0);
        area(RAGE_BUFF, PARTY, 0, 20f, 0);
        talent(RAGE_TALENT, RAGE_BUFF, ProcRules.DEAL_SWING);
        holder.x = p.x + 3;
        world.meleeHit(p, holder);
        assertTrue(p.hasAura(RAGE_BUFF));
        assertTrue(ally.hasAura(RAGE_BUFF));
        assertEquals(1, casts(p, RAGE_BUFF));
    }

    /** TP-SL34-440 */
    @Test
    void theSecondTargetOfCleaveSetsOffATalentToo() {
        world.spells.catalog.putTemplate(TALENT_BUFF, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 1, 1, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        targets(TALENT_BUFF);
        talent(TALENT, TALENT_BUFF, ProcRules.DEAL_ABILITY);
        holder.x = p.x + 2;
        near.x = p.x + 3;
        spell(CLEAVE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 40);
        world.spells.rules.putAbility(CLEAVE, new SpellRules.Ability(true, 4, 0, 0, 0, 2, 0, true));
        world.spells.rules.area.put(CLEAVE, new AreaTargets.Row(new int[] {FOE, 0, 0}, new int[3], new float[3],
                new int[] {2, 0, 0}, new float[] {1f, 1f, 1f}, 0, false, true));
        p.spells.add(CLEAVE);
        client.castSpell(world, CLEAVE, 1, holder.guid);
        hit(holder);
        run(3_000);
        assertEquals(2, casts(p, TALENT_BUFF));
    }

    private Creature enemy(float away) {
        Creature c = npc(MONSTER, away);
        c.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        c.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        return c;
    }

    private Player friend() {
        Player ally = enter(new World.Account(2, "FRIEND", new byte[40], 3, 1, "Win", "x86"), "Friend", 1)
                .session().player();
        Group group = new Group();
        group.members.addAll(List.of(p, ally));
        p.group = group;
        ally.group = group;
        return ally;
    }

    /** One effect ticks, the other holds what the seed can take. */
    private void seed(int id) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, SHADOW, 0,
                TICK, TICK, 100f, 0, 0, 0, 18_000, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY,
                THRESHOLD, THRESHOLD, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
        targets(id);
    }

    private void targets(int id) {
        SpellInfo sp = world.spells.catalog.info(id);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {sp.effect(), id == SEED || id == NPC_SEED ? sp.effect() : 0, 0},
                new int[] {FOE, FOE, 0}, new int[3]));
    }

    private void area(int id, int a, int b, float radius, int chain) {
        world.spells.rules.area.put(id, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {radius, 0, 0}, new int[] {chain, 0, 0}, new float[] {1f, 1f, 1f}, 0, false, false));
    }

    private void talent(int id, int triggers, int flags) {
        world.spells.rules.procRules.put(new ProcRules.Rule(id, "line " + id, 1, true, flags, 100, 0, 0, -1, 0,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, triggers, 0, 0L)),
                ProcRules.Event.NONE));
        p.spells.add(id);
    }

    private void plant(Creature c) {
        client.castSpell(world, SEED, 1, c.guid);
        assertTrue(c.hasAura(SEED));
    }

    private static void lose(Creature c, int health) {
        c.setHealth(c.health() - health);
    }

    private long bursts() {
        return casts(p, BURST);
    }

    private long casts(Unit who, int spell) {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == who.guid && b.getU32() == spell;
        }).count();
    }
}
