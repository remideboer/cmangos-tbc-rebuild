package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.companion.Companion;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.spell.effects.TriggerEffects;
import org.tbc.world.world.Broadcaster;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAMEOBJECT_TYPE_SUMMONING_RITUAL: a portal of a warlock or mage, or an altar, that does its work once enough people
 * of the group take part. The companions of whoever takes part help by themselves (custom):
 * docs/features/rituals-with-companions.md.
 *
 * <p>Changes when: a ritual needs other people, or does something else at its end.
 * <p>Works with: {@link SpellRules} (puts the portal down), {@code MovementEffects} and {@link Harvest} (the summons,
 * and its conditions), {@link Companion} (helps by itself), {@link GameObjectUse} (flags of the portal).
 */
public final class Rituals {
    public static final int TYPE_RITUAL = 18;
    public static final int TYPE_MEETING_STONE = 23;
    static final int MEETING_STONE_SUMMON = 23598;
    /** gameobject_template data. */
    private static final int PEOPLE = 0;
    private static final int SPELL = 1;
    private static final int POSE = 2;
    private static final int PERSISTENT = 3;
    private static final int GROUPED = 6;
    /** Create Soulwell, and the wells of a warlock with one and two points in Improved Healthstone. */
    private static final int SOULWELL = 181621;
    private static final int SOULWELL_1 = 183510;
    private static final int SOULWELL_2 = 183511;
    /** How long a companion waits before it helps, and the next one after it. */
    static final int HELPS_AFTER_MS = 1_500;
    static final float HELPS_WITHIN = 30f;
    private static final int FACING_SPLINE_ID = 1;
    private static final int EVIL_TWIN = 23445;
    private static final int UNUSABLE = GameObjectUse.GO_FLAG_IN_USE | GameObjectUse.GO_FLAG_LOCKED
            | GameObjectUse.GO_FLAG_NO_INTERACT;

    private static final class Ritual {
        private final GameObject object;
        private final GameMap map;
        private final int[] data;
        private final Player leader;
        /** Whom the leader had selected at the start; that may change while people come. */
        private final long subject;
        /** What the leader casts, null at an altar. */
        private final SpellInfo spell;
        /** Everyone who took part, also who stopped since then. */
        private final Set<Long> users = new HashSet<>();
        private final Set<Player> people = new LinkedHashSet<>();
        private final Set<Creature> companions = new LinkedHashSet<>();
        private long nextHelpMs;

        private Ritual(GameObject object, GameMap map, int[] data, Player leader, SpellInfo spell, long nowMs) {
            this.object = object;
            this.map = map;
            this.data = data;
            this.leader = leader;
            this.subject = leader.selection;
            this.spell = spell;
            this.nextHelpMs = nowMs + HELPS_AFTER_MS;
        }

        private boolean complete() {
            return users.size() >= data[PEOPLE];
        }
    }

    private final Map<GameObject, Ritual> running = new LinkedHashMap<>();
    /** The object of the channel of everyone who takes part. */
    private final Map<Player, GameObject> channels = new HashMap<>();

    private static int[] dataOf(SpellEngine e, int entry) {
        GameObjectTemplate t = e.objectMgr() == null ? null : e.objectMgr().gameObject(entry);
        return t == null || t.type != TYPE_RITUAL || t.data.length <= GROUPED ? null : t.data;
    }

    /** Spell::EffectTransmitted: the portal stands where the caster stands. False when the spell places something else. */
    boolean begin(SpellEngine e, Unit caster, SpellInfo sp, long nowMs) {
        int[] data = dataOf(e, sp.misc());
        if (data == null || !(caster instanceof Player leader) || e.effectMap == null) {
            return false;
        }
        GameObject portal = SpellTransmitted.place(e, leader, sp.misc(), leader.x, leader.y, leader.z);
        Ritual ritual = new Ritual(portal, e.effectMap, data, leader, sp, nowMs);
        ritual.users.add(leader.guid);
        ritual.people.add(leader);
        running.put(portal, ritual);
        channels.put(leader, portal);
        return true;
    }

    /** Spell::EffectTriggerRitualOfSummoning: the second spell is a cast of its own, with the channel that comes with it. */
    public int second(SpellEngine e, Unit caster, Unit target, SpellInfo by, long nowMs) {
        SpellInfo portal = e.info(by.misc());
        return portal != null && caster instanceof Player && dataOf(e, portal.misc()) != null
                ? e.rules.triggered.cast(e, caster, caster, portal, nowMs)
                : TriggerEffects.triggerRitualOfSummoning(e, caster, target, by.misc());
    }

