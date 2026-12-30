package org.tbc.world.companion;

import org.tbc.world.companion.role.CompanionAbilityTags;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

/**
 * Whether a heal is worth its mana, and who needs it most: the companion itself before others, unless somebody is in
 * danger. Keeps mana for later, and in peace leaves small wounds to time.
 *
 * <p>Changes when: companions have to heal earlier, later, or somebody else first.
 * <p>Works with: {@code HealChoice} and {@code RoleStrategies} (ask it), {@link CompanionBuffPolicy} (shares its
 * measure of a dangerous fight), {@link CompanionAbilityTags} (what is an emergency heal).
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
    /**
     * A friend at or below this goes before the lighter wounds of the companion itself, the weakest first.
     * 0 brings back "itself first, always".
     */
    public static final float FRIEND_IN_DANGER_PCT = 0.40f;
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
        return sp == null ? null : decide(sp, expectedHeal(sp), sp.maxRange(), body, owner, currentMana, inCombat,
                nearbyHostileCount, groupMembers, friend -> 0);
    }

    /**
     * For a spell that heals through another one or has a radius instead of a range.
     *
     * @param expected what it heals
     * @param reach    how far it heals, in yards
     * @param underway what others are about to heal a friend for: that part of the wound counts as closed
     */
    public static Unit decide(SpellEngine.SpellInfo sp, int expected, float reach, Creature body, Player owner,
                              int currentMana, boolean inCombat, int nearbyHostileCount,
                              List<Player> groupMembers, ToIntFunction<Unit> underway) {
        if (body == null || owner == null) {
            return null;
        }
        if (expected <= 0 || CompanionAbilityTags.isEmergencyHeal(sp)) {
            return null;
        }
        boolean reactive = inCombat || nearbyHostileCount > 0;
        boolean highThreat = nearbyHostileCount >= HIGH_THREAT_HOSTILES
                || (inCombat && healthPct(body) < 1f);
        float range = Math.max(5f, reach);
        int cost = Math.max(0, sp.mana());

        if (healthPct(body) <= SELF_CRITICAL_PCT) {
            return eligible(sp, body, body, range, expected, reactive, highThreat, currentMana, cost, true, underway)
                    ? body : null;
        }
        Unit endangered = friends(owner, groupMembers)
                .filter(u -> u != body && healthPct(u) <= FRIEND_IN_DANGER_PCT)
                .filter(u -> eligible(sp, body, u, range, expected, reactive, highThreat, currentMana, cost, false, underway))
                .min(Comparator.comparingDouble(CompanionHealPolicy::healthPct)).orElse(null);
        if (endangered != null) {
            return endangered;
        }
        if (eligible(sp, body, body, range, expected, reactive, highThreat, currentMana, cost, true, underway)) {
            return body;
        }
        if (eligible(sp, body, owner, range, expected, reactive, highThreat, currentMana, cost, false, underway)) {
            return owner;
        }
        Unit best = null;
        float bestPct = 2f;
        if (groupMembers != null) {
            for (Player m : groupMembers) {
                if (m == null || m == owner) {
                    continue;
                }
                float pct = consider(sp, body, m, range, expected, reactive, highThreat, currentMana, cost, underway);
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
            float pct = consider(sp, body, mate, range, expected, reactive, highThreat, currentMana, cost, underway);
            if (pct < bestPct) {
                best = mate;
                bestPct = pct;
            }
        }
        return best;
    }

    /** The owner, the others in the party and every companion. */
    private static Stream<Unit> friends(Player owner, List<Player> groupMembers) {
        Stream<Player> others = (groupMembers == null ? List.<Player>of() : groupMembers).stream()
                .filter(m -> m != null && m != owner);
        Stream<Unit> companions = Stream.of(owner.companions).filter(Objects::nonNull)
                .map(c -> (Unit) c.worldBody()).filter(Objects::nonNull);
        return Stream.concat(Stream.concat(Stream.of(owner), others), companions);
    }

    /** Health fraction when the candidate should be healed, or a value above any real fraction. */
    private static float consider(SpellEngine.SpellInfo sp, Creature body, Unit candidate, float range,
                                  int expected,
                                  boolean reactive, boolean highThreat, int currentMana, int cost,
                                  ToIntFunction<Unit> underway) {
        if (!eligible(sp, body, candidate, range, expected, reactive, highThreat, currentMana, cost, false,
                underway)) {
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

    /** Whether {@code sp}, which heals {@code expected}, is not mostly wasted on {@code friend}, who gets {@code underway} from others. */
    public static boolean worthHealing(SpellEngine.SpellInfo sp, int expected, Unit friend, int underway) {
        int missing = friend.maxHealth() - friend.health() - underway;
        return friend.alive() && missing > 0 && missing >= worthwhile(friend.maxHealth(), expected)
                && !hotRunning(friend, sp);
    }

    private static int worthwhile(int max, int expected) {
        return Math.max(Math.round(max * COMBAT_MIN_MISSING_PCT), Math.round(expected * HEAL_EFFICIENCY_MIN));
    }

    public static boolean inDanger(Unit friend) {
        return healthPct(friend) <= FRIEND_IN_DANGER_PCT;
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
                                    boolean targetIsSelf, ToIntFunction<Unit> underway) {
        if (candidate == null || !candidate.alive() || candidate.mapId != body.mapId) {
            return false;
        }
        int max = candidate.maxHealth();
        if (max <= 0) {
            return false;
        }
        int missing = max - candidate.health() - underway.applyAsInt(candidate);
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
            if (missing < worthwhile(max, expected)) {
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
