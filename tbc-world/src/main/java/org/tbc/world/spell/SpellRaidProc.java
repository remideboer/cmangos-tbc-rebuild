package org.tbc.world.spell;

import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * CMaNGOS raid-proc-from-charge handlers — PoM (225) and Cold Stare (223).
 */
public final class SpellRaidProc {
    /** Visual jump spell after PoM bounce (CMaNGOS CastSpell 41637). */
    public static final int POM_JUMP_VISUAL = 41637;
    /** Cold Stare triggered damage/debuff (CMaNGOS CastSpell 43594). */
    public static final int COLD_STARE_TRIGGER = 43594;
    /** Cold Stare jump animation (CMaNGOS CastSpell 43613). */
    public static final int COLD_STARE_ANIM = 43613;

    private SpellRaidProc() {}

    public static void takenDamage(SpellEngine eng, Unit victim, int damage) {
        if (eng == null || victim == null || damage <= 0 || !victim.alive()) {
            return;
        }
        for (Unit.Aura a : new ArrayList<>(victim.auras)) {
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null) {
                continue;
            }
            int aura = sp.aura();
            if (aura == AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE) {
                procPom(eng, victim, a, sp);
                return;
            }
            if (aura == AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE) {
                procColdStare(eng, victim, a, sp);
                return;
            }
        }
    }

    private static void procPom(SpellEngine eng, Unit victim, Unit.Aura a, SpellEngine.SpellInfo sp) {
        int jumps = a.stacks() - 1;
        int heal = (sp.minDmg() + sp.maxDmg()) / 2;
        if (heal > 0) {
            int next = Math.min(victim.maxHealth(), victim.health() + heal);
            victim.setHealth(next);
        }
        eng.cancelAura(victim, a.spellId());
        eng.unapplyAura(victim, a.spellId());
        jumpRaidProc(eng, victim, a, sp, jumps, AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE,
                POM_JUMP_VISUAL, false);
    }

    private static void procColdStare(SpellEngine eng, Unit victim, Unit.Aura a, SpellEngine.SpellInfo sp) {
        int jumps = a.stacks() - 1;
        eng.cancelAura(victim, a.spellId());
        eng.unapplyAura(victim, a.spellId());
        SpellEngine.SpellInfo trigger = eng.info(COLD_STARE_TRIGGER);
        if (trigger != null) {
            eng.apply(victim, victim, trigger);
        }
        jumpRaidProc(eng, victim, a, sp, jumps, AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE,
                COLD_STARE_ANIM, true);
    }

    private static void jumpRaidProc(SpellEngine eng, Unit victim, Unit.Aura a, SpellEngine.SpellInfo sp,
                                     int jumps, int skipAuraType, int animSpellId, boolean randomMate) {
        if (jumps <= 0 || !(victim instanceof Player hit) || a.casterGuid() == 0) {
            return;
        }
        float radius = sp.maxRange() > 0 ? sp.maxRange() : 40f;
        Player jumpTo = randomMate
                ? nextRandomRaidMember(eng, hit, radius, skipAuraType)
                : nextRaidMemberLowestHpPct(eng, hit, radius, skipAuraType);
        if (jumpTo == null) {
            return;
        }
        Unit caster = findGroupMember(hit.group, a.casterGuid());
        if (caster == null) {
            caster = hit;
        }
        eng.apply(caster, jumpTo, sp);
        setCharges(jumpTo, a.spellId(), jumps);
        SpellEngine.SpellInfo visual = eng.info(animSpellId);
        if (visual != null) {
            eng.apply(hit, jumpTo, visual);
        }
    }

    /**
     * CMaNGOS Player::GetNextRaidMemberWithLowestLifePercentage.
     */
    static Player nextRaidMemberLowestHpPct(SpellEngine eng, Player self, float radius) {
        return nextRaidMemberLowestHpPct(eng, self, radius,
                AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE);
    }

    static Player nextRaidMemberLowestHpPct(SpellEngine eng, Player self, float radius, int skipAuraType) {
        Group g = self.group;
        if (g == null) {
            return null;
        }
        Player best = null;
        int bestPct = 100;
        for (Player target : g.members) {
            if (!eligibleRaidJumpTarget(eng, self, target, radius, skipAuraType)) {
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

    /** CMaNGOS Unit::GetNextRandomRaidMember. */
    static Player nextRandomRaidMember(SpellEngine eng, Player self, float radius, int skipAuraType) {
        Group g = self.group;
        if (g == null) {
            return null;
        }
        List<Player> eligible = new ArrayList<>();
        for (Player target : g.members) {
            if (eligibleRaidJumpTarget(eng, self, target, radius, skipAuraType)) {
                eligible.add(target);
            }
        }
        if (eligible.isEmpty()) {
            return null;
        }
        return eligible.get(ThreadLocalRandom.current().nextInt(eligible.size()));
    }

    private static boolean eligibleRaidJumpTarget(SpellEngine eng, Player self, Player target,
                                                  float radius, int skipAuraType) {
        if (target == null || target == self || !target.alive()) {
            return false;
        }
        if (target.mapId != self.mapId || self.distance2d(target) > radius) {
            return false;
        }
        return !hasAuraType(eng, target, skipAuraType);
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
