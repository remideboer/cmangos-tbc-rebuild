package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.CastClock;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets.Point;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Channels of players (SPELL_STATE_CHANNELING), such as Arcane Missiles, Mind Flay and Blizzard: how long they last,
 * what ends them early, and at what their second spells strike. {@code NpcChannel} does this for creatures.
 *
 * <p>Changes when: a channel has to end, or to choose its target, in another way.
 * <p>Works with: {@link SpellRules} (holds it and calls it every step), {@link GroundAreas} (Blizzard and the like),
 * {@link Pushback} (a blow shortens it), {@link SpellCastFinish} (casts its second spells), {@link SpellMods} (range).
 */
public final class Channels {
    private static final Logger log = LoggerFactory.getLogger(Channels.class);
    /** AURA_INTERRUPT_FLAG_MOVING, which ChannelInterruptFlags share. */
    public static final int BY_MOVEMENT = 0x8;
    public static final int BY_DAMAGE = 0x2;
    public static final int SHORTENED_BY_DAMAGE = 0x4000;
    /** Spell::update leaves a channel half as much range again as its cast. */
    private static final double RANGE_LEEWAY = 1.5;
    private static final int SECOND_MS = 1_000;
    /** SpellTargetDefines.h: an enemy, any unit, the unit of the channel. A second spell with one of them strikes that. */
    private static final Set<Integer> UNIT_OF_CHANNEL = Set.of(6, 21, 25, 77);

    private static final class Running {
        private final GameMap map;
        private final SpellInfo spell;
        private final Unit target;
        private long untilMs;
        private int blows;
        /** When the caster pays for the next second. */
        private long paidMs;
        private final Point from;
        private long nowMs;

        private Running(GameMap map, SpellInfo spell, Unit target, Point from, long nowMs, int lastsMs) {
            this.map = map;
            this.spell = spell;
            this.target = target;
            this.from = from;
            this.nowMs = nowMs;
            this.untilMs = nowMs + lastsMs;
            this.paidMs = nowMs + SECOND_MS;
        }
    }

    private final Map<Integer, Integer> interrupts = new HashMap<>();
    private final Set<Integer> atTarget = new HashSet<>();
    private final Map<Player, Running> running = new HashMap<>();

    /** {@code flags}: ChannelInterruptFlags; {@code target}: EffectImplicitTargetA1. */
    public void put(int spell, int flags, int target) {
        interrupts.put(spell, flags);
        if (UNIT_OF_CHANNEL.contains(target)) {
            atTarget.add(spell);
        }
    }

    /** Spell::SendChannelStart: the bar of the caster, and the beam or the pose that everyone sees. */
    void start(SpellEngine e, GameMap map, Player caster, Unit target, SpellInfo spell, long nowMs) {
        caster.channeling = true;
        caster.channelSpell = spell.id();
        HunterTame.noteChannel(caster, target);
        running.put(caster, new Running(map, spell, target, Point.of(caster), nowMs,
                e.combo.durationMs(e, spell, caster)));
        long patch = e.rules.ground.guidOf(caster, spell.id());
        long at = patch != 0L ? patch : e.rules.fishing.bobberOf(caster);
        at = at != 0L ? at : e.rules.rituals.objectOf(caster);
        pose(map, caster, at != 0L ? at : target.guid, spell.id());
    }

    /** What is left of a channel that ends: its auras, its patch of ground and the pose of the caster. */
    void stopped(SpellEngine e, Player caster) {
        Running channel = running.remove(caster);
        if (channel == null) {
            return;
        }
        int spell = channel.spell.id();
        for (Unit unit : new LinkedHashSet<>(List.of(caster, channel.target))) {
            // The beast that was just tamed is gone.
            boolean here = !(unit instanceof Creature c) || channel.map.creatures.get(c.guid) == c;
            if (here && unit.auras.stream().anyMatch(a -> a.spellId() == spell && a.casterGuid() == caster.guid)) {
                AuraRemoval.drop(e, unit, spell, (op, payload) -> GroundAreas.broadcast(channel.map, unit, op, payload));
            }
        }
        // The aura does not know who has the control, so the end of the channel gives it back.
        if (caster.steers(channel.target.guid)) {
            caster.uncharm(channel.target);
        }
        e.rules.ground.remove(e, caster, spell);
        e.rules.fishing.ended(caster);
        e.rules.rituals.ended(caster);
        pose(channel.map, caster, 0L, 0);
        byte[] over = bar(caster, 0);
        channel.map.nearbyPlayers(caster, GameMap.VISIBILITY).stream().filter(p -> p != caster && p.session != null)
                .forEach(p -> p.session.send(Opcodes.MSG_CHANNEL_UPDATE, over));
    }

