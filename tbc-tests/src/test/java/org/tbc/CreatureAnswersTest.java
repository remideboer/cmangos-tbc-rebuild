package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-597 to 608: spells of enemies that throw, warp and last, and auras of both sides that answer a blow. */
class CreatureAnswersTest extends NpcScriptFixture {
    private static final int STOMP = 99_821;
    private static final int PULL = 99_822;
    private static final int WARP = 99_823;
    private static final int LASTING = 99_824;
    private static final int VENOM = 99_825;
    private static final int STING = 99_826;
    private static final int SHIELD = 99_827;
    private static final int LONG_CAST = 99_828;
    private static final int CASTER = 1;
    private static final int ENEMY = 6;
    private static final int BEHIND = 65;
    private static final int UNTIL_CANCELLED = 21;
    private static final int DAMAGE = 70;
    private static final float BATTLE_STANCE = 0.8f;
    private static final int LOG_SPELL = 0;
    private static final int LOG_AMOUNT = 1;

    private Creature foe;
    private float chance = 100;

    @BeforeEach
    void place() {
        spell(STING, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE);
        target(STING, SpellEngine.EFFECT_SCHOOL_DAMAGE, ENEMY, 0);
        foe = npc(MONSTER, 3f);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
    }

    /** TP-SL34-597: 15 yards a second away from the enemy, 7 upwards. */
    @Test
    void aStompThrowsThePlayerAway() {
        throwing(STOMP, SpellEngine.EFFECT_KNOCK_BACK, 150, 70);
        new CreatureCasts(world, map).cast(foe, p, STOMP);
        WowBuffer thrown = new WowBuffer(client.payload(Opcodes.SMSG_MOVE_KNOCK_BACK));
        assertEquals(p.guid, thrown.getPackedGuid());
        thrown.getU32();
        assertEquals(-1f, thrown.getFloat(), 0.01f, "the enemy is to the east");
        assertEquals(0f, thrown.getFloat(), 0.01f);
        assertEquals(15f, thrown.getFloat(), 0.01f);
        assertEquals(-7f, thrown.getFloat(), 0.01f);
        p.setRooted(true);
        client.clear();
        new CreatureCasts(world, map).cast(foe, p, STOMP);
        assertFalse(client.saw(Opcodes.SMSG_MOVE_KNOCK_BACK), "roots hold");
    }

    /** TP-SL34-598 */
    @Test
    void whoFliesThroughTheAirStopsCasting() {
        throwing(STOMP, SpellEngine.EFFECT_KNOCK_BACK, 150, 70);
        spell(LONG_CAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE, 3_000);
        p.spells.add(LONG_CAST);
        client.castSpell(world, LONG_CAST, 1, foe.guid);
        run(500);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        new CreatureCasts(world, map).cast(foe, p, STOMP);
        client.heartbeat(world, p.x - 3, p.y, p.z + 2, p.o);
        run(3_500);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        assertEquals(HEALTH, foe.health());
    }

    /** TP-SL34-599 */
    @Test
    void aMagneticPullDrawsThePlayerIn() {
        foe.relocate(p.x + 30, p.y, p.z, foe.o);
        throwing(PULL, SpellEngine.EFFECT_PULL_TOWARDS, 300, 0);
        new CreatureCasts(world, map).cast(foe, p, PULL);
        WowBuffer thrown = new WowBuffer(client.payload(Opcodes.SMSG_MOVE_KNOCK_BACK));
        thrown.getPackedGuid();
        thrown.getU32();
        assertEquals(1f, thrown.getFloat(), 0.01f);
        thrown.getFloat();
        assertEquals(30f, thrown.getFloat(), 0.01f);
    }

    /** TP-SL34-600 */
    @Test
    void anEnemyWarpsBehindItsVictim() {
        spell(WARP, SpellEngine.EFFECT_TELEPORT_UNITS, 0, 0);
        target(WARP, SpellEngine.EFFECT_TELEPORT_UNITS, CASTER, BEHIND);
        client.heartbeat(world, p.x, p.y, p.z, 0f);
        new CreatureCasts(world, map).cast(foe, foe, WARP);
        run(100);
        assertEquals(p.x + 3, foe.x, 0.1f, "it fights nobody");
        world.engage(foe, p);
        client.clear();
        new CreatureCasts(world, map).cast(foe, foe, WARP);
        run(100);
        assertTrue(client.saw(Opcodes.MSG_MOVE_TELEPORT));
        assertEquals(p.x - 1.5f, foe.x, 0.6f);
        assertTrue(foe.x < p.x);
    }

