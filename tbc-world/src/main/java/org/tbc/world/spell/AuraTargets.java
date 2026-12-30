package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Who each effect of a spell is meant for, and from that whether its aura is a buff or a debuff.
 *
 * <p>Changes when: the database gets another way to say whom an effect is meant for.
 * <p>Works with: {@link AuraSlots} (the side of the icons), {@link AuraPairs} and {@link AuraStacking} (buffs and
 * debuffs), {@code CompanionOrders} (whether a companion can aim it at an enemy), {@link PetSpells} (spells meant for
 * the pet).
 */
public final class AuraTargets {
    private static final Logger log = LoggerFactory.getLogger(AuraTargets.class);

    private static final int EFFECTS = 3;
    private static final int TARGET_UNIT_CASTER = 1;
    private static final int TARGET_UNIT_ENEMY = 6;
    /** TARGET_UNIT: a friend or an enemy, as with Holy Shock. */
    private static final int TARGET_UNIT = 25;
    /** TARGET_UNIT_FRIEND. */
    private static final int TARGET_FRIEND = 21;
    /** TARGET_ENUM_UNITS_SCRIPT_AOE_AT_SRC_LOC. */
    private static final int TARGET_SCRIPT_AROUND_SOURCE = 7;
    /** SpellTargetDefines.h entries that SpellTargets.cpp marks TARGET_HARMFUL. */
    private static final Set<Integer> HARMFUL = Set.of(2, 6, 13, 15, 16, 24, 28, 36, 54, 93);
    /** SharedDefines.h SpellAttributes, AttributesEx3 and AttributesEx4. */
    private static final int ATTR_PASSIVE = 0x00000040;
    private static final int ATTR_PEACEFUL = 0x10000000;
    private static final int ATTR_DEBUFF = 0x04000000;
    private static final int ATTR_WHILE_DEAD = 0x00800000;
    private static final int ATTR_NO_CANCEL = 0x80000000;
    private static final int ATTR_EX3_NO_RES_TIMER = 0x10;
    private static final int ATTR_EX3_ALLOW_WHILE_DEAD = 0x00100000;
    private static final int ATTR_EX4_BUFF = 0x00001000;

    /** One spell. {@code a} and {@code b} are EffectImplicitTargetA1-3 and B1-3. */
    public record Row(int attributes, int attributesEx3, int attributesEx4, int[] effects, int[] a, int[] b) {
        private boolean harms(int i) {
            return HARMFUL.contains(a[i]) || HARMFUL.contains(b[i])
                    || effects[i] == SpellEngine.EFFECT_APPLY_AREA_AURA_ENEMY;
        }

        private boolean isAura(int i) {
            return effects[i] == SpellEngine.EFFECT_APPLY_AURA
                    || SpellEngine.APPLY_AREA_AURA_EFFECTS.contains(effects[i]);
        }

        /** IsPositiveAuraEffect. */
        private boolean buff(int i) {
            return (attributesEx4 & ATTR_EX4_BUFF) != 0 || (attributes & ATTR_DEBUFF) == 0 && !harms(i);
        }
    }

    private final Map<Integer, Row> rows = new HashMap<>();

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    public boolean known(int spell) {
        return rows.containsKey(spell);
    }

    /** EffectImplicitTargetA1; 0 = none or unknown. */
    public int first(int spell) {
        Row row = rows.get(spell);
        return row == null ? 0 : row.a[0];
    }

    /** EffectImplicitTargetB1. */
    int second(int spell) {
        Row row = rows.get(spell);
        return row == null ? 0 : row.b[0];
    }

    /** IsPositiveEffect of effect {@code index} (0 to 2). A spell without a row is a buff. */
    boolean buff(int spell, int index) {
        Row row = rows.get(spell);
        return row == null || row.buff(index);
    }

    /** SpellAuraHolder::IsPositive: one harmful aura makes the whole icon a debuff. A spell without a row is a buff. */
    public boolean positive(int spell) {
        Row row = rows.get(spell);
        if (row == null) {
            return true;
        }
        for (int i = 0; i < row.effects.length; i++) {
            if (row.isAura(i) && !row.buff(i)) {
                return false;
            }
        }
        return true;
    }

    /** One of its effects is meant for an enemy. */
    public boolean harmful(int spell) {
        Row row = rows.get(spell);
        return row != null && java.util.stream.IntStream.range(0, row.a.length).anyMatch(row::harms);
    }

    /** No effect is for an enemy, and the first one does not leave it to the caster. A spell without a row is not. */
    public boolean forFriend(int spell) {
        Row row = rows.get(spell);
        return row != null && row.a[0] != TARGET_UNIT && !harmful(spell);
    }

