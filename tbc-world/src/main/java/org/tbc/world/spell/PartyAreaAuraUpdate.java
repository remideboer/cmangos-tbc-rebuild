package org.tbc.world.spell;

import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Spreads an aura for the party, such as Devotion Aura: living members of the same raid group within range get a copy,
 * and lose it when they walk away or leave (CMaNGOS AreaAura::Update). The companions of a player belong to it, and
 * the aura of a companion reaches its owner and that party.
 *
 * <p>Changes when: it changes who shares such an aura.
 * <p>Works with: {@link SpellEngine} (calls it at every step), {@link PartyMembers} and {@link Group} (who belongs to
 * it), {@link Totems} and {@link TalentAuras} (auras of a totem and of a pet), {@link AuraSlots} (the icon of the
 * copy).
 */
public final class PartyAreaAuraUpdate {
    /** SpellRadius.dbc id 10 (spell_template 465 EffectRadiusIndex1). */
    static final float DEVOTION_AURA_RADIUS_YARDS = 30f;

    private PartyAreaAuraUpdate() {}

    public static void update(SpellEngine eng, Unit caster, GameMap map) {
        if (caster == null || map == null) {
            return;
        }
        dropOrphans(eng, caster, map);
        if (caster instanceof Player paladin) {
            updatePlayer(eng, paladin, map);
        } else if (caster instanceof Creature body && (body.playerControlledPet || body.totemOf != null)) {
            updateCompanion(eng, body, map);
        }
    }

    /**
     * Player caster: same roster as a pet (CMaNGOS GetPet on each subgroup member, plus the
     * caster's own pet when ungrouped). The caster already holds the aura.
     */
    private static void updatePlayer(SpellEngine eng, Player paladin, GameMap map) {
        Set<Integer> casterPartySpells = partySpells(eng, paladin);
        List<Unit> party = PartyMembers.of(paladin, false, map);
        for (Unit member : party) {
            if (member == paladin) {
                continue;
            }
            for (int spellId : List.copyOf(casterPartySpells)) {
                SpellEngine.SpellInfo sp = eng.info(spellId);
                boolean inRange = member.alive()
                        && member.mapId == paladin.mapId
                        && distSq(paladin, member) <= sq(radiusYards(eng, sp));
                if (inRange) {
                    give(eng, map, paladin, member, sp);
                } else if (hasAuraFrom(member, spellId, paladin.guid)) {
                    dropCopy(eng, map, paladin, member, spellId);
                }
            }
            dropStaleCopies(eng, map, paladin, member, casterPartySpells);
        }
        dropOutsideParty(eng, paladin, paladin, map, party);
    }

    /**
     * Pet caster: owner is GetMaster. CMaNGOS adds the master when ungrouped, and same-subgroup
     * members plus each member's pet when grouped. Every living companion body of those players
     * stands in for GetPet (this server can have more than one). The totem of an NPC has only its shaman.
     */
    private static void updateCompanion(SpellEngine eng, Creature body, GameMap map) {
        Player owner = PartyMembers.ownerOf(body, map);
        List<Unit> party = PartyMembers.of(body, false, map);
        share(eng, body, map, party);
        if (owner != null) {
            dropOutsideParty(eng, body, owner, map, party);
        }
    }

    private static void share(SpellEngine eng, Creature body, GameMap map, List<Unit> party) {
        Set<Integer> casterPartySpells = partySpells(eng, body);
        for (Unit member : party) {
            if (member == body) {
                continue;
            }
            for (int spellId : List.copyOf(casterPartySpells)) {
                SpellEngine.SpellInfo sp = eng.info(spellId);
                boolean inRange = member.alive()
                        && member.mapId == body.mapId
                        && distSq(body, member) <= sq(radiusYards(eng, sp));
                if (inRange) {
                    give(eng, map, body, member, sp);
                } else if (hasAuraFrom(member, spellId, body.guid)) {
                    dropCopy(eng, map, body, member, spellId);
                }
            }
            dropStaleCopies(eng, map, body, member, casterPartySpells);
        }
    }

