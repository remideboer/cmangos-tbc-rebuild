package org.tbc.world.combat;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.DamageRage;
import org.tbc.world.spell.DamageShields;
import org.tbc.world.spell.DamageThreat;
import org.tbc.world.spell.SchoolAbsorbs;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * The course of an ordinary fight: who may attack whom, a swing, a kill, and a creature that gives up and walks home.
 *
 * <p>Changes when: the rules for starting, keeping up or ending a fight change. How a blow lands belongs in
 * {@link MeleeTable}, whether it can reach in {@link MeleeReach}, and what a corpse holds in the {@code loot} package.
 * <p>Works with: {@link MeleeTable} (rolls a blow), {@link ThreatManager} (whom a creature attacks), {@link Relations}
 * (friend or enemy), {@link NpcEvents} (tells scripts about a fight), {@code MeleeHitService} (carries a blow out in
 * the world).
 */
public final class Combat {
    /** CMaNGOS CONFIG_FLOAT_LEASH_RADIUS — victim 2d from last refresh after pursuit. */
    public static final float LEASH_RADIUS = 30f;
    /**
     * Outdoor combat-start hard leash when template Leash is 0.
     * CMaNGOS CombatManager comment: drop combat at 90 yd; template Leash is the same check.
     */
    public static final float COMBAT_START_LEASH = 90f;
    /** CMaNGOS CombatManager::StartEvadeTimer. */
    public static final int EVADE_TIMER_MS = 10_000;
    /** CMaNGOS Unit::UpdateMeleeAttackingState swingError timer. */
    public static final int SWING_ERROR_RETRY_MS = 100;
    public static final int SWING_ERROR_NONE = 0;
    public static final int SWING_ERROR_NOT_IN_RANGE = 1;
    public static final int SWING_ERROR_BAD_FACING = 2;
    /** CMaNGOS Unit::GetDetectionRange default / same-level aggro. */
    public static final float DEFAULT_DETECTION = 18f;
    public static final int PURSUIT_MS = 15_000;
    /** CMaNGOS CONFIG_UINT32_CORPSE_DECAY_NORMAL (seconds → ms). */
    public static final int CORPSE_DECAY_NORMAL_MS = 300_000;
    public static final int CORPSE_DECAY_ELITE_MS = 600_000;
    public static final int CORPSE_DECAY_RAREELITE_MS = 1_200_000;
    public static final int CORPSE_DECAY_WORLDBOSS_MS = 3_600_000;
    public static final int CORPSE_DECAY_RARE_MS = 900_000;
    /** CMaNGOS Creature.h MINIMUM_LOOTING_TIME — accel after empty loot. */
    public static final int MINIMUM_LOOTING_TIME_MS = 120_000;

    private final MeleeTable table;
    private final DoubleSupplier skillChanceRoll;
    private final Practice practice = new Practice();
    /** The world replaces this with the rules of its own spells. */
    public DamageThreat threat = new DamageThreat();

    public Combat() {
        this(MeleeTable.DEFAULT);
    }

    public Combat(MeleeTable table) {
        this(table, () -> ThreadLocalRandom.current().nextDouble());
    }

    public Combat(MeleeTable table, DoubleSupplier skillChanceRoll) {
        this.table = table;
        this.skillChanceRoll = skillChanceRoll;
        this.practice.roll(skillChanceRoll);
    }

    /** CMaNGOS Unit::GetAttackDistance (rate 1; MOD_DETECT_RANGE on creature). */
    public static float attackDistance(Creature c, Unit target) {
        if (c == null || target == null) {
            return 0f;
        }
        float dist = c.detectionRange;
        if (dist == 0f) {
            return 0f;
        }
        int levelDif = target.level - c.level;
        if (levelDif < -25) {
            levelDif = -25;
        }
        dist -= levelDif;
        dist += c.concealment.detectRangeBonus();
        dist += target.concealment.detectedRangeBonus();
        if (dist < MeleeReach.ATTACK_DISTANCE) {
            dist = MeleeReach.ATTACK_DISTANCE;
        }
        return dist;
    }

