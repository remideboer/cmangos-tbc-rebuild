package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_ATTACK_ME;
import static org.tbc.world.spell.SpellEngine.EFFECT_MODIFY_THREAT_PERCENT;
import static org.tbc.world.spell.SpellEngine.EFFECT_REDIRECT_THREAT;
import static org.tbc.world.spell.SpellEngine.EFFECT_SANCTUARY;
import static org.tbc.world.spell.SpellEngine.EFFECT_THREAT;

import org.tbc.world.combat.ThreatManager;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellThreats;

/**
 * Effects on whom a creature fights: taunting, adding, lowering and passing on threat, and leaving the fight.
 *
 * <p>Changes when: a spell effect changes threat in another way.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@code ThreatManager} (keeps the list of a
 * creature), {@code ThreatModifiers} (what the caster makes of it).
 */
public final class ThreatEffects {

    private ThreatEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_SANCTUARY, (e, caster, target, sp, now) -> {
            sanctuary(target);
            if (target instanceof Player p) {
                e.rules.scripts.leaveFight(p);
            }
            return 0;
        });
        t.register(EFFECT_ATTACK_ME, (e, caster, target, sp, now) -> {
            attackMe(caster, target);
            return 0;
        });
        t.register(EFFECT_THREAT, (e, caster, target, sp, now) -> {
            addThreat(caster, target, e.rules.threatModifiers.scale(caster, EffectAmount.of(sp), sp.school(), sp.id()));
            return 0;
        });
        t.register(EFFECT_MODIFY_THREAT_PERCENT, (e, caster, target, sp, now) -> {
            modifyThreatPercent(caster, target, (sp.minDmg() + sp.maxDmg()) / 2);
            return 0;
        });
        t.register(EFFECT_REDIRECT_THREAT, (e, caster, target, sp, now) -> {
            redirectThreat(caster, target);
            return 0;
        });
    }

    /** Effect 79 — SPELL_EFFECT_SANCTUARY. CMaNGOS CombatStop. */
    public static void sanctuary(Unit target) {
        if (target == null) {
            return;
        }
        target.combatStop();
    }

    /**
     * Effect 114 — SPELL_EFFECT_ATTACK_ME. CMaNGOS EffectTaunt: skip if already
     * attacking caster; equalize threat to highest and force victim.
     */
    public static void attackMe(Unit caster, Unit target) {
        if (caster == null || !(target instanceof Creature c)) {
            return;
        }
        if (c.victim == caster.guid) {
            return;
        }
        float added = c.threatManager.highestThreat() - c.threatManager.threatOf(caster);
        c.threatManager.add(caster, added);
        c.victim = caster.guid;
    }

    /** Effect 63 — SPELL_EFFECT_THREAT. CMaNGOS: living creature threat list, AddThreat(caster, damage). */
    public static void addThreat(Unit caster, Unit target, float amount) {
        if (caster == null || !(target instanceof Creature c) || !caster.alive() || !c.alive() || amount <= 0) {
            return;
        }
        c.threatManager.add(caster, amount);
    }

    /**
     * Effect 130 — SPELL_EFFECT_REDIRECT_THREAT. CMaNGOS EffectRedirectThreat:
     * caster HostileRefManager SetThreatRedirection(unitTarget). Misdirection 34477 effect 3.
     */
    public static void redirectThreat(Unit caster, Unit target) {
        if (caster == null || target == null) {
            return;
        }
        caster.setThreatRedirection(target.guid);
    }

    /**
     * Effect 125 — SPELL_EFFECT_MODIFY_THREAT_PERCENT. CMaNGOS modifyThreatPercent(caster, damage).
     * Soulshatter 32835 is -50. Percent is signed; below -100 drops the ref.
     */
    public static void modifyThreatPercent(Unit caster, Unit target, int percent) {
        if (caster == null || !(target instanceof Creature c)) {
            return;
        }
        c.threatManager.modifyThreatPercent(caster, percent);
    }
}