    /** Its first effect is for the one enemy the player chose, so it cannot do without. */
    boolean needsEnemy(int spell) {
        Row row = rows.get(spell);
        return row != null && row.a[0] == TARGET_UNIT_ENEMY;
    }

    /** One of its effects is for a unit that somebody else chooses. */
    public boolean forOneUnit(int spell) {
        Row row = rows.get(spell);
        return row != null && java.util.stream.IntStream.of(row.a).anyMatch(a -> a == TARGET_UNIT || a == TARGET_FRIEND);
    }

    /** Its first effect is for the caster alone. */
    public boolean onlyCaster(int spell) {
        Row row = rows.get(spell);
        return row != null && row.a[0] == TARGET_UNIT_CASTER;
    }

    /** Effect {@code index} is for the pet of the caster. */
    boolean forPet(int spell, int index) {
        Row row = rows.get(spell);
        return row != null && index < row.a.length && row.a[index] == PetSpells.TARGET_UNIT_CASTER_PET;
    }

    /** SPELL_ATTR_NOT_IN_COMBAT_ONLY_PEACEFUL. */
    public boolean onlyInPeace(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.attributes & ATTR_PEACEFUL) != 0;
    }

    /** Its first effect looks for units around the caster: enemies, or those of spell_script_target. */
    public boolean aroundCaster(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.harms(0) || row.b[0] == TARGET_SCRIPT_AROUND_SOURCE);
    }

    /** SetAuraFlag: a right click removes a buff, unless the spell forbids it. */
    boolean cancelable(int spell) {
        Row row = rows.get(spell);
        return positive(spell) && (row == null || (row.attributes & ATTR_NO_CANCEL) == 0);
    }

    /**
     * The unit that effect {@code index} (0 to 2) of an NPC's spell lands on: the NPC itself, or {@code chosen}. A
     * harmful effect of a spell the NPC casts on itself goes to {@code foe}, the unit it fights.
     */
    public Unit unitFor(int spell, int index, Unit caster, Unit chosen, Unit foe) {
        Row row = rows.get(spell);
        if (row == null || index >= row.a.length) {
            return chosen;
        }
        if (row.a[index] == TARGET_UNIT_CASTER) {
            return caster;
        }
        if (row.a[index] == PetSpells.TARGET_UNIT_CASTER_PET && caster instanceof Player owner
                && PetSpells.bodyOf(owner) != null) {
            return PetSpells.bodyOf(owner);
        }
        return chosen == caster && foe != null && row.harms(index) ? foe : chosen;
    }

    /** SPELL_ATTR_ALLOW_CAST_WHILE_DEAD, of Use Soulstone and Reincarnation, or passive. */
    boolean castableWhileDead(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.attributes & (ATTR_WHILE_DEAD | ATTR_PASSIVE)) != 0;
    }

    /** Neither passive nor allowed on the dead. A spell without a row stays. */
    public boolean endsOnDeath(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.attributes & ATTR_PASSIVE) == 0
                && (row.attributesEx3 & ATTR_EX3_ALLOW_WHILE_DEAD) == 0;
    }

    /** SPELL_ATTR_EX3_NO_RES_TIMER, of Rebirth: who is offered it need not wait for the corpse. */
    boolean waitsForCorpse(int spell) {
        Row row = rows.get(spell);
        return row == null || (row.attributesEx3 & ATTR_EX3_NO_RES_TIMER) == 0;
    }

    /** False when effect {@code index} stays on the caster and the holder is somebody else. */
    boolean reaches(int spell, int index, boolean onCaster) {
        Row row = rows.get(spell);
        return onCaster || row == null || index >= row.a.length || row.a[index] != TARGET_UNIT_CASTER;
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, Attributes, AttributesEx3, AttributesEx4, Effect1, Effect2, Effect3, "
                     + "EffectImplicitTargetA1, EffectImplicitTargetA2, EffectImplicitTargetA3, "
                     + "EffectImplicitTargetB1, EffectImplicitTargetB2, EffectImplicitTargetB3 FROM spell_template")) {
            while (rs.next()) {
                put(rs.getInt("Id"), new Row(SpellTemplateLoader.sqlInt(rs, "Attributes"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx3"), SpellTemplateLoader.sqlInt(rs, "AttributesEx4"),
                        three(rs, "Effect"),
                        three(rs, "EffectImplicitTargetA"), three(rs, "EffectImplicitTargetB")));
            }
        } catch (Exception e) {
            log.warn("targets of spell effects not loaded, every aura is shown as a buff: {}", e.getMessage());
        }
    }

    static int[] three(ResultSet rs, String column) throws java.sql.SQLException {
        int[] out = new int[EFFECTS];
        for (int i = 0; i < EFFECTS; i++) {
            out[i] = SpellTemplateLoader.sqlInt(rs, column + (i + 1));
        }
        return out;
    }
}
