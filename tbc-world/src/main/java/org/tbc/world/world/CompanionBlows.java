package org.tbc.world.world;

import org.tbc.world.combat.Helpless;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.NpcCast;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellMeleeProcs;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Buffs, talents, items and weapon enchants of a companion answer its blows as those of a player do. What they do
 * counts for the threat of the companion, and a kill belongs to its owner.
 *
 * <p>Changes when: a companion has to answer a blow in another way than a player does.
 * <p>Works with: {@link Procs} (which auras answer), {@link CompanionBehavior} (the blows of a companion),
 * {@link MeleeAbility} and {@link MeleeTable} (abilities that ride on a swing), {@link CompanionService} (who its
 * owner is).
 */
public final class CompanionBlows {
    private CompanionBlows() {
    }

    /** The player with {@code body} at the side, or null when it is no companion. */
    static Player ownerOf(World world, Unit body) {
        Player owner = body instanceof Creature c && c.representedCharacter != null && c.totemOf == null
                ? KillRewardService.responsiblePlayer(world, c) : null;
        return owner != null && CompanionService.slotOfBody(owner, (Creature) body) >= 0 ? owner : null;
    }

    /** A swing of the companion is over: seals, the enchants of the weapon, then the rest. {@code spell} 0: a plain one. */
    static void swung(World world, GameMap map, Player owner, Creature body, Creature foe, MeleeTable.Result r, int spell,
            boolean offhand) {
        SpellEngine spells = world.spells;
        BiConsumer<Integer, byte[]> send = (op, payload) -> { };
        if (r.outcome() == MeleeTable.Outcome.DODGE) {
            body.representedCharacter.reactives.targetDodged(foe, world.nowMs());
        } else if (r.outcome() == MeleeTable.Outcome.CRIT) {
            body.representedCharacter.reactives.landedCrit(world.nowMs());
        }
        settle(world, owner, body, foe, () -> {
            if (r.damage() > 0) {
                SpellMeleeProcs.procMelee(spells, body, map, foe, false, send);
            }
            if (r.damage() > 0 && foe.alive()) {
                spells.rules.enchants.hit(spells, body, map, foe, offhand, world.nowMs(), send);
            }
            if (foe.alive()) {
                spells.rules.procs.fire(spells, map, Procs.swing(body, foe, r, offhand, spells.info(spell)), world.nowMs());
            }
        });
    }

    /** Between two swings: Sword Specialization and Windfury Totem. */
    static void extraAttacks(Creature body, Creature foe, Runnable swing) {
        body.useExtraAttacks(() -> {
            if (!foe.alive() || !body.alive() || Helpless.cannotStrike(body)) {
                return false;
            }
            swing.run();
            return true;
        });
    }

    /** A creature struck the companion or another creature, or missed it. */
    static void defended(World world, GameMap map, Creature foe, Creature body, MeleeTable.Result r) {
        Procs.Blow blow = Procs.swing(foe, body, r, false, null);
        if (ownerOf(world, body) != null) {
            body.representedCharacter.reactives.defended(r.outcome(), world.nowMs());
            answers(world, map, body, foe, blow);
        } else if (foe.alive() && body.alive()) {
            world.spells.rules.procs.fire(world.spells, map, blow, world.nowMs());
        }
    }

    /** A weapon ability or a shot of the companion, or one that reached it. */
    public static void answers(World world, GameMap map, Creature body, Creature foe, Procs.Blow blow) {
        Player owner = ownerOf(world, body);
        if (owner != null && foe.alive() && body.alive()) {
            settle(world, owner, body, foe,
                    () -> world.spells.rules.procs.fire(world.spells, map, blow, world.nowMs()));
        }
    }

    /** A spell of the companion that landed on an enemy with {@code damage}, or was stopped. */
    public static void cast(World world, GameMap map, Creature body, Creature foe, SpellEngine.SpellInfo sp, int damage,
            boolean crit, boolean stopped) {
        answers(world, map, body, foe, stopped ? Procs.strike(world.spells, body, foe, sp, MeleeAbility.Hit.RESIST, false)
                : Procs.harm(world.spells, body, foe, sp, damage, 0, crit, false));
    }