    /** The same aura of somebody else stays, and so does a stronger one. */
    private static void give(SpellEngine eng, GameMap map, Unit caster, Unit member, SpellEngine.SpellInfo sp) {
        if (member.hasAura(sp.id())) {
            return;
        }
        long nowMs = eng.rules.endings.steppedMs();
        eng.apply(caster, member, sp, nowMs);
        if (member.hasAura(sp.id())) {
            others(eng, caster, member, sp, nowMs);
            asLongAs(caster, member, sp.id());
            publishApply(map, caster, member, sp);
        }
    }

    /** The other party auras of the same spell, such as the crit of Totem of Wrath next to its hit. */
    static void others(SpellEngine eng, Unit caster, Unit member, SpellEngine.SpellInfo sp, long nowMs) {
        List<SpellEngine.SpellInfo> extras = eng.extraEffectsOf(sp.id());
        for (int i = 0; extras != null && i < extras.size(); i++) {
            if (extras.get(i).effect() == SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                eng.apply(caster, member, extras.get(i), nowMs);
            }
        }
    }

    /** The copy ends when the aura of the caster does, not after a time of its own. */
    private static void asLongAs(Unit caster, Unit member, int spell) {
        caster.auras.stream().filter(a -> a.spellId() == spell).findFirst().ifPresent(own ->
                member.auras.replaceAll(a -> a.spellId() != spell ? a : new Unit.Aura(spell, own.durationMs(), a.stacks(),
                        a.mechanic(), own.expireAtMs(), a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid())));
    }

    /** AreaAura::Update on a copy: it ends when its caster is gone or no longer has the aura. */
    private static void dropOrphans(SpellEngine eng, Unit holder, GameMap map) {
        for (Unit.Aura a : List.copyOf(holder.auras)) {
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (a.casterGuid() == 0 || a.casterGuid() == holder.guid || sp == null
                    || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                continue;
            }
            Unit from = map.creatures.get(a.casterGuid());
            for (Player player : map.players()) {
                from = player.guid == a.casterGuid() ? player : from;
            }
            if (from == null || !from.alive() || !from.hasAura(a.spellId())) {
                dropCopy(eng, map, holder, holder, a.spellId());
            }
        }
    }

