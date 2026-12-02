# Source map

CMaNGOS paths → spec sections. Use this when a rebuild needs the C++ truth.

Paths are relative to `mangos-tbc/` unless noted.

## Processes and lifecycle

| Concern | Source | Spec |
|---------|--------|------|
| Auth `main` | `src/realmd/Main.cpp` | [01-architecture/c4-realmd.md](../01-architecture/c4-realmd.md) |
| World `main` | `src/mangosd/Main.cpp` → `Master::Run` | [01-architecture/c4-mangosd.md](../01-architecture/c4-mangosd.md) |
| Orchestration | `src/mangosd/Master.cpp` | [01-architecture/threads-and-lifecycle.md](../01-architecture/threads-and-lifecycle.md) |
| Tick thread | `src/mangosd/WorldRunnable.cpp` | [05-domain/world-loop.md](../05-domain/world-loop.md) |
| `World::Update` | `src/game/World/World.cpp` | [05-domain/world-loop.md](../05-domain/world-loop.md) |
| Deployment / conf | `src/mangosd/mangosd.conf.dist.in`, `src/realmd/realmd.conf.dist.in` | [01-architecture/deployment.md](../01-architecture/deployment.md) |

## Auth protocol

| Concern | Source | Spec |
|---------|--------|------|
| Auth opcodes / results | `src/realmd/AuthCodes.h` | [03-protocol/auth-srp6.md](../03-protocol/auth-srp6.md) |
| Packet structs + handlers | `src/realmd/AuthSocket.cpp` | [03-protocol/packets/auth.md](../03-protocol/packets/auth.md) |
| SRP6 math | `src/shared/Auth/SRP6.cpp` | [03-protocol/auth-srp6.md](../03-protocol/auth-srp6.md) |
| Realm list | `src/realmd/RealmList.cpp`, `AuthSocket::LoadRealmlist` | [03-protocol/packets/auth.md](../03-protocol/packets/auth.md) |

## World protocol

