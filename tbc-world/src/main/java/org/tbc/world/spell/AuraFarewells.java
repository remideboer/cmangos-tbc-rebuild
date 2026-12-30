package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.world.Broadcaster;

import java.util.List;

/**
 * Auras that do something when they end: Lifebloom blooms when its time is up or when a dispel takes it, the fading of a
 * mage ends in Invisibility, and Unstable Affliction strikes who dispels it. CMaNGOS Aura::HandleAuraDummy and UnstableAffliction::OnDispel.
 */
public final class AuraFarewells {
    private static final int DRUID = 7;
    private static final int WARLOCK = 5;
    private static final long LIFEBLOOM = 0x1000000000L;
    private static final long UNSTABLE_AFFLICTION = 0x10000000000L;
    private static final long AGONY = 0x400L;
    /** The first four ticks of Curse of Agony do half, and those after eight half as much again. */
    private static final int WEAK_TICKS = 4;
    private static final int BLOOM = 33778;
    private static final int FADING = 66;
    private static final int INVISIBILITY = 32612;
    private static final int BACKLASH = 31117;
    /** The blow is worth nine ticks. */
    private static final int BACKLASH_TICKS = 9;

    private AuraFarewells() {
    }

    /** The time of {@code aura} is up. */
    public static void expired(SpellEngine e, GameMap map, Unit target, Unit.Aura aura, long nowMs) {
        if (aura.spellId() == FADING && target instanceof Player mage && mage.alive()) {
            e.rules.castOnSelf(e, mage, map, INVISIBILITY, nowMs);
        }
        lapsed(e, map, target, aura);
    }

    private static void lapsed(SpellEngine e, GameMap map, Unit target, Unit.Aura aura) {
        SpellRules.Row row = e.rules.of(aura.spellId());
        if (row.family() == DRUID && (row.familyFlags() & LIFEBLOOM) != 0 && target.alive()) {
            bloom(e, map, target, aura);
        }
    }

    /** One application of {@code aura} was dispelled. */
    static void dispelled(SpellEngine e, GameMap map, Unit dispeller, Unit target, Unit.Aura aura, boolean last,
            long nowMs) {
        SpellRules.Row row = e.rules.of(aura.spellId());
        if (last) {
            lapsed(e, map, target, aura);
        }
        SpellInfo blow = e.info(BACKLASH);
        if (row.family() != WARLOCK || (row.familyFlags() & UNSTABLE_AFFLICTION) == 0 || blow == null) {
            return;
        }
        SpellInfo strike = TriggeredSpells.exactly(blow,
                TriggeredSpells.worth(e.info(aura.spellId())) * BACKLASH_TICKS);
        if (dispeller instanceof Player p && map != null) {
            SpellCastFinish.triggered(e, p, map, p, strike, SpellCastTargets.unit(p.guid), nowMs);
        } else {
            TriggeredSpells.land(e, dispeller, dispeller, strike, nowMs);
        }
    }

    private static void bloom(SpellEngine e, GameMap map, Unit target, Unit.Aura aura) {
        List<SpellInfo> extras = e.extraEffectsOf(aura.spellId());
        SpellInfo bloom = extras == null ? null : extras.stream()
                .filter(x -> x.aura() == SpellEngine.SPELL_AURA_DUMMY).findFirst().orElse(null);
        if (bloom == null) {
            return;
        }
        Unit caster = casterOf(map, aura, target);
        int heal = SpellBonusScaling.healingAmount(e, caster, target,
                caster == null ? bloom : SpellMods.valued(e, caster, bloom, AuraModifiers.index(e, bloom)));
        int before = target.health();
        target.setHealth(before + heal);
        if (map == null) {
            return;
        }
        var send = Broadcaster.nearbyAndSelfSink(map, target, GameMap.VISIBILITY);
        send.accept(Opcodes.SMSG_SPELLHEALLOG, SpellCastPackets.encodeHealLog(target.guid, aura.casterGuid(), BLOOM, heal, false));
        Drains.show(target, UpdateFields.UNIT_FIELD_HEALTH, send);
        if (caster != null) {
            e.rules.healThreat.tick(caster, target, target.health() - before, bloom);
        }
    }

    /** Null when the caster is not on the map. */
    static Unit casterOf(GameMap map, Unit.Aura aura, Unit target) {
        if (aura.casterGuid() == 0 || aura.casterGuid() == target.guid) {
            return target;
        }
        Unit player = map == null ? null : map.players.get(aura.casterGuid());
        return player != null || map == null ? player : map.creatures.get(aura.casterGuid());
    }

    /** CurseOfAgony::OnPeriodicCalculateAmount: weak ticks first, strong ones last. */
    static int agony(SpellEngine e, Unit target, SpellInfo sp, int amount) {
        SpellRules.Row row = e.rules.of(sp.id());
        if (row.family() != WARLOCK || (row.familyFlags() & AGONY) == 0) {
            return amount;
        }
        for (Unit.Aura a : target.auras) {
            if (a.spellId() == sp.id() && a.amplitudeMs() > 0) {
                long tick = (a.nextTickAtMs() - (a.expireAtMs() - a.durationMs())) / a.amplitudeMs();
                return tick <= WEAK_TICKS ? amount / 2 : tick > WEAK_TICKS * 2 ? amount + (amount + 1) / 2 : amount;
            }
        }
        return amount;
    }
}