    private static Set<Integer> partySpells(SpellEngine eng, Unit caster) {
        Set<Integer> spells = new HashSet<>();
        for (Unit.Aura a : caster.auras) {
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                continue;
            }
            if (a.casterGuid() != 0 && a.casterGuid() != caster.guid) {
                continue;
            }
            if (radiusYards(eng, sp) <= 0f) {
                continue;
            }
            spells.add(sp.id());
        }
        return spells;
    }

    /** Copies on players or companion bodies that left the party (other subgroup, not the caster). */
    private static void dropOutsideParty(SpellEngine eng, Unit caster, Player owner, GameMap map,
                                          List<Unit> party) {
        Set<Unit> allowed = new HashSet<>(party);
        for (Player player : map.players()) {
            if (player == null || allowed.contains(player)) {
                continue;
            }
            dropPartyCopiesFrom(eng, map, caster, player);
            Creature pet = player.controlledPet() == null ? null
                    : map.creatures.get(player.controlledPet().guid);
            if (pet != null && pet != caster) {
                dropPartyCopiesFrom(eng, map, caster, pet);
            }
        }
        dropCompanionCopiesOutside(eng, map, caster, owner, allowed);
        Group group = owner.group;
        if (group == null) {
            return;
        }
        for (Player member : group.members) {
            dropCompanionCopiesOutside(eng, map, caster, member, allowed);
        }
    }

    private static void dropCompanionCopiesOutside(SpellEngine eng, GameMap map, Unit caster, Player player,
                                                    Set<Unit> allowed) {
        if (player == null) {
            return;
        }
        for (Companion c : player.companions) {
            if (c == null || c.worldBody() == null) {
                continue;
            }
            Creature body = c.worldBody();
            if (body == caster || allowed.contains(body)) {
                continue;
            }
            dropPartyCopiesFrom(eng, map, caster, body);
        }
    }

    private static void dropPartyCopiesFrom(SpellEngine eng, GameMap map, Unit caster, Unit target) {
        ArrayList<Integer> drop = new ArrayList<>();
        for (Unit.Aura a : target.auras) {
            if (a.casterGuid() != caster.guid) {
                continue;
            }
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                continue;
            }
            drop.add(a.spellId());
        }
        for (int spellId : drop) {
            dropCopy(eng, map, caster, target, spellId);
        }
    }

    private static float radiusYards(SpellEngine eng, SpellEngine.SpellInfo sp) {
        float radius = eng.rules.area.partyAura(sp.id());
        return radius > 0f ? radius : radiusYards(sp);
    }

    /** For an engine without spell_template. */
    static float radiusYards(SpellEngine.SpellInfo sp) {
        if (sp == null) {
            return 0f;
        }
        if (sp.id() == SpellEngine.DEVOTION_AURA) {
            return DEVOTION_AURA_RADIUS_YARDS;
        }
        return 0f;
    }

    private static boolean hasAuraFrom(Unit target, int spellId, long casterGuid) {
        for (Unit.Aura a : target.auras) {
            if (a.spellId() == spellId && a.casterGuid() == casterGuid) {
                return true;
            }
        }
        return false;
    }

    private static void dropStaleCopies(SpellEngine eng, GameMap map, Unit caster, Unit member,
                                         Set<Integer> stillOnCaster) {
        ArrayList<Integer> drop = new ArrayList<>();
        for (Unit.Aura a : member.auras) {
            if (a.casterGuid() != caster.guid) {
                continue;
            }
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                continue;
            }
            if (!stillOnCaster.contains(a.spellId())) {
                drop.add(a.spellId());
            }
        }
        for (int spellId : drop) {
            dropCopy(eng, map, caster, member, spellId);
        }
    }

    static void dropCopy(SpellEngine eng, GameMap map, Unit caster, Unit target, int spellId) {
        int slot = AuraSlots.slotOf(target, spellId);
        AuraRemoval.unapply(eng, target, spellId);
        target.auras.removeIf(a -> a.spellId() == spellId);
        if (slot >= 0) {
            AuraSlots.clearVisible(target, slot);
        }
        publishDrop(eng, map, caster, target, spellId, slot);
    }

    /** Aura slot plus the sheet fields the copy changed, to the owner and nearby players. */
    static void publishApply(GameMap map, Unit caster, Unit target, SpellEngine.SpellInfo sp) {
        BiConsumer<Integer, byte[]> send = viewers(map, caster, target);
        int dur = AuraLanding.areaAuraPermanent(sp) ? 0 : AuraLanding.auraDurationMs(sp);
        AuraSlots.sendApply(target, caster, sp.id(), dur, dur, send);
        AuraStatPackets.send(target, sp, send);
    }

    private static void publishDrop(SpellEngine eng, GameMap map, Unit caster, Unit target,
                                     int spellId, int slot) {
        BiConsumer<Integer, byte[]> send = viewers(map, caster, target);
        if (slot >= 0) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(target,
                    UpdateFields.UNIT_FIELD_AURA + slot,
                    UpdateFields.UNIT_FIELD_AURAFLAGS + slot / 4,
                    UpdateFields.UNIT_FIELD_AURALEVELS + slot / 4,
                    UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4));
            send.accept(upd.opcode(), upd.payload());
        }
        if (caster instanceof Player cp && cp.session != null) {
            AuraSlots.sendClearExtraAuraInfo(target, spellId, cp.session::send);
        }
        AuraRemoval.sendValues(eng, target, spellId, send);
    }

    private static BiConsumer<Integer, byte[]> viewers(GameMap map, Unit caster, Unit target) {
        return Broadcaster.messageToSetSink(map, caster, target, GameMap.VISIBILITY);
    }

    private static float distSq(Unit a, Unit b) {
        float dx = a.x - b.x;
        float dy = a.y - b.y;
        float dz = a.z - b.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static float sq(float v) {
        return v * v;
    }
}
