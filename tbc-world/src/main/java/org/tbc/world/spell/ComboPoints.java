package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The combo points of a rogue or cat: who gets them, on whom they stand, and what a finishing move makes of them in
 * damage, duration and energy (CMaNGOS NeedsComboPoints, CalculateSpellEffectValue, CalculateSpellDuration). Overpower
 * of a warrior works with the same means: its point comes from {@link org.tbc.world.combat.Reactives} when the target
 * dodges.
 *
 * <p>Changes when: a finishing move counts its points in another way.
 * <p>Works with: {@link SpellEngine} (asks it at a cast), {@link Aftermath} (points after a landing),
 * {@link SpellMods} (talents), {@link PowerBars} (energy that comes back).
 */
public final class ComboPoints {
    /** SpellDefines.h SPELL_ATTR_EX_FINISHING_MOVE_DAMAGE. */
    static final int FINISHING_MOVE_DAMAGE = 0x00100000;
    /** SpellDefines.h SPELL_ATTR_EX_FINISHING_MOVE_DURATION. */
    static final int FINISHING_MOVE_DURATION = 0x00400000;
    /** SpellEffects.cpp SPELLFAMILY_ROGUE eviscerate flag. */
    static final int FAMILY_EVISCERATE = 0x00020000;
    private static final int WARRIOR = 4;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final long FAMILY_REND = 0x20L;
    /** Ferocious Bite does its damage at once, Rip over time. */
    private static final long FAMILY_BITE_OR_RIP = 0x800000L;
    private static final long FAMILY_RUPTURE = 0x100000L;
    private static final long FAMILY_ENVENOM = 0x800000000L;
    private static final float OF_POWER_PER_POINT = 0.03f;
    private static final float REND_OF_SWING = 0.00743f;
    /** More points than this add no attack power to a tick. */
    private static final int RIP_POINTS = 4;
    private static final int RUPTURE_POINTS = 3;
    /** Bonus of two pieces of Deathmantle: more damage of Eviscerate and Envenom for each point. */
    private static final int DEATHMANTLE = 37169;
    private static final int DEATHMANTLE_PER_POINT = 40;
    /** Idol of Feral Shadows: more damage of each tick of Rip for each point. */
    private static final int FERAL_SHADOWS = 34241;
    /** SpellTargetDefines.h TARGET_UNIT_CASTER. */
    static final int TARGET_UNIT_CASTER = 1;
    /** SpellDefines.h SPELL_FAILED_NO_COMBO_POINTS. */
    static final int SPELL_FAILED_NO_COMBO_POINTS = 0x49;

    private static final class Row {
        int attributesEx;
        float perCombo;
        int familyFlags;
        int maxDurationMs;
        final int[] implicitA = new int[3];
    }

    private final Map<Integer, Row> rows = new HashMap<>();

    /** Rank-1 rows from Spell.dbc for an engine that has not loaded spell_template. */
    void seed(Map<Integer, List<SpellInfo>> extraEffects) {
        extraEffects.put(1752, new ArrayList<>(List.of(
                new SpellInfo(1752, SpellEngine.EFFECT_ADD_COMBO_POINTS, 0, 0, 0, 1, 1, 5f))));
        // Eviscerate 2098: AttributesEx 1049088, EffectPointsPerComboPoint1 5, family 0x820000.
        note(2098, 0x100200, 5f, 0x820000, 0);
        // Slice and Dice 5171: AttributesEx 4195328, Duration[2] 21000. Seed aura is effect 1 on the caster.
        note(5171, 0x400400, 0f, 0, 21_000);
        // Overpower 7384: AttributesEx 0x48100200.
        note(7384, 0x48100200, 0f, 0, 0);
        noteTargets(5171, TARGET_UNIT_CASTER, 0, 0);
    }

