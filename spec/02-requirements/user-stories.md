# User stories

Format: `US-<nnn>`. Acceptance is client-observable unless noted. Traceability is in [traceability.md](traceability.md).

## Auth and realm

### US-001 Account logon
As a **player**, I log in with username and password so I can see realms.

**Acceptance**
- 2.4.3 client completes challenge/proof without “unable to connect”.
- Wrong password does not yield a realm list.
- Banned account shows Ban/Suspended UI.

### US-002 Realm select
As a **player**, I see my realm and character count and connect to the world.

**Acceptance**
- Realm name, address, and online state match `realmlist`.
- Selecting the realm opens a world TCP connection to `address:port`.

### US-003 Reconnect
As a **player**, I can reconnect without typing the password if the client still has `K`.

**Acceptance**
- Reconnect challenge/proof succeeds while `sessionkey` is valid.

## Character

### US-010 Character list
As a **player**, I see my characters with race, class, level, and equipment preview.

**Acceptance**
- Empty account shows empty list, not an error.
- Created characters survive world restart.

### US-011 Create character
As a **player**, I create a TBC-legal character in a starting zone.

**Acceptance**
- Duplicate name → `CHAR_CREATE_NAME_IN_USE`.
- Blood Elf / Draenei require account expansion 1.
- Character appears at `playercreateinfo` coordinates.

### US-012 Delete character
As a **player**, I delete a character I own.

**Acceptance**
- Guild leader delete fails with the CMaNGOS error code.
- Deleted character disappears from enum.

### US-013 Enter world
As a **player**, I click Enter World and control my avatar.

**Acceptance**
- Client receives login sequence and renders the map.
- Nearby NPCs/objects appear.
- Chat box works.

### US-014 Logout
As a **player**, I camp out and my position is saved.

**Acceptance**
- Relogin spawns at logout position (or hearth/ghost rules if dead).

## Movement and social

### US-020 Move
As a **player**, I run, jump, and turn, and others see me move.

**Acceptance**
- Second client in range sees the first player’s movement.
- Falling through the world does not occur on extracted vmaps for starting zones (Elwynn / Durotar).

### US-021 Chat
As a **player**, I `/say` and nearby players receive the text.

**Acceptance**
- Same-map, in-range players get `SMSG_MESSAGECHAT`.
- Whisper delivers to online target.

## Combat and spells

### US-030 Auto-attack
As a **player**, I attack a hostile mob and it dies.

**Acceptance**
- Combat log shows damage.
- Mob health update fields decrease.
- Corpse becomes lootable per creature loot template.

### US-031 Cast a spell
As a **player**, I cast a learned spell (e.g. Fireball) at a valid target.

**Acceptance**
- Insufficient mana fails with the client error packet.
- Successful cast spends resources and applies damage or aura.

### US-032 Quest
As a **player**, I accept a starter quest, complete an objective, and turn it in.

**Acceptance**
- Quest log updates (`PLAYER_QUEST_LOG_*` / quest packets).
- Reward item or gold is granted.

## Persistence

### US-040 Survive restart
As a **player**, my gear, gold, and quests remain after `mangosd` restart.

**Acceptance**
- `characters`, `character_inventory`, `item_instance`, `character_queststatus` match pre-restart state.

## Operator

### US-050 Bring realm online
As an **operator**, I start MySQL, auth, then world, and players can log in.

**Acceptance**
- `realmlist.realmflags` offline bit is clear while world runs.
- Stopping world sets the offline bit.

### US-051 Create account
As an **operator**, I insert an `account` row with `v`/`s` (or a helper tool) and the player can log in.

**Acceptance**
- Username is stored unique; SRP verifier matches password used by the client.

## GM

### US-060 GM command
As a **GM**, I use `.appear` / `.die` style commands from the CMaNGOS command table.

**Acceptance**
- Security level gates commands (`command` table + gmlevel).
- Effects are visible to the GM client.

*(Full command table: [gm-commands.md](../05-domain/gm-commands.md). Security from C++ defaults overlaid by SQL `command`.)*
