# Functional requirements

IDs are stable. Format `FR-<AREA>-<nnn>`.

## Auth

| ID | Requirement |
|----|-------------|
| FR-AUTH-001 | Auth process shall accept TCP connections on the configured port (default 3724). |
| FR-AUTH-002 | Auth process shall implement SRP6 logon for build 8606 using WoW `N`, `g=7`, `k=3`, and interleaved `K` as in `SRP6.cpp`. |
| FR-AUTH-003 | Auth process shall reject unknown accounts with `AUTH_LOGON_FAILED_UNKNOWN_ACCOUNT` without leaking whether the username exists beyond that code (CMaNGOS uses 0x04 for both unknown and some password failures on later steps). |
| FR-AUTH-004 | Auth process shall reject banned accounts (`account_banned.active` and unexpired) with banned vs suspended codes. |
| FR-AUTH-005 | Auth process shall reject banned IPs via `ip_banned`. |
| FR-AUTH-006 | Auth process shall honor IP lock (`account.locked` + `lockedIp`). |
| FR-AUTH-007 | On successful proof, auth process shall persist `sessionkey` (`K` as hex), OS, platform, locale, and a logon row. |
| FR-AUTH-008 | Auth process shall send M2 only after M1 verifies. |
| FR-AUTH-009 | Auth process shall return a realm list for 8606 including lock flag, realm flags, address, population, character counts. |
| FR-AUTH-010 | Auth process shall omit or mark offline realms the account is not allowed to see (`allowedSecurityLevel`). |
| FR-AUTH-011 | Auth process shall support reconnect challenge/proof using stored `K` (session resume). |
| FR-AUTH-012 | Optional TOTP: if `account.token` is set and build ≥ 8606, set authenticator security flag. |

## World session

| ID | Requirement |
|----|-------------|
| FR-SESS-001 | On TCP accept, world process shall send `SMSG_AUTH_CHALLENGE` with a 32-bit seed **unencrypted**. |
| FR-SESS-002 | World process shall accept `CMSG_AUTH_SESSION` before AuthCrypt is initialized. |
| FR-SESS-003 | World process shall refuse client builds other than 8606 (`AUTH_VERSION_MISMATCH`). |
| FR-SESS-004 | World process shall load `K` from `account.sessionkey` and verify SHA1(account\|0\|clientSeed\|serverSeed\|K). |
| FR-SESS-005 | On success, world process shall init AuthCrypt from `K` and send `SMSG_AUTH_RESPONSE` with `AUTH_OK` (or queue) and expansion byte. |
| FR-SESS-006 | World process shall reject banned accounts/IPs at session auth (`AUTH_BANNED`). |
| FR-SESS-007 | World process shall enqueue the session onto the tick thread; it shall not insert into the session map from the network thread without synchronization. |
| FR-SESS-008 | `CMSG_PING` shall be answered with `SMSG_PONG` on the network path; overspeed pings may kick (`MaxOverspeedPings`). |

## Characters

| ID | Requirement |
|----|-------------|
| FR-CHAR-001 | Authenticated sessions shall enumerate characters for that account (`CMSG_CHAR_ENUM`). |
| FR-CHAR-002 | Character create shall enforce race/class combinations, name rules, per-account limits, and expansion (Draenei/Blood Elf need expansion 1). |
| FR-CHAR-003 | Character create shall apply `playercreateinfo*` (spells, items, skills, start location). |
| FR-CHAR-004 | Character delete shall respect guild leader / arena captain failures. |
| FR-CHAR-005 | Login shall load the full character graph (stats, inventory, spells, cooldowns, quests, auras, social, homebind). |
| FR-CHAR-006 | Login shall place the player on the correct map/instance and send enter-world packets (verify, account data, spells, action buttons, etc.). |
| FR-CHAR-007 | Logout shall save the character and remove it from the map. |
| FR-CHAR-008 | Periodic save shall persist dirty characters without requiring logout. |

## World simulation

| ID | Requirement |
|----|-------------|
| FR-WLD-001 | A dedicated loop shall call world update with `diff` in milliseconds, targeting 50 ms. |
| FR-WLD-002 | Sessions shall be updated each tick (packet drain, timeouts). |
| FR-WLD-003 | All active maps shall be updated each tick. |
| FR-WLD-004 | Grids shall load when a player (or active object) approaches and unload when idle if configured. |
| FR-WLD-005 | Visibility shall create/update/destroy objects for each player according to distance and map type. |
| FR-WLD-006 | Instance maps shall be unique per bind/group as specified in instance domain. |
| FR-WLD-007 | Game time, weather, and game events shall advance. |
| FR-WLD-008 | Realm shall be marked online at start and offline at stop. |

## Movement

| ID | Requirement |
|----|-------------|
| FR-MOV-001 | World process shall accept movement `MSG_MOVE_*` packets and update player position/orientation. |
| FR-MOV-002 | Server shall broadcast movement to nearby players. |
| FR-MOV-003 | Teleports shall use force-move / worldport ack handshake (`MSG_MOVE_WORLDPORT_ACK`). |
| FR-MOV-004 | NPC movement shall use splines; pathfinding shall use mmaps when enabled. |
| FR-MOV-005 | Falling, swimming, taxi, and transport movement shall update position consistently with client animation. |
| FR-MOV-006 | Transports, mounts, and `CMSG_FORCE_*_ACK` shall match 8606 packed-GUID ACK layouts. |

