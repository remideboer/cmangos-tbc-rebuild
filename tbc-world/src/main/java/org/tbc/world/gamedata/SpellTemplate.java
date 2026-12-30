package org.tbc.world.gamedata;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * A spell as the game data describes it, before talents, gear and the caster change anything.
 *
 * <p>Changes when: a rule needs something about a spell that is not here yet, never because a table looks different.
 * <p>Works with: {@link SpellEffect} (what the spell does), {@link SpellTemplateReader} (fills it),
 * {@link SpellTemplates} (all of them).
 *
 * @param rank as text, such as "Rank 3" or "Passive"
 * @param schools a bit for each school of magic
 * @param auraEndsOn AURA_INTERRUPT_FLAG_*: what takes its aura off
 * @param channelEndsOn the same for a channel
 * @param stacks how many times its aura can lie on one target
 * @param maxTargets 0 is no limit
 * @param effects always {@link #EFFECTS}; an empty place has kind 0
 */
public record SpellTemplate(int id, String name, String rank, Family family, int icon, int schools, int dispel,
                            int mechanic, int damageClass, Attributes attributes, Casting casting, Cost cost,
                            Levels levels, Demands demands, Gear gear, Proc proc, int auraEndsOn, int channelEndsOn,
                            int stacks, int maxTargets, List<SpellEffect> effects) {
    public static final int EFFECTS = 3;

    /** Spells that talents name together: {@code id} is the class, {@code flags} the groups in it. */
    public record Family(int id, long flags) {
    }

    /** The attribute words of the client; {@code server} is an addition of the server. */
    public record Attributes(int basic, int ex, int ex2, int ex3, int ex4, int ex5, int server) {
    }

    /** {@code time}, {@code range} and {@code duration} are rows of the client files with those names. */
    public record Casting(int time, int range, int duration, int cooldownMs, int globalCooldownMs, int category,
                          int categoryCooldownMs, int interruptedBy, int prevention) {
    }

    /** {@code percent} is of the base power of the caster, {@code perSecond} counts for a channel or an aura. */
    public record Cost(int power, int amount, int percent, int perSecond, List<Reagent> reagents) {
    }

    /** An item that the cast uses up. */
    public record Reagent(int item, int count) {
    }

    /** {@code max} 0 is no limit. */
    public record Levels(int base, int spell, int max) {
    }

    /** What must be true of the caster, the target and the place; 0 asks for nothing. */
    public record Demands(int stances, int notStances, int facing, int casterState, int notCasterState,
                          int targetState, int notTargetState, int creatureTypes, int area) {
    }

    /** The item in the hands or on the body that the spell needs. */
    public record Gear(int itemClass, int subClasses, int inventoryTypes) {
    }

    /** What sets the spell off, how often, and how many times. */
    public record Proc(int flags, int chance, int charges) {
    }

    /** {@code index} counts from 0. */
    public SpellEffect effect(int index) {
        return effects.get(index);
    }

    /** One number of all effects, in their order. */
    public int[] each(ToIntFunction<SpellEffect> part) {
        return effects.stream().mapToInt(part).toArray();
    }

    public boolean hasEffect(int kind) {
        return effects.stream().anyMatch(e -> e.kind() == kind);
    }

    public boolean hasAura(int aura) {
        return effects.stream().anyMatch(e -> e.aura() == aura);
    }
}
