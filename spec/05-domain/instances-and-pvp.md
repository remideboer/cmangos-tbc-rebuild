# Instances and PvP

## Purpose

Instanced dungeons/raids, battlegrounds, arenas, outdoor PvP world states.

Actors: players; A-SYSTEM for instance reset and BG queue.

## Invariants

- Continent maps are not instanced (`instanceId` **0**). Dungeon/BG maps are separate `Map` objects with the same `mapId` and a nonzero `instanceId`.
- Far teleport has **no player GUID**. Area triggers are a `uint32` DBC id. Battlemaster GUIDs are raw `uint64`.
- Grouped players entering the same dungeon map share one bind (`GetBoundInstanceSaveForSelfOrGroup` → `group_instance`).
- Normal 5-man binds are usually **not** permanent. Raid/heroic lockouts set `permanent = 1`.
- Account hourly cap: **5** new normal 5-man instances (`PLAYER_NEW_INSTANCE_LIMIT_PER_HOUR`), table `account_instances_entered`.
- Heroic: difficulty **1**, TBC five-man maps only. CMaNGOS asks for level `LEVELREQUIREMENT_HEROIC = 70`; the rebuild does not (FR-INS-003).
- BG leave restores `character_battleground_data` join position.
- RFC (Ragefire Chasm) is map **389**. CMaNGOS `instance_template` lists `maxPlayers` **10** — document SQL, do not “fix” to 5. WSG is `BATTLEGROUND_WS = 2`, map **489**. Arena maps: NA **559**, BE **562**, RL **572**; queue template `BATTLEGROUND_AA = 6`. Hellfire Peninsula zone **3483**.

## Domain types and state

| Type | Role |
|------|------|
| `DungeonMap` | instanced dungeon/raid; bind on `Add` |
| `DungeonPersistentState` | `instance` row: reset time, difficulty, encounter mask, `data` blob |
| `InstancePlayerBind` / `InstanceGroupBind` | `character_instance` / `group_instance` |
| `BattleGroundMap` | BG/arena map created by BG mgr, not `GenerateInstanceId` |
| `BattleGroundQueue` | async matchmaking; client instance ids for the list UI; arena uses `BATTLEGROUND_AA` then a random NA/BE/RL map |
| `OutdoorPvPMgr` | one script per enabled zone; `GetScript(zoneId)` / `GetScriptOfAffectedZone` for instances inside the zone |
| `OutdoorPvPHP` | Hellfire towers (v1 named zone) |

## Algorithms

**CreateInstance** (`MapManager::CreateInstance`): BG/arena → existing map by `GetBattleGroundId()`. Else if the player or group already has a `DungeonPersistentState` for that map → reuse that instance id (create the `DungeonMap` if unloaded). Else `GenerateInstanceId()` (max `instance.id` at world start + 1) and difficulty from the group, else the player.

**Area-trigger enter:** `CMSG_AREATRIGGER` → range + 5 yd → optional tavern/quest/script consume → `areatrigger_teleport` → `GetAreaTriggerLockStatus` (level, item, heroic key, quest, expansion, full, encounter, hourly cap) → `TeleportTo` → `SMSG_TRANSFER_PENDING` + `SMSG_NEW_WORLD` → `MSG_MOVE_WORLDPORT_ACK` → `CreateMap` + `DungeonMap::Add`.

**Access in the rebuild (custom, FR-INS-003):** no level and no raid group is asked, for dungeons, raids and heroic. This is `Instance.IgnoreLevel = 1` and `Instance.IgnoreRaid = 1` of CMaNGOS, fixed and without a setting. `required_level` and `instance_template.levelMin` / `levelMax` are not read; the raid-group teleport out (`SMSG_RAID_GROUP_ONLY`) is not sent. A new access check may use keys, quests and conditions, never level or group type. Keys, attunement quests and `condition_id` are not checked yet. Heroic chosen and a map without heroic: the player gets the normal dungeon, where CMaNGOS refuses with `TRANSFER_ABORT_DIFFICULTY`.

**RFC same instance:** first grouped player creates the save and `group_instance` (`BindToInstance` perm false). Second member’s `GetBoundInstanceSaveForSelfOrGroup` returns that save, so `CreateInstance` reuses the id. Solo: `character_instance.permanent = 0`. Leave and re-enter while the save exists → same id.

