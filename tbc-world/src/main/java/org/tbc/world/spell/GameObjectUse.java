package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.GameObject;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * GO use / open-lock from spell-algorithms.md effects 33/86 and CMSG_GAMEOBJ_USE.
 * States: mangos GO_STATE_ACTIVE=0, READY=1.
 */
public final class GameObjectUse {
    public static final int TYPE_DOOR = 0;
    public static final int TYPE_BUTTON = 1;
    public static final int TYPE_QUESTGIVER = 2;
    public static final int TYPE_CHEST = 3;
    /** SharedDefines.h GAMEOBJECT_TYPE_GENERIC. */
    public static final int TYPE_GENERIC = 5;
    public static final int TYPE_TRAP = 6;
    /** SharedDefines.h GAMEOBJECT_TYPE_GOOBER. */
    public static final int TYPE_GOOBER = 10;
    /** SharedDefines.h GAMEOBJECT_TYPE_SPELL_FOCUS */
    public static final int TYPE_SPELL_FOCUS = 8;
    /** movement.md GAMEOBJECT_TYPE_MO_TRANSPORT */
    public static final int TYPE_MO_TRANSPORT = 15;
    /** SharedDefines.h GAMEOBJECT_TYPE_SPELLCASTER: a portal, a shrine. */
    public static final int TYPE_SPELLCASTER = 22;
    /** SharedDefines.h GAMEOBJECT_TYPE_FISHINGNODE and GAMEOBJECT_TYPE_FISHINGHOLE. */
    public static final int TYPE_FISHING_BOBBER = 17;
    public static final int TYPE_FISHING_HOLE = 25;
    public static final int STATE_ACTIVE = 0;
    public static final int STATE_READY = 1;
    /** GameObject.h GO_STATE_ACTIVE_ALTERNATIVE — DESTROY / cannon. */
    public static final int STATE_ACTIVE_ALTERNATIVE = 2;
    /** SharedDefines.h GO_FLAG_IN_USE. */
    public static final int GO_FLAG_IN_USE = 0x00000001;
    /** SharedDefines.h GO_FLAG_INTERACT_COND — usable only while the player still needs it. */
    public static final int GO_FLAG_INTERACT_COND = 0x00000004;
    /** SharedDefines.h GO_FLAG_LOCKED and GO_FLAG_NO_INTERACT. */
    public static final int GO_FLAG_LOCKED = 0x00000002;
    public static final int GO_FLAG_NO_INTERACT = 0x00000010;
    /** GameObject.h GameObjectActions::OPEN / DESTROY. */
    public static final int ACTION_OPEN = 8;
    public static final int ACTION_DESTROY = 12;

    private GameObjectUse() {}

    public static boolean isChest(GameObject go) {
        return go != null && go.type == TYPE_CHEST;
    }

    /**
     * Effect 33 / 59 open lock — chest/door READY → ACTIVE (unlocked/open).
     * Returns true when state changed.
     */
    public static boolean openLock(GameObject go) {
        if (go == null || (go.type != TYPE_CHEST && go.type != TYPE_DOOR)) {
            return false;
        }
        if (go.state == STATE_ACTIVE) {
            return false;
        }
        go.state = STATE_ACTIVE;
        return true;
    }

    public static boolean isMoTransport(GameObject go) {
        return go != null && go.type == TYPE_MO_TRANSPORT;
    }

    /**
     * CMaNGOS GameObject::UseDoorOrButton — READY only; alternative is DESTROY.
     */
    public static boolean useDoorOrButton(GameObject go, boolean alternative) {
        if (go == null || go.state != STATE_READY) {
            return false;
        }
        go.setInt(UpdateFields.GAMEOBJECT_FLAGS,
                go.getInt(UpdateFields.GAMEOBJECT_FLAGS) | GO_FLAG_IN_USE);
        go.state = alternative ? STATE_ACTIVE_ALTERNATIVE : STATE_ACTIVE;
        return true;
    }

    public static void sendCustomAnim(BiConsumer<Integer, byte[]> send, long guid, int animId) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(guid);
        b.putU32(animId);
        send.accept(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM, b.array());
    }
}
