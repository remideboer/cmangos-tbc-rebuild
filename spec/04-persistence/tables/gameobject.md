# Game objects

## `gameobject_template`

PK `entry`. `type` (door, chest, trap, questgiver, goober, transport, …), `displayId`, `data0–23` (type-specific), loot gold, `ScriptName`.

Type semantics: `GameObject.h` / `SharedDefines` `GAMEOBJECT_TYPE_*`. Chests use loot templates; doors use flags/state.

## `gameobject`

Spawn PK `guid`. Position + quaternion rotation + `spawnMask` + respawn window. Runtime respawn: `gameobject_respawn` in character DB.

Source: `mangos.sql`. Content: tbc-db.
