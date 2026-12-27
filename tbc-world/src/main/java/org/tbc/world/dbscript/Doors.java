package org.tbc.world.dbscript;

import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.GameObject;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.World;

/** Doors and levers: the state every player near them sees, and the way back after their auto-close time. */
public final class Doors {
    /** gameobject_template data index of autoCloseTime, for a door and a button alike. */
    private static final int AUTO_CLOSE = 2;

    private Doors() {}

    public static boolean opens(GameObject go) {
        return go.type == GameObjectUse.TYPE_DOOR || go.type == GameObjectUse.TYPE_BUTTON;
    }

    /**
     * GameObject::UseDoorOrButton on a closed one. {@code alternative} is the blown-up state.
     * @return false when it was open already
     */
    public static boolean use(World world, GameMap map, GameObject go, boolean alternative) {
        if (go.state != GameObjectUse.STATE_READY) {
            return false;
        }
        int closeMs = autoCloseMs(world, go);
        set(map, go, alternative ? GameObjectUse.STATE_ACTIVE_ALTERNATIVE : GameObjectUse.STATE_ACTIVE);
        if (closeMs > 0) {
            map.scriptStage.after(go.guid, closeMs, () -> set(map, go, GameObjectUse.STATE_READY));
        }
        return true;
    }

    /** GameObject::Use by a creature on a goober: it plays its animation and goes back. */
    public static void flash(GameMap map, GameObject go, int ms) {
        set(map, go, GameObjectUse.STATE_ACTIVE);
        map.scriptStage.after(go.guid, ms, () -> set(map, go, GameObjectUse.STATE_READY));
    }

    /** A script works it for its own time. GameObject::Update only turns back what has an auto-close time at all. */
    static void swing(World world, GameMap map, GameObject go, boolean open, int resetMs) {
        int now = open ? GameObjectUse.STATE_ACTIVE : GameObjectUse.STATE_READY;
        int later = open ? GameObjectUse.STATE_READY : GameObjectUse.STATE_ACTIVE;
        set(map, go, now);
        if (autoCloseMs(world, go) > 0) {
            map.scriptStage.after(go.guid, resetMs, () -> set(map, go, later));
        }
    }

    /** GameObject::SetGoState. */
    public static void set(GameMap map, GameObject go, int state) {
        go.state = state;
        go.flags = state == GameObjectUse.STATE_READY ? go.flags & ~GameObjectUse.GO_FLAG_IN_USE
                : go.flags | GameObjectUse.GO_FLAG_IN_USE;
        ScriptSpace.sendFields(map, go, UpdateFields.GAMEOBJECT_STATE, UpdateFields.GAMEOBJECT_FLAGS);
    }

    /** Seconds times 0x10000. */
    private static int autoCloseMs(World world, GameObject go) {
        GameObjectTemplate t = world.objectMgr.gameObject(go.entry);
        return t == null || t.data.length <= AUTO_CLOSE ? 0 : (t.data[AUTO_CLOSE] >>> 16) * 1000;
    }
}
