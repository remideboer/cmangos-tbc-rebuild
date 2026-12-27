package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.escort.Escorts;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SummonedObjects;
import org.tbc.world.world.World;

/** Scripts that GameObject::Use starts: by template entry, by spawn guid, and the event id of a goober or chest. */
public final class GoScripts {
    /** gameobject_template data index of eventId. */
    private static final int GOOBER_EVENT = 2;
    private static final int CHEST_EVENT = 6;
    private static final int CASTER_SPELL = 0;
    private static final int CASTER_CHARGES = 1;
    private static final int CASTER_PARTY_ONLY = 2;

    private GoScripts() {}

    /** CMSG_GAMEOBJ_USE. Out of reach, despawned, locked and no-interact objects start nothing. */
    public static void clicked(World world, GameMap map, Player p, GameObject go) {
        if (inReach(p, go) && !(Doors.opens(go) && (go.flags & GameObjectUse.GO_FLAG_LOCKED) != 0)) {
            used(world, map, p, go);
        }
    }

    private static boolean inReach(Player p, GameObject go) {
        return go != null && go.spawned && p.distance2d(go) <= Content.INTERACT_RANGE
                && (go.flags & (GameObjectUse.GO_FLAG_IN_USE | GameObjectUse.GO_FLAG_NO_INTERACT)) == 0;
    }

    /**
     * An "Opening" spell, or the spell of a key item, finished on the object: the client sends that instead of a
     * click for a locked one.
     */
    public static void unlocked(World world, GameMap map, Player p, GameObject go) {
        if (inReach(p, go)) {
            used(world, map, p, go);
        }
    }

    static void used(World world, GameMap map, Unit user, GameObject go) {
        if (map.instance != null) {
            map.instance.onUse(user, go);
        }
        go.touchedBy = user.guid;
        if (user instanceof Player) {
            Escorts.used(map, go);
        }
        DbScripts.start(world, map, DbScriptStore.GAMEOBJECT_TEMPLATE, go.entry, user, go);
        if (Doors.opens(go)) {
            Doors.use(world, map, go, false);
        }
        switch (go.type) {
            case GameObjectUse.TYPE_DOOR, GameObjectUse.TYPE_BUTTON, GameObjectUse.TYPE_GOOBER ->
                    DbScripts.start(world, map, DbScriptStore.GAMEOBJECT, Guid.low(go.guid), user, go);
            default -> { }
        }
        if (go.type == GameObjectUse.TYPE_SPELLCASTER && user instanceof Player p
                && (data(world, go, CASTER_PARTY_ONLY) == 0 || SummonedObjects.mayUse(p, go))
                && world.spells.rules.castOnSelf(world.spells, p, map, data(world, go, CASTER_SPELL), world.nowMs())) {
            world.spells.rules.objects.used(go, data(world, go, CASTER_CHARGES));
        }
        int event = switch (go.type) {
            case GameObjectUse.TYPE_GOOBER -> data(world, go, GOOBER_EVENT);
            case GameObjectUse.TYPE_CHEST -> data(world, go, CHEST_EVENT);
            default -> 0;
        };
        DbScripts.start(world, map, DbScriptStore.EVENT, event, user, go);
    }

    private static int data(World world, GameObject go, int index) {
        GameObjectTemplate t = world.objectMgr.gameObject(go.entry);
        return t == null || t.data.length <= index ? 0 : t.data[index];
    }
}
