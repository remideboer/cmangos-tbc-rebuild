# Player persistence

> CMaNGOS reference. Since 2026-12-31 the rebuild keeps its characters in tables of its own, in `tbcgame`:
> [game-database.md](../../docs/game-database.md).
> The moments of saving and what must be kept still hold; the names of tables and columns below are those of CMaNGOS,
> and a save changes rows instead of deleting and inserting them.

## Purpose

Keep one character’s owned state in `tbccharacters` across logout, periodic save, graceful shutdown, and crash restart.

Actors: A-SYSTEM (world tick, session, Master startup). The 8606 client never sees a save packet.

## Invariants

- One `characters.guid` row. Save is **DELETE then INSERT** of that same PK — it must not create a second character.
- Load every column `SaveToDB` writes. Missing columns on load become zeros on the next INSERT and are lost.
- `characters.online` may be left `1` after a crash. World start always zeros it (`Master::clearOnlineAccounts`). Login after that must succeed.
- Item low GUIDs are allocated `MAX(item_instance.guid)+1`. Do not reuse a guid while `mail_items` / `auction` / `guild_bank_item` may still point at it.
- Equipped or bagged items: exactly one `character_inventory` row and one `item_instance`. Mail/AH/guild-bank items are not in inventory.
- Buyback is **not** persisted.
- Full graph save is transactional per character (CMaNGOS `CharacterDatabase.BeginTransaction` / `CommitTransaction`). Inventory-queue errors abort **inventory writes only**; the rest of the transaction still commits.
- What changes hands (trade, mail, auction) is one transaction with both sides, as in `HandleAcceptTradeOpcode` and `MailDraft::SendMailTo`: a crash leaves it with one owner, never with none or two.
- The world tick does not wait for these writes. They run on one writer thread, in the order in which they were handed over (`CharacterSaveWriter`; CMaNGOS: async transactions on the delay thread).
- Deliberate deviation: the periodic save runs every minute, not every 15, so that a crash costs at most a minute and a half. It takes the player and the companions that are out in one transaction, because they share loot, money and quest items.
- To make that cheap, a save writes only the rows that changed since the last one, in batches (`SavedRows`, in place of the dirty flags and `uState` of CMaNGOS). It compares with what was last committed. The `characters` row is always written, auras when their time left differs. The first save after a load writes everything, and so does the next one after a failed transaction.
- Whoever adds a write to `item_instance` or `character_inventory` outside `InventoryPersist` must call `SavedRows.forgetItem`; otherwise a later save can take the old row for granted.
- Periodic save is silent. Logout handshake is [logout.md](../03-protocol/packets/logout.md).

## Domain types and state

| Name | Role |
|------|------|
| `m_nextSave` | ms until next periodic `SaveToDB`. Any full save resets it to `PlayerSave.Interval`. |
| `m_playerSave` | Session flag. `LogoutPlayer` calls `SaveToDB` only if true. Default true; default `KickPlayer` sets false. |
| `DELAYED_SAVE_PLAYER` | Bit scheduled when save is requested during a far teleport. Runs in `ProcessDelayedOperations` after `WORLDPORT_ACK`. |
| Item `uState` | `ITEM_NEW` / `ITEM_CHANGED` / `ITEM_UNCHANGED` / `ITEM_REMOVED`. Drives inventory + instance SQL. |
| Dirty flags | Action buttons, quests, skills, spells, reputation `needSave`, `m_mailsUpdated`, daily/weekly/monthly quest dirty bits. |

Config (`mangosd.conf`):

| Key | Default | Meaning |
|-----|---------|---------|
| `PlayerSave.Interval` | `60000` (1 min); CMaNGOS `900000` | Periodic save interval, milliseconds. |
| `PlayerSave.Stats.MinLevel` | `0` | `0` = do not write `character_stats`. `1+` = save cached stats at that level. |
| `PlayerSave.Stats.SaveOnlyOnLogout` | `1` | If `1`, `_SaveStats` only on logout (still outside the main txn). |