    /** TP-SL34-601: what has no duration stays until the enemy gives up or dies. */
    @Test
    void aBuffWithoutADurationLastsAsLongAsTheFight() {
        lasting(LASTING, AuraEngine.SPELL_AURA_MOD_RESISTANCE);
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, foe, LASTING);
        run(40_000);
        assertTrue(foe.hasAura(LASTING));
        world.enterEvadeMode(map, foe, new CreatureCasts(world, map));
        assertFalse(foe.hasAura(LASTING));
        new CreatureCasts(world, map).cast(foe, foe, LASTING);
        assertTrue(foe.hasAura(LASTING));
        kill(foe);
        run(200);
        assertFalse(foe.hasAura(LASTING));
        assertEquals(0, client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_AURA), "its icon is gone too");
    }

    /** TP-SL34-602 */
    @Test
    void theVenomOfAnEnemyAnswersItsOwnBlow() {
        lasting(VENOM, SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL);
        rule(VENOM, ProcRules.DEAL_SWING, 0, ProcRules.Event.NONE,
                new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, STING, 0, 0L));
        world.engage(foe, p);
        world.creatureMeleeHit(foe, p);
        assertEquals(0, casts(foe, STING));
        new CreatureCasts(world, map).cast(foe, foe, VENOM);
        client.clear();
        world.creatureMeleeHit(foe, p);
        assertEquals(1, casts(foe, STING));
        assertTrue(logged(STING, LOG_AMOUNT) > 0);
    }

    /** TP-SL34-603: one death, however it came. */
    @Test
    void theVenomCanKill() {
        lasting(VENOM, SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL);
        rule(VENOM, ProcRules.DEAL_SWING, 0, ProcRules.Event.NONE,
                new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, STING, 0, 0L));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, foe, VENOM);
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 1f);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 1f);
        p.setHealth(DAMAGE / 2);
        client.clear();
        world.creatureMeleeHit(foe, p);
        assertFalse(p.alive());
        assertTrue(p.laidDown);
        assertFalse(foe.inCombat);
        assertEquals(1, packets(Opcodes.SMSG_FORCE_MOVE_ROOT).size());
        p.setHealth(10);
        assertFalse(p.laidDown);
    }

    /** TP-SL34-604: Lightning Shield of an enemy. */
    @Test
    void whoStrikesAShieldedEnemyIsStruckUntilItsChargesAreGone() {
        lasting(SHIELD, AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE);
        rule(SHIELD, ProcRules.TAKE_SWING, 3, ProcRules.Event.NONE,
                new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 0, DAMAGE, 0L));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, foe, SHIELD);
        int before = p.health();
        client.clear();
        world.creatureMeleeHit(foe, p);
        assertFalse(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG), "its own blow sets off nothing");
        before = p.health();
        for (int i = 0; i < 5; i++) {
            world.meleeHit(p, foe);
        }
        assertEquals(3, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(before - 3 * DAMAGE, p.health());
        run(200);
        assertFalse(foe.hasAura(SHIELD));
    }

    /** TP-SL34-608: a shield that answers half of the blows keeps its charges for the ones it answers. */
    @Test
    void aBlowThatIsNotAnsweredCostsNoCharge() {
        lasting(SHIELD, AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE);
        chance = 50;
        rule(SHIELD, ProcRules.TAKE_SWING, 2, ProcRules.Event.NONE,
                new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 0, DAMAGE, 0L));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, foe, SHIELD);
        client.clear();
        for (int i = 0; i < 5; i++) {
            world.meleeHit(p, foe);
        }
        assertFalse(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        run(200);
        assertTrue(foe.hasAura(SHIELD));
        chance = 100;
        rule(SHIELD, ProcRules.TAKE_SWING, 2, ProcRules.Event.NONE,
                new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 0, DAMAGE, 0L));
        client.clear();
        for (int i = 0; i < 5; i++) {
            world.meleeHit(p, foe);
        }
        assertEquals(2, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        run(200);
        assertFalse(foe.hasAura(SHIELD));
    }

    /** TP-SL34-605 */
    @Test
    void theShieldOfAnEnemyCanKill() {
        lasting(SHIELD, AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE);
        rule(SHIELD, ProcRules.TAKE_SWING, 0, ProcRules.Event.NONE,
                new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 0, DAMAGE, 0L));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, foe, SHIELD);
        p.setHealth(DAMAGE);
        client.clear();
        world.meleeHit(p, foe);
        assertFalse(p.alive());
        assertFalse(foe.inCombat);
        assertEquals(1, packets(Opcodes.SMSG_FORCE_MOVE_ROOT).size());
    }

    /** TP-SL34-606: Holy Shield hurts whom the player blocks, and not whom the player hits. */
    @Test
    void holyShieldAnswersABlockOnly() {
        lasting(SHIELD, AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE);
        rule(SHIELD, ProcRules.TAKE_SWING, 0,
                new ProcRules.Event(0, 0, new long[3], 0, ProcRules.BLOCK, 0f, 0f, 0),
                new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 0, DAMAGE, 0L));
        p.spells.add(SHIELD);
        client.castSpell(world, SHIELD, 1, p.guid);
        world.meleeHit(p, foe);
        world.creatureMeleeHit(foe, p);
        assertFalse(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        p.setFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE, 100f);
        int before = foe.health();
        float threat = foe.threatManager.threatOf(p);
        world.creatureMeleeHit(foe, p);
        assertEquals(SHIELD, logged(SHIELD, LOG_SPELL));
        assertEquals(before - DAMAGE, foe.health());
        assertEquals(BATTLE_STANCE * DAMAGE, foe.threatManager.threatOf(p) - threat, 0.1f, "its threat counts once");
    }

    /** TP-SL34-607: two enemies of each other, and a companion with Holy Shield. */
    @Test
    void theShieldOfACompanionAnswersToo() {
        lasting(SHIELD, AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE);
        rule(SHIELD, ProcRules.TAKE_SWING, 0, ProcRules.Event.NONE,
                new ProcRules.Effect(AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, 0, DAMAGE, 0L));
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_PALADIN, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        world.spells.apply(body, body, world.spells.catalog.info(SHIELD));
        world.engage(foe, p);
        int before = foe.health();
        client.clear();
        foe.victim = body.guid;
        world.creatureMeleeHit(foe, body);
        assertEquals(before - DAMAGE, foe.health());
        assertEquals(DAMAGE, foe.threatManager.threatOf(body), 0.1f);
    }

    private long logged(int spell, int field) {
        return packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).stream().map(WowBuffer::new).mapToLong(b -> {
            b.getPackedGuid();
            b.getPackedGuid();
            int id = b.getU32();
            int amount = b.getU32();
            return id != spell ? 0 : field == LOG_SPELL ? id : amount;
        }).sum();
    }

    private void kill(Creature c) {
        c.setHealth(1);
        world.meleeHit(p, c);
        assertFalse(c.alive());
    }

    private void throwing(int id, int effect, int misc, int amount) {
        world.spells.catalog.putTemplate(id, effect, 0, 1, 0, amount, amount, 100f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                misc, 0, 0);
        target(id, effect, ENEMY, 0);
    }

    private void lasting(int id, int aura) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 2, 0, DAMAGE, DAMAGE, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        target(id, SpellEngine.EFFECT_APPLY_AURA, CASTER, 0);
        world.spells.rules.noteDuration(id, UNTIL_CANCELLED);
    }

    private void rule(int id, int when, int charges, ProcRules.Event event, ProcRules.Effect effect) {
        ProcRules.Rule rule = new ProcRules.Rule(id, "Answer:0", 0, false, when, chance, charges, 0, -1, 0, List.of(effect),
                event);
        world.spells.rules.procRules.put(rule);
        if (charges > 0) {
            world.spells.rules.procRules.putSpent(rule);
        }
    }

    private void target(int id, int effect, int a, int b) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {a, 0, 0}, new int[] {b, 0, 0}));
    }
}