    /** Spell::CheckCast of Ritual of Summoning: somebody of the group is selected. */
    static int castError(Player p) {
        return selected(p, p.selection) == null ? SpellEngine.SPELL_FAILED_BAD_TARGETS : 0;
    }

    private static Player selected(Player p, long guid) {
        return p.group == null || guid == p.guid ? null
                : p.group.members.stream().filter(m -> m != null && m.guid == guid).findFirst().orElse(null);
    }

    /** CMSG_GAMEOBJ_USE. False when {@code guid} is neither a ritual nor a meeting stone. */
    public boolean clicked(SpellEngine e, Player p, GameMap map, long guid, long nowMs) {
        GameObject object = map.gameObjects.get(guid);
        if (object == null || object.type != TYPE_RITUAL && object.type != TYPE_MEETING_STONE) {
            return false;
        }
        if (!p.alive() || p.inCombat || !object.spawned || (object.flags & UNUSABLE) != 0
                || p.distance2d(object) > Content.INTERACT_RANGE) {
            return true;
        }
        if (object.type == TYPE_MEETING_STONE) {
            if (selected(p, p.selection) != null) {
                e.rules.mounts.dismount(e, p);
                e.rules.channels.interrupt(e, p);
                e.rules.castOnSelf(e, p, map, MEETING_STONE_SUMMON, nowMs);
            }
            return true;
        }
        Ritual ritual = running.get(object);
        if (ritual == null) {
            int[] data = dataOf(e, object.entry);
            // A portal that a spell put here is over once its ritual is.
            if (data == null || object.getGuid(UpdateFields.OBJECT_FIELD_CREATED_BY) != 0L) {
                return true;
            }
            ritual = new Ritual(object, map, data, p, null, nowMs);
            running.put(object, ritual);
        }
        if (channels.get(p) != object && (p == ritual.leader || ritual.data[GROUPED] == 0
                || selected(p, ritual.leader.guid) != null)) {
            join(e, ritual, p, nowMs);
        }
        return true;
    }

    private void join(SpellEngine e, Ritual ritual, Player p, long nowMs) {
        e.rules.mounts.dismount(e, p);
        e.rules.channels.interrupt(e, p);
        ritual.users.add(p.guid);
        ritual.people.add(p);
        channels.put(p, ritual.object);
        SpellInfo pose = pose(e, ritual);
        if (pose != null) {
            e.rules.channels.start(e, ritual.map, p, p, pose, nowMs);
            WowBuffer bar = new WowBuffer(16);
            bar.putPackedGuid(p.guid);
            bar.putU32(pose.id());
            bar.putU32(e.combo.durationMs(e, pose, p));
            GroundAreas.broadcast(ritual.map, p, Opcodes.MSG_CHANNEL_START, bar.array());
        }
        if (ritual.complete()) {
            finish(e, ritual, nowMs);
        }
    }

    /** What a helper channels: the spell of the object, or that of the leader. */
    private static SpellInfo pose(SpellEngine e, Ritual ritual) {
        SpellInfo own = e.info(ritual.data[POSE]);
        return own == null ? ritual.spell : own;
    }

    /** The object that {@code p} channels at; 0 for every other channel. */
    long objectOf(Player p) {
        GameObject object = channels.get(p);
        return object == null ? 0L : object.guid;
    }

    /** The channel of {@code p} is over. Without its leader a portal closes; a helper still counts. */
    void ended(Player p) {
        GameObject object = channels.remove(p);
        Ritual ritual = object == null ? null : running.get(object);
        if (ritual == null) {
            return;
        }
        ritual.people.remove(p);
        if (ritual.spell != null ? p == ritual.leader : ritual.people.isEmpty()) {
            close(ritual);
        }
    }

    private void close(Ritual ritual) {
        running.remove(ritual.object);
        ritual.companions.forEach(body -> pose(ritual.map, body, 0L, 0));
        if (ritual.data[PERSISTENT] == 0) {
            SummonedObjects.vanish(ritual.map, ritual.object);
        }
    }