| Concern | Source | Spec |
|---------|--------|------|
| Framing / AuthCrypt apply | `src/game/Server/WorldSocket.cpp` | [03-protocol/world-framing-and-crypt.md](../03-protocol/world-framing-and-crypt.md) |
| AuthCrypt algorithm | `src/game/Server/AuthCrypt.cpp` | [03-protocol/world-framing-and-crypt.md](../03-protocol/world-framing-and-crypt.md) |
| `CMSG_AUTH_SESSION` | `WorldSocket::HandleAuthSession` | [session-handshake.md](../03-protocol/session-handshake.md), [packets/addons.md](../03-protocol/packets/addons.md) |
| Opcode ids | `src/game/Server/Opcodes.h` | [opcodes.yaml](../03-protocol/opcodes.yaml) |
| Dispatch table | `src/game/Server/Opcodes.cpp` | [opcodes.yaml](../03-protocol/opcodes.yaml) |
| Session queue | `src/game/Server/WorldSession.cpp` | [05-domain/session-and-player.md](../05-domain/session-and-player.md) |
| Character save/load | `Player::SaveToDB`, `LoginQueryHolder` (`CharacterHandler.cpp`) | [05-domain/player-persistence.md](../05-domain/player-persistence.md) |
| Crash `online` reset | `Master::clearOnlineAccounts` | [05-domain/player-persistence.md](../05-domain/player-persistence.md), [databases.md](../04-persistence/databases.md) |
| Login burst | `CharacterHandler.cpp`, `Player::SendInitialPackets*` | [packets/login-burst.md](../03-protocol/packets/login-burst.md) |
| Create-self fields | `Player::Create`, `InitDisplayIds`, `InitStatsForLevel`, `ObjectMgr::LoadPlayerInfo` | [packets/create-self.md](../03-protocol/packets/create-self.md) |
| Session leftovers | `MiscHandler.cpp`, `MovementHandler.cpp`, `SocialMgr.cpp` | [packets/session-misc.md](../03-protocol/packets/session-misc.md) |
| Addon blob | `Addons/AddonHandler.cpp` | [packets/addons.md](../03-protocol/packets/addons.md) |
| MovementInfo | `Unit.cpp` Read/Write, `Object.h` flags | [packets/movement.md](../03-protocol/packets/movement.md) |
| Update object | `Object.cpp` Build*Update, `UpdateData.cpp` | [packets/update-object.md](../03-protocol/packets/update-object.md) |
| Update fields | `src/game/Entities/UpdateFields.h` | [update-fields.md](../03-protocol/update-fields.md), [update-fields.yaml](../03-protocol/update-fields.yaml) |
| Queries / time | `QueryHandler.cpp`, `ItemHandler.cpp` | [packets/queries.md](../03-protocol/packets/queries.md) |
| Logout | `MiscHandler.cpp`, `WorldSession::LogoutPlayer` | [packets/logout.md](../03-protocol/packets/logout.md) |
| Chat | `ChatHandler.cpp`, `Chat.cpp` BuildChatPacket | [packets/chat.md](../03-protocol/packets/chat.md) |
| Group | `GroupHandler.cpp`, `Group.cpp` | [packets/group.md](../03-protocol/packets/group.md) |
| Trade | `TradeHandler.cpp` | [packets/trade.md](../03-protocol/packets/trade.md) |
| Who / friends | `MiscHandler.cpp`, `SocialMgr.cpp` | [packets/who.md](../03-protocol/packets/who.md), [packets/friends.md](../03-protocol/packets/friends.md) |
| Mail | `MailHandler.cpp` | [packets/mail.md](../03-protocol/packets/mail.md) |
| Guild | `GuildHandler.cpp`, `Guild.cpp` Roster/bank, `PetitionsHandler.cpp` | [packets/guild.md](../03-protocol/packets/guild.md) |
| Auction | `AuctionHouseHandler.cpp`, `BuildAuctionInfo`, `BuildListAuctionItems` | [packets/auction.md](../03-protocol/packets/auction.md) |
| Instance / far teleport | `MiscHandler.cpp` areatrigger, `Player::TeleportTo`, `MovementHandler.cpp` worldport ack, `MapManager::CreateInstance` | [packets/instance.md](../03-protocol/packets/instance.md) |
| Battleground queue / arena / WSG flags | `BattleGroundHandler.cpp`, `BattleGroundMgr.cpp`, `BattleGroundWS.cpp` | [packets/battleground.md](../03-protocol/packets/battleground.md) |
| TBC LFG | `LFG/LFGHandler.cpp`, `LFGQueue.cpp` | [packets/lfg.md](../03-protocol/packets/lfg.md) |
| Spell wire | `Spell.cpp` SpellCastTargets, SendSpellStart/Go/CastResult | [packets/spell.md](../03-protocol/packets/spell.md) |
| Combat log | `Unit.cpp` SendAttack*, SendSpellNonMelee*, `CombatHandler.cpp` | [packets/combat-log.md](../03-protocol/packets/combat-log.md) |
| Death / corpse | `MiscHandler.cpp` repop/reclaim, `Player.cpp` KillPlayer/BuildPlayerRepop, `Corpse.cpp`, `NPCHandler.cpp` spirit healer | [packets/death.md](../03-protocol/packets/death.md) |
| Pets / stables / totems | `PetHandler.cpp`, `NPCHandler.cpp` stable, `Totem.cpp`, `SpellEffects.cpp` SUMMON_PET | [packets/pet.md](../03-protocol/packets/pet.md), [05-domain/pets.md](../05-domain/pets.md) |
| Gossip | `GossipDef.cpp`, `NPCHandler.cpp` | [packets/gossip.md](../03-protocol/packets/gossip.md) |
| Quests | `QuestHandler.cpp`, `GossipDef.cpp` | [packets/quest.md](../03-protocol/packets/quest.md) |
| Loot | `LootHandler.cpp`, `LootMgr.cpp` | [packets/loot.md](../03-protocol/packets/loot.md) |
| Vendor / item push | `ItemHandler.cpp`, `Player::SendEquipError` | [packets/inventory-gossip-quest.md](../03-protocol/packets/inventory-gossip-quest.md) |
| Item leftover | `ItemHandler.cpp` sell/socket, `NPCHandler.cpp` repair | [packets/inventory.md](../03-protocol/packets/inventory.md) |
| DBC list | `DBCStores.cpp` LoadDBCStores | [dbc-files.md](../03-protocol/dbc-files.md) |
| DBC header / fmt | `DBCFileLoader.cpp`, `DBCfmt.h`, `DBCStructure.h` | [dbc-files.md](../03-protocol/dbc-files.md) |
| Races/classes/chat enums | `SharedDefines.h` | [enums.md](../03-protocol/enums.md) |

## Domain

