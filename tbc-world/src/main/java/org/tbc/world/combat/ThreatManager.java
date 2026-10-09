package org.tbc.world.combat;

import org.tbc.world.entity.Unit;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per-creature float threat per attacker. spec/05-domain/combat-and-threat.md */
public final class ThreatManager {
    private final Map<Long, Float> byGuid = new HashMap<>();
    /** CMaNGOS HostileReference taunt state — higher beats lower; 0 = none. */
    private final Map<Long, Integer> tauntPriority = new HashMap<>();

    public void add(Unit attacker, float threat) {
        byGuid.merge(attacker.guid, threat, Float::sum);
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
    }

    /**
     * CMaNGOS ThreatManager::TauntUpdate — assign rising priority to MOD_TAUNT casters
     * (oldest first); clear when the list is empty.
     */
    public void tauntUpdate(List<Long> tauntCastersOldestFirst) {
        tauntPriority.clear();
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

    public long highestGuid() {
        long guid = 0;
        float bestThreat = Float.NEGATIVE_INFINITY;
        int bestTaunt = Integer.MIN_VALUE;
        for (Map.Entry<Long, Float> e : byGuid.entrySet()) {
            int taunt = tauntPriority.getOrDefault(e.getKey(), 0);
            if (taunt > bestTaunt || (taunt == bestTaunt && e.getValue() > bestThreat)) {
                bestTaunt = taunt;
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
