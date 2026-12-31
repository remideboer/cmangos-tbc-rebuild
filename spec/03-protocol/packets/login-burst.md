# Login burst (enter world)

After a successful `CMSG_PLAYER_LOGIN` (`uint64` player guid that belongs to this account), the server loads the character graph then sends a **strict opcode order**. The 2.4.3 client hangs or rubber-bands if this order is wrong or if create-self is missing.

Source: `CharacterHandler.cpp` `HandlePlayerLogin` (~767–885), `Player::SendInitialPacketsBeforeAddToMap`, `Player::SendInitialPacketsAfterAddToMap`.

All integers little-endian. Strings are UTF-8 null-terminated.

Rebuild slice 4: send every packet below with the listed payload. Aura/item duration packets and login spell 836 may be empty/no-op for a fresh character with no buffs.

## Failures (before the burst)

`SMSG_CHARACTER_LOGIN_FAILED` (`0x041`): `uint8` `CharLoginFailReasons`.

| Value | Name |
|-------|------|
| 0x01 | `CHAR_LOGIN_NO_WORLD` |
| 0x02 | `CHAR_LOGIN_DUPLICATE_CHARACTER` |
| 0x03 | `CHAR_LOGIN_NO_INSTANCES` |
| 0x04 | `CHAR_LOGIN_DISABLED` |
| 0x05 | `CHAR_LOGIN_NO_CHARACTER` |
| 0x06 | `CHAR_LOGIN_LOCKED_FOR_TRANSFER` |
| 0x07 | `CHAR_LOGIN_LOCKED_BY_BILLING` |
| 0x08 | `CHAR_LOGIN_FAILED` |

If the guid is already loading, CMaNGOS sends `CHAR_LOGIN_DUPLICATE_CHARACTER` and returns.

## Ordered sequence

### 1. Dungeon difficulty (before verify-world)

`MSG_SET_DUNGEON_DIFFICULTY` (`0x329`), 12 bytes. Sent from `Player::SendDungeonDifficulty(false)` **before** verify-world. C2S (player changes mode) and far-teleport: [instance.md](instance.md).

| Field | Type | Value |
|-------|------|--------|
| difficulty | uint32 | 0 normal, 1 heroic (`characters.dungeon_difficulty` / `GetDifficulty()`) |
| unk | uint32 | `1` |
| inGroup | uint32 | `0` at this call (`false`) |

### 2. `SMSG_LOGIN_VERIFY_WORLD` (`0x236`)

| Field | Type |
|-------|------|
| mapId | uint32 |
| x, y, z, o | float × 4 |

If the player is on a transport, xyz/o are **transport-relative** (`MovementInfo` transport position), not world position.

### 3. `SMSG_ACCOUNT_DATA_TIMES` (`0x209`)

`SendAccountDataTimes`. `NUM_ACCOUNT_DATA_TYPES = 8` consecutive MD5 digests (16 bytes each) = **128 bytes**. Empty blob → 16 zero bytes. Non-empty → MD5 of the stored account-data string.

### 4. `SMSG_FEATURE_SYSTEM_STATUS` (`0x3C8`)

| Field | Type | Value |
|-------|------|--------|
| complaintStatus | uint8 | `2` (enabled, auto-ignore). `0` disabled, `1` enabled without auto-ignore |
| voiceChat | uint8 | `0` |

### 5. `SMSG_EXPECTED_SPAM_RECORDS` (`0x332`)

| Field | Type |
|-------|------|
| count | uint32 |
| records | `count` strings |

Empty list (`count = 0`) is valid.

### 6. `SMSG_MOTD` (`0x33D`)

MOTD from config, split on `@` into lines.

| Field | Type |
|-------|------|
| lineCount | uint32 |
| lines | `lineCount` strings |

### 7. Offline name-query backlog

Any `SMSG_NAME_QUERY_RESPONSE` queued while the session was not `READY` (`SendOfflineNameQueryResponses`). Slice 4: none.

### 8. Optional guild MOTD

If `characters.guildId != 0` and the guild exists: `SMSG_GUILD_EVENT` (`0x092`).

| Field | Type | Value |
|-------|------|--------|
| eventType | uint8 | `GE_MOTD = 0x02` |
| stringCount | uint8 | `1` |
| motd | string | |

Then guild bank tab info (skip for slice 4 if not in a guild). Other members receive `GE_SIGNED_ON`.

