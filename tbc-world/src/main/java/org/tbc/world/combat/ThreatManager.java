package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How much each enemy has angered one creature, and so whom it attacks next. spec/05-domain/combat-and-threat.md
 *
 * <p>Changes when: the choice of a victim changes, or the way threat adds up. How much threat a blow or a spell makes
 * is decided by whoever adds it.
 * <p>Works with: {@code Creature} (each has one), {@link Combat} and {@code SpellThreats} (add threat),
 * {@code ThreatCommand} (shows it to a player).
 */
public final class ThreatManager {
    private static final float MELEE_SWITCH = 1.1f;
    private static final float RANGED_SWITCH = 1.3f;
    private final Map<Long, Float> byGuid = new HashMap<>();
    /** CMaNGOS HostileReference taunt state — higher beats lower; 0 = none. */
    private final Map<Long, Integer> tauntPriority = new HashMap<>();
    /** CMaNGOS HostileReference::iFadeoutThreadReduction per attacker guid. */
    private final Map<Long, Float> fadeoutByGuid = new HashMap<>();
    /** STATE_SUPPRESSED: the one it could not get to comes after everyone else, until its threat changes. */
    private long suppressed;

    public void add(Unit attacker, float threat) {
        if (attacker == null) {
            return;
        }
        byGuid.merge(attacker.guid, threat, Float::sum);
        if (threat != 0f && suppressed == attacker.guid && !attacker.immunities.isImmuneToDamage(1)) {
            suppressed = 0L;
        }
        Player character = attacker instanceof Creature body ? body.representedCharacter : (Player) attacker;
        if (character != null) {
            character.registerHostileThreatManager(this);
        }
    }

    /**
     * CMaNGOS {@code ThreatManager::addThreatDirectly}: when a pet first joins the list,
     * also create a 0-threat entry for its living owner.
     */
    public void add(Unit attacker, float threat, Player petOwner) {
        boolean wasNew = attacker != null && !byGuid.containsKey(attacker.guid);
        add(attacker, threat);
        if (wasNew && petOwner != null && petOwner.alive() && !byGuid.containsKey(petOwner.guid)) {
            add(petOwner, 0f);
        }
    }

    /** True when {@code guid} has a threat-list entry (including 0-threat owner refs). */
    public boolean contains(long guid) {
        return byGuid.containsKey(guid);
    }

    /**
     * After companion damage already added the body: ensure owner is on the list at 0
     * (CMaNGOS pet→owner propagation when the body's ref was created without the overload).
     */
    public void ensurePetOwner(Player petOwner, Unit pet) {
        if (petOwner == null || pet == null || !petOwner.alive()) {
            return;
        }
        if (!byGuid.containsKey(pet.guid) || byGuid.containsKey(petOwner.guid)) {
            return;
        }
        add(petOwner, 0f);
    }

    /**
     * CMaNGOS HostileRefManager::threatTemporaryFade — clamp fade to −curThreat, then
     * addThreat(fade) / undo on unapply.
     */
    public void threatTemporaryFade(Unit attacker, float threat, boolean apply) {
        if (attacker == null || !byGuid.containsKey(attacker.guid)) {
            return;
        }
        if (apply) {
            Float prev = fadeoutByGuid.get(attacker.guid);
            if (prev != null) {
                add(attacker, -prev);
            }
            float cur = byGuid.get(attacker.guid);
            float reduced = Math.max(-cur, threat);
            fadeoutByGuid.put(attacker.guid, reduced);
            add(attacker, reduced);
            return;
        }
        Float fade = fadeoutByGuid.remove(attacker.guid);
        if (fade != null) {
            add(attacker, -fade);
        }
    }

    /** CMaNGOS ThreatManager::SetTargetSuppressed; only the last one stays suppressed. */
    public void suppress(long guid) {
        suppressed = guid;
    }

    /** Off the list for good, for someone who left the map. */
    public void forget(long guid) {
        byGuid.remove(guid);
    }

    /** Everyone on the list, in no particular order. */
    public Set<Long> guids() {
        return Set.copyOf(byGuid.keySet());
    }

