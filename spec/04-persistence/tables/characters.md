# Table `characters` (tbccharacters)

> CMaNGOS reference. Since 2026-12-31 the rebuild keeps its characters in tables of its own, in `tbcgame`:
> [game-database.md](../../../docs/game-database.md).

One row per character. PK `guid` (player low GUID). `account` → `account.id`.

Critical columns: `name`, `race`, `class`, `gender`, `level`, `xp`, `money`, appearance `playerBytes`/`playerBytes2`/`playerFlags`, position `map,position_*,orientation,zone`, `dungeon_difficulty`, `online`, `cinematic`, times (`totaltime`, `leveltime`, `logout_time`), `rest_bonus`, `is_logout_resting`, taxi, honor/arena, `health`/`power1-5`, `exploredZones`, `equipmentCache`, `at_login`, `deleteDate` (soft delete).

Algorithms and query lists: [player-persistence.md](../../05-domain/player-persistence.md).

## Load

`HandlePlayerLogin` uses `LoginQueryHolder` to async-load this row plus children. Do not enter the map until the holder completes.

The `LOADFROM` SELECT must include **every** column `SaveToDB` INSERTs, including unused `zone` and `online`. A missed column becomes 0/empty on the next DELETE+INSERT and is lost.

## Save

Not an UPDATE. CMaNGOS:

```
DELETE FROM characters WHERE guid = ?
INSERT INTO characters (guid, account, name, … fishingSteps) VALUES (…)
```

Then child writes in the same `CharacterDatabase` transaction (see persistence doc for order and dirty vs DELETE-all styles).

`online` on that INSERT is `IsInWorld() ? 1 : 0`. Logout calls `SaveToDB` **before** removing the player from the map, so the INSERT writes `1`. After `SMSG_LOGOUT_COMPLETE`, `UPDATE characters SET online = 0 WHERE account = ?`.

Crash leftover `online = 1` is expected. World start runs `Master::clearOnlineAccounts` (`UPDATE characters SET online = 0 WHERE online <> 0`). No duplicate row: same PK.

Position on save: current map/xyz/o unless teleporting, then the teleport dest. Relog-after-2-min tests this logout write, not the periodic interval (`PlayerSave.Interval`, here `60000`; CMaNGOS `900000`).

`character_stats` is optional display cache (`PlayerSave.Stats.*`), written **outside** the main transaction. Pets after commit. Homebind and account-data blobs are not in `SaveToDB`.

## Children (same DB)

| Table | Role | In `SaveToDB` txn? |
|-------|------|---------------------|
| `character_inventory` | bag/slot → item guid | yes (`_SaveInventory`) |
| `character_spell` / `_cooldown` | spellbook | yes |
| `character_action` | action bars | yes |
| `character_queststatus` + daily/weekly/monthly | quests | yes |
| `character_reputation` | factions | yes |
| `character_skills` | professions/weapons | yes |
| `character_aura` | persistable auras | yes (DELETE all + INSERT) |
| `character_battleground_data` | BG join pos | yes |
| `mail` / `mail_items` | mailbox | only if `m_mailsUpdated` |
| `character_tutorial` | tutorial bits, keyed by **account** | yes (`SaveTutorialsData`) |
| `character_social` | friends/ignore | load on login; not rewritten by `SaveToDB` |
| `character_homebind` | hearth | written on bind change / load fallback |
| `character_account_data` | UI blobs | session-misc path |
| `character_pet` | hunter/wl pets | after commit |
| `character_stats` | cached stats | after commit, config-gated |
| `character_gifts` | wrapped items | via `Item::SaveToDB` |
| `character_declinedname` | Russian declined names if enabled | load; not every save |

Hard delete (`DeleteFromDB` method 0) cascade-deletes inventory, `item_instance WHERE owner_guid`, spells, quests, mail, pets, social, homebind, etc. Delayed delete (`deleteDate`) unlinks `name`/`account` until keep-days purge.

Rebuild (D-95): `CharacterRows` lists every table with rows of a character; deletion is one transaction. A parcel with cash on
delivery stays (CMaNGOS returns it to the sender) and so do auctions (CMaNGOS ends them). A new character gets a number above
every number that any of these rows still mentions, not `MAX(characters.guid)+1`, so it never inherits them.

Source: `sql/base/characters.sql`, `Player::SaveToDB`.