### 9. Dead player

If not alive: `SMSG_CORPSE_RECLAIM_DELAY`. Skip for a living starter.

### 10. `SendInitialPacketsBeforeAddToMap`

Sent **before** `Map::Add`.

#### 10a. `SMSG_SET_REST_START` (`0x21E`)

`uint32(0)`.

#### 10b. `SMSG_BINDPOINTUPDATE` (`0x155`)

Homebind from `character_homebind` / create defaults.

| Field | Type |
|-------|------|
| x, y, z | float |
| mapId | uint32 |
| areaId | uint32 |

#### 10c. `SMSG_TUTORIAL_FLAGS` (`0x0FD`)

Eight `uint32` from `character_tutorial` (`tut0`…`tut7`). New account: eight zeros.

(CMaNGOS also sends this once at session create / character screen.)

#### 10d. `SMSG_INSTANCE_DIFFICULTY` (`0x33B`)

| Field | Type |
|-------|------|
| difficulty | uint32 | map difficulty |
| unk | uint32 | `0` |

#### 10e. `SMSG_INITIAL_SPELLS` (`0x12A`)

| Field | Type |
|-------|------|
| unk | uint8 | `0` |
| spellCount | uint16 | |
| spells | `spellCount` × (`uint16 spellId`, `uint16 0`) | active, non-disabled, not `PLAYERSPELL_REMOVED` |
| cooldownCount | uint16 | |
| cooldowns | `cooldownCount` entries | |

Per cooldown:

| Field | Type |
|-------|------|
| spellId | uint16 |
| itemId | uint16 |
| category | uint16 |
| spellCooldownMs | uint32 | remaining; permanent CD → `1` |
| categoryCooldownMs | uint32 | remaining; permanent → `value \| 0x80000000` |

Starter: spells from `playercreateinfo_spell`; cooldownCount `0`.

#### 10f. `SMSG_SEND_UNLEARN_SPELLS` (`0x41D`)

| Field | Type |
|-------|------|
| count | uint32 |
| spellIds | `count` × uint32 | superseded ranks the client should unlearn |

Starter: `count = 0`.

#### 10g. `SMSG_ACTION_BUTTONS` (`0x129`)

Always **132** `uint32` (`MAX_ACTION_BUTTONS`). Missing button → `0`.

Packed: `action` in low 24 bits, `ActionButtonType` in high 8 bits (`0` spell, `0x40` macro, `0x80` item). From `playercreateinfo_action` / `character_action`.

The 8606 client copies these buttons to its bars when the own character appears (`005ef060`), and skips a `0` and a spell that is not in `SMSG_INITIAL_SPELLS`. After the character screen the bars are empty, so nothing shows. After **Play** on a companion (`SMSG_NEW_WORLD`, no character screen) the bars still hold the other character. For that entry only, the server sends `0x4FFFFFFF` for each button that the client would skip: a macro that does not exist, which the client draws as empty. The saved button stays as it is.

The client does that copy again after every `SMSG_NEW_WORLD`, from the last list it got. So the server sends the buttons again after `MSG_MOVE_WORLDPORT_ACK`, before the own character (CMaNGOS `HandleMoveWorldportAckOpcode` → `SendInitialPacketsBeforeAddToMap`). Without it, buttons moved since the login go back to their old place on the screen.

#### 10h. `SMSG_INITIALIZE_FACTIONS` (`0x122`)

| Field | Type |
|-------|------|
| count | uint32 | always `0x80` (128) |
| slots | 128 × (`uint8 flags`, `uint32 standing`) | indexed by `ReputationListID` 0–127 |

Absent factions: `flags = 0`, `standing = 0`.

#### 10i. `SMSG_LOGIN_SETTIMESPEED` (`0x042`)

| Field | Type |
|-------|------|
| packedTime | uint32 | `secsToTimeBitFields(gameTime)` |
| gameSpeed | float | `0.01666667f` (1/60) |

`secsToTimeBitFields` (local time of `time_t secs`):

```
((year - 100) << 24) | (month << 20) | ((mday - 1) << 14) | (wday << 11) | (hour << 6) | min
```

`tm_year` is years since 1900, so `year - 100` is years since 2000. `tm_mon` is 0–11. `tm_mday` is 1–31 (stored as day-of-month minus one). Minutes only; seconds are not packed.

