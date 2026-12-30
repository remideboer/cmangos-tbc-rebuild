package org.tbc.world.companion;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.companion.role.CompanionActionSelector;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.ShadowWordDeath;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellLosRules;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.world.World;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Says which spell of its bar a companion may cast at an enemy by itself right now, and from how far it fights.
 *
 * <p>Changes when: the rule for what a companion casts without an order changes, or the distance it keeps. Which spell
 * its role likes best is in {@code CompanionActionSelector}.
 */
public final class CompanionSpellChoice {
    /** Spells with maxRange above this act like Imp/warlock minions (hold range, no white melee). */
    private static final float RANGED_SPELL_RANGE = 10f;
    private static final float AROUND_ITSELF = 5f;
    /** Combo points at which a companion uses a finishing move by itself. */
    private static final int ENOUGH_POINTS = 5;

    /** Hunter whose ranged slot cannot fire: no bow, gun, or crossbow, or no matching ammo. */
    static boolean hunterWithoutShot(World world, Player snap) {
        return snap != null && snap.clazz == Player.CLASS_HUNTER && !AutoShot.canShoot(world, snap);
    }

    /** True when an enabled combat-damage bar spell has Imp-like ranged maxRange. */
    static boolean isRangedCaster(World world, Player owner) {
        return firstRangedAutoSpell(world, owner) != null;
    }

    static float rangedHoldDistance(World world, Player owner) {
        SpellInfo sp = firstRangedAutoSpell(world, owner);
        return sp == null ? 25f : Math.max(5f, sp.maxRange());
    }

    private static SpellInfo firstRangedAutoSpell(World world, Player owner) {
        if (owner == null || owner.pet == null || world == null) {
            return null;
        }
        Player snap = owner.companion != null ? owner.companion.snapshot() : null;
        return attackSpells(world, owner.pet).filter(sp -> snap == null || SpellPowerCost.hasPower(snap, sp)
                && !world.spells.rules.shieldStops(snap, sp)
                && CompanionForms.fits(world, snap, owner.companion.worldBody(), sp.id())).findFirst().orElse(null);
    }

    /** The first attack from a distance that it uses by itself, also when it lacks the mana now; null for none. */
    static SpellInfo attackSpell(World world, Pet pet) {
        return attackSpells(world, pet).findFirst().orElse(null);
    }

    private static Stream<SpellInfo> attackSpells(World world, Pet pet) {
        // Auto Shot is fired from AutoShot.fire, not an Imp-style hold with no swing.
        return IntStream.range(PetHandlerBar.SPELL_SLOT_START, PetHandlerBar.SPELL_SLOT_END).map(i -> pet.actionBar[i])
                .filter(packed -> (packed >>> 24 & 0xFF) == PetHandler.ACT_ENABLED).map(packed -> packed & 0xFFFFFF)
                .filter(id -> id != 0 && pet.spells.contains(id) && !AutoShot.isAutoShot(id))
                .mapToObj(world.spells.catalog::info)
                .filter(sp -> sp != null && sp.maxRange() >= RANGED_SPELL_RANGE && damageAtRange(world, sp));
    }

    /** Frostbolt slows first and hits second. An instant one, such as Frost Shock, does not keep its caster away. */
    private static boolean damageAtRange(World world, SpellInfo sp) {
        List<SpellInfo> extras = world.spells.catalog.extraEffectsOf(sp.id());
        return CompanionSpellAuras.isCombatDamageEffect(sp.effect()) || CompanionChannel.hurts(world, sp) || sp.castTimeMs() > 0 && extras != null
                && extras.stream().anyMatch(e -> CompanionSpellAuras.isCombatDamageEffect(e.effect()));
    }

    static AutoCastChoice autoCastChoice(World world, Player owner, Creature prey) {
        return autoCastChoice(world, owner, prey, sp -> outsideMinimum(world, owner.companion.worldBody(), prey, sp));
    }

