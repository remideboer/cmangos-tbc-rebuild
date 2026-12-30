package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * What ends an aura besides time: an attack, a cast, a step, water, a mount (Spell.dbc AuraInterruptFlags). Stealth
 * ends with a cast, unless the spell may be used while stealthed.
 *
 * <p>Changes when: something new has to end auras, or a flag gets another meaning.
 * <p>Works with: {@link SpellRules} (holds it and passes on the steps of a player), {@link AuraRemoval} (takes the
 * aura off), {@code Interactions} (talking and looting), {@code Instances} (another map), {@link MovementInfo}
 * (whether a player swims or turns).
 */
public final class AuraEndings {
    private static final Logger log = LoggerFactory.getLogger(AuraEndings.class);

    /** SpellAuraInterruptFlags. */
    public static final int HOSTILE_ACTION = 0x1;
    public static final int ACTION = 0x4;
    public static final int MOVING = 0x8;
    public static final int TURNING = 0x10;
    public static final int UNDERWATER = 0x80;
    public static final int ABOVE_WATER = 0x100;
    public static final int INTERACTING = 0x400;
    public static final int LOOTING = 0x800;
    public static final int ITEM_USE = 0x2000;
    public static final int SHAPESHIFTING = 0x8000;
    public static final int ACTION_LATE = 0x10000;
    public static final int MOUNTING = 0x20000;
    /** Leaves the world, and enters it again elsewhere. */
    public static final int CHANGES_MAP = 0x80000 | 0x400000;

    private static final int ATTR_EX_ALLOW_WHILE_STEALTHED = 0x20;
    private static final int ATTR_EX2_ALLOW_WHILE_INVISIBLE = 0x4000;
    private static final int ATTR_EX2_NOT_AN_ACTION = 0x10000000;
    private static final int DISPEL_STEALTH = 5;
    private static final int DISPEL_INVISIBILITY = 6;

    private final Set<Integer> stealthy = new HashSet<>(List.of(SpellEngine.SPELL_STEALTH));
    private final Set<Integer> invisible = new HashSet<>();
    private final Set<Integer> keepsStealth = new HashSet<>();
    private final Set<Integer> keepsInvisibility = new HashSet<>();
    private final Set<Integer> notAnAction = new HashSet<>();
    private long steppedMs;

    /** {@code dispel}: the Dispel type of the aura; the attributes are those of the spell that is cast. */
    public void put(int spell, int dispel, int attributesEx, int attributesEx2) {
        note(stealthy, spell, dispel == DISPEL_STEALTH);
        note(invisible, spell, dispel == DISPEL_INVISIBILITY);
        note(keepsStealth, spell, (attributesEx & ATTR_EX_ALLOW_WHILE_STEALTHED) != 0);
        note(keepsInvisibility, spell, (attributesEx2 & ATTR_EX2_ALLOW_WHILE_INVISIBLE) != 0);
        note(notAnAction, spell, (attributesEx2 & ATTR_EX2_NOT_AN_ACTION) != 0);
    }

    /** {@code spell} is an aura that these SpellAuraInterruptFlags end. */
    public void putFlags(SpellEngine e, int spell, int flags) {
        e.auraInterruptFlags.put(spell, flags);
    }

    private static void note(Set<Integer> set, int spell, boolean in) {
        if (in) {
            set.add(spell);
        }
    }

    /** Spell::Prepare: a cast begins, also one that waits for the next swing. */
    void castBegins(SpellEngine e, Player caster, SpellInfo sp, boolean fromItem, BiConsumer<Integer, byte[]> send) {
        onCast(e, caster, sp, (notAnAction.contains(sp.id()) ? 0 : ACTION) | (fromItem ? ITEM_USE : 0), send);
    }

    /** Spell::cast: the bar is full. */
    void castDone(SpellEngine e, Player caster, SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        onCast(e, caster, sp, notAnAction.contains(sp.id()) ? 0 : ACTION_LATE, send);
    }

    /** A creature casts: its stealth ends, unless the spell may be used while stealthed. */
    public void castBy(SpellEngine e, Creature caster, int spell, BiConsumer<Integer, byte[]> send) {
        SpellInfo sp = e.info(spell);
        if (sp != null && !notAnAction.contains(spell)) {
            onCast(e, caster, sp, ACTION | ACTION_LATE, send);
        }
    }

