package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rogue combo points (CMaNGOS NeedsComboPoints, CalculateSpellEffectValue,
 * CalculateSpellDuration, Spell::cast clear). Warrior Overpower uses the same
 * attribute: the point comes from {@link org.tbc.world.combat.Reactives} when the target dodges.
 */
final class ComboPoints {
    /** SpellDefines.h SPELL_ATTR_EX_FINISHING_MOVE_DAMAGE. */
    static final int FINISHING_MOVE_DAMAGE = 0x00100000;
    /** SpellDefines.h SPELL_ATTR_EX_FINISHING_MOVE_DURATION. */
    static final int FINISHING_MOVE_DURATION = 0x00400000;
    /** SpellEffects.cpp SPELLFAMILY_ROGUE eviscerate flag. */
    static final int FAMILY_EVISCERATE = 0x00020000;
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
        if (maxDurationMs > 0 && (row.attributesEx & FINISHING_MOVE_DURATION) != 0) {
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

    /** Effect value plus the eviscerate AP script. 0 when this hit is not the combo target. */
    int bonusDamage(Unit caster, Unit target, SpellInfo sp) {
        Player player = caster == null ? null : Procs.character(caster);
        if (player == null || sp == null || player.comboPoints() <= 0) {
            return 0;
        }
        Row row = rows.get(sp.id());
        if (row == null || target == null || target.guid != player.comboTargetGuid()) {
            return 0;
        }
        int bonus = 0;
        if (row.perCombo != 0f) {
            bonus += (int) (row.perCombo * player.comboPoints());
        }
        if ((row.familyFlags & FAMILY_EVISCERATE) != 0) {
            bonus += (int) (caster.totalAttackPowerValue() * player.comboPoints() * 0.03f);
        }
        return bonus;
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
    static void add(Unit caster, Unit target, int count) {
        Player p = caster == null ? null : Procs.character(caster);
        if (p != null && target != null && count > 0) {
            p.addComboPoints(target, count);
        }
    }

    boolean finishes(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.attributesEx & (FINISHING_MOVE_DAMAGE | FINISHING_MOVE_DURATION)) != 0;
    }

    /** Clear after a successful finisher. A missed damage finisher keeps the points. */
    void consume(Player caster, SpellInfo sp, boolean damageMiss) {
        if (caster == null || sp == null) {
            return;
        }
        Row row = rows.get(sp.id());
        if (row == null || (row.attributesEx & (FINISHING_MOVE_DAMAGE | FINISHING_MOVE_DURATION)) == 0) {
            return;
        }
        if (damageMiss && (row.attributesEx & FINISHING_MOVE_DAMAGE) != 0) {
            return;
        }
        caster.clearComboPoints();
    }
}