    /** Spell::cancel: the caster moved, cast something else or lost the target. */
    public void interrupt(SpellEngine e, Player caster) {
        Running channel = running.get(caster);
        if (channel == null) {
            return;
        }
        e.cancelChannel(caster, caster.session == null ? null : caster.session::send);
        WowBuffer failure = new WowBuffer(16);
        failure.putPackedGuid(caster.guid);
        failure.putU32(channel.spell.id());
        WowBuffer other = new WowBuffer(16);
        other.putBytes(failure.array());
        failure.putU8(SpellEngine.SPELL_FAILED_INTERRUPTED);
        GroundAreas.broadcast(channel.map, caster, Opcodes.SMSG_SPELL_FAILURE, failure.array());
        GroundAreas.broadcast(channel.map, caster, Opcodes.SMSG_SPELL_FAILED_OTHER, other.array());
    }

    /** Spell::DelayedChannel: a blow takes time off the channel. */
    void struck(SpellEngine e, Player caster) {
        Running channel = running.get(caster);
        int flags = channel == null ? 0 : interrupts.getOrDefault(channel.spell.id(), 0);
        if ((flags & SHORTENED_BY_DAMAGE) == 0) {
            if ((flags & BY_DAMAGE) != 0) {
                interrupt(e, caster);
            }
            return;
        }
        if (Pushback.resisted(e, caster, channel.spell.id())) {
            return;
        }
        channel.untilMs -= CastClock.delayMs(channel.blows++);
        // At zero the next update ends it, which tells the client so.
        long left = channel.untilMs - channel.nowMs;
        if (left > 0) {
            GroundAreas.broadcast(channel.map, caster, Opcodes.MSG_CHANNEL_UPDATE, bar(caster, (int) left));
        }
    }

    /** Damage that was meant for somebody else shortens no channel, but some end by it. */
    public void shared(SpellEngine e, Player caster) {
        Running channel = running.get(caster);
        if (channel != null && (interrupts.getOrDefault(channel.spell.id(), 0) & BY_DAMAGE) != 0) {
            interrupt(e, caster);
        }
    }

    /** The channel of a companion ends or gets shorter in its own update. */
    void struck(SpellEngine e, Creature companion) {
        int flags = companion.channelUntilMs == 0 ? 0 : interrupts.getOrDefault(companion.castingSpell(), 0);
        if ((flags & SHORTENED_BY_DAMAGE) == 0) {
            companion.castInterrupted |= (flags & BY_DAMAGE) != 0;
        } else if (!Pushback.resisted(e, companion, companion.castingSpell())) {
            companion.channelUntilMs -= CastClock.delayMs(companion.channelBlows++);
        }
    }

    /** MSG_CHANNEL_UPDATE packed caster, time left u32; 0 = over. */
    private static byte[] bar(Player caster, int leftMs) {
        WowBuffer b = new WowBuffer(16);
        b.putPackedGuid(caster.guid);
        b.putU32(leftMs);
        return b.array();
    }