    void note(int id, int attributesEx, float perCombo, int familyFlags, int maxDurationMs) {
        if (id <= 0) {
            return;
        }
        boolean finishing = (attributesEx & (FINISHING_MOVE_DAMAGE | FINISHING_MOVE_DURATION)) != 0;
        if (!finishing && perCombo == 0f && (familyFlags & FAMILY_EVISCERATE) == 0) {
            return;
        }
        Row existing = rows.get(id);
        Row row = existing != null ? existing : new Row();
        if (attributesEx != 0) {
            row.attributesEx = attributesEx;
        }
        if (perCombo != 0f) {
            row.perCombo = perCombo;
        }
        if (familyFlags != 0) {
            row.familyFlags = familyFlags;
        }
        if (maxDurationMs > 0) {
            row.maxDurationMs = maxDurationMs;
        }
        rows.put(id, row);
    }

    /** Only caster-targeted effects are stored; other implicit targets already follow the packet unit. */
    void noteTargets(int id, int a1, int a2, int a3) {
        if (id <= 0 || (a1 != TARGET_UNIT_CASTER && a2 != TARGET_UNIT_CASTER && a3 != TARGET_UNIT_CASTER)) {
            return;
        }
        Row row = rows.get(id);
        if (row == null || (row.attributesEx & FINISHING_MOVE_DURATION) == 0) {
            return;
        }
        if (a1 != 0) {
            row.implicitA[0] = a1;
        }
        if (a2 != 0) {
            row.implicitA[1] = a2;
        }
        if (a3 != 0) {
            row.implicitA[2] = a3;
        }
    }

    /** Spell::CheckCast — unit target must be the combo target. Checked before the GCD. */
    int castError(Player caster, Unit target, SpellInfo sp) {
        if (caster == null || sp == null) {
            return 0;
        }
        Row row = rows.get(sp.id());
        if (row == null || (row.attributesEx & (FINISHING_MOVE_DAMAGE | FINISHING_MOVE_DURATION)) == 0) {
            return 0;
        }
        if (target != null && target.guid == caster.comboTargetGuid()) {
            return 0;
        }
        return SPELL_FAILED_NO_COMBO_POINTS;
    }

    /** EffectPointsPerComboPoint. Only first effects have it: Rupture, Eviscerate, and Expose Armor with a minus. */
    int ofPoints(Unit caster, int spell, int index) {
        Row row = index == 0 ? rows.get(spell) : null;
        return row == null || row.perCombo == 0f ? 0 : (int) (row.perCombo * points(caster));
    }

    private static int points(Unit caster) {
        Player player = caster == null ? null : Procs.character(caster);
        return player == null ? 0 : player.comboPoints();
    }

    /**
     * Spell::EffectSchoolDMG for the finishing moves with a script: what Eviscerate, Envenom and Ferocious Bite do on
     * top of {@code amount}. Envenom takes a dose of poison and Ferocious Bite takes all energy.
     */
    int script(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int amount) {
        Row row = rows.get(sp.id());
        int points = row == null ? 0 : points(caster);
        if (points == 0) {
            return 0;
        }
        float ofPower = caster.totalAttackPowerValue() * OF_POWER_PER_POINT;
        SpellRules.Row family = e.rules.of(sp.id());
        if (family.family() == DRUID && (family.familyFlags() & FAMILY_BITE_OR_RIP) != 0) {
            return (int) (ofPower * points) + (int) (allEnergy(e, caster) * family.multiplier());
        }
        boolean envenom = family.family() == ROGUE && (family.familyFlags() & FAMILY_ENVENOM) != 0;
        if (!envenom && (row.familyFlags & FAMILY_EVISCERATE) == 0) {
            return 0;
        }
        int set = wears(caster, DEATHMANTLE) ? DEATHMANTLE_PER_POINT * points : 0;
        if (!envenom) {
            return (int) (ofPower * points) + set;
        }
        int doses = e.rules.consumed.doses(e, caster, target, points);
        return set + (doses == 0 ? 0 : amount * (doses - 1) + (int) (ofPower * doses));
    }

