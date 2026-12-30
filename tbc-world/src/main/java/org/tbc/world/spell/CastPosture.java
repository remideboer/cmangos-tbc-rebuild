package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The form, the stealth and the side of the target that a spell asks for (Spell::CheckCast,
 * GetErrorAtShapeshiftedCast).
 *
 * <p>Changes when: a condition of this kind is added or corrected.
 * <p>Works with: {@link SpellRules} (asks it at a cast), {@link Forms} (which form counts as none), {@link Combat} (in
 * front or behind), {@link ClasslessCharacterPolicy} (a Hero needs no stance or form).
 */
public final class CastPosture {
    private static final Logger log = LoggerFactory.getLogger(CastPosture.class);

    /** SpellDefines.h SpellCastResult. */
    static final int SPELL_FAILED_NOT_BEHIND = 0x35;
    static final int SPELL_FAILED_NOT_INFRONT = 0x39;
    static final int SPELL_FAILED_NOT_SHAPESHIFT = 0x40;
    static final int SPELL_FAILED_ONLY_SHAPESHIFT = 0x59;
    static final int SPELL_FAILED_ONLY_STEALTHED = 0x5A;
    static final int SPELL_FAILED_UNIT_NOT_INFRONT = 0x81;

    /** SpellDefines.h attributes. */
    private static final int ATTR_NOT_SHAPESHIFT = 0x00010000;
    private static final int ATTR_ONLY_STEALTHED = 0x00020000;
    /** Gouge: an ability, not while shifted, that leaves the weapon out and stops the attack. */
    private static final int GOUGE = 0x00150010;
    private static final int ATTR_EX_STARTS_ATTACK = 0x00000200;
    private static final int ATTR_EX2_ALLOW_WHILE_NOT_SHIFTED = 0x00080000;
    private static final int ATTR_EX2_COMBAT_AFTER_CAST = 0x00100000;
    private static final int SERVER_SIDE_FACING_BACK = 0x00000008;
    private static final int FACING_IN_FRONT = 0x1;
    private static final int FAMILY_DRUID = 7;
    /** Pounce kept the flags, but not the limit, since patch 2.0.1. */
    private static final long POUNCE = 0x00020000L;
    private static final float HALF_TURN = (float) Math.PI;

    /** One spell. {@code behind}: at the back of the target; {@code facing}: the caster looks at it. */
    public record Row(int attributes, int attributesEx2, int stances, int stancesNot, boolean behind, boolean facing) {
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    /** Forms in which spells work as without one: Tree of Life, the stances, Shadowform, Stealth, Moonkin Form. */
    private final Set<Integer> likeNormal = new HashSet<>(Set.of(2, 17, 18, 19, 28, 30, 31));

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    /** SpellShapeshiftForm.dbc m_flags 1. */
    public void likeNormal(int form) {
        likeNormal.add(form);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, Attributes, AttributesEx, AttributesEx2, AttributesServerside, "
                     + "Stances, StancesNot, FacingCasterFlags, SpellFamilyName, SpellFamilyFlags FROM spell_template")) {
            while (rs.next()) {
                int ex2 = (int) rs.getLong("AttributesEx2");
                boolean back = ((int) rs.getLong("AttributesServerside") & SERVER_SIDE_FACING_BACK) != 0
                        || (ex2 & ATTR_EX2_COMBAT_AFTER_CAST) != 0
                        && ((int) rs.getLong("AttributesEx") & ATTR_EX_STARTS_ATTACK) != 0
                        && !(rs.getInt("SpellFamilyName") == FAMILY_DRUID && (rs.getBigDecimal("SpellFamilyFlags").longValue() & POUNCE) != 0);
                put(rs.getInt("Id"), new Row((int) rs.getLong("Attributes"), ex2, (int) rs.getLong("Stances"),
                        (int) rs.getLong("StancesNot"), back, (rs.getInt("FacingCasterFlags") & FACING_IN_FRONT) != 0));
            }
        } catch (SQLException e) {
            log.warn("stances and facing of spells not loaded: {}", e.getMessage());
        }
    }

    /** What a player hears when a cast starts; 0 when nothing is in the way. A Hero has no forms to keep to. */
    int castError(Player caster, Unit target, int spell) {
        Row row = rows.get(spell);
        if (row == null) {
            return 0;
        }
        if (!ClasslessCharacterPolicy.isClassless(caster)) {
            int shape = shapeError(row, caster.shapeshiftForm());
            if (shape != 0) {
                return shape;
            }
            if (unseenOnly(row) && !stealthed(caster)) {
                return SPELL_FAILED_ONLY_STEALTHED;
            }
        }
        int side = sideError(caster, target, spell);
        return side != 0 ? side : facingError(caster, target, spell);
    }

    /** Also when the cast bar is full: who turned away in the meantime does not hit. */
    int facingError(Player caster, Unit target, int spell) {
        Row row = rows.get(spell);
        return row != null && row.facing && target != caster && !MeleeReach.hasInArc(caster, target, HALF_TURN)
                ? SPELL_FAILED_UNIT_NOT_INFRONT : 0;
    }

    /** Backstab needs the back of the target, Gouge its face. */
    int sideError(Unit caster, Unit target, int spell) {
        Row row = rows.get(spell);
        if (row == null || target == caster) {
            return 0;
        }
        boolean seen = MeleeReach.hasInArc(target, caster, HALF_TURN);
        boolean looking = MeleeReach.hasInArc(caster, target, HALF_TURN);
        if (row.behind && (seen || !looking)) {
            return SPELL_FAILED_NOT_BEHIND;
        }
        return row.attributes == GOUGE && !(seen && looking) ? SPELL_FAILED_NOT_INFRONT : 0;
    }

    /**
     * For a companion, that does not change form by itself. Only a druid keeps to its form: a warrior uses every ability
     * in every stance. {@code form} is the one it is in or could be in.
     */
    public int companionError(Player character, int form, int spell) {
        Row row = rows.get(spell);
        return row == null || character.clazz != Player.CLASS_DRUID ? 0 : shapeError(row, form);
    }

    /** Ambush, Garrote, Cheap Shot, Pounce, Ravage. */
    boolean stealthOnly(int spell) {
        Row row = rows.get(spell);
        return row != null && unseenOnly(row);
    }

    static boolean stealthed(Unit unit) {
        return unit.concealment.stealthAuraCount() > 0;
    }

    private static boolean unseenOnly(Row row) {
        return (row.attributes & ATTR_ONLY_STEALTHED) != 0;
    }

    private int shapeError(Row row, int form) {
        int mask = form == 0 ? 0 : 1 << form - 1;
        if ((mask & row.stancesNot) != 0) {
            return SPELL_FAILED_NOT_SHAPESHIFT;
        }
        if ((mask & row.stances) != 0) {
            return 0;
        }
        if (form != 0 && !likeNormal.contains(form)) {
            return (row.attributes & ATTR_NOT_SHAPESHIFT) != 0 ? SPELL_FAILED_NOT_SHAPESHIFT
                    : row.stances != 0 ? SPELL_FAILED_ONLY_SHAPESHIFT : 0;
        }
        return row.stances != 0 && (row.attributesEx2 & ATTR_EX2_ALLOW_WHILE_NOT_SHIFTED) == 0
                ? SPELL_FAILED_ONLY_SHAPESHIFT : 0;
    }
}
