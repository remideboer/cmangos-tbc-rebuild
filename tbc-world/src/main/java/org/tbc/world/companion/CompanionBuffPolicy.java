package org.tbc.world.companion;

import org.tbc.world.companion.role.CompanionAbilityTags;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellLosRules;
import org.tbc.world.spell.SpellPowerCost;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/**
 * Which buff a companion casts by itself, and on whom: itself, its owner, the other companions, then players of the
 * same raid group. Skips who has the buff already, and buffs that cost more than there is.
 *
 * <p>Changes when: companions have to give buffs in another order, or to others.
 * <p>Works with: {@code CompanionActionSelector} (asks for a buff when nothing is more urgent),
 * {@link CompanionAbilityTags} (what counts as a buff), {@link Group} (who is in the same raid group),
 * {@code SpellPowerCost} (whether it can be paid).
 */
public final class CompanionBuffPolicy {
    /** Chosen spell and the unit that should receive it. */
    public record Choice(SpellEngine.SpellInfo spell, Unit target) {}

    private CompanionBuffPolicy() {}

    /**
     * @param nearbyHostiles living hostiles pressuring the body or owner
     * @param losClear       from caster to target; null treats every pair as clear. Self skips this.
     */
    public static Choice decide(Creature body, Player owner, Player snap, boolean inCombat,
                                int nearbyHostiles, List<SpellEngine.SpellInfo> spells,
                                BiPredicate<Unit, Unit> losClear) {
        return decide(body, owner, snap, inCombat, nearbyHostiles, spells, losClear, (target, spell) -> true);
    }

    /**
     * @param improves whether the target is better off with the spell: false when it would end another aura of the
     *                 companion, such as a second blessing, or not land at all
     */
    public static Choice decide(Creature body, Player owner, Player snap, boolean inCombat,
                                int nearbyHostiles, List<SpellEngine.SpellInfo> spells,
                                BiPredicate<Unit, Unit> losClear, BiPredicate<Unit, SpellEngine.SpellInfo> improves) {
        if (body == null || owner == null || spells == null || spells.isEmpty()) {
            return null;
        }
        boolean pressed = inCombat || nearbyHostiles >= CompanionHealPolicy.HIGH_THREAT_HOSTILES;
        for (Unit target : targets(body, owner)) {
            for (SpellEngine.SpellInfo sp : spells) {
                if (acceptable(body, owner, snap, target, sp, pressed, nearbyHostiles, losClear)
                        && improves.test(target, sp)) {
                    return new Choice(sp, target);
                }
            }
        }
        return null;
    }

    private static boolean acceptable(Creature body, Player owner, Player snap, Unit target,
                                      SpellEngine.SpellInfo sp, boolean pressed, int nearbyHostiles,
                                      BiPredicate<Unit, Unit> losClear) {
        if (!CompanionAbilityTags.isBuff(sp) || target == null || !target.alive()
                || target.mapId != body.mapId || target.hasAura(sp.id())) {
            return false;
        }
        boolean selfOnly = sp.effect() == SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY || sp.maxRange() <= 0f;
        if (selfOnly && target != body) {
            return false;
        }
        if (!selfOnly && !inRange(body, target, sp.maxRange())) {
            return false;
        }
        if (target != body && !SpellLosRules.ignoresLos(sp.id())
                && losClear != null && !losClear.test(body, target)) {
            return false;
        }
        if (snap == null || !SpellPowerCost.hasPower(snap, sp)) {
            return false;
        }
        if (!pressed || target == body) {
            return true;
        }
        if (reservesLastCast(snap, sp, nearbyHostiles)) {
            return false;
        }
        return fightingFriend(owner, target);
    }

    /** Owner or another of the owner's companions, and that unit is in combat. */
    private static boolean fightingFriend(Player owner, Unit target) {
        if (!target.inCombat) {
            return false;
        }
        if (target == owner) {
            return true;
        }
        for (Companion c : owner.companions) {
            if (c != null && c.worldBody() == target) {
                return true;
            }
        }
        return false;
    }

    /**
     * Two or more hostiles and the spell costs power: keep enough for another cast.
     * Self is decided before this check.
     */
    private static boolean reservesLastCast(Player snap, SpellEngine.SpellInfo sp, int nearbyHostiles) {
        int cost = org.tbc.world.spell.SpellPowerCost.powerCost(snap, sp);
        if (nearbyHostiles < CompanionHealPolicy.HIGH_THREAT_HOSTILES || cost <= 0) {
            return false;
        }
        int have = SpellPowerCost.currentPower(snap, sp.powerType());
        return have - cost < cost;
    }

    private static boolean inRange(Unit from, Unit to, float yards) {
        float range = Math.max(0f, yards);
        float dx = to.x - from.x;
        float dy = to.y - from.y;
        return dx * dx + dy * dy <= range * range;
    }

    /** Self, owner, the owner's other companions, same-subgroup players, their companions. */
    private static List<Unit> targets(Creature body, Player owner) {
        ArrayList<Unit> out = new ArrayList<>();
        add(out, body);
        add(out, owner);
        addCompanions(out, owner, body);
        Group group = owner.group;
        if (group == null) {
            return out;
        }
        int subgroup = group.subgroups.getOrDefault(owner.guid, 0);
        for (Player member : group.members) {
            if (member == null || member == owner) {
                continue;
            }
            if (group.subgroups.getOrDefault(member.guid, 0) != subgroup) {
                continue;
            }
            add(out, member);
            addCompanions(out, member, body);
        }
        return out;
    }

    private static void addCompanions(List<Unit> out, Player player, Creature self) {
        if (player == null || player.companions == null) {
            return;
        }
        for (Companion c : player.companions) {
            if (c == null || c.worldBody() == null || c.worldBody() == self) {
                continue;
            }
            add(out, c.worldBody());
        }
    }

    private static void add(List<Unit> out, Unit unit) {
        if (unit != null && !out.contains(unit)) {
            out.add(unit);
        }
    }
}
