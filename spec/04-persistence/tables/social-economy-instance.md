# Instances, guilds, groups, mail, auctions

## Instances

World `instance_template`: `map`, `parent`, `levelMin`, `levelMax`, `maxPlayers`, `reset_delay` (days; RFC **389** is `maxPlayers` **10**, `reset_delay` **0**), `ScriptName`, `mountAllowed`.

World `areatrigger_teleport`: `id` (`AreaTrigger.dbc`), `required_level`, `required_item` / `required_item2`, `heroic_key` / `heroic_key2`, `required_quest_done` / `_heroic`, `target_map` + xyz/o, `condition_id`, `status_failed_text`. Rows live in tbc-db (empty in the `mangos.sql` dump).

Characters `instance`: `id` (instance id, PK), `map`, `resettime` (unix; 0 for some raid/heroic rows that use `instance_reset`), `encountersMask`, `difficulty` (0/1), `data` (instance-script blob).

`character_instance`: (`guid`, `instance`) → `permanent` (0 solo/group 5-man bind, 1 raid/heroic lockout).

`group_instance`: (`leaderGuid`, `instance`) → `permanent`. Feeds grouped RFC: both members resolve the same save.

`instance_reset`: `mapid` → `resettime` (raid/heroic global schedule).

`account_instances_entered`: (`AccountId`, `InstanceId`) → `ExpireTime`. Hourly “5 new 5-mans” cap. Not per-character.

`character_battleground_data` (also [characters.md](characters.md)): PK `guid`; `instance_id`, `team`, `join_x/y/z/o`, `join_map`. Written on queue join; leave teleports here. World start may `SET instance_id = 0`.

## Arena teams

`arena_team`: `arenateamid`, `name`, `captainguid`, `type` (2/3/5), emblem fields.

`arena_team_member`: (`arenateamid`, `guid`) → week/season played+won, `personal_rating`.

`arena_team_stats`: `rating`, week/season games+wins, `rank`.

Player slots also live in `PLAYER_FIELD_ARENA_TEAM_INFO_1_1` (not a `character_arena_stats` table in this CMaNGOS pin).

## Groups

`groups` (PK `groupId`): `leaderGuid`, `mainTank`, `mainAssistant`, `lootMethod` (0–4), `looterGuid`, `lootThreshold`, `icon1`–`icon8`, `isRaid`, `difficulty`. Unique `leaderGuid`. Written on first accept, deleted on disband.

`group_member`: (`groupId`, `memberGuid`) → `assistant`, `subgroup`. Feeds `SMSG_GROUP_LIST` flags/subgroup. Invites are **not** rows (in-memory until accept).

Group list already carries dungeon `difficulty`. Bind load: [player-persistence.md](../../05-domain/player-persistence.md) `LOADBOUNDINSTANCES` / `LOADBGDATA`.

## Guilds

`guild`, `guild_member`, `guild_rank`. Bank: `guild_bank_tab` (name/icon per tab), `guild_bank_item` (tab/slot → item guid), `guild_bank_right`, `guild_bank_eventlog`. `GUILD_BANK_MAX_TABS = 6`, `GUILD_BANK_MAX_SLOTS = 98`. Charter: `petition` / `petition_sign` (item 5863 guild).

## Mail

`mail`: `id`, `messageType` (0 normal, 2 auction, …), `stationery` (default 41), `mailTemplateId`, `sender`, `receiver`, `subject`, `itemTextId`, `has_items`, `expire_time`, `deliver_time`, `money`, `cod`, `checked` (`MailCheckMask`: read 0x01, returned 0x02, copied 0x04, COD 0x08, has body 0x10).

`mail_items`: (`mail_id`, item guid). Item stays in `item_instance`; **not** in `character_inventory`. Expiry: auction/world timer (~1 min check, daily return). Typical expire 30 days.

## Auction

`auction`: `id`, `houseid` (`AuctionHouse.dbc`), `itemguid`, `item_template`, `item_count`, `item_randompropertyid`, `itemowner`, `buyoutprice`, `time` (expire unix), `buyguid` (current bidder), `lastbid`, `startbid`, `deposit`. Item stays in `item_instance` until won/returned by mail.

Source: `characters.sql`, `instance_template` in `mangos.sql`.
