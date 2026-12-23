# GM command encyclopedia

Invokable `.` / `!` commands from `Chat.cpp` `getCommandTable`. SQL `command` (world DB) overlays **security** and **help** by name (`SetDataForCommandInTable`). C++ tree is source of truth for handlers. Skip **anticheat** and **ahbot** / playerbot groups (vision-Out).

Prefix: `.` or `!` (same parser). `PlayerCommands` may expose a subset to `SEC_PLAYER`. `GM.LowerSecurity` blocks targeting equal/higher security.

| Value | Name |
|------:|------|
| 0 | `SEC_PLAYER` |
| 1 | `SEC_MODERATOR` |
| 2 | `SEC_GAMEMASTER` |
| 3 | `SEC_ADMINISTRATOR` |
| 4 | `SEC_CONSOLE` (mangosd console only) |

Args: selected target (or name/guid in args) unless the handler is console-only. Exact syntax: SQL `command.help` when present, else `Handle*` in `Level0.cpp` / `Level1.cpp` / `Level2.cpp` / `Level3.cpp` / `debugcmds.cpp` / `TicketCommands.cpp`.

Leaf count in this dump: **519** (nested names like `reload all`).

| Command | Default `SEC_*` | Console | `Handle*` | Effect |
|---------|-----------------|:-------:|-----------|--------|
| `account characters` | `SEC_ADMINISTRATOR` | yes | `HandleAccountCharactersCommand` | Account Characters (see `HandleAccountCharactersCommand`). |
| `account create` | `SEC_CONSOLE` | yes | `HandleAccountCreateCommand` | Account Create (see `HandleAccountCreateCommand`). |
| `account delete` | `SEC_CONSOLE` | yes | `HandleAccountDeleteCommand` | Account Delete (see `HandleAccountDeleteCommand`). |
| `account lock` | `SEC_PLAYER` | yes | `HandleAccountLockCommand` | Account Lock (see `HandleAccountLockCommand`). |
| `account onlinelist` | `SEC_CONSOLE` | yes | `HandleAccountOnlineListCommand` | Account Online List (see `HandleAccountOnlineListCommand`). |
| `account password` | `SEC_PLAYER` | yes | `HandleAccountPasswordCommand` | Account Password (see `HandleAccountPasswordCommand`). |
| `account set addon` | `SEC_ADMINISTRATOR` | yes | `HandleAccountSetAddonCommand` | Account Set Addon (see `HandleAccountSetAddonCommand`). |
| `account set gmlevel` | `SEC_CONSOLE` | yes | `HandleAccountSetGmLevelCommand` | Account Set Gm Level (see `HandleAccountSetGmLevelCommand`). |
| `account set password` | `SEC_CONSOLE` | yes | `HandleAccountSetPasswordCommand` | Account Set Password (see `HandleAccountSetPasswordCommand`). |
| `additem` | `SEC_ADMINISTRATOR` | no | `HandleAddItemCommand` | Add Item (see `HandleAddItemCommand`). |
| `additemset` | `SEC_ADMINISTRATOR` | no | `HandleAddItemSetCommand` | Add Item Set (see `HandleAddItemSetCommand`). |
| `announce` | `SEC_MODERATOR` | yes | `HandleAnnounceCommand` | Announce (see `HandleAnnounceCommand`). |
| `appear` | `SEC_MODERATOR` | no | `HandleGonameCommand` | Goname (see `HandleGonameCommand`). |
| `arena flushpoints` | `SEC_ADMINISTRATOR` | yes | `HandleArenaFlushPointsCommand` | Arena Flush Points (see `HandleArenaFlushPointsCommand`). |
| `arena resetData` | `SEC_ADMINISTRATOR` | yes | `HandleArenaDataReset` | Arena Data Reset (see `HandleArenaDataReset`). |
| `arena sendRewards` | `SEC_ADMINISTRATOR` | yes | `HandleArenaSeasonRewardsCommand` | Arena Season Rewards (see `HandleArenaSeasonRewardsCommand`). |
| `arena teampoints` | `SEC_ADMINISTRATOR` | yes | `HandleArenaTeamPointSet` | Arena Team Point Set (see `HandleArenaTeamPointSet`). |
| `auction alliance` | `SEC_ADMINISTRATOR` | no | `HandleAuctionAllianceCommand` | Auction Alliance (see `HandleAuctionAllianceCommand`). |
| `auction goblin` | `SEC_ADMINISTRATOR` | no | `HandleAuctionGoblinCommand` | Auction Goblin (see `HandleAuctionGoblinCommand`). |
| `auction horde` | `SEC_ADMINISTRATOR` | no | `HandleAuctionHordeCommand` | Auction Horde (see `HandleAuctionHordeCommand`). |
| `auction item` | `SEC_ADMINISTRATOR` | yes | `HandleAuctionItemCommand` | Auction Item (see `HandleAuctionItemCommand`). |
| `aura` | `SEC_ADMINISTRATOR` | no | `HandleAuraCommand` | Aura (see `HandleAuraCommand`). |
| `ban account` | `SEC_ADMINISTRATOR` | yes | `HandleBanAccountCommand` | Ban Account (see `HandleBanAccountCommand`). |
| `ban character` | `SEC_ADMINISTRATOR` | yes | `HandleBanCharacterCommand` | Ban Character (see `HandleBanCharacterCommand`). |
| `ban ip` | `SEC_ADMINISTRATOR` | yes | `HandleBanIPCommand` | Ban I P (see `HandleBanIPCommand`). |
| `ban note` | `SEC_ADMINISTRATOR` | yes | `HandleAddCharacterNoteCommand` | Add Character Note (see `HandleAddCharacterNoteCommand`). |
| `ban warn` | `SEC_ADMINISTRATOR` | yes | `HandleWarnCharacterCommand` | Warn Character (see `HandleWarnCharacterCommand`). |
| `baninfo account` | `SEC_ADMINISTRATOR` | yes | `HandleBanInfoAccountCommand` | Ban Info Account (see `HandleBanInfoAccountCommand`). |
| `baninfo character` | `SEC_ADMINISTRATOR` | yes | `HandleBanInfoCharacterCommand` | Ban Info Character (see `HandleBanInfoCharacterCommand`). |
| `baninfo ip` | `SEC_ADMINISTRATOR` | yes | `HandleBanInfoIPCommand` | Ban Info I P (see `HandleBanInfoIPCommand`). |
| `bank` | `SEC_ADMINISTRATOR` | no | `HandleBankCommand` | Bank (see `HandleBankCommand`). |
| `banlist account` | `SEC_ADMINISTRATOR` | yes | `HandleBanListAccountCommand` | Ban List Account (see `HandleBanListAccountCommand`). |
| `banlist character` | `SEC_ADMINISTRATOR` | yes | `HandleBanListCharacterCommand` | Ban List Character (see `HandleBanListCharacterCommand`). |
| `banlist ip` | `SEC_ADMINISTRATOR` | yes | `HandleBanListIPCommand` | Ban List I P (see `HandleBanListIPCommand`). |
| `bg start` | `SEC_GAMEMASTER` | no | `HandleBattlegroundStartCommand` | Battleground Start (see `HandleBattlegroundStartCommand`). |
| `bg stop` | `SEC_GAMEMASTER` | no | `HandleBattlegroundStopCommand` | Battleground Stop (see `HandleBattlegroundStopCommand`). |
| `cast back` | `SEC_ADMINISTRATOR` | no | `HandleCastBackCommand` | Cast Back (see `HandleCastBackCommand`). |
| `cast dist` | `SEC_ADMINISTRATOR` | no | `HandleCastDistCommand` | Cast Dist (see `HandleCastDistCommand`). |
| `cast self` | `SEC_ADMINISTRATOR` | no | `HandleCastSelfCommand` | Cast Self (see `HandleCastSelfCommand`). |
| `cast target` | `SEC_ADMINISTRATOR` | no | `HandleCastTargetCommand` | Cast Target (see `HandleCastTargetCommand`). |
| `channel list` | `SEC_MODERATOR` | no | `HandleChannelListCommand` | Channel List (see `HandleChannelListCommand`). |
| `channel static` | `SEC_MODERATOR` | no | `HandleChannelStaticCommand` | Channel Static (see `HandleChannelStaticCommand`). |
| `character deleted delete` | `SEC_CONSOLE` | yes | `HandleCharacterDeletedDeleteCommand` | Character Deleted Delete (see `HandleCharacterDeletedDeleteCommand`). |
| `character deleted list` | `SEC_CONSOLE` | yes | `HandleCharacterDeletedListCommand` | Character Deleted List (see `HandleCharacterDeletedListCommand`). |
| `character deleted old` | `SEC_CONSOLE` | yes | `HandleCharacterDeletedOldCommand` | Character Deleted Old (see `HandleCharacterDeletedOldCommand`). |
| `character deleted restore` | `SEC_ADMINISTRATOR` | yes | `HandleCharacterDeletedRestoreCommand` | Character Deleted Restore (see `HandleCharacterDeletedRestoreCommand`). |
| `character erase` | `SEC_CONSOLE` | yes | `HandleCharacterEraseCommand` | Character Erase (see `HandleCharacterEraseCommand`). |
| `character level` | `SEC_ADMINISTRATOR` | yes | `HandleCharacterLevelCommand` | Character Level (see `HandleCharacterLevelCommand`). |
| `character rename` | `SEC_GAMEMASTER` | yes | `HandleCharacterRenameCommand` | Character Rename (see `HandleCharacterRenameCommand`). |
| `character reputation` | `SEC_GAMEMASTER` | yes | `HandleCharacterReputationCommand` | Character Reputation (see `HandleCharacterReputationCommand`). |
| `character titles` | `SEC_GAMEMASTER` | yes | `HandleCharacterTitlesCommand` | Character Titles (see `HandleCharacterTitlesCommand`). |
| `combat list` | `SEC_PLAYER` | no | `HandleCombatListCommand` | Combat List (see `HandleCombatListCommand`). |
| `combat stop` | `SEC_GAMEMASTER` | no | `HandleCombatStopCommand` | Combat Stop (see `HandleCombatStopCommand`). |
| `commands` | `SEC_PLAYER` | yes | `HandleCommandsCommand` | Commands (see `HandleCommandsCommand`). |
| `cooldown clear` | `SEC_ADMINISTRATOR` | no | `HandleCooldownClearCommand` | Cooldown Clear (see `HandleCooldownClearCommand`). |
| `cooldown cleararena` | `SEC_ADMINISTRATOR` | no | `HandleCooldownClearArenaCommand` | Cooldown Clear Arena (see `HandleCooldownClearArenaCommand`). |
| `cooldown clearclientside` | `SEC_ADMINISTRATOR` | no | `HandleCooldownClearClientSideCommand` | Cooldown Clear Client Side (see `HandleCooldownClearClientSideCommand`). |
| `cooldown list` | `SEC_ADMINISTRATOR` | no | `HandleCooldownListCommand` | Cooldown List (see `HandleCooldownListCommand`). |
| `damage` | `SEC_ADMINISTRATOR` | no | `HandleDamageCommand` | Damage (see `HandleDamageCommand`). |
| `debug anim` | `SEC_GAMEMASTER` | no | `HandleDebugAnimCommand` | Debug Anim (see `HandleDebugAnimCommand`). |
| `debug areatriggers` | `SEC_MODERATOR` | no | `HandleDebugAreaTriggersCommand` | Debug Area Triggers (see `HandleDebugAreaTriggersCommand`). |
| `debug arena` | `SEC_ADMINISTRATOR` | no | `HandleDebugArenaCommand` | Debug Arena (see `HandleDebugArenaCommand`). |
| `debug bg` | `SEC_ADMINISTRATOR` | no | `HandleDebugBattlegroundCommand` | Debug Battleground (see `HandleDebugBattlegroundCommand`). |
| `debug byte` | `SEC_ADMINISTRATOR` | no | `HandleDebugByteFields` | Debug Byte Fields (see `HandleDebugByteFields`). |
| `debug chatfreeze` | `SEC_ADMINISTRATOR` | yes | `HandleDebugChatFreezeCommand` | Debug Chat Freeze (see `HandleDebugChatFreezeCommand`). |
| `debug dbscript` | `SEC_ADMINISTRATOR` | yes | `HandleDebugDbscript` | Debug Dbscript (see `HandleDebugDbscript`). |
| `debug dbscriptguided` | `SEC_ADMINISTRATOR` | yes | `HandleDebugDbscriptGuided` | Debug Dbscript Guided (see `HandleDebugDbscriptGuided`). |
| `debug dbscriptsourced` | `SEC_ADMINISTRATOR` | yes | `HandleDebugDbscriptSourced` | Debug Dbscript Sourced (see `HandleDebugDbscriptSourced`). |
| `debug dbscripttargeted` | `SEC_ADMINISTRATOR` | yes | `HandleDebugDbscriptTargeted` | Debug Dbscript Targeted (see `HandleDebugDbscriptTargeted`). |
| `debug debugflags` | `SEC_ADMINISTRATOR` | yes | `HandleDebugObjectFlags` | Debug Object Flags (see `HandleDebugObjectFlags`). |
| `debug flight` | `SEC_GAMEMASTER` | no | `HandleDebugFlyCommand` | Debug Fly (see `HandleDebugFlyCommand`). |
| `debug getitemstate` | `SEC_ADMINISTRATOR` | no | `HandleDebugGetItemStateCommand` | Debug Get Item State (see `HandleDebugGetItemStateCommand`). |
| `debug getitemvalue` | `SEC_ADMINISTRATOR` | no | `HandleDebugGetItemValueCommand` | Debug Get Item Value (see `HandleDebugGetItemValueCommand`). |
| `debug getvaluebyindex` | `SEC_ADMINISTRATOR` | no | `HandleDebugGetValueByIndexCommand` | Debug Get Value By Index (see `HandleDebugGetValueByIndexCommand`). |
| `debug getvaluebyname` | `SEC_ADMINISTRATOR` | no | `HandleDebugGetValueByNameCommand` | Debug Get Value By Name (see `HandleDebugGetValueByNameCommand`). |
| `debug listupdatefields` | `SEC_ADMINISTRATOR` | no | `HandleDebugListUpdateFieldsCommand` | Debug List Update Fields (see `HandleDebugListUpdateFieldsCommand`). |
| `debug lootrecipient` | `SEC_GAMEMASTER` | no | `HandleDebugGetLootRecipientCommand` | Debug Get Loot Recipient (see `HandleDebugGetLootRecipientCommand`). |
| `debug moditemvalue` | `SEC_ADMINISTRATOR` | no | `HandleDebugModItemValueCommand` | Debug Mod Item Value (see `HandleDebugModItemValueCommand`). |
| `debug modvalue` | `SEC_ADMINISTRATOR` | no | `HandleDebugModValueCommand` | Debug Mod Value (see `HandleDebugModValueCommand`). |
| `debug moveflag` | `SEC_ADMINISTRATOR` | no | `HandleDebugMoveflags` | Debug Moveflags (see `HandleDebugMoveflags`). |
| `debug opcodeinchistory` | `SEC_ADMINISTRATOR` | yes | `HandleDebugIncPacketHistory` | Debug Inc Packet History (see `HandleDebugIncPacketHistory`). |
| `debug opcodeouthistory` | `SEC_ADMINISTRATOR` | yes | `HandleDebugOutPacketHistory` | Debug Out Packet History (see `HandleDebugOutPacketHistory`). |
| `debug packetlog` | `SEC_ADMINISTRATOR` | yes | `HandleDebugPacketLog` | Debug Packet Log (see `HandleDebugPacketLog`). |
| `debug perf gridsloaded` | `SEC_ADMINISTRATOR` | no | `HandleGridsLoadedCount` | Grids Loaded Count (see `HandleGridsLoadedCount`). |
| `debug perf tempspawn` | `SEC_ADMINISTRATOR` | no | `HandleShowTemporarySpawnList` | Show Temporary Spawn List (see `HandleShowTemporarySpawnList`). |
| `debug play cinematic` | `SEC_MODERATOR` | no | `HandleDebugPlayCinematicCommand` | Debug Play Cinematic (see `HandleDebugPlayCinematicCommand`). |
| `debug play music` | `SEC_MODERATOR` | no | `HandleDebugPlayMusicCommand` | Debug Play Music (see `HandleDebugPlayMusicCommand`). |
| `debug play petdismiss` | `SEC_MODERATOR` | no | `HandleDebugPetDismissSound` | Debug Pet Dismiss Sound (see `HandleDebugPetDismissSound`). |
| `debug play sound` | `SEC_MODERATOR` | no | `HandleDebugPlaySoundCommand` | Debug Play Sound (see `HandleDebugPlaySoundCommand`). |
| `debug script command` | `SEC_GAMEMASTER` | no | `HandleSD2ScriptCommand` | S D2 Script (see `HandleSD2ScriptCommand`). |
| `debug script help` | `SEC_GAMEMASTER` | no | `HandleSD2HelpCommand` | S D2 Help (see `HandleSD2HelpCommand`). |
| `debug send buyerror` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendBuyErrorCommand` | Debug Send Buy Error (see `HandleDebugSendBuyErrorCommand`). |
| `debug send channelnotify` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendChannelNotifyCommand` | Debug Send Channel Notify (see `HandleDebugSendChannelNotifyCommand`). |
| `debug send chatmmessage` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendChatMsgCommand` | Debug Send Chat Msg (see `HandleDebugSendChatMsgCommand`). |
| `debug send equiperror` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendEquipErrorCommand` | Debug Send Equip Error (see `HandleDebugSendEquipErrorCommand`). |
| `debug send opcode` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendOpcodeCommand` | Debug Send Opcode (see `HandleDebugSendOpcodeCommand`). |
| `debug send poi` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendPoiCommand` | Debug Send Poi (see `HandleDebugSendPoiCommand`). |
| `debug send qfailedresult` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendQuestFailedMsgCommand` | Debug Send Quest Failed Msg (see `HandleDebugSendQuestFailedMsgCommand`). |
| `debug send qinvalidmsg` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendQuestInvalidMsgCommand` | Debug Send Quest Invalid Msg (see `HandleDebugSendQuestInvalidMsgCommand`). |
| `debug send qpartymsg` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendQuestPartyMsgCommand` | Debug Send Quest Party Msg (see `HandleDebugSendQuestPartyMsgCommand`). |
| `debug send sellerror` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendSellErrorCommand` | Debug Send Sell Error (see `HandleDebugSendSellErrorCommand`). |
| `debug send spellVisual` | `SEC_ADMINISTRATOR` | no | `HandleDebugSpellVisual` | Debug Spell Visual (see `HandleDebugSpellVisual`). |
| `debug send spellfail` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendSpellFailCommand` | Debug Send Spell Fail (see `HandleDebugSendSpellFailCommand`). |
| `debug send worldstate` | `SEC_ADMINISTRATOR` | no | `HandleDebugSendWorldState` | Debug Send World State (see `HandleDebugSendWorldState`). |
| `debug setaurastate` | `SEC_ADMINISTRATOR` | no | `HandleDebugSetAuraStateCommand` | Debug Set Aura State (see `HandleDebugSetAuraStateCommand`). |
| `debug setitemvalue` | `SEC_ADMINISTRATOR` | no | `HandleDebugSetItemValueCommand` | Debug Set Item Value (see `HandleDebugSetItemValueCommand`). |
| `debug setvaluebyindex` | `SEC_ADMINISTRATOR` | no | `HandleDebugSetValueByIndexCommand` | Debug Set Value By Index (see `HandleDebugSetValueByIndexCommand`). |
| `debug setvaluebyname` | `SEC_ADMINISTRATOR` | no | `HandleDebugSetValueByNameCommand` | Debug Set Value By Name (see `HandleDebugSetValueByNameCommand`). |
| `debug spawn list` | `SEC_GAMEMASTER` | no | `HandleDebugSpawnsList` | Debug Spawns List (see `HandleDebugSpawnsList`). |
| `debug spawn respawn` | `SEC_GAMEMASTER` | no | `HandleDebugRespawnDynguid` | Debug Respawn Dynguid (see `HandleDebugRespawnDynguid`). |
| `debug spellcheck` | `SEC_CONSOLE` | yes | `HandleDebugSpellCheckCommand` | Debug Spell Check (see `HandleDebugSpellCheckCommand`). |
| `debug spellcoefs` | `SEC_ADMINISTRATOR` | yes | `HandleDebugSpellCoefsCommand` | Debug Spell Coefs (see `HandleDebugSpellCoefsCommand`). |
| `debug spellmods` | `SEC_ADMINISTRATOR` | no | `HandleDebugSpellModsCommand` | Debug Spell Mods (see `HandleDebugSpellModsCommand`). |
| `debug taxi` | `SEC_ADMINISTRATOR` | no | `HandleDebugTaxiCommand` | Debug Taxi (see `HandleDebugTaxiCommand`). |
| `debug transports` | `SEC_ADMINISTRATOR` | yes | `HandleDebugTransports` | Debug Transports (see `HandleDebugTransports`). |
| `debug utf8overflow` | `SEC_ADMINISTRATOR` | yes | `HandleDebugOverflowCommand` | Debug Overflow (see `HandleDebugOverflowCommand`). |
| `debug uws` | `SEC_ADMINISTRATOR` | no | `HandleDebugUpdateWorldStateCommand` | Debug Update World State (see `HandleDebugUpdateWorldStateCommand`). |
| `debug visibility atclient` | `SEC_MODERATOR` | no | `HandleDebugHaveAtClientCommand` | Debug Have At Client (see `HandleDebugHaveAtClientCommand`). |
| `debug visibility isvisible` | `SEC_MODERATOR` | no | `HandleDebugIsVisibleCommand` | Debug Is Visible (see `HandleDebugIsVisibleCommand`). |
| `debug waypoint` | `SEC_ADMINISTRATOR` | no | `HandleDebugWaypoint` | Debug Waypoint (see `HandleDebugWaypoint`). |
| `demorph` | `SEC_GAMEMASTER` | no | `HandleDeMorphCommand` | De Morph (see `HandleDeMorphCommand`). |
| `die` | `SEC_ADMINISTRATOR` | no | `HandleDieCommand` | Die (see `HandleDieCommand`). |
| `dismount` | `SEC_PLAYER` | no | `HandleDismountCommand` | Dismount (see `HandleDismountCommand`). |
| `distance` | `SEC_ADMINISTRATOR` | no | `HandleGetDistanceCommand` | Get Distance (see `HandleGetDistanceCommand`). |
| `event list` | `SEC_GAMEMASTER` | yes | `HandleEventListCommand` | Event List (see `HandleEventListCommand`). |
| `event start` | `SEC_GAMEMASTER` | yes | `HandleEventStartCommand` | Event Start (see `HandleEventStartCommand`). |
| `event stop` | `SEC_GAMEMASTER` | yes | `HandleEventStopCommand` | Event Stop (see `HandleEventStopCommand`). |
| `explorecheat` | `SEC_ADMINISTRATOR` | no | `HandleExploreCheatCommand` | Explore Cheat (see `HandleExploreCheatCommand`). |
| `flusharenapoints` | `SEC_ADMINISTRATOR` | no | `HandleArenaFlushPointsCommand` | Arena Flush Points (see `HandleArenaFlushPointsCommand`). |
| `gm chat` | `SEC_ADMINISTRATOR` | no | `HandleGMChatCommand` | G M Chat (see `HandleGMChatCommand`). |
| `gm fly` | `SEC_ADMINISTRATOR` | no | `HandleGMFlyCommand` | G M Fly (see `HandleGMFlyCommand`). |
| `gm ingame` | `SEC_ADMINISTRATOR` | yes | `HandleGMListIngameCommand` | G M List Ingame (see `HandleGMListIngameCommand`). |
| `gm list` | `SEC_ADMINISTRATOR` | yes | `HandleGMListFullCommand` | G M List Full (see `HandleGMListFullCommand`). |
| `gm mountup` | `SEC_ADMINISTRATOR` | no | `HandleGMMountUpCommand` | G M Mount Up (see `HandleGMMountUpCommand`). |
| `gm setview` | `SEC_ADMINISTRATOR` | no | `HandleSetViewCommand` | Set View (see `HandleSetViewCommand`). |
| `gm unkillable` | `SEC_ADMINISTRATOR` | no | `HandleGMUnkillableCommand` | G M Unkillable (see `HandleGMUnkillableCommand`). |
| `gm visible` | `SEC_ADMINISTRATOR` | no | `HandleGMVisibleCommand` | G M Visible (see `HandleGMVisibleCommand`). |
| `go creature` | `SEC_MODERATOR` | no | `HandleGoCreatureCommand` | Go Creature (see `HandleGoCreatureCommand`). |
| `go graveyard` | `SEC_MODERATOR` | no | `HandleGoGraveyardCommand` | Go Graveyard (see `HandleGoGraveyardCommand`). |
| `go grid` | `SEC_MODERATOR` | no | `HandleGoGridCommand` | Go Grid (see `HandleGoGridCommand`). |
| `go next` | `SEC_ADMINISTRATOR` | no | `HandleGoNextCommand` | Go Next (see `HandleGoNextCommand`). |
| `go object` | `SEC_MODERATOR` | no | `HandleGoObjectCommand` | Go Object (see `HandleGoObjectCommand`). |
| `go taxinode` | `SEC_MODERATOR` | no | `HandleGoTaxinodeCommand` | Go Taxinode (see `HandleGoTaxinodeCommand`). |
| `go trigger` | `SEC_MODERATOR` | no | `HandleGoTriggerCommand` | Go Trigger (see `HandleGoTriggerCommand`). |
| `go warp` | `SEC_MODERATOR` | no | `HandleGoWarpCommand` | Go Warp (see `HandleGoWarpCommand`). |
| `go xy` | `SEC_MODERATOR` | no | `HandleGoXYCommand` | Go X Y (see `HandleGoXYCommand`). |
| `go xyz` | `SEC_MODERATOR` | no | `HandleGoXYZCommand` | Go X Y Z (see `HandleGoXYZCommand`). |
| `go zonexy` | `SEC_MODERATOR` | no | `HandleGoZoneXYCommand` | Go Zone X Y (see `HandleGoZoneXYCommand`). |
| `gobject activate` | `SEC_GAMEMASTER` | no | `HandleGameObjectActivateCommand` | Game Object Activate (see `HandleGameObjectActivateCommand`). |
| `gobject add` | `SEC_GAMEMASTER` | no | `HandleGameObjectAddCommand` | Game Object Add (see `HandleGameObjectAddCommand`). |
| `gobject delete` | `SEC_GAMEMASTER` | no | `HandleGameObjectDeleteCommand` | Game Object Delete (see `HandleGameObjectDeleteCommand`). |
| `gobject despawn` | `SEC_GAMEMASTER` | no | `HandleGameObjectForcedDespawnCommand` | Game Object Forced Despawn (see `HandleGameObjectForcedDespawnCommand`). |
| `gobject move` | `SEC_GAMEMASTER` | no | `HandleGameObjectMoveCommand` | Game Object Move (see `HandleGameObjectMoveCommand`). |
| `gobject near` | `SEC_GAMEMASTER` | no | `HandleGameObjectNearCommand` | Game Object Near (see `HandleGameObjectNearCommand`). |
| `gobject nearspawned` | `SEC_GAMEMASTER` | no | `HandleGameObjectNearSpawnedCommand` | Game Object Near Spawned (see `HandleGameObjectNearSpawnedCommand`). |
| `gobject respawn` | `SEC_GAMEMASTER` | no | `HandleGameObjectRespawnCommand` | Game Object Respawn (see `HandleGameObjectRespawnCommand`). |
| `gobject target` | `SEC_GAMEMASTER` | no | `HandleGameObjectTargetCommand` | Game Object Target (see `HandleGameObjectTargetCommand`). |
| `gobject turn` | `SEC_GAMEMASTER` | no | `HandleGameObjectTurnCommand` | Game Object Turn (see `HandleGameObjectTurnCommand`). |
| `goname` | `SEC_MODERATOR` | no | `HandleGonameCommand` | Goname (see `HandleGonameCommand`). |
| `gps` | `SEC_MODERATOR` | no | `HandleGPSCommand` | G P S (see `HandleGPSCommand`). |
| `groupgo` | `SEC_MODERATOR` | no | `HandleGroupgoCommand` | Groupgo (see `HandleGroupgoCommand`). |
| `guid` | `SEC_GAMEMASTER` | no | `HandleGUIDCommand` | G U I D (see `HandleGUIDCommand`). |
| `guild create` | `SEC_GAMEMASTER` | yes | `HandleGuildCreateCommand` | Guild Create (see `HandleGuildCreateCommand`). |
| `guild delete` | `SEC_GAMEMASTER` | yes | `HandleGuildDeleteCommand` | Guild Delete (see `HandleGuildDeleteCommand`). |
| `guild invite` | `SEC_GAMEMASTER` | yes | `HandleGuildInviteCommand` | Guild Invite (see `HandleGuildInviteCommand`). |
| `guild rank` | `SEC_GAMEMASTER` | yes | `HandleGuildRankCommand` | Guild Rank (see `HandleGuildRankCommand`). |
| `guild uninvite` | `SEC_GAMEMASTER` | yes | `HandleGuildUninviteCommand` | Guild Uninvite (see `HandleGuildUninviteCommand`). |
| `help` | `SEC_PLAYER` | yes | `HandleHelpCommand` | Help (see `HandleHelpCommand`). |
| `hidearea` | `SEC_ADMINISTRATOR` | no | `HandleHideAreaCommand` | Hide Area (see `HandleHideAreaCommand`). |
| `honor add` | `SEC_GAMEMASTER` | no | `HandleHonorAddCommand` | Honor Add (see `HandleHonorAddCommand`). |
| `honor addkill` | `SEC_GAMEMASTER` | no | `HandleHonorAddKillCommand` | Honor Add Kill (see `HandleHonorAddKillCommand`). |
| `honor update` | `SEC_GAMEMASTER` | no | `HandleHonorUpdateCommand` | Honor Update (see `HandleHonorUpdateCommand`). |
| `instance listbinds` | `SEC_ADMINISTRATOR` | no | `HandleInstanceListBindsCommand` | Instance List Binds (see `HandleInstanceListBindsCommand`). |
| `instance savedata` | `SEC_ADMINISTRATOR` | no | `HandleInstanceSaveDataCommand` | Instance Save Data (see `HandleInstanceSaveDataCommand`). |
| `instance stats` | `SEC_ADMINISTRATOR` | yes | `HandleInstanceStatsCommand` | Instance Stats (see `HandleInstanceStatsCommand`). |
| `instance unbind` | `SEC_ADMINISTRATOR` | no | `HandleInstanceUnbindCommand` | Instance Unbind (see `HandleInstanceUnbindCommand`). |
| `itemmove` | `SEC_GAMEMASTER` | no | `HandleItemMoveCommand` | Item Move (see `HandleItemMoveCommand`). |
| `kick` | `SEC_GAMEMASTER` | yes | `HandleKickPlayerCommand` | Kick Player (see `HandleKickPlayerCommand`). |
| `learn all` | `SEC_ADMINISTRATOR` | no | `HandleLearnAllCommand` | Learn All (see `HandleLearnAllCommand`). |
| `learn all_crafts` | `SEC_GAMEMASTER` | no | `HandleLearnAllCraftsCommand` | Learn All Crafts (see `HandleLearnAllCraftsCommand`). |
| `learn all_default` | `SEC_MODERATOR` | no | `HandleLearnAllDefaultCommand` | Learn All Default (see `HandleLearnAllDefaultCommand`). |
| `learn all_gm` | `SEC_GAMEMASTER` | no | `HandleLearnAllGMCommand` | Learn All G M (see `HandleLearnAllGMCommand`). |
| `learn all_lang` | `SEC_MODERATOR` | no | `HandleLearnAllLangCommand` | Learn All Lang (see `HandleLearnAllLangCommand`). |
| `learn all_myclass` | `SEC_ADMINISTRATOR` | no | `HandleLearnAllMyClassCommand` | Learn All My Class (see `HandleLearnAllMyClassCommand`). |
| `learn all_myspells` | `SEC_ADMINISTRATOR` | no | `HandleLearnAllMySpellsCommand` | Learn All My Spells (see `HandleLearnAllMySpellsCommand`). |
| `learn all_mytalents` | `SEC_ADMINISTRATOR` | no | `HandleLearnAllMyTalentsCommand` | Learn All My Talents (see `HandleLearnAllMyTalentsCommand`). |
| `learn all_recipes` | `SEC_GAMEMASTER` | no | `HandleLearnAllRecipesCommand` | Learn All Recipes (see `HandleLearnAllRecipesCommand`). |
| `levelup` | `SEC_ADMINISTRATOR` | no | `HandleLevelUpCommand` | Level Up (see `HandleLevelUpCommand`). |
| `link add` | `SEC_ADMINISTRATOR` | no | `HandleLinkAddCommand` | Link Add (see `HandleLinkAddCommand`). |
| `link check` | `SEC_ADMINISTRATOR` | no | `HandleLinkCheckCommand` | Link Check (see `HandleLinkCheckCommand`). |
| `link edit` | `SEC_ADMINISTRATOR` | no | `HandleLinkEditCommand` | Link Edit (see `HandleLinkEditCommand`). |
| `link remove` | `SEC_ADMINISTRATOR` | no | `HandleLinkRemoveCommand` | Link Remove (see `HandleLinkRemoveCommand`). |
| `link toggle` | `SEC_ADMINISTRATOR` | no | `HandleLinkToggleCommand` | Link Toggle (see `HandleLinkToggleCommand`). |
| `linkgrave` | `SEC_ADMINISTRATOR` | no | `HandleLinkGraveCommand` | Link Grave (see `HandleLinkGraveCommand`). |
| `list areatriggers` | `SEC_ADMINISTRATOR` | no | `HandleListAreaTriggerCommand` | List Area Trigger (see `HandleListAreaTriggerCommand`). |
| `list auras` | `SEC_ADMINISTRATOR` | no | `HandleListAurasCommand` | List Auras (see `HandleListAurasCommand`). |
| `list creature` | `SEC_ADMINISTRATOR` | yes | `HandleListCreatureCommand` | List Creature (see `HandleListCreatureCommand`). |
| `list item` | `SEC_ADMINISTRATOR` | yes | `HandleListItemCommand` | List Item (see `HandleListItemCommand`). |
| `list object` | `SEC_ADMINISTRATOR` | yes | `HandleListObjectCommand` | List Object (see `HandleListObjectCommand`). |
| `list talents` | `SEC_ADMINISTRATOR` | no | `HandleListTalentsCommand` | List Talents (see `HandleListTalentsCommand`). |
| `loadscripts` | `SEC_ADMINISTRATOR` | yes | `HandleLoadScriptsCommand` | Load Scripts (see `HandleLoadScriptsCommand`). |
| `lookup account all` | `SEC_GAMEMASTER` | yes | `HandleLookupAccountAllCommand` | Lookup Account All (see `HandleLookupAccountAllCommand`). |
| `lookup account email` | `SEC_GAMEMASTER` | yes | `HandleLookupAccountEmailCommand` | Lookup Account Email (see `HandleLookupAccountEmailCommand`). |
| `lookup account ip` | `SEC_GAMEMASTER` | yes | `HandleLookupAccountIpCommand` | Lookup Account Ip (see `HandleLookupAccountIpCommand`). |
| `lookup account name` | `SEC_GAMEMASTER` | yes | `HandleLookupAccountNameCommand` | Lookup Account Name (see `HandleLookupAccountNameCommand`). |
| `lookup area` | `SEC_MODERATOR` | yes | `HandleLookupAreaCommand` | Lookup Area (see `HandleLookupAreaCommand`). |
| `lookup creature` | `SEC_ADMINISTRATOR` | yes | `HandleLookupCreatureCommand` | Lookup Creature (see `HandleLookupCreatureCommand`). |
| `lookup event` | `SEC_GAMEMASTER` | yes | `HandleLookupEventCommand` | Lookup Event (see `HandleLookupEventCommand`). |
| `lookup faction` | `SEC_ADMINISTRATOR` | yes | `HandleLookupFactionCommand` | Lookup Faction (see `HandleLookupFactionCommand`). |
| `lookup item` | `SEC_ADMINISTRATOR` | yes | `HandleLookupItemCommand` | Lookup Item (see `HandleLookupItemCommand`). |
| `lookup itemset` | `SEC_ADMINISTRATOR` | yes | `HandleLookupItemSetCommand` | Lookup Item Set (see `HandleLookupItemSetCommand`). |
| `lookup object` | `SEC_ADMINISTRATOR` | yes | `HandleLookupObjectCommand` | Lookup Object (see `HandleLookupObjectCommand`). |
| `lookup player account` | `SEC_GAMEMASTER` | yes | `HandleLookupPlayerAccountCommand` | Lookup Player Account (see `HandleLookupPlayerAccountCommand`). |
| `lookup player email` | `SEC_GAMEMASTER` | yes | `HandleLookupPlayerEmailCommand` | Lookup Player Email (see `HandleLookupPlayerEmailCommand`). |
| `lookup player ip` | `SEC_GAMEMASTER` | yes | `HandleLookupPlayerIpCommand` | Lookup Player Ip (see `HandleLookupPlayerIpCommand`). |
| `lookup pool` | `SEC_GAMEMASTER` | yes | `HandleLookupPoolCommand` | Lookup Pool (see `HandleLookupPoolCommand`). |
| `lookup quest` | `SEC_ADMINISTRATOR` | yes | `HandleLookupQuestCommand` | Lookup Quest (see `HandleLookupQuestCommand`). |
| `lookup skill` | `SEC_ADMINISTRATOR` | yes | `HandleLookupSkillCommand` | Lookup Skill (see `HandleLookupSkillCommand`). |
| `lookup spell` | `SEC_ADMINISTRATOR` | yes | `HandleLookupSpellCommand` | Lookup Spell (see `HandleLookupSpellCommand`). |
| `lookup taxinode` | `SEC_ADMINISTRATOR` | yes | `HandleLookupTaxiNodeCommand` | Lookup Taxi Node (see `HandleLookupTaxiNodeCommand`). |
| `lookup tele` | `SEC_MODERATOR` | yes | `HandleLookupTeleCommand` | Lookup Tele (see `HandleLookupTeleCommand`). |
| `lookup title` | `SEC_GAMEMASTER` | yes | `HandleLookupTitleCommand` | Lookup Title (see `HandleLookupTitleCommand`). |
| `loot fullstats` | `SEC_GAMEMASTER` | yes | `HandleLootFullStatsCommand` | Loot Full Stats (see `HandleLootFullStatsCommand`). |
| `loot stats` | `SEC_GAMEMASTER` | yes | `HandleLootStatsCommand` | Loot Stats (see `HandleLootStatsCommand`). |
| `los` | `SEC_ADMINISTRATOR` | no | `HandleGetLosCommand` | Get Los (see `HandleGetLosCommand`). |
| `maxskill` | `SEC_ADMINISTRATOR` | no | `HandleMaxSkillCommand` | Max Skill (see `HandleMaxSkillCommand`). |
| `mmap loadedtiles` | `SEC_GAMEMASTER` | no | `HandleMmapLoadedTilesCommand` | Mmap Loaded Tiles (see `HandleMmapLoadedTilesCommand`). |
| `mmap loc` | `SEC_GAMEMASTER` | no | `HandleMmapLocCommand` | Mmap Loc (see `HandleMmapLocCommand`). |
| `mmap path` | `SEC_GAMEMASTER` | no | `HandleMmapPathCommand` | Mmap Path (see `HandleMmapPathCommand`). |
| `mmap stats` | `SEC_GAMEMASTER` | no | `HandleMmapStatsCommand` | Mmap Stats (see `HandleMmapStatsCommand`). |
| `mmap testarea` | `SEC_GAMEMASTER` | no | `HandleMmapTestArea` | Mmap Test Area (see `HandleMmapTestArea`). |
| `mmap testheight` | `SEC_GAMEMASTER` | no | `HandleMmapTestHeight` | Mmap Test Height (see `HandleMmapTestHeight`). |
| `modify agility` | `SEC_ADMINISTRATOR` | no | `HandleModifyAgilityCommand` | Modify Agility (see `HandleModifyAgilityCommand`). |
| `modify ap` | `SEC_ADMINISTRATOR` | no | `HandleModifyMeleeApCommand` | Modify Melee Ap (see `HandleModifyMeleeApCommand`). |
| `modify arcaneresist` | `SEC_ADMINISTRATOR` | no | `HandleModifyArcaneCommand` | Modify Arcane (see `HandleModifyArcaneCommand`). |
| `modify arena` | `SEC_MODERATOR` | no | `HandleModifyArenaCommand` | Modify Arena (see `HandleModifyArenaCommand`). |
| `modify armor` | `SEC_ADMINISTRATOR` | no | `HandleModifyArmorCommand` | Modify Armor (see `HandleModifyArmorCommand`). |
| `modify aspeed` | `SEC_MODERATOR` | no | `HandleModifyASpeedCommand` | Modify A Speed (see `HandleModifyASpeedCommand`). |
| `modify block` | `SEC_ADMINISTRATOR` | no | `HandleModifyBlockCommand` | Modify Block (see `HandleModifyBlockCommand`). |
| `modify bwalk` | `SEC_MODERATOR` | no | `HandleModifyBWalkCommand` | Modify B Walk (see `HandleModifyBWalkCommand`). |
| `modify crit` | `SEC_ADMINISTRATOR` | no | `HandleModifyMeleeCritCommand` | Modify Melee Crit (see `HandleModifyMeleeCritCommand`). |
| `modify dodge` | `SEC_ADMINISTRATOR` | no | `HandleModifyDodgeCommand` | Modify Dodge (see `HandleModifyDodgeCommand`). |
| `modify drunk` | `SEC_MODERATOR` | no | `HandleModifyDrunkCommand` | Modify Drunk (see `HandleModifyDrunkCommand`). |
| `modify energy` | `SEC_MODERATOR` | no | `HandleModifyEnergyCommand` | Modify Energy (see `HandleModifyEnergyCommand`). |
| `modify faction` | `SEC_MODERATOR` | no | `HandleModifyFactionCommand` | Modify Faction (see `HandleModifyFactionCommand`). |
| `modify fireresist` | `SEC_ADMINISTRATOR` | no | `HandleModifyFireCommand` | Modify Fire (see `HandleModifyFireCommand`). |
| `modify fly` | `SEC_MODERATOR` | no | `HandleModifyFlyCommand` | Modify Fly (see `HandleModifyFlyCommand`). |
| `modify frostresist` | `SEC_ADMINISTRATOR` | no | `HandleModifyFrostCommand` | Modify Frost (see `HandleModifyFrostCommand`). |
| `modify gender` | `SEC_GAMEMASTER` | no | `HandleModifyGenderCommand` | Modify Gender (see `HandleModifyGenderCommand`). |
| `modify holyresist` | `SEC_ADMINISTRATOR` | no | `HandleModifyHolyCommand` | Modify Holy (see `HandleModifyHolyCommand`). |
| `modify honor` | `SEC_MODERATOR` | no | `HandleModifyHonorCommand` | Modify Honor (see `HandleModifyHonorCommand`). |
| `modify hp` | `SEC_MODERATOR` | no | `HandleModifyHPCommand` | Modify H P (see `HandleModifyHPCommand`). |
| `modify intellect` | `SEC_ADMINISTRATOR` | no | `HandleModifyIntellectCommand` | Modify Intellect (see `HandleModifyIntellectCommand`). |
| `modify mana` | `SEC_MODERATOR` | no | `HandleModifyManaCommand` | Modify Mana (see `HandleModifyManaCommand`). |
| `modify meleehaste` | `SEC_ADMINISTRATOR` | no | `HandleModifyMeleeHasteCommand` | Modify Melee Haste (see `HandleModifyMeleeHasteCommand`). |
| `modify money` | `SEC_MODERATOR` | no | `HandleModifyMoneyCommand` | Modify Money (see `HandleModifyMoneyCommand`). |
| `modify morph` | `SEC_GAMEMASTER` | no | `HandleModifyMorphCommand` | Modify Morph (see `HandleModifyMorphCommand`). |
| `modify mount` | `SEC_MODERATOR` | no | `HandleModifyMountCommand` | Modify Mount (see `HandleModifyMountCommand`). |
| `modify natureresist` | `SEC_ADMINISTRATOR` | no | `HandleModifyNatureCommand` | Modify Nature (see `HandleModifyNatureCommand`). |
| `modify parry` | `SEC_ADMINISTRATOR` | no | `HandleModifyParryCommand` | Modify Parry (see `HandleModifyParryCommand`). |
| `modify rage` | `SEC_MODERATOR` | no | `HandleModifyRageCommand` | Modify Rage (see `HandleModifyRageCommand`). |
| `modify rangeap` | `SEC_ADMINISTRATOR` | no | `HandleModifyRangedApCommand` | Modify Ranged Ap (see `HandleModifyRangedApCommand`). |
| `modify rangehaste` | `SEC_ADMINISTRATOR` | no | `HandleModifyRangedHasteCommand` | Modify Ranged Haste (see `HandleModifyRangedHasteCommand`). |
| `modify rep` | `SEC_GAMEMASTER` | no | `HandleModifyRepCommand` | Modify Rep (see `HandleModifyRepCommand`). |
| `modify scale` | `SEC_MODERATOR` | no | `HandleModifyScaleCommand` | Modify Scale (see `HandleModifyScaleCommand`). |
| `modify shadowresist` | `SEC_ADMINISTRATOR` | no | `HandleModifyShadowCommand` | Modify Shadow (see `HandleModifyShadowCommand`). |
| `modify speed` | `SEC_MODERATOR` | no | `HandleModifySpeedCommand` | Modify Speed (see `HandleModifySpeedCommand`). |
| `modify spellcrit` | `SEC_ADMINISTRATOR` | no | `HandleModifySpellCritCommand` | Modify Spell Crit (see `HandleModifySpellCritCommand`). |
| `modify spellhaste` | `SEC_ADMINISTRATOR` | no | `HandleModifySpellHasteCommand` | Modify Spell Haste (see `HandleModifySpellHasteCommand`). |
| `modify spellpower` | `SEC_ADMINISTRATOR` | no | `HandleModifySpellPowerCommand` | Modify Spell Power (see `HandleModifySpellPowerCommand`). |
| `modify spirit` | `SEC_ADMINISTRATOR` | no | `HandleModifySpiritCommand` | Modify Spirit (see `HandleModifySpiritCommand`). |
| `modify stamina` | `SEC_ADMINISTRATOR` | no | `HandleModifyStaminaCommand` | Modify Stamina (see `HandleModifyStaminaCommand`). |
| `modify standstate` | `SEC_GAMEMASTER` | no | `HandleModifyStandStateCommand` | Modify Stand State (see `HandleModifyStandStateCommand`). |
| `modify strength` | `SEC_ADMINISTRATOR` | no | `HandleModifyStrengthCommand` | Modify Strength (see `HandleModifyStrengthCommand`). |
| `modify swim` | `SEC_MODERATOR` | no | `HandleModifySwimCommand` | Modify Swim (see `HandleModifySwimCommand`). |
| `modify tp` | `SEC_MODERATOR` | no | `HandleModifyTalentCommand` | Modify Talent (see `HandleModifyTalentCommand`). |
| `movement cometome` | `SEC_ADMINISTRATOR` | no | `HandleComeToMeCommand` | Come To Me (see `HandleComeToMeCommand`). |
| `movement debug` | `SEC_ADMINISTRATOR` | no | `HandleDebugMovement` | Debug Movement (see `HandleDebugMovement`). |
| `movement movegens` | `SEC_GAMEMASTER` | no | `HandleMovegensCommand` | Movegens (see `HandleMovegensCommand`). |
| `movement movespeed` | `SEC_GAMEMASTER` | no | `HandleMovespeedShowCommand` | Movespeed Show (see `HandleMovespeedShowCommand`). |
| `movement print` | `SEC_ADMINISTRATOR` | no | `HandlePrintMovement` | Print Movement (see `HandlePrintMovement`). |
| `mute` | `SEC_MODERATOR` | yes | `HandleMuteCommand` | Mute (see `HandleMuteCommand`). |
| `namego` | `SEC_MODERATOR` | no | `HandleNamegoCommand` | Namego (see `HandleNamegoCommand`). |
| `neargrave` | `SEC_ADMINISTRATOR` | no | `HandleNearGraveCommand` | Near Grave (see `HandleNearGraveCommand`). |
| `notify` | `SEC_MODERATOR` | yes | `HandleNotifyCommand` | Notify (see `HandleNotifyCommand`). |
| `npc add` | `SEC_GAMEMASTER` | no | `HandleNpcAddCommand` | Npc Add (see `HandleNpcAddCommand`). |
| `npc additem` | `SEC_GAMEMASTER` | no | `HandleNpcAddVendorItemCommand` | Npc Add Vendor Item (see `HandleNpcAddVendorItemCommand`). |
| `npc addweapon` | `SEC_ADMINISTRATOR` | no | `HandleNpcAddWeaponCommand` | Npc Add Weapon (see `HandleNpcAddWeaponCommand`). |
| `npc aiinfo` | `SEC_GAMEMASTER` | no | `HandleNpcAIInfoCommand` | Npc A I Info (see `HandleNpcAIInfoCommand`). |
| `npc allowmove` | `SEC_ADMINISTRATOR` | no | `HandleNpcAllowMovementCommand` | Npc Allow Movement (see `HandleNpcAllowMovementCommand`). |
| `npc changeentry` | `SEC_ADMINISTRATOR` | no | `HandleNpcChangeEntryCommand` | Npc Change Entry (see `HandleNpcChangeEntryCommand`). |
| `npc changelevel` | `SEC_GAMEMASTER` | no | `HandleNpcChangeLevelCommand` | Npc Change Level (see `HandleNpcChangeLevelCommand`). |
| `npc delete` | `SEC_GAMEMASTER` | no | `HandleNpcDeleteCommand` | Npc Delete (see `HandleNpcDeleteCommand`). |
| `npc delitem` | `SEC_GAMEMASTER` | no | `HandleNpcDelVendorItemCommand` | Npc Del Vendor Item (see `HandleNpcDelVendorItemCommand`). |
| `npc despawn` | `SEC_GAMEMASTER` | no | `HandleNpcDespawn` | Npc Despawn (see `HandleNpcDespawn`). |
| `npc evade` | `SEC_GAMEMASTER` | no | `HandleNpcEvade` | Npc Evade (see `HandleNpcEvade`). |
| `npc factionid` | `SEC_GAMEMASTER` | no | `HandleNpcFactionIdCommand` | Npc Faction Id (see `HandleNpcFactionIdCommand`). |
| `npc flag` | `SEC_GAMEMASTER` | no | `HandleNpcFlagCommand` | Npc Flag (see `HandleNpcFlagCommand`). |
| `npc follow` | `SEC_GAMEMASTER` | no | `HandleNpcFollowCommand` | Npc Follow (see `HandleNpcFollowCommand`). |
| `npc formation info` | `SEC_GAMEMASTER` | no | `HandleNpcFormationInfoCommand` | Npc Formation Info (see `HandleNpcFormationInfoCommand`). |
| `npc formation reset` | `SEC_GAMEMASTER` | no | `HandleNpcFormationResetCommand` | Npc Formation Reset (see `HandleNpcFormationResetCommand`). |
| `npc formation switch` | `SEC_GAMEMASTER` | no | `HandleNpcFormationSwitchCommand` | Npc Formation Switch (see `HandleNpcFormationSwitchCommand`). |
| `npc group info` | `SEC_GAMEMASTER` | no | `HandleNpcGroupInfoCommand` | Npc Group Info (see `HandleNpcGroupInfoCommand`). |
| `npc info` | `SEC_ADMINISTRATOR` | no | `HandleNpcInfoCommand` | Npc Info (see `HandleNpcInfoCommand`). |
| `npc move` | `SEC_GAMEMASTER` | no | `HandleNpcMoveCommand` | Npc Move (see `HandleNpcMoveCommand`). |
| `npc name` | `SEC_GAMEMASTER` | no | `HandleNpcNameCommand` | Npc Name (see `HandleNpcNameCommand`). |
| `npc playemote` | `SEC_ADMINISTRATOR` | no | `HandleNpcPlayEmoteCommand` | Npc Play Emote (see `HandleNpcPlayEmoteCommand`). |
| `npc say` | `SEC_MODERATOR` | no | `HandleNpcSayCommand` | Npc Say (see `HandleNpcSayCommand`). |
| `npc setmodel` | `SEC_GAMEMASTER` | no | `HandleNpcSetModelCommand` | Npc Set Model (see `HandleNpcSetModelCommand`). |
| `npc setmovetype` | `SEC_GAMEMASTER` | no | `HandleNpcSetMoveTypeCommand` | Npc Set Move Type (see `HandleNpcSetMoveTypeCommand`). |
| `npc showloot` | `SEC_GAMEMASTER` | no | `HandleNpcShowLootCommand` | Npc Show Loot (see `HandleNpcShowLootCommand`). |
| `npc spawndist` | `SEC_GAMEMASTER` | no | `HandleNpcSpawnDistCommand` | Npc Spawn Dist (see `HandleNpcSpawnDistCommand`). |
| `npc spawntime` | `SEC_GAMEMASTER` | no | `HandleNpcSpawnTimeCommand` | Npc Spawn Time (see `HandleNpcSpawnTimeCommand`). |
| `npc spelllist` | `SEC_GAMEMASTER` | no | `HandleNpcListSpells` | Npc List Spells (see `HandleNpcListSpells`). |
| `npc subname` | `SEC_GAMEMASTER` | no | `HandleNpcSubNameCommand` | Npc Sub Name (see `HandleNpcSubNameCommand`). |
| `npc tame` | `SEC_GAMEMASTER` | no | `HandleNpcTameCommand` | Npc Tame (see `HandleNpcTameCommand`). |
| `npc tempspawn` | `SEC_GAMEMASTER` | no | `HandleNpcTempSpawn` | Npc Temp Spawn (see `HandleNpcTempSpawn`). |
| `npc textemote` | `SEC_MODERATOR` | no | `HandleNpcTextEmoteCommand` | Npc Text Emote (see `HandleNpcTextEmoteCommand`). |
| `npc threat` | `SEC_ADMINISTRATOR` | no | `HandleNpcThreatCommand` | Npc Threat (see `HandleNpcThreatCommand`). |
| `npc unfollow` | `SEC_GAMEMASTER` | no | `HandleNpcUnFollowCommand` | Npc Un Follow (see `HandleNpcUnFollowCommand`). |
| `npc whisper` | `SEC_MODERATOR` | no | `HandleNpcWhisperCommand` | Npc Whisper (see `HandleNpcWhisperCommand`). |
| `npc yell` | `SEC_MODERATOR` | no | `HandleNpcYellCommand` | Npc Yell (see `HandleNpcYellCommand`). |
| `pdump load` | `SEC_ADMINISTRATOR` | yes | `HandlePDumpLoadCommand` | P Dump Load (see `HandlePDumpLoadCommand`). |
| `pdump write` | `SEC_ADMINISTRATOR` | yes | `HandlePDumpWriteCommand` | P Dump Write (see `HandlePDumpWriteCommand`). |
| `pet levelloyalty` | `SEC_GAMEMASTER` | yes | `HandlePetLevelLoyaltyCommand` | Pet Level Loyalty (see `HandlePetLevelLoyaltyCommand`). |
| `pinfo` | `SEC_GAMEMASTER` | yes | `HandlePInfoCommand` | P Info (see `HandlePInfoCommand`). |
| `pool list` | `SEC_GAMEMASTER` | no | `HandlePoolListCommand` | Pool List (see `HandlePoolListCommand`). |
| `pool spawns` | `SEC_GAMEMASTER` | no | `HandlePoolSpawnsCommand` | Pool Spawns (see `HandlePoolSpawnsCommand`). |
| `quest add` | `SEC_ADMINISTRATOR` | no | `HandleQuestAddCommand` | Quest Add (see `HandleQuestAddCommand`). |
| `quest complete` | `SEC_ADMINISTRATOR` | no | `HandleQuestCompleteCommand` | Quest Complete (see `HandleQuestCompleteCommand`). |
| `quest remove` | `SEC_ADMINISTRATOR` | no | `HandleQuestRemoveCommand` | Quest Remove (see `HandleQuestRemoveCommand`). |
| `quit` | `SEC_CONSOLE` | yes | `HandleQuitCommand` | Quit (see `HandleQuitCommand`). |
| `recall` | `SEC_MODERATOR` | no | `HandleRecallCommand` | Recall (see `HandleRecallCommand`). |
| `reload all` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllCommand` | Reload All (see `HandleReloadAllCommand`). |
| `reload all_area` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllAreaCommand` | Reload All Area (see `HandleReloadAllAreaCommand`). |
| `reload all_eventai` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllEventAICommand` | Reload All Event A I (see `HandleReloadAllEventAICommand`). |
| `reload all_gossips` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllGossipsCommand` | Reload All Gossips (see `HandleReloadAllGossipsCommand`). |
| `reload all_item` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllItemCommand` | Reload All Item (see `HandleReloadAllItemCommand`). |
| `reload all_locales` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllLocalesCommand` | Reload All Locales (see `HandleReloadAllLocalesCommand`). |
| `reload all_loot` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllLootCommand` | Reload All Loot (see `HandleReloadAllLootCommand`). |
| `reload all_npc` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllNpcCommand` | Reload All Npc (see `HandleReloadAllNpcCommand`). |
| `reload all_quest` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllQuestCommand` | Reload All Quest (see `HandleReloadAllQuestCommand`). |
| `reload all_scripts` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllScriptsCommand` | Reload All Scripts (see `HandleReloadAllScriptsCommand`). |
| `reload all_spell` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAllSpellCommand` | Reload All Spell (see `HandleReloadAllSpellCommand`). |
| `reload areatrigger_involvedrelation` | `SEC_ADMINISTRATOR` | yes | `HandleReloadQuestAreaTriggersCommand` | Reload Quest Area Triggers (see `HandleReloadQuestAreaTriggersCommand`). |
| `reload areatrigger_tavern` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAreaTriggerTavernCommand` | Reload Area Trigger Tavern (see `HandleReloadAreaTriggerTavernCommand`). |
| `reload areatrigger_teleport` | `SEC_ADMINISTRATOR` | yes | `HandleReloadAreaTriggerTeleportCommand` | Reload Area Trigger Teleport (see `HandleReloadAreaTriggerTeleportCommand`). |
| `reload command` | `SEC_ADMINISTRATOR` | yes | `HandleReloadCommandCommand` | Reload Command (see `HandleReloadCommandCommand`). |
| `reload conditions` | `SEC_ADMINISTRATOR` | yes | `HandleReloadConditionsCommand` | Reload Conditions (see `HandleReloadConditionsCommand`). |
| `reload config` | `SEC_ADMINISTRATOR` | yes | `HandleReloadConfigCommand` | Reload Config (see `HandleReloadConfigCommand`). |
| `reload creature_ai_scripts` | `SEC_ADMINISTRATOR` | yes | `HandleReloadEventAIScriptsCommand` | Reload Event A I Scripts (see `HandleReloadEventAIScriptsCommand`). |
| `reload creature_ai_summons` | `SEC_ADMINISTRATOR` | yes | `HandleReloadEventAISummonsCommand` | Reload Event A I Summons (see `HandleReloadEventAISummonsCommand`). |
| `reload creature_battleground` | `SEC_ADMINISTRATOR` | yes | `HandleReloadBattleEventCommand` | Reload Battle Event (see `HandleReloadBattleEventCommand`). |
| `reload creature_cooldowns` | `SEC_ADMINISTRATOR` | yes | `HandleReloadCreatureCooldownsCommand` | Reload Creature Cooldowns (see `HandleReloadCreatureCooldownsCommand`). |
| `reload creature_involvedrelation` | `SEC_ADMINISTRATOR` | yes | `HandleReloadCreatureQuestInvRelationsCommand` | Reload Creature Quest Inv Relations (see `HandleReloadCreatureQuestInvRelationsCommand`). |
| `reload creature_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesCreatureCommand` | Reload Loot Templates Creature (see `HandleReloadLootTemplatesCreatureCommand`). |
| `reload creature_questrelation` | `SEC_ADMINISTRATOR` | yes | `HandleReloadCreatureQuestRelationsCommand` | Reload Creature Quest Relations (see `HandleReloadCreatureQuestRelationsCommand`). |
| `reload creature_spell_list` | `SEC_ADMINISTRATOR` | yes | `HandleReloadCreatureSpellLists` | Reload Creature Spell Lists (see `HandleReloadCreatureSpellLists`). |
| `reload creature_template_classlevelstats` | `SEC_ADMINISTRATOR` | yes | `HandleReloadCreaturesStatsCommand` | Reload Creatures Stats (see `HandleReloadCreaturesStatsCommand`). |
| `reload dbscripts_on_creature_death` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnCreatureDeathCommand` | Reload D B Scripts On Creature Death (see `HandleReloadDBScriptsOnCreatureDeathCommand`). |
| `reload dbscripts_on_event` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnEventCommand` | Reload D B Scripts On Event (see `HandleReloadDBScriptsOnEventCommand`). |
| `reload dbscripts_on_go_use` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnGoUseCommand` | Reload D B Scripts On Go Use (see `HandleReloadDBScriptsOnGoUseCommand`). |
| `reload dbscripts_on_gossip` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnGossipCommand` | Reload D B Scripts On Gossip (see `HandleReloadDBScriptsOnGossipCommand`). |
| `reload dbscripts_on_quest_end` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnQuestEndCommand` | Reload D B Scripts On Quest End (see `HandleReloadDBScriptsOnQuestEndCommand`). |
| `reload dbscripts_on_quest_start` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnQuestStartCommand` | Reload D B Scripts On Quest Start (see `HandleReloadDBScriptsOnQuestStartCommand`). |
| `reload dbscripts_on_relay` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnRelayCommand` | Reload D B Scripts On Relay (see `HandleReloadDBScriptsOnRelayCommand`). |
| `reload dbscripts_on_spell` | `SEC_ADMINISTRATOR` | yes | `HandleReloadDBScriptsOnSpellCommand` | Reload D B Scripts On Spell (see `HandleReloadDBScriptsOnSpellCommand`). |
| `reload disenchant_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesDisenchantCommand` | Reload Loot Templates Disenchant (see `HandleReloadLootTemplatesDisenchantCommand`). |
| `reload fishing_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesFishingCommand` | Reload Loot Templates Fishing (see `HandleReloadLootTemplatesFishingCommand`). |
| `reload game_graveyard_zone` | `SEC_ADMINISTRATOR` | yes | `HandleReloadGameGraveyardZoneCommand` | Reload Game Graveyard Zone (see `HandleReloadGameGraveyardZoneCommand`). |
| `reload game_tele` | `SEC_ADMINISTRATOR` | yes | `HandleReloadGameTeleCommand` | Reload Game Tele (see `HandleReloadGameTeleCommand`). |
| `reload gameobject_battleground` | `SEC_ADMINISTRATOR` | yes | `HandleReloadBattleEventCommand` | Reload Battle Event (see `HandleReloadBattleEventCommand`). |
| `reload gameobject_involvedrelation` | `SEC_ADMINISTRATOR` | yes | `HandleReloadGOQuestInvRelationsCommand` | Reload G O Quest Inv Relations (see `HandleReloadGOQuestInvRelationsCommand`). |
| `reload gameobject_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesGameobjectCommand` | Reload Loot Templates Gameobject (see `HandleReloadLootTemplatesGameobjectCommand`). |
| `reload gameobject_questrelation` | `SEC_ADMINISTRATOR` | yes | `HandleReloadGOQuestRelationsCommand` | Reload G O Quest Relations (see `HandleReloadGOQuestRelationsCommand`). |
| `reload gossip_menu` | `SEC_ADMINISTRATOR` | yes | `HandleReloadGossipMenuCommand` | Reload Gossip Menu (see `HandleReloadGossipMenuCommand`). |
| `reload gossip_menu_option` | `SEC_ADMINISTRATOR` | yes | `HandleReloadGossipMenuCommand` | Reload Gossip Menu (see `HandleReloadGossipMenuCommand`). |
| `reload item_enchantment_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadItemEnchantementsCommand` | Reload Item Enchantements (see `HandleReloadItemEnchantementsCommand`). |
| `reload item_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesItemCommand` | Reload Loot Templates Item (see `HandleReloadLootTemplatesItemCommand`). |
| `reload item_required_target` | `SEC_ADMINISTRATOR` | yes | `HandleReloadItemRequiredTragetCommand` | Reload Item Required Traget (see `HandleReloadItemRequiredTragetCommand`). |
| `reload locales_areatrigger_teleport` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesAreaTriggerCommand` | Reload Locales Area Trigger (see `HandleReloadLocalesAreaTriggerCommand`). |
| `reload locales_creature` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesCreatureCommand` | Reload Locales Creature (see `HandleReloadLocalesCreatureCommand`). |
| `reload locales_gameobject` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesGameobjectCommand` | Reload Locales Gameobject (see `HandleReloadLocalesGameobjectCommand`). |
| `reload locales_gossip_menu_option` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesGossipMenuOptionCommand` | Reload Locales Gossip Menu Option (see `HandleReloadLocalesGossipMenuOptionCommand`). |
| `reload locales_item` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesItemCommand` | Reload Locales Item (see `HandleReloadLocalesItemCommand`). |
| `reload locales_npc_text` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesNpcTextCommand` | Reload Locales Npc Text (see `HandleReloadLocalesNpcTextCommand`). |
| `reload locales_page_text` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesPageTextCommand` | Reload Locales Page Text (see `HandleReloadLocalesPageTextCommand`). |
| `reload locales_points_of_interest` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesPointsOfInterestCommand` | Reload Locales Points Of Interest (see `HandleReloadLocalesPointsOfInterestCommand`). |
| `reload locales_quest` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesQuestCommand` | Reload Locales Quest (see `HandleReloadLocalesQuestCommand`). |
| `reload locales_questgiver_greeting` | `SEC_ADMINISTRATOR` | yes | `HandleReloadQuestgiverGreetingLocalesCommand` | Reload Questgiver Greeting Locales (see `HandleReloadQuestgiverGreetingLocalesCommand`). |
| `reload locales_trainer_greeting` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLocalesTrainerGreetingCommand` | Reload Locales Trainer Greeting (see `HandleReloadLocalesTrainerGreetingCommand`). |
| `reload mail_level_reward` | `SEC_ADMINISTRATOR` | yes | `HandleReloadMailLevelRewardCommand` | Reload Mail Level Reward (see `HandleReloadMailLevelRewardCommand`). |
| `reload mail_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesMailCommand` | Reload Loot Templates Mail (see `HandleReloadLootTemplatesMailCommand`). |
| `reload mangos_string` | `SEC_ADMINISTRATOR` | yes | `HandleReloadMangosStringCommand` | Reload Mangos String (see `HandleReloadMangosStringCommand`). |
| `reload npc_gossip` | `SEC_ADMINISTRATOR` | yes | `HandleReloadNpcGossipCommand` | Reload Npc Gossip (see `HandleReloadNpcGossipCommand`). |
| `reload npc_text` | `SEC_ADMINISTRATOR` | yes | `HandleReloadNpcTextCommand` | Reload Npc Text (see `HandleReloadNpcTextCommand`). |
| `reload npc_trainer` | `SEC_ADMINISTRATOR` | yes | `HandleReloadNpcTrainerCommand` | Reload Npc Trainer (see `HandleReloadNpcTrainerCommand`). |
| `reload npc_vendor` | `SEC_ADMINISTRATOR` | yes | `HandleReloadNpcVendorCommand` | Reload Npc Vendor (see `HandleReloadNpcVendorCommand`). |
| `reload page_text` | `SEC_ADMINISTRATOR` | yes | `HandleReloadPageTextsCommand` | Reload Page Texts (see `HandleReloadPageTextsCommand`). |
| `reload pickpocketing_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesPickpocketingCommand` | Reload Loot Templates Pickpocketing (see `HandleReloadLootTemplatesPickpocketingCommand`). |
| `reload points_of_interest` | `SEC_ADMINISTRATOR` | yes | `HandleReloadPointsOfInterestCommand` | Reload Points Of Interest (see `HandleReloadPointsOfInterestCommand`). |
| `reload prospecting_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesProspectingCommand` | Reload Loot Templates Prospecting (see `HandleReloadLootTemplatesProspectingCommand`). |
| `reload quest_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadQuestTemplateCommand` | Reload Quest Template (see `HandleReloadQuestTemplateCommand`). |
| `reload questgiver_greeting` | `SEC_ADMINISTRATOR` | yes | `HandleReloadQuestgiverGreetingCommand` | Reload Questgiver Greeting (see `HandleReloadQuestgiverGreetingCommand`). |
| `reload reference_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesReferenceCommand` | Reload Loot Templates Reference (see `HandleReloadLootTemplatesReferenceCommand`). |
| `reload reputation_reward_rate` | `SEC_ADMINISTRATOR` | yes | `HandleReloadReputationRewardRateCommand` | Reload Reputation Reward Rate (see `HandleReloadReputationRewardRateCommand`). |
| `reload reputation_spillover_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadReputationSpilloverTemplateCommand` | Reload Reputation Spillover Template (see `HandleReloadReputationSpilloverTemplateCommand`). |
| `reload reserved_name` | `SEC_ADMINISTRATOR` | yes | `HandleReloadReservedNameCommand` | Reload Reserved Name (see `HandleReloadReservedNameCommand`). |
| `reload skill_discovery_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSkillDiscoveryTemplateCommand` | Reload Skill Discovery Template (see `HandleReloadSkillDiscoveryTemplateCommand`). |
| `reload skill_extra_item_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSkillExtraItemTemplateCommand` | Reload Skill Extra Item Template (see `HandleReloadSkillExtraItemTemplateCommand`). |
| `reload skill_fishing_base_level` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSkillFishingBaseLevelCommand` | Reload Skill Fishing Base Level (see `HandleReloadSkillFishingBaseLevelCommand`). |
| `reload skinning_loot_template` | `SEC_ADMINISTRATOR` | yes | `HandleReloadLootTemplatesSkinningCommand` | Reload Loot Templates Skinning (see `HandleReloadLootTemplatesSkinningCommand`). |
| `reload spam_records` | `SEC_ADMINISTRATOR` | yes | `HandleReloadExpectedSpamRecords` | Reload Expected Spam Records (see `HandleReloadExpectedSpamRecords`). |
| `reload spawn_group` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpawnGroupsCommand` | Reload Spawn Groups (see `HandleReloadSpawnGroupsCommand`). |
| `reload spell_affect` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellAffectCommand` | Reload Spell Affect (see `HandleReloadSpellAffectCommand`). |
| `reload spell_area` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellAreaCommand` | Reload Spell Area (see `HandleReloadSpellAreaCommand`). |
| `reload spell_chain` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellChainCommand` | Reload Spell Chain (see `HandleReloadSpellChainCommand`). |
| `reload spell_elixir` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellElixirCommand` | Reload Spell Elixir (see `HandleReloadSpellElixirCommand`). |
| `reload spell_learn_spell` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellLearnSpellCommand` | Reload Spell Learn Spell (see `HandleReloadSpellLearnSpellCommand`). |
| `reload spell_pet_auras` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellPetAurasCommand` | Reload Spell Pet Auras (see `HandleReloadSpellPetAurasCommand`). |
| `reload spell_proc_event` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellProcEventCommand` | Reload Spell Proc Event (see `HandleReloadSpellProcEventCommand`). |
| `reload spell_proc_item_enchant` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellProcItemEnchantCommand` | Reload Spell Proc Item Enchant (see `HandleReloadSpellProcItemEnchantCommand`). |
| `reload spell_script_target` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellScriptTargetCommand` | Reload Spell Script Target (see `HandleReloadSpellScriptTargetCommand`). |
| `reload spell_target_position` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellTargetPositionCommand` | Reload Spell Target Position (see `HandleReloadSpellTargetPositionCommand`). |
| `reload spell_threats` | `SEC_ADMINISTRATOR` | yes | `HandleReloadSpellThreatsCommand` | Reload Spell Threats (see `HandleReloadSpellThreatsCommand`). |
| `reload string_id` | `SEC_ADMINISTRATOR` | yes | `HandleReloadStringIds` | Reload String Ids (see `HandleReloadStringIds`). |
| `reload taxi_shortcuts` | `SEC_ADMINISTRATOR` | yes | `HandleReloadTaxiShortcuts` | Reload Taxi Shortcuts (see `HandleReloadTaxiShortcuts`). |
| `reload trainer_greeting` | `SEC_ADMINISTRATOR` | yes | `HandleReloadTrainerGreetingCommand` | Reload Trainer Greeting (see `HandleReloadTrainerGreetingCommand`). |
| `repairitems` | `SEC_GAMEMASTER` | yes | `HandleRepairitemsCommand` | Repairitems (see `HandleRepairitemsCommand`). |
| `reset all` | `SEC_ADMINISTRATOR` | yes | `HandleResetAllCommand` | Reset All (see `HandleResetAllCommand`). |
| `reset honor` | `SEC_ADMINISTRATOR` | yes | `HandleResetHonorCommand` | Reset Honor (see `HandleResetHonorCommand`). |
| `reset level` | `SEC_ADMINISTRATOR` | yes | `HandleResetLevelCommand` | Reset Level (see `HandleResetLevelCommand`). |
| `reset mods` | `SEC_ADMINISTRATOR` | yes | `HandleResetModsCommand` | Reset Mods (see `HandleResetModsCommand`). |
| `reset spells` | `SEC_ADMINISTRATOR` | yes | `HandleResetSpellsCommand` | Reset Spells (see `HandleResetSpellsCommand`). |
| `reset stats` | `SEC_ADMINISTRATOR` | yes | `HandleResetStatsCommand` | Reset Stats (see `HandleResetStatsCommand`). |
| `reset talents` | `SEC_ADMINISTRATOR` | yes | `HandleResetTalentsCommand` | Reset Talents (see `HandleResetTalentsCommand`). |
| `reset taxinodes` | `SEC_ADMINISTRATOR` | yes | `HandleResetTaxiNodesCommand` | Reset Taxi Nodes (see `HandleResetTaxiNodesCommand`). |
| `respawn` | `SEC_ADMINISTRATOR` | no | `HandleRespawnCommand` | Respawn (see `HandleRespawnCommand`). |
| `revive` | `SEC_ADMINISTRATOR` | yes | `HandleReviveCommand` | Revive (see `HandleReviveCommand`). |
| `save` | `SEC_PLAYER` | no | `HandleSaveCommand` | Save (see `HandleSaveCommand`). |
| `saveall` | `SEC_MODERATOR` | yes | `HandleSaveAllCommand` | Save All (see `HandleSaveAllCommand`). |
| `send items` | `SEC_ADMINISTRATOR` | yes | `HandleSendItemsCommand` | Send Items (see `HandleSendItemsCommand`). |
| `send mail` | `SEC_MODERATOR` | yes | `HandleSendMailCommand` | Send Mail (see `HandleSendMailCommand`). |
| `send mass items` | `SEC_ADMINISTRATOR` | yes | `HandleSendMassItemsCommand` | Send Mass Items (see `HandleSendMassItemsCommand`). |
| `send mass mail` | `SEC_ADMINISTRATOR` | yes | `HandleSendMassMailCommand` | Send Mass Mail (see `HandleSendMassMailCommand`). |
| `send mass money` | `SEC_ADMINISTRATOR` | yes | `HandleSendMassMoneyCommand` | Send Mass Money (see `HandleSendMassMoneyCommand`). |
| `send message` | `SEC_ADMINISTRATOR` | yes | `HandleSendMessageCommand` | Send Message (see `HandleSendMessageCommand`). |
| `send money` | `SEC_ADMINISTRATOR` | yes | `HandleSendMoneyCommand` | Send Money (see `HandleSendMoneyCommand`). |
| `server corpses` | `SEC_GAMEMASTER` | yes | `HandleServerCorpsesCommand` | Server Corpses (see `HandleServerCorpsesCommand`). |
| `server exit` | `SEC_CONSOLE` | yes | `HandleServerExitCommand` | Server Exit (see `HandleServerExitCommand`). |
| `server idlerestart cancel` | `SEC_ADMINISTRATOR` | yes | `HandleServerShutDownCancelCommand` | Server Shut Down Cancel (see `HandleServerShutDownCancelCommand`). |
| `server idleshutdown cancel` | `SEC_ADMINISTRATOR` | yes | `HandleServerShutDownCancelCommand` | Server Shut Down Cancel (see `HandleServerShutDownCancelCommand`). |
| `server info` | `SEC_PLAYER` | yes | `HandleServerInfoCommand` | Server Info (see `HandleServerInfoCommand`). |
| `server log filter` | `SEC_CONSOLE` | yes | `HandleServerLogFilterCommand` | Server Log Filter (see `HandleServerLogFilterCommand`). |
| `server log level` | `SEC_CONSOLE` | yes | `HandleServerLogLevelCommand` | Server Log Level (see `HandleServerLogLevelCommand`). |
| `server motd` | `SEC_PLAYER` | yes | `HandleServerMotdCommand` | Server Motd (see `HandleServerMotdCommand`). |
| `server plimit` | `SEC_ADMINISTRATOR` | yes | `HandleServerPLimitCommand` | Server P Limit (see `HandleServerPLimitCommand`). |
| `server resetallraid` | `SEC_ADMINISTRATOR` | yes | `HandleServerResetAllRaidCommand` | Server Reset All Raid (see `HandleServerResetAllRaidCommand`). |
| `server restart cancel` | `SEC_ADMINISTRATOR` | yes | `HandleServerShutDownCancelCommand` | Server Shut Down Cancel (see `HandleServerShutDownCancelCommand`). |
| `server set motd` | `SEC_ADMINISTRATOR` | yes | `HandleServerSetMotdCommand` | Server Set Motd (see `HandleServerSetMotdCommand`). |
| `server shutdown cancel` | `SEC_ADMINISTRATOR` | yes | `HandleServerShutDownCancelCommand` | Server Shut Down Cancel (see `HandleServerShutDownCancelCommand`). |
| `setskill` | `SEC_ADMINISTRATOR` | no | `HandleSetSkillCommand` | Set Skill (see `HandleSetSkillCommand`). |
| `showarea` | `SEC_ADMINISTRATOR` | no | `HandleShowAreaCommand` | Show Area (see `HandleShowAreaCommand`). |
| `stable` | `SEC_ADMINISTRATOR` | no | `HandleStableCommand` | Stable (see `HandleStableCommand`). |
| `start` | `SEC_PLAYER` | no | `HandleStartCommand` | Start (see `HandleStartCommand`). |
| `summon` | `SEC_MODERATOR` | no | `HandleNamegoCommand` | Namego (see `HandleNamegoCommand`). |
| `guardpost` / `guardpost relieve` | `SEC_PLAYER` | no | custom, no CMaNGOS handler | WorldSim guard posts: when the relief is due; `relieve` starts it now, for test accounts and administrators only (the service checks). |
| `habitat` | `SEC_PLAYER` | no | custom, no CMaNGOS handler | WorldSim habitats: how many are alive and when the next one returns. |
| `habitat recover` / `habitat reset` | `SEC_PLAYER` | no | custom, no CMaNGOS handler | One or all missing creatures return now. Test accounts and administrators only (the service checks). |
| `threat` | `SEC_PLAYER` | no | custom, no CMaNGOS handler | Threat list of the selected enemy (or of the enemy of the selected companion): name, amount, percent of the highest, who has aggro. |
| `taxicheat` | `SEC_MODERATOR` | no | `HandleTaxiCheatCommand` | Taxi Cheat (see `HandleTaxiCheatCommand`). |
| `tele add` | `SEC_ADMINISTRATOR` | no | `HandleTeleAddCommand` | Tele Add (see `HandleTeleAddCommand`). |
| `tele del` | `SEC_ADMINISTRATOR` | yes | `HandleTeleDelCommand` | Tele Del (see `HandleTeleDelCommand`). |
| `tele group` | `SEC_MODERATOR` | no | `HandleTeleGroupCommand` | Tele Group (see `HandleTeleGroupCommand`). |
| `tele name` | `SEC_MODERATOR` | yes | `HandleTeleNameCommand` | Tele Name (see `HandleTeleNameCommand`). |
| `testing bags` | `SEC_GAMEMASTER` | no | `HandleBagsCommand` | Bags (see `HandleBagsCommand`). |
| `ticket discard` | `SEC_GAMEMASTER` | no | `HandleTicketDiscardCommand` | Ticket Discard (see `HandleTicketDiscardCommand`). |
| `ticket escalate` | `SEC_GAMEMASTER` | no | `HandleTicketEscalateCommand` | Ticket Escalate (see `HandleTicketEscalateCommand`). |
| `ticket go` | `SEC_GAMEMASTER` | no | `HandleTicketGoCommand` | Ticket Go (see `HandleTicketGoCommand`). |
| `ticket goname` | `SEC_GAMEMASTER` | no | `HandleTicketGoNameCommand` | Ticket Go Name (see `HandleTicketGoNameCommand`). |
| `ticket note` | `SEC_GAMEMASTER` | no | `HandleTicketNoteCommand` | Ticket Note (see `HandleTicketNoteCommand`). |
| `ticket read` | `SEC_GAMEMASTER` | no | `HandleTicketReadCommand` | Ticket Read (see `HandleTicketReadCommand`). |
| `ticket resolve` | `SEC_GAMEMASTER` | no | `HandleTicketResolveCommand` | Ticket Resolve (see `HandleTicketResolveCommand`). |
| `ticket sort` | `SEC_GAMEMASTER` | no | `HandleTicketSortCommand` | Ticket Sort (see `HandleTicketSortCommand`). |
| `ticket whisper` | `SEC_GAMEMASTER` | no | `HandleTicketWhisperCommand` | Ticket Whisper (see `HandleTicketWhisperCommand`). |
| `tickets list` | `SEC_GAMEMASTER` | no | `HandleTicketsListCommand` | Tickets List (see `HandleTicketsListCommand`). |
| `tickets queue` | `SEC_ADMINISTRATOR` | no | `HandleTicketsQueueCommand` | Tickets Queue (see `HandleTicketsQueueCommand`). |
| `titles add` | `SEC_GAMEMASTER` | no | `HandleTitlesAddCommand` | Titles Add (see `HandleTitlesAddCommand`). |
| `titles current` | `SEC_GAMEMASTER` | no | `HandleTitlesCurrentCommand` | Titles Current (see `HandleTitlesCurrentCommand`). |
| `titles remove` | `SEC_GAMEMASTER` | no | `HandleTitlesRemoveCommand` | Titles Remove (see `HandleTitlesRemoveCommand`). |
| `titles setmask` | `SEC_GAMEMASTER` | no | `HandleTitlesSetMaskCommand` | Titles Set Mask (see `HandleTitlesSetMaskCommand`). |
| `titles swap` | `SEC_GAMEMASTER` | no | `HandleTitlesSwapCommand` | Titles Swap (see `HandleTitlesSwapCommand`). |
| `trigger active` | `SEC_GAMEMASTER` | no | `HandleTriggerActiveCommand` | Trigger Active (see `HandleTriggerActiveCommand`). |
| `trigger near` | `SEC_GAMEMASTER` | no | `HandleTriggerNearCommand` | Trigger Near (see `HandleTriggerNearCommand`). |
| `unaura` | `SEC_ADMINISTRATOR` | no | `HandleUnAuraCommand` | Un Aura (see `HandleUnAuraCommand`). |
| `unban account` | `SEC_ADMINISTRATOR` | yes | `HandleUnBanAccountCommand` | Un Ban Account (see `HandleUnBanAccountCommand`). |
| `unban character` | `SEC_ADMINISTRATOR` | yes | `HandleUnBanCharacterCommand` | Un Ban Character (see `HandleUnBanCharacterCommand`). |
| `unban ip` | `SEC_ADMINISTRATOR` | yes | `HandleUnBanIPCommand` | Un Ban I P (see `HandleUnBanIPCommand`). |
| `unlearn` | `SEC_ADMINISTRATOR` | no | `HandleUnLearnCommand` | Un Learn (see `HandleUnLearnCommand`). |
| `unmute` | `SEC_MODERATOR` | yes | `HandleUnmuteCommand` | Unmute (see `HandleUnmuteCommand`). |
| `waterwalk` | `SEC_GAMEMASTER` | no | `HandleWaterwalkCommand` | Waterwalk (see `HandleWaterwalkCommand`). |
| `wchange` | `SEC_ADMINISTRATOR` | no | `HandleChangeWeatherCommand` | Change Weather (see `HandleChangeWeatherCommand`). |
| `whispers` | `SEC_MODERATOR` | no | `HandleWhispersCommand` | Whispers (see `HandleWhispersCommand`). |
| `worldstate expansion` | `SEC_ADMINISTRATOR` | no | `HandleExpansionRelease` | Expansion Release (see `HandleExpansionRelease`). |
| `worldstate scourgeinvasion battleswon` | `SEC_ADMINISTRATOR` | no | `HandleScourgeInvasionBattlesWonCommand` | Scourge Invasion Battles Won (see `HandleScourgeInvasionBattlesWonCommand`). |
| `worldstate scourgeinvasion show` | `SEC_ADMINISTRATOR` | no | `HandleScourgeInvasionCommand` | Scourge Invasion (see `HandleScourgeInvasionCommand`). |
| `worldstate scourgeinvasion startzone` | `SEC_ADMINISTRATOR` | no | `HandleScourgeInvasionStartZone` | Scourge Invasion Start Zone (see `HandleScourgeInvasionStartZone`). |
| `worldstate scourgeinvasion state` | `SEC_ADMINISTRATOR` | no | `HandleScourgeInvasionStateCommand` | Scourge Invasion State (see `HandleScourgeInvasionStateCommand`). |
| `worldstate set` | `SEC_ADMINISTRATOR` | no | `HandleSetVariable` | Set Variable (see `HandleSetVariable`). |
| `worldstate sunsreach counter` | `SEC_ADMINISTRATOR` | no | `HandleSunsReachReclamationCounterCommand` | Suns Reach Reclamation Counter (see `HandleSunsReachReclamationCounterCommand`). |
| `worldstate sunsreach gate` | `SEC_ADMINISTRATOR` | no | `HandleSunwellGateCommand` | Sunwell Gate (see `HandleSunwellGateCommand`). |
| `worldstate sunsreach gatecounter` | `SEC_ADMINISTRATOR` | no | `HandleSunwellGateCounterCommand` | Sunwell Gate Counter (see `HandleSunwellGateCounterCommand`). |
| `worldstate sunsreach phase` | `SEC_ADMINISTRATOR` | no | `HandleSunsReachReclamationPhaseCommand` | Suns Reach Reclamation Phase (see `HandleSunsReachReclamationPhaseCommand`). |
| `worldstate sunsreach subphase` | `SEC_ADMINISTRATOR` | no | `HandleSunsReachReclamationSubPhaseCommand` | Suns Reach Reclamation Sub Phase (see `HandleSunsReachReclamationSubPhaseCommand`). |
| `worldstate variables` | `SEC_ADMINISTRATOR` | no | `HandleVariablePrint` | Variable Print (see `HandleVariablePrint`). |
| `worldstate wareffort counter` | `SEC_ADMINISTRATOR` | no | `HandleWarEffortCounterCommand` | War Effort Counter (see `HandleWarEffortCounterCommand`). |
| `worldstate wareffort phase` | `SEC_ADMINISTRATOR` | no | `HandleWarEffortPhaseCommand` | War Effort Phase (see `HandleWarEffortPhaseCommand`). |
| `worldstate wareffort show` | `SEC_ADMINISTRATOR` | no | `HandleWarEffortCommand` | War Effort (see `HandleWarEffortCommand`). |
| `wp add` | `SEC_GAMEMASTER` | no | `HandleWpAddCommand` | Wp Add (see `HandleWpAddCommand`). |
| `wp export` | `SEC_ADMINISTRATOR` | no | `HandleWpExportCommand` | Wp Export (see `HandleWpExportCommand`). |
| `wp modify` | `SEC_GAMEMASTER` | no | `HandleWpModifyCommand` | Wp Modify (see `HandleWpModifyCommand`). |
| `wp show` | `SEC_GAMEMASTER` | no | `HandleWpShowCommand` | Wp Show (see `HandleWpShowCommand`). |
| `wr` | `SEC_PLAYER` | no | `HandleWhisperRestrictionCommand` | Whisper Restriction (see `HandleWhisperRestrictionCommand`). |

## Groups (top-level)

reload, debug, spawn (`npc`/`gobject`/`go`), modify, lookup, tele, ban/unban, ticket, account, learn, gm, character, reset, send, server, honor, quest, instance, guild, pet, wp, mmap, list, pool, event, titles, trigger, channel, cast, pdump, auction (GM, not AH-bot internals), arena, loot, movement, combat, testing, bg.

## Source

- `mangos-tbc/src/game/Chat/Chat.cpp` (`getCommandTable`)
- `mangos-tbc/src/game/Chat/Level0.cpp` … `Level3.cpp`, `debugcmds.cpp`, `TicketCommands.cpp`
- World SQL `command` overlay

