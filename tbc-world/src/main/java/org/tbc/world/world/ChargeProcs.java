package org.tbc.world.world;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.ChargeProc;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.PartyMembers;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.TriggeredSpells;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Auras that act when their holder is hurt, and then jump to another member of the group with one charge less:
 * Prayer of Mending (aura 225) heals, Cold Stare (223) hurts. Unit::HandleRaidProcFromCharge(WithValue)AuraProc.
 * Companions count as members of the group.
 *
 * <p>Changes when: an aura of this kind chooses the next member of the group in another way.
 * <p>Works with: {@link AuraPulseService} (calls it every tick), {@link PartyMembers} (who can be next),
 * {@link ChargeProc} (what such an aura does), {@link TriggeredSpells} (what the spell is worth).
 */
final class ChargeProcs {
    private static final int MENDING_HEAL = 33110;
    private static final int MENDING_JUMP = 41637;
    private static final int STARE_HARM = 43594;
    private static final int STARE_JUMP = 43613;

    private ChargeProcs() {
    }

    static void tick(World world, GameMap m, Unit holder) {
        ChargeProc proc = holder.chargeProc;
        if (proc == null) {
            return;
        }
        Optional<Unit.Aura> held = holder.auras.stream().filter(a -> kind(world, a.spellId()) != 0).findFirst();
        if (held.isEmpty()) {
            holder.chargeProc = null;
            return;
        }
        Unit.Aura aura = held.get();
        if (proc.takeFresh()) {
            leaveOthers(world, m, holder, aura);
        }
        if (proc.takeHurt() > 0 && holder.alive()) {
            act(world, m, holder, aura, proc.amount());
        }
    }

    /** A caster has it on one member of the group at a time. */
    private static void leaveOthers(World world, GameMap m, Unit holder, Unit.Aura aura) {
        for (Unit member : PartyMembers.raid(holder, m)) {
            if (member != holder && member.auras.stream()
                    .anyMatch(a -> a.spellId() == aura.spellId() && a.casterGuid() == aura.casterGuid())) {
                UnitCommands.removeAura(world, m, member, aura.spellId());
            }
        }
    }

    private static void act(World world, GameMap m, Unit holder, Unit.Aura aura, int amount) {
        boolean mends = kind(world, aura.spellId()) == AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE;
        Unit caster = world.maps.unitByGuid(m, aura.casterGuid());
        Optional<Unit> next = aura.stacks() <= 1 || caster == null ? Optional.empty()
                : next(world, m, holder, aura.spellId(), mends);
        holder.chargeProc = null;
        UnitCommands.removeAura(world, m, holder, aura.spellId());
        next.ifPresent(to -> {
            jump(world, m, caster, to, aura, amount);
            CreatureCasts.finish(world, m, holder, to, mends ? MENDING_JUMP : STARE_JUMP);
        });
        if (mends) {
            heal(world, m, holder, amount);
        } else {
            CreatureCasts.finish(world, m, holder, holder, STARE_HARM);
        }
    }

    private static void jump(World world, GameMap m, Unit caster, Unit to, Unit.Aura aura, int amount) {
        SpellEngine spells = world.spells;
        SheetDiff sheet = SheetDiff.of(to);
        SpellInfo again = TriggeredSpells.worth(spells.catalog.info(aura.spellId()), amount);
        spells.apply(caster, to, again, world.nowMs());
        for (int i = 0; i < to.auras.size(); i++) {
            Unit.Aura fresh = to.auras.get(i);
            if (fresh.spellId() == aura.spellId()) {
                to.auras.set(i, new Unit.Aura(fresh.spellId(), fresh.durationMs(), aura.stacks() - 1, fresh.mechanic(),
                        fresh.expireAtMs(), fresh.amplitudeMs(), fresh.nextTickAtMs(), fresh.casterGuid()));
                AuraSlots.setApplications(to, aura.spellId(), aura.stacks() - 1);
                AuraSlots.sendApply(to, caster, aura.spellId(), fresh.durationMs(), fresh.durationMs(),
                        Broadcaster.nearbyAndSelfSink(m, to, GameMap.VISIBILITY));
            }
        }
        sheet.send(m);
    }

    /** The holder heals itself, so the threat is its own. The priest's bonuses are already in {@code amount}. */
    private static void heal(World world, GameMap m, Unit holder, int amount) {
        SpellInfo heal = world.spells.catalog.info(MENDING_HEAL);
        if (heal == null) {
            return;
        }
        SheetDiff sheet = SheetDiff.of(holder);
        var before = holder.heals.mark();
        world.spells.apply(holder, holder, TriggeredSpells.worth(heal, amount), world.nowMs());
        int healed = holder.heals.since(before);
        if (healed > 0) {
            Broadcaster.nearbyAndSelfSink(m, holder, GameMap.VISIBILITY).accept(Opcodes.SMSG_SPELLHEALLOG,
                    SpellCastPackets.encodeHealLog(holder.guid, holder.guid, MENDING_HEAL, healed,
                            holder.heals.critSince(before)));
        }
        sheet.send(m);
    }

    /** Player::GetNextRaidMemberWithLowestLifePercentage, and for Cold Stare Unit::GetNextRandomRaidMember. */
    private static Optional<Unit> next(World world, GameMap m, Unit holder, int spell, boolean mends) {
        float radius = world.spells.rules.area.radius(spell);
        float reach = radius > 0f ? radius : world.spells.catalog.info(spell).maxRange();
        List<Unit> able = PartyMembers.raid(holder, m).stream()
                .filter(u -> u != holder && u.alive() && u.mapId == holder.mapId && holder.distance3d(u) <= reach)
                .filter(u -> u.auras.stream().noneMatch(a -> kind(world, a.spellId()) == kind(world, spell)))
                .toList();
        if (mends || able.isEmpty()) {
            return able.stream().min(Comparator.comparingInt(ChargeProcs::healthPercent));
        }
        return Optional.of(able.get(ThreadLocalRandom.current().nextInt(able.size())));
    }

    private static int healthPercent(Unit u) {
        return (int) (u.health() * 100L / Math.max(1, u.maxHealth()));
    }

    /** The aura of {@code spell} when it is one of these, else 0. */
    private static int kind(World world, int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        return sp != null && AuraEngine.initialStacks(sp.aura()) > 1 ? sp.aura() : 0;
    }
}