    public float threatOf(Unit attacker) {
        return attacker == null ? 0f : threatOf(attacker.guid);
    }

    public float threatOf(long guid) {
        return byGuid.getOrDefault(guid, 0f);
    }

    public void reset() {
        byGuid.clear();
        tauntPriority.clear();
        fadeoutByGuid.clear();
        suppressed = 0L;
    }

    /**
     * CMaNGOS ThreatManager::TauntUpdate — assign rising priority to MOD_TAUNT casters
     * (oldest first); clear when the list is empty.
     */
    public void tauntUpdate(List<Long> tauntCastersOldestFirst) {
        tauntUpdate(tauntCastersOldestFirst, null);
    }

    /**
     * CMaNGOS ThreatManager::TauntUpdate with DETAUNT:
     * {@code STATE_DETAUNTED} (−1) &lt; {@code STATE_NONE} (0) &lt; {@code STATE_TAUNTED} (1+).
     */
    public void tauntUpdate(List<Long> tauntCastersOldestFirst, Set<Long> detauntedTargetGuids) {
        tauntPriority.clear();
        if (detauntedTargetGuids != null) {
            for (Long guid : detauntedTargetGuids) {
                if (guid != null && byGuid.containsKey(guid)) {
                    tauntPriority.put(guid, -1);
                }
            }
        }
        if (tauntCastersOldestFirst == null) {
            return;
        }
        int state = 1;
        for (Long guid : tauntCastersOldestFirst) {
            if (guid != null) {
                tauntPriority.put(guid, state++);
            }
        }
    }

    /**
     * CMaNGOS ThreatContainer::selectNextVictim: the current victim keeps the creature's attention until
     * another unit has 110% of its threat, or 130% when that unit is out of melee reach. A taunt decides at once.
     * {@code actor} is the unit whose action caused the check.
     */
    public long nextVictim(Creature self, Unit actor) {
        long top = highestGuid();
        long current = self.victim;
        if (top == current || !byGuid.containsKey(current)
                || tauntPriority.getOrDefault(top, 0) != tauntPriority.getOrDefault(current, 0).intValue()) {
            return top;
        }
        if (current == suppressed) {
            return top;
        }
        boolean far = actor != null && actor.guid == top && !MeleeReach.canReachWithMeleeAttack(self, actor);
        return threatOf(top) > threatOf(current) * (far ? RANGED_SWITCH : MELEE_SWITCH) ? top : current;
    }

    public long highestGuid() {
        long guid = 0;
        float bestThreat = Float.NEGATIVE_INFINITY;
        boolean bestHeldBack = true;
        int bestTaunt = Integer.MIN_VALUE;
        for (Map.Entry<Long, Float> e : byGuid.entrySet()) {
            int taunt = tauntPriority.getOrDefault(e.getKey(), 0);
            boolean heldBack = e.getKey() == suppressed;
            boolean better = heldBack == bestHeldBack ? e.getValue() > bestThreat : bestHeldBack;
            if (taunt > bestTaunt || taunt == bestTaunt && better) {
                bestTaunt = taunt;
                bestHeldBack = heldBack;
                bestThreat = e.getValue();
                guid = e.getKey();
            }
        }
        return guid;
    }

    /** CMaNGOS ThreatManager::GetHighestThreat — taunt equalize. */
    public float highestThreat() {
        float value = 0f;
        for (float t : byGuid.values()) {
            if (t > value) {
                value = t;
            }
        }
        return value;
    }

    /**
     * CMaNGOS ThreatManager::modifyThreatPercent. −101 drops the ref; −100 zeros;
     * else threat += threat * percent / 100.
     */
    public void modifyThreatPercent(Unit attacker, int percent) {
        if (attacker == null || !byGuid.containsKey(attacker.guid)) {
            return;
        }
        if (percent < -100) {
            byGuid.remove(attacker.guid);
            return;
        }
        float threat = byGuid.get(attacker.guid);
        if (percent == -100) {
            byGuid.put(attacker.guid, 0f);
            return;
        }
        byGuid.put(attacker.guid, threat + threat * percent / 100.0f);
    }
}
