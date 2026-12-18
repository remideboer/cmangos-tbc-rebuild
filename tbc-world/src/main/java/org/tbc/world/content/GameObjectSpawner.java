package org.tbc.world.content;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;

import java.util.Map;

/** Builds a GameObject from a map spawn row. */
final class GameObjectSpawner {
    private final Map<Integer, GameObjectTemplate> templates;

    GameObjectSpawner(Map<Integer, GameObjectTemplate> templates) {
        this.templates = templates;
    }

    GameObject spawn(Spawn s) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | (s.guid() & 0xFFFFFFFFL);
        go.entry = s.entry();
        go.mapId = s.map();
        go.relocate(s.x(), s.y(), s.z(), s.o());
        go.setGuid(UpdateFields.OBJECT_FIELD_GUID, go.guid);
        go.rot0 = s.rot0();
        go.rot1 = s.rot1();
        go.rot2 = s.rot2();
        go.rot3 = s.rot3();
        go.respawnDelayMs = Math.max(1, s.respawnMinSecs()) * 1000;
        GameObjectTemplate t = templates.get(s.entry());
        if (t != null) {
            go.type = t.type;
            go.displayId = t.displayId;
            go.name = t.name;
            go.flags = t.flags;
            go.size = t.size > 0f ? t.size : 1f;
            go.spellFocusId = t.data[0];
            go.spellFocusDist = t.data[1];
            if (t.type == GameObjectUse.TYPE_CHEST && t.data.length > 1) {
                go.lootId = t.data[1];
            }
            if (t.type == GameObjectUse.TYPE_CHEST && t.data.length > 3) {
                go.consumable = t.data[3] != 0;
            }
        }
        return go;
    }

}