**Solo in the rebuild** (`org.tbc.world.instance.Instances`): every player has one bind per dungeon map and difficulty. It survives leaving, logging out inside and dying. It ends with `CMSG_RESET_INSTANCES` from outside, or after 30 minutes without players. A reset answers with one packet per bound dungeon and with nothing when there is none. Companions are not group members; they follow their owner into the copy. Binds live in memory, so a server restart gives new dungeons. Raid and heroic lockouts are not modelled.

**Corpse run** (`Player::TeleportTo`, `HandleMoveWorldportAckOpcode`, `HandleCorpseQueryOpcode`): a ghost released from a dungeon sees the corpse marker at the dungeon entrance (`Map.dbc` ghost entrance; the corpse map id stays the dungeon). Walking in resurrects with 50% health and mana.

**`spawnMask`**: bit 0 normal, bit 1 heroic. A row without the bit of the map's difficulty is not placed; `0` belongs to a script.

**Doors and levers** (`GameObject::UseDoorOrButton`): state and flags go to everyone nearby. A door closes by itself only when its template has an auto-close time (`data2 >> 16`, seconds). A locked door (`GO_FLAG_LOCKED`) ignores a click.

**Hourly cap:** on normal non-raid dungeon enter, `AddNewInstanceId` records the id for 1 hour. `CanEnterNewInstance` false → `TRANSFER_ABORT_TOO_MANY_INSTANCES`. Re-entering an id already on the account does not consume a new slot. GMs skip the cap.

**Bind on Add:** perm player bind must match this map. Else group: drop conflicting solo bind; create group bind if missing; if group bind is perm, send `SMSG_INSTANCE_SAVE_CREATED` and perm-bind the player. Solo with no bind: non-perm bind.

**Reset:** last player leaving a dungeon starts the unload timer; `SetResetSchedule(true)` for normal instances. World tick calls `sMapPersistentStateMgr.Update()` (`DungeonResetScheduler`). `CMSG_RESET_INSTANCES`: leader/solo; skips raid and heroic; fails if anyone is inside (reason 0), offline (1), or teleporting in (2). Empty-dungeon fallback reset: `NORMAL_INSTANCE_RESET_TIME` = 30 minutes. Raid/heroic schedule: `instance_reset` + `instance_template.reset_delay` days. RFC `reset_delay` is **0** in CMaNGOS SQL.

**Difficulty C2S:** leader-only in a group; cannot change while on a dungeon map; members of every level get it (CMaNGOS: heroic needs level 70, see FR-INS-003). Login S2C stays in [login-burst.md](../03-protocol/packets/login-burst.md).

**BG:** hello → list → join → `STATUS_WAIT_QUEUE` on the BG queue thread → invite `STATUS_WAIT_JOIN` (80 s) → `CMSG_BATTLEFIELD_PORT` action 1 → far teleport to team start loc. Deserter / too-many-queues: `SMSG_GROUP_JOINED_BATTLEGROUND` negative status. Leave: `TeleportToBGEntryPoint`.

**Arena:** `CMSG_BATTLEMASTER_JOIN_ARENA` queues against template AA. Solo skirmish only (`isRated` must be 0). Rated requires a group whose members share `GetArenaTeamId(slot)`. Match create: `pickRandomArena` → NA/BE/RL. Port uses the same status/port packets; `WAIT_JOIN` mapId is **559 / 562 / 572**, not 0.

**WSG flags:** click flag GO while `STATUS_IN_PROGRESS` → pickup world state 1545/1546 = on-player + flag aura 23333/23335. Drop summons temp GO and 10 s timer. Capture only at the enemy room AT (3646/3647) if own flag is at base. First to 3. Details: [battleground.md](../03-protocol/packets/battleground.md).

**AV / AB / EY:** [battleground-av.md](battleground-av.md) (map 30, 600 reinforcements / generals), [battleground-ab.md](battleground-ab.md) (map 529, 2000 resources, five nodes), [battleground-ey.md](battleground-ey.md) (map 566, towers + center flag).

