# Guild packets

Invite path, roster, guild bank, and charter buy are specified. GUIDs **raw uint64**. Charter/petition: `PetitionsHandler.cpp`.

## Invite

### `CMSG_GUILD_INVITE` (`0x082`)

| Field | Type |
|-------|------|
| name | string | |

Inviter must have `GR_RIGHT_INVITE`. Ignore: command result is **not** sent (silent). Wrong faction / already in guild / already invited / not found: `SMSG_GUILD_COMMAND_RESULT` only.

### `SMSG_GUILD_INVITE` (`0x083`)

To the invitee:

| Field | Type |
|-------|------|
| inviterName | string | |
| guildName | string | |

### `CMSG_GUILD_ACCEPT` (`0x084`)

Empty. Adds at lowest rank; `SMSG_GUILD_EVENT` `GE_JOINED` to the guild.

### `CMSG_GUILD_DECLINE` (`0x085`)

Empty. Clears invite. If the inviter is online: `SMSG_GUILD_DECLINE` (`0x086`, string decliner name).

### `SMSG_GUILD_COMMAND_RESULT` (`0x093`)

| Field | Type |
|-------|------|
| typecmd | uint32 | `GUILD_CREATE_S=0`, `GUILD_INVITE_S=1`, `GUILD_QUIT_S=3` |
| name | string | may be empty |
| result | uint32 | `CommandErrors` |

Invite-path results: not found `0x0B`, not allied `0x0C`, already in guild `0x03`, already invited `0x05`, permissions `0x08`, not in guild `0x09`. Full table: `Guild.h` `CommandErrors` (leader-leave and permissions share `0x08`).

### `SMSG_GUILD_EVENT` (`0x092`)

`Guild::BroadcastEvent`.

| Field | Type |
|-------|------|
| event | uint8 | `GuildEvents` |
| strCount | uint8 | 0–3 |
| strings | strCount × string | |
| guid | uint64 | **raw**, **only if** a guid was passed (join/leave/sign-on) |

| event | Name | Typical strings |
|-------|------|-----------------|
| 0x00 | `GE_PROMOTION` | actor, target, rank |
| 0x01 | `GE_DEMOTION` | actor, target, rank |
| 0x02 | `GE_MOTD` | motd |
| 0x03 | `GE_JOINED` | name + player guid |
| 0x04 | `GE_LEFT` | name + guid |
| 0x05 | `GE_REMOVED` | kicked name, kicker name |
| 0x07 | `GE_LEADER_CHANGED` | old, new |
| 0x08 | `GE_DISBANDED` | none |
| 0x0C | `GE_SIGNED_ON` | name + guid (login) |
| 0x0D | `GE_SIGNED_OFF` | name + guid (logout) |

Login already sends guild events as part of the burst when the player is in a guild.

## Create

### `CMSG_GUILD_CREATE` (`0x081`)

| Field | Type |
|-------|------|
| name | string | |

Player must not already be in a guild. `Guild::Create`. Normal players use a **charter** instead (below).

## Charter (player create)

Tabard designer NPC (`UNIT_NPC_FLAG_PETITIONER`). Item **5863**, cost **1000** copper (10s).

### `CMSG_PETITION_BUY` (`0x1BD`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |
| skip | uint32 + uint64 | zeros |
| name | string | guild/arena name |
| skip | 10× uint32 + uint16 + uint8 | zeros |
| clientIndex | uint32 | `1` guild (tabard designer); arena 1/2/3 = 2v2/3v3/5v5 |
| skip | uint32 | zero |

Arena charters: items 23560/23561/23562, costs 80g/120g/200g, petitioner is not a tabard designer. Type `9` = guild; type `2`/`3`/`5` = arena. Signatures: `petition` / `petition_sign`. Default `MinPetitionSigns = 9` (guild); arena needs `type − 1` signatures.

### `CMSG_OFFER_PETITION` (`0x1C3`)

| Field | Type |
|-------|------|
| junk | uint32 | not type |
| petition | uint64 | **raw** item |
| target | uint64 | **raw** player |

### `CMSG_PETITION_SIGN` (`0x1C0`)

| Field | Type |
|-------|------|
| petition | uint64 | **raw** |
| unk | uint8 | |

Owner cannot sign. Same-faction unless two-side guild is on. Result `SMSG_PETITION_SIGN_RESULTS` (`0x1C1`).

### `CMSG_TURN_IN_PETITION` (`0x1C4`)

| Field | Type |
|-------|------|
| petition | uint64 | **raw** |

Owner only. `SMSG_TURN_IN_PETITION_RESULTS` (`0x1C5`): uint32 `PETITION_TURN_OK=0`, already in guild `2`, need more signatures `4`. Success: `Guild::Create` (or arena team) and destroy the charter item.

## Roster

### `CMSG_GUILD_ROSTER` (`0x089`)

Empty.

### `SMSG_GUILD_ROSTER` (`0x08A`)

`Guild::Roster`. `GUILD_BANK_MAX_TABS = 6`.

