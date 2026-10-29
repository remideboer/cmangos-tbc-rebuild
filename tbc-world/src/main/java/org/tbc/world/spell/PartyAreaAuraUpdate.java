package org.tbc.world.spell;

import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * AreaAura::Update on the caster copy (CMaNGOS SpellAuras.cpp AREA_AURA_PARTY).
 * Grouped living same-subgroup allies in range receive a caster-owned copy; leaving range,
 * subgroup, or the group drops it.
 */
final class PartyAreaAuraUpdate {
    private PartyAreaAuraUpdate() {}

    static void update(SpellEngine eng, Unit caster, GameMap map) {
        if (!(caster instanceof Player paladin) || map == null) {
            return;
        }
        Group group = paladin.group;
        if (group == null) {
            dropUngroupedCopies(eng, paladin, map);
            return;
        }
        Set<Integer> casterPartySpells = new HashSet<>();
        for (Unit.Aura a : paladin.auras) {
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                continue;
            }
            if (a.casterGuid() != 0 && a.casterGuid() != paladin.guid) {
                continue;
            }
            if (radiusYards(sp) <= 0f) {
                continue;
            }
            casterPartySpells.add(sp.id());
        }
        int subgroup = group.subgroups.getOrDefault(paladin.guid, 0);
        for (Player member : group.members) {
            if (member == paladin) {
                continue;
            }
            for (int spellId : List.copyOf(casterPartySpells)) {
                SpellEngine.SpellInfo sp = eng.info(spellId);
                boolean inRange = member.alive()
                        && member.mapId == paladin.mapId
                        && group.subgroups.getOrDefault(member.guid, 0) == subgroup
                        && distSq(paladin, member) <= sq(radiusYards(sp));
                if (inRange) {
                    if (!hasAuraFrom(member, spellId, paladin.guid)) {
                        eng.apply(paladin, member, sp, 0L);
                    }
                } else if (hasAuraFrom(member, spellId, paladin.guid)) {
                    dropCopy(eng, member, spellId);
                }
            }
            dropStaleCopies(eng, member, paladin.guid, casterPartySpells);
        }
        dropUngroupedCopies(eng, paladin, map);
    }

    static float radiusYards(SpellEngine.SpellInfo sp) {
        if (sp == null) {
            return 0f;
        }
        if (sp.id() == SpellEngine.DEVOTION_AURA) {
            return SpellEngine.DEVOTION_AURA_RADIUS_YARDS;
        }
        return 0f;
    }

    private static void dropUngroupedCopies(SpellEngine eng, Player paladin, GameMap map) {
        Group group = paladin.group;
        int subgroup = group == null ? 0 : group.subgroups.getOrDefault(paladin.guid, 0);
        for (Player pl : map.players()) {
            if (pl == paladin) {
                continue;
            }
            boolean sameGroup = group != null && group.contains(pl)
                    && group.subgroups.getOrDefault(pl.guid, 0) == subgroup;
            if (sameGroup) {
                continue;
            }
            ArrayList<Integer> drop = new ArrayList<>();
            for (Unit.Aura a : pl.auras) {
                if (a.casterGuid() != paladin.guid) {
                    continue;
                }
                SpellEngine.SpellInfo sp = eng.info(a.spellId());
                if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                    continue;
                }
                drop.add(a.spellId());
            }
            for (int spellId : drop) {
                dropCopy(eng, pl, spellId);
            }
        }
    }

    private static boolean hasAuraFrom(Unit target, int spellId, long casterGuid) {
        for (Unit.Aura a : target.auras) {
            if (a.spellId() == spellId && a.casterGuid() == casterGuid) {
                return true;
            }
        }
        return false;
    }

    private static void dropStaleCopies(SpellEngine eng, Player member, long casterGuid, Set<Integer> stillOnCaster) {
        ArrayList<Integer> drop = new ArrayList<>();
        for (Unit.Aura a : member.auras) {
            if (a.casterGuid() != casterGuid) {
                continue;
            }
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                continue;
            }
            if (!stillOnCaster.contains(a.spellId())) {
                drop.add(a.spellId());
            }
        }
        for (int spellId : drop) {
            dropCopy(eng, member, spellId);
        }
    }

    private static void dropCopy(SpellEngine eng, Unit target, int spellId) {
        eng.unapplyAura(target, spellId);
        int slot = AuraSlots.slotOf(target, spellId);
        target.auras.removeIf(a -> a.spellId() == spellId);
        if (slot >= 0) {
            AuraSlots.clearVisible(target, slot);
        }
    }

    private static float distSq(Unit a, Unit b) {
        float dx = a.x - b.x;
        float dy = a.y - b.y;
        float dz = a.z - b.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static float sq(float v) {
        return v * v;
    }
}