    /** CMaNGOS UnitAI::MoveInLineOfSight + DetectOrAttack (without the stealth alert). */
    public static boolean canAggroOnSight(Creature c, Unit target, Factions factions) {
        if (c == null || target == null || !c.alive() || !target.alive() || c.inCombat) {
            return false;
        }
        if (c.ai == null || !c.ai.aggroOnSight()) {
            return false;
        }
        if (c.react != Creature.REACT_AGGRESSIVE
                || (c.extraFlags & Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT) != 0) {
            return false;
        }
        if (target instanceof Player pl
                && (pl.getInt(UpdateFields.PLAYER_FLAGS) & Player.PLAYER_FLAGS_GHOST) != 0) {
            return false;
        }
        if (factions == null) {
            return false;
        }
        if (!Relations.canInitiateAttack(c) || !Relations.canAttack(c, target, factions)) {
            return false;
        }
        // A faction of the reputation pane does not start a fight over a player's At War box.
        boolean redBar = !factions.judges(c, target) && factions.reaction(target, c) == FactionTemplate.REP_HOSTILE;
        FactionTemplate self = factions.template(c);
        if (self != null && self.isNeutralToAll() && !redBar) {
            return false;
        }
        if (!redBar && !Relations.canAttackOnSight(c, target, factions)) {
            return false;
        }
        return c.distance3d(target) <= attackDistance(c, target) && StealthSight.notices(c, target);
    }

