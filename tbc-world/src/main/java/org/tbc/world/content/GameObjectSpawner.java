package org.tbc.world.content;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;

import java.util.Map;

/** Makes an object on the map, such as a chest or a door, from its kind and its place. */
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
        applyTemplate(go, templates.get(s.entry()));
        return go;
    }

    /** gameobject_template fields onto {@code go}; null leaves them as they are. */
    static void applyTemplate(GameObject go, GameObjectTemplate t) {
        if (t == null) {
            return;
        }
        go.entry = t.entry;
        go.type = t.type;
        go.displayId = t.displayId;
        go.name = t.name;
        go.flags = t.flags;
        go.size = t.size > 0f ? t.size : 1f;
        go.spellFocusId = t.data[0];
        go.spellFocusDist = t.data[1];
        boolean chest = t.type == GameObjectUse.TYPE_CHEST;
        boolean school = t.type == GameObjectUse.TYPE_FISHING_HOLE;
        go.lootId = chest || school ? t.data[1] : 0;
        go.restockMs = chest ? t.data[2] * 1000 : 0;
        go.consumable = school || chest && t.data[3] != 0;
        go.minOpens = school ? t.data[2] : chest ? t.data[4] : 0;
        go.maxOpens = school ? t.data[3] : chest ? t.data[5] : 0;
    }

}