    /** Unit::RemoveAurasOnCast. */
    private void onCast(SpellEngine e, Unit caster, SpellInfo sp, int flags, BiConsumer<Integer, byte[]> send) {
        for (Unit.Aura a : List.copyOf(caster.auras)) {
            int held = a.spellId();
            boolean kept = held == sp.id() && a.casterGuid() == caster.guid
                    || keepsStealth.contains(sp.id()) && stealthy.contains(held)
                    || keepsInvisibility.contains(sp.id()) && invisible.contains(held);
            if (!kept && (e.auraInterruptFlags(held) & flags) != 0) {
                AuraRemoval.drop(e, caster, held, send);
            }
        }
    }

    /** Player::SetPosition: {@code p} already stands where {@code now} says, and came from the other place. */
    public void moved(SpellEngine e, Player p, float x, float y, float z, float o, MovementInfo before,
            MovementInfo now) {
        int flags = p.x != x || p.y != y || p.z != z ? MOVING | TURNING : p.o != o ? TURNING : 0;
        boolean swam = before != null && swims(before);
        if (swims(now) != swam) {
            flags |= swam ? ABOVE_WATER : UNDERWATER;
        }
        end(e, p, flags);
    }

    private static boolean swims(MovementInfo m) {
        return (m.moveFlags & MovementInfo.MOVEFLAG_SWIMMING) != 0;
    }

    /** The auras of a player that one of {@code flags} ends. */
    public void end(SpellEngine e, Player p, int flags) {
        AuraRemoval.removeWithInterruptFlags(e, p, flags, sink(p));
    }

    /** The aura {@code sp} put {@code target} on a mount or in a form. */
    void changed(SpellEngine e, Unit target, SpellInfo sp) {
        int flags = switch (sp.aura()) {
            case AuraEngine.SPELL_AURA_MOUNTED -> MOUNTING;
            case AuraEngine.SPELL_AURA_MOD_SHAPESHIFT -> SHAPESHIFTING;
            default -> 0;
        };
        if (flags != 0 && target instanceof Player p) {
            onCast(e, p, sp, flags, sink(p));
        }
    }

    /** A harmful spell hit {@code target}, whether it hurt or not. */
    public void hitBy(SpellEngine e, Unit target, int spell, BiConsumer<Integer, byte[]> send) {
        if (e.rules.auraTargets.harmful(spell) && !notAnAction.contains(spell)) {
            AuraRemoval.removeWithInterruptFlags(e, target, HOSTILE_ACTION, send);
        }
    }

    /**
     * {@code spell} (0: a weapon) hurt a player: Polymorph and food end, fear and roots may. Creatures look once per
     * step at everything that hurt them (CrowdControl).
     */
    public void hurt(SpellEngine e, Unit victim, int damage, int spell) {
        if (damage > 0 && victim instanceof Player p && p.alive()) {
            for (int broken : e.rules.breaks.brokenBy(p, damage, steppedMs, e.missRoll)) {
                if (broken != spell) {
                    AuraRemoval.drop(e, p, broken, sink(p));
                }
            }
        }
    }

    /** What came on since the last world step came with the blow that is being dealt. */
    void stepped(long nowMs) {
        steppedMs = nowMs;
    }

    /** The time of the last world step. */
    long steppedMs() {
        return steppedMs;
    }

    private static BiConsumer<Integer, byte[]> sink(Player p) {
        return p.session == null ? null : p.session::send;
    }

    void load(Connection c, SpellEngine e) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, AuraInterruptFlags, Dispel, AttributesEx, AttributesEx2"
                     + " FROM spell_template")) {
            while (rs.next()) {
                int id = rs.getInt("Id");
                int ends = SpellTemplateLoader.sqlInt(rs, "AuraInterruptFlags");
                if (ends != 0) {
                    putFlags(e, id, ends);
                }
                put(id, rs.getInt("Dispel"), SpellTemplateLoader.sqlInt(rs, "AttributesEx"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx2"));
            }
        } catch (Exception x) {
            log.warn("spell_template AuraInterruptFlags not loaded: {}", x.getMessage());
        }
    }
}