First periodic save after login is jittered: `urand(interval/2, interval*3/2)` so a mass login after restart does not hit SQL together.

## Algorithms / tick responsibilities

```mermaid
flowchart TB
  tick[PlayerTick_m_nextSave]
  logout[LogoutPlayer]
  kickSave[KickAll_true]
  delayed[DELAYED_SAVE_PLAYER]
  gold[SaveInventoryAndGoldToDB]
  crash[ProcessKilled]
  start[WorldStart]
  tick --> save[SaveToDB_txn]
  logout --> save
  kickSave --> save
  delayed --> save
  gold --> invOnly[Inventory_and_gold_only]
  crash --> lastSave[Last_committed_SaveToDB]
  start --> onlineZero[clearOnlineAccounts]
```

### Periodic

On the player tick (`Player::Update`): if `m_nextSave > 0` and `diff >= m_nextSave`, call `SaveToDB`. Else subtract `diff`. This is **not** a `WorldTimers` slot.

### Far teleport

If `IsBeingTeleportedFar()`, `SaveToDB` returns without writing and sets `DELAYED_SAVE_PLAYER`. `ProcessDelayedOperations` (after worldport ack) calls `SaveToDB`.

### Disconnect vs crash vs kick

| Event | Save? |
|-------|--------|
| `CMSG_LOGOUT_REQUEST` completes (`LogoutPlayer`, `m_playerSave` default true) | Yes, full graph |
| TCP close while in-world | `SetOffline()` + `LogoutRequest(now)`. After **`_logoutTime + 60`** (`ShouldDisconnect`; C++ comment says 20 s — follow the **60** in code) `LogoutPlayer` saves. Reconnect within that window can take over the session (`m_requestSocket`). |
| Kill world process / crash | No logout. Only the last committed `SaveToDB` survives. |
| `KickPlayer()` default (`save=false`) | **No** save |
| Graceful stop `CleanupsBeforeStop` → `KickAll(true)` → `KickPlayer(true, true)` | Yes, in-place logout save |
| `SaveInventoryAndGoldToDB` | Inventory + `UPDATE characters SET money` only (anti-cheat / vendor path) |

### `SaveToDB`

1. Set `m_nextSave` to `PlayerSave.Interval`.
2. If far teleport: schedule delayed save and return.
3. `UpdateHonorFields`.
4. `CharacterDatabase.BeginTransaction`.
5. `DELETE FROM characters WHERE guid = ?`.
6. `INSERT INTO characters` with every persisted column (see [characters.md](../04-persistence/tables/characters.md)).  
   - `online` = `IsInWorld() ? 1 : 0`. Logout saves **while still in world**, so this INSERT writes `1`.  
   - Position: current map/xyz/o if not teleporting; else teleport destination.  
   - `logout_time` = unix now. `is_logout_resting` = `PLAYER_FLAGS_RESTING`. `rest_bonus` = current rest XP.
7. Children **inside** the same transaction, C++ order: `_SaveMail` if `m_mailsUpdated`; `_SaveBGData`; `_SaveInventory`; `_SaveQuestStatus`; `_SaveDailyQuestStatus`; `_SaveWeeklyQuestStatus`; `_SaveMonthlyQuestStatus`; `_SaveSpells`; `_SaveSpellCooldowns`; `_SaveActions`; `_SaveAuras`; `_SaveSkills`; `_SaveNewInstanceIdTimer`; `ReputationMgr::SaveToDB`; `WorldSession::SaveTutorialsData`.
8. `CommitTransaction`.
9. **Outside** the txn: `_SaveStats` if the session is logging out **or** `SaveOnlyOnLogout` is false (and min-level config allows it). Then `Pet::SavePetToDB` if a pet is present.

Not in this list: hearth (`character_homebind`, written when bind changes or on first load fallback); account-data blobs ([session-misc.md](../03-protocol/packets/session-misc.md)).

`exploredZones` (`persist/ExploredPersist`): the 128 `PLAYER_EXPLORED_ZONES` fields as unsigned numbers with a space after each; left out while nothing is discovered. A new area with a level sends `SMSG_EXPLORATION_EXPERIENCE` (area id, XP). The XP is custom: see `docs/features/exploration-xp.md`.