### 11. First-login cinematic

If `characters.cinematic == 0`: set it to `1`, then `SMSG_TRIGGER_CINEMATIC` (`0x0FA`) with `uint32` `ChrRaces.CinematicSequence` for the character’s race. Later logins skip this.

### 12. Add to map → create-self

`Map::Add` builds nearby visibility. The owning client **must** receive create-self `SMSG_UPDATE_OBJECT` / `SMSG_COMPRESSED_UPDATE_OBJECT` with `UPDATEFLAG_SELF`. Layout: [update-object.md](update-object.md). Field recipe: [create-self.md](create-self.md).

If the map is locked or `Add` fails, teleport to the map entrance trigger, else homebind (still followed by create-self on the destination).

### 13. Group + social

If grouped: group roster update. Always `SendSocialList` → `SMSG_CONTACT_LIST` even when **count = 0** (flags 0). Layout: [session-misc.md](session-misc.md).

### 14. `SendInitialPacketsAfterAddToMap`

#### 14a. Zone / world states

`UpdateZone` → `SMSG_INIT_WORLD_STATES` (`0x2C2`):

| Field | Type |
|-------|------|
| mapId | uint32 |
| zoneId | uint32 |
| areaId | uint32 |
| stateCount | uint16 |
| states | `stateCount` × (`uint32 stateId`, `uint32 value`) |

Slice 4 (Elwynn / Durotar): at least arena season state `0xC77` plus any zone table values. Empty `stateCount = 0` after the three ids is enough for terrain; UI may miss overlays.

#### 14b. Time sync

`SMSG_TIME_SYNC_REQ` (`0x390`): `uint32 counter` starting at `0`. Next packet after 5 s, then every 10 s. Client replies `CMSG_TIME_SYNC_RESP` — [queries.md](queries.md).

#### 14c. Auras that need a post-map re-apply

Ghost, transform, water walk, feather fall, hover, safe fall, stun, root, fear, fly, mounted flight speed. Fresh character: none.

If immobilized: `SMSG_FORCE_MOVE_ROOT`.

#### 14d. Durations

Aura durations on login, enchantment durations, item durations. Fresh character: omit or send empty handlers.

#### 14e. Login spell

Cast spell **836** (`LOGINEFFECT`) on self (triggered, ignore GCD). Client may show a brief visual. Slice 4 may skip if `Spell`/spell_template is stubbed; official client still enters the world.

#### 14f. Extra aura durations; LFG

If LFG is disabled: empty `SMSG_LFG_DISABLED` (`0x398`).

### 15. Persistence

`characters.online = 1`, `account.active_realm_id = realmId`.

## Immediate client traffic after enter world

The official client then sends (among others):

- `CMSG_NAME_QUERY` for visible players
- `CMSG_TIME_SYNC_RESP`
- `MSG_MOVE_*` heartbeats
- `CMSG_SET_ACTIVE_MOVER`
- `CMSG_ZONEUPDATE`
- `CMSG_UPDATE_ACCOUNT_DATA` / `CMSG_REQUEST_ACCOUNT_DATA`
- `CMSG_NEXT_CINEMATIC_CAMERA` / `CMSG_COMPLETE_CINEMATIC` after a cinematic
- `CMSG_SET_ACTION_BUTTON`, `CMSG_TUTORIAL_FLAG`
- `CMSG_CONTACT_LIST` (resend)
- `CMSG_QUERY_TIME`
- `CMSG_MESSAGECHAT` when the player talks

See [queries.md](queries.md), [movement.md](movement.md), [chat.md](chat.md), [session-misc.md](session-misc.md).

## Source

- `mangos-tbc/src/game/Entities/CharacterHandler.cpp`
- `mangos-tbc/src/game/Entities/Player.cpp` (`SendInitialPacketsBeforeAddToMap`, `SendInitialPacketsAfterAddToMap`, `SendInitialSpells`, `SendInitialActionButtons`, `SendInitWorldStates`)
- `mangos-tbc/src/game/Server/WorldSession.cpp` (`SendAccountDataTimes`, `SendMotd`, `SendTimeSync`)
- `mangos-tbc/src/game/Social/SocialMgr.cpp` (`SendSocialList`)
- `mangos-tbc/src/game/Reputation/ReputationMgr.cpp` (`SendInitialReputations`)
