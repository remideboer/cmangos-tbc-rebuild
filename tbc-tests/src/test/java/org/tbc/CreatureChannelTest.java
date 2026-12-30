package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Channels;
import org.tbc.world.spell.GroundAreas;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInterrupts;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-588 to 596: channels of enemies and companions, and auras whose every tick is a cast of its own. */
class CreatureChannelTest extends NpcScriptFixture {
    private static final int CHANNEL = 99_811;
    private static final int MISSILE = 99_812;
    private static final int DRAIN = 99_813;
    private static final int CARE = 99_814;
    private static final int WHIRLWIND = 99_815;
    private static final int KICK = 99_816;
    private static final int LOCK_MS = 4_000;
    private static final int SILENCED = 0x63;
    private static final int CASTER = 1;
    private static final int ENEMY = 6;
    private static final int FRIEND = 21;
    private static final int AROUND_CASTER = 22;
    private static final int FOES_AT_DEST = 16;
    private static final int FOES_AT_SRC = 15;
    private static final int PLACE = 18;
    private static final int CHANNEL_DEST = 76;
    private static final int CHANNEL_MS = 5_000;
    private static final int DAMAGE = 20;
    private static final int NOT_SELECTABLE = 0x02000000;

    private Creature foe;
    private Creature body;

    @BeforeEach
    void place() {
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE);
        target(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, ENEMY);
        world.spells.rules.channels.put(MISSILE, 0, ENEMY);
        aura(CHANNEL, SpellEngine.SPELL_AURA_DUMMY, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, MISSILE);
        aura(DRAIN, AuraEngine.SPELL_AURA_PERIODIC_LEECH, 0, 0);
        spell(CARE, SpellEngine.EFFECT_HEAL, 0, 100);
        target(CARE, SpellEngine.EFFECT_HEAL, FRIEND);
        foe = npc(MONSTER, 10f);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
    }

    /** TP-SL34-588 */
    @Test
    void eachMissileOfAnEnemyHitsThePlayer() {
        new CreatureCasts(world, map).cast(foe, p, CHANNEL);
        assertEquals(CHANNEL, foe.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
        run(CHANNEL_MS + 500);
        assertEquals(5, casts(foe, MISSILE));
        assertEquals(5, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(HEALTH, foe.health(), "none for itself");
        assertEquals(0, foe.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
    }

    /** TP-SL34-589: one that fights strikes around itself, a neutral one that does not leaves everyone alone. */
    @Test
    void theWhirlwindOfAnEnemyStrikesAgainAndAgain() {
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE);
        world.spells.rules.auraTargets.put(MISSILE, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0}, new int[] {AROUND_CASTER, 0, 0}, new int[] {15, 0, 0}));
        world.spells.catalog.putTemplate(WHIRLWIND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL,
                1, 0, 0, 0, 0f, 0, 0, 0, CHANNEL_MS, 0, 0, 0, 0, 0, 0, 0, 0, 0, MISSILE, 0, 0, 0, 1_000, 0, 0);
        target(WHIRLWIND, SpellEngine.EFFECT_APPLY_AURA, CASTER);
        Creature calm = npc(PACK, 60f);
        new CreatureCasts(world, map).cast(calm, calm, WHIRLWIND);
        run(2_500);
        assertEquals(0, casts(calm, MISSILE));
        hit(foe);
        new CreatureCasts(world, map).cast(foe, foe, WHIRLWIND);
        run(CHANNEL_MS + 500);
        assertEquals(5, casts(foe, MISSILE));
        assertTrue(p.health() < p.maxHealth());
        assertEquals(HEALTH, calm.health());
    }

    /** TP-SL34-659 */
    @Test
    void theCloudOfAHostileCreatureHurtsWhoComesNearAndStartsTheFight() {
        cloud();
        ring();
        Creature calm = sightless(MONSTER, 40f, 0);
        new CreatureCasts(world, map).cast(calm, calm, WHIRLWIND);
        run(2_500);
        assertEquals(0, casts(calm, MISSILE), "nobody in reach");
        assertFalse(calm.inCombat);
        p.relocate(calm.x - 10, calm.y, calm.z, 0f);
        client.clear();
        run(1_100);
        assertEquals(1, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertTrue(p.health() < p.maxHealth());
        assertTrue(calm.inCombat);
        assertTrue(p.inCombat);
    }

    /** TP-SL34-660 */
    @Test
    void theCloudOfATriggerHurtsWithoutAFight() {
        cloud();
        ring();
        Creature trigger = sightless(MONSTER, 10f, NOT_SELECTABLE);
        new CreatureCasts(world, map).cast(trigger, trigger, WHIRLWIND);
        run(2_100);
        assertEquals(2, casts(trigger, MISSILE));
        assertEquals(2, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertTrue(p.health() < p.maxHealth());
        assertFalse(trigger.inCombat);
        assertFalse(p.inCombat);
        p.setHealth(1);
        run(1_100);
        assertFalse(p.alive());
    }

    /** TP-SL34-661 */
    @Test
    void thePatchOfATriggerLiesThereForAllToSeeAndHurtsWhoStepsOnIt() {
        cloud();
        world.spells.catalog.putTemplate(MISSILE, SpellEngine.EFFECT_PERSISTENT_AREA_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE,
                1, 0, 50, 50, 0f, 0, 0, 0, 5_000, SpellEngine.EFFECT_PERSISTENT_AREA_AURA,
                AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -40, -40, 0, 0, 0, 0, 0, 0, 0, 0, 0, 500, 0, 0);
        world.spells.rules.ground.put(MISSILE, new GroundAreas.Row(new float[] {5f, 5f, 0f}, true, false));
        world.spells.rules.auraTargets.put(MISSILE, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_PERSISTENT_AREA_AURA, 0, 0}, new int[] {PLACE, 0, 0},
                new int[] {FOES_AT_DEST, 0, 0}));
        Creature trigger = sightless(MONSTER, 20f, NOT_SELECTABLE);
        new CreatureCasts(world, map).cast(trigger, trigger, WHIRLWIND);
        run(1_100);
        assertEquals(1, casts(trigger, MISSILE));
        assertEquals(p.maxHealth(), p.health());
        p.relocate(trigger.x - 2, trigger.y, trigger.z, 0f);
        run(2_000);
        assertTrue(p.health() < p.maxHealth());
        assertFalse(trigger.inCombat);
        assertFalse(p.inCombat);
    }

    /** Its second spell burns everyone around it. */
    private void ring() {
        world.spells.rules.area.put(MISSILE, new AreaTargets.Row(new int[] {AROUND_CASTER, 0, 0},
                new int[] {FOES_AT_SRC, 0, 0}, new float[] {15f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
        world.spells.rules.auraTargets.put(MISSILE, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0}, new int[] {AROUND_CASTER, 0, 0}, new int[] {15, 0, 0}));
    }

    private void cloud() {
        map.remove(foe);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        p.setHealth(1_000);
        world.spells.catalog.putTemplate(WHIRLWIND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL,
                1, 0, 0, 0, 0f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, MISSILE, 0, 0, 0, 1_000, 0, 0);
        target(WHIRLWIND, SpellEngine.EFFECT_APPLY_AURA, CASTER);
    }

    /** It does not attack whom it sees. */
    private Creature sightless(int faction, float away, int flags) {
        Creature c = npc(faction, away);
        c.extraFlags |= Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT;
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | flags);
        c.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        return c;
    }

    /** TP-SL34-590 */
    @Test
    void aKickEndsTheDrainOfAnEnemyAlsoOnItsTarget() {
        new CreatureCasts(world, map).cast(foe, p, DRAIN);
        run(1_500);
        assertTrue(p.hasAura(DRAIN));
        assertEquals(1, packets(Opcodes.SMSG_PERIODICAURALOG).size());
        foe.castInterrupted = true;
        run(3_000);
        assertFalse(p.hasAura(DRAIN));
        assertEquals(1, packets(Opcodes.SMSG_PERIODICAURALOG).size());
        assertEquals(0, foe.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
    }

    /** TP-SL34-591 */
    @Test
    void aCompanionStandsStillWhileItsMissilesFly() {
        summon(Player.CLASS_MAGE, CHANNEL);
        fight(1_500);
        assertEquals(1, casts(body, CHANNEL));
        assertEquals(CHANNEL, client.valuesField(body.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertFalse(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE), "no blows either");
        for (int t = 0; t < CHANNEL_MS && casts(body, CHANNEL) < 2; t += 50) {
            fight(50);
        }
        assertEquals(5, casts(body, MISSILE), "all of them before the next channel");
        assertEquals(5, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(2, casts(body, CHANNEL));
    }

    /** TP-SL34-592 */
    @Test
    void aDrainHealsTheCompanionAndEndsWithTheFight() {
        summon(Player.CLASS_WARLOCK, DRAIN);
        body.setHealth(body.maxHealth() / 2);
        fight(2_500);
        assertTrue(body.health() > body.maxHealth() / 2);
        assertTrue(foe.hasAura(DRAIN));
        world.companions.dismiss(world, p);
        assertFalse(foe.hasAura(DRAIN));
    }

    /** TP-SL34-593 */
    @Test
    void aHealGoesBeforeTheChannel() {
        summon(Player.CLASS_PRIEST, DRAIN, CARE);
        fight(1_200);
        assertTrue(foe.hasAura(DRAIN));
        p.companion.setRole(CompanionRole.HEALER);
        p.setHealth(p.maxHealth() / 4);
        fight(1_000);
        assertEquals(1, casts(body, CARE));
        assertFalse(foe.hasAura(DRAIN));
    }

    /** TP-SL34-594 */
    @Test
    void aKickOrAnEnemyOutOfReachEndsTheChannelOfACompanion() {
        prevention(CHANNEL);
        summon(Player.CLASS_MAGE, CHANNEL);
        fight(1_500);
        kick();
        fight(50);
        assertEquals(0, body.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
        fight(LOCK_MS - 200);
        assertEquals(0, body.getInt(UpdateFields.UNIT_CHANNEL_SPELL), "its school is locked");
        fight(400);
        assertEquals(CHANNEL, body.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
        foe.relocate(foe.x + 200, foe.y, foe.z, 0f);
        client.clear();
        fight(1_500);
        assertEquals(0, casts(body, MISSILE));
    }

    /** TP-SL34-595 */
    @Test
    void anEnemyCanKickAndSilenceACompanionBehindItsCastBar() {
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE, 1_000);
        prevention(MISSILE);
        summon(Player.CLASS_MAGE, MISSILE);
        fight(500);
        kick();
        fight(LOCK_MS - 200);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILED_OTHER));
        assertEquals(0, casts(body, MISSILE));
        fight(1_500);
        assertEquals(1, casts(body, MISSILE));
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_SILENCED);
        client.clear();
        fight(3_000);
        assertEquals(0, casts(body, MISSILE));
        WowBuffer b = new WowBuffer(20);
        b.putU64(body.guid);
        b.putU32(MISSILE | PetHandler.ACT_ENABLED << 24);
        b.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
        assertEquals(SILENCED, client.payload(Opcodes.SMSG_PET_CAST_FAILED)[4]);
    }

    /** TP-SL34-596: Blizzard of an enemy. */
    @Test
    void theStormOfAnEnemyFallsWhereItLiesAndEndsWithAKick() {
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE);
        target(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, CHANNEL_DEST);
        world.spells.rules.area.put(MISSILE, new AreaTargets.Row(new int[] {CHANNEL_DEST, 0, 0},
                new int[] {FOES_AT_DEST, 0, 0}, new float[] {8f, 0, 0}, new int[3], new float[] {1f, 1f, 1f}, 0, false,
                false));
        world.spells.catalog.putTemplate(CHANNEL, SpellEngine.EFFECT_PERSISTENT_AREA_AURA, SpellEngine.SPELL_AURA_DUMMY, 64, 0,
                0, 0, 100f, 0, 0, 0, 2 * CHANNEL_MS, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0, 0, 0, 0, 0, 0, MISSILE, 0, 0, 0, 0, 1_000, 0);
        world.spells.rules.ground.put(CHANNEL, new GroundAreas.Row(new float[] {8f, 8f, 8f}, false, false));
        new CreatureCasts(world, map).cast(foe, p, CHANNEL);
        run(2_500);
        assertEquals(2, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(HEALTH, foe.health(), "not its own storm");
        client.heartbeat(world, p.x - 20, p.y, p.z, p.o);
        client.clear();
        run(2_000);
        assertEquals(2, casts(foe, MISSILE));
        assertFalse(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG), "the player walked out of it");
        foe.castInterrupted = true;
        run(200);
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        client.clear();
        run(2_000);
        assertEquals(0, casts(foe, MISSILE));
    }

    private void kick() {
        world.spells.catalog.putTemplate(KICK, SpellEngine.EFFECT_INTERRUPT_CAST, 0, 1, 0, 0, 0, 5f, 0, 0, 0, LOCK_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        new CreatureCasts(world, map).cast(foe, body, KICK);
    }

    private void prevention(int spell) {
        world.spells.rules.interrupts.put(spell, new SpellInterrupts.Row(0xF, NpcSpellRules.PREVENTED_BY_SILENCE, false));
        world.spells.rules.npc.put(spell, new NpcSpellRules.Row(0f, 0, NpcSpellRules.PREVENTED_BY_SILENCE, 0, false, 0,
                false));
    }

    private void summon(int clazz, int... spells) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, clazz, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        int slot = 0;
        for (int spell : spells) {
            alt.spells.add(spell);
            alt.actionButtons[slot++] = spell;
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        client.clear();
    }

    private void fight(int ms) {
        p.pet.victim = foe.guid;
        for (int t = 0; t < ms; t += 50) {
            world.advanceMs(50);
            foe.setHealth(foe.maxHealth());
            CompanionBehavior.tick(world, p, 50);
            world.tick(50);
        }
    }

    /** Its first effect works on the target, the second one on the caster itself. */
    private void aura(int id, int first, int second, int trigger) {
        int applies = second == 0 ? 0 : SpellEngine.EFFECT_APPLY_AURA;
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, first, 32, 0, DAMAGE, DAMAGE, 30f, 0, 0, 0,
                CHANNEL_MS, applies, second, 0, 0, 0, 0, 0, 0, 0, trigger, 0, 0, 0, second == 0 ? 1_000 : 0, 1_000, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, applies, 0}, new int[] {ENEMY, CASTER, 0}, new int[3]));
        world.spells.rules.noteChannel(id, 0x4);
        world.spells.rules.channels.put(id, Channels.BY_MOVEMENT, ENEMY);
    }

    private void target(int id, int effect, int whom) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {whom, 0, 0}, new int[3]));
    }
}
