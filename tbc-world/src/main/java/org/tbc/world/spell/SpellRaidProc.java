package org.tbc.world.spell;

import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;

/**
 * CMaNGOS Unit::HandleRaidProcFromChargeWithValueAuraProc — taken damage heals for aura
 * amount, consumes one charge, and jumps to the lowest-HP% raid member in radius.
 */
public final class SpellRaidProc {
    /** Visual jump spell cast after a successful bounce (CMaNGOS CastSpell 41637). */
    public static final int POM_JUMP_VISUAL = 41637;

    private SpellRaidProc() {}

    public static void takenDamage(SpellEngine eng, Unit victim, int damage) {
        if (eng == null || victim == null || damage <= 0 || !victim.alive()) {
            return;
        }
        for (Unit.Aura a : new ArrayList<>(victim.auras)) {
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null || sp.aura() != AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE) {
                continue;
            }
            int jumps = a.stacks() - 1;
            int heal = (sp.minDmg() + sp.maxDmg()) / 2;
            if (heal > 0) {
                int next = Math.min(victim.maxHealth(), victim.health() + heal);
                victim.setHealth(next);
            }
            eng.cancelAura(victim, a.spellId());
            eng.unapplyAura(victim, a.spellId());
            if (jumps > 0 && victim instanceof Player hit && a.casterGuid() != 0) {
                float radius = sp.maxRange() > 0 ? sp.maxRange() : 40f;
                Player jumpTo = nextRaidMemberLowestHpPct(eng, hit, radius);
                if (jumpTo != null) {
                    Unit caster = findGroupMember(hit.group, a.casterGuid());
                    if (caster == null) {
                        caster = hit;
                    }
                    eng.apply(caster, jumpTo, sp);
                    setCharges(jumpTo, a.spellId(), jumps);
                    SpellEngine.SpellInfo visual = eng.info(POM_JUMP_VISUAL);
                    if (visual != null) {
                        eng.apply(hit, jumpTo, visual);
                    }
                }
            }
            return;
        }
    }

    /**
     * CMaNGOS Player::GetNextRaidMemberWithLowestLifePercentage — alive group mate in radius
     * without the RAID_PROC aura type, lowest health percent.
     */
    static Player nextRaidMemberLowestHpPct(SpellEngine eng, Player self, float radius) {
        Group g = self.group;
        if (g == null) {
            return null;
        }
        Player best = null;
        int bestPct = 100;
        for (Player target : g.members) {
            if (target == null || target == self || !target.alive()) {
                continue;
            }
            if (target.mapId != self.mapId || self.distance2d(target) > radius) {
                continue;
            }
            if (hasAuraType(eng, target, AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE)) {
                continue;
            }
            int pct = healthPercent(target);
            if (best == null || pct < bestPct) {
                best = target;
                bestPct = pct;
            }
        }
        return best;
    }

    private static boolean hasAuraType(SpellEngine eng, Unit u, int auraType) {
        for (Unit.Aura a : u.auras) {
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp != null && sp.aura() == auraType) {
                return true;
            }
        }
        return false;
    }

    private static int healthPercent(Unit u) {
        int max = u.maxHealth();
        if (max <= 0) {
            return 100;
        }
        return (int) ((u.health() * 100L) / max);
    }

    private static Player findGroupMember(Group g, long guid) {
        if (g == null) {
            return null;
        }
        for (Player m : g.members) {
            if (m != null && m.guid == guid) {
                return m;
            }
        }
        return null;
    }

    private static void setCharges(Unit target, int spellId, int charges) {
        for (int i = 0; i < target.auras.size(); i++) {
            Unit.Aura held = target.auras.get(i);
            if (held.spellId() != spellId) {
                continue;
            }
            target.auras.set(i, new Unit.Aura(held.spellId(), held.durationMs(), charges, held.mechanic(),
                    held.expireAtMs(), held.amplitudeMs(), held.nextTickAtMs(), held.casterGuid()));
            AuraSlots.applyVisible(target, spellId, Math.max(1, target.level), charges);
            return;
        }
    }
}
