package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Diminishing returns: the second stun, fear or sleep of one kind lasts half as long, the third a quarter, and the
 * unit is immune to the fourth until fifteen seconds after the last one ended. Between players no loss of control
 * lasts longer than ten seconds. CMaNGOS GetDiminishingReturnsGroupForSpell, Unit::ApplyDiminishingToDuration,
 * GetDiminishing and IncrDiminishing.
 *
 * <p>Changes when: a spell belongs to another group, or a group lasts in another way.
 * <p>Works with: {@link SpellRules} (asks it for the duration), {@link SpellImmunity} (kinds of loss of control),
 * {@link Relations} (whether caster and target are enemies).
 */
public final class Diminishing {
    private static final Logger log = LoggerFactory.getLogger(Diminishing.class);
    private static final long FORGOTTEN_MS = 15_000;
    private static final int LONGEST_MS = 10_000;
    /** What is left of the first, second and third in percent; after that nothing. */
    private static final int[] LEFT = {100, 50, 25};

    private static final int MAGE = 3;
    private static final int WARRIOR = 4;
    private static final int WARLOCK = 5;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final int HUNTER = 9;
    private static final int PALADIN = 10;
    private static final int UNKNOWN_FAMILY = 1;

    private static final int TURN = 23;
    private static final int LESSER_INVISIBILITY = 7870;
    private static final int INTIMIDATION = 24394;
    private static final int FERAL_CHARGE = 45334;
    private static final int NATURES_GRASP_ROOT = 0x49010000;
    private static final int TURN_EVIL = 0x40010000;
    /** IsCreatureDRSpell: the only spells of creatures that diminish. */
    private static final Set<Integer> OF_CREATURES = Set.of(36924, 31408, 31480);

    /** Which spells share a count. */
    enum Group {
        CONTROL_STUN(true, true, 12), TRIGGERED_STUN(true, true), SLEEP(false, true, 10),
        INCAPACITATE(false, true, 14, 30, 17), CONTROL_ROOT(false, true, 7), TRIGGERED_ROOT(false, true),
        FEAR(false, true, 5), CHARM(false, true, 1), DISARM(false, false, 3), FREEZE(false, true, 13),
        BANISH(false, true, 18), HORROR(false, false, 24), KIDNEY_SHOT(true, true), BLIND_CYCLONE(true, true),
        DRAGONS_BREATH(false, true), HAMSTRING(false, true);

        /** Also on creatures; the other groups only count between players. */
        private final boolean everyone;
        private final boolean capped;
        private final int mechanics;

        Group(boolean everyone, boolean capped, int... mechanics) {
            this.everyone = everyone;
            this.capped = capped;
            int mask = 0;
            for (int m : mechanics) {
                mask |= 1 << m - 1;
            }
            this.mechanics = mask;
        }

        private boolean counts(boolean betweenPlayers) {
            return this != HAMSTRING && (everyone || betweenPlayers);
        }
    }

    private static final class Count {
        private int landed;
        private long lastMs;
        /** The cast that was counted last: its other effects belong to it. */
        private int spell;
        private long atMs;
        private int lastsMs;
    }

    private final Map<Unit, Map<Group, Count>> counts = new WeakHashMap<>();
    private final Map<Integer, Integer> attributes = new HashMap<>();
    private final Set<Integer> triggered = new HashSet<>();
    private long nowMs;

    /** {@code attributes}: the column of Turn Evil and Nature's Grasp, which it tells from their namesakes. */
    public void put(int spell, int attributes) {
        this.attributes.put(spell, attributes);
    }

    /** An aura sets off {@code spell}, such as the stun of Blackout. */
    public void putTriggered(int spell) {
        triggered.add(spell);
    }

    /** World step. */
    void stepped(long now) {
        nowMs = Math.max(nowMs, now);
    }

    /** Null for a spell that never wears off. */
    Group groupOf(SpellEngine e, int spell) {
        SpellRules.Row row = e.rules.of(spell);
        SpellImmunity mechanics = e.rules.immunity;
        long flags = row.familyFlags();
        int attribute = attributes.getOrDefault(spell, 0);
        switch (row.family()) {
            case 0 -> {
                if (spell == INTIMIDATION) {
                    return Group.CONTROL_STUN;
                }
                if (mechanics.mechanicOf(spell) == TURN) {
                    return null;
                }
            }
            case UNKNOWN_FAMILY -> {
                return null;
            }
            case MAGE -> {
                if ((flags & 0x800000) != 0) {
                    return Group.DRAGONS_BREATH;
                }
            }
            case ROGUE -> {
                if ((flags & 0x200000) != 0) {
                    return Group.KIDNEY_SHOT;
                }
                if ((flags & 0x1000000) != 0) {
                    return Group.BLIND_CYCLONE;
                }
            }
            case HUNTER -> {
                if ((flags & 0x8) != 0) {
                    return Group.FREEZE;
                }
            }
            case WARLOCK -> {
                if ((flags & 0x40000000) != 0 && spell != LESSER_INVISIBILITY) {
                    return Group.FEAR;
                }
            }
            case DRUID -> {
                if ((flags & 0x2000000000L) != 0) {
                    return Group.BLIND_CYCLONE;
                }
                if ((flags & 0x200) != 0 && attribute == NATURES_GRASP_ROOT) {
                    return Group.CONTROL_ROOT;
                }
                if (spell == FERAL_CHARGE) {
                    return null;
                }
            }
            case WARRIOR -> {
                if ((flags & 0x2) != 0) {
                    return Group.HAMSTRING;
                }
            }
            case PALADIN -> {
                if ((flags & 0x400000000000L) != 0 && attribute == TURN_EVIL) {
                    return Group.FEAR;
                }
            }
            default -> {
            }
        }
        for (Group g : Group.values()) {
            if (g.mechanics != 0 && mechanics.has(spell, g.mechanics)) {
                boolean second = triggered.contains(spell);
                return second && g == Group.CONTROL_STUN ? Group.TRIGGERED_STUN
                        : second && g == Group.CONTROL_ROOT ? Group.TRIGGERED_ROOT : g;
            }
        }
        return null;
    }

