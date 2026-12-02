# Gossip packets

Talking to an NPC (or GO) menu. GUIDs on this path are **raw uint64**, not packed. Data: `gossip_menu` / `gossip_menu_option`, `npc_text`. Scripts: [dbscripts-catalog.md](../../05-domain/dbscripts-catalog.md).

All integers little-endian. Strings UTF-8 null-terminated.

## `CMSG_GOSSIP_HELLO` (`0x17B`)

| Field | Type |
|-------|------|
| guid | uint64 | creature (or interactable object) |

Server builds a menu and sends `SMSG_GOSSIP_MESSAGE`. Missing NPC / out of range: ignore.

## `SMSG_GOSSIP_MESSAGE` (`0x17D`)

Source: `PlayerMenu::SendGossipMenu`.

| Field | Type |
|-------|------|
| guid | uint64 |
| menuId | uint32 | gossip menu id (TBC 2.4.0+) |
| titleTextId | uint32 | `npc_text` / `SMSG_NPC_TEXT_UPDATE` id |
| gossipItemCount | uint32 | max 0x20 |
| items | gossipItemCount × (see below) |
| questItemCount | uint32 | max 0x20 |
| quests | questItemCount × (see below) |

Per gossip option:

| Field | Type |
|-------|------|
| index | uint32 | 0-based; client sends this as `gossipListId` |
| icon | uint8 |
| coded | uint8 | `1` → client prompts for a string |
| boxMoney | uint32 | copper required to confirm |
| message | string | option text |
| boxMessage | string | confirm-box text (empty ok) |

Per quest row:

| Field | Type |
|-------|------|
| questId | uint32 |
| icon | uint32 |
| questLevel | int32 |
| title | string |

## `CMSG_GOSSIP_SELECT_OPTION` (`0x17C`)

| Field | Type |
|-------|------|
| guid | uint64 |
| menuId | uint32 |
| gossipListId | uint32 | option index |
| code | string | **only if** that option was `coded` |

May run `gossip_menu_option` action, dbscript, or ScriptName.

`GOSSIP_OPTION_GOSSIP` (`option_id` **1**) uses `action_menu_id` (`Player::OnGossipSelect`):

| `action_menu_id` | Server action |
|------------------|---------------|
| `> 0` | `PrepareGossipMenu` + `SMSG_GOSSIP_MESSAGE` for that menu |
| `< 0` | `PlayerMenu::CloseGossip` → empty `SMSG_GOSSIP_COMPLETE` |
| `0` | Stay; no extra gossip packet |

If `action_poi_id` is set, `SMSG_GOSSIP_POI` is sent first (`PlayerMenu::SendPointOfInterest`). Missing `points_of_interest` row: log and send nothing.

`gossip_menu_option.condition_id` **!= 0**: omit the option (`Player::PrepareGossipMenu` skip when unsatisfied). v1 does not interpret `conditions`; any nonzero id is treated as unsatisfied (same crude skip as `gossip_menu` load).

Reply with a new `SMSG_GOSSIP_MESSAGE` or `SMSG_GOSSIP_COMPLETE`.

## `SMSG_GOSSIP_POI` (`0x224`)

Source: `PlayerMenu::SendPointOfInterest`. GUIDs: none.

| Field | Type |
|-------|------|
| flags | uint32 | `points_of_interest.flags` |
| x | float | `points_of_interest.x` |
| y | float | `points_of_interest.y` |
| icon | uint32 | `points_of_interest.icon` |
| data | uint32 | `points_of_interest.data` |
| icon_name | string | `points_of_interest.icon_name` (null-terminated) |

`locales_points_of_interest` overlay is not required for v1 (CMaNGOS uses session locale when present).

## `SMSG_GOSSIP_COMPLETE` (`0x17E`)

Empty body. Closes the gossip UI.

## `CMSG_NPC_TEXT_QUERY` (`0x17F`) / `SMSG_NPC_TEXT_UPDATE` (`0x180`)

CMSG: `uint32 textID`, `uint64` guid.

SMSG: `uint32 textID`, then **8** options (`MAX_GOSSIP_TEXT_OPTIONS`):

| Field | Type |
|-------|------|
| probability | float |
| text0 | string |
| text1 | string |
| language | uint32 |
| emotes | 3 × (`uint32` delay, `uint32` emote) |

Missing `npc_text`: still send 8 slots (CMaNGOS fills `"Greetings $N"`).

## Source

- `mangos-tbc/src/game/Entities/GossipDef.cpp`
- `mangos-tbc/src/game/Entities/NPCHandler.cpp`
- `mangos-tbc/src/game/Entities/QueryHandler.cpp` (`HandleNpcTextQueryOpcode`)