| Field | Type |
|-------|------|
| memberCount | uint32 |
| motd | string |
| info | string |
| rankCount | uint32 |
| ranks | rankCount × (rights uint32, goldPerDay copper uint32, 6 tabs × (tabRights uint32, slotsPerDay uint32)) |
| members | memberCount × (see below) |

Per member:

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |
| online | uint8 | 1 in-world |
| name | string |
| rank | uint32 |
| level | uint8 |
| class | uint8 |
| gender | uint8 | TBC |
| zone | uint32 |
| daysOffline | float | **only if online=0** (`(now − logout) / DAY`) |
| publicNote | string |
| officerNote | string | empty unless viewer has `GR_RIGHT_VIEWOFFNOTE` |

## Guild bank

GO type `GAMEOBJECT_TYPE_GUILD_BANK`. `GUILD_BANK_MAX_SLOTS = 98`. Player must be in a guild.

### `CMSG_GUILD_BANKER_ACTIVATE` (`0x3E5`)

| Field | Type |
|-------|------|
| go | uint64 | **raw** |
| unk | uint8 | |

Sends tab-info `SMSG_GUILD_BANK_LIST` (`0x3E7`): uint64 money, uint8 tabId **0**, uint32 withdrawRem, uint8 **1** (has tab info), uint8 purchasedTabs, then per tab (name, icon strings), uint8 **0** (no slots).

### `CMSG_GUILD_BANK_QUERY_TAB` (`0x3E6`)

| Field | Type |
|-------|------|
| go | uint64 | **raw** |
| tabId | uint8 |
| unk | uint8 | |

Content packet: money, tabId, withdrawRem, uint8 **0** (no tab names), uint8 **98**, then 98 slot blobs (`AppendDisplayGuildBankSlot`).

### `CMSG_GUILD_BANK_DEPOSIT_MONEY` (`0x3EB`)

| Field | Type |
|-------|------|
| go | uint64 | **raw** |
| money | uint32 | copper |

Needs at least one purchased tab.

### `CMSG_GUILD_BANK_WITHDRAW_MONEY` (`0x3EC`)

| Field | Type |
|-------|------|
| go | uint64 | **raw** |
| money | uint32 | copper |

Same GO + purchased-tab checks. Bank must hold at least `money`. Rank gold/day rights apply.

### `CMSG_GUILD_BANK_SWAP_ITEMS` (`0x3E8`)

First: go **raw**, uint8 `BankToBank`.

- `BankToBank=1`: dstTab, dstSlot, skip uint32, srcTab, srcSlot, itemEntry, skip uint8, splitAmount.
- else: tab, slot, itemEntry, autoStore uint8; if autoStore: count + two skip bytes; else: playerBag, playerSlot, toChar, splitAmount.

Rank rights gate view/deposit. Persistence: `guild_bank_tab`, `guild_bank_item`, `guild_bank_right`.

## Other CMSG

GUIDs **raw**. Rank rights include base `0x40` (`Guild.h`). Bank tabs: `GUILD_BANK_MAX_TABS=6`. Tab buy gold: 100 / 250 / 500 / 1000 / 2500 / 5000 × `GOLD`.

### Query / info

#### `CMSG_GUILD_QUERY` (`0x054`)

| Field | Type |
|-------|------|
| guildId | uint32 |

#### `SMSG_GUILD_QUERY_RESPONSE` (`0x055`)

guildId uint32, name string, **10** rank names (empty = uint8 0), then emblemStyle, emblemColor, borderStyle, borderColor, backgroundColor (uint32 × 5). Nameplates use this.

#### `CMSG_GUILD_INFO` (`0x087`)

Empty. S2C `SMSG_GUILD_INFO` (`0x088`): name, createdDay/Month/Year uint32 × 3, memberCount, accountsNumber.

#### `CMSG_GUILD_INFO_TEXT` (`0x2FC`)

GINFO string.

### Promote / leave / MOTD / notes

| Opcode | Hex | Fields |
|--------|-----|--------|
| `CMSG_GUILD_PROMOTE` | `0x08B` | name string |
| `CMSG_GUILD_DEMOTE` | `0x08C` | name |
| `CMSG_GUILD_LEAVE` | `0x08D` | empty |
| `CMSG_GUILD_REMOVE` | `0x08E` | name |
| `CMSG_GUILD_DISBAND` | `0x08F` | empty |
| `CMSG_GUILD_LEADER` | `0x090` | name |
| `CMSG_GUILD_MOTD` | `0x091` | MOTD string (empty packet → clear) |
| `CMSG_GUILD_SET_PUBLIC_NOTE` | `0x234` | name, note |
| `CMSG_GUILD_SET_OFFICER_NOTE` | `0x235` | name, note |

### Ranks

#### `CMSG_GUILD_RANK` (`0x231`)

rankId uint32, rights uint32 (server masks `& 0xFF` to uint16 for chat bits), rankName string, MoneyPerDay uint32, then **6 ×** (BankRights uint32, BankSlotPerDay uint32).

