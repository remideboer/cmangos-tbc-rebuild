package org.tbc.world.companion;

import org.tbc.world.companion.role.CompanionAbilityTags;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

/**
 * Companion EFFECT_HEAL triage: OOC regen vs cast, self-before-others, mana efficiency / reserve.
 */
public final class CompanionHealPolicy {
    /** OOC with no hostiles nearby: need at least this missing fraction (else spirit regen). */
    public static final float OOC_NO_HOSTILE_MIN_MISSING_PCT = 0.20f;
    /**
     * In combat or hostiles nearby: need at least this missing fraction before casting
     * (chip damage / insignificant tops are skipped).
     */
    public static final float COMBAT_MIN_MISSING_PCT = 0.15f;
    /**
     * Never cast if missing HP is below this fraction of expected heal (combat + OOC) —
     * avoids big heals on tiny deficits.
     */
    public static final float HEAL_EFFICIENCY_MIN = 0.50f;
    /** At or below this, never heal owner/group — self only. */
    public static final float SELF_CRITICAL_PCT = 0.40f;
    /** Nearby hostiles at or above this count as high threat (mana reserve). */
    public static final int HIGH_THREAT_HOSTILES = 2;
    public static final float HOSTILE_SCAN_YARDS = 20f;
    /**
     * Long-cooldown heals ({@link CompanionAbilityTags#isEmergencyHeal}, e.g. Gift of the Naaru):
     * only on a target below this health fraction. Role YAML {@code emergencyHealPct} overrides.
     */
    public static final float EMERGENCY_HEAL_BELOW_PCT = 0.50f;

    private CompanionHealPolicy() {}

    /**
     * @param currentMana companion snapshot mana (POWER1)
     * @param inCombat    body or owner in combat
     * @param nearbyHostileCount living hostiles in {@link #HOSTILE_SCAN_YARDS} pressuring body/owner
     * @param groupMembers other party players (may be empty); owner is passed separately.
     *                     Other summoned companions are considered with them.
     * @return heal target or null to skip (regen / reserve mana)
     */
    public static Unit decide(SpellEngine.SpellInfo sp, Creature body, Player owner,
                              int currentMana, boolean inCombat, int nearbyHostileCount,
                              List<Player> groupMembers) {
        if (sp == null || body == null || owner == null) {
            return null;
        }
        int expected = expectedHeal(sp);
        if (expected <= 0 || CompanionAbilityTags.isEmergencyHeal(sp)) {
            return null;
        }
        boolean reactive = inCombat || nearbyHostileCount > 0;
        boolean highThreat = nearbyHostileCount >= HIGH_THREAT_HOSTILES
                || (inCombat && healthPct(body) < 1f);
        float range = Math.max(5f, sp.maxRange());
        int cost = Math.max(0, sp.mana());

        if (healthPct(body) <= SELF_CRITICAL_PCT) {
            return eligible(sp, body, body, range, expected, reactive, highThreat, currentMana, cost, true)
                    ? body : null;
        }
        if (eligible(sp, body, body, range, expected, reactive, highThreat, currentMana, cost, true)) {
            return body;
        }
        if (eligible(sp, body, owner, range, expected, reactive, highThreat, currentMana, cost, false)) {
            return owner;
        }
        Unit best = null;
        float bestPct = 2f;
        if (groupMembers != null) {
            for (Player m : groupMembers) {
                if (m == null || m == owner) {
                    continue;
                }
                float pct = consider(sp, body, m, range, expected, reactive, highThreat, currentMana, cost);
                if (pct < bestPct) {
                    best = m;
                    bestPct = pct;
                }
            }
        }
        for (Companion c : owner.companions) {
            if (c == null || c.worldBody() == null || c.worldBody() == body) {
                continue;
            }
            Creature mate = c.worldBody();
            float pct = consider(sp, body, mate, range, expected, reactive, highThreat, currentMana, cost);
            if (pct < bestPct) {
                best = mate;
                bestPct = pct;
            }
        }
        return best;
    }

    /** Health fraction when the candidate should be healed, or a value above any real fraction. */
    private static float consider(SpellEngine.SpellInfo sp, Creature body, Unit candidate, float range,
                                  int expected,
                                  boolean reactive, boolean highThreat, int currentMana, int cost) {
        if (!eligible(sp, body, candidate, range, expected, reactive, highThreat, currentMana, cost, false)) {
            return 2f;
        }
        return healthPct(candidate);
    }