Child write styles:

| Style | Tables |
|-------|--------|
| Dirty INSERT/UPDATE/DELETE | `character_action`, `character_queststatus`, `character_skills`, `character_spell`, `character_reputation` (delete+insert per dirty faction), inventory via item `uState` |
| DELETE-all then INSERT | `character_aura`, `character_spell_cooldown`; daily/weekly/monthly quest tables when their dirty bit is set |
| Conditional | `mail` / `mail_items` only if `m_mailsUpdated` |

Tutorials use `character_tutorial.account` (per account, not per character).

After `LogoutPlayer` removes the player from the map and sends `SMSG_LOGOUT_COMPLETE`, it runs `UPDATE characters SET online = 0 WHERE account = ?` (without playerbots). That is a **second** write; the INSERT during `SaveToDB` had `online=1`.

### Load (`LoginQueryHolder`)

`CMSG_PLAYER_LOGIN` builds a holder of size `MAX_PLAYER_LOGIN_QUERY`. Do not add the player to a map until the holder completes. Account on the `characters` row must match the session.

| Index | Table / join | Columns (CMaNGOS SELECT) |
|-------|----------------|--------------------------|
| `LOADFROM` | `characters` | All save columns including unused `zone`, `online` |
| `LOADGROUP` | `group_member` | `groupId` |
| `LOADBOUNDINSTANCES` | `character_instance` LEFT JOIN `instance` | `id, permanent, map, difficulty, resettime` |
| `LOADAURAS` | `character_aura` | caster, item, spell, stacks, charges, basepoints 0–2, periodic 0–2, maxduration, remaintime, `effIndexMask` |
| `LOADSPELLS` | `character_spell` | `spell, active, disabled` |
| `LOADQUESTSTATUS` | `character_queststatus` | quest, status, rewarded, explored, timer, mobcount 1–4, itemcount 1–4 |
| `LOADDAILYQUESTSTATUS` | `character_queststatus_daily` | `quest` |
| `LOADWEEKLYQUESTSTATUS` | `character_queststatus_weekly` | `quest` |
| `LOADMONTHLYQUESTSTATUS` | `character_queststatus_monthly` | `quest` |
| `LOADREPUTATION` | `character_reputation` | `faction, standing, flags` |
| `LOADINVENTORY` | `character_inventory` JOIN `item_instance` | instance fields + `bag, slot, item, item_template` **`ORDER BY bag, slot`** |
| `LOADITEMLOOT` | `item_loot` | `guid, itemid, amount, suffix, property` where `owner_guid` |
| `LOADACTIONS` | `character_action` | `button, action, type` `ORDER BY button` |
| `LOADSOCIALLIST` | `character_social` | `friend, flags, note` `LIMIT 255` |
| `LOADHOMEBIND` | `character_homebind` | `map, zone, position_*` |
| `LOADSPELLCOOLDOWNS` | `character_spell_cooldown` | SpellId, expire times, category, ItemId |
| `LOADDECLINEDNAMES` | `character_declinedname` | five cases; query only if `DeclinedNames` config |
| `LOADGUILD` | `guild_member` | `guildid, rank` |
| `LOADARENAINFO` | `arena_team_member` | team, played week/season, personal rating |
| `LOADBGDATA` | `character_battleground_data` | instance, team, join xyz/o/map |
| `LOADACCOUNTDATA` | `character_account_data` | `type, time, data` |
| `LOADSKILLS` | `character_skills` | `skill, value, max` |
| `LOADMAILS` | `mail` | full mail row where `receiver` `ORDER BY id DESC` |
| `LOADMAILEDITEMS` | `mail_items` JOIN `item_instance` | instance fields + `mail_id, item_guid, item_template` |

Inventory load: bags before contents (`ORDER BY bag`). Unknown or broken items are deleted from both tables. Items that cannot occupy their stored slot are mailed to the player (CMaNGOS already does this).

Rest camp, after `InitStatsForLevel`:

```
time_diff = now - logout_time
rest_bonus += ComputeRest(time_diff, offline=true, inRestPlace=(is_logout_resting > 0))
```

`ComputeRest` (`Player.cpp`): 8 h in a rest zone ≈ one bubble (5% of `PLAYER_NEXT_LEVEL_XP`). Per second: `NEXT_LEVEL_XP / 1152000`. Offline in tavern/city multiplies `Rate.Rest.Offline.InTavernOrCity` (default 1). Offline in wilderness multiplies `Rate.Rest.Offline.InWilderness` then **÷ 4**. Cap in `SetRestBonus`: `NEXT_LEVEL_XP * 1.5 / 2`. Max-level characters get 0 rest.

Invalid homebind (instanceable map, bad coords, expansion) is deleted and replaced from race/class `PlayerInfo` start position.

### Crash recovery (world start)

`Master::clearOnlineAccounts` (also on clean process exit):

```
UPDATE account SET active_realm_id = 0 WHERE active_realm_id = <this realm>
UPDATE characters SET online = 0 WHERE online <> 0
UPDATE character_battleground_data SET instance_id = 0
```

`ObjectMgr::SetHighestGuids` then sets character/item/mail/auction allocators from `MAX(guid)+1` and deletes inventory/mail/auction/guild-bank rows whose item guid is **≥** the next item guid (dangling refs after a crash mid-insert).

Unsaved progress since the last committed `SaveToDB` is lost. Relog-after-2-minutes tests **logout save**, not the 15 min interval.

### Character delete (graph integrity)

`Player::DeleteFromDB`:

- Method `0` (immediate, or below `CharDelete.MinLevel`): cascade-delete child tables including `character_inventory` and `item_instance WHERE owner_guid`. COD mail with items is returned first.
- Method `1` (delayed): `deleteDate` set, `name` and `account` cleared. Items stay until `CharDelete.KeepDays` purge calls method `0`.

## Persistence

Writes: `tbccharacters` as listed above. Login DB: `account.active_realm_id` cleared on logout and at world start.

Reads at login: the holder queries. Reads at world start: `MAX(guid)` and the online-reset UPDATEs.

## 8606 mapping

No extra opcodes. Periodic save is not visible to the client.

Logout camp position is whatever `SaveToDB` wrote after `LogoutPlayer` side effects (graveyard if dead/repopping, homebind if invalid instance). Handshake: [logout.md](../03-protocol/packets/logout.md). Inventory wire (vendor/push) is slice 8; graph rules here.

`equipmentCache` on `characters` feeds `SMSG_CHAR_ENUM` without loading `item_instance`.

## Acceptance

US-014, US-040. [acceptance-tests.md](../07-rebuild/acceptance-tests.md) slice 5.

- Relog after 2 minutes in-world: same gold, position, action bars (logout save).
- Vendor/loot item then immediate logout: item present on relog.
- Inn rest flag, logout, login later: rest XP did not decrease.
- Kill world process during play; restart; no duplicate `characters` row; `online = 0`; login works.

## Source

- `Player::SaveToDB`, `_SaveInventory`, `SaveItemToInventory`, `LoadFromDB`, `_LoadInventory`, `ComputeRest`, `DeleteFromDB` — `src/game/Entities/Player.cpp`
- `Item::SaveToDB` — `src/game/Entities/Item.cpp`
- `LoginQueryHolder::Initialize` — `src/game/Entities/CharacterHandler.cpp`
- `WorldSession::LogoutPlayer`, `SetOffline`, `ShouldDisconnect`, `KickPlayer`, `SaveTutorialsData` — `src/game/Server/WorldSession.cpp`
- `Master::clearOnlineAccounts` — `src/mangosd/Master.cpp`
- `World::CleanupsBeforeStop`, `KickAll` — `src/game/World/World.cpp`
- `ObjectMgr::SetHighestGuids` — `src/game/Globals/ObjectMgr.cpp`
- `PlayerSave.*` — `src/mangosd/mangosd.conf.dist.in`, `World.cpp` `setConfig`
