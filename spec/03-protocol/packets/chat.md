# Chat packets

## `CMSG_MESSAGECHAT` (`0x095`)

| Field | Type | Notes |
|-------|------|--------|
| type | uint32 | `ChatMsg` — **`CHAT_MSG_SAY = 0x01`**, not 0 |
| lang | uint32 | `LANG_UNIVERSAL = 0`, `LANG_ORCISH = 1`, `LANG_COMMON = 7`, … see [enums.md](../enums.md) |
| targetName | string | **whisper only** (and channel types) |
| message | string | say/yell/emote: immediately after lang |

`HandleMessagechatOpcode` switch:

| type | Extra fields after lang |
|------|-------------------------|
| say / yell / emote | `message` |
| party / raid / raid leader / raid warning / guild / officer | `message` (same as say; no target name). Addon language: raw bytes, not a C-string |
| whisper | `to` (name), then `message` (addon whisper: raw bytes, not a C-string) |
| channel | channel name then message (not required for slice 4) |

Language: player must have the skill or a comprehend-language aura, except addon/`LANG_ADDON` (`0xFFFFFFFF`). GM / two-side config may force universal. Party/raid may use universal if `AllowTwoSide.Interaction.Group`; guild/officer if `AllowTwoSide.Interaction.Guild`.

Say range default **25** yards, yell **300** (`ListenRange.Say` / `Yell`). Same map.

Party/raid/guild do **not** use range. Recipients:

| type | Who receives `SMSG_MESSAGECHAT` |
|------|----------------------------------|
| `CHAT_MSG_PARTY` (`0x02`) | Members of the player's **normal** group (if in a BG raid, `GetOriginalGroup()`), same subgroup |
| `CHAT_MSG_RAID` / leader / warning | Raid members (`BroadcastPacket`) |
| `CHAT_MSG_GUILD` (`0x04`) / officer | Guild members (`Guild::BroadcastToGuild`) |

Not in a group/guild: ignore. Default `SMSG_MESSAGECHAT` layout is the same as say (no channel name).

## `SMSG_MESSAGECHAT` (`0x096`)

`ChatHandler::BuildChatPacket`. GM tag + non-addon language → `SMSG_GM_MESSAGECHAT` instead.

**Default path** (say, yell, whisper, emote, party, …):

| Field | Type |
|-------|------|
| type | uint8 |
| lang | uint32 |
| senderGuid | uint64 |
| extra | uint32 | always `0` (2.1.0+) |
| channelName | string | **only if** type is `CHAT_MSG_CHANNEL` |
| targetGuid | uint64 | whisper target; otherwise often 0 or sender |
| messageLength | uint32 | includes terminating null |
| message | string | |
| tag | uint8 | `ChatTagFlags`: AFK 1, DND 2, GM 4 |
| gmNameLength + gmName | | only on `SMSG_GM_MESSAGECHAT` |

Monster/boss/BG-system layouts insert a name length+string after sender; see `BuildChatPacket` switch. Slice 4 only needs the default path. Party/guild use that same default path.

Whisper: receiver gets `CHAT_MSG_WHISPER`; sender gets `CHAT_MSG_WHISPER_INFORM` (`0x09`).

## Channels

Join/leave/moderation. GUIDs **raw**. Strings null-terminated. Notify type payloads after the shared header (`uint8 type`, `string channel`).

```mermaid
flowchart TB
  join[CMSG_JOIN_CHANNEL]
  notify[SMSG_CHANNEL_NOTIFY]
  list[SMSG_CHANNEL_LIST]
  join --> notify
  join --> list
```

### `CMSG_JOIN_CHANNEL` (`0x097`)

| Field | Type |
|-------|------|
| channelId | uint32 | DBC id for builtins; 0 custom |
| unk1 | uint8 |
| unk2 | uint8 |
| name | string |
| password | string |

Empty name → ignore. Password length > 128 → notify **0x04**. Player with escape sequences in name → **0x1B**. Already member (custom) **0x17**; banned **0x13**; bad password **0x04**. LFG channel: `CONFIG_BOOL_CHANNEL_RESTRICTED_LFG` and player not queued → **0x21**. GuildRecruitment (`flags == 0x38`) while in a guild: silent ignore.

