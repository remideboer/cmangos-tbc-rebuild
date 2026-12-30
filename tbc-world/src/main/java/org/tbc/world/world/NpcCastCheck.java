package org.tbc.world.world;

import org.tbc.world.ai.EventAi.CastResult;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellImmunity;
import org.tbc.world.spell.SpellLosRules;

/**
 * Spell::CheckCast for a creature that casts a spell of its own accord: silence, range and mana.
 *
 * <p>Changes when: a creature may cast in another situation, or a cast costs it something else.
 * <p>Works with: {@link NpcSpellRules} (what differs from a player), {@link SpellLosRules} and {@link LineOfSight}
 * (walls in between), {@link SpellImmunity} (targets that feel nothing), {@link CreatureCasts} (asks before every
 * cast).
 */
public final class NpcCastCheck {
    private static final int POWER_MANA = 0;
    /** MAX_SPELL_RANGE_TOLERANCE. */
    private static final float MAX_RANGE_TOLERANCE = 3f;
    /** Unit::SetLastManaUse: no mana comes back this long after a spell. */
    private static final int MANA_PAUSE_MS = 5_000;
    /** REGEN_TIME_FULL_UNIT. */
    private static final int REGEN_MS = 2_000;

    private NpcCastCheck() {
    }

    static CastResult check(World world, Creature c, Unit target, int spell) {
        if (c.motion.steppingBack() || c.stunnedOrConfused() || c.busyCasting()) {
            return CastResult.OTHER;
        }
        if (prevented(world, c, spell)) {
            return CastResult.PREVENTED;
        }
        return affords(world, c, target, spell, 0f);
    }

    /** Spell::CheckCast(false) at the end of the cast bar: the target may have moved a little out of range. */
    static CastResult finish(World world, Creature c, Unit target, int spell) {
        SpellEngine.SpellInfo sp = world.spells.info(spell);
        float slack = sp == null ? 0f : Math.min(MAX_RANGE_TOLERANCE, sp.maxRange() * 0.1f);
        LineOfSight los = world.surfaces().lineOfSight();
        if (target != c && !SpellLosRules.ignoresLos(spell) && !los.canEngage(c, target)) {
            return CastResult.OTHER;
        }
        return affords(world, c, target, spell, slack);
    }

    /** {@code target} is in range of {@code spell}. */
    static boolean reaches(World world, Creature c, Unit target, int spell) {
        return range(c, target, world.spells.info(spell), world.spells.rules.npc.of(spell), 0f) == CastResult.OK;
    }

    private static CastResult affords(World world, Creature c, Unit target, int spell, float slack) {
        SpellEngine.SpellInfo sp = world.spells.info(spell);
        if (sp == null) {
            return CastResult.OK;
        }
        if (target instanceof Player && !target.alive() && world.spells.rules.auraTargets.harmful(spell)) {
            return CastResult.OTHER;
        }
        if (target != c) {
            CastResult range = range(c, target, sp, world.spells.rules.npc.of(spell), slack);
            if (range != CastResult.OK) {
                return range;
            }
        }
        int cost = cost(world, c, sp);
        return cost > 0 && cost > c.power() ? CastResult.NO_POWER : CastResult.OK;
    }

    public static boolean prevented(World world, Creature c, int spell) {
        SpellEngine.SpellInfo sp = world.spells.info(spell);
        if (sp != null && world.spells.rules.interrupts.locked(c, sp, world.nowMs())) {
            return true;
        }
        int flags = c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        int by = world.spells.rules.npc.of(spell).prevention();
        return by == NpcSpellRules.PREVENTED_BY_SILENCE && (flags & Unit.UNIT_FLAG_SILENCED) != 0
                && !world.spells.rules.immunity.mechanic(c.entry, SpellImmunity.MECHANIC_SILENCE)
                || by == NpcSpellRules.PREVENTED_BY_PACIFY && (flags & Unit.UNIT_FLAG_PACIFIED) != 0;
    }

    /** Spell::GetMinMaxRange. */
    private static CastResult range(Creature c, Unit target, SpellEngine.SpellInfo sp, NpcSpellRules.Row row,
                                    float slack) {
        if (sp.maxRange() <= 0f) {
            return CastResult.OK;
        }
        if ((row.rangeFlags() & NpcSpellRules.RANGE_MELEE) != 0) {
            return Combat.canReachWithMeleeAttack(c, target) ? CastResult.OK : CastResult.TOO_FAR;
        }
        double dist = c.distance2d(target);
        float reach = c.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                + target.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
        if (dist > sp.maxRange() + slack + reach) {
            return CastResult.TOO_FAR;
        }
        boolean ranged = (row.rangeFlags() & NpcSpellRules.RANGE_RANGED) != 0;
        float min = ranged ? row.minRange() + Combat.meleeRange(c, target) : row.minRange() > 0f ? row.minRange() + reach : 0f;
        return dist < min ? CastResult.TOO_CLOSE : CastResult.OK;
    }

    /**
     * What casting costs in mana. Free for a creature without a mana bar: 38 casters of the database have no
     * MinLevelMana, and rage or energy of creatures is not tracked.
     */
    static int cost(World world, Creature c, SpellEngine.SpellInfo sp) {
        return sp == null || sp.powerType() != POWER_MANA || c.maxPower() <= 0 ? 0
                : world.spells.rules.npc.manaCost(sp, c.level, c.maxPower());
    }

    /** Only in a fight: outside it the mana is back before anybody sees it. */
    static void pay(World world, GameMap m, Creature c, int spell) {
        int cost = cost(world, c, world.spells.info(spell));
        if (cost <= 0 || !c.inCombat) {
            return;
        }
        c.setPower(c.power() - cost);
        c.manaPauseMs = MANA_PAUSE_MS;
        show(m, c);
    }

    /** Creature::RegeneratePower in a fight: one percent of all mana per second. */
    static void regenerate(GameMap m, Creature c, int diff) {
        c.manaPauseMs = Math.max(0, c.manaPauseMs - diff);
        c.manaRegenMs += diff;
        if (c.manaRegenMs < REGEN_MS) {
            return;
        }
        c.manaRegenMs -= REGEN_MS;
        if (c.manaPauseMs > 0 || c.power() >= c.maxPower()) {
            return;
        }
        int gain = (int) (c.maxPower() / 20 / 5f * (REGEN_MS / 1_000));
        if (gain > 0) {
            c.setPower(c.power() + gain);
            show(m, c);
        }
    }

    private static void show(GameMap m, Creature c) {
        var update = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_POWER1));
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, update.opcode(), update.payload());
    }
}