    static AutoCastChoice autoCastChoice(World world, Player owner, Creature prey,
            Predicate<SpellInfo> reach) {
        Predicate<SpellInfo> usable = reach.and(sp -> sp.id() == owner.companion.requestedSpellId()
                || byItself(world, owner, prey, sp));
        if (CompanionTargets.isFriendlyCompanionTarget(owner, owner.companion.worldBody(), prey)) {
            owner.pet.victim = 0;
            owner.companion.clearRequestedSpell();
            return null;
        }
        Companion companion = owner.companion;
        var action = org.tbc.world.companion.role.CompanionActionSelector.decideDamage(
                world, owner, companion.worldBody(), prey, usable);
        boolean requested = action.isPresent() && companion.requestedSpellId() == action.get().spellId()
                && companion.requestedSpellTarget() == prey.guid;
        if (!requested && companion.requestedSpellId() != 0 && !CompanionOrders.friend(owner,
                CompanionTargets.resolveCastUnit(world, owner, companion.worldBody(), companion.requestedSpellTarget()))) {
            // Another enemy, or not ready after all: an old order does not come back later.
            companion.clearRequestedSpell();
        }
        return action.map(a -> new AutoCastChoice(a.spellId(), a.spell(), requested)).orElse(null);
    }

    /** An armed hunter shoots its spells between the automatic shots; true while one is under way. */
    static boolean shootSpell(World world, Player owner, Creature body, Creature prey,
            Predicate<SpellInfo> usable) {
        AutoCastChoice choice = autoCastChoice(world, owner, prey, usable);
        return choice != null && CompanionCasting.tryAutoCast(world, owner, body, prey, choice) && owner.companion.isCasting();
    }

    /**
     * What a companion does not use unless told to: a kick on an enemy that casts nothing, a blast around itself from
     * afar, an area spell that wakes others, a spell whose reagent it lacks (Shadowburn), or one that waits for a
     * moment (Overpower).
     */
    private static boolean byItself(World world, Player owner, Creature prey, SpellInfo sp) {
        if (sp.powerType() != 0 && sp.effect() == SpellEngine.EFFECT_INTERRUPT_CAST && prey.castingSpell() == 0) {
            return false;
        }
        if (sp.maxRange() <= 0f && owner.companion.worldBody().distance2d(prey) > AROUND_ITSELF) {
            return false;
        }
        if (CompanionActionSelector.onlyTaunts(world, sp) && !TankRescue.worthTaunting(world, owner, prey)) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        return CompanionAreas.wise(world, owner, prey, sp)
                && ShadowWordDeath.safe(owner.companion.worldBody(), sp)
                && world.spells.reagents.missing(snap, sp.id()) == 0
                && world.spells.rules.stateError(world.spells, owner.companion.worldBody(), snap, prey, sp) == 0
                && (snap.clazz == Player.CLASS_WARRIOR || snap.combo.comboPoints() >= ENOUGH_POINTS
                        || !world.spells.rules.finishes(world.spells, sp.id()));
    }

    /** SpellRange.dbc: a shot needs room, and so does Charge. */
    static boolean outsideMinimum(World world, Creature body, Creature prey, SpellInfo sp) {
        var row = world.spells.rules.npc.of(sp.id());
        boolean ranged = (row.rangeFlags() & NpcSpellRules.RANGE_RANGED) != 0;
        return body.distance2d(prey) >= row.minRange() + (ranged ? MeleeReach.meleeRange(body, prey) : 0f);
    }

    /**
     * A same-floor wall still allows a cast that ignores line of sight. Another storey does not.
     */
    static boolean sameFloorIgnoreLosCast(LineOfSight los, World world, Player owner,
            Creature body, Creature prey) {
        if (!los.sameFloor(body, prey)) {
            return false;
        }
        AutoCastChoice choice = autoCastChoice(world, owner, prey);
        return choice != null && SpellLosRules.ignoresLos(choice.spellId());
    }

    record AutoCastChoice(int spellId, SpellInfo spell, boolean requested) {}

    /** First enabled spell on the companion pet bar (slots 3–6). */
    public static int firstEnabledSpell(org.tbc.world.entity.Pet pet) {
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int packed = pet.actionBar[i];
            int act = (packed >>> 24) & 0xFF;
            int id = packed & 0xFFFFFF;
            if (id != 0 && act == PetHandler.ACT_ENABLED) {
                return id;
            }
        }
        return 0;
    }

    private CompanionSpellChoice() {
    }
}
