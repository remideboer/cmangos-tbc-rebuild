package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/**
 * Spells that take health or mana, and what the caster gets for it: Death Coil, Drain Life, Mana Burn, Mana Shield.
 * EffectMultipleValue says how much of it, and some talents change that. CMaNGOS EffectHealthLeech, EffectPowerDrain,
 * EffectPowerBurn and their auras. Also what a spell costs for each second, such as Health Funnel.
 *
 * <p>Changes when: a spell that takes health or mana has to give something else for it.
 * <p>Works with: {@link SpellRules} (holds it), {@link SpellMods} (talents that give more), {@link SchoolAbsorbs}
 * (shields that stop it), {@link Channels} (what a channel costs each second), {@link SpellCastPackets} (the combat
 * log).
 */
public final class Drains {
    private static final Logger log = LoggerFactory.getLogger(Drains.class);
    private static final int EFFECTS = 3;
    private static final String EFFECT_IDS = "(" + SpellEngine.EFFECT_POWER_DRAIN + ", "
            + SpellEngine.EFFECT_HEALTH_LEECH + ", " + SpellEngine.EFFECT_POWER_BURN + ")";
    private static final String AURA_IDS = "(" + AuraEngine.SPELL_AURA_PERIODIC_LEECH + ", "
            + AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH + ", " + AuraEngine.SPELL_AURA_MANA_SHIELD + ", "
            + AuraEngine.SPELL_AURA_POWER_BURN_MANA + ")";

    private final Map<Integer, float[]> multipliers = new HashMap<>();
    private final Map<Integer, Integer> perSecond = new HashMap<>();

    /** EffectMultipleValue1-3. */
    public void put(int spell, float... values) {
        multipliers.put(spell, java.util.Arrays.copyOf(values, EFFECTS));
    }

    /** ManaPerSecond of a spell that is paid with health. */
    public void putHealthPerSecond(int spell, int health) {
        perSecond.put(spell, health);
    }

    int healthPerSecond(int spell) {
        return perSecond.getOrDefault(spell, 0);
    }

    private double factor(SpellEngine e, Unit owner, SpellInfo sp, double unknown) {
        float[] row = multipliers.get(sp.id());
        return SpellMods.apply(owner, sp.id(), SpellModifiers.SPELLMOD_MULTIPLE_VALUE,
                row == null ? unknown : row[index(e, sp)]);
    }

    /** Where the effect of {@code sp}, whatever its amount, stands in its spell. */
    private static int index(SpellEngine e, SpellInfo sp) {
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        SpellInfo first = e.info(sp.id());
        if (extras == null || first == null || same(first, sp)) {
            return 0;
        }
        return Math.max(0, IntStream.range(0, extras.size()).filter(i -> same(extras.get(i), sp)).findFirst().orElse(-1)
                + 1);
    }

    private static boolean same(SpellInfo a, SpellInfo b) {
        return a.effect() == b.effect() && a.aura() == b.aura();
    }

