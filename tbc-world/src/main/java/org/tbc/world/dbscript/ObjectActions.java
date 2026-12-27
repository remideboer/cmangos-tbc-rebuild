package org.tbc.world.dbscript;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.World;
import org.tbc.world.world.WorldTraps;

/** What a spell does with an object: Spell::EffectActivateObject by GameObjectActions, for everyone who sees it. */
public final class ObjectActions {
    private static final int ANIMATE_FIRST = 1;
    private static final int ANIMATE_LAST = 4;
    private static final int DISTURB = 5;
    private static final int UNLOCK = 6;
    private static final int LOCK = 7;
    private static final int OPEN = 8;
    private static final int OPEN_AND_UNLOCK = 9;
    private static final int CLOSE = 10;
    private static final int DESTROY = 12;
    private static final int REBUILD = 13;
    private static final int DESPAWN = 15;
    private static final int MAKE_INERT = 16;
    private static final int MAKE_ACTIVE = 17;
    private static final int CLOSE_AND_LOCK = 18;

    private ObjectActions() {
    }

    static void run(World world, GameMap map, Unit caster, GameObject go, int action) {
        if (action >= ANIMATE_FIRST && action <= ANIMATE_LAST) {
            GameObjectUse.sendCustomAnim((op, payload) -> ScriptSpace.send(map, go, GameMap.VISIBILITY, op, payload),
                    go.guid, action - ANIMATE_FIRST);
            return;
        }
        switch (action) {
            case DISTURB, OPEN -> {
                GoScripts.used(world, map, caster, go);
                WorldTraps.use(world, map, go, caster);
            }
            case UNLOCK -> flag(map, go, GameObjectUse.GO_FLAG_LOCKED, false);
            case LOCK -> flag(map, go, GameObjectUse.GO_FLAG_LOCKED, true);
            case OPEN_AND_UNLOCK -> {
                Doors.use(world, map, go, false);
                flag(map, go, GameObjectUse.GO_FLAG_LOCKED, false);
            }
            case CLOSE, REBUILD -> SpawnCommands.reset(map, go);
            case CLOSE_AND_LOCK -> {
                SpawnCommands.reset(map, go);
                flag(map, go, GameObjectUse.GO_FLAG_LOCKED, true);
            }
            case DESTROY -> Doors.use(world, map, go, true);
            case DESPAWN -> SpawnCommands.despawn(world, map, go);
            case MAKE_INERT -> flag(map, go, GameObjectUse.GO_FLAG_NO_INTERACT, true);
            case MAKE_ACTIVE -> flag(map, go, GameObjectUse.GO_FLAG_NO_INTERACT, false);
            default -> {
            }
        }
    }

    public static void flag(GameMap map, GameObject go, int flag, boolean on) {
        go.flags = on ? go.flags | flag : go.flags & ~flag;
        ScriptSpace.sendFields(map, go, UpdateFields.GAMEOBJECT_FLAGS);
    }
}
