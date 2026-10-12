package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.ArrayList;

/**
 * CMaNGOS Unit::HandleRaidProcFromChargeWithValueAuraProc — taken damage heals for aura
 * amount and consumes the holder. Raid jump deferred.
 */
public final class SpellRaidProc {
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
            int heal = (sp.minDmg() + sp.maxDmg()) / 2;
            if (heal > 0) {
                int next = Math.min(victim.maxHealth(), victim.health() + heal);
                victim.setHealth(next);
            }
            eng.cancelAura(victim, a.spellId());
            eng.unapplyAura(victim, a.spellId());
            return;
        }
    }
}
