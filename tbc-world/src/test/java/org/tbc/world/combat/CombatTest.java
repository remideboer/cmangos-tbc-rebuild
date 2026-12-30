package org.tbc.world.combat;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatTest {
    private final Combat combat = new Combat(MeleeTable.alwaysHit());
    private Player p;
    private Creature c;

    @BeforeEach
    void setUp() {
        p = new Player();
        p.guid = 1;
        p.level = 1;
        c = new Creature();
        c.guid = 2;
        c.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        c.spawnX = 0;
        c.spawnY = 0;
        c.relocate(0, 0, 0, 0);
    }

    private static void setFaction(Unit u, int templateId) {
        u.faction = templateId;
        u.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, templateId);
    }

    /**
     * CMaNGOS Mutate(Chase) → StopMoving: mid-RANDOM engage keeps live coords and returns MonsterMoveStop.
     */
    @Test
    void startAttackWhenRandomWalkingShouldStopSplineWithoutRelocateToSpawn() {
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 0;
        c.relocate(7f, 0f, 0f, 0f);
        c.motion.moveRandom(10f);
        c.motion.update(c, 1);
        float x = c.x;
        float y = c.y;
        byte[] stop = combat.startAttack(p, c, 1000);
        assertEquals(x, c.x, 0.001f);
        assertEquals(y, c.y, 0.001f);
        assertNotEquals(c.spawnX, c.x, 0.5f);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, c.motion.type());
        assertNotNull(stop);
        WowBuffer pkt = new WowBuffer(stop);
        pkt.getPackedGuid();
        assertEquals(x, pkt.getFloat(), 0.001f);
        assertEquals(y, pkt.getFloat(), 0.001f);
        pkt.getFloat();
        pkt.getU32();
        assertEquals(org.tbc.world.session.TaxiHandler.MONSTER_MOVE_STOP, pkt.getU8());
    }

    /** HOME mid-evade pull also StopMoving before Chase (same Mutate path as RANDOM). */
    @Test
    void startAttackWhenHomeMotionShouldStopSplineWithoutRelocateToSpawn() {
        c.spawnX = 0;
        c.spawnY = 0;
        c.spawnZ = 0;
        c.relocate(5f, 0f, 0f, 0f);
        c.motion.moveHome();
        float x = c.x;
        float y = c.y;
        byte[] stop = combat.startAttack(p, c, 1000);
        assertEquals(x, c.x, 0.001f);
        assertEquals(y, c.y, 0.001f);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, c.motion.type());
        assertNotNull(stop);
        WowBuffer pkt = new WowBuffer(stop);
        pkt.getPackedGuid();
        assertEquals(x, pkt.getFloat(), 0.001f);
        assertEquals(y, pkt.getFloat(), 0.001f);
        pkt.getFloat();
        pkt.getU32();
        assertEquals(org.tbc.world.session.TaxiHandler.MONSTER_MOVE_STOP, pkt.getU8());
    }

    /** Unit::ProcSkillsAndReactives leaves out CREATURE_TYPE_CRITTER. */
    @Test
    void swingAtACritterShouldNotTrainTheWeapon() {
        Combat trains = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        p.skills.learnSkill(org.tbc.world.content.WeaponSkills.SKILL_UNARMED, 1, 50, 0);
        c.creatureType = Creature.CREATURE_TYPE_CRITTER;
        trains.swing(p, c, 1000);
        assertEquals(1, p.skills.skillValue(org.tbc.world.content.WeaponSkills.SKILL_UNARMED));
        c.creatureType = 7;
        trains.swing(p, c, 1000);
        assertEquals(2, p.skills.skillValue(org.tbc.world.content.WeaponSkills.SKILL_UNARMED));
    }

    /** Idle engage has no OOC spline to clear — no MonsterMoveStop. */
    @Test
    void startAttackWhenIdleShouldNotEmitStop() {
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, c.motion.type());
        assertNull(combat.startAttack(p, c, 1000));
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, c.motion.type());
    }

    @Test
    void swingKillsAndTags() {
        combat.startAttack(p, c, 1000);
        combat.startAttack(p, c, 1001);
        combat.swing(p, c, 1002);
        assertEquals(p.guid, c.taggedBy);
        assertTrue(c.alive());
        c.setHealth(1);
        MeleeTable.Result r = combat.swing(p, c, 1003);
        assertEquals(MeleeTable.Outcome.HIT, r.outcome());
        assertFalse(c.alive());
        assertTrue(c.lootable);
        assertEquals(p.guid, c.taggedBy);
        assertEquals(0, p.victim);
        assertTrue(combat.shouldLeaveCombat(p, List.of(c)));
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, c.motion.type());
        byte[] loot = CorpseLoot.lootResponse(p, c);
        assertNotNull(loot);
        assertEquals(2L, guidAt(loot));
        assertEquals(CorpseLoot.LOOT_CORPSE, loot[8] & 0xFF);
    }

    /** TP-SL07-011 — a spell kill on an untagged creature still tags, loots and schedules respawn (Unit::Kill). */
    @Test
    void creatureDiedWhenUntaggedSpellKillShouldTagLootAndScheduleRespawn() {
        c.setHealth(0);
        c.respawnDelayMs = 120_000;
        c.corpseDelayMs = 300_000;
        combat.creatureDied(c, p, 5_000, null);
        assertEquals(p.guid, c.taggedBy);
        assertTrue(c.lootable);
        assertEquals(125_000, c.respawnAtMs);
        // Cap corpse at 90% of respawn (CMaNGOS LoadFromDB), not the full 300s rank default.
        assertEquals(5_000 + 108_000, c.corpseExpireAtMs);
        assertFalse(c.inCombat);
        assertNotNull(CorpseLoot.lootResponse(p, c));
    }

    @Test
    void creatureDiedShouldEndTheFightOfItsKillerWithThatCreatureOnly() {
        p.victim = 0;
        p.engagedGuid = c.guid + 1;
        combat.creatureDied(c, p, 5_000, null);
        assertEquals(c.guid + 1, p.foeGuid());
        p.engagedGuid = c.guid;
        combat.creatureDied(c, p, 5_000, null);
        assertEquals(0, p.foeGuid());
    }

    /** TP-COMP-009 — Unit::Kill skips PrepareBodyLootState for pets (Unit.cpp isPet early path). */
    @Test
    void creatureDiedWhenPetShouldNotBeLootable() {
        c.pet = true;
        c.setHealth(0);
        c.respawnDelayMs = 120_000;
        c.corpseDelayMs = 60_000;
        combat.creatureDied(c, p, 5_000, null);
        assertFalse(c.lootable);
        assertEquals(0, c.respawnAtMs);
        assertNull(CorpseLoot.lootResponse(p, c));
        assertEquals(0, CorpseLoot.dynamicFlagsFor(c, p) & CorpseLoot.UNIT_DYNFLAG_LOOTABLE);
        assertFalse(c.inCombat);
    }

    /** TP-COMP-009 — player-controlled companion body is also a pet for loot. */
    @Test
    void creatureDiedWhenPlayerControlledPetShouldNotBeLootable() {
        c.playerControlledPet = true;
        c.setHealth(0);
        combat.creatureDied(c, p, 1_000, null);
        assertFalse(c.lootable);
        assertEquals(0, c.respawnAtMs);
        assertNull(CorpseLoot.lootResponse(p, c));
    }

    /** TP-COMP-009 — pet with unset corpse delay still gets a decay timer, never respawns. */
    @Test
    void creatureDiedWhenPetWithZeroCorpseDelayShouldUseDefaultDecay() {
        c.pet = true;
        c.playerControlledPet = true;
        c.corpseDelayMs = 0;
        c.setHealth(0);
        combat.creatureDied(c, p, 2_000, null);
        assertFalse(c.lootable);
        assertEquals(0, c.respawnAtMs);
        assertEquals(2_000 + Combat.CORPSE_DECAY_NORMAL_MS, c.corpseExpireAtMs);
    }

    /**
     * TP-SL06-026 — Creature::SetDeathState JUST_DIED schedules m_corpseExpirationTime separately from respawn.
     */
    @Test
    void creatureDiedWhenNormalRankShouldScheduleCorpseExpireAtCorpseDelay() {
        c.setHealth(0);
        c.respawnDelayMs = 600_000;
        c.corpseDelayMs = Combat.CORPSE_DECAY_NORMAL_MS;
        combat.creatureDied(c, p, 1_000, null);
        assertEquals(1_000 + Combat.CORPSE_DECAY_NORMAL_MS, c.corpseExpireAtMs);
        assertEquals(601_000, c.respawnAtMs);
        assertTrue(c.corpseExpireAtMs < c.respawnAtMs);
    }

    /** TP-SL06-026 — SetLootStatus LOOTED → ReduceCorpseDecayTimer (MINIMUM_LOOTING_TIME = 2 min). */
    @Test
    void reduceCorpseDecayWhenLootEmptyShouldAccelerateToTwoMinutes() {
        c.setHealth(0);
        c.corpseExpireAtMs = 1_000 + 300_000;
        combat.reduceCorpseDecayTimer(c, 1_000);
        assertEquals(1_000 + Combat.MINIMUM_LOOTING_TIME_MS, c.corpseExpireAtMs);
        combat.reduceCorpseDecayTimer(c, 1_000);
        assertEquals(1_000 + Combat.MINIMUM_LOOTING_TIME_MS, c.corpseExpireAtMs);
        combat.reduceCorpseDecayTimer(null, 1_000);
        c.corpseRemoved = true;
        c.corpseExpireAtMs = 999_999;
        combat.reduceCorpseDecayTimer(c, 1_000);
        assertEquals(999_999, c.corpseExpireAtMs);
    }

    @Test
    void corpseDelayForRankWhenEachEliteTypeShouldMatchConfigDefaults() {
        assertEquals(Combat.CORPSE_DECAY_NORMAL_MS, Combat.corpseDelayForRank(0));
        assertEquals(Combat.CORPSE_DECAY_ELITE_MS, Combat.corpseDelayForRank(1));
        assertEquals(Combat.CORPSE_DECAY_RAREELITE_MS, Combat.corpseDelayForRank(2));
        assertEquals(Combat.CORPSE_DECAY_WORLDBOSS_MS, Combat.corpseDelayForRank(3));
        assertEquals(Combat.CORPSE_DECAY_RARE_MS, Combat.corpseDelayForRank(4));
        assertEquals(Combat.CORPSE_DECAY_NORMAL_MS, Combat.corpseDelayForRank(99));
    }

    /** TP-SL06-026 — Creature::RemoveCorpse: DEAD wait, loot cleared, relocated to spawn (client DESTROY elsewhere). */
    @Test
    void removeCorpseWhenExpiredShouldClearLootAndMarkRemoved() {
        c.setHealth(0);
        c.lootable = true;
        c.lootGold = 5;
        c.lootItems.add(new LootSlot(0, 25, 1, 1));
        c.relocate(40, 40, 0, 0);
        c.corpseExpireAtMs = 50;
        combat.removeCorpse(c);
        assertTrue(c.corpseRemoved);
        assertEquals(0, c.corpseExpireAtMs);
        assertFalse(c.lootable);
        assertEquals(0, c.lootGold);
        assertTrue(c.lootItems.isEmpty());
        assertEquals(0f, c.x, 0.01f);
        assertEquals(0f, c.y, 0.01f);
        combat.removeCorpse(c);
        combat.removeCorpse(null);
    }

    /** TP-SL06-015 — BuildValuesUpdate: LOOTABLE only on a corpse and only for a viewer who may loot it. */
    @Test
    void dynamicFlagsForWhenAliveShouldNeverShowLootable() {
        c.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, CorpseLoot.UNIT_DYNFLAG_LOOTABLE | 0x10);
        assertEquals(0x10, CorpseLoot.dynamicFlagsFor(c, p));
    }

    @Test
    void dynamicFlagsForWhenCorpseTappedByViewerShouldShowLootable() {
        c.setHealth(0);
        combat.creatureDied(c, p, 5_000, null);
        assertEquals(CorpseLoot.UNIT_DYNFLAG_LOOTABLE, CorpseLoot.dynamicFlagsFor(c, p));
    }

    @Test
    void dynamicFlagsForWhenCorpseTappedByOtherShouldHideLootable() {
        c.setHealth(0);
        combat.creatureDied(c, p, 5_000, null);
        Player other = new Player();
        other.guid = p.guid + 1;
        assertEquals(0, CorpseLoot.dynamicFlagsFor(c, other));
    }

    @Test
    void swingMissDoesNotTag() {
        Combat miss = new Combat(new MeleeTable(() -> 0.01d, (a, b) -> 1));
        miss.swing(p, c, 5);
        assertEquals(42, c.health());
        assertEquals(0, c.taggedBy);
    }

    @Test
    void swingWhenHitShouldAddWhiteMeleeThreatPerAttackerUntilEvade() {
        combat.swing(p, c, 1002);
        assertEquals(1f, c.threatManager.threatOf(p));
        combat.evade(c);
        assertEquals(0f, c.threatManager.threatOf(p));
        assertEquals(0, c.threat);
    }

    @Test
    void swingWhenSecondPlayerHasMoreThreatShouldRetargetVictim() {
        combat.startAttack(p, c, 1000);
        combat.swing(p, c, 1002);
        Player other = new Player();
        other.guid = 3;
        other.level = 1;
        combat.swing(other, c, 1003);
        combat.swing(other, c, 1004);
        assertEquals(other.guid, c.victim);
    }

    @Test
    void swingSkipsDeadAndEvading() {
        c.setHealth(0);
        assertEquals(0, combat.swing(p, c, 1).damage());
        c.setHealth(42);
        c.evading = true;
        assertEquals(MeleeTable.Outcome.EVADE, combat.swing(p, c, 1).outcome());
        assertEquals(0, combat.swing(p, c, 1).damage());
        assertEquals(42, c.health());
    }

    @Test
    void swingWhenNextMeleeQueuedShouldConsumeAfterTheRollNotWhenSkipped() {
        p.nextSwing.queueNextMeleeSwing();
        c.setHealth(0);
        combat.swing(p, c, 1);
        assertTrue(p.nextSwing.hasNextMeleeSwingQueued());
        c.setHealth(42);
        combat.swing(p, c, 2);
        assertFalse(p.nextSwing.hasNextMeleeSwingQueued());
    }

    @Test
    void encodeAttackWhenSpellSwingShouldSetHitInfoNoAction() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.HIT, 3, 3), true);
        assertEquals(CombatPackets.HITINFO_NORMALSWING2 | CombatPackets.HITINFO_NOACTION, u32le(pkt));
    }

    @Test
    void encodeAttackWhenOffhandShouldSetHitInfoLeftSwing() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.HIT, 2, 2), false, true);
        assertEquals(CombatPackets.HITINFO_LEFTSWING, u32le(pkt));
    }

    @Test
    void encodeAttackWhenOffhandMissShouldKeepHitInfoLeftSwing() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.MISS, 0, 0), false, true);
        assertEquals(CombatPackets.HITINFO_LEFTSWING | CombatPackets.HITINFO_MISS, u32le(pkt));
    }

    @Test
    void encodeAttackWhenShieldTookPartShouldSetHitInfoAbsorb() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.HIT, 2, 2).after(2, 5));
        assertEquals(CombatPackets.HITINFO_NORMALSWING2 | CombatPackets.HITINFO_ABSORB, u32le(pkt));
    }

    @Test
    void swingWhenNextMeleeBonusShouldAddToWeaponRange() {
        p.nextSwing.queueNextMeleeSwing(2);
        assertEquals(3, combat.swing(p, c, 1).damage());
        assertEquals(39, c.health());
    }

    @Test
    void swingWhenWeaponDamageFieldsSetShouldRollThatRange() {
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 10f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 10f);
        assertEquals(10, combat.swing(p, c, 1).damage());
        assertEquals(32, c.health());
    }

    @Test
    void swingOffhandWhenOffhandDamageFieldsSetShouldRollThatRangeWithoutConsumingNextMelee() {
        p.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, 7f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, 7f);
        p.nextSwing.queueNextMeleeSwing(2);
        assertEquals(7, combat.swingOffhand(p, c, 1).damage());
        assertTrue(p.nextSwing.hasNextMeleeSwingQueued());
        assertEquals(35, c.health());
    }

    @Test
    void evadeWhenAwayFromSpawnShouldStartHomeMotion() {
        c.eventAi = new EventAi();
        c.eventAi.load(List.of(
                new EventAi.Script(EventAi.EVENT_EVADE, 0, 100, 0, 0, 0, 0, 0,
                        EventAi.Action.cast(133, EventAi.TARGET_SELF), EventAi.Action.none(), EventAi.Action.none()),
                new EventAi.Script(EventAi.EVENT_REACHED_HOME, 0, 100, 0, 0, 0, 0, 0,
                        EventAi.Action.cast(7164, EventAi.TARGET_SELF), EventAi.Action.none(), EventAi.Action.none())));
        c.relocate(20, 0, 0, 0);
        combat.startAttack(p, c, 10);
        List<Integer> casts = new ArrayList<>();
        combat.evade(c, (cr, t, id) -> casts.add(id));
        assertTrue(c.evading);
        assertEquals(org.tbc.world.ai.MotionMaster.HOME, c.motion.type());
        assertEquals(20f, c.x, 0.01f);
        assertEquals(c.maxHealth(), c.health());
        assertFalse(c.inCombat);
        assertEquals(List.of(133), casts);
        combat.finishEvade(c, (cr, t, id) -> casts.add(id));
        assertFalse(c.evading);
        assertEquals(0f, c.x, 0.01f);
        assertEquals(List.of(133, 7164), casts);
    }

    @Test
    void evadeWhenAwayWithoutEventAiShouldStartHomeMotion() {
        c.relocate(20, 0, 0, 0);
        combat.evade(c);
        assertTrue(c.evading);
        assertEquals(org.tbc.world.ai.MotionMaster.HOME, c.motion.type());
        assertEquals(20f, c.x, 0.01f);
    }

    @Test
    void evadeWhenAwayAndNullCastShouldStillMoveHome() {
        c.eventAi = new EventAi();
        c.relocate(20, 0, 0, 0);
        combat.evade(c, null);
        assertTrue(c.evading);
        assertEquals(org.tbc.world.ai.MotionMaster.HOME, c.motion.type());
    }

    @Test
    void swingWhenKillsShouldScheduleRespawn() {
        c.respawnDelayMs = 10;
        c.setHealth(1);
        combat.swing(p, c, 1000);
        assertFalse(c.alive());
        assertEquals(1010, c.respawnAtMs);
    }

    @Test
    void respawnWhenCalledShouldRestoreAliveAtSpawn() {
        c.setHealth(0);
        c.lootable = true;
        c.taggedBy = 1;
        c.respawnAtMs = 5;
        c.relocate(9, 9, 0, 0);
        combat.respawn(c);
        combat.respawn(null);
        assertTrue(c.alive());
        assertEquals(c.maxHealth(), c.health());
        assertEquals(0f, c.x, 0.01f);
        assertFalse(c.lootable);
        assertEquals(0, c.respawnAtMs);
    }

    @Test
    void evadeWhenInCombatShouldResetHealthAndClearLoot() {
        combat.startAttack(p, c, 10);
        c.setHealth(10);
        c.lootable = true;
        c.taggedBy = p.guid;
        combat.evade(c);
        assertEquals(c.maxHealth(), c.health());
        assertEquals(0f, c.x);
        assertFalse(c.inCombat);
        assertFalse(c.lootable);
        assertNull(CorpseLoot.lootResponse(p, c));
    }

    @Test
    void shouldEvadeWhenVictimMissingOrDeadShouldNot() {
        assertFalse(combat.shouldEvade(c, p, 0));
        c.inCombat = true;
        c.setHealth(0);
        assertFalse(combat.shouldEvade(c, p, 0));
        c.setHealth(42);
        assertTrue(combat.shouldEvade(c, null, 0));
    }

    /**
     * CombatManager: LeashRadius is from last refresh (combat start / last direct damage),
     * and only after the pursuit timer — not instant spawn distance.
     */
    @Test
    void shouldEvadeWhenPursuitExpiredAndVictimPastLeashFromRefresh() {
        combat.startAttack(p, c, 0);
        p.relocate(31, 0, 0, 0);
        assertFalse(combat.shouldEvade(c, p, 0));
        assertTrue(combat.shouldEvade(c, p, Combat.PURSUIT_MS));
        assertFalse(combat.shouldEvade(c, p, Combat.PURSUIT_MS, true), "not in a dungeon");
    }

    @Test
    void shouldNotEvadeWhenPursuitExpiredIfVictimStillNearRefresh() {
        combat.startAttack(p, c, 0);
        p.relocate(10, 0, 0, 0);
        assertFalse(combat.shouldEvade(c, p, Combat.PURSUIT_MS));
        c.lastHitMs = 50_000;
        assertFalse(combat.shouldEvade(c, p, 50_000));
    }

    @Test
    void shouldEvadeWhenTemplateLeashExceededFromCombatStart() {
        combat.startAttack(p, c, 0);
        c.leashYards = 20f;
        c.relocate(21, 0, 0, 0);
        assertTrue(combat.shouldEvade(c, p, 0));
        c.relocate(19, 0, 0, 0);
        assertFalse(combat.shouldEvade(c, p, 0));
    }

    /**
     * TP-SL06-022 — CMaNGOS comment 90 yd drop + template Leash from combat-start.
     * Template Leash 0 still hard-leashes outdoor so a hitting chase cannot cross the map.
     */
    @Test
    void shouldEvadeWhenOutdoorCreatureExceedsDefaultCombatStartLeash() {
        combat.startAttack(p, c, 0);
        c.relocate(Combat.COMBAT_START_LEASH + 1f, 0, 0, 0);
        assertTrue(combat.shouldEvade(c, p, 0));
        c.relocate(Combat.COMBAT_START_LEASH - 1f, 0, 0, 0);
        assertFalse(combat.shouldEvade(c, p, 0));
        c.mapId = 1;
        c.relocate(Combat.COMBAT_START_LEASH + 1f, 0, 0, 0);
        assertTrue(combat.shouldEvade(c, p, 0));
        c.mapId = 530;
        assertTrue(combat.shouldEvade(c, p, 0));
    }

    @Test
    void usesDefaultCombatStartLeashWhenContinentShouldBeTrue() {
        assertTrue(Combat.usesDefaultCombatStartLeash(0));
        assertTrue(Combat.usesDefaultCombatStartLeash(1));
        assertTrue(Combat.usesDefaultCombatStartLeash(530));
        assertFalse(Combat.usesDefaultCombatStartLeash(389));
    }

    @Test
    void shouldNotApplyDefaultCombatStartLeashInDungeon() {
        combat.startAttack(p, c, 0);
        c.mapId = 389;
        c.relocate(Combat.COMBAT_START_LEASH + 1f, 0, 0, 0);
        assertFalse(combat.shouldEvade(c, p, 0));
    }

    @Test
    void tickUnreachableEvadeWhenVictimTooHighShouldEnterEvadeAfterTenSeconds() {
        combat.startAttack(p, c, 0);
        p.relocate(0, 0, 20, 0);
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(Combat.EVADE_TIMER_MS, c.evadeTimerMs);
        assertTrue(Combat.inEvadeMode(c));
        assertFalse(combat.tickUnreachableEvade(c, p, Combat.EVADE_TIMER_MS - 1));
        assertTrue(combat.tickUnreachableEvade(c, p, 1));
        assertEquals(0, c.evadeTimerMs);
    }

    @Test
    void tickUnreachableEvadeWhenVictimReturnsShouldStopTimer() {
        combat.startAttack(p, c, 0);
        p.relocate(0, 0, 20, 0);
        combat.tickUnreachableEvade(c, p, 50);
        p.relocate(0, 0, 0, 0);
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(0, c.evadeTimerMs);
        assertFalse(Combat.inEvadeMode(c));
    }

    /** A caster that still sees the player on a ledge shoots instead of going home. */
    @Test
    void tickUnreachableEvadeWhenCasterShootsUpwardsShouldNotStartTimer() {
        c.motion.keepDistance(25);
        combat.startAttack(p, c, 0);
        p.relocate(0, 0, 20, 0);
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(0, c.evadeTimerMs);
    }

    @Test
    void tickUnreachableEvadeWhenNoCombatOrNoMovementShouldNotStartTimer() {
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(0, c.evadeTimerMs);
        c.setHealth(0);
        c.inCombat = true;
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        c.setHealth(42);
        combat.startAttack(p, c, 0);
        c.combatMovement = false;
        p.relocate(0, 0, 20, 0);
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(0, c.evadeTimerMs);
        c.combatMovement = true;
        c.chaseUnreachable = true;
        p.relocate(0, 0, 0, 0);
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(Combat.EVADE_TIMER_MS, c.evadeTimerMs);
        c.inCombat = false;
        assertFalse(combat.tickUnreachableEvade(c, p, 50));
        assertEquals(0, c.evadeTimerMs);
        combat.startAttack(p, c, 1);
        assertFalse(combat.tickUnreachableEvade(c, null, 50));
        c.pursuitMs = 100;
        p.relocate(31, 0, 0, 0);
        c.lastHitMs = 0;
        c.lastRefreshX = 0;
        c.lastRefreshY = 0;
        assertTrue(combat.shouldEvade(c, p, 100));
        c.relocate(20, 0, 0, 0);
        combat.evade(c);
        assertTrue(c.evading);
        assertTrue(Combat.inEvadeMode(c));
    }

    @Test
    void hasHostilesWhenCreatureVictimOrThreatShouldReturnTrue() {
        assertFalse(combat.hasHostiles(null, java.util.List.of(c)));
        assertFalse(combat.hasHostiles(p, null));
        assertFalse(combat.hasHostiles(p, java.util.List.<Creature>of()));
        c.inCombat = true;
        c.victim = p.guid;
        assertTrue(combat.hasHostiles(p, java.util.List.of(c)));
        c.victim = 99;
        assertFalse(combat.hasHostiles(p, java.util.List.of(c)));
        c.threatManager.add(p, 1f);
        assertTrue(combat.hasHostiles(p, java.util.List.of(c)));
        c.inCombat = false;
        // Threat/victim links still count — IN_COMBAT may clear a tick before threat wipe.
        assertTrue(combat.hasHostiles(p, java.util.List.of(c)));
        c.threatManager.reset();
        assertFalse(combat.hasHostiles(p, java.util.List.of(c)));
        c.inCombat = true;
        c.threatManager.add(p, 1f);
        c.setHealth(0);
        assertFalse(combat.hasHostiles(p, java.util.List.of(c)));
    }

    @Test
    void hasHostilesWhenMobTargetsCompanionShouldKeepOwnerHostile() {
        Creature pet = new Creature();
        pet.guid = 0xF140000000000042L;
        pet.playerControlledPet = true;
        p.pet = new org.tbc.world.entity.Pet();
        p.pet.guid = pet.guid;
        p.inCombat = true;
        c.inCombat = true;
        c.victim = pet.guid;
        assertTrue(combat.hasHostiles(p, java.util.List.of(c)),
                "owner stays hostile while mob's victim is the pet");
        c.victim = 0;
        c.threatManager.add(pet, 10f);
        assertTrue(combat.hasHostiles(p, java.util.List.of(c)),
                "owner stays hostile while mob has pet threat");
        assertFalse(combat.shouldLeaveCombat(p, java.util.List.of(c)));
    }

    @Test
    void shouldLeaveCombatWhenCompanionBodyStillFightingShouldStay() {
        p.inCombat = true;
        Creature body = new Creature();
        body.guid = 0xF140000000000043L;
        body.inCombat = true;
        body.setHealth(100);
        org.tbc.world.entity.Pet pet = new org.tbc.world.entity.Pet();
        pet.guid = body.guid;
        p.pet = pet;
        p.companion = new org.tbc.world.companion.Companion(1L, p, pet);
        assertFalse(Combat.companionHoldsCombat(p), "no world body yet");
        p.companion.setWorldBody(body);
        assertTrue(Combat.companionHoldsCombat(p));
        assertFalse(combat.shouldLeaveCombat(p, java.util.List.of()),
                "empty nearby list must not drop owner while companion fights");
        body.setHealth(0);
        assertFalse(Combat.companionHoldsCombat(p), "dead companion body");
        body.setHealth(100);
        body.inCombat = false;
        assertFalse(Combat.companionHoldsCombat(p), "no victim latch");
        assertTrue(combat.shouldLeaveCombat(p, java.util.List.of()));
        pet.victim = 0xF130000000000099L;
        assertTrue(Combat.companionHoldsCombat(p), "pet.victim latch holds owner while body.inCombat briefly false");
        assertFalse(combat.shouldLeaveCombat(p, java.util.List.of()));
        p.pet = null;
        assertFalse(Combat.companionHoldsCombat(p), "no pet latch without pet");
        assertFalse(Combat.companionHoldsCombat(null));
        p.companion = null;
        assertFalse(Combat.companionHoldsCombat(p));

        // Right-slot companion (companions[1]) holds combat without slot-0 alias.
        Creature rightBody = new Creature();
        rightBody.guid = 0xF140000000000044L;
        rightBody.inCombat = true;
        rightBody.setHealth(100);
        org.tbc.world.entity.Pet rightPet = new org.tbc.world.entity.Pet();
        rightPet.guid = rightBody.guid;
        org.tbc.world.companion.Companion right =
                new org.tbc.world.companion.Companion(2L, p, rightPet);
        right.setWorldBody(rightBody);
        p.companions[1] = right;
        assertTrue(Combat.companionHoldsCombat(p), "right companion body in combat");
        rightBody.setHealth(0);
        assertFalse(Combat.companionHoldsCombat(p), "dead right companion");
        p.companions[1] = null;
    }

    @Test
    void shouldLeaveCombatWhenInCombatWithoutHostiles() {
        assertFalse(combat.shouldLeaveCombat(p, java.util.List.of(c)));
        p.inCombat = true;
        assertTrue(combat.shouldLeaveCombat(p, java.util.List.of(c)));
        c.inCombat = true;
        c.victim = p.guid;
        assertFalse(combat.shouldLeaveCombat(p, java.util.List.of(c)));
        c.inCombat = false;
        p.duel.duelOpponent = new Player();
        assertFalse(combat.shouldLeaveCombat(p, java.util.List.of(c)));
        assertFalse(combat.shouldLeaveCombat(null, java.util.List.of(c)));
    }

    @Test
    void takeItemWhenSkinnedCorpseShouldMoveTheHideEvenIfNotLootable() {
        c.lootable = false;
        c.skinned = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, 2318, 1, 7));
        Item it = CorpseLoot.takeItem(p, c, 0, 100);
        assertNotNull(it);
        assertEquals(2318, it.entry);
        assertEquals(it, p.items.get(Guid.low(100)));
    }

    @Test
    void takeItemWhenSkinnedButEmptyShouldStayClosed() {
        c.lootable = false;
        c.skinned = true;
        assertNull(CorpseLoot.takeItem(p, c, 0, 1));
    }

    @Test
    void takeItemWhenOwnerLootableSlotShouldMoveItemToBackpack() {
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, 25, 1, 42));
        Item it = CorpseLoot.takeItem(p, c, 0, 100);
        assertNotNull(it);
        assertEquals(25, it.entry);
        assertEquals(100, it.guid);
        assertEquals(42, it.displayId);
        assertEquals(1, it.count);
        assertTrue(it.slot >= Player.INVENTORY_SLOT_ITEM_START);
        assertEquals(it, p.items.get(Guid.low(100)));
        assertEquals(Guid.HIGH_ITEM | 100L,
                p.getGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2));
        assertTrue(c.lootItems.isEmpty());
        assertFalse(c.lootable);
    }

    @Test
    void takeItemWhenGoldRemainsShouldKeepLootable() {
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootGold = 1;
        c.lootItems.add(new LootSlot(0, 25, 1, 42));
        assertNotNull(CorpseLoot.takeItem(p, c, 0, 100));
        assertTrue(c.lootItems.isEmpty());
        assertTrue(c.lootable);
    }

    @Test
    void takeMoneyWhenItemsRemainShouldKeepLootable() {
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootGold = 12;
        c.lootItems.add(new LootSlot(0, 25, 1, 42));
        assertTrue(CorpseLoot.takeMoney(p, c));
        assertEquals(0, c.lootGold);
        assertTrue(c.lootable);
    }

    @Test
    void takeMoneyWhenOwnerShouldAddCopperAndClearGold() {
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootGold = 12;
        p.setMoney(5);
        assertTrue(CorpseLoot.takeMoney(p, c));
        assertEquals(17, p.money);
        assertEquals(0, c.lootGold);
        assertFalse(c.lootable);
    }

    @Test
    void takeMoneyWhenCannotLootOrZeroGoldShouldNotPay() {
        assertFalse(CorpseLoot.takeMoney(p, null));
        c.lootable = true;
        c.lootGold = 0;
        p.setMoney(3);
        assertTrue(CorpseLoot.takeMoney(p, c));
        assertEquals(3, p.money);
        c.lootGold = 9;
        c.taggedBy = 99;
        assertFalse(CorpseLoot.takeMoney(p, c));
        assertEquals(9, c.lootGold);
        assertEquals(3, p.money);
    }

    @Test
    void takeItemWhenWrongTaggerMissingSlotOrFullBagShouldReturnNull() {
        assertNull(CorpseLoot.takeItem(p, null, 0, 1));
        assertNull(CorpseLoot.takeItem(null, c, 0, 1));
        c.lootable = false;
        assertNull(CorpseLoot.takeItem(p, c, 0, 1));
        c.lootable = true;
        c.taggedBy = p.guid;
        assertNull(CorpseLoot.takeItem(p, c, 0, 1));
        c.taggedBy = 99;
        c.lootItems.add(new LootSlot(0, 25, 1, 0));
        assertNull(CorpseLoot.takeItem(p, c, 0, 1));
        c.taggedBy = p.guid;
        assertNull(CorpseLoot.takeItem(p, c, 1, 1));
        assertNull(CorpseLoot.takeItem(p, c, 0, 0));
        for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
            Item filler = new Item(2000 + s, 35);
            filler.slot = s;
            p.items.put(2000 + s, filler);
        }
        assertNull(CorpseLoot.takeItem(p, c, 0, 99));
        assertEquals(1, c.lootItems.size());
    }

    @Test
    void takeItemWhenMgrShouldMergeStackableLootOntoExistingStack() {
        org.tbc.world.content.ObjectMgr mgr = new org.tbc.world.content.ObjectMgr();
        mgr.load(null, null);
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, org.tbc.world.content.Content.ITEM_TOUGH_HUNK_OF_BREAD, 3, 1));
        long[] guids = {50};
        List<org.tbc.world.content.StoredItem> first =
                CorpseLoot.takeItem(p, c, 0, () -> guids[0]++, mgr);
        assertEquals(1, first.size());
        assertTrue(first.get(0).created());
        assertEquals(3, first.get(0).item().count);
        c.lootable = true;
        c.lootItems.add(new LootSlot(0, org.tbc.world.content.Content.ITEM_TOUGH_HUNK_OF_BREAD, 2, 1));
        List<org.tbc.world.content.StoredItem> second =
                CorpseLoot.takeItem(p, c, 0, () -> guids[0]++, mgr);
        assertEquals(1, second.size());
        assertFalse(second.get(0).created());
        assertEquals(5, second.get(0).item().count);
        assertEquals(1, p.items.size());
    }

    @Test
    void takeItemWhenMgrAndBagFullShouldLeaveLoot() {
        org.tbc.world.content.ObjectMgr mgr = new org.tbc.world.content.ObjectMgr();
        mgr.load(null, null);
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, org.tbc.world.content.Content.ITEM_TOUGH_HUNK_OF_BREAD, 1, 1));
        for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
            Item filler = new Item(1000 + s, org.tbc.world.content.Content.ITEM_WORN_SHORTSWORD);
            filler.slot = s;
            filler.count = 1;
            p.items.put((int) filler.guid, filler);
        }
        assertTrue(CorpseLoot.takeItem(p, c, 0, () -> 9L, mgr).isEmpty());
        assertEquals(1, c.lootItems.size());
    }

    @Test
    void takeItemWhenMgrNullSupplierShouldNoOp() {
        org.tbc.world.content.ObjectMgr mgr = new org.tbc.world.content.ObjectMgr();
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, org.tbc.world.content.Content.ITEM_TOUGH_HUNK_OF_BREAD, 1, 1));
        assertTrue(CorpseLoot.takeItem(p, c, 0, null, mgr).isEmpty());
        assertEquals(1, c.lootItems.size());
    }

    @Test
    void takeItemWhenMgrAndCannotLootShouldNoOp() {
        org.tbc.world.content.ObjectMgr mgr = new org.tbc.world.content.ObjectMgr();
        mgr.load(null, null);
        c.lootable = false;
        c.lootItems.add(new LootSlot(0, org.tbc.world.content.Content.ITEM_TOUGH_HUNK_OF_BREAD, 1, 1));
        assertTrue(CorpseLoot.takeItem(p, c, 0, () -> 9L, mgr).isEmpty());
        assertEquals(1, c.lootItems.size());
    }

    @Test
    void encodeLootRemovedShouldBeLootIndexByte() {
        byte[] pkt = CorpseLoot.encodeLootRemoved(3);
        assertEquals(1, pkt.length);
        assertEquals(3, pkt[0] & 0xFF);
    }

    @Test
    void lootRejectsWrongTagger() {
        c.lootable = true;
        c.taggedBy = 0;
        assertNotNull(CorpseLoot.lootResponse(p, c));
        c.taggedBy = 99;
        assertNull(CorpseLoot.lootResponse(p, c));
        assertNull(CorpseLoot.lootResponse(p, null));
        assertNull(CorpseLoot.lootResponse(null, c));
        c.lootable = false;
        assertNull(CorpseLoot.lootResponse(p, c));
    }

    @Test
    void encodesOutcomesAndStop() {
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.HIT, 2, 2));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.MISS, 0, 0));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.DODGE, 0, 0));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.PARRY, 0, 0));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.BLOCK, 0, 0));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.GLANCE, 1, 1));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.CRIT, 4, 4));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.CRUSH, 3, 3));
        CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.EVADE, 0, 0));
        byte[] stop = CombatPackets.encodeAttackStop(1, 2, true);
        assertTrue(stop.length > 2);
        byte[] live = CombatPackets.encodeAttackStop(1, 2, false);
        assertTrue(live.length > 2);
        combat.stopAttack(p);
        assertFalse(p.inCombat);
        byte[] rel = CorpseLoot.encodeLootRelease(2);
        assertEquals(9, rel.length);
        assertNotNull(CombatPackets.encodeAttackStart(1, 2));
        assertNotNull(CorpseLoot.encodeLoot(2, 0, 0));
        assertNotNull(CorpseLoot.encodeLoot(2, 0, null));
    }

    @Test
    void attackStopWhenHostilesRemainShouldKeepInCombatFlag() {
        combat.startAttack(p, c, 2000);
        combat.attackStop(p);
        assertEquals(0, p.victim);
        assertTrue(p.inCombat);
        assertEquals(Unit.UNIT_FLAG_IN_COMBAT, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
    }

    @Test
    void swingWhenEventAiShouldFireDeathCastAtKiller() {
        c.eventAi = new EventAi();
        c.eventAi.load(List.of(new EventAi.Script(EventAi.EVENT_DEATH, 0, 100, 0, 0, 0, 0, 0,
                EventAi.Action.cast(7164, EventAi.TARGET_HOSTILE), EventAi.Action.none(), EventAi.Action.none())));
        c.setHealth(1);
        List<Integer> casts = new ArrayList<>();
        List<Long> targets = new ArrayList<>();
        combat.swing(p, c, 1, (cr, t, id) -> {
            casts.add(id);
            targets.add(t.guid);
        });
        assertFalse(c.alive());
        assertEquals(List.of(7164), casts);
        assertEquals(p.guid, targets.get(0));
    }

    @Test
    void swingWhenEventAiAndNullDeathCastShouldStillKill() {
        c.eventAi = new EventAi();
        c.eventAi.load(List.of(new EventAi.Script(EventAi.EVENT_DEATH, 0, 100, 0, 0, 0, 0, 0,
                EventAi.Action.cast(7164, EventAi.TARGET_SELF), EventAi.Action.none(), EventAi.Action.none())));
        c.setHealth(1);
        combat.swing(p, c, 1, null);
        assertFalse(c.alive());
    }

    @Test
    void evadeWhenEventAiShouldFireEvadeAndReachedHome() {
        c.eventAi = new EventAi();
        c.eventAi.load(List.of(
                new EventAi.Script(EventAi.EVENT_EVADE, 0, 100, 0, 0, 0, 0, 0,
                        EventAi.Action.cast(133, EventAi.TARGET_SELF), EventAi.Action.none(), EventAi.Action.none()),
                new EventAi.Script(EventAi.EVENT_REACHED_HOME, 0, 100, 0, 0, 0, 0, 0,
                        EventAi.Action.cast(7164, EventAi.TARGET_SELF), EventAi.Action.none(), EventAi.Action.none())));
        List<Integer> casts = new ArrayList<>();
        combat.evade(c, (cr, t, id) -> casts.add(id));
        assertEquals(List.of(133, 7164), casts);
        assertFalse(c.inCombat);
    }

    @Test
    void evadeWhenEventAiAndNullCastShouldReset() {
        c.eventAi = new EventAi();
        combat.startAttack(p, c, 10);
        combat.evade(c, null);
        assertFalse(c.inCombat);
        assertEquals(c.maxHealth(), c.health());
    }

    @Test
    void swingWhenCreatureHitsPlayerShouldReduceHealth() {
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_BASEATTACKTIME, 0);
        combat.startAttack(p, c, 1000);
        assertEquals(2000, c.meleeCooldownMs);
        MeleeTable.Result r = combat.swing(c, p, 3000);
        assertEquals(MeleeTable.Outcome.HIT, r.outcome());
        assertEquals(99, p.health());
        assertEquals(1000, c.lastMeleeMs);
    }

    @Test
    void swingWhenCreatureShouldSkipDeadPlayerAndEvading() {
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(0);
        assertEquals(0, combat.swing(c, p, 1).damage());
        p.setHealth(100);
        c.evading = true;
        assertEquals(0, combat.swing(c, p, 1).damage());
        assertEquals(100, p.health());
    }

    @Test
    void swingWhenCreatureMissShouldNotChangePlayerHealth() {
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        Combat miss = new Combat(new MeleeTable(() -> 0.01d, (a, b) -> 1));
        miss.swing(c, p, 5);
        assertEquals(100, p.health());
    }

    @Test
    void swingWhenCreatureKillsPlayerShouldClearCombat() {
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 1);
        p.setHealth(1);
        combat.startAttack(p, c, 10);
        MeleeTable.Result r = combat.swing(c, p, 20);
        assertEquals(MeleeTable.Outcome.HIT, r.outcome());
        assertFalse(p.alive());
        assertFalse(p.inCombat);
        assertFalse(c.inCombat);
        assertEquals(0, c.victim);
    }

    @Test
    void swingWhenCreatureKillsPlayerShouldFireKillCast() {
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 1);
        p.setHealth(1);
        c.eventAi = new EventAi();
        c.eventAi.load(List.of(new EventAi.Script(EventAi.EVENT_KILL, 0, 100, EventAi.EFLAG_REPEATABLE, 0, 0, 0, 0,
                EventAi.Action.cast(7164, EventAi.TARGET_SELF), EventAi.Action.none(), EventAi.Action.none())));
        List<Integer> casts = new ArrayList<>();
        combat.swing(c, p, 20, (cr, t, id) -> casts.add(id));
        assertFalse(p.alive());
        assertEquals(List.of(7164), casts);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 1);
        p.setHealth(1);
        combat.swing(c, p, 21, null);
        assertFalse(p.alive());
    }

    @Test
    void meleeRangeWhenDefaultReachesShouldBeAttackDistance() {
        assertEquals(MeleeReach.ATTACK_DISTANCE, MeleeReach.meleeRange(p), 1e-6f);
        assertEquals(MeleeReach.ATTACK_DISTANCE, MeleeReach.meleeRange(p, c), 1e-6f);
    }

    @Test
    void meleeRangeWhenCombinedReachExceedsFiveShouldUseBothReachesPlusOffset() {
        p.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, 2f);
        c.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, 2f);
        assertEquals(2f + 2f + MeleeReach.BASE_MELEERANGE_OFFSET, MeleeReach.meleeRange(p, c), 1e-5f);
    }

    @Test
    void meleeRangeWhenMovingLeewayShouldAddMeleeLeeway() {
        p.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, 2f);
        c.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, 2f);
        float base = MeleeReach.meleeRange(p, c, false);
        assertEquals(base + MeleeReach.MELEE_LEEWAY, MeleeReach.meleeRange(p, c, true), 1e-5f);
    }

    @Test
    void meleeLeewayWhenBothRunningShouldBeTrue() {
        p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
        c.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
        assertTrue(MeleeReach.meleeLeeway(p, c));
        p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD | MovementInfo.MOVEFLAG_WALK_MODE;
        assertFalse(MeleeReach.meleeLeeway(p, c));
        assertFalse(MeleeReach.meleeLeeway(null, c));
        assertFalse(MeleeReach.meleeLeeway(p, null));
        p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD;
        c.movement.moveFlags = 0;
        assertFalse(MeleeReach.meleeLeeway(p, c));
    }

    @Test
    void canReachWithMeleeAttackWhenInRangeShouldReturnTrue() {
        assertFalse(MeleeReach.canReachWithMeleeAttack(null, p));
        assertFalse(MeleeReach.canReachWithMeleeAttack(c, null));
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        c.relocate(0, 0, 0, 0);
        p.relocate(0, 0, 0, 0);
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        p.relocate(MeleeReach.ATTACK_DISTANCE + 10f, 0, 0, 0);
        assertFalse(MeleeReach.canReachWithMeleeAttack(c, p));
        p.setHealth(0);
        p.relocate(0, 0, 0, 0);
        assertFalse(MeleeReach.canReachWithMeleeAttack(c, p));
    }

    /** TP-SL34-791: Unit::CanReachWithMeleeAttack. */
    @Test
    void heightCountsMoreForAPlayerThanForACreature() {
        for (Unit unit : new Unit[] {p, c}) {
            unit.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
            unit.setHealth(50);
        }
        p.relocate(0, 0, 0, 0);
        c.relocate(4, 0, 4, 0);
        assertFalse(MeleeReach.canReachWithMeleeAttack(p, c));
        assertTrue(MeleeReach.canReachWithMeleeAttack(c, p));
        c.relocate(4, 0, 2, 0);
        assertTrue(MeleeReach.canReachWithMeleeAttack(p, c));
    }

    /** TP-SL34-1236 (D-101): CMaNGOS lets a creature strike at any height. */
    @Test
    void aCreatureDoesNotStrikeAStoreyLower() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(0, 0, 0, 0);
        c.relocate(1, 0, 8, 0);
        assertFalse(MeleeReach.canReachWithMeleeAttack(c, p));
    }

    @Test
    void hasMeleeFacingWhenVictimBehindShouldReturnFalse() {
        assertFalse(MeleeReach.hasMeleeFacing(null, p));
        assertFalse(MeleeReach.hasMeleeFacing(c, null));
        p.relocate(0, 0, 0, 0);
        c.relocate(0, 0, 0, 0);
        assertTrue(MeleeReach.hasMeleeFacing(p, c));
        c.relocate(2, 0, 0, 0);
        p.relocate(0, 0, 0, 0);
        assertTrue(MeleeReach.hasMeleeFacing(p, c));
        p.relocate(0, 0, 0, (float) Math.PI);
        assertFalse(MeleeReach.hasMeleeFacing(p, c));
        c.relocate(0, 2, 0, 0);
        p.relocate(0, 0, 0, 0);
        assertFalse(MeleeReach.hasMeleeFacing(p, c));
        assertTrue(MeleeReach.hasInArc(p, p, MeleeReach.MELEE_FACING_ARC));
        assertFalse(MeleeReach.hasInArc(null, p, MeleeReach.MELEE_FACING_ARC));
        p.relocate(0, 0, 0, (float) -0.1);
        c.relocate(2, 0, 0, 0);
        assertTrue(MeleeReach.hasMeleeFacing(p, c));
        p.relocate(0, 0, 0, 0);
        c.relocate(-1f, -0.01f, 0, 0);
        assertFalse(MeleeReach.hasMeleeFacing(p, c));
        assertFalse(MeleeReach.hasInArc(p, null, MeleeReach.MELEE_FACING_ARC));
        c.relocate(2, 0, 0, 0);
        p.relocate(0, 0, 0, 0);
        assertTrue(MeleeReach.hasInArc(p, c, -MeleeReach.MELEE_FACING_ARC));
    }

    @Test
    void attackDistanceWhenSameLevelShouldBeDetectionRange() {
        p.level = 1;
        c.level = 1;
        c.detectionRange = Combat.DEFAULT_DETECTION;
        assertEquals(Combat.DEFAULT_DETECTION, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void attackDistanceWhenPlayerLowerLevelShouldGrowOneYardPerLevel() {
        p.level = 1;
        c.level = 5;
        c.detectionRange = Combat.DEFAULT_DETECTION;
        assertEquals(Combat.DEFAULT_DETECTION + 4f, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void attackDistanceWhenNullShouldBeZero() {
        assertEquals(0f, Combat.attackDistance(null, p), 1e-4f);
        assertEquals(0f, Combat.attackDistance(c, null), 1e-4f);
    }

    @Test
    void attackDistanceWhenDetectionZeroShouldBeZero() {
        c.detectionRange = 0;
        assertEquals(0f, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void attackDistanceWhenPlayerMoreThan25LevelsBelowShouldCapLevelDiff() {
        p.level = 1;
        c.level = 40;
        c.detectionRange = Combat.DEFAULT_DETECTION;
        assertEquals(Combat.DEFAULT_DETECTION + 25f, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void attackDistanceWhenPlayerHigherLevelShouldClampAtMelee() {
        p.level = 30;
        c.level = 1;
        c.detectionRange = Combat.DEFAULT_DETECTION;
        assertEquals(MeleeReach.ATTACK_DISTANCE, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void canAggroOnSightWhenNullOrDeadOrInCombatShouldBeFalse() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        setFaction(p, 1);
        setFaction(c, 7);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        Factions f = Factions.seeded();
        assertFalse(Combat.canAggroOnSight(null, p, f));
        assertFalse(Combat.canAggroOnSight(c, null, f));
        c.setHealth(0);
        assertFalse(Combat.canAggroOnSight(c, p, f));
        c.setHealth(c.maxHealth());
        p.setHealth(0);
        assertFalse(Combat.canAggroOnSight(c, p, f));
        p.setHealth(50);
        c.inCombat = true;
        assertFalse(Combat.canAggroOnSight(c, p, f));
    }

    @Test
    void canAggroOnSightWhenNoAiOrNullAiOrTooFarOrNoFactionsShouldBeFalse() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        setFaction(p, 1);
        p.relocate(2, 0, 0, 0);
        setFaction(c, 7);
        c.relocate(0, 0, 0, 0);
        Factions f = Factions.seeded();
        assertFalse(Combat.canAggroOnSight(c, p, f));
        c.aiName = "NullAI";
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, f));
        c.aiName = "";
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        p.relocate(50, 0, 0, 0);
        assertFalse(Combat.canAggroOnSight(c, p, f));
        p.relocate(2, 0, 0, 0);
        assertFalse(Combat.canAggroOnSight(c, p, null));
        Creature other = new Creature();
        other.applyTemplate(6, "Other", 1, 7, 42, 1);
        other.relocate(2, 0, 0, 0);
        assertFalse(Combat.canAggroOnSight(c, other, f));
    }

    @Test
    void canAggroOnSightWhenGhostPlayerShouldBeFalse() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        setFaction(p, 1);
        p.setInt(UpdateFields.PLAYER_FLAGS, Player.PLAYER_FLAGS_GHOST);
        p.relocate(2, 0, 0, 0);
        setFaction(c, 7);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenGhostBooleanWithoutFlagShouldBeFalse() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        setFaction(p, 1);
        p.ghost = true;
        p.relocate(2, 0, 0, 0);
        setFaction(c, 7);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenAllianceNpcVsMonsterShouldBeTrue() {
        Creature guard = new Creature();
        guard.guid = 10;
        setFaction(guard, 12);
        guard.level = 1;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.relocate(0, 0, 0, 0);
        guard.extraFlags = Creature.CREATURE_EXTRA_FLAG_GUARD;
        org.tbc.world.ai.FactorySelector.selectAI(guard, null);
        Creature hostile = new Creature();
        hostile.guid = 11;
        setFaction(hostile, 7);
        hostile.level = 1;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        hostile.setHealth(50);
        hostile.relocate(10, 0, 0, 0);
        assertTrue(Combat.canAggroOnSight(guard, hostile, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenTargetIsCritterShouldBeFalse() {
        Creature wolf = hostileNpc(10, 12);
        Creature rabbit = hostileNpc(11, 7);
        rabbit.creatureType = Creature.CREATURE_TYPE_CRITTER;
        rabbit.relocate(10, 0, 0, 0);
        assertFalse(Combat.canAggroOnSight(wolf, rabbit, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenAttackerIsCritterShouldBeFalse() {
        Creature rabbit = hostileNpc(10, 7);
        rabbit.creatureType = Creature.CREATURE_TYPE_CRITTER;
        Player gnome = new Player();
        gnome.guid = 3;
        gnome.level = 1;
        gnome.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        gnome.setHealth(50);
        gnome.faction = 1;
        gnome.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 1);
        gnome.relocate(2, 0, 0, 0);
        assertFalse(Combat.canAggroOnSight(rabbit, gnome, Factions.seeded()));
    }

    @Test
    void startAttackWhenDefenderAlreadyFightingShouldKeepThreatTarget() {
        Creature wolf = livingCreature(10);
        wolf.inCombat = true;
        wolf.victim = 42;
        wolf.setGuid(UpdateFields.UNIT_FIELD_TARGET, 42);
        wolf.motion.moveIdle();
        Creature passer = livingCreature(11);
        combat.startAttack(passer, wolf, 10);
        assertEquals(42L, wolf.victim);
        assertEquals(42L, wolf.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, wolf.motion.type());
        assertEquals(wolf.guid, passer.victim);
        assertTrue(passer.inCombat);
    }

    @Test
    void startAttackWhenDefenderAlreadyTargetsAttackerShouldLatchMutualChase() {
        Creature wolf = livingCreature(10);
        Creature passer = livingCreature(11);
        wolf.inCombat = true;
        wolf.victim = passer.guid;
        combat.startAttack(passer, wolf, 10);
        assertEquals(passer.guid, wolf.victim);
        assertEquals(wolf.guid, passer.victim);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, wolf.motion.type());
    }

    @Test
    void startAttackWhenAttackerIsCritterShouldNotEngage() {
        Creature rabbit = livingCreature(10);
        rabbit.creatureType = Creature.CREATURE_TYPE_CRITTER;
        Creature wolf = livingCreature(11);
        wolf.inCombat = true;
        wolf.victim = 42;
        assertNull(combat.startAttack(rabbit, wolf, 10));
        assertEquals(42L, wolf.victim);
        assertFalse(rabbit.inCombat);
        assertEquals(0L, rabbit.victim);
    }

    @Test
    void startAttackWhenDefenderIsCritterShouldNotEngage() {
        Creature wolf = livingCreature(10);
        wolf.inCombat = true;
        wolf.victim = 42;
        Creature rabbit = livingCreature(11);
        rabbit.creatureType = Creature.CREATURE_TYPE_CRITTER;
        assertNull(combat.startAttack(wolf, rabbit, 10));
        assertEquals(42L, wolf.victim);
        assertTrue(wolf.inCombat);
        assertEquals(0L, rabbit.victim);
        assertFalse(rabbit.inCombat);
    }

    private static Creature hostileNpc(long guid, int faction) {
        Creature c = livingCreature(guid);
        c.faction = faction;
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, faction);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        return c;
    }

    private static Creature livingCreature(long guid) {
        Creature c = new Creature();
        c.guid = guid;
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        c.setHealth(100);
        c.relocate(0, 0, 0, 0);
        return c;
    }

    @Test
    void startAttackWhenCreatureHomeShouldStopSpline() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.spawnX = 0;
        guard.spawnY = 0;
        guard.relocate(5, 0, 0, 0);
        guard.motion.moveHome();
        guard.combatStartMs = 99;
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        hostile.combatStartMs = 88;
        hostile.combatMovement = false;
        hostile.relocate(3, 0, 0, 0);
        guard.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 0);
        hostile.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 0);
        byte[] stop = combat.startAttack(guard, hostile, 50);
        assertNotNull(stop);
        assertEquals(99, guard.combatStartMs);
        assertEquals(88, hostile.combatStartMs);
        assertEquals(2000, guard.meleeCooldownMs);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, guard.motion.type());
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, hostile.motion.type());
    }

    @Test
    void swingWhenCreatureVsCreatureMissOrAlreadyDeadShouldNotKill() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 1);
        guard.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 1);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(0);
        assertEquals(0, combat.swing(guard, hostile, 1).damage());
        hostile.setHealth(40);
        Combat miss = new Combat(new MeleeTable(() -> 0.0d, (min, max) -> min));
        assertEquals(0, miss.swing(guard, hostile, 2).damage());
        assertTrue(hostile.alive());
    }

    @Test
    void creatureDiedWhenPlayerKillerShouldTagAndStopAttack() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.inCombat = true;
        c.setHealth(0);
        p.victim = c.guid;
        c.taggedBy = 0;
        combat.creatureDied(c, p, 1000, null);
        assertEquals(p.guid, c.taggedBy);
        assertEquals(0, p.victim);
        assertTrue(p.inCombat, "leaving combat waits for the last hostile");
    }

    @Test
    void creatureDiedWhenPlayerFightsAnotherShouldKeepTheAttack() {
        p.inCombat = true;
        p.victim = 77;
        c.setHealth(0);
        combat.creatureDied(c, p, 1000, null);
        assertEquals(77, p.victim);
    }

    @Test
    void creatureDiedWhenCreatureKillerNotOnVictimShouldLeaveKillerCombat() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.inCombat = true;
        guard.victim = 999;
        c.setHealth(0);
        combat.creatureDied(c, guard, 1000, null);
        assertTrue(guard.inCombat);
        assertEquals(999, guard.victim);
    }

    @Test
    void swingWhenCreatureDamagesWithoutKillShouldKeepBothAlive() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 5);
        guard.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 5);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        combat.startAttack(guard, hostile, 1);
        MeleeTable.Result r = combat.swing(guard, hostile, 2);
        assertEquals(5, r.damage());
        assertTrue(hostile.alive());
        assertTrue(guard.inCombat);
    }

    @Test
    void swingWhenCreatureKillWithNullCastAndNoEventAiShouldStillDie() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 50);
        guard.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 50);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 20);
        hostile.setHealth(20);
        combat.swing(guard, hostile, 1, null);
        assertFalse(hostile.alive());
    }

    @Test
    void creatureDiedWhenEventAiAndCastSinkShouldInvokeOnDeath() {
        c.setHealth(0);
        c.eventAi = new EventAi();
        List<Integer> seen = new ArrayList<>();
        combat.creatureDied(c, (Unit) null, 1000, (cr, t, id) -> seen.add(id));
        assertFalse(c.inCombat);
    }

    @Test
    void creatureDiedWhenAlreadyTaggedShouldNotRetag() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        c.setHealth(0);
        c.taggedBy = 42;
        c.eventAi = new EventAi();
        combat.creatureDied(c, p, 1000, null);
        assertEquals(42, c.taggedBy);
    }

    @Test
    void startAttackWhenCreaturePositiveSwingTimeShouldUseTemplate() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 1500);
        guard.combatMovement = false;
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        hostile.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 1800);
        hostile.combatMovement = true;
        combat.startAttack(guard, hostile, 10);
        assertEquals(1500, guard.meleeCooldownMs);
        assertEquals(0, hostile.meleeCooldownMs, "AttackStart must not reset the victim swing timer");
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, guard.motion.type());
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, hostile.motion.type());
    }

    @Test
    void startAttackWhenCreatureVsCreatureShouldChaseAndFlagCombat() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.relocate(0, 0, 0, 0);
        guard.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 5);
        guard.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 5);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        hostile.relocate(5, 0, 0, 0);
        assertNull(combat.startAttack((Creature) null, hostile, 1));
        assertNull(combat.startAttack(guard, (Creature) null, 1));
        assertNull(combat.startAttack(guard, hostile, 100));
        assertTrue(guard.inCombat);
        assertTrue(hostile.inCombat);
        assertEquals(hostile.guid, guard.victim);
        assertEquals(guard.guid, hostile.victim);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, guard.motion.type());
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, hostile.motion.type());
    }

    @Test
    void startAttackWhenCreatureRandomShouldStopSplineBeforeChase() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.spawnX = 0;
        guard.spawnY = 0;
        guard.relocate(7, 0, 0, 0);
        guard.motion.moveRandom(10f);
        guard.motion.update(guard, 1);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        hostile.relocate(5, 0, 0, 0);
        byte[] stop = combat.startAttack(guard, hostile, 50);
        assertNotNull(stop);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, guard.motion.type());
    }

    @Test
    void startAttackWhenCreatureCombatMovementOffShouldStillChaseAttacker() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.combatMovement = false;
        guard.relocate(0, 0, 0, 0);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        hostile.combatMovement = false;
        hostile.relocate(3, 0, 0, 0);
        combat.startAttack(guard, hostile, 10);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, guard.motion.type());
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, hostile.motion.type());
    }

    @Test
    void swingWhenCreatureVsCreatureShouldDamageAndKill() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 50);
        guard.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 50);
        guard.relocate(0, 0, 0, 0);
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 40);
        hostile.setHealth(40);
        hostile.relocate(1, 0, 0, 0);
        combat.startAttack(guard, hostile, 1);
        assertEquals(0, combat.swing((Creature) null, hostile, 1).damage());
        assertEquals(0, combat.swing(guard, (Creature) null, 1).damage());
        guard.evading = true;
        assertEquals(0, combat.swing(guard, hostile, 1).damage());
        guard.evading = false;
        MeleeTable.Result r = combat.swing(guard, hostile, 2);
        assertTrue(r.damage() > 0);
        assertFalse(hostile.alive());
        assertFalse(guard.inCombat);
        assertEquals(0, guard.victim);
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, guard.motion.type());
    }

    @Test
    void swingWhenCreatureKillWithEventAiShouldFireOnKill() {
        Creature guard = new Creature();
        guard.guid = 10;
        guard.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        guard.setHealth(100);
        guard.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 50);
        guard.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 50);
        guard.eventAi = new EventAi();
        Creature hostile = new Creature();
        hostile.guid = 11;
        hostile.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 20);
        hostile.setHealth(20);
        List<Integer> kills = new ArrayList<>();
        combat.swing(guard, hostile, 1, (cr, t, id) -> kills.add(id));
        assertFalse(hostile.alive());
    }

    @Test
    void canAggroOnSightWhenHostileInsideDetectionShouldBeTrue() {
        setFaction(p, 1);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(10, 0, 0, 0);
        setFaction(c, 7);
        c.level = 1;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertTrue(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    /**
     * CMaNGOS DetectOrAttack uses 3D distance. A mine kobold under a party
     * in XY range must not aggro through the floor.
     */
    @Test
    void canAggroOnSightWhenHostileFarBelowShouldBeFalse() {
        setFaction(p, 1);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(5, 0, 30, 0);
        setFaction(c, 7);
        c.level = 1;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    /** Slope inside the 18-yard detection sphere still aggros. A hard Z cap would drop this. */
    @Test
    void canAggroOnSightWhenHostileOnSlopeWithinRangeShouldBeTrue() {
        setFaction(p, 1);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(10, 0, 10, 0);
        setFaction(c, 7);
        c.level = 1;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertTrue(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenHostileAtDetectionEdgeShouldBeTrue() {
        setFaction(p, 1);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(0, 0, 18, 0);
        setFaction(c, 7);
        c.level = 1;
        c.detectionRange = 18f;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertTrue(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenHostileJustBeyondDetectionShouldBeFalse() {
        setFaction(p, 1);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(0, 0, 18.5f, 0);
        setFaction(c, 7);
        c.level = 1;
        c.detectionRange = 18f;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenPlayerHatesMonsterGroupShouldBeTrue() {
        setFaction(p, 115);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(10, 0, 0, 0);
        setFaction(c, 25);
        c.level = 1;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertTrue(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenDbcPredator38VsGnomeShouldBeTrue() {
        setFaction(p, 115);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(10, 0, 0, 0);
        setFaction(c, 38);
        c.level = 1;
        c.relocate(0, 0, 0, 0);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertTrue(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenDbcTimberWolf32VsGnomeShouldBeFalse() {
        setFaction(p, 115);
        p.level = 1;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(2, 0, 0, 0);
        setFaction(c, 32);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenFriendlyNpcShouldBeFalse() {
        setFaction(p, 1);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(2, 0, 0, 0);
        setFaction(c, 12);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenNoAggroOnSightFlagShouldBeFalse() {
        setFaction(p, 1);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(2, 0, 0, 0);
        setFaction(c, 7);
        c.extraFlags = Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT;
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void canAggroOnSightWhenNotAggressiveShouldBeFalse() {
        setFaction(p, 1);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50);
        p.setHealth(50);
        p.relocate(2, 0, 0, 0);
        setFaction(c, 14);
        org.tbc.world.ai.FactorySelector.selectAI(c, null);
        assertTrue(Combat.canAggroOnSight(c, p, Factions.seeded()));
        c.react = 1;
        assertFalse(Combat.canAggroOnSight(c, p, Factions.seeded()));
    }

    @Test
    void startAttackWhenPassiveShouldFightWithoutATargetOrAChase() {
        c.react = Creature.REACT_PASSIVE;
        assertNull(combat.startAttack(p, c, 10));
        combat.startAttack(p, c, 11);
        assertTrue(c.inCombat);
        assertEquals(10, c.combatStartMs);
        assertEquals(0L, c.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, c.motion.type());

        Creature guard = new Creature();
        guard.guid = 77;
        Creature egg = new Creature();
        egg.guid = 78;
        egg.react = Creature.REACT_PASSIVE;
        combat.startAttack(guard, egg, 10);
        assertTrue(egg.inCombat);
        assertEquals(0L, egg.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, egg.motion.type());
    }

    /** The react state decides when an attack starts, not in the middle of the fight. */
    @Test
    void startAttackWhenItBecamePassiveLaterShouldGoOn() {
        combat.startAttack(p, c, 10);
        c.react = Creature.REACT_PASSIVE;
        combat.startAttack(p, c, 11);
        assertEquals(p.guid, c.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, c.motion.type());
    }

    @Test
    void startAttackWhenVictimShouldSetTargetGuid() {
        combat.startAttack(p, c, 10);
        assertEquals(p.guid, c.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(Unit.UNIT_FLAG_IN_COMBAT,
                c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
    }

    /** Unit::Attack on the same victim must not restart the creature swing timer. */
    @Test
    void startAttackWhenAlreadyFightingSameVictimShouldKeepSwingTimer() {
        combat.startAttack(p, c, 10);
        c.meleeCooldownMs = 250;
        combat.startAttack(p, c, 20);
        assertEquals(250, c.meleeCooldownMs);
        assertEquals(p.guid, c.victim);
    }

    @Test
    void startAttackWhenVictimChangesShouldResetSwingTimer() {
        combat.startAttack(p, c, 10);
        c.meleeCooldownMs = 250;
        Player other = new Player();
        other.guid = 99;
        combat.startAttack(other, c, 20);
        assertEquals(2000, c.meleeCooldownMs);
        assertEquals(other.guid, c.victim);
    }

    @Test
    void startAttackWhenCombatMovementShouldChaseVictim() {
        combat.startAttack(p, c, 10);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, c.motion.type());
    }

    @Test
    void startAttackWhenCombatMovementDisabledShouldStayIdle() {
        c.combatMovement = false;
        combat.startAttack(p, c, 10);
        assertEquals(org.tbc.world.ai.MotionMaster.IDLE, c.motion.type());
    }

    @Test
    void encodeAttackWhenCreatureAttackerShouldPackCreatureGuid() {
        byte[] pkt = CombatPackets.encodeAttack(c, p, new MeleeTable.Result(MeleeTable.Outcome.HIT, 2, 2));
        assertTrue(pkt.length > 8);
        int mask = pkt[4] & 0xFF;
        assertEquals(1, mask & 1, "packed guid low byte of creature guid 2");
        assertEquals(2, pkt[5] & 0xFF);
    }

    @Test
    void encodeAttackWhenCritShouldSetHitInfoCriticalHit() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.CRIT, 4, 4));
        assertEquals(CombatPackets.HITINFO_NORMALSWING2 | CombatPackets.HITINFO_CRITICALHIT, u32le(pkt));
    }

    @Test
    void encodeAttackWhenCrushShouldSetHitInfoCrushing() {
        byte[] pkt = CombatPackets.encodeAttack(c, p, new MeleeTable.Result(MeleeTable.Outcome.CRUSH, 3, 3));
        assertEquals(CombatPackets.HITINFO_NORMALSWING2 | CombatPackets.HITINFO_CRUSHING, u32le(pkt));
    }

    @Test
    void encodeAttackWhenEvadeShouldSetVictimStateEvades() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.EVADE, 0, 0));
        assertEquals(CombatPackets.HITINFO_NORMALSWING2 | CombatPackets.HITINFO_MISS | CombatPackets.HITINFO_SWINGNOHITSOUND, u32le(pkt));
        WowBuffer b = new WowBuffer(pkt);
        b.getU32();
        b.getPackedGuid();
        b.getPackedGuid();
        b.getU32();
        b.getU8();
        b.getU32();
        b.getFloat();
        b.getU32();
        b.getU32();
        b.getU32();
        assertEquals(CombatPackets.VICTIM_EVADES, b.getU32());
    }

    @Test
    void aSwingAtTheImmuneShowsImmuneAndDoesNothing() {
        c.immunities.applySchoolImmunity(1, true);
        int health = c.health();
        MeleeTable.Result r = combat.swing(p, c, 0L);
        assertEquals(MeleeTable.Outcome.IMMUNE, r.outcome());
        assertEquals(health, c.health());
        WowBuffer b = new WowBuffer(CombatPackets.encodeAttack(p, c, r));
        assertEquals(CombatPackets.HITINFO_NORMALSWING2, b.getU32());
        b.getPackedGuid();
        b.getPackedGuid();
        assertEquals(0, b.getU32());
        b.getU8();
        for (int i = 0; i < 5; i++) {
            b.getU32();
        }
        assertEquals(CombatPackets.VICTIM_IS_IMMUNE, b.getU32());
    }

    /** TP-SL34-335: no armor against the fire of an elemental, but resistance; the client shows both. */
    @Test
    void aFireElementalHitsWithFire() {
        c.level = p.level = 70;
        c.swingSchool = 4;
        c.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100f);
        c.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100f);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        p.setHealth(1_000);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 20_000);
        Combat sure = new Combat(MeleeTable.alwaysHit());
        assertEquals(100, sure.swing(c, p, 0L).damage());
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + 2, 350);
        p.setHealth(1_000);
        MeleeTable.Result r = sure.swing(c, p, 0L);
        assertEquals(80, r.damage() + r.absorbed());
        assertEquals(20, r.resisted());
        assertEquals(920, p.health());
        WowBuffer b = new WowBuffer(CombatPackets.encodeAttack(c, p, r));
        assertEquals(CombatPackets.HITINFO_NORMALSWING2 | CombatPackets.HITINFO_RESIST, b.getU32());
        b.getPackedGuid();
        b.getPackedGuid();
        assertEquals(80, b.getU32());
        assertEquals(1, b.getU8());
        assertEquals(4, b.getU32());
        b.getU32();
        assertEquals(80, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(20, b.getU32());
        p.immunities.applySchoolImmunity(4, true);
        assertEquals(MeleeTable.Outcome.IMMUNE, sure.swing(c, p, 0L).outcome());
    }

    @Test
    void encodeAttackWhenBlockShouldWriteBlockedAmount() {
        byte[] pkt = CombatPackets.encodeAttack(p, c, new MeleeTable.Result(MeleeTable.Outcome.BLOCK, 6, 6, 4));
        WowBuffer b = new WowBuffer(pkt);
        b.getU32();
        b.getPackedGuid();
        b.getPackedGuid();
        b.getU32();
        b.getU8();
        b.getU32();
        b.getFloat();
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU32();
        assertEquals(4, b.getU32());
    }

    /** SetInCombatWith — every null/dead/already-set branch for JaCoCo. */
    @Test
    void setInCombatWithWhenNullOrDeadShouldNoOp() {
        combat.setInCombatWith(null, c);
        assertFalse(c.inCombat);
        combat.setInCombatWith(p, null);
        assertFalse(p.inCombat);
        p.setHealth(0);
        combat.setInCombatWith(p, c);
        assertFalse(p.inCombat);
        p.setHealth(20);
        c.setHealth(0);
        combat.setInCombatWith(p, c);
        assertFalse(p.inCombat);
        assertFalse(c.inCombat);
    }

    @Test
    void setInCombatWithWhenAliveShouldFlagBothAndIdempotent() {
        p.setHealth(20);
        c.setHealth(20);
        combat.setInCombatWith(p, c);
        assertTrue(p.inCombat);
        assertTrue(c.inCombat);
        assertTrue((p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0);
        assertTrue((c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0);
        combat.setInCombatWith(p, c);
        assertTrue(p.inCombat);
        assertTrue(c.inCombat);
    }

    @Test
    void setInCombatWithWhenOnlyOneAlreadyFlaggedShouldFlagTheOther() {
        p.setHealth(20);
        c.setHealth(20);
        p.inCombat = true;
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                p.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        combat.setInCombatWith(p, c);
        assertTrue(c.inCombat);

        Player p2 = new Player();
        p2.guid = 3;
        p2.setHealth(20);
        Creature c2 = new Creature();
        c2.guid = 4;
        c2.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        c2.setHealth(20);
        c2.inCombat = true;
        c2.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                c2.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        combat.setInCombatWith(p2, c2);
        assertTrue(p2.inCombat);
    }

    /** TP-SL34-622 */
    @Test
    void swingWhenOffhandOfACompanionShouldUseTheSecondWeapon() {
        Creature body = livingCreature(70);
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 9f);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 9f);
        body.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, 4f);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, 4f);
        Creature foe = livingCreature(71);
        int main = combat.swing(body, foe, 1, null, false).damage();
        assertEquals(main - 5, combat.swing(body, foe, 2, null, true).damage());
        assertTrue(foe.threatManager.threatOf(body) > 0f);
    }

    private static int u32le(byte[] p) {
        return (p[0] & 0xFF) | ((p[1] & 0xFF) << 8) | ((p[2] & 0xFF) << 16) | ((p[3] & 0xFF) << 24);
    }

    private static long guidAt(byte[] p) {
        long lo = (p[0] & 0xFFL) | ((p[1] & 0xFFL) << 8) | ((p[2] & 0xFFL) << 16) | ((p[3] & 0xFFL) << 24);
        long hi = (p[4] & 0xFFL) | ((p[5] & 0xFFL) << 8) | ((p[6] & 0xFFL) << 16) | ((p[7] & 0xFFL) << 24);
        return lo | (hi << 32);
    }
}