    /** GameObject::TriggerSummoningRitual. */
    private void finish(SpellEngine e, Ritual ritual, long nowMs) {
        close(ritual);
        for (Player p : List.copyOf(ritual.people)) {
            e.cancelChannel(p, p.session == null ? null : p.session::send);
        }
        Player leader = ritual.leader;
        SpellInfo work = e.info(ritual.data[SPELL]);
        Player whom = work != null && work.effect() == SpellEngine.EFFECT_SUMMON_PLAYER
                ? selected(leader, ritual.subject) : leader;
        if (work != null && whom != null) {
            SpellCastFinish.triggered(e, leader, ritual.map, whom, work, SpellCastTargets.unit(whom.guid), nowMs);
        }
    }

    void update(SpellEngine e, long nowMs) {
        for (Ritual ritual : List.copyOf(running.values())) {
            if (nowMs < ritual.nextHelpMs) {
                continue;
            }
            ritual.nextHelpMs = nowMs + HELPS_AFTER_MS;
            Creature body = nextCompanion(ritual);
            if (body == null) {
                continue;
            }
            ritual.users.add(body.guid);
            ritual.companions.add(body);
            face(ritual, body);
            SpellInfo pose = pose(e, ritual);
            pose(ritual.map, body, ritual.object.guid, pose == null ? 0 : pose.id());
            if (ritual.complete()) {
                finish(e, ritual, nowMs);
            }
        }
    }

    private static Creature nextCompanion(Ritual ritual) {
        for (Player p : ritual.people) {
            for (Companion c : p.companions) {
                Creature body = c == null ? null : c.worldBody();
                if (body != null && !ritual.users.contains(body.guid) && !c.isCasting() && free(ritual, body)) {
                    return body;
                }
            }
        }
        return null;
    }

    /** Alive, nearby, on its feet and not busy with something else. */
    private static boolean free(Ritual ritual, Creature body) {
        return body.alive() && !body.inCombat && body.channelUntilMs == 0
                && (body.getInt(UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF) == 0
                && ritual.map.creatures.get(body.guid) == body && body.distance2d(ritual.object) <= HELPS_WITHIN;
    }

    private static void face(Ritual ritual, Creature body) {
        body.motion.moveIdle();
        // On top of the portal every direction is as good.
        float angle = body.distance2d(ritual.object) < 0.1 ? body.o
                : (float) Math.atan2(ritual.object.y - body.y, ritual.object.x - body.x);
        body.relocate(body.x, body.y, body.z, angle);
        GroundAreas.broadcast(ritual.map, body, Opcodes.SMSG_MONSTER_MOVE,
                MotionMaster.monsterMoveFacingAngle(body, angle, FACING_SPLINE_ID));
    }

    /** A companion that helps stays where it is. */
    public boolean holds(Creature body) {
        return running.values().stream().anyMatch(r -> r.companions.contains(body));
    }

    /** It has to fight. It still counts, as a player who stops does. */
    public void letGo(Creature body) {
        for (Ritual ritual : running.values()) {
            if (ritual.companions.remove(body)) {
                pose(ritual.map, body, 0L, 0);
            }
        }
    }

    private static void pose(GameMap map, Creature body, long at, int spell) {
        body.setGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT, at);
        body.setInt(UpdateFields.UNIT_CHANNEL_SPELL, spell);
        var fields = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT,
                UpdateFields.UNIT_FIELD_CHANNEL_OBJECT + 1, UpdateFields.UNIT_CHANNEL_SPELL));
        GroundAreas.broadcast(map, body, fields.opcode(), fields.payload());
    }

    /** Spell::EffectSummonPlayer: the client asks whether the player wants to go. */
    public static void offer(Unit caster, Unit target, long nowMs) {
        if (caster == null || !(target instanceof Player p) || p.hasAura(EVIL_TWIN)) {
            return;
        }
        p.offerSummon(caster.guid, caster.mapId, caster.x, caster.y, caster.z,
                nowMs + SpellEngine.MAX_PLAYER_SUMMON_DELAY_MS);
        Broadcaster.toPlayer(p, Opcodes.SMSG_SUMMON_REQUEST,
                SpellMiscPackets.encodeSummonRequest(caster, SpellEngine.MAX_PLAYER_SUMMON_DELAY_MS));
    }

    /** The object that a spell of {@code caster} places instead of {@code entry}. RitualOfSoulsDummy. */
    static int objectFor(Unit caster, int entry) {
        return entry != SOULWELL || !(caster instanceof Player p) ? entry
                : switch (DummySpells.healthstoneRank(p)) {
                    case 2 -> SOULWELL_2;
                    case 1 -> SOULWELL_1;
                    default -> SOULWELL;
                };
    }
}