| Concern | Source | Spec |
|---------|--------|------|
| Entity base | `src/game/Entities/Object.h`, `WorldObject`, `Unit`, `Player`, `Creature` | [05-domain/entities.md](../05-domain/entities.md) |
| GUIDs | `src/game/Entities/ObjectGuid.h` | [05-domain/entities.md](../05-domain/entities.md) |
| Maps / grids | `src/game/Maps/`, `src/game/Grids/`, `GridDefines.h` | [05-domain/maps-grids-visibility.md](../05-domain/maps-grids-visibility.md) |
| Spells | `src/game/Spells/Spell.cpp`, `SpellAuras.cpp`, `SpellEffects.cpp` | [05-domain/spells-and-auras.md](../05-domain/spells-and-auras.md), [spell-effects-catalog.md](../05-domain/spell-effects-catalog.md), [spell-auras-catalog.md](../05-domain/spell-auras-catalog.md), [spell-algorithms.md](../05-domain/spell-algorithms.md) |
| Combat | `Entities/Unit.cpp` (`RollMeleeOutcomeAgainst`), `Combat/ThreatManager.cpp` | [05-domain/combat-and-threat.md](../05-domain/combat-and-threat.md) |
| Honor / arena points | `Player::RewardHonor`, `ArenaTeam::GetPoints` | [05-domain/honor.md](../05-domain/honor.md) |
| Outdoor PvP remaining | `OutdoorPvPSI/EP/ZM/TF/NA.cpp` | [05-domain/outdoor-pvp.md](../05-domain/outdoor-pvp.md) |
| AV / AB / EY | `BattleGroundAV.cpp`, `AB.cpp`, `EY.cpp` | [05-domain/battleground-av.md](../05-domain/battleground-av.md), [battleground-ab.md](../05-domain/battleground-ab.md), [battleground-ey.md](../05-domain/battleground-ey.md) |
| Movement | `src/game/Movement/`, `MotionGenerators/`, `Maps/TaxiHandler.cpp` | [05-domain/movement-and-pathfinding.md](../05-domain/movement-and-pathfinding.md), [packets/taxi.md](../03-protocol/packets/taxi.md) |
| Quests / loot / items | `src/game/Quests/`, `Loot/`, `Entities/ItemHandler.cpp` | [05-domain/quests-loot-inventory.md](../05-domain/quests-loot-inventory.md), [packets/inventory.md](../03-protocol/packets/inventory.md) |
| Player persistence | `Player::SaveToDB`, `LoginQueryHolder`, `Master::clearOnlineAccounts` | [05-domain/player-persistence.md](../05-domain/player-persistence.md) |
| Social / economy | `Chat/`, `Mails/`, `AuctionHouse/`, `Guilds/`, `Groups/`, `Trade/` | [05-domain/social-and-economy.md](../05-domain/social-and-economy.md) |
| GM commands | `Chat.cpp` getCommandTable, Level0–3, TicketCommands | [05-domain/gm-commands.md](../05-domain/gm-commands.md) |
| Instances / PvP | `Maps/MapManager.cpp`, `Map.cpp`, `MapPersistentStateMgr.cpp`, `BattleGround/`, `Arena/`, `OutdoorPvP/` (`OutdoorPvPHP`), `LFG/` | [05-domain/instances-and-pvp.md](../05-domain/instances-and-pvp.md) |
| Scripts | `AI/CreatureAISelector.cpp`, EventAI, dbscripts, `AI/ScriptDevAI/scripts/` | [scripting-plugin-contract.md](../05-domain/scripting-plugin-contract.md), [scripts/README.md](../05-domain/scripts/README.md), [class-spell-scripts.md](../05-domain/class-spell-scripts.md) |
| Shared constants | `src/game/Globals/SharedDefines.h` | many |

## Persistence

| Concern | Source | Spec |
|---------|--------|------|
| Login schema | `sql/base/realmd.sql` | [04-persistence/](../04-persistence/) |
| World schema | `sql/base/mangos.sql` | [04-persistence/](../04-persistence/) |
| Character schema | `sql/base/characters.sql` | [04-persistence/](../04-persistence/), [05-domain/player-persistence.md](../05-domain/player-persistence.md) |
| Logs schema | `sql/base/logs.sql` | [04-persistence/](../04-persistence/) |
| Content install | `tbc-db/InstallFullDB.sh` | [04-persistence/content-vs-schema.md](../04-persistence/content-vs-schema.md) |
| DBC-in-SQL | `sql/base/dbc/` | [04-persistence/content-vs-schema.md](../04-persistence/content-vs-schema.md) |

## Config and version

| Concern | Source |
|---------|--------|
| Version string | `src/shared/revision.h.in` (`VERSION "0.18"`) |
| SQL revision pin | `src/shared/revision_sql.h` |
| CMake options | `cmake/options.cmake` |
| World conf | `src/mangosd/mangosd.conf.dist.in` |
| Auth conf | `src/realmd/realmd.conf.dist.in` |

## Existing CMaNGOS docs (summarized, not copied)

| Doc | Use |
|-----|-----|
| `doc/EventAI.txt` | EventAI event/action ids |
| `doc/script_commands.txt` | dbscripts command ids |
| `doc/scripts docs/` | ScriptDev layout (plugin, not rewrite) |
