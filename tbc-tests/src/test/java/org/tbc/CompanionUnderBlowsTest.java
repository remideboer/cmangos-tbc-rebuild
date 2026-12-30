package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInterrupts;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.NpcChannel;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1059 to 1065: what hinders a player in a fight hinders a companion too. Rules: docs/features/companion-under-blows.md. */
class CompanionUnderBlowsTest extends NpcScriptFixture {
    private static final int SLOW = 70_640;
    private static final int STING = 70_641;
    private static final int BEAM = 70_642;
    private static final int CAST_MS = 3_000;
    private static final int BEAM_MS = 5_000;
    private static final int FOE = 6;
    private static final int TICKS_SHORTEN = 0x4000;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void companionWithASlowBolt() {
        template(SLOW, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, CAST_MS, 0);
        template(STING, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5, 0, 0);
        template(BEAM, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 5, 0, BEAM_MS);
        foe = npc(MONSTER, 3f);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_MAGE, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        alt.spells.add(SLOW);
        alt.actionButtons[0] = SLOW;
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        body.setHealth(5_000);
        p.pet.victim = foe.guid;
        client.clear();
    }

    /** TP-SL34-1059 */
    @Test
    void aBlowMovesTheCastBarOfACompanionBackButNotPastItsStart() {
        ticks(500);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START));
        sting();
        assertEquals(1, delays().size());
        int first = delays().get(0);
        assertTrue(first > 0 && first <= 500, "no further back than its start: " + first);
        ticks(2_000);
        sting();
        assertEquals(800, delays().get(1), "less for the second blow");
        ticks(1_500);
        assertEquals(HEALTH, foe.health(), "without the blows it would have hit by now");
        ticks(600);
        assertEquals(HEALTH - 200, foe.health());
    }

    /** TP-SL34-1060 */
    @Test
    void theSwingOfAnEnemyDelaysItToo() {
        ticks(1_500);
        world.engage(foe, body);
        world.creatureMeleeHit(foe, body);
        assertEquals(1, delays().size());
        assertEquals(1_000, delays().get(0));
    }

    /** TP-SL34-1061: Concentration Aura on its body, Burning Soul on the character behind it. */
    @Test
    void whatKeepsAPlayerOnCourseKeepsACompanionOnCourse() {
        ticks(1_500);
        body.resistance.applyResistPushbackMod(35, true);
        snap.resistance.applyResistPushbackMod(65, true);
        sting();
        assertEquals(List.of(), delays());
        ticks(1_600);
        assertEquals(HEALTH - 200, foe.health());
    }

    /** TP-SL34-1062 */
    @Test
    void aCastThatEndsAtTheFirstBlowEndsForACompanion() {
        world.spells.rules.interrupts.put(SLOW, new SpellInterrupts.Row(SpellInterrupts.BY_DAMAGE, 0, false));
        ticks(1_500);
        sting();
        ticks(50);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        assertEquals(HEALTH, foe.health());
    }

    /** TP-SL34-1063 */
    @Test
    void someCastsAreNotDelayedAtAll() {
        world.spells.rules.interrupts.put(SLOW, new SpellInterrupts.Row(0, 0, false));
        ticks(1_500);
        sting();
        ticks(1_600);
        assertEquals(List.of(), delays());
        assertEquals(HEALTH - 200, foe.health());
    }

    /** TP-SL34-1064 */
    @Test
    void aBlowShortensItsChannel() {
        world.spells.rules.channels.put(BEAM, TICKS_SHORTEN, FOE);
        NpcChannel.start(world, map, body, foe, world.spells.catalog.info(BEAM));
        long until = body.channelUntilMs;
        sting();
        assertEquals(until - 1_000, body.channelUntilMs);
        sting();
        assertEquals(until - 1_800, body.channelUntilMs);
        body.resistance.applyResistPushbackMod(100, true);
        sting();
        assertEquals(until - 1_800, body.channelUntilMs);
    }

    /** TP-SL34-1065 */
    @Test
    void anEnemyFarAboveItCrushesItAndItsOwnBlowsGlance() {
        foe.level = 23;
        body.level = 12;
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100);
        body.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        world.engage(foe, body);
        world.creatureMeleeHit(foe, body);
        assertTrue(flagged(CombatPackets.HITINFO_CRUSHING));
        assertEquals(5_000 - 150, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_HEALTH));
        client.clear();
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100);
        body.meleeCooldownMs = 0;
        world.companionAssistMelee(p, body, foe);
        assertTrue(flagged(CombatPackets.HITINFO_GLANCING));
        assertTrue(foe.health() < HEALTH && foe.health() > HEALTH - 100, "less than a whole blow");
    }

    private boolean flagged(int hitInfo) {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream()
                .anyMatch(b -> (WowClientDouble.u32le(b, 0) & hitInfo) != 0);
    }

    /** What the client was told, in ms. */
    private List<Integer> delays() {
        return packets(Opcodes.SMSG_SPELL_DELAYED).stream().map(b -> WowClientDouble.u32le(b, b.length - 4)).toList();
    }

    /** A direct spell hit, without the swings of a fight. */
    private void sting() {
        int before = body.health();
        new CreatureCasts(world, map).cast(foe, body, STING);
        assertTrue(body.health() < before);
    }

    private void ticks(int ms) {
        for (int past = 0; past < ms; past += 50) {
            world.advanceMs(50);
            CompanionBehavior.tick(world, p, 50);
        }
    }

    private void template(int id, int effect, int aura, int amount, int castMs, int durationMs) {
        world.spells.catalog.putTemplate(id, effect, aura, 4, 1, amount, amount, 100f, castMs, 0, 0, durationMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {FOE, 0, 0}, new int[3]));
    }
}