## Combat and spells

| ID | Requirement |
|----|-------------|
| FR-CMB-001 | Auto-attack shall swing on weapon speed, apply damage, threat, and combat log. |
| FR-CMB-002 | Units shall enter/leave combat and evade according to leash/timeout. |
| FR-CMB-003 | Death shall trigger loot, durability, corpse, and release spirit rules. |
| FR-CMB-004 | Player ghost, corpse reclaim, spirit healer, and resurrect-request shall match 8606 packets. |
| FR-SPL-001 | Spell cast shall validate range, facing, resources, GCD, cooldowns, immunities, and targeting. |
| FR-SPL-002 | Spell effects and auras shall execute according to DBC + `spell_*` tables. |
| FR-SPL-003 | Auras shall tick, stack, and dispel per stacking rules. |
| FR-SPL-004 | Procs shall fire from `spell_proc_event` / aura procs. |

## Pets

| ID | Requirement |
|----|-------------|
| FR-PET-001 | Hunter pets, warlock summons, stables, action bars, and totems shall match 8606 packets and `character_pet`. |

## Content

| ID | Requirement |
|----|-------------|
| FR-CNT-001 | World process shall load creature/GO/item/quest templates from the world database. |
| FR-CNT-002 | Spawns shall appear when their grid loads; pools and spawn groups shall be honored. |
| FR-CNT-003 | Gossip, vendors, trainers, and flight masters shall use NPC flags + menus. |
| FR-CNT-004 | Quests shall accept, update objectives, and complete with rewards. |
| FR-CNT-005 | Loot shall roll from loot templates with group loot methods. |

## Social and economy

| ID | Requirement |
|----|-------------|
| FR-SOC-001 | Say/yell/whisper/party/guild/channel chat shall route to eligible recipients. |
| FR-SOC-002 | Friends and ignore lists shall persist. |
| FR-SOC-003 | Groups (party/raid) shall invite, loot method, ready check, and instance bind. |
| FR-SOC-004 | Guilds shall roster, ranks, motd, bank (TBC), and charter. |
| FR-SOC-005 | Channels, emotes, inspect, and duels shall match 8606 packets. |
| FR-ECO-001 | Mail shall send, attach items/gold, expire, and return. |
| FR-ECO-002 | Auction house shall list, bid, buyout, expire. |
| FR-ECO-003 | Trade window shall exchange items/gold with confirmation. |
| FR-ECO-004 | Vendors, repair, bank, and guild bank shall move items with money checks. |
| FR-HNR-001 | Honor and arena points shall accrue, cap, and day-roll per TBC currency fields. |

## PvP and instances

| ID | Requirement |
|----|-------------|
| FR-PVP-001 | Battleground queues shall form matches and teleport into BG maps. |
| FR-PVP-002 | Arena teams and queues shall operate at TBC brackets. |
| FR-PVP-003 | Outdoor PvP (e.g. Hellfire, Zangarmarsh) shall use world states. |
| FR-PVP-004 | AV, AB, and EY objectives shall match CMaNGOS node graphs and win conditions. |
| FR-PVP-005 | Outdoor PvP SI, EP, ZM, TF, and NA shall match capture GOs and world states. |
| FR-INS-001 | Dungeon/raid binds, resets, heroic difficulty, and lockouts shall persist. |
| FR-INS-002 | LFG (TBC looking-for-group, not later LFD) shall list and match per `LFG/` behavior. |
| FR-INS-003 | **Custom (Rémi, 2026-12-25).** No dungeon or raid, normal or heroic, shall refuse a player for their level or for not being in a raid group. Players judge for themselves whether they survive; the only limit is the strength of the enemies. Keys, attunement quests, the hourly cap and binds are other rules and do not change. |

## Scripting

| ID | Requirement |
|----|-------------|
| FR-SCR-001 | Creatures with `AIName=EventAI` shall run `creature_ai_scripts`. |
| FR-SCR-002 | `dbscripts_on_*` shall execute command lists on triggers. |
| FR-SCR-003 | Non-empty `ScriptName` shall resolve to a registered plugin; missing scripts shall log, not crash. |
| FR-SCR-004 | ScriptDevAI boss and instance fights shall be implementable from `spec/05-domain/scripts/`. |
| FR-GM-001 | GM `.` / `!` commands shall match `Chat.cpp` `getCommandTable` (except anticheat/ahbot). |

## Persistence integrity

| ID | Requirement |
|----|-------------|
| FR-PER-001 | Character save shall be transactional per character where CMaNGOS uses transactions. |
| FR-PER-002 | Item ownership shall exist in `item_instance` + bag slots; no orphan equipped items after save. |
| FR-PER-003 | Logs database may be empty but the connection shall succeed if configured. |