**Outdoor PvP platform:** `OutdoorPvPMgr::InitOutdoorPvP` constructs SI/EP/HP/ZM/TF/NA when each `OutdoorPvp.*Enabled` config is on (Hellfire: `OutdoorPvp.HPEnabled`). Zone enter (`UpdateZone`) attaches the player and fills world states into `SMSG_INIT_WORLD_STATES`. Capture-point GOs fire event ids; the script’s `HandleEvent` updates `SMSG_UPDATE_WORLD_STATE`. Hellfire: below. Remaining zones: [outdoor-pvp.md](outdoor-pvp.md).

**Hellfire (zone 3483):** three towers — Overlook GO **182174**, Stadium **182173**, Broken Hill **182175**. Progress events (e.g. Overlook Alliance **11396** / Horde **11395**) call `ProcessCaptureEvent`: swap that tower’s world state (2480–2482 Overlook, 2470–2472 Stadium, 2483–2485 Broken Hill), bump counts **2476** Alliance / **2478** Horde (`WORLD_STATE_ADD=1` / `REMOVE=0`). Controlling all three applies superiority **32071** / **32049**. Kill near a owned tower: token spell **32155** / **32158**. Honor on complete: **10**.

**TBC LFG:** `CMSG_SET_LOOKING_FOR_GROUP` posts up to 3 `LFGDungeons.dbc` slots; `MSG_LOOKING_FOR_GROUP` returns the list (same faction, ≤ 50 rows). Autojoin players `TryJoin` autofill LFM groups with a matching slot. This is **not** WotLK LFD (no dungeon finder teleport). [lfg.md](../03-protocol/packets/lfg.md).

## Persistence

[social-economy-instance.md](../04-persistence/tables/social-economy-instance.md). Binds load with the character (`LOADBOUNDINSTANCES`). `account_instances_entered` is account-scoped, saved from `m_enteredInstances`. BG join pos: `LOADBGDATA` / `character_battleground_data`. Encounter bits: `instance.encountersMask` + `instance.data` (instance script plugin). Arena teams: `arena_team` / `arena_team_member` / `arena_team_stats`. Outdoor PvP tower owners are **in-memory** (reset on restart unless a later pass adds SQL).

## 8606 mapping

| Area | Spec |
|------|------|
| Area trigger / far teleport / abort / bind / reset / C2S difficulty | [packets/instance.md](../03-protocol/packets/instance.md) |
| Login difficulty + `SMSG_INSTANCE_DIFFICULTY` | [packets/login-burst.md](../03-protocol/packets/login-burst.md) |
| BG hello / list / join / status / port / leave / arena / WSG flags | [packets/battleground.md](../03-protocol/packets/battleground.md) |
| TBC LFG / LFM list | [packets/lfg.md](../03-protocol/packets/lfg.md) |
| Outdoor world states | [packets/login-burst.md](../03-protocol/packets/login-burst.md) `SMSG_INIT_WORLD_STATES` / `SMSG_UPDATE_WORLD_STATE` |
| Near teleport (same map) | [packets/movement.md](../03-protocol/packets/movement.md) |

## Acceptance

Two grouped players enter RFC (map 389) → same `instance.id`. Leave and re-enter while bound → same id. `/reset instances` (or `CMSG_RESET_INSTANCES`) when empty succeeds. WSG: queue, `WAIT_JOIN`, port, land on map 489; flag pickup sets world state 1545/1546 and aura 23333 or 23335. Arena: skirmish or rated join → port onto map 559 or 562 (or 572). Hellfire: capturing a tower changes that tower’s world state and 2476/2478 counts. LFG: `MSG_LOOKING_FOR_GROUP` list returns a posted player.

## Source

`Maps/MapManager.cpp`, `Maps/Map.cpp`, `Maps/MapPersistentStateMgr.cpp`, `Entities/MiscHandler.cpp` (areatrigger/reset/difficulty), `Entities/Player.cpp` (`TeleportTo`, lock status, hourly cap), `MotionGenerators/MovementHandler.cpp` (worldport ack), `BattleGround/`, `OutdoorPvP/` (`OutdoorPvPMgr`, `OutdoorPvPHP`), `LFG/`, `Arena/`.