    /** Everyone an area spell of the companion reached. */
    static void reached(World world, GameMap map, Creature body, SpellEngine.SpellInfo sp,
            Map<Unit, NpcCast.Landed> reached) {
        if (ownerOf(world, body) == null) {
            return;
        }
        reached.forEach((unit, landed) -> {
            if (unit instanceof Creature foe && foe.alive() && !foe.playerControlled()) {
                world.combat.threat.landed(body, foe, sp);
                if (landed.blow() != null) {
                    answers(world, map, body, foe, Procs.strike(world.spells, body, foe, sp, landed.blow(), false));
                } else if (landed.missed() || landed.damage() > 0) {
                    cast(world, map, body, foe, sp, landed.damage(), landed.crit(), landed.missed());
                }
            }
        });
    }

    /** Cleave: whom the swing at {@code prey} hits as well. Returns everyone it landed on. */
    public static List<Unit> cleave(World world, GameMap map, Player owner, Creature body, Creature prey,
            SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        List<Unit> struck = new ArrayList<>(List.of(prey));
        if (!world.spells.rules.area.covers(sp.id())) {
            return struck;
        }
        world.spells.rules.area.of(world.spells, map, body, prey, sp, SpellCastTargets.unit(prey.guid)).stream()
                .filter(hit -> !hit.silent() && hit.unit() != prey && hit.unit() instanceof Creature)
                .map(hit -> (Creature) hit.unit()).forEach(foe -> settle(world, owner, body, foe, () -> {
                    MeleeAbility.Hit hit = MeleeAbility.strike(world.spells, body, foe, sp, world.nowMs());
                    if (!hit.landed()) {
                        send.accept(Opcodes.SMSG_SPELL_GO, MeleeAbility.encodeGo(body.guid, foe.guid, sp.id(),
                                world.nowMs(), SpellCastTargets.unit(foe.guid), hit));
                    }
                    MeleeAbility.publish(body.guid, foe, sp, hit, send);
                    if (hit.landed()) {
                        struck.add(foe);
                    }
                }));
        return struck;
    }

    /** The companion healed {@code ally}. */
    public static void healed(World world, GameMap map, Creature body, Unit ally, SpellEngine.SpellInfo sp, int healed,
            int gained, boolean crit) {
        if (healed > 0 && body.alive()) {
            world.spells.rules.procs.fire(world.spells, map,
                    Procs.help(world.spells, body, ally, sp, healed, gained, crit, false), world.nowMs());
        }
    }

    /** What an answer did to another enemy than the one that was struck, such as Sweeping Strikes. */
    public static void alsoStruck(World world, Creature body, Creature foe, int before) {
        Player owner = ownerOf(world, body);
        if (owner != null) {
            after(world, owner, body, foe, before, 0, 0, 1);
        }
    }

    /** The script of {@code sp} may harm {@code foe}. The hate counts as that of the spell. */
    public static void script(World world, Player owner, Creature body, Creature foe, SpellEngine.SpellInfo sp,
            Runnable script) {
        settle(world, owner, body, foe, script, sp.id(), sp.school());
    }

    private static void settle(World world, Player owner, Creature body, Creature foe, Runnable harm) {
        settle(world, owner, body, foe, harm, 0, 1);
    }

    private static void settle(World world, Player owner, Creature body, Creature foe, Runnable harm, int spell,
            int school) {
        int before = foe.health();
        int settled = world.combat.threat.settled();
        harm.run();
        after(world, owner, body, foe, before, world.combat.threat.settled() - settled, spell, school);
    }

    /** {@code settled}: the damage that has had its threat. */
    private static void after(World world, Player owner, Creature body, Creature foe, int before, int settled,
            int spell, int school) {
        int lost = before - foe.health();
        if (lost <= 0) {
            return;
        }
        if (foe.alive()) {
            foe.threatManager.add(body, world.combat.threat.of(body, lost - settled, spell, school), owner);
            ThreatPullService.pullOrRetarget(world, body, foe, owner);
            return;
        }
        CompanionBehavior.leaveCombat(world, owner, body, foe.guid);
        world.onCreatureKilled(owner, foe);
    }
}