    /** Runs after the auras ticked, so that a channel of five seconds strikes a fifth time. */
    void update(SpellEngine e, long nowMs) {
        for (Player caster : List.copyOf(running.keySet())) {
            Running channel = running.get(caster);
            if (channel == null) {
                continue;
            }
            channel.nowMs = nowMs;
            Unit target = channel.target;
            if (!caster.channeling || channel.map.players.get(caster.guid) != caster) {
                stopped(e, caster);
            } else if (nowMs >= channel.untilMs || !target.alive() || controlLost(caster, channel)) {
                e.cancelChannel(caster, caster.session == null ? null : caster.session::send);
            } else if (moved(caster, channel) || lost(caster, channel)) {
                interrupt(e, caster);
            } else if (nowMs >= channel.paidMs) {
                pay(e, caster, channel);
            }
        }
    }

    /** SpellAuraHolder::Update: Health Funnel takes health of the warlock every second, and ends when there is none. */
    private static void pay(SpellEngine e, Player caster, Running channel) {
        channel.paidMs += SECOND_MS;
        int cost = e.rules.drains.healthPerSecond(channel.spell.id());
        if (cost >= caster.health()) {
            e.cancelChannel(caster, caster.session == null ? null : caster.session::send);
        } else if (cost > 0) {
            caster.setHealth(caster.health() - cost);
            Drains.show(caster, UpdateFields.UNIT_FIELD_HEALTH,
                    (op, payload) -> GroundAreas.broadcast(channel.map, caster, op, payload));
        }
    }

    private boolean moved(Player caster, Running channel) {
        return (interrupts.getOrDefault(channel.spell.id(), 0) & BY_MOVEMENT) != 0
                && !channel.from.equals(Point.of(caster));
    }

    /** The control was dispelled, or the creature went out of sight. */
    private static boolean controlLost(Player caster, Running channel) {
        return caster.steers(channel.target.guid) && (!channel.target.hasAura(channel.spell.id())
                || caster.distance2d(channel.target) > GameMap.VISIBILITY);
    }

    private static boolean lost(Player caster, Running channel) {
        return channel.target != caster && channel.spell.maxRange() > 0f
                && caster.distance2d(channel.target) > SpellMods.range(caster, channel.spell) * RANGE_LEEWAY;
    }

    /**
     * A tick of the aura that a channel keeps on its caster: {@code second} is a cast of its own, at the target or the
     * patch of the channel. False when the aura is not part of a channel.
     */
    boolean strike(SpellEngine e, Unit unit, SpellInfo aura, SpellInfo second) {
        Running channel = unit instanceof Player p ? running.get(p) : null;
        if (channel == null || channel.spell.id() != aura.id() || second.effect() == SpellEngine.EFFECT_TAME_CREATURE) {
            return false;
        }
        Player caster = (Player) unit;
        Unit target = atTarget.contains(second.id()) ? channel.target : caster;
        SpellCastTargets targets = target == caster ? new SpellCastTargets() : new SpellCastTargets().passedOn(target.guid);
        Point patch = e.rules.ground.placeOf(caster, aura.id());
        if (patch != null) {
            targets.dest(patch.x(), patch.y(), patch.z());
        }
        int before = target.health();
        SpellCastFinish.triggered(e, caster, channel.map, target, second, targets, channel.nowMs);
        if (target instanceof Creature creature) {
            e.rules.scripts.struck(caster, creature, before, second.id());
        }
        return true;
    }

    private static void pose(GameMap map, Player caster, long at, int spell) {
        caster.setGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT, at);
        caster.setInt(UpdateFields.UNIT_CHANNEL_SPELL, spell);
        var fields = UpdateBuilder.maybeCompress(UpdateBuilder.values(caster, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT,
                UpdateFields.UNIT_FIELD_CHANNEL_OBJECT + 1, UpdateFields.UNIT_CHANNEL_SPELL));
        GroundAreas.broadcast(map, caster, fields.opcode(), fields.payload());
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT Id, ChannelInterruptFlags, EffectImplicitTargetA1 FROM spell_template")) {
            while (rs.next()) {
                put(rs.getInt("Id"), SpellTemplateLoader.sqlInt(rs, "ChannelInterruptFlags"),
                        rs.getInt("EffectImplicitTargetA1"));
            }
        } catch (Exception e) {
            log.warn("channels not loaded, moving does not end them: {}", e.getMessage());
        }
    }
}