    /**
     * CMaNGOS AttackStart → Mutate(Chase) → StopMoving when clearing OOC generators.
     * @return MonsterMoveStop payload when RANDOM/HOME was interrupted; otherwise null
     */
    public byte[] startAttack(Player p, Creature c, long nowMs) {
        // Unit::Attack on the same victim does not restart the creature swing timer.
        boolean alreadyFightingVictim = c.inCombat && c.victim == p.guid;
        boolean refuses = c.refusesAttack();
        p.inCombat = true;
        p.victim = c.guid;
        c.inCombat = true;
        c.victim = p.guid;
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, refuses ? 0L : p.guid);
        p.setGuid(UpdateFields.UNIT_FIELD_TARGET, c.guid);
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        p.addAttacker(c);
        c.lastMeleeMs = nowMs;
        refreshCombatTimer(c, nowMs);
        if (!alreadyFightingVictim) {
            int swing = c.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_BASEATTACKTIME);
            c.meleeCooldownMs = swing > 0 ? swing : 2000;
        }
        if (refuses) {
            markCombatStart(c, nowMs);
            return null;
        }
        byte[] stopMove = null;
        int motion = c.motion.type();
        if (motion == org.tbc.world.ai.MotionMaster.RANDOM || motion == org.tbc.world.ai.MotionMaster.HOME) {
            stopMove = c.motion.stop(c);
        }
        markCombatStart(c, nowMs);
        if (c.chases()) {
            c.motion.moveChase(p);
        } else {
            c.motion.moveIdle();
        }
        return stopMove;
    }

    /**
     * CMaNGOS AttackStart between two creatures (guard DetectOrAttack a hostile NPC).
     * @return MonsterMoveStop for the attacker when RANDOM/HOME was interrupted
     */
    public byte[] startAttack(Creature attacker, Creature victim, long nowMs) {
        if (attacker == null || victim == null) {
            return null;
        }
        if (attacker.isCritter() || victim.isCritter()) {
            return null;
        }
        attacker.inCombat = true;
        attacker.victim = victim.guid;
        attacker.setGuid(UpdateFields.UNIT_FIELD_TARGET, victim.guid);
        attacker.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                attacker.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        attacker.lastMeleeMs = nowMs;
        refreshCombatTimer(attacker, nowMs);
        attacker.meleeCooldownMs = swingMs(attacker);
        byte[] stopMove = null;
        int motion = attacker.motion.type();
        if (motion == org.tbc.world.ai.MotionMaster.RANDOM || motion == org.tbc.world.ai.MotionMaster.HOME) {
            stopMove = attacker.motion.stop(attacker);
        }
        markCombatStart(attacker, nowMs);
        attacker.motion.moveChase(victim);
        if (keepsThreatTarget(victim, attacker)) {
            return stopMove;
        }
        boolean refuses = victim.refusesAttack();
        victim.inCombat = true;
        victim.victim = attacker.guid;
        victim.setGuid(UpdateFields.UNIT_FIELD_TARGET, refuses ? 0L : attacker.guid);
        victim.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                victim.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        refreshCombatTimer(victim, nowMs);
        markCombatStart(victim, nowMs);
        if (victim.chases()) {
            victim.motion.moveChase(attacker);
        }
        return stopMove;
    }

    private static void markCombatStart(Creature c, long nowMs) {
        if (c.combatStartMs == 0) {
            c.combatStartMs = nowMs;
            c.combatStartX = c.x;
            c.combatStartY = c.y;
        }
    }

    /**
     * Defender already hates a different unit. Sight aggro must not replace that target;
     * damage updates the victim through the threat list.
     */
    private static boolean keepsThreatTarget(Creature victim, Creature attacker) {
        return victim.victim != 0 && victim.victim != attacker.guid;
    }

    private static int swingMs(Creature c) {
        int swing = c.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        if (swing > 0) {
            return swing;
        }
        return 2000;
    }

    /** ProcSkillsAndReactives: a shot can raise the skill with the bow or gun. */
    void shotTrains(Player shooter) {
        shooter.skills.updateCombatSkills(false, Unit.RANGED_ATTACK, skillChanceRoll);
    }

    public void stopAttack(Player p) {
        p.inCombat = false;
        attackStop(p);
        clearCombatVisual(p);
    }

    /**
     * CMaNGOS Unit::SetInCombatWith — dealer and victim take the IN_COMBAT flag so spirit HP regen
     * and combat mana (INTERRUPT rate) apply even when the creature was already fighting.
     */
    public void setInCombatWith(Player p, Creature c) {
        if (p == null || c == null || !p.alive() || !c.alive()) {
            return;
        }
        if (!p.inCombat) {
            p.inCombat = true;
            p.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    p.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        }
        if (!c.inCombat) {
            c.inCombat = true;
            c.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        }
    }

    /**
     * CMaNGOS Unit::AttackStop (CMSG_ATTACKSTOP). Stops melee swinging; CombatStop /
     * HandleExitCombat still owns leaving UNIT_FLAG_IN_COMBAT when hostiles are gone.
     */
    public void attackStop(Player p) {
        p.victim = 0;
        p.engagedGuid = 0;
    }

    /**
     * CMaNGOS HostileRefManager::getSize — a living in-combat creature still hates this player
     * or their companion/pet (threat and victim stay on the pet body while the owner remains in combat).
     */
    public boolean hasHostiles(Player p, Iterable<Creature> creatures) {
        if (p == null || creatures == null) {
            return false;
        }
        for (Creature c : creatures) {
            if (!c.alive()) {
                continue;
            }
            // Victim/threat links keep combat even if IN_COMBAT was cleared early on the mob.
            if (c.victim == p.guid || c.threatManager.threatOf(p) > 0f) {
                return true;
            }
            if (org.tbc.world.companion.CompanionService.fightsPetOf(p, c)) {
                return true;
            }
        }
        return false;
    }

    /**
     * CMaNGOS CombatManager player path: IN_COMBAT and empty HostileRefManager → HandleExitCombat.
     * Duel partners are player hostiles (not on the creature threat list). A living companion still
     * in combat also keeps the owner flagged (pet tanks while owner threat is zero).
     */
    public boolean shouldLeaveCombat(Player p, Iterable<Creature> creatures) {
        return p != null && p.inCombat && p.duel.duelOpponent == null
                && !hasHostiles(p, creatures)
                && !companionHoldsCombat(p);
    }

    /**
     * Companion still fighting — owner must not HandleExitCombat yet.
     * Hold while the body is flagged in combat, or while {@code pet.victim} is still latched
     * (covers one-tick clearCombatMotion races between swings).
     */
    static boolean companionHoldsCombat(Player p) {
        if (p == null) {
            return false;
        }
        boolean livingBody = false;
        for (org.tbc.world.companion.Companion c : p.companions) {
            Creature body = c == null ? null : c.worldBody();
            if (body == null || !body.alive()) {
                continue;
            }
            livingBody = true;
            if (body.inCombat) {
                return true;
            }
        }
        if (!livingBody && p.companion != null) {
            Creature body = p.companion.worldBody();
            if (body != null && body.alive()) {
                livingBody = true;
                if (body.inCombat) {
                    return true;
                }
            }
        }
        return livingBody && org.tbc.world.companion.CompanionService.companionHasVictim(p);
    }

    public MeleeTable.Result swing(Player p, Creature c, long nowMs) {
        return swing(p, c, nowMs, EventAi.NOOP);
    }

    public MeleeTable.Result swingOffhand(Player p, Creature c, long nowMs) {
        return swing(p, c, nowMs, EventAi.NOOP, true);
    }

    public MeleeTable.Result swing(Player p, Creature c, long nowMs, EventAi.SpellCast deathCast) {
        return swing(p, c, nowMs, deathCast, false);
    }

    public MeleeTable.Result swing(Player p, Creature c, long nowMs, EventAi.SpellCast deathCast, boolean offhand) {
        if (!c.alive()) {
            return new MeleeTable.Result(MeleeTable.Outcome.MISS, 0, 0);
        }
        int min = offhand ? offhandMin(p) : meleeMin(p);
        int max = offhand ? offhandMax(p) : meleeMax(p);
        int bonus = offhand ? 0 : p.nextSwing.queuedNextMeleeBonus();
        int spell = offhand ? 0 : DamageThreat.nextSwing(p);
        MeleeTable.Result r = land(p, c, table.rollOne(p, c, min + bonus, max + bonus, offhand));
        if (!offhand) {
            p.nextSwing.consumeNextMeleeSwing();
        }
        // ProcSkillsAndReactives attacker path vs creature (not player/critter).
        if (Practice.teaches(c)) {
            p.skills.updateCombatSkills(false, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK, skillChanceRoll);
        }
        if (r.damage() > 0) {
            float hate = threat.swing(p, r.threat(), spell);
            c.threat += hate;
            c.threatManager.add(p, hate);
            c.victim = c.threatManager.nextVictim(c, p);
            refreshCombatTimer(c, nowMs);
            if (c.taggedBy == 0) {
                c.taggedBy = p.guid;
            }
            DamageShields.proc(c, p, threat);
        }
        if (!c.alive()) {
            creatureDied(c, p, nowMs, deathCast);
        }
        return r;
    }

    /** Unit::Kill for a creature victim (any damage type): combat stop, lootable, respawn timer, EventAI death. */
    public byte[] creatureDied(Creature c, Player killer, long nowMs, EventAi.SpellCast deathCast) {
        return creatureDied(c, (Unit) killer, nowMs, deathCast);
    }

    public byte[] creatureDied(Creature c, Unit killer, long nowMs, EventAi.SpellCast deathCast) {
        if (killer instanceof Player p && c.taggedBy == 0) {
            c.taggedBy = p.guid;
        }
        c.inCombat = false;
        // CMaNGOS Unit::Kill: pets skip PrepareBodyLootState and return before world respawn.
        boolean petVictim = c.diesAsPet();
        c.lootable = c.leavesLoot(petVictim);
        c.victim = 0;
        c.corpseRemoved = false;
        if (petVictim) {
            c.respawnAtMs = 0;
            c.corpseExpireAtMs = nowMs + Math.max(1, c.corpseDelayMs > 0 ? c.corpseDelayMs : CORPSE_DECAY_NORMAL_MS);
        } else {
            int capped = Math.max(1, Math.max(1, c.respawnDelayMs) * 9 / 10);
            int corpseMs = Math.min(Math.max(1, c.corpseDelayMs), capped);
            c.corpseExpireAtMs = nowMs + corpseMs;
            c.respawnAtMs = nowMs + Math.max(1, c.respawnDelayMs);
        }
        // SetDeathState JUST_DIED → StopMoving (sync spline, idle). Callers broadcast the bytes.
        byte[] stop = c.motion.stop(c);
        clearCombatVisual(c);
        if (killer instanceof Player p) {
            // Unit::Kill stops the attack on the dead one only; CombatManager ends the fight without hostiles.
            if (p.victim == c.guid) {
                attackStop(p);
            } else if (p.engagedGuid == c.guid) {
                p.engagedGuid = 0;
            }
        } else if (killer instanceof Creature k && k.victim == c.guid) {
            k.inCombat = false;
            k.victim = 0;
            clearCombatVisual(k);
            k.motion.moveIdle();
        }
        NpcEvents.death(c, killer, deathCast);
        // Unit::Kill ends with CombatStop: a creature that comes back hates nobody, or it would hold its killers in combat.
        c.threatManager.reset();
        c.threat = 0;
        c.combatStartMs = 0;
        return stop;
    }

    /**
     * CMaNGOS Creature::ReduceCorpseDecayTimer — empty loot / non-skinnable LOOTED accelerates to 2 min.
     */
    public void reduceCorpseDecayTimer(Creature c, long nowMs) {
        if (c == null || c.corpseRemoved) {
            return;
        }
        long accel = nowMs + MINIMUM_LOOTING_TIME_MS;
        if (c.corpseExpireAtMs > accel) {
            c.corpseExpireAtMs = accel;
        }
    }

    /**
     * CMaNGOS Creature::RemoveCorpse — DEAD wait at spawn; client DESTROY is sent by World.
     */
    public void removeCorpse(Creature c) {
        if (c == null || c.corpseRemoved) {
            return;
        }
        c.corpseExpireAtMs = 0;
        c.corpseRemoved = true;
        c.lootable = false;
        c.clearLoot();
        c.taggedBy = 0;
        c.relocate(c.spawnX, c.spawnY, c.spawnZ, c.spawnO);
        c.motion.moveIdle();
    }

    /** Rank → CONFIG_UINT32_CORPSE_DECAY_* (CreatureEliteType). */
    public static int corpseDelayForRank(int rank) {
        return switch (rank) {
            case 1 -> CORPSE_DECAY_ELITE_MS;
            case 2 -> CORPSE_DECAY_RAREELITE_MS;
            case 3 -> CORPSE_DECAY_WORLDBOSS_MS;
            case 4 -> CORPSE_DECAY_RARE_MS;
            default -> CORPSE_DECAY_NORMAL_MS;
        };
    }

    public MeleeTable.Result swing(Creature attacker, Player victim, long nowMs) {
        return swing(attacker, victim, nowMs, EventAi.NOOP);
    }

    public MeleeTable.Result swing(Creature attacker, Player victim, long nowMs, EventAi.SpellCast killCast) {
        if (!victim.alive() || attacker.evading) {
            return new MeleeTable.Result(MeleeTable.Outcome.MISS, 0, 0);
        }
        MeleeTable.Result r = land(attacker, victim, table.rollOne(attacker, victim, meleeMin(attacker), meleeMax(attacker)));
        // ProcSkillsAndReactives victim defense path vs creature attacker.
        victim.skills.updateCombatSkills(true, Unit.BASE_ATTACK, skillChanceRoll);
        if (r.struck()) {
            refreshCombatTimer(attacker, nowMs);
            DamageShields.proc(victim, attacker, threat);
        }
        if (!victim.alive()) {
            attacker.inCombat = false;
            attacker.victim = 0;
            clearCombatVisual(attacker);
            stopAttack(victim);
            NpcEvents.blowKilled(attacker, victim, killCast);
        }
        return r;
    }

    /** Creature→creature white swing (guard / faction NPC vs hostile). */
    public MeleeTable.Result swing(Creature attacker, Creature victim, long nowMs) {
        return swing(attacker, victim, nowMs, EventAi.NOOP);
    }

    public MeleeTable.Result swing(Creature attacker, Creature victim, long nowMs, EventAi.SpellCast deathCast) {
        return swing(attacker, victim, nowMs, deathCast, false);
    }

    /** {@code offhand}: the second weapon of a companion. */
    public MeleeTable.Result swing(Creature attacker, Creature victim, long nowMs, EventAi.SpellCast deathCast,
            boolean offhand) {
        if (attacker == null || victim == null || !victim.alive() || attacker.evading) {
            return new MeleeTable.Result(MeleeTable.Outcome.MISS, 0, 0);
        }
        MeleeTable.Result r = land(attacker, victim, table.rollOne(attacker, victim,
                offhand ? offhandMin(attacker) : meleeMin(attacker),
                offhand ? offhandMax(attacker) : meleeMax(attacker), offhand));
        practice.ability(attacker, victim, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK);
        if (r.damage() > 0) {
            victim.threatManager.add(attacker, threat.swing(attacker, r.threat(),
                    offhand ? 0 : DamageThreat.nextSwing(attacker)));
            refreshCombatTimer(attacker, nowMs);
            refreshCombatTimer(victim, nowMs);
        }
        if (!victim.alive()) {
            creatureDied(victim, attacker, nowMs, deathCast);
            NpcEvents.blowKilled(attacker, victim, deathCast);
        }
        return r;
    }

    /** Whether a blow in the back dazes {@code victim}. */
    public boolean dazes(Creature attacker, Unit victim) {
        return table.dazes(attacker, victim);
    }

    /** Unit::CalculateAbsorbAndResist and DealDamage for a white swing: shields first, then health. */
    private MeleeTable.Result land(Unit attacker, Unit victim, MeleeTable.Result r) {
        DamageRage.taken(attacker, victim, r.blocked());
        if (r.damage() <= 0) {
            return r;
        }
        int[] taken = {0, 0};
        int school = MeleeTable.school(attacker);
        int dealt = DamageRage.taken(attacker, victim, SchoolAbsorbs.deal(attacker, victim, school, r.damage(),
                d -> taken[1] = table.resisted(attacker, victim, d), a -> taken[0] = a));
        return r.after(dealt, taken[0], taken[1], school);
    }

    private static void clearCombatVisual(Unit u) {
        u.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0);
        u.setInt(UpdateFields.UNIT_FIELD_FLAGS, u.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_IN_COMBAT);
    }

    private static int meleeMin(Unit attacker) {
        return Math.round(attacker.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE) * attacker.mood);
    }

    private static int meleeMax(Unit attacker) {
        return Math.round(attacker.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE) * attacker.mood);
    }

    private static int offhandMin(Unit attacker) {
        return Math.round(attacker.getFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE));
    }

    private static int offhandMax(Unit attacker) {
        return Math.round(attacker.getFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE));
    }

    public boolean shouldEvade(Creature c, Unit victim, long nowMs) {
        return shouldEvade(c, victim, nowMs, false);
    }

    /** CombatManager::Update: in a dungeon distance alone ends no fight, so a boss may change place. */
    public boolean shouldEvade(Creature c, Unit victim, long nowMs, boolean dungeon) {
        if (!c.inCombat || !c.alive()) {
            return false;
        }
        if (victim == null) {
            return true;
        }
        float leash = combatStartLeashYards(c);
        if (leash > 0) {
            double fromStart = Math.hypot(c.x - c.combatStartX, c.y - c.combatStartY);
            if (fromStart > leash) {
                return true;
            }
        }
        int pursuit = c.pursuitMs > 0 ? c.pursuitMs : PURSUIT_MS;
        if (dungeon || nowMs - c.lastHitMs < pursuit) {
            return false;
        }
        return Math.hypot(victim.x - c.lastRefreshX, victim.y - c.lastRefreshY) > LEASH_RADIUS;
    }

    /**
     * Template Leash from combat-start; outdoor default 90 yd when Leash is 0 (not dungeons).
     */
    public static float combatStartLeashYards(Creature c) {
        if (c.leashYards > 0) {
            return c.leashYards;
        }
        return usesDefaultCombatStartLeash(c.mapId) ? COMBAT_START_LEASH : 0f;
    }

    /** Continents: Eastern Kingdoms, Kalimdor, Outland. CMaNGOS skips this timer path in dungeons. */
    public static boolean usesDefaultCombatStartLeash(int mapId) {
        return mapId == 0 || mapId == 1 || mapId == 530;
    }

    /** CMaNGOS CombatManager::IsInEvadeMode — timer or HOME. */
    public static boolean inEvadeMode(Creature c) {
        return c.evading || c.evadeTimerMs > 0;
    }

    /**
     * CMaNGOS SelectHostileTarget + CombatManager evade timer: unreachable starts 10 s,
     * reachable StopEvade, expiry EvadeTimerExpired.
     */
    public boolean tickUnreachableEvade(Creature c, Unit victim, int diff) {
        if (!c.inCombat || !c.alive()) {
            c.evadeTimerMs = 0;
            return false;
        }
        if (c.evadeTimerMs > 0) {
            if (c.evadeTimerMs <= diff) {
                c.evadeTimerMs = 0;
                return true;
            }
            c.evadeTimerMs -= diff;
        }
        if (victim == null || !c.chases()) {
            return false;
        }
        if (canReachVictim(c, victim)) {
            c.evadeTimerMs = 0;
            return false;
        }
        if (c.evadeTimerMs <= 0) {
            c.evadeTimerMs = EVADE_TIMER_MS;
        }
        return false;
    }

    static boolean canReachVictim(Creature c, Unit victim) {
        if (c.chaseUnreachable) {
            return false;
        }
        if (c.motion.shootsFrom(c, victim)) {
            return true;
        }
        float z = Math.abs(c.z - victim.z)
                - c.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                - victim.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        if (z < 0f) {
            z = 0f;
        }
        return z <= MeleeReach.CREATURE_Z_ATTACK_RANGE_MELEE;
    }

    private static void refreshCombatTimer(Creature c, long nowMs) {
        c.lastHitMs = nowMs;
        c.lastRefreshX = c.x;
        c.lastRefreshY = c.y;
    }

    public void evade(Creature c) {
        evade(c, EventAi.NOOP);
    }

    public void evade(Creature c, EventAi.SpellCast cast) {
        c.evading = true;
        c.inCombat = false;
        c.victim = 0;
        clearCombatVisual(c);
        c.threat = 0;
        c.threatManager.reset();
        c.taggedBy = 0;
        c.lootable = false;
        c.clearLoot();
        c.combatStartMs = 0;
        c.evadeTimerMs = 0;
        c.setHealth(c.maxHealth());
        c.setPower(c.maxPower());
        if (c.awayFromHome() < 0.5) {
            finishEvade(c, cast, true);
            return;
        }
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_EVADING_HOME);
        c.motion.moveHome();
        NpcEvents.evade(c, cast);
    }

    public void finishEvade(Creature c, EventAi.SpellCast cast) {
        finishEvade(c, cast, false);
    }

    private void finishEvade(Creature c, EventAi.SpellCast cast, boolean fireEvadeEvent) {
        c.arriveHome();
        c.motion.moveIdle();
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_EVADING_HOME);
        c.evading = false;
        c.evadeTimerMs = 0;
        if (fireEvadeEvent) {
            NpcEvents.evade(c, cast);
        }
        NpcEvents.reachedHome(c, cast);
    }

    public void respawn(Creature c) {
        if (c == null) {
            return;
        }
        c.setHealth(c.maxHealth());
        c.setPower(c.maxPower());
        c.lootable = false;
        c.clearLoot();
        c.taggedBy = 0;
        c.respawnAtMs = 0;
        c.corpseExpireAtMs = 0;
        c.corpseRemoved = false;
        c.inCombat = false;
        c.victim = 0;
        c.evading = false;
        c.evadeTimerMs = 0;
        c.relocate(c.spawnX, c.spawnY, c.spawnZ, c.spawnO);
        c.motion.moveIdle();
        c.motion.resetWaypointProgress();
        c.restoreAfterScripts();
        c.startOocMotion();
    }

    /**
     * CMaNGOS Unit::Attack for the player: victim and target field, plus the SMSG_ATTACKSTART
     * payload. The creature is not engaged until a hit lands.
     */
    public static byte[] beginPlayerAttack(Player player, long victimGuid) {
        player.victim = victimGuid;
        player.setGuid(UpdateFields.UNIT_FIELD_TARGET, victimGuid);
        return CombatPackets.attackStartPacket(player.guid, victimGuid);
    }
}
