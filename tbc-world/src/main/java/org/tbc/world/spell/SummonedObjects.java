package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;

import java.util.ArrayList;
import java.util.List;

/** Objects that a spell puts in the world: a portal, a campfire. They go away when the time of the spell is over. */
public final class SummonedObjects {
    /** Above every spawn of the database, and below the entry part of the guid. */
    private static final int FIRST_GUID = 0xE00000;

    private record Standing(GameObject object, GameMap map, long untilMs) {
    }

    private final List<Standing> standing = new ArrayList<>();
    private int nextGuid = FIRST_GUID;

    long nextGuid() {
        return Guid.HIGH_GAMEOBJECT | nextGuid++;
    }

    void keep(GameObject object, GameMap map, long untilMs) {
        standing.add(new Standing(object, map, untilMs));
    }

    /** Another one takes its place, or it is used up. */
    public void discard(GameObject object) {
        for (Standing it : List.copyOf(standing)) {
            if (it.object == object) {
                standing.remove(it);
                vanish(it.map, it.object);
            }
        }
    }

    /** GameObject::AddUse: a Soulwell holds {@code charges} healthstones. 0 is without end. */
    public void used(GameObject object, int charges) {
        object.opens++;
        if (charges > 0 && object.opens >= charges) {
            discard(object);
        }
    }

    void update(long nowMs) {
        for (Standing it : List.copyOf(standing)) {
            if (nowMs < it.untilMs) {
                continue;
            }
            standing.remove(it);
            vanish(it.map, it.object);
        }
    }

    public static void vanish(GameMap map, GameObject object) {
        map.remove(object);
        WowBuffer guid = new WowBuffer(8);
        guid.putU64(object.guid);
        for (Player near : map.players.values()) {
            if (near.distance2d(object) <= GameMap.VISIBILITY) {
                Broadcaster.toPlayer(near, Opcodes.SMSG_GAMEOBJECT_DESPAWN_ANIM, guid.array());
                Broadcaster.toPlayer(near, Opcodes.SMSG_DESTROY_OBJECT, guid.array());
            }
        }
    }

    /** GAMEOBJECT_TYPE_SPELLCASTER data2 partyOnly: the portal of a mage is for the mage and the group. */
    public static boolean mayUse(Player user, GameObject object) {
        long owner = object.getGuid(UpdateFields.OBJECT_FIELD_CREATED_BY);
        return owner == user.guid || user.group != null
                && user.group.members.stream().anyMatch(member -> member != null && member.guid == owner);
    }
}