`CMSG_GUILD_ADD_RANK` (`0x232`): rankName. `CMSG_GUILD_DEL_RANK` (`0x233`): empty.

Rights (include `0x40` base): GCHATLISTEN `0x41`, GCHATSPEAK `0x42`, OFFCHATLISTEN `0x44`, OFFCHATSPEAK `0x48`, INVITE `0x50`, REMOVE `0x60`, PROMOTE `0xC0`, DEMOTE `0x140`, SETMOTD `0x1040`, EPNOTE `0x2040`, VIEWOFFNOTE `0x4040`, EOFFNOTE `0x8040`, MODIFY_GUILD_INFO `0x10040`, WITHDRAW_GOLD_LOCK `0x20000`, WITHDRAW_REPAIR `0x40000`, WITHDRAW_GOLD `0x80000`, ALL `0xDF1FF`.

Bank: VIEW `0x01`, PUT_ITEM `0x02`, UPDATE_TEXT `0x04`, DEPOSIT `0x03`, FULL `0xFF`.

### Emblem / event log

#### `MSG_SAVE_GUILD_EMBLEM` (`0x1F1`)

C2S: vendor guid **raw**, five uint32 emblem fields. Cost **10 gold**. S2C: uint32 result (`GuildEmblem` 0 success … 5 invalid vendor).

#### `MSG_GUILD_EVENT_LOG_QUERY` (`0x3FE`)

C2S empty. S2C: count uint8; per entry: EventType uint8, Player1 **raw**; if not JOIN/LEAVE: Player2 **raw**; if PROMOTE/DEMOTE: NewRank uint8; TimeDiff uint32 (`now − stamp`). Types: invite=1, join=2, promote=3, demote=4, uninvite=5, leave=6.

### Guild bank leftover

#### `CMSG_GUILD_BANK_BUY_TAB` (`0x3E9`)

go **raw**, TabId uint8. Cost `GetGuildBankTabPrice(TabId) × GOLD`.

#### `CMSG_GUILD_BANK_UPDATE_TAB` (`0x3EA`)

go, TabId, Name string, IconIndex string.

#### `MSG_GUILD_BANK_LOG_QUERY` (`0x3ED`)

C2S: TabId uint8 (`6` = money log). S2C money: TabId, count; per: EventType, player **raw**, ItemOrMoney uint32, TimeDiff. S2C item: TabId, count; per: EventType, player, itemEntry, stack uint8; if MOVE: DestTabId uint8; TimeDiff. EventType: deposit item=1, withdraw item=2, move=3, deposit money=4, withdraw money=5, repair=6, move2=7.

#### `MSG_GUILD_BANK_MONEY_WITHDRAWN` (`0x3FD`)

C2S empty. S2C: withdraw remaining uint32.

#### `MSG_GUILD_PERMISSIONS` (`0x3FC`)

C2S empty. S2C: rankId, rights, moneyWithdrawRem, purchasedTabs uint8, then **always 6 ×** (tabRights, slotWithdrawRem).

#### `MSG_QUERY_GUILD_BANK_TEXT` (`0x409`) / `CMSG_SET_GUILD_BANK_TEXT` (`0x40A`)

TabId uint8, Text string. (`CMSG_GUILD_BANK_NOTE` is **not** in this tree.)

## Petition leftover

#### `CMSG_PETITION_SHOWLIST` (`0x1BB`)

NPC **raw**. `SMSG_PETITION_SHOWLIST` (`0x1BC`): npc, count uint8; per: index, entry, displayId, cost, unk, requiredSigns (uint32 × 6). Tabard: count=1, entry **5863**, display **16161**, cost **1000**, signs **9**. Arena NPC: count=3, entries **23560/23561/23562**, costs **800000 / 1200000 / 2000000**, signs 2/3/5.

#### `CMSG_PETITION_SHOW_SIGNATURES` (`0x1BE`)

Petition **raw**. `SMSG_PETITION_SHOW_SIGNATURES` (`0x1BF`): petition, owner, petitionLow uint32, signs uint8; per sign: signer **raw**, unk uint32 0.

#### `MSG_PETITION_DECLINE` (`0x1C2`)

C2S petition **raw**. S2C to owner: decliner **raw**.

#### `MSG_PETITION_RENAME` (`0x2C1`)

C2S: petition, newName. S2C: same.

#### `CMSG_PETITION_QUERY` (`0x1C6`)

guildguid uint32 (petition low), petition **raw**. `SMSG_PETITION_QUERY_RESPONSE` (`0x1C7`): petitionLow, owner, name, unk uint8 0; if type==9: `9,9,0` else `(type-1),(type-1),type`; then padding uint32/uint16 zeros; last uint32 **0** guild / **1** arena.

## Source

- `mangos-tbc/src/game/Guilds/GuildHandler.cpp`
- `mangos-tbc/src/game/Guilds/Guild.cpp` (`BroadcastEvent`, `Roster`, `DisplayGuildBank*`)
- `mangos-tbc/src/game/Guilds/Guild.h`
- `mangos-tbc/src/game/Entities/PetitionsHandler.cpp`