Built-in flags from `ChatChannels.dbc` via `GetChatChannelsEntryFor`: Trade `CHANNEL_FLAG_TRADE`, city-only `CHANNEL_FLAG_CITY`, LFG `CHANNEL_FLAG_LFG`. Zone rename: `Player::UpdateLocalChannels` `snprintf` zone name; skip if DBC flag bit 2 (global / WorldDefense).

### `CMSG_LEAVE_CHANNEL` (`0x098`)

| Field | Type |
|-------|------|
| unk | uint32 |
| name | string |

### `CMSG_CHANNEL_LIST` (`0x09A`) / `CMSG_CHANNEL_DISPLAY_LIST` (`0x3D1`)

Name string. Not a member → notify **0x05**. Display-list sets `display=1` on the S2C.

### `SMSG_CHANNEL_LIST` (`0x09B`)

| Field | Type |
|-------|------|
| display | uint8 | 0 = `/chatinfo`, 1 = roster |
| name | string |
| flags | uint8 |
| count | uint32 |
| members | count × (guid **raw**, uint8 memberFlags) |

SEC_PLAYER omits high-security / invisible players.

### Password / owner / moderation (C2S)

All: `string channel` then optionally `string playerOrPass`. Empty extra after normalize-name fail → ignore.

| Opcode | Hex | Second field |
|--------|-----|----------------|
| `CMSG_CHANNEL_PASSWORD` | `0x09C` | password |
| `CMSG_CHANNEL_SET_OWNER` | `0x09D` | new owner name |
| `CMSG_CHANNEL_OWNER` | `0x09E` | (none) |
| `CMSG_CHANNEL_MODERATOR` | `0x09F` | name |
| `CMSG_CHANNEL_UNMODERATOR` | `0x0A0` | name |
| `CMSG_CHANNEL_MUTE` | `0x0A1` | name |
| `CMSG_CHANNEL_UNMUTE` | `0x0A2` | name |
| `CMSG_CHANNEL_INVITE` | `0x0A3` | name |
| `CMSG_CHANNEL_KICK` | `0x0A4` | name |
| `CMSG_CHANNEL_BAN` | `0x0A5` | name |
| `CMSG_CHANNEL_UNBAN` | `0x0A6` | name |
| `CMSG_CHANNEL_ANNOUNCEMENTS` | `0x0A7` | (none) |
| `CMSG_CHANNEL_MODERATE` | `0x0A8` | (none) |

Invite failures: not member 0x05, not found 0x09, already 0x17, banned 0x1E, wrong faction 0x19.

### `CMSG_GET_CHANNEL_MEMBER_COUNT` (`0x3D3`)

Name. Missing channel → no reply.

### `SMSG_CHANNEL_MEMBER_COUNT` (`0x3D4`)

| Field | Type |
|-------|------|
| name | string |
| flags | uint8 |
| numPlayers | uint32 |

### `CMSG_SET_CHANNEL_WATCH` (`0x3EE`)

Name read; **body commented out** (no-op). `CMSG_CLEAR_CHANNEL_WATCH` (`0x3F2`) is `Handle_NULL`.

### `SMSG_CHANNEL_NOTIFY` (`0x099`)

Header: `uint8 type`, `string channel`. Then:

| type | Name | Extra |
|------|------|-------|
| 0x00 | JOINED | guid **raw** |
| 0x01 | LEFT | guid |
| 0x02 | YOU_JOINED | uint8 flags, uint32 channelId, uint32 index (0) |
| 0x03 | YOU_LEFT | uint32 channelId, uint8 leftOrSuspended (0) |
| 0x04 | WRONG_PASSWORD | — |
| 0x05 | NOT_MEMBER | — |
| 0x06 | NOT_MODERATOR | — |
| 0x07 | PASSWORD_CHANGED | guid |
| 0x08 | OWNER_CHANGED | guid |
| 0x09 | PLAYER_NOT_FOUND | string name |
| 0x0A | NOT_OWNER | — |
| 0x0B | CHANNEL_OWNER | string name |
| 0x0C | MODE_CHANGE | guid, uint8 oldFlags, uint8 newFlags |
| 0x0D / 0x0E | ANNOUNCEMENTS_ON/OFF | guid |
| 0x0F / 0x10 | MODERATION_ON/OFF | guid |
| 0x11 | MUTED | — |
| 0x12 | PLAYER_KICKED | target guid, source guid |
| 0x13 | BANNED | — |
| 0x14 / 0x15 | PLAYER_BANNED / UNBANNED | target, source |
| 0x16 | PLAYER_NOT_BANNED | string |
| 0x17 | PLAYER_ALREADY_MEMBER | guid |
| 0x18 | INVITE | inviter guid |
| 0x19 | INVITE_WRONG_FACTION | — |
| 0x1B | INVALID_NAME | — |
| 0x1C | NOT_MODERATED | — |
| 0x1D | PLAYER_INVITED | string |
| 0x1E | PLAYER_INVITE_BANNED | string |
| 0x1F | THROTTLED | — |
| 0x21 | NOT_IN_LFG | — |

Types 0x1A, 0x20, 0x22, 0x23 have builders in C++ but are **not called** in this tree.

## Emotes

### `CMSG_EMOTE` (`0x102`)

| Field | Type |
|-------|------|
| emote | uint32 |

Dead or `UNIT_FLAG_PREVENT_ANIM` → ignore. Only `EMOTE_ONESHOT_NONE` or `EMOTE_ONESHOT_WAVE` accepted (others ignored).

### `SMSG_EMOTE` (`0x103`)

| Field | Type |
|-------|------|
| emote | uint32 |
| guid | uint64 | **raw** (`Unit::HandleEmoteCommand`) |

### `CMSG_TEXT_EMOTE` (`0x104`)

| Field | Type |
|-------|------|
| textEmote | uint32 | `EmotesText.dbc` |
| emoteNum | uint32 |
| target | uint64 | **raw** |

`CanSpeak` false → notification. Unknown `EmotesText` → ignore.

### `SMSG_TEXT_EMOTE` (`0x105`)

| Field | Type |
|-------|------|
| player | uint64 | **raw** |
| textEmote | uint32 |
| emoteNum | uint32 |
| nameLen | uint32 |
| name | bytes or uint8 0 | localized target name |

## Voice (stubs)

CMaNGOS TBC does **not** run a voice server. Do not invent session/roster payloads.

| Opcode | Hex | Layout in this tree |
|--------|-----|---------------------|
| `CMSG_VOICE_SESSION_ENABLE` | `0x3AF` | skip uint8 voice, uint8 mic |
| `CMSG_SET_ACTIVE_VOICE_CHANNEL` | `0x3D2` | skip uint32, skip C-string |
| `CMSG_CHANNEL_VOICE_ON` | `0x3D5` | no fields parsed |
| `CMSG_CHANNEL_VOICE_OFF` | `0x3D6` | `Handle_NULL` |
| `CMSG_ADD_VOICE_IGNORE` / `DEL` | `0x3DA` / `0x3DB` | `Handle_NULL` |
| `SMSG_AVAILABLE_VOICE_CHANNEL` | `0x3D9` | **never built** |
| `SMSG_VOICE_SESSION_ROSTER_UPDATE` | `0x39E` | **never built** |
| `SMSG_VOICE_SESSION_LEAVE` | `0x39F` | **never built** |
| `SMSG_VOICE_SET_TALKER_MUTED` | `0x3A2` | **never built** |

`Channel::Voice` / `DeVoice` are empty.

Spell-channel (not chat): `MSG_CHANNEL_START` / `UPDATE` use **packed** caster GUID — see [spell.md](spell.md).

## Invariants

- Cross-faction say is blocked in PvP realms except universal language / GM / two-side chat config.
- Mute: `account.mutetime`.
- Empty message: ignore.

## Source

- `mangos-tbc/src/game/Chat/ChatHandler.cpp`
- `mangos-tbc/src/game/Chat/Chat.cpp` (`BuildChatPacket`)
- `mangos-tbc/src/game/Chat/ChannelHandler.cpp`, `Channel.cpp`
- `mangos-tbc/src/game/VoiceChat/VoiceChatHandler.cpp`
