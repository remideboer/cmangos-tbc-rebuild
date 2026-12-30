package org.tbc.world.combat;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.StoredItem;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.DamageRage;
import org.tbc.world.spell.DamageShields;
import org.tbc.world.spell.DamageThreat;
import org.tbc.world.spell.SchoolAbsorbs;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.LongSupplier;

/**
 * The course of an ordinary fight: who may attack whom from where, a swing, a kill, and a creature that gives up and
 * walks home. It also writes the packets that go with it, and those of the loot on a corpse.
 *
 * <p>Changes when: the rules for starting, keeping up or ending a fight change; also when loot is taken from a corpse
 * in another way (docs/split-candidates.md). How a blow lands belongs in {@link MeleeTable}.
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
    /** CMaNGOS CREATURE_Z_ATTACK_RANGE_MELEE. */
    public static final float CREATURE_Z_ATTACK_RANGE_MELEE = 3f;
    public static final float ATTACK_DISTANCE = 5f;
    /** CMaNGOS Unit::UpdateMeleeAttackingState swingError timer. */
    public static final int SWING_ERROR_RETRY_MS = 100;
    public static final int SWING_ERROR_NONE = 0;
    public static final int SWING_ERROR_NOT_IN_RANGE = 1;
    public static final int SWING_ERROR_BAD_FACING = 2;
    /** CMaNGOS UpdateMeleeAttackingState HasInArc(2π/3). */
    public static final float MELEE_FACING_ARC = (float) (2.0 * Math.PI / 3.0);
    /** CMaNGOS BASE_MELEERANGE_OFFSET */
    public static final float BASE_MELEERANGE_OFFSET = 1.33f;
    /** CMaNGOS MELEE_LEEWAY (8/3) when both units run. */
    public static final float MELEE_LEEWAY = 8.0f / 3.0f;
    /** CMaNGOS Unit::GetDetectionRange default / same-level aggro. */
    public static final float DEFAULT_DETECTION = 18f;
    public static final int PURSUIT_MS = 15_000;
    public static final int HITINFO_NORMALSWING2 = 0x00000002;
    public static final int HITINFO_LEFTSWING = 0x00000004;
    public static final int HITINFO_MISS = 0x00000010;
    public static final int HITINFO_ABSORB = 0x00000020;
    public static final int HITINFO_RESIST = 0x00000040;
    public static final int HITINFO_CRITICALHIT = 0x00000080;
    public static final int HITINFO_BLOCK = 0x00000800;
    public static final int HITINFO_GLANCING = 0x00004000;
    public static final int HITINFO_CRUSHING = 0x00008000;
    public static final int HITINFO_NOACTION = 0x00010000;
    public static final int HITINFO_SWINGNOHITSOUND = 0x00080000;
    public static final int VICTIM_UNAFFECTED = 0;
    public static final int VICTIM_NORMAL = 1;
    public static final int VICTIM_DODGE = 2;
    public static final int VICTIM_PARRY = 3;
    public static final int VICTIM_BLOCKS = 5;
    public static final int VICTIM_EVADES = 6;
    public static final int VICTIM_IS_IMMUNE = 7;
    public static final int LOOT_CORPSE = 1;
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

    /** CMaNGOS GetCombinedCombatReach(forMeleeRange=true). */
    public static float meleeRange(Unit attacker) {
        return meleeRange(attacker, null, false);
    }

    public static float meleeRange(Unit attacker, Unit victim) {
        return meleeRange(attacker, victim, false);
    }

    public static float meleeRange(Unit attacker, Unit victim, boolean movingLeeway) {
        float reach = attacker.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        if (victim != null) {
            reach += victim.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        }
        reach += BASE_MELEERANGE_OFFSET;
        if (reach < ATTACK_DISTANCE) {
            reach = ATTACK_DISTANCE;
        }
        if (movingLeeway) {
            reach += MELEE_LEEWAY;
        }
        return reach;
    }

    /**
     * CMaNGOS Unit::CanReachWithMeleeAttack: height counts for whoever a player controls, as it does in the client,
     * and not for a creature. Equality hits so chase-stop can swing.
     */
    public static boolean canReachWithMeleeAttack(Unit attacker, Unit victim) {
        if (attacker == null || victim == null || !victim.alive()) {
            return false;
        }
        double away = attacker.playerControlled() ? attacker.distance3d(victim) : attacker.distance2d(victim);
        return away <= meleeRange(attacker, victim, meleeLeeway(attacker, victim));
    }

    /** CMaNGOS UpdateMeleeAttackingState HasInArc — stacked targets count as facing. */
    public static boolean hasMeleeFacing(Unit attacker, Unit victim) {
        if (attacker == null || victim == null) {
            return false;
        }
        if (attacker.distance2d(victim) < 1e-4) {
            return true;
        }
        return hasInArc(attacker, victim, MELEE_FACING_ARC);
    }

    /** CMaNGOS WorldObject::HasInArc. */
    public static boolean hasInArc(Unit attacker, Unit victim, float arc) {
        if (attacker == null || victim == null) {
            return false;
        }
        if (attacker == victim) {
            return true;
        }
        arc = normalizeOrientation(arc);
        float angle = angleTo(attacker.x, attacker.y, victim.x, victim.y);
        angle -= attacker.o;
        angle = normalizeOrientation(angle);
        if (angle > Math.PI) {
            angle -= (float) (2.0 * Math.PI);
        }
        float half = arc / 2f;
        return angle >= -half && angle <= half;
    }

    public static float angleTo(float x, float y, float ox, float oy) {
        float ang = (float) Math.atan2(oy - y, ox - x);
        return ang >= 0 ? ang : (float) (2.0 * Math.PI + ang);
    }

    static float normalizeOrientation(float o) {
        double twoPi = Math.PI * 2.0;
        if (o < 0) {
            double mod = (-o) % twoPi;
            return (float) (-mod + twoPi);
        }
        return (float) (o % twoPi);
    }

    /** CMaNGOS CanReachWithMeleeAttack leeway: both moving and not walking. */
    public static boolean meleeLeeway(Unit a, Unit b) {
        return movingNotWalking(a) && movingNotWalking(b);
    }

    private static boolean movingNotWalking(Unit u) {
        if (u == null) {
            return false;
        }
        int f = u.movement.moveFlags;
        if ((f & org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_WALK_MODE) != 0) {
            return false;
        }
        int moving = org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_FORWARD
                | org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_BACKWARD
                | org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_STRAFE_LEFT
                | org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_STRAFE_RIGHT;
        return (f & moving) != 0;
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
        dist += c.detectRangeBonus();
        dist += target.detectedRangeBonus();
        if (dist < ATTACK_DISTANCE) {
            dist = ATTACK_DISTANCE;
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
        shooter.updateCombatSkills(false, Unit.RANGED_ATTACK, skillChanceRoll);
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
        return p != null && p.inCombat && p.duelOpponent == null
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
        int bonus = offhand ? 0 : p.queuedNextMeleeBonus();
        int spell = offhand ? 0 : DamageThreat.nextSwing(p);
        MeleeTable.Result r = land(p, c, table.rollOne(p, c, min + bonus, max + bonus, offhand));
        if (!offhand) {
            p.consumeNextMeleeSwing();
        }
        // ProcSkillsAndReactives attacker path vs creature (not player/critter).
        if (Practice.teaches(c)) {
            p.updateCombatSkills(false, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK, skillChanceRoll);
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
        victim.updateCombatSkills(true, Unit.BASE_ATTACK, skillChanceRoll);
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
        return z <= CREATURE_Z_ATTACK_RANGE_MELEE;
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

    public byte[] lootResponse(Player p, Creature c) {
        if (!canLoot(p, c)) {
            return null;
        }
        return encodeLoot(c.guid, c.lootGold, c.lootItems);
    }

    public Item takeItem(Player p, Creature c, int lootSlot, long itemGuid) {
        if (itemGuid == 0) {
            return null;
        }
        List<StoredItem> stored = takeItem(p, c, lootSlot, () -> itemGuid, null);
        return stored.isEmpty() ? null : stored.get(0).item();
    }

    /**
     * Loot::SendItem → CanStore/StoreNewItem. When {@code mgr} is set, merges into existing stacks
     * up to ItemTemplate.stackable before opening a new bag slot.
     */
    public List<StoredItem> takeItem(Player p, Creature c, int lootSlot, LongSupplier nextGuid,
                                               ObjectMgr mgr) {
        if (!canLoot(p, c) || nextGuid == null) {
            return List.of();
        }
        int idx = -1;
        org.tbc.world.loot.LootSlot found = null;
        for (int i = 0; i < c.lootItems.size(); i++) {
            if (c.lootItems.get(i).slot() == lootSlot) {
                found = c.lootItems.get(i);
                idx = i;
                break;
            }
        }
        if (found == null) {
            return List.of();
        }
        List<StoredItem> stored;
        if (mgr != null) {
            stored = mgr.storeNewItem(p, found.itemId(), found.count(), nextGuid, found.property());
            if (stored.isEmpty()) {
                return List.of();
            }
        } else {
            int bagSlot = p.firstFreeBagSlot();
            if (bagSlot < 0) {
                return List.of();
            }
            Item it = new Item(nextGuid.getAsLong(), found.itemId());
            it.ownerGuid = Guid.low(p.guid);
            it.bag = 0;
            it.slot = bagSlot;
            it.count = found.count();
            it.displayId = found.displayId();
            p.items.put(Guid.low(it.guid), it);
            p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + bagSlot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            p.dirty = true;
            stored = List.of(new StoredItem(it, it.count, true));
        }
        c.lootItems.remove(idx);
        finishLootIfEmpty(c);
        return stored;
    }

    public boolean takeMoney(Player p, Creature c) {
        if (!canLoot(p, c)) {
            return false;
        }
        int gold = c.lootGold;
        c.lootGold = 0;
        if (gold > 0) {
            p.setMoney(p.money + gold);
        }
        finishLootIfEmpty(c);
        return true;
    }

    /** Loot::IsLootedForAll → Creature::SetLootStatus(LOOTED): sparkle off when nothing remains. */
    static void finishLootIfEmpty(Creature c) {
        if (c.lootItems.isEmpty() && c.lootGold == 0) {
            c.lootable = false;
        }
    }

    public byte[] encodeLootRemoved(int lootIndex) {
        WowBuffer b = new WowBuffer(1);
        b.putU8(lootIndex);
        return b.array();
    }

    private static boolean canLoot(Player p, Creature c) {
        if (p == null || c == null) {
            return false;
        }
        // Corpse meat uses lootable. Skinning opens after that flag is already off.
        if (!c.lootable && !(c.skinned && !c.lootItems.isEmpty())) {
            return false;
        }
        return c.shared != null ? c.shared.canLoot(p) : c.taggedBy == 0 || c.taggedBy == p.guid;
    }

    /** UNIT_DYNFLAG_LOOTABLE (UnitDynFlags). */
    public static final int UNIT_DYNFLAG_LOOTABLE = 0x0001;

    /**
     * Object::BuildValuesUpdate for UNIT_DYNAMIC_FLAGS: a dead creature shows LOOTABLE only to a viewer
     * whose loot it is (m_loot->CanLoot); alive → never lootable.
     */
    public static int dynamicFlagsFor(Creature c, Player viewer) {
        int flags = c.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS) & ~UNIT_DYNFLAG_LOOTABLE;
        if (!c.alive() && canLoot(viewer, c)) {
            flags |= UNIT_DYNFLAG_LOOTABLE;
        }
        return flags;
    }

    public byte[] encodeAttack(Unit attacker, Unit victim, MeleeTable.Result r) {
        return encodeAttack(attacker, victim, r, false);
    }

    public byte[] encodeAttack(Unit attacker, Unit victim, MeleeTable.Result r, boolean spellSwing) {
        return encodeAttack(attacker, victim, r, spellSwing, false);
    }

    public byte[] encodeAttack(Unit attacker, Unit victim, MeleeTable.Result r, boolean spellSwing, boolean leftSwing) {
        int hitInfo = leftSwing ? HITINFO_LEFTSWING : HITINFO_NORMALSWING2;
        int victimState = VICTIM_NORMAL;
        switch (r.outcome()) {
            case MISS -> {
                hitInfo |= HITINFO_MISS;
                victimState = VICTIM_UNAFFECTED;
            }
            case DODGE -> victimState = VICTIM_DODGE;
            case PARRY -> victimState = VICTIM_PARRY;
            case BLOCK -> {
                hitInfo |= HITINFO_BLOCK;
                victimState = VICTIM_BLOCKS;
            }
            case IMMUNE -> victimState = VICTIM_IS_IMMUNE;
            case GLANCE -> hitInfo |= HITINFO_GLANCING;
            case CRIT -> hitInfo |= HITINFO_CRITICALHIT;
            case CRUSH -> hitInfo |= HITINFO_CRUSHING;
            case EVADE -> {
                hitInfo |= HITINFO_MISS | HITINFO_SWINGNOHITSOUND;
                victimState = VICTIM_EVADES;
            }
            default -> {
            }
        }
        if (r.absorbed() > 0) {
            hitInfo |= HITINFO_ABSORB;
        }
        if (r.resisted() != 0) {
            hitInfo |= HITINFO_RESIST;
        }
        if (spellSwing) {
            hitInfo |= HITINFO_NOACTION;
        }
        WowBuffer b = new WowBuffer(64);
        b.putU32(hitInfo);
        b.putPackedGuid(attacker.guid);
        b.putPackedGuid(victim.guid);
        b.putU32(r.damage());
        b.putU8(1);
        b.putU32(r.school());
        b.putFloat(r.damage());
        b.putU32(r.damage());
        b.putU32(r.absorbed());
        b.putU32(r.resisted());
        b.putU32(victimState);
        b.putU32(0);
        b.putU32(0);
        b.putU32(r.blocked());
        return b.array();
    }

    public byte[] encodeAttackStart(long attacker, long victim) {
        return attackStartPacket(attacker, victim);
    }

    /**
     * CMaNGOS Unit::Attack for the player: victim and target field, plus the SMSG_ATTACKSTART
     * payload. The creature is not engaged until a hit lands.
     */
    public static byte[] beginPlayerAttack(Player player, long victimGuid) {
        player.victim = victimGuid;
        player.setGuid(UpdateFields.UNIT_FIELD_TARGET, victimGuid);
        return attackStartPacket(player.guid, victimGuid);
    }

    private static byte[] attackStartPacket(long attacker, long victim) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(attacker);
        b.putU64(victim);
        return b.array();
    }

    public byte[] encodeAttackStop(long attacker, long victim, boolean attackerDead) {
        WowBuffer b = new WowBuffer(24);
        b.putPackedGuid(attacker);
        b.putPackedGuid(victim);
        b.putU32(attackerDead ? 1 : 0);
        return b.array();
    }

    public byte[] encodeLoot(long guid, int gold, int itemCount) {
        return encodeLoot(guid, gold, java.util.List.of());
    }

    public byte[] encodeLoot(long guid, int gold, java.util.List<org.tbc.world.loot.LootSlot> items) {
        if (items == null) {
            items = java.util.List.of();
        }
        WowBuffer b = new WowBuffer(16 + items.size() * 26);
        b.putU64(guid);
        b.putU8(LOOT_CORPSE);
        b.putU32(gold);
        b.putU8(items.size());
        for (org.tbc.world.loot.LootSlot it : items) {
            it.write(b);
        }
        return b.array();
    }

    public byte[] encodeLootRelease(long guid) {
        WowBuffer b = new WowBuffer(9);
        b.putU64(guid);
        b.putU8(1);
        return b.array();
    }
}
