package org.tbc.world.gamedata;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * The only class that reads {@code spell_template}, the copy that CMaNGOS made of Spell.dbc. The names of its columns,
 * its numbered triples and its unsigned numbers stop here. docs/adr/0004-one-reader-for-spell-template.md
 *
 * <p>Changes when: the table changes, or {@link SpellTemplate} gets something new.
 * <p>Works with: {@link SpellTemplate} and {@link SpellEffect} (what it makes), {@link GameTable} (runs the query).
 */
public final class SpellTemplateReader {
    private static final int REAGENTS = 8;

    private SpellTemplateReader() {
    }

    public static SpellTemplates read(Connection c) {
        return new SpellTemplates(GameTable.rows(c, "spells", "SELECT * FROM spell_template",
                SpellTemplateReader::spell));
    }

    private static SpellTemplate spell(ResultSet rs) throws SQLException {
        return new SpellTemplate(rs.getInt("Id"), rs.getString("SpellName"), rs.getString("Rank1"),
                new SpellTemplate.Family(bits(rs, "SpellFamilyName"), GameTable.mask(rs, "SpellFamilyFlags")),
                bits(rs, "SpellIconID"), bits(rs, "SchoolMask"), bits(rs, "Dispel"), bits(rs, "Mechanic"),
                bits(rs, "DmgClass"), attributes(rs), casting(rs),
                new SpellTemplate.Cost(bits(rs, "PowerType"), bits(rs, "ManaCost"), bits(rs, "ManaCostPercentage"),
                        bits(rs, "ManaPerSecond"), reagents(rs)),
                new SpellTemplate.Levels(bits(rs, "BaseLevel"), bits(rs, "SpellLevel"), bits(rs, "MaxLevel")),
                demands(rs),
                new SpellTemplate.Gear(bits(rs, "EquippedItemClass"), bits(rs, "EquippedItemSubClassMask"),
                        bits(rs, "EquippedItemInventoryTypeMask")),
                new SpellTemplate.Proc(bits(rs, "ProcFlags"), bits(rs, "ProcChance"), bits(rs, "ProcCharges")),
                bits(rs, "AuraInterruptFlags"), bits(rs, "ChannelInterruptFlags"), bits(rs, "StackAmount"),
                bits(rs, "MaxAffectedTargets"), List.of(effect(rs, 1), effect(rs, 2), effect(rs, 3)));
    }

    private static SpellTemplate.Attributes attributes(ResultSet rs) throws SQLException {
        return new SpellTemplate.Attributes(bits(rs, "Attributes"), bits(rs, "AttributesEx"),
                bits(rs, "AttributesEx2"), bits(rs, "AttributesEx3"), bits(rs, "AttributesEx4"),
                bits(rs, "AttributesEx5"), bits(rs, "AttributesServerside"));
    }

    private static SpellTemplate.Casting casting(ResultSet rs) throws SQLException {
        return new SpellTemplate.Casting(bits(rs, "CastingTimeIndex"), bits(rs, "RangeIndex"),
                bits(rs, "DurationIndex"), bits(rs, "RecoveryTime"), bits(rs, "StartRecoveryTime"),
                bits(rs, "Category"), bits(rs, "CategoryRecoveryTime"), bits(rs, "InterruptFlags"),
                bits(rs, "PreventionType"));
    }

    private static SpellTemplate.Demands demands(ResultSet rs) throws SQLException {
        return new SpellTemplate.Demands(bits(rs, "Stances"), bits(rs, "StancesNot"), bits(rs, "FacingCasterFlags"),
                bits(rs, "CasterAuraState"), bits(rs, "CasterAuraStateNot"), bits(rs, "TargetAuraState"),
                bits(rs, "TargetAuraStateNot"), bits(rs, "TargetCreatureType"), bits(rs, "AreaId"));
    }

    private static List<SpellTemplate.Reagent> reagents(ResultSet rs) throws SQLException {
        List<SpellTemplate.Reagent> out = new ArrayList<>();
        for (int i = 1; i <= REAGENTS; i++) {
            int item = bits(rs, "Reagent" + i);
            if (item > 0) {
                out.add(new SpellTemplate.Reagent(item, bits(rs, "ReagentCount" + i)));
            }
        }
        return List.copyOf(out);
    }

    private static SpellEffect effect(ResultSet rs, int n) throws SQLException {
        return new SpellEffect(bits(rs, "Effect" + n), bits(rs, "EffectApplyAuraName" + n),
                bits(rs, "EffectBasePoints" + n), bits(rs, "EffectBaseDice" + n), bits(rs, "EffectDieSides" + n),
                rs.getFloat("EffectRealPointsPerLevel" + n), rs.getFloat("EffectPointsPerComboPoint" + n),
                bits(rs, "EffectAmplitude" + n), bits(rs, "EffectMiscValue" + n), bits(rs, "EffectMiscValueB" + n),
                (int) GameTable.mask(rs, "EffectItemType" + n), bits(rs, "EffectTriggerSpell" + n), bits(rs, "EffectMechanic" + n),
                bits(rs, "EffectImplicitTargetA" + n), bits(rs, "EffectImplicitTargetB" + n),
                bits(rs, "EffectRadiusIndex" + n), bits(rs, "EffectChainTarget" + n),
                rs.getFloat("EffectMultipleValue" + n), rs.getFloat("DmgMultiplier" + n),
                rs.getFloat("EffectBonusCoefficient" + n), rs.getFloat("EffectBonusCoefficientFromAP" + n));
    }

    private static int bits(ResultSet rs, String column) throws SQLException {
        return GameTable.bits(rs, column);
    }
}