    /**
     * Emergency heal target: self, then owner, then the lowest other party member or companion,
     * each alive, in range, below {@code belowPct} health and without this spell's HoT.
     * Cost must be payable; cooldown is checked before (enabled bar spells are ready).
     */
    public static Unit decideEmergency(SpellEngine.SpellInfo sp, Creature body, Player owner,
                                       int currentMana, List<Player> groupMembers, float belowPct) {
        if (sp == null || body == null || owner == null) {
            return null;
        }
        float below = belowPct > 0f ? belowPct : EMERGENCY_HEAL_BELOW_PCT;
        float range = Math.max(5f, sp.maxRange());
        int cost = Math.max(0, sp.mana());
        if (cost > 0 && currentMana < cost) {
            return null;
        }
        if (emergencyTarget(body, body, sp, range, below)) {
            return body;
        }
        if (emergencyTarget(body, owner, sp, range, below)) {
            return owner;
        }
        Unit best = null;
        float bestPct = 2f;
        if (groupMembers != null) {
            for (Player m : groupMembers) {
                if (m != null && m != owner && emergencyTarget(body, m, sp, range, below)
                        && healthPct(m) < bestPct) {
                    best = m;
                    bestPct = healthPct(m);
                }
            }
        }
        for (Companion c : owner.companions) {
            Creature mate = c == null ? null : c.worldBody();
            if (mate != null && mate != body && emergencyTarget(body, mate, sp, range, below)
                    && healthPct(mate) < bestPct) {
                best = mate;
                bestPct = healthPct(mate);
            }
        }
        return best;
    }

    private static boolean emergencyTarget(Creature body, Unit candidate, SpellEngine.SpellInfo sp,
                                           float range, float below) {
        if (candidate == null || !candidate.alive() || candidate.mapId != body.mapId
                || candidate.maxHealth() <= 0 || healthPct(candidate) >= below || hotRunning(candidate, sp)) {
            return false;
        }
        float dx = candidate.x - body.x;
        float dy = candidate.y - body.y;
        return dx * dx + dy * dy <= range * range;
    }

    /** A HoT already ticking from this spell: the cast would only refresh it. */
    private static boolean hotRunning(Unit candidate, SpellEngine.SpellInfo sp) {
        return sp.aura() == org.tbc.world.spell.AuraEngine.SPELL_AURA_PERIODIC_HEAL && candidate.hasAura(sp.id());
    }

    public static int expectedHeal(SpellEngine.SpellInfo sp) {
        return Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2);
    }

    public static int countNearbyHostiles(Creature body, Player owner, List<Creature> nearby) {
        if (body == null || nearby == null || nearby.isEmpty()) {
            return 0;
        }
        long bodyGuid = body.guid;
        long ownerGuid = owner != null ? owner.guid : 0;
        int n = 0;
        for (Creature c : nearby) {
            if (c == null || !c.alive() || c == body || c.pet || c.playerControlledPet) {
                continue;
            }
            boolean pressuring = c.inCombat
                    || c.victim == bodyGuid
                    || (ownerGuid != 0 && c.victim == ownerGuid);
            if (pressuring) {
                n++;
            }
        }
        return n;
    }

    private static boolean eligible(SpellEngine.SpellInfo sp, Creature body, Unit candidate, float range,
                                    int expected,
                                    boolean reactive, boolean highThreat, int currentMana, int cost,
                                    boolean targetIsSelf) {
        if (candidate == null || !candidate.alive() || candidate.mapId != body.mapId) {
            return false;
        }
        int max = candidate.maxHealth();
        if (max <= 0) {
            return false;
        }
        int missing = max - candidate.health();
        if (missing <= 0 || hotRunning(candidate, sp)) {
            return false;
        }
        float dx = candidate.x - body.x;
        float dy = candidate.y - body.y;
        if (dx * dx + dy * dy > range * range) {
            return false;
        }
        float missingPct = (float) missing / (float) max;
        if (reactive) {
            // Combat: missing ≥ max(15% HP, 50% of expected heal) — chip tops fail.
            int combatFloor = Math.max(
                    Math.round(max * COMBAT_MIN_MISSING_PCT),
                    Math.round(expected * HEAL_EFFICIENCY_MIN));
            if (missing < combatFloor) {
                return false;
            }
        } else {
            boolean significant = missingPct >= OOC_NO_HOSTILE_MIN_MISSING_PCT || missing >= expected;
            if (!significant) {
                return false;
            }
            // Wasteful: overheal more than half the spell on a quiet OOC cast.
            if (cost > 0 && missing < expected * HEAL_EFFICIENCY_MIN) {
                return false;
            }
        }
        if (cost > 0 && currentMana < cost) {
            return false;
        }
        if (highThreat && !targetIsSelf && cost > 0 && currentMana - cost < cost) {
            return false;
        }
        return true;
    }

    private static float healthPct(Unit u) {
        int max = u.maxHealth();
        return max <= 0 ? 1f : (float) u.health() / (float) max;
    }
}