    /** A leech without a value gives back what it takes. */
    private double leech(SpellEngine e, Unit caster, SpellInfo sp) {
        float[] row = multipliers.get(sp.id());
        double base = row == null || row[index(e, sp)] <= 0f ? 1.0 : row[index(e, sp)];
        return SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_MULTIPLE_VALUE, base);
    }

    /** Effect 9: damage like any other, and health for the caster. Returns the damage. */
    public int health(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (caster == null || !target.alive() || sp.maxDmg() <= 0) {
            return 0;
        }
        int before = target.health();
        int dealt = DirectDamage.deal(e, caster, target, asDamage(sp));
        int gain = caster.alive() ? (int) (Math.min(before, dealt) * factor(e, caster, sp, 1.0)) : 0;
        if (gain > 0) {
            caster.setHealth(caster.health() + gain);
            if (e.effectSend != null) {
                e.effectSend.accept(Opcodes.SMSG_SPELLHEALLOG,
                        SpellCastPackets.encodeHealLog(caster.guid, caster.guid, sp.id(), gain, false));
                show(caster, UpdateFields.UNIT_FIELD_HEALTH, e.effectSend);
            }
        }
        return dealt;
    }

    /** The same spell as school damage. */
    static SpellInfo asDamage(SpellInfo sp) {
        return new SpellInfo(sp.id(), SpellEngine.EFFECT_SCHOOL_DAMAGE, sp.aura(), sp.school(), sp.mana(), sp.minDmg(),
                sp.maxDmg(), sp.maxRange(), sp.misc(), sp.equippedItemClass(), sp.castTimeMs(), sp.gcdMs(),
                sp.recoveryMs(), sp.durationMs(), sp.amplitudeMs(), sp.powerType(), sp.miscB(), sp.costPercent(),
                sp.bonusCoefficient(), sp.attackPowerCoefficient(), sp.maxLevel(), sp.spellLevel());
    }

    /** Effect 8: the caster gets a part of the mana, unless it drains itself or uses something else. No damage. */
    public void power(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (caster == null || !target.alive() || amount <= 0 || powerOf(target) != sp.misc()) {
            return;
        }
        int taken = Math.min(amount, target.power());
        target.setPower(target.power() - taken);
        if (caster != target && powerOf(caster) == sp.misc()) {
            caster.setPower(caster.power() + (int) (taken * factor(e, caster, sp, 1.0)));
        }
    }

    /** Effect 62: burns mana, and a part of it hurts. Returns the damage. */
    public int burn(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (!target.alive() || amount <= 0 || powerOf(target) != sp.misc()) {
            return 0;
        }
        int burned = Math.min(amount, target.power());
        target.setPower(target.power() - burned);
        return hurt(e, caster, target, sp, burned);
    }

    private int hurt(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int burned) {
        int damage = (int) (burned * factor(e, caster, sp, 1.0));
        if (damage <= 0) {
            return 0;
        }
        return DamageRage.taken(caster, target, SchoolAbsorbs.deal(caster, target, sp.school(), e.rules.traits.damage(e, caster, target, sp, damage),
                e.rules.resists.part(e, caster, target, sp, false), a -> e.lastAbsorb = a));
    }

    private static int powerOf(Unit u) {
        return u instanceof Player p ? p.powerType : 0;
    }

    /** What the caster gets of {@code dealt}, the damage of one tick of a leech. */
    int leeched(SpellEngine e, Unit caster, SpellInfo sp, int dealt) {
        return (int) (dealt * leech(e, caster, sp));
    }

    /** What the caster gets of each point of mana that a tick takes. */
    float drained(SpellEngine e, Unit caster, SpellInfo sp) {
        return (float) factor(e, caster, sp, 1.0);
    }

    /** Aura 162: mana burns away with every tick, and hurts. */
    void tickBurn(SpellEngine e, Unit caster, Unit target, SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        int amount = target.applied.tick(sp);
        if (!target.alive() || amount <= 0 || powerOf(target) != sp.misc()) {
            return;
        }
        int burned = Math.min(amount, target.power());
        target.setPower(target.power() - burned);
        show(target, UpdateFields.UNIT_FIELD_POWER1 + sp.misc(), send);
        e.lastAbsorb = 0;
        int dealt = hurt(e, caster, target, sp, burned);
        if (dealt > 0 || e.lastAbsorb > 0) {
            send.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, SpellCastPackets.encodeDamageLog(target.guid, caster.guid, sp,
                    dealt, e.lastAbsorb, e.rules.resists.last(), 0, e.rules.traits.takeCrit()));
            show(target, UpdateFields.UNIT_FIELD_HEALTH, send);
        }
    }

    /** The mana that each point absorbed by the Mana Shield {@code sp} costs its owner from now on. */
    void shield(SpellEngine e, Unit target, SpellInfo sp) {
        if (sp.aura() == AuraEngine.SPELL_AURA_MANA_SHIELD) {
            target.manaShieldCost(sp.id(), (float) factor(e, target, sp, AuraEngine.MANA_SHIELD_DEFAULT_MULTIPLIER));
        }
    }

    static void show(Unit unit, int field, BiConsumer<Integer, byte[]> send) {
        var value = UpdateBuilder.maybeCompress(UpdateBuilder.values(unit, field));
        send.accept(value.opcode(), value.payload());
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Id, EffectMultipleValue1, EffectMultipleValue2, "
                    + "EffectMultipleValue3 FROM spell_template WHERE Effect1 IN " + EFFECT_IDS + " OR Effect2 IN "
                    + EFFECT_IDS + " OR Effect3 IN " + EFFECT_IDS + " OR EffectApplyAuraName1 IN " + AURA_IDS
                    + " OR EffectApplyAuraName2 IN " + AURA_IDS + " OR EffectApplyAuraName3 IN " + AURA_IDS)) {
                while (rs.next()) {
                    put(rs.getInt(1), rs.getFloat(2), rs.getFloat(3), rs.getFloat(4));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Id, PowerType, ManaPerSecond FROM spell_template "
                    + "WHERE ManaPerSecond > 0")) {
                while (rs.next()) {
                    if ((int) rs.getLong(2) == SpellPowerCost.POWER_HEALTH) {
                        putHealthPerSecond(rs.getInt(1), rs.getInt(3));
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("drains give back what they take: {}", ex.getMessage());
        }
    }
}