    /** The whole spell does nothing: it only holds its target, and the target no longer lets it. */
    boolean whole(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (!aura(sp)) {
            return false;
        }
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        return (extras == null || extras.stream().allMatch(Diminishing::aura)) && spent(e, caster, target, sp);
    }

    private static boolean aura(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_APPLY_AURA;
    }

    /** The auras of this cast do not take. */
    boolean stops(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long now) {
        stepped(now);
        Count c = countOf(e, target, sp);
        return !(c != null && sameCast(c, sp, now)) && spent(e, caster, target, sp);
    }

    private boolean spent(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        Count c = countOf(e, target, sp);
        return c != null && landed(e, target, c, groupOf(e, sp.id())) >= LEFT.length
                && groupOf(e, sp.id()).counts(betweenPlayers(caster, target)) && applies(e, caster, target, sp);
    }

    private Count countOf(SpellEngine e, Unit target, SpellInfo sp) {
        Map<Group, Count> mine = counts.get(target);
        Group g = mine == null ? null : groupOf(e, sp.id());
        return g == null ? null : mine.get(g);
    }

    private static boolean sameCast(Count c, SpellInfo sp, long now) {
        return c.spell == sp.id() && c.atMs == now;
    }

    private int landed(SpellEngine e, Unit target, Count c, Group g) {
        if (nowMs - c.lastMs > FORGOTTEN_MS && target.auras.stream().noneMatch(a -> groupOf(e, a.spellId()) == g)) {
            c.landed = 0;
        }
        return c.landed;
    }

    /** How long {@code sp} holds {@code target} this time, out of {@code durationMs}. The cast is counted. */
    int lasts(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int durationMs, long now) {
        if (caster == null || now <= 0 || durationMs <= 0) {
            return durationMs;
        }
        stepped(now);
        Group g = groupOf(e, sp.id());
        if (g == null || !applies(e, caster, target, sp)) {
            return durationMs;
        }
        boolean players = betweenPlayers(caster, target);
        int lasts = players && g.capped ? Math.min(durationMs, LONGEST_MS) : durationMs;
        if (!g.counts(players)) {
            return lasts;
        }
        Count c = counts.computeIfAbsent(target, u -> new EnumMap<>(Group.class)).computeIfAbsent(g, x -> new Count());
        if (sameCast(c, sp, now)) {
            return c.lastsMs;
        }
        int before = Math.min(landed(e, target, c, g), LEFT.length - 1);
        c.landed = before + 1;
        c.lastMs = now;
        c.spell = sp.id();
        c.atMs = now;
        c.lastsMs = lasts * LEFT[before] / 100;
        return c.lastsMs;
    }

    /** An aura came off {@code target}: the fifteen seconds begin. */
    void ended(SpellEngine e, Unit target, int spell) {
        Map<Group, Count> mine = counts.get(target);
        Count c = mine == null ? null : mine.get(groupOf(e, spell));
        if (c != null) {
            c.lastMs = nowMs;
        }
    }

    /** Spell::CanSpellDiminish, and not on a friend. A reflected spell counts for the one who cast it. */
    private static boolean applies(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (!ofPlayer(caster) && !OF_CREATURES.contains(sp.id())) {
            return false;
        }
        if (caster == target) {
            return e.rules.auraTargets.harmful(sp.id());
        }
        return caster instanceof Player p ? !e.rules.friendly(p, target)
                : e.rules.factions == null || Relations.canAttack(caster, target, e.rules.factions);
    }

    private static boolean betweenPlayers(Unit caster, Unit target) {
        return ofPlayer(caster) && ofPlayer(target);
    }

    /** UNIT_FLAG_PLAYER_CONTROLLED: a player, a pet, a companion or a totem. */
    private static boolean ofPlayer(Unit u) {
        return u instanceof Player || u instanceof Creature c && (c.playerControlledPet || c.totemOf instanceof Player);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Id, Attributes FROM spell_template WHERE SpellFamilyName IN ("
                    + DRUID + ", " + PALADIN + ")")) {
                while (rs.next()) {
                    put(rs.getInt("Id"), SpellTemplateLoader.sqlInt(rs, "Attributes"));
                }
            }
            for (int i = 1; i <= 3; i++) {
                try (ResultSet rs = st.executeQuery("SELECT DISTINCT EffectTriggerSpell" + i + " FROM spell_template "
                        + "WHERE Effect" + i + " = " + SpellEngine.EFFECT_APPLY_AURA + " AND EffectTriggerSpell" + i
                        + " > 0")) {
                    while (rs.next()) {
                        putTriggered(rs.getInt(1));
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("diminishing returns: spells of auras not loaded: {}", ex.getMessage());
        }
    }
}
