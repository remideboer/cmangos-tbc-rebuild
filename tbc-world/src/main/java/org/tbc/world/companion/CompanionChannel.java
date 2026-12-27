package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.NpcCastCheck;
import org.tbc.world.world.NpcChannel;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/** A companion that channels at its enemy, such as Arcane Missiles, Mind Flay and Drain Life, stands still for it, and an enemy can end it. */
public final class CompanionChannel {
    /** Spell::update leaves a channel half as much range again as its cast. */
    private static final double RANGE_LEEWAY = 1.5;

    private CompanionChannel() {
    }

    /** Whether {@code spell} is a channel worth its time in a fight. Drain Soul only pays when the enemy dies of it. */
    public static boolean hurts(World world, SpellEngine.SpellInfo spell) {
        if (!world.spells.rules.channeled(spell.id())) {
            return false;
        }
        List<SpellEngine.SpellInfo> effects = new ArrayList<>(List.of(spell));
        List<SpellEngine.SpellInfo> extras = world.spells.extraEffectsOf(spell.id());
        effects.addAll(extras == null ? List.of() : extras);
        SpellEngine.SpellInfo second = world.spells.info(world.spells.triggerSpellId(spell.id()));
        return effects.stream().noneMatch(e -> e.aura() == AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM)
                && (second != null && second.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE
                || effects.stream().anyMatch(e -> e.aura() == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE
                || e.aura() == AuraEngine.SPELL_AURA_PERIODIC_LEECH));
    }

    static void start(World world, Creature body, Creature prey, SpellEngine.SpellInfo spell) {
        if (world.spells.rules.channeled(spell.id()) && prey.alive()) {
            NpcChannel.start(world, world.mapOf(body), body, prey, spell);
        }
    }

    /** Cannibalize. A fight that begins ends it; in a fight it goes on until a blow. */
    static void startOnItself(World world, Creature body, SpellEngine.SpellInfo spell) {
        if (spell != null && world.spells.rules.channeled(spell.id())) {
            NpcChannel.start(world, world.mapOf(body), body, body, spell);
            body.channelInCombat = body.inCombat;
        }
    }

    /** It stands still for a channel on itself, as a player has to. */
    static boolean onItself(Creature body) {
        if (body.channelUntilMs == 0 || body.getGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT) != body.guid) {
            return false;
        }
        body.motion.moveIdle();
        return true;
    }

    /** A kick or a silence ends what it casts or channels. True when its cast bar has to go. */
    static boolean broken(World world, Creature body) {
        int spell = body.castingSpell();
        boolean broken = spell != 0 && (body.castInterrupted || NpcCastCheck.prevented(world, body, spell));
        body.castInterrupted = false;
        if (broken) {
            stop(world, body);
        }
        NpcChannel.tick(world, world.mapOf(body), body);
        return broken && body.casting != null;
    }

    static void stop(World world, Creature body) {
        if (body != null && body.channelUntilMs != 0) {
            NpcChannel.stop(world, world.mapOf(body), body);
        }
    }

    /** True while it keeps to its channel. Another enemy, or one that walked away, ends it. */
    static boolean holds(World world, Creature body, Creature prey) {
        if (body.channelUntilMs == 0) {
            return false;
        }
        if (onItself(body)) {
            return true;
        }
        SpellEngine.SpellInfo spell = world.spells.info(body.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
        if (body.getGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT) != prey.guid
                || spell.maxRange() > 0f && body.distance2d(prey) > spell.maxRange() * RANGE_LEEWAY) {
            stop(world, body);
            return false;
        }
        body.motion.moveIdle();
        return true;
    }

    /**
     * A tick of the aura {@code channel} that the companion wears for its channel: {@code second} is a cast of its own.
     * Blizzard falls on its patch, wherever the target went.
     */
    public static void strike(World world, Player owner, Creature body, int channel, SpellEngine.SpellInfo second) {
        GameMap map = world.mapOf(body);
        Unit target = NpcChannel.target(world, map, body);
        Companion companion = CompanionService.companionAt(owner, CompanionService.slotOfBody(owner, body));
        if (companion == null || !(target instanceof Creature prey) || !prey.alive()) {
            return;
        }
        CompanionBehavior.as(owner, companion,
                () -> CompanionBehavior.finishCast(world, owner, body, prey, second.id(), second,
                        world.spells.rules.ground.aimedAt(body, channel)));
    }
}
