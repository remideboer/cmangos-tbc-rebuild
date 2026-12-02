# Quest packets

Starter-quest path. GUIDs are **raw uint64**. Templates: [quest_template.md](../../04-persistence/tables/quest_template.md). Gossip can also list quests: [gossip.md](gossip.md).

Constants (`QuestDef.h`): log size **25**, `QUEST_OBJECTIVES_COUNT = 4`, `QUEST_REWARDS_COUNT = 4`, `QUEST_REWARD_CHOICES_COUNT = 6`.

All integers little-endian. Strings UTF-8 null-terminated.

## Hello and list

### `CMSG_QUESTGIVER_HELLO` (`0x184`)

| Field | Type |
|-------|------|
| guid | uint64 | NPC |

Often the same interaction as gossip hello; CMaNGOS prepares gossip (quests appear in `SMSG_GOSSIP_MESSAGE`) or sends the quest list.

### `SMSG_QUESTGIVER_QUEST_LIST` (`0x185`)

| Field | Type |
|-------|------|
| guid | uint64 |
| title | string | NPC greeting |
| emoteDelay | uint32 |
| emote | uint32 |
| count | uint8 |
| quests | count × (`uint32` questId, `uint32` icon, `int32` level, string title) |

## Details and accept

### `CMSG_QUESTGIVER_QUERY_QUEST` (`0x186`)

| Field | Type |
|-------|------|
| guid | uint64 |
| quest | uint32 |

Reply `SMSG_QUESTGIVER_QUEST_DETAILS` if the object offers or is involved in that quest.

### `SMSG_QUESTGIVER_QUEST_DETAILS` (`0x188`)

Source: `PlayerMenu::SendQuestGiverQuestDetails`.

| Field | Type |
|-------|------|
| guid | uint64 |
| questId | uint32 |
| title, details, objectives | string × 3 |
| activateAccept | uint32 | `1` / `0` |
| suggestedPlayers | uint32 |

If `QUEST_FLAGS_HIDDEN_REWARDS`: three `uint32` zeros (choice count, item count, money). Else:

| Field | Type |
|-------|------|
| choiceCount | uint32 | then choiceCount × (`uint32` itemId, count, displayId) — skip zero item ids |
| rewItemCount | uint32 | then rewItemCount × (itemId, count, displayId) |
| money | uint32 |

Then always:

| Field | Type |
|-------|------|
| honor×10 | uint32 | client expects honorable-kill honor × **10** |
| rewSpell | uint32 | icon spell |
| rewSpellCast | uint32 | actually cast |
| charTitleBitIndex | uint32 |
| detailsEmoteCount | uint32 |
| emotes | count × (`uint32` emote, `uint32` delayMs) |

### `CMSG_QUESTGIVER_ACCEPT_QUEST` (`0x189`)

| Field | Type |
|-------|------|
| guid | uint64 |
| quest | uint32 |

Adds a log slot and mirrors `PLAYER_QUEST_LOG_*`. Gossip closes.

## Complete and reward

### `CMSG_QUESTGIVER_COMPLETE_QUEST` (`0x18A`)

| Field | Type |
|-------|------|
| guid | uint64 |
| quest | uint32 |

### `CMSG_QUESTGIVER_CHOOSE_REWARD` (`0x18E`)

| Field | Type |
|-------|------|
| guid | uint64 |
| quest | uint32 |
| reward | uint32 | choice index, must be `< 6` |

Offer/request-items packets exist (`SMSG_QUESTGIVER_REQUEST_ITEMS` / `OFFER_REWARD`) — implement from handlers when the starter quest has item turn-in; many starters complete from details.

## Kill credit

### `SMSG_QUESTUPDATE_ADD_KILL` (`0x199`)

| Field | Type |
|-------|------|
| questId | uint32 |
| entry | uint32 | creature id, or for GO `(-id) \| 0x80000000` |
| currentCount | uint32 |
| requiredCount | uint32 |
| guid | uint64 | killed unit / used GO |

Also patch the matching `PLAYER_QUEST_LOG` counts byte. Packets and fields must stay consistent.

## Query

### `CMSG_QUEST_QUERY` (`0x05C`)

| Field | Type |
|-------|------|
| quest | uint32 |

### `SMSG_QUEST_QUERY_RESPONSE` (`0x05D`)

Field order from `HandleQuestQueryOpcode`. Hidden-rewards zeros money and all item id/count slots.

| Block | Contents |
|-------|----------|
| ids | questId, method (`0` auto-complete, `2` normal), level (int32), zoneOrSort, type, suggestedPlayers |
| rep | repObjectiveFaction, repObjectiveValue, opposite faction `0`, opposite value `0` |
| chain | nextQuestInChain |
| money | RewOrReqMoney or `0` if hidden; RewMoneyMaxLevel; RewSpell; RewSpellCast |
| misc | honor ( **not** ×10 here ), SrcItemId, QuestFlags, CharTitleId |
| rewards | 4 × (itemId, count); 6 × (choiceItemId, count) — zeros if hidden |
| point | pointMapId, X, Y, Opt |
| text | Title, Objectives, Details, EndText |
| objectives | 4 × (creatureOrGOId, count, itemId, itemCount) — GO ids as `id \| 0x80000000` |
| objectiveText | 4 strings |

## `PLAYER_QUEST_LOG_*`

25 slots × 4 uint32 fields starting at `PLAYER_QUEST_LOG_1_1`:

| Offset | Name | Use |
|--------|------|-----|
| 0 | QUEST_ID | quest id |
| 1 | QUEST_STATE | `COMPLETE = 0x1`, `FAIL = 0x2` |
| 2 | QUEST_COUNTS | **bytes**: four kill/cast counters |
| 3 | QUEST_TIME | timer |

## Autolaunch / status / abandon / share

### `CMSG_QUESTGIVER_QUEST_AUTOLAUNCH` (`0x187`)

Empty; handler no-op.

### `CMSG_QUESTGIVER_STATUS_QUERY` (`0x182`)

guid **raw**. `SMSG_QUESTGIVER_STATUS` (`0x183`): guid, uint8 status (`NONE=0` … `REWARD=8`).

### `CMSG_QUESTGIVER_STATUS_MULTIPLE_QUERY` (`0x416`)

Empty (recv ignored). `SMSG_QUESTGIVER_STATUS_MULTIPLE` (`0x417`): count uint32; ×N (guid **raw**, uint8 status).

### `CMSG_QUESTLOG_SWAP_QUEST` (`0x193`)

slot1, slot2 uint8; both `< 25`; equal → ignore.

### `CMSG_QUESTLOG_REMOVE_QUEST` (`0x194`)

slot uint8 `< 25`; abandon.

### `CMSG_PUSHQUESTTOPARTY` (`0x19D`)

questId uint32. `CanShareQuest`; members within **10** yd. `MSG_QUEST_PUSH_RESULT` (`0x276`): guid **raw**, uint8 msg 0–8.

### Party-accept confirm

`SMSG_QUEST_CONFIRM_ACCEPT` (`0x19C`): questId, title, sharer guid **raw**. `CMSG_QUEST_CONFIRM_ACCEPT` (`0x19B`): questId. Requires `QUEST_FLAGS_PARTY_ACCEPT` and divider player in group.

## Source

- `mangos-tbc/src/game/Quests/QuestHandler.cpp`
- `mangos-tbc/src/game/Entities/GossipDef.cpp` (`SendQuestGiverQuestList`, `SendQuestGiverQuestDetails`)
- `mangos-tbc/src/game/Entities/Player.cpp` (`SendQuestUpdateAddKill`)
- `mangos-tbc/src/game/Quests/QuestDef.h`
