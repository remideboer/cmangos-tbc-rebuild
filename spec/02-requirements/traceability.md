# Traceability

User story → requirements → spec files → CMaNGOS sources. Results in the real client: [client-e2e/testrapport.md](../07-rebuild/client-e2e/testrapport.md).

| Story | Requirements | Spec | Source |
|-------|--------------|------|--------|
| US-001 | FR-AUTH-001–008, FR-AUTH-012, NFR-001, NFR-005, NFR-015 | [03-protocol/auth-srp6.md](../03-protocol/auth-srp6.md) | `AuthSocket.cpp`, `SRP6.cpp` |
| US-002 | FR-AUTH-009–010, NFR-003 | [03-protocol/packets/auth.md](../03-protocol/packets/auth.md) | `AuthSocket::LoadRealmlist` |
| US-003 | FR-AUTH-011 | [03-protocol/auth-srp6.md](../03-protocol/auth-srp6.md) | `_HandleReconnect*` |
| US-010 | FR-CHAR-001, FR-SESS-005 | [03-protocol/packets/character.md](../03-protocol/packets/character.md) | `HandleCharEnumOpcode` |
| US-011 | FR-CHAR-002–003 | [05-domain/session-and-player.md](../05-domain/session-and-player.md) | `HandleCharCreateOpcode`, `playercreateinfo*` |
| US-012 | FR-CHAR-004 | [05-domain/session-and-player.md](../05-domain/session-and-player.md) | `HandleCharDeleteOpcode` |
| US-013 | FR-CHAR-005–006, FR-WLD-004–005, NFR-006 | [06-uml/seq-enter-world.md](../06-uml/seq-enter-world.md) | `HandlePlayerLoginOpcode` |
| US-014 | FR-CHAR-007–008, FR-PER-001 | [05-domain/player-persistence.md](../05-domain/player-persistence.md), [packets/logout.md](../03-protocol/packets/logout.md) | logout/save |
| US-020 | FR-MOV-001–005 | [05-domain/movement-and-pathfinding.md](../05-domain/movement-and-pathfinding.md) | `HandleMovementOpcodes` |
| US-021 | FR-SOC-001 | [05-domain/social-and-economy.md](../05-domain/social-and-economy.md), [packets/chat.md](../03-protocol/packets/chat.md) | `HandleMessagechatOpcode` (say/yell/whisper + party/raid/guild recipients) |
| (slice 9) | FR-SOC-002–004, FR-ECO-001–003 | [social-and-economy.md](../05-domain/social-and-economy.md); [group.md](../03-protocol/packets/group.md), [trade.md](../03-protocol/packets/trade.md), [who.md](../03-protocol/packets/who.md), [friends.md](../03-protocol/packets/friends.md), [mail.md](../03-protocol/packets/mail.md), [guild.md](../03-protocol/packets/guild.md), [auction.md](../03-protocol/packets/auction.md) | `GroupHandler`, `TradeHandler`, `MailHandler`, `GuildHandler`, `AuctionHouseHandler`, `SocialMgr` |
| (slice 15) | FR-SOC-003/004, FR-CNT-005, FR-ECO-002 | [loot.md](../03-protocol/packets/loot.md) rolls, [guild.md](../03-protocol/packets/guild.md) roster/bank/charter, [auction.md](../03-protocol/packets/auction.md) search, [group.md](../03-protocol/packets/group.md) raid | `LootMgr` rolls, `Guild.cpp` Roster/bank, `PetitionsHandler`, `BuildListAuctionItems` |
| (slice 10) | FR-INS-001, FR-INS-003, FR-PVP-001 | [instances-and-pvp.md](../05-domain/instances-and-pvp.md); [instance.md](../03-protocol/packets/instance.md), [battleground.md](../03-protocol/packets/battleground.md) | `HandleAreaTriggerOpcode`, `TeleportTo`, `CreateInstance`, `BattleGroundHandler` |
| (slice 16) | FR-PVP-002/003, FR-INS-002, rest of FR-PVP-001 | [battleground.md](../03-protocol/packets/battleground.md) arena+WSG flags, [lfg.md](../03-protocol/packets/lfg.md), [instances-and-pvp.md](../05-domain/instances-and-pvp.md) Hellfire | `HandleBattlemasterJoinArena`, `OutdoorPvPHP`, `LFGHandler`, `BattleGroundWS` |
| (slice 11) | FR-SCR-001–003 | [scripting-plugin-contract.md](../05-domain/scripting-plugin-contract.md), [eventai-catalog.md](../05-domain/eventai-catalog.md), [dbscripts-catalog.md](../05-domain/dbscripts-catalog.md) | `FactorySelector::selectAI`, `CreatureEventAI.cpp`, `Map::ScriptsProcess` |
| US-030 | FR-CMB-001–003 | [05-domain/combat-and-threat.md](../05-domain/combat-and-threat.md) (hit table + threat) | `RollMeleeOutcomeAgainst`, `ThreatManager` |
| (slice 17) | FR-CMB-003/004 | [packets/death.md](../03-protocol/packets/death.md), [combat-and-threat.md](../05-domain/combat-and-threat.md) | `KillPlayer`, `BuildPlayerRepop`, `HandleRepopRequestOpcode`, `Corpse.cpp` |
| (slice 18) | FR-PET-001 | [packets/pet.md](../03-protocol/packets/pet.md), [pets.md](../05-domain/pets.md) | `PetHandler.cpp`, `NPCHandler.cpp` stable, `Totem.cpp`, `EffectSummonPet` |
| (slice 19) | FR-SOC-005 (chat) | [packets/chat.md](../03-protocol/packets/chat.md) channels/emotes/voice stubs | `ChannelHandler.cpp`, `Channel.cpp`, `VoiceChatHandler.cpp` |
| (slice 20) | FR-ECO-004 | [packets/inventory.md](../03-protocol/packets/inventory.md) sell/repair/sockets | `ItemHandler.cpp`, `NPCHandler.cpp` repair, `EffectEnchantItem*` |
| (slice 21) | FR-SOC-003/004 | [guild.md](../03-protocol/packets/guild.md) leftover, [group.md](../03-protocol/packets/group.md) leftover | `GuildHandler.cpp`, `PetitionsHandler.cpp`, `GroupHandler.cpp` |
| (slice 22) | FR-HNR-001, FR-SOC-005 | [honor.md](../05-domain/honor.md), [inspect-duel.md](../03-protocol/packets/inspect-duel.md) | `RewardHonor`, `DuelHandler.cpp`, inspect |
| (slice 23) | FR-PVP-002 | [battleground.md](../03-protocol/packets/battleground.md) arena CRUD + log | `ArenaTeamHandler.cpp`, `BuildPvpLogDataPacket` |
| (slice 24) | FR-PVP-004 | [battleground-av.md](../05-domain/battleground-av.md), [ab](../05-domain/battleground-ab.md), [ey](../05-domain/battleground-ey.md) | `BattleGroundAV/AB/EY.cpp` |
| (slice 25) | FR-PVP-005 | [outdoor-pvp.md](../05-domain/outdoor-pvp.md) | `OutdoorPvPSI/EP/ZM/TF/NA.cpp` |
| (slice 26) | FR-SPL-001–004 | [spell-algorithms.md](../05-domain/spell-algorithms.md), [spell.md](../03-protocol/packets/spell.md) leftover | `SpellEffects.cpp`, `SpellAuras.cpp`, `SpellHandler.cpp` |
| (slice 27) | FR-MOV-006 | [movement.md](../03-protocol/packets/movement.md) ACKs/transports | `MovementHandler.cpp`, `Transports.cpp`, `TransportMgr.cpp` |
| (slice 28) | FR-INS-002, FR-CNT-004/005 | [quest.md](../03-protocol/packets/quest.md), [loot.md](../03-protocol/packets/loot.md), [misc-player.md](../03-protocol/packets/misc-player.md), [lfg.md](../03-protocol/packets/lfg.md) | QuestHandler, LootHandler, GMTicketHandler, LFGHandler |
| (slice 29) | FR-GM-001 | [gm-commands.md](../05-domain/gm-commands.md) | `Chat.cpp` getCommandTable |
| (slice 30–33) | FR-SCR-004 | [scripts/README.md](../05-domain/scripts/README.md) | ScriptDevAI `scripts/` |
| (slice 34) | FR-SPL-002 | [class-spell-scripts.md](../05-domain/class-spell-scripts.md) | `ClassScripts/*.cpp` |
| US-031 | FR-SPL-001–004 | [spells-and-auras.md](../05-domain/spells-and-auras.md), [spell-effects-catalog.md](../05-domain/spell-effects-catalog.md), [spell-auras-catalog.md](../05-domain/spell-auras-catalog.md) | `Spell.cpp`, `SpellEffects.cpp`, `SpellAuras.cpp` |
| US-032 | FR-CNT-003–004, FR-ECO-004 | [quests-loot-inventory.md](../05-domain/quests-loot-inventory.md); [inventory.md](../03-protocol/packets/inventory.md), [trainer.md](../03-protocol/packets/trainer.md) | `ItemHandler`, `NPCHandler` trainer |
| (slice 14) | FR-MOV-005, FR-WLD-007 | [taxi.md](../03-protocol/packets/taxi.md), [weather.md](../03-protocol/packets/weather.md), [talents.md](../03-protocol/packets/talents.md), [world-loop.md](../05-domain/world-loop.md) | `TaxiHandler`, `Weather.cpp`, `GameEventMgr`, `SkillHandler` |
| US-040 | FR-PER-001–002, NFR-008 | [05-domain/player-persistence.md](../05-domain/player-persistence.md), [04-persistence/](../04-persistence/) | `SaveToDB`, `characters.sql` |
| US-050 | FR-WLD-008, NFR-018, NFR-021 | [01-architecture/deployment.md](../01-architecture/deployment.md) | `Master.cpp` |
| US-051 | FR-AUTH-002, NFR-015 | [04-persistence/tables/account.md](../04-persistence/tables/account.md) | `account` + SRP6 verifier |
| US-060 | FR-GM-001 | [gm-commands.md](../05-domain/gm-commands.md) | `Chat.cpp` `getCommandTable`, Level0–3, `command` SQL |

## Architecture coverage

| Area | Spec |
|------|------|
| C4 | [01-architecture/](../01-architecture/) |
| Tick | [05-domain/world-loop.md](../05-domain/world-loop.md) |
| Player save / crash | [05-domain/player-persistence.md](../05-domain/player-persistence.md) |
| Social / economy | [05-domain/social-and-economy.md](../05-domain/social-and-economy.md) (8606 mapping → slice 9 + 15 packet files) |
| Instances / PvP | [05-domain/instances-and-pvp.md](../05-domain/instances-and-pvp.md) (RFC bind, WSG queue+flags, arena, Hellfire outdoor, TBC LFG) |
| Protocol catalog | [03-protocol/opcodes.yaml](../03-protocol/opcodes.yaml) |
| Script plugins | [scripting-plugin-contract.md](../05-domain/scripting-plugin-contract.md) (interpreter); [eventai-catalog.md](../05-domain/eventai-catalog.md), [dbscripts-catalog.md](../05-domain/dbscripts-catalog.md) (ids). FR-SCR-001–003. |
