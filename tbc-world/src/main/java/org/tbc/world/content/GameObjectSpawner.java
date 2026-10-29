package org.tbc.world.content;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.net.wow8606.UpdateFields;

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
    go.setGuid(org.tbc.world.net.wow8606.UpdateFields.OBJECT_FIELD_GUID, go.guid);
    GameObjectTemplate t = templates.get(s.entry());
    if (t != null) {
        go.type = t.type;
        go.displayId = t.displayId;
        go.name = t.name;
        go.spellFocusId = t.data[0];
        go.spellFocusDist = t.data[1];
    }
    return go;
}

}