    /** What is left after the price of the spell; the bar is empty from now on. */
    private static int allEnergy(SpellEngine e, Unit caster) {
        int left = caster.getInt(UpdateFields.UNIT_FIELD_POWER4);
        PowerBars bars = PowerBars.of(caster);
        caster.setInt(UpdateFields.UNIT_FIELD_POWER4, 0);
        Procs.character(caster).setInt(UpdateFields.UNIT_FIELD_POWER4, 0);
        if (e.effectSend != null) {
            bars.send(e.effectSend);
        }
        return left;
    }

    private static boolean wears(Unit caster, int spell) {
        return Procs.character(caster).gear.spells.contains(spell);
    }

    /** Aura::HandlePeriodicDamage: the part of the attack power in each tick of Rend, Rip and Rupture. */
    int ofPower(SpellEngine e, Unit caster, SpellInfo sp) {
        SpellRules.Row row = e.rules.of(sp.id());
        long flags = row.familyFlags();
        if (row.family() == WARRIOR && (flags & FAMILY_REND) != 0) {
            return (int) ((caster.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE)
                    + caster.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE)) / 2 * REND_OF_SWING);
        }
        int points = points(caster);
        if (points > 0 && row.family() == DRUID && (flags & FAMILY_BITE_OR_RIP) != 0) {
            return (wears(caster, FERAL_SHADOWS) ? TriggeredSpells.worth(e.info(FERAL_SHADOWS)) * points : 0)
                    + (int) (caster.totalAttackPowerValue() * Math.min(RIP_POINTS, points) / 100);
        }
        return row.family() == ROGUE && (flags & FAMILY_RUPTURE) != 0
                ? (int) (caster.totalAttackPowerValue() * Math.min(RUPTURE_POINTS, points) / 100) : 0;
    }

    /**
     * CalculateSpellDuration: base + (max - base) * points / 5.
     * An extra effect row has no duration of its own; the primary spell does.
     */
    int durationMs(SpellEngine engine, SpellInfo sp, Unit caster) {
        if (sp == null) {
            return 30_000;
        }
        int ms = SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_DURATION, baseDurationMs(engine, sp, caster));
        return engine == null ? ms : engine.rules.traits.hastedMs(caster, sp.id(), ms);
    }

    private int baseDurationMs(SpellEngine engine, SpellInfo sp, Unit caster) {
        int explicit = sp.durationMs();
        if (explicit <= 0 && engine != null) {
            SpellInfo primary = engine.info(sp.id());
            if (primary != null && primary.durationMs() > 0) {
                explicit = primary.durationMs();
            }
        }
        Row row = rows.get(sp.id());
        Player player = caster == null ? null : Procs.character(caster);
        if (row != null && row.maxDurationMs > explicit && player != null) {
            return explicit + (row.maxDurationMs - explicit) * player.comboPoints() / 5;
        }
        return SpellEngine.auraDurationMs(explicit == sp.durationMs() ? sp : sp.withDuration(explicit));
    }

    Unit effectUnit(int spellId, int index, Unit caster, Unit packetTarget) {
        Row row = rows.get(spellId);
        if (row == null || caster == null || index < 0 || index > 2
                || (row.attributesEx & FINISHING_MOVE_DURATION) == 0
                || row.implicitA[index] != TARGET_UNIT_CASTER) {
            return packetTarget;
        }
        return caster;
    }

    /** The points of a companion belong to the character it stands for. */
    public static void add(Unit caster, Unit target, int count) {
        Player p = caster == null ? null : Procs.character(caster);
        if (p != null && target != null && count > 0) {
            p.addComboPoints(target, count);
        }
    }

    boolean finishes(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.attributesEx & (FINISHING_MOVE_DAMAGE | FINISHING_MOVE_DURATION)) != 0;
    }

    /** Clear after a successful finisher. One that the target avoided keeps the points, Kidney Shot as well. */
    void consume(Player caster, SpellInfo sp, boolean missed) {
        if (caster == null || sp == null || missed) {
            return;
        }
        Row row = rows.get(sp.id());
        if (row == null || (row.attributesEx & (FINISHING_MOVE_DAMAGE | FINISHING_MOVE_DURATION)) == 0) {
            return;
        }
        caster.clearComboPoints();
    }
}
