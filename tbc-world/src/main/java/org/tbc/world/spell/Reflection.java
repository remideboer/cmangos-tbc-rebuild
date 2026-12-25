package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Spell Reflection of a warrior, the wards of a mage with their talent, and the enemies that do the same: the spell
 * lands on whoever cast it. CMaNGOS Unit::SpellHitResult and Spell::AddUnitTarget. A spell for an area is not sent back.
 */
public final class Reflection {
    /** SpellMissInfo SPELL_MISS_REFLECT. */
    static final int MISS_REFLECT = 11;
    private static final Logger log = LoggerFactory.getLogger(Reflection.class);
    private static final Set<Integer> AURAS =
            Set.of(AuraEngine.SPELL_AURA_REFLECT_SPELLS, AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL);
    /** SPELL_ATTR_IS_ABILITY, SPELL_ATTR_PASSIVE and SPELL_ATTR_NO_IMMUNITIES. */
    private static final int NEVER = 0x10 | 0x40 | 0x20000000;
    private static final int EX_NO_REFLECTION = 0x80;

    private final Set<Integer> spells = new HashSet<>();

    /** IsReflectableSpell, for what its row says about it. */
    public void put(int spell, int damageClass, int attributes, int attributesEx) {
        if (damageClass == SpellTraits.MAGIC && (attributes & NEVER) == 0 && (attributesEx & EX_NO_REFLECTION) == 0) {
            spells.add(spell);
        }
    }

    /** One roll. True: {@code sp} goes back to {@code caster}, and a reflection with charges has lost one. */
    boolean reflects(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        if (caster == target || !target.alive() || !spells.contains(sp.id()) || !e.rules.auraTargets.harmful(sp.id())
                || (1 - e.missRoll.getAsDouble()) * 100 >= target.reflectChance(sp.school())) {
            return false;
        }
        for (int i = 0; i < target.auras.size(); i++) {
            Unit.Aura aura = target.auras.get(i);
            ProcRules.Rule rule = e.rules.procRules.spent(aura.spellId());
            if (rule == null || !sendsBack(e, aura.spellId())) {
                continue;
            }
            if (Procs.over(aura, nowMs)) {
                // It sent its last spell back a moment ago, and the next tick takes it away.
                return false;
            }
            Procs.spendCharge(target, i, rule.charges(), nowMs);
        }
        e.rules.resists.refuse(target, sp.id());
        return true;
    }

    /** What the client reads behind the reflection: nothing, or that the caster is immune to its own spell. */
    static MeleeAbility.Hit shown(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        return e.rules.immunity.whole(e, target, caster, sp) ? MeleeAbility.Hit.REFLECT_IMMUNE : MeleeAbility.Hit.REFLECT;
    }

    private static boolean sendsBack(SpellEngine e, int spell) {
        SpellInfo first = e.info(spell);
        List<SpellInfo> more = e.extraEffectsOf(spell);
        return first != null && AURAS.contains(first.aura())
                || more != null && more.stream().anyMatch(x -> AURAS.contains(x.aura()));
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT Id, DmgClass, Attributes, AttributesEx FROM spell_template")) {
            while (rs.next()) {
                put(rs.getInt("Id"), rs.getInt("DmgClass"), SpellTemplateLoader.sqlInt(rs, "Attributes"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx"));
            }
        } catch (Exception e) {
            log.warn("spell reflection not loaded, no spell is sent back: {}", e.getMessage());
        }
    }
}
