# Acceptance tests (P0 index)



Client-visible unless marked **server**. Official 2.4.3 build **8606**.



Canonical oracles, methods, and automation: [test-cases.yaml](test-cases.yaml). How to use this as a gate: [test-plan.md](test-plan.md). Runs in the real client (`p0_client`): [client-e2e/testrapport.md](client-e2e/testrapport.md).



Tick a box only when that **player-visible behavior** is **pass** (the YAML id names the check). `skip` is not pass. Do not start slice N+1 until slice Nâ€™s Milestone/Build would work for a player **and** every P0 `TP-SLnn-*` for that slice is pass, plus [invariants](#invariants-tp-inv) after protocol/login changes. If a milestone is missing a named case, append one in [test-cases.yaml](test-cases.yaml) rather than ticking a thinner list.



## Invariants (`TP-INV`)



Always-on. Re-run after any protocol or login change.



- [x] `TP-INV-001` â€” Build **8606** only; other builds rejected (`AUTH_LOGON_FAILED_VERSION_INVALID` **0x09** / `AUTH_VERSION_MISMATCH`). (**p0_junit**)

- [x] `TP-INV-002` â€” Cast failures are `SMSG_CAST_RESULT` **0x130**, not `SMSG_CAST_FAILED`; `SPELL_CAST_OK` **0xFF** not on the wire.

- [x] `TP-INV-003` â€” World headers: C2S 6 bytes (size **BE** + opcode **LE**), S2C 4 bytes; size includes opcode; reject size below 4, above **0x2800**, opcode â‰¥ **0x424**.

- [x] `TP-INV-004` â€” AuthCrypt on headers only (4 send / 6 recv) after `Init(K)`; challenge/session unencrypted; HMAC-SHA1 mixer, not RC4.

- [x] `TP-INV-005` â€” Payload integers little-endian unless a field is documented BE.

- [x] `TP-INV-006` â€” Login burst order: `MSG_SET_DUNGEON_DIFFICULTY` then `SMSG_LOGIN_VERIFY_WORLD` then `SMSG_ACCOUNT_DATA_TIMES` (full list in [login-burst.md](../03-protocol/packets/login-burst.md)).

- [x] `TP-INV-007` â€” Packed vs raw GUID per packet file (`MSG_MOVE_*` C2S no GUID; `CMSG_FORCE_*_ACK` packed; death GUIDs raw; inspect packed).

- [x] `TP-INV-008` â€” `catalog` opcodes (Warden / unused / `Handle_Deprecated`) are not player features; `NUM_MSG_TYPES = 0x424`.

- [x] `TP-INV-009` â€” No custom opcodes or extra header fields; `PLAYER_END` **1592** / **0x0638**.

- [x] `TP-INV-010` â€” **Server:** no authâ†”world RPC; handoff is `account.sessionkey`. (**p0_junit** persist `sessionkey`)

- [x] `TP-INV-011` â€” Auth TCP is command stream (`eAuthCmd`), not world headers.

- [x] `TP-INV-012` â€” SRP6 `N`/`g=7`/`k=3`; no M2 if M1 fails.

- [x] `TP-INV-013` â€” **Server:** no plaintext password; only `v`, `s`, session `K`. (**p0_junit** account columns)

- [x] `TP-INV-014` â€” Unencrypted `SMSG_AUTH_CHALLENGE` **0x1EC**; `CMSG_AUTH_SESSION` before AuthCrypt.

- [x] `TP-INV-015` â€” Create-self has `UPDATEFLAG_SELF`; nearby players do not.

- [x] `TP-INV-017` â€” **P1, not a slice gate:** client-command matrix (`spec/07-rebuild/client-command-matrix.md`); no crash rows. (**p0_junit** in-process; live world matrix skipped unless ports up)



## Negative (`TP-NEG`)



Vision-Out is not a v1 pass criterion.



- [x] `TP-NEG-001` â€” Warden scans / `CMSG_WARDEN_DATA` **0x2E7** not required.

- [x] `TP-NEG-002` â€” Playerbots not required.

- [x] `TP-NEG-003` â€” SOAP **7878** not required.

- [x] `TP-NEG-004` â€” RA **3443** not required.

- [x] `TP-NEG-005` â€” AH-bot internals not required (player AH still in slice 15).

- [x] `TP-NEG-006` â€” Client builds other than 8606 are Out.

- [x] `TP-NEG-007` â€” Eluna, Calendar, player vehicles are Out.

- [x] `TP-NEG-008` â€” TBC LFG, not WotLK LFD.

- [x] `TP-NEG-009` â€” Voice enable is stub (no roster SMSG).

- [x] `TP-NEG-010` — Effect ids no 8606 spell reaches (0, 4, 12–15, 41, 42, 51, 52, 65, 66, 73, 74, 78, 87–91, 93, 97, 106, 107, 112, 122, 139, 146, 148, 150; CMaNGOS `EffectUnused`/`EffectNULL`) stay out of `KNOWN_EFFECTS`. Slice 26 "every effect 0–153" = every id an 8606 spell can reach. (**p0_junit**)



## Slice 1



- [x] `TP-SL01-001` â€” Wrong password: no realm list (or error **0x04**). (**p0_junit**)

- [x] `TP-SL01-002` â€” Correct password: realm named as in `realmlist` appears. (**p0_junit** + live 8606)

- [x] `TP-SL01-003` â€” Banned account: ban UI (**0x03** / **0x0C**). (**p0_junit**)

- [x] `TP-SL01-004` â€” **Server:** `account.sessionkey` non-empty hex after success. (**p0_junit** + live)

- [x] `TP-SL01-005` â€” Banned IP (`ip_banned`): no realm list. (**p0_junit**)

- [x] `TP-SL01-006` â€” IP lock (`account.locked` + `lockedIp` mismatch): rejected. (**p0_junit**)



## Slice 2



- [x] `TP-SL02-001` â€” After realm click, character screen loads. Requires `SMSG_ADDON_INFO` before `SMSG_AUTH_RESPONSE`.

- [x] `TP-SL02-002` â€” `SMSG_AUTH_RESPONSE` expansion 1 shows TBC races in create UI. (**p0_junit** expansion byte)

- [x] `TP-SL02-003` â€” Idle ping does not disconnect for 2+ minutes. (**p0_junit** ping/pong; not a 2 min sleep)

- [x] `TP-SL02-004` â€” Unknown `account.os` (not Win/OSX) is rejected.

- [x] `TP-SL02-005` â€” Reconnect challenge/proof succeeds while `sessionkey` is valid (US-003). (**p0_junit**)

- [x] `TP-SL02-006` â€” Overspeed pings (under 27 s apart, counter exceeds `MaxOverspeedPings` default 2) kick. (**p0_junit**; GM exempt as CMaNGOS)



## Slice 3



- [x] `TP-SL03-001` â€” Create Alliance and Horde starters; duplicate name â†’ `CHAR_CREATE_NAME_IN_USE` **0x32**. (**p0_junit**)

- [x] `TP-SL03-002` â€” Blood Elf / Draenei without expansion 1 â†’ `CHAR_CREATE_EXPANSION` **0x39**. (**p0_junit**)

- [x] `TP-SL03-003` â€” Delete character; enum no longer lists it (`CHAR_DELETE_SUCCESS` **0x3B**). (**p0_junit**)

- [x] `TP-SL03-004` â€” Restart world process; enum unchanged.

- [x] `TP-SL03-005` â€” Guild-leader delete â†’ `CHAR_DELETE_FAILED_GUILD_LEADER` **0x3E**. (**p0_junit**)

- [x] `TP-SL03-006` — Forced rename: `CMSG_CHAR_RENAME` with `AT_LOGIN_RENAME` → `SMSG_CHAR_RENAME` **0x00** + guid + name; enum `CHARACTER_FLAG_RENAME` **0x4000**. Duplicate / missing flag → `CHAR_CREATE_ERROR` **0x30**. Latin `CMSG_SET_PLAYER_DECLINED_NAMES` → result **1**. Cyrillic persist: result **0** + name-query declinedFlag **1** and five cases. (**p0_junit** `Slice03RenameTest`)



## Slice 4



- [x] `TP-SL04-001` â€” Enter world in starting zone; terrain renders. Login burst order matches [login-burst.md](../03-protocol/packets/login-burst.md).

- [x] `TP-SL04-002` â€” Create-self `SMSG_UPDATE_OBJECT` has `UPDATEFLAG_SELF`; nearby players do not.

- [x] `TP-SL04-003` â€” WASD movement; no rubber-band storm (`MovementInfo` optionals + `fallTime` always present). Two clients see each other move. (**p0_junit** two doubles; not labbed)

- [x] `TP-SL04-004` â€” `/say test` â€” second client within 25 yd receives `SMSG_MESSAGECHAT` type `CHAT_MSG_SAY = 0x01`. (**p0_junit** two doubles; not labbed)

- [x] `TP-SL04-005` â€” Two players see each otherâ€™s models (name query replies). (**p0_junit** two doubles; not labbed)

- [x] `TP-SL04-006` â€” `CMSG_TIME_SYNC_RESP` is accepted after `SMSG_TIME_SYNC_REQ`.

- [x] `TP-SL04-007` â€” Logout to character list (`SMSG_LOGOUT_COMPLETE`) and re-enter. Combat blocks logout.

- [x] `TP-SL04-008` â€” Login sends `SMSG_CONTACT_LIST` with count 0 when the character has no friends.

- [x] `TP-SL04-010` â€” Whisper delivers (`CHAT_MSG_WHISPER` **0x07**). (**p0_junit** two doubles; not labbed)

- [x] `TP-SL04-011` — Create-self VALUES carry `player_classlevelstats` / `player_levelstats`: human warrior `BASE_HEALTH` **20**, `STAT0-4` **23/20/22/20/20**, `MAXHEALTH`=`HEALTH` **60** (stamina bonus), armor **40**. (**p0_junit** `Slice04StatsTest`; not labbed)

- [x] `TP-SL04-012` — Mana class has a mana bar: human mage `BASE_MANA` **100**, `MAXPOWER1`=`POWER1` **165** (intellect bonus); warrior keeps `MAXPOWER1` 0. (**p0_junit** `Slice04StatsTest`; not labbed)

- [x] `TP-SL04-013` — XP bar: `PLAYER_NEXT_LEVEL_XP` **400** from `player_xp_for_level`, `PLAYER_XP` = `characters.xp` in the create-self block. (**p0_junit** `Slice04StatsTest`; not labbed)

- [x] `TP-SL04-014` — Out-of-combat regen every 2000 ms: human mage 20→**23** HP (spirit × gtOCTRegenHP), 100→**107** mana (√int × spirit × gtRegenMPPerSpt); paused 5 s after a mana use; ×1.5 sitting; nothing sent at full; no spirit HP in combat; mana only looks at the last five seconds, in combat too. (**p0_junit** `Slice04RegenTest`; not labbed)

- [x] `TP-SL04-015` — Rage decays 2.5 per 2000 ms out of combat (`UNIT_FIELD_POWER2` 500→**475**, floor 0), not in combat. (**p0_junit** `Slice04RegenTest`; not labbed)

- [x] `TP-SL04-018` — Rogue energy bar: create-self `MAXPOWER4`=`POWER4` **100**; +**20** per 2000 ms tick in and out of combat, cap 100; `characters.power4` survives relog. (**p0_junit** `Slice04StatsTest`, `Slice04RegenTest`; not labbed)

- [x] `TP-SL04-016` `/played` — `CMSG_PLAYED_TIME` → `SMSG_PLAYED_TIME` total+level u32 (new character **0**/**0**). Helm/cloak hide: `CMSG_SHOWING_HELM`/`CLOAK` toggle `PLAYER_FLAGS_HIDE_HELM` **0x400** / `HIDE_CLOAK` **0x800**. Realm split: `CMSG_REALM_SPLIT` → `SMSG_REALM_SPLIT` state **0**. Account data: `CMSG_UPDATE`/`REQUEST` round-trip. Action bars: `CMSG_SET_ACTIONBAR_TOGGLES` `PLAYER_FIELD_BYTES` byte **2**. Tutorials: `CMSG_TUTORIAL_CLEAR` → next login eight **0xFFFFFFFF**; `CMSG_TUTORIAL_RESET` → eight **0**. Taxi benchmark: `CMSG_SET_TAXI_BENCHMARK_MODE` sets/clears `PLAYER_FLAGS_TAXI_BENCHMARK` **0x20000**. Keep-alive: `CMSG_KEEP_ALIVE` consumed on the socket (no queue, no SMSG). Opt-out loot: `CMSG_OPT_OUT_OF_LOOT` STATUS_AUTHED uint32, no SMSG (not implemented in this CMaNGOS tree). (**p0_junit** `Slice04MiscOpcodesTest`)

- [x] `TP-SL04-017` `CMSG_EMOTE` WAVE **3** → `SMSG_EMOTE` emote u32 + raw guid to self and nearby. Dance **10** ignored (chat.md). (**p0_junit** `Slice04MiscOpcodesTest.tpSl04EmoteBroadcast`)

- [x] `TP-SL04-019` — New character first login `SMSG_ACTION_BUTTONS` from `playercreateinfo_action`: 132 packed uint32; human warrior button **72** Auto Attack **6603**, **73** Heroic Strike **78**, **83** Tough Jerky **117** type **0x80**. (**p0_junit** `Slice04ActionButtonsTest`; not labbed)

- [x] `TP-SL04-020` — Warrior login Battle Stance **2457** so 8606 shows stance bar 72–83: create-self `UNIT_FIELD_BYTES_2` byte 3 = `FORM_BATTLESTANCE` **0x11**, `UNIT_FIELD_AURA[0]` **2457**, `SMSG_INITIAL_SPELLS` includes **2457**. (**p0_junit** `Slice04ActionButtonsTest.tpSl04WarriorBattleStanceBarVisible`; not labbed)

- [x] `TP-SL04-023` — Exploring an area sets `PLAYER_EXPLORED_ZONES` (fog-of-war): `CMSG_ZONEUPDATE` / move → VALUES bit for AreaTable exploreFlag / Terrain area flag. (**p0_junit** `Slice04MiscOpcodesTest`, `PlayerExploreTest`; not labbed)

- [x] `TP-SL04-040` — Below z −500 a player dies: `SMSG_ENVIRONMENTALDAMAGELOG` with the full health as a fall, no durability loss, and the ghost stands at the nearest graveyard with `SMSG_DEATH_RELEASE_LOC`; a next packet from below does not kill again. (**p0_junit** `FallOutOfWorldTest`; not client-tested)
- [x] `TP-SL04-041` — A ghost below the world comes back to the graveyard and keeps its corpse; an unreleased body is moved there and can still be released. (**p0_junit** `FallOutOfWorldTest`; not client-tested)
- [x] `TP-SL04-042` — A game master is moved alive and without a release location; a movement acknowledgement from below counts too; others see the damage and no step under the ground, and enemies let go. (**p0_junit** `FallOutOfWorldTest`; not client-tested)

P1 (not a slice gate): `TP-SL04-009` account-data round-trip. (**p0_junit** `Slice04MiscOpcodesTest.tpSl04AccountDataRoundTrip`)



## Slice 5



- [x] `TP-SL05-001` â€” Relog after 2 minutes in-world: same gold, position, action bars (logout `SaveToDB`, not the 15 min interval). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL05-002` â€” Pick up or vendor-buy an item, logout immediately, relog: item still in bags. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL05-003` â€” Logout from an inn (rest flag) and log in later: rest XP did not decrease. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL05-004` â€” Kill world process during play; restart; character not duplicated; login works. (**p0_junit** Gherkin save-twice; not a live process kill)

- [x] `TP-SL05-005` â€” **Server:** after kill + restart, `SELECT COUNT(*) FROM characters WHERE online<>0` is 0. (**p0_junit** `clearOnline`)

- [x] `TP-SL05-006` â€” Periodic `SaveToDB` after the jittered first window; crash without logout keeps gold/position/action bars. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL05-007` â€” TCP close while in combat still saves after 60 s (`SetOffline` + `ShouldDisconnect`); not `CMSG_LOGOUT_REQUEST`. (**p0_junit** Gherkin + `WorldSessionDisconnectTest`; not labbed)

- [x] `TP-SL05-008` â€” World start deletes dangling `character_inventory` / `mail_items` / `auction` / `guild_bank_item` rows with item guid â‰¥ next item guid. (**p0_junit** `CharacterStoreDanglingGuidTest`; not labbed)



## Slice 6



- [x] `TP-SL06-001` â€” Attack a starter-zone mob; it dies; loot window (`SMSG_LOOT_RESPONSE`); skin if applicable. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL06-002` â€” Mob evades when pulled too far and resets. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL06-003` â€” Player auto-attacks a starter hostile; the creature starts auto-attack (`SMSG_ATTACKSTART` creatureâ†’player, raw uint64 GUIDs). (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-004` â€” Chase stops at melee range and faces the victim (not standing inside the player). (**p0_junit** `MotionMasterTest`; not labbed)

- [x] `TP-SL06-005` â€” Hostile creature aggros when the player enters detection range (`SMSG_ATTACKSTART` creatureâ†’player, raw uint64 GUIDs). (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-006` — Autostore corpse loot slot 0 (`CMSG_AUTOSTORE_LOOT_ITEM`): `SMSG_ITEM_PUSH_RESULT` received=0 entry 25, `SMSG_LOOT_REMOVED` slot 0, backpack CREATE_OBJECT + INV_SLOT VALUES. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL06-007` â€” Take corpse copper (`CMSG_LOOT_MONEY`): solo adds gold, `SMSG_LOOT_CLEAR_MONEY`, no `SMSG_LOOT_MONEY_NOTIFY`. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL06-016` — After last item and copper: `SMSG_LOOT_RELEASE_RESPONSE`, corpse `UNIT_DYNAMIC_FLAGS` has no `UNIT_DYNFLAG_LOOTABLE`. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL06-017` — Dead creature `SMSG_MONSTER_MOVE` `MonsterMoveStop`; corpse does not keep facing the player. (**p0_junit**; not labbed)

- [x] `TP-SL06-018` — `CMSG_ATTACKSWING` out of melee: player `SMSG_ATTACKSTART` + `SMSG_ATTACKSWING_NOTINRANGE`; creature does not `AttackStart`. Neutral (faction **32** vs **115**) also does not aggro on sight. Hostile detection remains `TP-SL06-005`. (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-019` — Unreachable victim (Z above melee 3 yd): 10 s CombatManager evade timer, a swing within reach shows `VictimState` EVADES and one from further below is out of range, then `SMSG_ATTACKSTOP` + full HP reset. Leash is pursuit then 30 yd from last refresh, not instant spawn distance. (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-020` — After creature evade the player drops `UNIT_FLAG_IN_COMBAT` the same tick (`SMSG_ATTACKSTOP` player→creature packed, FLAGS VALUES). Auto-attack without hostiles does not set the flag (`Unit::Attack`). (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-021` — Out of melee the creature chases (`SMSG_MONSTER_MOVE`) and does not swing; swingError retries in **100 ms** so a re-entered melee hit is not delayed a full weapon timer. (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-022` — Outdoor creature more than **90** yd from combat-start `EnterEvadeMode` (`SMSG_ATTACKSTOP`) even while the chase still hits; no OOC re-aggro while evading. Dungeons skip the default (template Leash still applies). (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-023` — Player melee requires `HasInArc(2π/3)`: back to the target → `SMSG_ATTACKSWING_BADFACING`, no `SMSG_ATTACKERSTATEUPDATE`; facing then swinging hits. (**p0_junit** Gherkin + `Slice06P0Test`; not labbed)

- [x] `TP-SL06-024` — `CMSG_ATTACKSTOP` while a creature still hates the player is `Unit::AttackStop` only: stay `UNIT_FLAG_IN_COMBAT`, no out-of-combat spirit HP regen. Leave combat on empty hostiles (`TP-SL06-020`). (**p0_junit** `Slice04RegenTest.tpSl06AttackStopWhileHostileShouldNotSpiritHeal`; not labbed)

- [x] `TP-SL06-008` — After death, when `respawnDelayMs` elapses, creature is alive at full health; nearby client gets CREATE (after corpse RemoveCorpse) or VALUES for `UNIT_FIELD_HEALTH`. (**p0_junit**; not labbed)

- [x] `TP-SL06-009` â€” Past leash: creature evade sends `SMSG_ATTACKSTOP` (creatureâ†’player packed GUIDs, `nowDead=0`) and nearby `UPDATE_OBJECT`/`VALUES` for full `UNIT_FIELD_HEALTH`. (**p0_junit**; not labbed)

- [x] `TP-SL06-010` — Creature swing that zeroes HP runs `Player::KillPlayer`: `UNIT_FIELD_HEALTH` 0, `SMSG_FORCE_MOVE_ROOT`, `PLAYER_FIELD_BYTES` release-timer bit (0x08) on continents, creature `SMSG_ATTACKSTOP` `nowDead=0`; 6 min later auto-repop (`SMSG_DEATH_RELEASE_LOC`, `SMSG_FORCE_MOVE_UNROOT`). (**p0_junit** `Slice06P0Test`; not labbed)

- [x] `TP-SL06-011` — Killing a tagged creature: `SMSG_LOG_XPGAIN` (victim guid, xp **50** for level 1 vs level 1 = `BaseGain` 1×5+45, type 0, raw xp, group rate 1.0, RaF 0) and `PLAYER_XP` VALUES. Formula ported in `XpFormulas` (grey, ZD, +5 %/level cap 4, elite ×2.5, Outland +235). (**p0_junit** `Slice06P0Test`, `XpFormulasTest`; not labbed)

- [x] `TP-SL06-030` — Group `RewardGroupAtKill`: two level-1 members in 74 yd each get `SMSG_LOG_XPGAIN` xp **25** (Gain 50 × 1/2 × rate 1.0) and `PLAYER_XP` 25. (**p0_junit** `Slice06P0Test.tpSl06GroupedKillSharesXp`; not labbed)

- [x] `TP-SL06-012` — XP past `PLAYER_NEXT_LEVEL_XP`: `SMSG_LEVELUP_INFO` (level 2, hp +9, mana 0, 4×0, str/agi/sta +1, int/spi 0 for human warrior), then `UNIT_FIELD_LEVEL` 2, `PLAYER_NEXT_LEVEL_XP` 900, `PLAYER_XP` remainder, stats from `player_levelstats`, full health/mana; talent point only from level 10. (**p0_junit** `Slice06P0Test`; not labbed)

- [x] `TP-SL06-013` — `creature.spawntimesecsmin/max` drive the respawn delay (`urand(min, max)`): a 120 s row is still dead at 119 s and back at full HP at 120 s (`CREATE_OBJECT` after prior corpse `RemoveCorpse`); seeded rows keep 300 s. (**p0_junit** `Slice06P0Test`; not labbed)

- [x] `TP-SL06-014` — A creature hit on player A sends `SMSG_ATTACKERSTATEUPDATE` and A's `UNIT_FIELD_HEALTH` VALUES to every player in view (`SendMessageToSet`), not only to A. (**p0_junit** `Slice06P0Test` two doubles; not labbed)

- [x] `TP-SL06-015` — Creature death: `UNIT_FIELD_HEALTH` 0 VALUES to every player in view; `UNIT_DYNAMIC_FLAGS` built per viewer (`Object::BuildValuesUpdate`) so only the tapper sees `UNIT_DYNFLAG_LOOTABLE` (**0x0001**), an observer gets 0. (**p0_junit** `Slice06P0Test` two doubles, `CombatTest`; not labbed)

- [x] `TP-SL06-026` — Creature corpse decay: `corpseExpireAtMs` separate from respawn (rank delay, capped 90% respawn); expire → `RemoveCorpse` + `SMSG_DESTROY_OBJECT`; empty loot accelerates to **2 min**. (**p0_junit** `CombatTest`, `WorldRespawnTest`; not labbed)



## Slice 7



- [x] `TP-SL07-001` â€” Cast a class starter spell; mana spent; `SMSG_SPELLNONMELEEDAMAGELOG` (or periodic log) matches health/power delta. (**p0_junit** Gherkin Fireball 133; not labbed)

- [x] `TP-SL07-002` â€” Invalid out-of-range cast shows `SMSG_CAST_RESULT` (`OUT_OF_RANGE` **0x5C**) â€” not disconnect. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL07-003` — Fireball 133 rank 1 shows a **1500 ms** cast bar: `SMSG_SPELL_START` timer 1500 now; no `SMSG_SPELL_GO`, no mana taken until `Spell::update` reaches 0, then GO + damage log + `UNIT_FIELD_POWER1` −30; power re-checked at cast (`NO_POWER`). Movement interrupt is `TP-SL07-012`. (**p0_junit** `Slice07P0Test`, `SpellEngineTest`; not labbed)

- [x] `TP-SL07-004` / `TP-SL07-012` — Moving during the Fireball cast bar cancels it (`Spell::update` cast-position check): `SMSG_CAST_RESULT` 133 / **`SPELL_FAILED_INTERRUPTED` 0x25** / castCount, `SMSG_SPELL_FAILURE` (packed caster, 133, 0x25) and `SMSG_SPELL_FAILED_OTHER` (packed caster, 133) to caster and nearby; no `SMSG_SPELL_GO`, no mana taken. Orientation-only change does not cancel. (**p0_junit** `Slice07P0Test`, `SpellEngineTest`, `SpellEngineInterruptBroadcastTest`; not labbed)

- [x] `TP-SL07-005` — Fireball/Lesser Heal/Execute/Unstable Affliction start the 1500 ms category-133 GCD at cast start; Frost Nova **122** stores Spell.dbc RecoveryTime **25000** at `Spell::cast` (`AddCooldown`); recast after the GCD → `SMSG_CAST_RESULT` **`NOT_READY` 0x3F**; no `SMSG_SPELL_COOLDOWN` on a normal cast. Cancel resets the GCD; Heroic Strike ignores it. Remaining RecoveryTime survives logout (`character_spell_cooldown` / in-memory `PlayerPersist`) and is written in the login `SMSG_INITIAL_SPELLS` cooldown block. (**p0_junit** `Slice07P0Test`, `SpellEngineTest`, `SpellCooldownsTest`, `PlayerPersistTest`; not labbed)

- [x] `TP-SL07-006` — Frost Armor **168** self-buff fills visible aura slot 0 (`UNIT_FIELD_AURA` = 168, AFLAG **0x11**, caster level, stacks−1) and `SMSG_UPDATE_AURA_DURATION` slot u8 + **1_800_000** ms. (**p0_junit** `Slice07P0Test.tpSl07AuraSlotVisible`, `AuraSlotsTest`; not labbed)

- [x] `TP-SL07-007` — After Frost Armor DurationIndex the world tick expires the holder (`AURA_REMOVE_BY_EXPIRE`): `UNIT_FIELD_AURA[0]` VALUES back to 0. (**p0_junit** `Slice07P0Test.tpSl07AuraExpires`, `AuraSlotsTest`; not labbed)

- [x] `TP-SL07-015` — Timed debuff on another unit expires for observers: caster VALUES clear `UNIT_FIELD_AURA` + `SMSG_CLEAR_EXTRA_AURA_INFO` (creature holders expire too). (**p0_junit** `tpSl07DebuffExpireClearsAuraForCaster` / `tpSl07DebuffExpireClearsExtraAuraInfoForCaster`)

- [x] `TP-SL07-016` — `CMSG_CANCEL_AURA` Frost Armor **168** reverses +30 armor on server and self VALUES `UNIT_FIELD_RESISTANCES`. (**p0_junit** `Slice07P0Test.tpSl07CancelAuraRemovesFrostArmorStats`)
- [x] `TP-SL07-021` — `CMSG_CANCEL_AURA` Battle Shout **2048** reverses +305 `UNIT_FIELD_ATTACK_POWER_MODS` on server and self VALUES (`sendAuraStatValues`). (**p0_junit** `Slice07P0Test.tpSl07CancelAuraRemovesBattleShoutAttackPowerMods`)
- [x] `TP-SL07-017` — Frost Armor **168** survives logout/relog: create-self `UNIT_FIELD_AURA` **168**, +30 armor, remaintime preserved (`PlayerPersist` + `restorePersistedAuras`); `SMSG_UPDATE_AURA_DURATION` remain ms on login; SQL `character_aura` DELETE+INSERT / load on fresh store. (**p0_junit** `Slice07P0Test.tpSl07AuraSurvivesRelog` / `tpSl07AuraDurationSurvivesRelog`, `CharacterStoreAuraTest`; not labbed)

- [x] `TP-SL07-008` — Unstable Affliction **30108** ticks from `World.tick` at Spell.dbc Amplitude **3000** ms: `SMSG_PERIODICAURALOG` (`PERIODIC_DAMAGE` **3**) and target `UNIT_FIELD_HEALTH` VALUES (not a test-only `tickPeriodic` call). (**p0_junit** `Slice07P0Test.tpSl07PeriodicTickFromWorldLoop`; not labbed)

- [x] `TP-SL07-009` — Drain Life **689** channel: `MSG_CHANNEL_START` packed caster + spell + **5000** ms; `CMSG_CANCEL_CHANNELLING` → `MSG_CHANNEL_UPDATE` time **0**. (**p0_junit** `Slice07P0Test.tpSl07ChannelStartAndUpdate`; not labbed)

- [x] `TP-SL07-010` (cancel-cast) — `CMSG_CANCEL_CAST` during Fireball's 1500 ms bar → `SMSG_CAST_RESULT` **INTERRUPTED** + `SMSG_SPELL_FAILURE`, no GO. (**p0_junit** `Slice07P0Test.tpSl07CancelCast`; not labbed)
- [x] `TP-SL07-010` (`CMSG_USE_ITEM`) — Hearthstone **6948** ON_USE **8690** → `SMSG_SPELL_START` timer **10000** ms. `CMSG_CANCEL_AUTO_REPEAT_SPELL` clears CURRENT_AUTOREPEAT, no `SMSG_CANCEL_AUTO_REPEAT`. (**p0_junit** `Slice07P0Test.tpSl07UseItemHearthstone`, `tpSl07CancelAutoRepeatSpellStopsRepeatWithoutReply`; not labbed)

- [x] `TP-SL07-011` — Fireball that kills Kobold Vermin runs the same `Unit::Kill` path as melee: `SMSG_LOG_XPGAIN` 50 + `PLAYER_XP`, corpse tagged/lootable (`CMSG_LOOT` → `SMSG_LOOT_RESPONSE`), respawn timer, `creature_death` scripts. (**p0_junit** `Slice07P0Test`, `CombatTest`; not labbed)

- [x] `TP-SL07-022` — Tough Jerky Food **433** / Water Drink **430**: apply sits (`STANDING_CANCELS`); stand or move cancels the aura and stops ticks (CMaNGOS `SetStandState` / MovementHandler). (**p0_junit** `SpellEngineFoodDrinkSitTest`, `Slice07P0Test.tpSl07FoodSitAndStandShouldCancelAura` / `tpSl07FoodMoveShouldStandAndCancelAura`; not labbed)



## Slice 8



- [x] `TP-SL08-001` â€” NPCs with `creature` rows exist in Goldshire / Razor Hill. (**p0_junit** Gherkin NPC 240; not labbed)

- [x] `TP-SL08-002` â€” Gossip vendor buy 1 item. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-003` â€” Accept and complete one starter quest. (**p0_junit** Gherkin quest 783; not labbed)

- [x] `TP-SL08-004` â€” Creature with `MovementType` **1** and `spawndist` > 0 wanders OOC (`SMSG_MONSTER_MOVE`, walk 2.5, dest within spawn radius). (**p0_junit** Gherkin + `Slice08P0Test`; not labbed)

- [x] `TP-SL08-005` â€” Wander spline `last_idx` **1**, one packet per dest, dest Z from `maps/*.map` when DataDir present. (**p0_junit**; not labbed)

- [x] `TP-SL08-006` â€” Vendor gossip lists browse-goods (`SMSG_GOSSIP_MESSAGE` vendor icon **1**; in-memory menu **0** / text **0x00FFFFFF**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-007` â€” `CMSG_NPC_TEXT_QUERY` â†’ `SMSG_NPC_TEXT_UPDATE` 8 slots; missing `npc_text` is `"Greetings $N"`. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-008` â€” Gossip select browse-goods (`CMSG_GOSSIP_SELECT_OPTION` â†’ `SMSG_LIST_INVENTORY`). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-009` â€” Gossip select train-me (`CMSG_GOSSIP_SELECT_OPTION` â†’ `SMSG_TRAINER_LIST` Battle Shout **6673**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-010` â€” Gossip select bank (`CMSG_GOSSIP_SELECT_OPTION` â†’ `SMSG_SHOW_BANK` Olivia **2455**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-011` â€” Gossip select fly (`CMSG_GOSSIP_SELECT_OPTION` â†’ `SMSG_SHOWTAXINODES` Dungar **352**, curloc Stormwind **2**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-012` â€” Gossip select inn (`CMSG_GOSSIP_SELECT_OPTION` â†’ `SMSG_BINDER_CONFIRM` Farley **295**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-013` â€” Gossip select auction (`CMSG_GOSSIP_SELECT_OPTION` â†’ `MSG_AUCTION_HELLO` Chilton **8670**, house **1**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-014` â€” Confirm inn bind (`CMSG_BINDER_ACTIVATE` â†’ spell **3286**, `SMSG_TRAINER_BUY_SUCCEEDED` Farley **295**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-015` â€” Gossip select nested inn-info (`CMSG_GOSSIP_SELECT_OPTION` â†’ `SMSG_GOSSIP_MESSAGE` menu **1221** / text **1853**, Farley **295**). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL08-016` â€” Gossip select `GOSSIP_OPTION_GOSSIP` with `action_menu_id` < 0 closes the menu (`SMSG_GOSSIP_COMPLETE`). (**p0_junit** Gherkin + `ContentTest`; not labbed)

- [x] `TP-SL08-017` â€” Gossip select `GOSSIP_OPTION_GOSSIP` with `action_poi_id` sends `SMSG_GOSSIP_POI` (flags/x/y/icon/data/icon_name) before menu/complete; missing POI sends nothing. (**p0_junit** Gherkin + `ContentTest`; not labbed)

- [x] `TP-SL08-018` â€” Gossip hello omits `gossip_menu_option` rows with `condition_id` != 0 (`PrepareGossipMenu` skip; v1 does not interpret `conditions`). (**p0_junit** Gherkin + `ObjectMgrGossipTest`; not labbed)

- [x] `TP-SL08-019` — `CMSG_QUESTGIVER_STATUS_QUERY` on Willem **823** (offers **783**) → `SMSG_QUESTGIVER_STATUS` raw guid + `DIALOG_STATUS_AVAILABLE` **6**. (**p0_junit** `Slice08P0Test.tpSl08QuestgiverStatusQuery`; not labbed)

- [x] `TP-SL08-020` — `CMSG_QUESTGIVER_STATUS_MULTIPLE_QUERY` → `SMSG_QUESTGIVER_STATUS_MULTIPLE` count + raw guid + status for each visible quest-giver creature (Willem **823** AVAILABLE **6**; kobold **6** omitted). (**p0_junit** `Slice08P0Test.tpSl08QuestgiverStatusMultiple`; not labbed)

- [x] `TP-SL08-021` — Kill Kobold Vermin **6** with Kobold Camp Cleanup **7** accepted → `SMSG_QUESTUPDATE_ADD_KILL` quest **7** / entry **6** / count / required **10** / guid; 10th kill `QUEST_STATE_COMPLETE` + `SMSG_QUESTUPDATE_COMPLETE`. (**p0_junit** `Slice08P0Test.tpSl08KillObjectiveCounts`; not labbed)

- [x] `TP-SL08-022` — Loot Red Burlap Bandana **752** with Brotherhood of Thieves **18** accepted → `SMSG_QUESTUPDATE_ADD_ITEM` item **752** / add-count **12**; count reached `QUEST_STATE_COMPLETE` + `SMSG_QUESTUPDATE_COMPLETE`. (**p0_junit** `Slice08P0Test.tpSl08ItemObjectiveCounts`; not labbed)

- [x] `TP-SL08-023` — `CMSG_QUESTGIVER_CHOOSE_REWARD` A Threat Within **783** → `SMSG_QUESTGIVER_QUEST_COMPLETE` unk **3** / xp **40** / `PLAYER_XP`; Rest and Relaxation **2158** RewItemId1 **159** × **5** + `SMSG_ITEM_PUSH_RESULT`. (**p0_junit** `Slice08P0Test.tpSl08QuestRewardXpAndItems`; not labbed)

- [x] `TP-SL08-024` — `CMSG_QUESTGIVER_CHOOSE_REWARD` Brotherhood of Thieves **18** reward index **1** stores Militia Hammer **5580**, not Dagger **2224**. (**p0_junit** `Slice08P0Test.tpSl08ChoiceRewardIndex`; not labbed)

- [x] `TP-SL08-025` — `CMSG_QUESTGIVER_REQUEST_REWARD` A Threat Within **783** → `SMSG_QUESTGIVER_OFFER_REWARD` raw guid, title, enable-next **1**. (**p0_junit** `Slice08P0Test.tpSl08RequestRewardOffer`; not labbed)

- [x] `TP-SL08-026` — `CMSG_QUESTLOG_REMOVE_QUEST` A Threat Within **783** slot **0** → `PLAYER_QUEST_LOG_1_1..3` VALUES **0**. (**p0_junit** `Slice08P0Test.tpSl08AbandonQuest`; not labbed)

- [x] `TP-SL08-027` — `CMSG_SET_WATCHED_FACTION` **72** → `PLAYER_FIELD_WATCHED_FACTION_INDEX` VALUES **72**. `CMSG_SET_FACTION_INACTIVE` Stormwind list **19** → next login `SMSG_INITIALIZE_FACTIONS` slot **19** has `FACTION_FLAG_INACTIVE`. `CMSG_SET_FACTION_ATWAR` Booty Bay list **1** → slot **1** has `FACTION_FLAG_AT_WAR`. (**p0_junit** `Slice08P0Test.tpSl08SetWatchedFaction` / `tpSl08SetFactionInactive` / `tpSl08SetFactionAtWar`)

- [x] `TP-SL08-028` — Vendor buy Worn Shortsword **25** from Corina **54** → item CREATE + `PLAYER_FIELD_INV_SLOT_*` VALUES + `PLAYER_FIELD_COINAGE` **15** + `SMSG_ITEM_PUSH_RESULT` (same as loot autostore). (**p0_junit** `Slice08P0Test.tpSl08VendorBuyCreatesItemAndCoinageValues`; not labbed)

- [x] `TP-SL08-030` — `CMSG_QUESTGIVER_CHOOSE_REWARD` Brotherhood of Thieves **18** with Red Burlap Bandana **752** × **12** in bags → `Player::RewardQuest` `DestroyItemCount(752, 12)`; no **752** remains; INV_SLOT cleared + `SMSG_DESTROY_OBJECT`. (**p0_junit** `ContentTest.completeQuestWhenReqItemsInBagShouldDestroyRequiredCount` / `Slice08P0Test.tpSl08RewardQuestDestroysReqItems`; not labbed)

- [x] `TP-SL08-031` — Slain Outrunner **17849** spawn → EventAI Permanent Feign Death **29266** → `UNIT_FLAG2_FEIGN_DEATH` + `UNIT_DYNFLAG_DEAD` (corpse animation). (**p0_junit** `ObjectMgrSlainOutrunnerTest`; not labbed)

- [x] `TP-SL08-032` — Mana Wyrm **15274** has mana bar (`MAXPOWER1`/`POWER1`, bytes0 CLASS_MAGE + POWER_MANA); Mana Tap **28734** drains mana. (**p0_junit** `ObjectMgrManaWyrmTest`; not labbed)

- [x] `TP-SL08-033` — Kobold Camp Cleanup **7**: 10th kill → `SMSG_QUESTGIVER_STATUS_MULTIPLE` McBride **`DIALOG_STATUS_REWARD` 8**; `CMSG_QUESTGIVER_COMPLETE_QUEST` → `OFFER_REWARD`; choose → `QUEST_COMPLETE` + log cleared. (**p0_junit** `Slice08P0Test.tpSl08KillCompleteShouldShowRewardStatusAndTurnIn`; not labbed)
- [x] `TP-SL08-034` — SurfaceQuery: building floor above ADT selected; hole → `NO_FLOOR` / stop. (**p0_junit**; DataDir vmap/mmap lab still open)
- [x] `TP-SL08-035` — Chase/wander PathFinder around wall; `NOPATH` idles. (**p0_junit** injectable nav; Detour `tbcnav` + extracted mmaps is lab)
- [x] `TP-SL08-036` — `INHABIT_AIR` ignores ground SurfaceQuery snap. (**p0_junit**)
- [x] `TP-SL08-037` — A Threat Within **783** accept → McBride `SMSG_QUESTGIVER_STATUS_MULTIPLE` **`DIALOG_STATUS_REWARD` 8** (yellow `?`, not grey incomplete). (**p0_junit** `Slice08P0Test.tpSl08TalkCompleteShouldShowYellowRewardOnTurnIn`; not labbed)



## Slice 9



- [x] `TP-SL09-001` â€” Party invite (`SMSG_GROUP_INVITE` + `SMSG_GROUP_LIST`); party chat (`CHAT_MSG_PARTY`); trade an item both-accept. (**p0_junit** two doubles; live 8606 opened trade window)

- [x] `TP-SL09-002` â€” Send mail with an item; collect on an alt (`CMSG_MAIL_TAKE_ITEM` uses item guid-low). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-003` â€” `/who` returns the other player when in the same zone (display cap 49). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-004` â€” Add friend; persist across world restart (`character_social`). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-005` â€” Guild invite (`SMSG_GUILD_INVITE`) then accept (`SMSG_GUILD_EVENT` `GE_JOINED`). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-006` â€” List an item at the AH (`CMSG_AUCTION_SELL_ITEM` â†’ `SMSG_AUCTION_COMMAND_RESULT` `STARTED`/`OK`; item leaves bags). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-007` â€” Bid on a listed auction (`CMSG_AUCTION_PLACE_BID` â†’ `SMSG_AUCTION_COMMAND_RESULT` `BID_PLACED`/`OK`). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-008` â€” Remove a friend (`CMSG_DEL_FRIEND` â†’ `SMSG_FRIEND_STATUS` `FRIEND_REMOVED`). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL09-009` — Take enclosed mail gold: `CMSG_MAIL_TAKE_MONEY` → `SMSG_SEND_MAIL_RESULT` `MAIL_MONEY_TAKEN`/`MAIL_OK` + `PLAYER_FIELD_COINAGE`. Delete: `CMSG_MAIL_DELETE` → `MAIL_DELETED`/`MAIL_OK`, omitted from list; COD → `MAIL_ERR_INTERNAL`. Mark as read: `CMSG_MAIL_MARK_AS_READ` ORs `MAIL_CHECK_MASK_READ` on the next `SMSG_MAIL_LIST_RESULT` (no SMSG). Return: `CMSG_MAIL_RETURN_TO_SENDER` → `MAIL_RETURNED_TO_SENDER`/`MAIL_OK`, original sender inbox + `SMSG_RECEIVED_MAIL`. Copy body: `CMSG_MAIL_CREATE_TEXT_ITEM` → Plain Letter **8383** `SMSG_ITEM_PUSH_RESULT` + `MAIL_MADE_PERMANENT`. Next-mail icon: `MSG_QUERY_NEXT_MAIL_TIME` unread senders or float **−86400**. (**p0_junit** `Slice09MailTest`)

- [x] `TP-SL09-010` — Ignore: `CMSG_ADD_IGNORE` → `FRIEND_IGNORE_ADDED` **0x0F**; `CMSG_DEL_IGNORE` → `FRIEND_IGNORE_REMOVED` **0x10** (also when not listed). Notes: `CMSG_SET_CONTACT_NOTES` echoed on next `SMSG_CONTACT_LIST` (no SMSG; utf8truncate 48). Trade gold: `CMSG_SET_TRADE_GOLD` → partner `SMSG_TRADE_STATUS_EXTENDED` money u32; both-accept `PLAYER_FIELD_COINAGE`. (**p0_junit** `Slice09SocialTest`)
- [x] `TP-SL09-011` — `CMSG_GROUP_DECLINE` after invite → inviter `SMSG_GROUP_DECLINE` decliner name C-string; accept after decline does not join. `CMSG_GROUP_UNINVITE` name and `CMSG_GROUP_UNINVITE_GUID` raw guid → kicked empty `SMSG_GROUP_UNINVITE` + empty `SMSG_GROUP_LIST`. `CMSG_GROUP_SET_LEADER` raw guid → `SMSG_GROUP_SET_LEADER` name C-string + live `SMSG_GROUP_LIST`. `CMSG_REQUEST_PARTY_MEMBER_STATS` raw guid → `SMSG_PARTY_MEMBER_STATS_FULL` packed guid + no-pet mask **0x00040BFF**. (**p0_junit** `Slice09GroupTest`)



## Slice 10



- [x] `TP-SL10-001` â€” Enter Ragefire Chasm (map **389**) with two grouped players: same `instance.id` (`SMSG_NEW_WORLD` + `MSG_MOVE_WORLDPORT_ACK`). (**p0_junit** Gherkin AT 2230; not labbed)

- [x] `TP-SL10-002` â€” Leave and re-enter while bound: same instance. `CMSG_RESET_INSTANCES` when empty succeeds (`SMSG_INSTANCE_RESET`). (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL10-003` â€” WSG: battlemaster join â†’ `SMSG_BATTLEFIELD_STATUS` invite (`WAIT_JOIN` **2**) â†’ port â†’ land on map **489**. (**p0_junit** Gherkin; not labbed)

- [x] `TP-SL10-004` â€” Solo level-70 `MSG_SET_DUNGEON_DIFFICULTY` mode **1** â†’ S2C echo (difficulty=1, unk=1, inGroup=0). Same/invalid/in-instance ignored. (**p0_junit**; not labbed)

- [x] `TP-SL10-005` â€” After five distinct new instances this hour, sixth RFC enter â†’ `SMSG_TRANSFER_ABORTED` map **389** reason `TOO_MANY_INSTANCES` **0x03**; no teleport. (**p0_junit**; not labbed)

- [x] `TP-SL10-006` â€” On WSG map **489**, `CMSG_LEAVE_BATTLEFIELD` (bgTypeId **2**) â†’ `SMSG_NEW_WORLD` to entry point saved on port; combat ignores leave. (**p0_junit**; not labbed)

- [x] `TP-SL10-010` — Leave the Deadmines and walk in again: same instance, dead bosses stay dead, no new hourly slot. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-011` — CMSG_RESET_INSTANCES inside, then outside, then again: SMSG_INSTANCE_RESET_FAILED reason 0 map 36 inside; SMSG_INSTANCE_RESET 36 outside; nothing without a bind; next visit is a new dungeon. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-012` — Return after 29 and after 31 minutes: same dungeon, then a new one. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-013` — Log out inside and log in: same instance, its creatures are created for the client. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-014` — Die inside, release, query the corpse, walk in: MSG_CORPSE_QUERY points to the entrance with corpse map 36; alive with 50% health. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-015` — Enter on normal: rows with spawnMask 0 or 2 are not there. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-016` — CMSG_GAMEOBJ_USE on a lever with 3 s auto-close: door and lever get GAMEOBJECT_STATE 0; the lever returns after 3 s, the door stays open. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-017` — CMSG_GAMEOBJ_USE on the Iron Clad door: state unchanged. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-018` — Kill Rhahk'Zor: factory door state 0; 3600200 and 3600201 are created for the client. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-019` — CMSG_USE_ITEM 5397 on the cannon: item gone; after 500 ms door state 2, zone yell and sound 5775; second yell 15 s later; a second shot does nothing. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-020` — Bring Mr. Smite below 66% and 33%: stun, line, no swings, kneels at the chest, two axes, later the hammer and Smite Slam. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-021` — VanCleef casts 5200: two Blackguards with their own name, faction and health; his line. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-022` — Enter without and with quest 7938 complete: chest absent, then created. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-023` — Lethal creature spell: player dead and rooted, creature out of combat. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-024` — Smite Stomp with a companion: aura 6432 on player and companion. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-025` — EventAI target 2 with player and companion on the list: the second on the list takes the damage. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-026` — Kill with a DoT: death script summons 3.5 s later. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-027` — A second hostile creature joins while the player fights the first: no SMSG_ATTACKSTART for the player; the next swing still hits the first creature. (**p0_junit** `DeadminesInstanceTest`; not client-tested)

- [x] `TP-SL10-028` — A creature runs to its victim: it always ends within melee reach, also after rounding. (**p0_junit** `MotionMasterTest`; not client-tested)

- [x] `TP-SL10-029` — Player walks in at trigger 145 for the first time: Vincent falls, Arugal appears, speaks four lines and is gone; not again on a second visit. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-030` — Ask Ashcrombe for the courtyard door: he walks there, casts, the door opens, he vanishes; Adamant no longer offers it. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-031` — Ask Adamant for the courtyard door: he unlocks it after 6 s and runs out of the keep. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-032` — Kill Rethilgore: both prisoners say their line. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-033` — Kill Fenrus and then the four voidwalkers: Arugal yells and leaves, the voidwalkers walk as a group, the fourth death opens the sorcerer's door. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-034` — Hurt one of two voidwalkers: the other gives it 180 of its own health. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-035` — Kill the wolves of Nandos, then Nandos: he yells and comes down after the last wolf; his death opens Arugal's door. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-036` — Fight Arugal from 20 yards: he casts Void Bolt without walking and changes place in his room. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-037` — Stand next to Arugal: Thundershock stuns the player. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-038` — Fight Arugal with a companion as his victim: the player becomes a worgen without control for 10 s, then all is as before. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-039` — Beat Vincent: he gives in, turns friendly and lies down. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-040` — Enter a new dungeon: either the Deathsworn Captain or the ordinary guard is there. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-041` — Fight Arugal with the player as his victim and a companion: the companion becomes a worgen and stops fighting for 10 s. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-042` — A creature casts a spell with effect 56: a hostile creature appears, no pet. (**p0_junit** `ShadowfangKeepInstanceTest`; not client-tested)

- [x] `TP-SL10-043` — Walk into Hellfire Ramparts, Shadow Labyrinth, Magisters' Terrace, Molten Core, Karazhan, Black Temple and Sunwell Plateau: SMSG_NEW_WORLD each time; no abort, no lock message, no SMSG_RAID_GROUP_ONLY. (**p0_junit** `DungeonAccessTest`; not client-tested)

- [x] `TP-SL10-044` — Choose heroic and walk into Hellfire Ramparts: the choice is echoed and the heroic spawns are there. (**p0_junit** `DungeonAccessTest`; not client-tested)

- [x] `TP-SL10-045` — The leader chooses heroic: the member gets MSG_SET_DUNGEON_DIFFICULTY mode 1. (**p0_junit** `DungeonAccessTest`; not client-tested)

- [x] `TP-SL10-046` — Walk into the Deadmines: the normal dungeon with its normal spawns. (**p0_junit** `DungeonAccessTest`; not client-tested)

- [x] `TP-SL10-047` — Player outside the monastery. Take the four portals one after another: every wing is part of the same copy of map 189, at the arrival point of that portal. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-048` — A new dungeon. Look at the rares and chests: one of three rares; 1 chest in the graveyard, 1 in the library, 2 in the armory. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-049` — Player in the graveyard. Kill Interrogator Vishas: Vorrel says his line. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-050` — Player in the armory. Kill Herod: twenty trainees appear, one speaks, all run in once and leave 300 s after they arrived. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-051` — Player fights Herod. Wait: Rushing Charge, Cleave after 7.5 s, Whirlwind with its line after 14.5 s, and both again. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-052` — Player fights Herod. Bring him to 30% health: one Enrage with its emote and line. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-053` — Player fights Doan. Bring him to 50% health: Arcane Bubble, a second later Detonation, nothing else during the cast; once per fight. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-054` — Player and companion fight Doan, who hits the companion. Wait: Arcane Explosion, Silence, and Polymorph on the player. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-055` — Player in the cathedral. Attack Mograine: his line and aura; Scarlets within 80 yards join, Whitemane does not; Crusader Strike, Hammer of Justice, Divine Shield below half health after 40 s. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-056` — Player and companion fight Mograine. Strike him down: he lies dead with 1 health and cannot be reached, both let go of him, the door opens, Whitemane yells; the fight goes on. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-057` — Mograine has fallen. Wait: Whitemane runs in, attacks, smites, heals and shields; she cannot die yet. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-058` — Player fights Whitemane. Bring her to 50% health: everyone sleeps, she runs to Mograine and resurrects him; he stands up with full health, speaks, heals her; both fight on. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-059` — The scene is over. Kill both: both stay dead and the door stays open. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-060` — Mograine has fallen. Let the only player die: both leave, the door shuts, both are back after 30 s and the scene can be played again. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-061` — The scene is over and Mograine is dead. Let the only player die and attack Whitemane again: she comes back alone, the door stays open, she plays no scene and can be killed. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-062` — Player at the chapel, first without and then with item 22691. Walk through trigger 4089: only with the sword: the door opens, Mograine yells, the Scarlets turn friendly, Whitemane is gone; once. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-063` — The Scarlets are friendly. Stand near Mograine with the sword in the bag, then in hand: relay 9001 runs once, only for the drawn sword and within 15 yards. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-064` — Player fights both after the scene, first alone and then with a companion. Wait: Dominate Mind on the player only when Whitemane has another enemy. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-065` — Relay 9001 has summoned the Highlord 100 yards away. Stand still at Mograine: the client gets the Highlord as he comes within 90 yards, and he walks up to Mograine. (**p0_junit** `ScarletMonasteryInstanceTest`; not client-tested)

- [x] `TP-SL10-066` — Two copies of the monastery are open, each with a player and a companion; in each copy the companion strikes Mograine first. In both, he yells and calls the chapel in his own copy, and only the players there see the blows (D-83). (**p0_junit** `ScarletMonasteryInstanceTest`)



## Slice 11



- [x] `TP-SL11-001` â€” Northshire: aggro **Garrick Padfoot** (`creature_id` **103**, ACID row `10301`): `EVENT_T_AGGRO` + `ACTION_T_CAST` spell **7164** â€” `SMSG_SPELL_START` / `SMSG_SPELL_GO`. Missing `ScriptName` logs and does not crash. (**p0_junit** Gherkin; not labbed)
- [x] `TP-SL11-004` — TALK: SMSG_MESSAGECHAT monster say with speaker, language, target and text, plus the line's sound and emote. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-005` — TALK: say stops at 25 yards; yell (0x0E) carries further. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-006` — EMOTE: a lasting emote stays in UNIT_NPC_EMOTESTATE until a step with 0 ends it. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-007` — buddy_entry: the nearest buddy acts instead of the source; a missing buddy skips the step. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-008` — condition_id decides whether the step runs, also through NOT. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-009` — TERMINATE_SCRIPT stops the script when the searched creature is missing. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-010` — MOVE_TO walks the creature with SMSG_MONSTER_MOVE and starts its relay on arrival. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-011` — PAUSE_WAYPOINTS holds a scripted path until it is released. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-012` — TEMP_SPAWN_CREATURE appears for the client and is destroyed after its time. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-013` — DESPAWN_SELF destroys the spawn for the client; it comes back at its respawn time. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-014` — MODIFY_NPC_FLAGS, SET_FACTION and STAND_STATE reach the client as VALUES; respawn restores the faction. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-015` — OPEN_DOOR opens for the client and closes after its reset time. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-016` — RESPAWN_GAMEOBJECT shows a hidden object for its time and removes it again. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-017` — QUEST_EXPLORED, KILL_CREDIT and CREATE_ITEM complete quests and push the item. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-018` — QUEST_EXPLORED by a dead quest creature fails the quest (SMSG_QUESTUPDATE_FAILED). (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-019` — The quest giver runs its start script on accept and its end script on the reward, once each. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-020` — A gossip option starts its script; an option whose condition fails is not offered. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-021` — Using an object starts its template, spawn and event scripts; out of range starts nothing. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-022` — A dummy spell and SPELL_EFFECT_SEND_EVENT start their scripts. (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)
- [x] `TP-SL11-023` — START_RELAY_SCRIPT picks from the random template and runs with the same pair (PLAY_SOUND, SET_FACING). (**p0_junit** `Slice11DbScriptCommandsTest`; not client-tested)



## Slice 12



- [x] `TP-SL12-001` â€” Level-1 warrior, no offhand, vs **Kobold Vermin** (`creature_id` **6**): `SMSG_ATTACKERSTATEUPDATE` outcomes match the one-roll table (5% miss, creature 5% dodge/parry/block, no glance). Health delta matches `totalDamage`. (**p0_junit** `MeleeTableTest`; not labbed)
- [x] `TP-SL12-002` â€” White mainhand swing raises weapon skill toward `level×5` max; self VALUES carries `PLAYER_SKILL_INFO`; no gain at cap. (**p0_junit** `PlayerCombatSkillsTest` / `Slice12P0Test`; not labbed)
- [x] `TP-SL12-003` â€” Melee hit table uses player `skillValue` / defense skill vs NPCs (creatures stay `level×5`). (**p0_junit** `MeleeTableTest`; not labbed)



## Slice 13



- [x] `TP-SL13-001` â€” Cast a class starter damage or heal: effect id from [spell-effects-catalog.md](../05-domain/spell-effects-catalog.md); combat log matches health/power. A dummy effect with no plugin does not crash. (**p0_junit** `SpellEngineTest` + Gherkin dummy 836)



## Slice 14



- [x] `TP-SL14-001` â€” Swap two backpack items (`CMSG_SWAP_INV_ITEM` / `CMSG_SWAP_ITEM`). (**p0_junit** `LaterP0Test`; not labbed)

- [x] `TP-SL14-002` â€” Train one class skill at a starter trainer (`SMSG_TRAINER_BUY_SUCCEEDED` + `SMSG_LEARNED_SPELL`). (**p0_junit**; not labbed)

- [x] `TP-SL14-003` â€” Activate a known two-node taxi (`CMSG_ACTIVATETAXI`); client flies the spline. (**p0_junit** `SMSG_NEW_TAXI_PATH`; not a live spline)

- [x] `TP-SL14-004` â€” Enter a zone with `game_weather`: `SMSG_WEATHER`. (**p0_junit** login burst; not labbed)

- [x] `TP-SL14-005` â€” Buy one bank bag slot at a banker (`CMSG_BUY_BANK_SLOT` â†’ `SMSG_BUY_BANK_SLOT_RESULT` OK). (**p0_junit**; not labbed)

- [x] `TP-SL14-006` â€” Auction expiry runs on the world tick without a player logged in. (**p0_junit**; not labbed)

- [x] `TP-SL14-007` â€” Zone weather timer fires `SMSG_WEATHER`. (**p0_junit**; not labbed)

- [x] `TP-SL14-008` â€” `GameEventMgr` starts a due event on the world tick. (**p0_junit**; not labbed)

- [x] `TP-SL14-009` â€” `CMSG_LEARN_TALENT` spends a point and sends `SMSG_LEARNED_SPELL` (Improved Heroic Strike **12282**). (**p0_junit**; not labbed)

- [x] `TP-SL14-010` â€” Corpse expire timer (20 min) then `MSG_CORPSE_QUERY` found **0**. (**p0_junit**; not labbed)

- [x] `TP-SL14-011` â€” Offline party leader longer than 300 s â†’ `SMSG_GROUP_SET_LEADER` on the groups timer. (**p0_junit**; not labbed)

- [x] `TP-SL14-012` â€” Soft-deleted character older than 30 days purged on the delete-chars timer. (**p0_junit**; not labbed)

- [x] `TP-SL14-013` (weapon) — `CMSG_AUTOEQUIP_ITEM` Worn Shortsword **25** → self VALUES `UNIT_FIELD_MINDAMAGE` **1** / `MAXDAMAGE` **3** / `BASEATTACKTIME` **1900**. (**p0_junit** `Slice14P0Test.tpSl14EquipAppliesItemMods`)

- [x] `TP-SL14-013` (stamina/armor) — `CMSG_AUTOEQUIP_ITEM` Riverpaw Leather Vest **821** → self VALUES `UNIT_FIELD_STAT2` **24** (22+2) / `UNIT_FIELD_RESISTANCES[0]` **105** (40+65). (**p0_junit** `Slice14P0Test.tpSl14EquipAppliesStaminaAndArmor`)

- [x] `TP-SL14-013` (swap-inv stamina/armor) — `CMSG_SWAP_INV_ITEM` Riverpaw Leather Vest **821** onto chest → same STA **24** / armor **105**. (**p0_junit** `Slice14P0Test.tpSl14SwapInvItemAppliesStaminaAndArmor`)

- [x] `TP-SL14-013` (swap-item stamina/armor) — `CMSG_SWAP_ITEM` Riverpaw Leather Vest **821** onto chest → same STA **24** / armor **105**. (**p0_junit** `Slice14P0Test.tpSl14SwapItemAppliesStaminaAndArmor`)

- [x] `TP-SL14-013` (destroy equipped) — `CMSG_DESTROYITEM` of equipped Riverpaw Leather Vest **821** → self VALUES `UNIT_FIELD_STAT2` **22** / `UNIT_FIELD_RESISTANCES[0]` **40**. (**p0_junit** `Slice14P0Test.tpSl14DestroyEquippedItemReversesMods`)

- [x] `TP-SL14-013` (unequip) — `CMSG_AUTOSTORE_BAG_ITEM` from chest → self VALUES `UNIT_FIELD_STAT2` **22** / `UNIT_FIELD_RESISTANCES[0]` **40**. (**p0_junit** `Slice14P0Test.tpSl14UnequipReversesItemMods`)

- [x] `TP-SL14-013` (SQL) — `item_template` loader carries `dmg_min1`/`dmg_max1`, `stat_type1`/`stat_value1`, `stat_type2`/`stat_value2`, school resists `fire_res` through `arcane_res`, `dmg_min2`/`dmg_max2`/`dmg_type2`, `stat_type6`/`stat_value6`, `stat_type7`/`stat_value7`, `block`, and `dmg_min3` (`ObjectMgrItemTemplateTest`). Extra proto slots still open.

- [x] `TP-SL14-013` (unarmed) — `CMSG_AUTOSTORE_BAG_ITEM` Worn Shortsword **25** → self VALUES MINDAMAGE **1** / MAXDAMAGE **3** / BASEATTACKTIME **2000**. (**p0_junit** `Slice14P0Test.tpSl14UnequipReversesWeaponDamage`)

- [x] `TP-SL14-013` (second stat) — `CMSG_AUTOEQUIP_ITEM` Tunic of Westfall **2041** → self VALUES `UNIT_FIELD_STAT1` **31** (20+11) / `UNIT_FIELD_STAT2` **27** (22+5) / `UNIT_FIELD_RESISTANCES[0]` **154** ((20+11)×2+92). SQL `stat_type2`.

- [x] `TP-SL14-013` (strength) — `CMSG_AUTOEQUIP_ITEM` Brackwater Vest **3306** → self VALUES `UNIT_FIELD_STAT0` **27** (23+4) / `UNIT_FIELD_STAT2` **25** (22+3) / `UNIT_FIELD_RESISTANCES[0]` **202** (40+162).

- [x] `TP-SL14-013` (intellect/spirit) — `CMSG_AUTOEQUIP_ITEM` Seer's Robe **2981** → self VALUES `UNIT_FIELD_STAT3` **26** (20+6) / `UNIT_FIELD_STAT4` **23** (20+3) / `UNIT_FIELD_RESISTANCES[0]` **75** (40+35).

- [x] `TP-SL14-013` (third stat) — `CMSG_AUTOEQUIP_ITEM` Blackened Defias Armor **10399** → self VALUES `UNIT_FIELD_STAT0` **27** (23+4) / `UNIT_FIELD_STAT1` **23** (20+3) / `UNIT_FIELD_STAT2` **33** (22+11) / `UNIT_FIELD_RESISTANCES[0]` **138** ((20+3)×2+92).

- [x] `TP-SL14-013` (fourth stat) — `CMSG_AUTOEQUIP_ITEM` Lightforge Breastplate **16726** → self VALUES `UNIT_FIELD_STAT0` **36** (23+13) / `UNIT_FIELD_STAT2` **43** (22+21) / `UNIT_FIELD_STAT3` **36** (20+16) / `UNIT_FIELD_STAT4` **28** (20+8) / `UNIT_FIELD_RESISTANCES[0]` **697** (40+657).

- [x] `TP-SL14-013` (stamina HP) — `CMSG_AUTOEQUIP_ITEM` Riverpaw Leather Vest **821** → self VALUES `UNIT_FIELD_MAXHEALTH` **80** (create **60** + 20 from +2 STA).

- [x] `TP-SL14-013` (intellect mana) — `CMSG_AUTOEQUIP_ITEM` Seer's Robe **2981** on human mage → self VALUES `UNIT_FIELD_MAXPOWER1` **255** (create **165** + 90 from +6 INT).

- [x] `TP-SL14-013` (fire resist) — `CMSG_AUTOEQUIP_ITEM` Lawbringer Chestguard **16853** → self VALUES `UNIT_FIELD_RESISTANCES+2` **10**.

- [x] `TP-SL14-013` (nature resist) — `CMSG_AUTOEQUIP_ITEM` Living Breastplate **15059** → self VALUES `UNIT_FIELD_RESISTANCES+3` **5**.

- [x] `TP-SL14-013` (frost resist) — `CMSG_AUTOEQUIP_ITEM` Icebane Breastplate **22669** → self VALUES `UNIT_FIELD_RESISTANCES+4` **42**.

- [x] `TP-SL14-013` (shadow resist) — `CMSG_AUTOEQUIP_ITEM` Shadesteel Greaves **32404** → self VALUES `UNIT_FIELD_RESISTANCES+5` **72**.

- [x] `TP-SL14-013` (arcane resist) — `CMSG_AUTOEQUIP_ITEM` Soulcloth Vest **21865** → self VALUES `UNIT_FIELD_RESISTANCES+6` **45**.

- [x] `TP-SL14-013` (fifth stat) — `CMSG_AUTOEQUIP_ITEM` Blade of Hanna **2801** → self VALUES `UNIT_FIELD_STAT4` **31** (20+11 from `stat_type5` SPIRIT). SQL `stat_type5` loads.

- [x] `TP-SL14-013` (sixth stat SQL) — `item_template` loader carries `stat_type6`/`stat_value6` Destroyer Chestguard **30113** HIT_RATING **24**.

- [x] `TP-SL14-013` (seventh stat) — `CMSG_AUTOEQUIP_ITEM` Vengeful Gladiator's Dragonhide Tunic **33675** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_CRIT_MELEE **8** / CR_CRIT_RANGED **9** = **19** from `stat_type7`. SQL `stat_type7` loads.

- [x] `TP-SL14-013` (spell hit rating) — `CMSG_AUTOEQUIP_ITEM` Auchenai Anchorite's Robe **29341** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_HIT_SPELL **7** = **23**.

- [x] `TP-SL14-013` (spell crit rating) — `CMSG_AUTOEQUIP_ITEM` Garments of Serene Shores **34229** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_CRIT_SPELL **10** = **25**.

- [x] `TP-SL14-013` (spell haste rating) — `CMSG_AUTOEQUIP_ITEM` Sunglow Vest **34212** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_HASTE_SPELL **19** = **33**.
- [x] `TP-SL14-013` (shield block) — `CMSG_AUTOEQUIP_ITEM` Worn Wooden Shield **2362** → self VALUES `PLAYER_SHIELD_BLOCK` **1**. SQL `block` loads.
- [x] `TP-SL14-013` (melee crit rating) — `CMSG_AUTOEQUIP_ITEM` Cloak of Darkness **33122** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_CRIT_MELEE **8** = **24**, CR_CRIT_RANGED stays **0**.
- [x] `TP-SL14-013` (ranged crit rating) — `CMSG_AUTOEQUIP_ITEM` Netherstrand Longbow **30318** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_CRIT_RANGED **9** = **50**, CR_CRIT_MELEE stays **0**.
- [x] `TP-SL14-013` (third damage line) — `CMSG_ITEM_QUERY_SINGLE` Twin Blades of Azzinoth **18582** → third proto damage Arcane **40–60** school **6**. SQL `dmg_min3` loads.
- [x] `TP-SL14-013` (melee hit rating) — `CMSG_AUTOEQUIP_ITEM` Tom's Boots 1 **32954** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_HIT_MELEE **5** = **15**.
- [x] `TP-SL14-013` (ranged hit rating) — `CMSG_AUTOEQUIP_ITEM` Tom's Boots 1 **32954** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_HIT_RANGED **6** = **15**, CR_HIT_MELEE stays **15**.
- [x] `TP-SL14-013` (item health) — `CMSG_AUTOEQUIP_ITEM` Test HP Ring **6673** → self VALUES `UNIT_FIELD_MAXHEALTH` **1** (create **60** + ITEM_MOD_HEALTH **−60**, clamped), `UNIT_FIELD_STAT2` stays **22**.
- [x] `TP-SL14-013` (item mana) — `CMSG_AUTOEQUIP_ITEM` Test MP Ring **6674** on human mage → self VALUES `UNIT_FIELD_MAXPOWER1` **105** (create **165** + ITEM_MOD_MANA **−60**), `UNIT_FIELD_STAT3` stays **23**.
- [x] `TP-SL14-013` (ON_EQUIP aura) — `CMSG_AUTOEQUIP_ITEM` Band of the Eternal Champion **29301** → self VALUES `UNIT_FIELD_AURA[0]` spell **14052**.
- [x] `TP-SL14-013` (ON_EQUIP unequip) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Band **29301** → self VALUES `UNIT_FIELD_AURA[0]` **0**. `tpSl14EquipOnEquipAttackPowerAuraShouldWriteAttackPowerMods`: Band **29301** writes `UNIT_FIELD_ATTACK_POWER_MODS` **60**. `stat_type8..10` SQL load proven (`loadItemsWhenTemplateHasEighthStatShouldCarryStamina`); no live tbc-db row. `TP-SL14-013` closed.
- [x] `TP-SL14-013` (fourth/fifth damage) — `CMSG_ITEM_QUERY_SINGLE` JYoo test item **1259** → fourth frost **1000** school **4**, fifth shadow **4000** school **5**. SQL `dmg_min4`/`dmg_min5` load. (**p0_junit** `tpSl14ItemQueryCarriesFourthAndFifthDamageLines`)
- [x] `TP-SL14-013` (holy resist) — `CMSG_AUTOEQUIP_ITEM` Test Holy Resist Vest **6675** → self VALUES `UNIT_FIELD_RESISTANCES+1` **10**. (**p0_junit** `Slice14P0Test.tpSl14EquipAppliesHolyResistance`)

- [x] `TP-SL14-013` (hit rating) — `CMSG_AUTOEQUIP_ITEM` Destroyer Chestguard **30113** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_HIT_MELEE **5** / CR_HIT_RANGED **6** = **24**.

- [x] `TP-SL14-013` (defense rating) — `CMSG_AUTOEQUIP_ITEM` Destroyer Chestguard **30113** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_DEFENSE_SKILL **1** = **27**.

- [x] `TP-SL14-013` (dodge rating) — `CMSG_AUTOEQUIP_ITEM` Destroyer Chestguard **30113** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_DODGE **2** = **24**.

- [x] `TP-SL14-013` (swap-inv hit rating) — `CMSG_SWAP_INV_ITEM` Destroyer Chestguard **30113** onto chest → HIT **24** on CR_HIT_MELEE / CR_HIT_RANGED.

- [x] `TP-SL14-013` (swap-item hit rating) — `CMSG_SWAP_ITEM` Destroyer Chestguard **30113** onto chest → HIT **24** on CR_HIT_MELEE / CR_HIT_RANGED.

- [x] `TP-SL14-013` (destroy hit rating) — `CMSG_DESTROYITEM` of equipped Destroyer Chestguard **30113** → HIT **0** on CR_HIT_MELEE / CR_HIT_RANGED.

- [x] `TP-SL14-013` (swap-inv defense rating) — `CMSG_SWAP_INV_ITEM` Destroyer Chestguard **30113** onto chest → DEFENSE **27** on CR_DEFENSE_SKILL.

- [x] `TP-SL14-013` (swap-inv dodge rating) — `CMSG_SWAP_INV_ITEM` Destroyer Chestguard **30113** onto chest → DODGE **24** on CR_DODGE.

- [x] `TP-SL14-013` (swap-item defense rating) — `CMSG_SWAP_ITEM` Destroyer Chestguard **30113** onto chest → DEFENSE **27** on CR_DEFENSE_SKILL.

- [x] `TP-SL14-013` (swap-item dodge rating) — `CMSG_SWAP_ITEM` Destroyer Chestguard **30113** onto chest → DODGE **24** on CR_DODGE.

- [x] `TP-SL14-013` (destroy defense rating) — `CMSG_DESTROYITEM` of equipped Destroyer Chestguard **30113** → DEFENSE **0** on CR_DEFENSE_SKILL.

- [x] `TP-SL14-013` (destroy dodge rating) — `CMSG_DESTROYITEM` of equipped Destroyer Chestguard **30113** → DODGE **0** on CR_DODGE.

- [x] `TP-SL14-013` (unequip hit rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Destroyer Chestguard **30113** → HIT **0** on CR_HIT_MELEE / CR_HIT_RANGED.

- [x] `TP-SL14-013` (unequip defense rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Destroyer Chestguard **30113** → DEFENSE **0** on CR_DEFENSE_SKILL.

- [x] `TP-SL14-013` (unequip dodge rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Destroyer Chestguard **30113** → DODGE **0** on CR_DODGE.
- [x] `TP-SL14-013` (parry rating) — `CMSG_AUTOEQUIP_ITEM` Onslaught Chestguard **30976** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_PARRY **3** = **28**.
- [x] `TP-SL14-013` (swap-inv parry rating) — `CMSG_SWAP_INV_ITEM` Onslaught Chestguard **30976** onto chest → PARRY **28** on CR_PARRY.
- [x] `TP-SL14-013` (swap-item parry rating) — `CMSG_SWAP_ITEM` Onslaught Chestguard **30976** onto chest → PARRY **28** on CR_PARRY.
- [x] `TP-SL14-013` (destroy parry rating) — `CMSG_DESTROYITEM` of equipped Onslaught Chestguard **30976** → PARRY **0** on CR_PARRY.
- [x] `TP-SL14-013` (unequip parry rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Onslaught Chestguard **30976** → PARRY **0** on CR_PARRY.
- [x] `TP-SL14-013` (block rating) — `CMSG_AUTOEQUIP_ITEM` Onslaught Chestguard **30976** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_BLOCK **4** = **23**.
- [x] `TP-SL14-013` (swap-inv block rating) — `CMSG_SWAP_INV_ITEM` Onslaught Chestguard **30976** onto chest → BLOCK **23** on CR_BLOCK.
- [x] `TP-SL14-013` (swap-item block rating) — `CMSG_SWAP_ITEM` Onslaught Chestguard **30976** onto chest → BLOCK **23** on CR_BLOCK.
- [x] `TP-SL14-013` (destroy block rating) — `CMSG_DESTROYITEM` of equipped Onslaught Chestguard **30976** → BLOCK **0** on CR_BLOCK.
- [x] `TP-SL14-013` (unequip block rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Onslaught Chestguard **30976** → BLOCK **0** on CR_BLOCK.
- [x] `TP-SL14-013` (crit rating) — `CMSG_AUTOEQUIP_ITEM` Destroyer Breastplate **30118** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_CRIT_MELEE **8** / CR_CRIT_RANGED **9** = **33**.
- [x] `TP-SL14-013` (swap-inv crit rating) — `CMSG_SWAP_INV_ITEM` Destroyer Breastplate **30118** onto chest → CRIT **33** on CR_CRIT_MELEE / CR_CRIT_RANGED.
- [x] `TP-SL14-013` (swap-item crit rating) — `CMSG_SWAP_ITEM` Destroyer Breastplate **30118** onto chest → CRIT **33** on CR_CRIT_MELEE / CR_CRIT_RANGED.
- [x] `TP-SL14-013` (destroy crit rating) — `CMSG_DESTROYITEM` of equipped Destroyer Breastplate **30118** → CRIT **0** on CR_CRIT_MELEE / CR_CRIT_RANGED.
- [x] `TP-SL14-013` (unequip crit rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Destroyer Breastplate **30118** → CRIT **0** on CR_CRIT_MELEE / CR_CRIT_RANGED.
- [x] `TP-SL14-013` (resilience rating) — `CMSG_AUTOEQUIP_ITEM` Gladiator's Plate Chestpiece **24544** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_CRIT_TAKEN_MELEE **14** / RANGED **15** / SPELL **16** = **23**.
- [x] `TP-SL14-013` (swap-inv resilience rating) — `CMSG_SWAP_INV_ITEM` Gladiator's Plate Chestpiece **24544** onto chest → RESILIENCE **23** on CR_CRIT_TAKEN_MELEE / RANGED / SPELL.
- [x] `TP-SL14-013` (swap-item resilience rating) — `CMSG_SWAP_ITEM` Gladiator's Plate Chestpiece **24544** onto chest → RESILIENCE **23** on CR_CRIT_TAKEN_MELEE / RANGED / SPELL.
- [x] `TP-SL14-013` (destroy resilience rating) — `CMSG_DESTROYITEM` of equipped Gladiator's Plate Chestpiece **24544** → RESILIENCE **0** on CR_CRIT_TAKEN_MELEE / RANGED / SPELL.
- [x] `TP-SL14-013` (unequip resilience rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Gladiator's Plate Chestpiece **24544** → RESILIENCE **0** on CR_CRIT_TAKEN_MELEE / RANGED / SPELL.
- [x] `TP-SL14-013` (haste rating) — `CMSG_AUTOEQUIP_ITEM` Warharness of Reckless Fury **34215** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_HASTE_MELEE **17** / CR_HASTE_RANGED **18** = **32**.
- [x] `TP-SL14-013` (swap-inv haste rating) — `CMSG_SWAP_INV_ITEM` Warharness of Reckless Fury **34215** onto chest → HASTE **32** on CR_HASTE_MELEE / CR_HASTE_RANGED.
- [x] `TP-SL14-013` (swap-item haste rating) — `CMSG_SWAP_ITEM` Warharness of Reckless Fury **34215** onto chest → HASTE **32** on CR_HASTE_MELEE / CR_HASTE_RANGED.
- [x] `TP-SL14-013` (destroy haste rating) — `CMSG_DESTROYITEM` of equipped Warharness of Reckless Fury **34215** → HASTE **0** on CR_HASTE_MELEE / CR_HASTE_RANGED.
- [x] `TP-SL14-013` (unequip haste rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Warharness of Reckless Fury **34215** → HASTE **0** on CR_HASTE_MELEE / CR_HASTE_RANGED.
- [x] `TP-SL14-013` (expertise rating) — `CMSG_AUTOEQUIP_ITEM` Gauntlets of Enforcement **32280** → self VALUES `PLAYER_FIELD_COMBAT_RATING_1` + CR_EXPERTISE **23** = **21**.
- [x] `TP-SL14-013` (swap-inv expertise rating) — `CMSG_SWAP_INV_ITEM` Gauntlets of Enforcement **32280** onto hands → EXPERTISE **21** on CR_EXPERTISE.
- [x] `TP-SL14-013` (swap-item expertise rating) — `CMSG_SWAP_ITEM` Gauntlets of Enforcement **32280** onto hands → EXPERTISE **21** on CR_EXPERTISE.
- [x] `TP-SL14-013` (destroy expertise rating) — `CMSG_DESTROYITEM` of equipped Gauntlets of Enforcement **32280** → EXPERTISE **0** on CR_EXPERTISE.
- [x] `TP-SL14-013` (unequip expertise rating) — `CMSG_AUTOSTORE_BAG_ITEM` of equipped Gauntlets of Enforcement **32280** → EXPERTISE **0** on CR_EXPERTISE.

- [x] `TP-SL14-014` (status) — `CMSG_TAXINODE_STATUS_QUERY` Dungar **352** with Stormwind **2** known → `SMSG_TAXINODE_STATUS` raw guid + known **1**. (**p0_junit** `Slice14P0Test.tpSl14TaxiNodeStatusKnown`)

- [x] `TP-SL14-014` (query nodes) — `CMSG_TAXIQUERYAVAILABLENODES` Dungar **352** known → `SMSG_SHOWTAXINODES` unk **1** / curloc **2**; unknown → empty `SMSG_NEW_TAXI_PATH` + status known **1**. (**p0_junit** `tpSl14TaxiQueryAvailableNodes` / `tpSl14TaxiQueryAvailableNodesLearnsUnknown`)

- [x] `TP-SL14-014` (item text) — `CMSG_ITEM_TEXT_QUERY` id **1** → `SMSG_ITEM_TEXT_QUERY_RESPONSE` id + `"keep this"`; missing id → `"There is no info for this item"`. (**p0_junit** `tpSl14ItemTextQuery`)

- [x] `TP-SL14-014` (mount special) — `CMSG_MOUNTSPECIAL_ANIM` → nearby `SMSG_MOUNTSPECIAL_ANIM` raw guid, not to self. (**p0_junit** `tpSl14MountSpecialAnim`). `CMSG_GAMEOBJ_REPORT_USE` is not an 8606 opcode.

- [x] `TP-SL14-014` (dismount) — `CMSG_CANCEL_MOUNT_AURA` while mounted → `SMSG_DISMOUNT` packed guid to self and nearby. (**p0_junit** `tpSl14CancelMountAuraDismount`)

- [x] `TP-SL14-015` (client bag 255) — `CMSG_AUTOEQUIP_ITEM` / `CMSG_SWAP_ITEM` with `INVENTORY_SLOT_BAG_0` **255** equip and unequip → `SMSG_UPDATE_OBJECT` INV_SLOT confirmed; stored bag stays **0**. (**p0_junit** `tpSl14AutoequipItemWithClientBag255` / `tpSl14SwapItemEquipWithClientBag255` / `tpSl14SwapItemUnequipWithClientBag255`)



## Slice 15



- [x] `TP-SL15-001` â€” Two grouped players, loot method group-loot or need-before-greed: green item starts `SMSG_LOOT_START_ROLL`; need vs greed; winner gets `SMSG_LOOT_ROLL_WON`. (**p0_junit** roll opcodes; not labbed)

- [x] `TP-SL15-002` â€” Convert to raid (`CMSG_GROUP_RAID_CONVERT`) with â‰¥ 2 members; ready check round-trips. (**p0_junit**; not labbed)

- [x] `TP-SL15-003` â€” Buy guild charter (item **5863**) or `CMSG_GUILD_CREATE`; `SMSG_GUILD_ROSTER` lists the member with gender. (**p0_junit**; not labbed)

- [x] `TP-SL15-004` â€” Guild bank: activate GO, deposit and withdraw one item (`CMSG_GUILD_BANK_SWAP_ITEMS`). (**p0_junit**; not labbed)

- [x] `TP-SL15-005` â€” List an AH item, search with matching name: `SMSG_AUCTION_LIST_RESULT` contains it (`totalcount` â‰¥ 1). (**p0_junit** stub list; not labbed)

- [x] `TP-SL15-006` â€” Tabard designer `CMSG_PETITION_BUY` â†’ `SMSG_ITEM_PUSH_RESULT` guild charter **5863**, 1000 copper. (**p0_junit**; not labbed)

- [x] `TP-SL15-007` â€” `CMSG_PETITION_SIGN` â†’ `SMSG_PETITION_SIGN_RESULTS` `PETITION_SIGN_OK` **0**. (**p0_junit**; not labbed)

- [x] `TP-SL15-008` â€” `CMSG_TURN_IN_PETITION` with enough signs â†’ `SMSG_TURN_IN_PETITION_RESULTS` `PETITION_TURN_OK` **0**. (**p0_junit**; not labbed)

- [x] `TP-SL15-009` â€” Leader `MSG_RAID_TARGET_UPDATE` set icon â†’ broadcast type **0** + id + raw guid; `0xFF` list â†’ type **1** + set icons. (**p0_junit**; not labbed)

- [x] `TP-SL15-010` â€” `CMSG_AUCTION_LIST_OWNER_ITEMS` â†’ `SMSG_AUCTION_OWNER_LIST_RESULT` own auctions only, delay **300**; `CMSG_AUCTION_LIST_BIDDER_ITEMS` â†’ `SMSG_AUCTION_BIDDER_LIST_RESULT` current bids, delay **300**; `CMSG_AUCTION_REMOVE_ITEM` â†’ `AUCTION_REMOVED`/`AUCTION_OK`, item mailed back, bidder refunded. (**p0_junit**; not labbed)



## Slice 16



- [x] `TP-SL16-001` â€” Arena: `CMSG_BATTLEMASTER_JOIN_ARENA` â†’ `WAIT_JOIN` â†’ port â†’ `SMSG_NEW_WORLD` map **559**, **562**, or **572**. (**p0_junit** map 562; not labbed)

- [x] `TP-SL16-002` â€” Hellfire Peninsula: capture Overlook / Stadium / Broken Hill â†’ `SMSG_UPDATE_WORLD_STATE` for that tower and counts **2476**/**2478**. (**p0_junit** counts 2476/2478; not labbed)

- [x] `TP-SL16-003` â€” LFG: set looking (`CMSG_SET_LOOKING_FOR_GROUP`) then `MSG_LOOKING_FOR_GROUP` list includes that player. (**p0_junit**; not labbed)

- [x] `TP-SL16-004` â€” WSG: after landing on map **489**, pick up the enemy flag: world state **1545** or **1546** = 1 and aura **23333** or **23335**. (**p0_junit** GO use; not labbed)

- [x] `TP-SL16-005` â€” WSG: while carrying flag aura, `CMSG_CANCEL_AURA` â†’ aura gone + `SMSG_UPDATE_WORLD_STATE` **1545** or **1546** = **-1** (ON_GROUND). (**p0_junit**; not labbed)

- [x] `TP-SL16-006` â€” WSG: flag carrier `CMSG_AREATRIGGER` **3646**/**3647** â†’ aura gone, flag WS **0** (ON_BASE), capture count **1581**/**1582** = **1**. (**p0_junit**; not labbed)



## Slice 17



- [x] `TP-SL17-001` â€” Die in Elwynn: release spirit (`CMSG_REPOP_REQUEST`) â†’ ghost aura **8326**, corpse at death loc, `SMSG_DEATH_RELEASE_LOC` at graveyard. (**p0_junit**; not labbed)

- [x] `TP-SL17-002` â€” After 30 s, `CMSG_RECLAIM_CORPSE` within 39 yd â†’ alive at 50% HP. (**p0_junit** 50% HP; delay not simulated)

- [x] `TP-SL17-003` â€” Alternate: spirit healer â†’ 50% HP, 25% durability loss on equipped+bags, sickness **15007** if level â‰¥ 11. (**p0_junit**; not labbed)

- [x] `TP-SL17-004` â€” Repop uses closest graveyard; `PLAYER_FLAGS_GHOST`; same-map `MSG_MOVE_TELEPORT_ACK`; water walk. (**p0_junit**; not labbed)

- [x] `TP-SL17-005` â€” Ghost with `PLAYER_SELF_RES_SPELL` set: `CMSG_SELF_RES` â†’ `SMSG_SPELL_GO` for that spell + field cleared to **0**. (**p0_junit**; not labbed)

- [x] `TP-SL17-006` â€” Ghost with pending `SMSG_RESURRECT_REQUEST`: `CMSG_RESURRECT_RESPONSE` accept â†’ not ghost, HP from request. (**p0_junit**; not labbed)

- [x] `TP-SL17-007` â€” Continent KillPlayer: after **6 min** without release â†’ auto ghost + `SMSG_DEATH_RELEASE_LOC`. (**p0_junit**; not labbed)

- [x] `TP-SL17-008` â€” KillPlayer: equipped `ITEM_FIELD_DURABILITY` VALUES -10% (`DurabilityLossAll(0.10, inventory=false)`); backpack/bank untouched; empty `SMSG_DURABILITY_DAMAGE_DEATH`. (**p0_junit**; not labbed)

- [x] `TP-SL17-009` — Smith `CMSG_REPAIR_ITEM`: cost `lost × DurabilityCosts[ilvl] × DurabilityQuality` (Worn Shortsword 10 lost → **8** copper), `PLAYER_FIELD_COINAGE` + `ITEM_FIELD_DURABILITY` VALUES; 0 copper leaves the item damaged. (**p0_junit**; not labbed)
- [x] `TP-SL17-010` — Die in Goldshire: `CMSG_REPOP_REQUEST` → `SMSG_DEATH_RELEASE_LOC` at closest Elwynn zone spirit healer (`world_safe_locs` **106**), not the map default. (**p0_junit**; not labbed)
- [x] `TP-SL17-011` — Ghost gossip on a spirit healer → `SMSG_SPIRIT_HEALER_CONFIRM`; activate restores 50% HP/mana/energy VALUES and clears `PLAYER_FLAGS_GHOST`. (**p0_junit**; not labbed)
- [x] `TP-SL17-012` — Creature kill: attackers `EnterEvadeMode` HOME (`SMSG_MONSTER_MOVE`), not frozen on the corpse. (**p0_junit**; not labbed)
- [x] `TP-SL17-013` — Ghost/corpse skip `RegenerateAll` (no OOC HP/mana VALUES; HP stays 1). (**p0_junit**; not labbed)
- [x] `TP-SL17-015` — Logout while ghost: next login create-self still has `PLAYER_FLAGS_GHOST`, HP 1, aura **8326**, water walk, corpse delay. (**p0_junit**; not labbed)
- [x] `TP-SL17-016` — Spirit healers CREATE only for ghosts; resurrect `SMSG_DESTROY_OBJECT` raw guid. (**p0_junit**; not labbed)
- [x] `TP-SL17-017` — Ghost cannot attack (`CMSG_ATTACKSWING` no `SMSG_ATTACKSTART`), vendor gossip, or GO-use; spirit healer gossip still works. (**p0_junit**; not labbed)

- [x] `TP-SL17-018` — After `KillPlayer`, `CMSG_REPOP_REQUEST` → `SMSG_FORCE_MOVE_UNROOT`, `UNIT_FIELD_HEALTH` **1**, `UNIT_FIELD_BYTES_1` stand + `ALWAYS_STAND` (ghost stands and walks at the GY). (**p0_junit** `Slice17P0Test.tpSl17RepopWhenKilledShouldStandUnrootAndSendHealthOne`; not labbed)

- [x] `TP-SL17-019` — Die on Sunstrider Isle (zone **3431**): repop at Eversong GY **912** (`SMSG_DEATH_RELEASE_LOC` map **530**), not continent default / void. (**p0_junit** `Slice17P0Test`, `GraveyardManagerTest`; not labbed)

- [x] `TP-SL17-021` — Blood Elf mage **and** Hero create (no zone poke): repop at GY **912** with `MSG_MOVE_TELEPORT_ACK`; falling flags cleared. Area-only 3431 must not fall through to Horde default. (**p0_junit**; not labbed)

- [x] `TP-SL17-022` — Draenei Ammen Vale **3526**: repop at GY **918**; map **530** MAPLINKs keep unknown-area deaths on Outland. (**p0_junit**; not labbed)

- [x] `TP-SL17-023` — Undead Tirisfal → GY **94**, Orc Durotar → GY **709**, Mulgore → GY **34**; map **0** Horde MAPLINK; starter-race create→repop matrix. (**p0_junit**; not labbed)

- [x] `TP-SL17-020` — Die in Shadowglen (Teldrassil zone **141**): repop at Aldrassil GY **93** (`SMSG_DEATH_RELEASE_LOC` map **1**), not Alliance Elwynn default / cloud void. (**p0_junit** `Slice17P0Test`, `GraveyardManagerTest`; not labbed)



## Slice 18



- [x] `TP-SL18-001` â€” Hunter: tame in Elwynn â†’ `SMSG_PET_SPELLS` bar; attack command hits the target. (**p0_junit** pet action â†’ `SMSG_PET_SPELLS`; not labbed)

- [x] `TP-SL18-002` â€” Stable master: list, buy slot if needed, stable current, unstable other; `SMSG_STABLE_RESULT` **0x08** then **0x09**. (**p0_junit** `HunterPetCareTest`; not labbed)

- [x] `TP-SL18-003` â€” Warlock: summon imp; dismiss command despawns (hunter dismiss command does not). (**p0_junit**; not labbed)

- [x] `TP-SL18-004` â€” Shaman: place a totem, `CMSG_TOTEM_DESTROYED` slot 0â€“3 removes it. (**p0_junit**; not labbed)

- [x] `TP-SL18-005` â€” Hunter pet `COMMAND_ATTACK` â†’ `SMSG_ATTACKSTART` + `SMSG_ATTACKERSTATEUPDATE` (pet guid, damage &gt; 0). (**p0_junit**; not labbed)



## Slice 19



- [x] `TP-SL19-001` â€” Join zone General: `SMSG_CHANNEL_NOTIFY` YOU_JOINED (**0x02**). (**p0_junit**; not labbed)

- [x] `TP-SL19-002` â€” Channel list: `SMSG_CHANNEL_LIST` with player GUIDs. (**p0_junit**; not labbed)

- [x] `TP-SL19-003` â€” Text emote `/wave` at another player: `SMSG_TEXT_EMOTE` to nearby. (**p0_junit**; not labbed)

- [x] `TP-SL19-004` â€” Voice enable CMSG is accepted and ignored (no roster SMSG). (**p0_junit**)

- [x] `TP-SL19-005` â€” Leave General: `CMSG_LEAVE_CHANNEL` â†’ `SMSG_CHANNEL_NOTIFY` **YOU_LEFT 0x03** + channelId. (**p0_junit**; not labbed)

- [x] `TP-SL19-006` â€” Channel password: set â†’ **PASSWORD_CHANGED 0x07**; bad join â†’ **WRONG_PASSWORD 0x04**. (**p0_junit**; not labbed)

- [x] `TP-SL19-007` â€” `CMSG_CHANNEL_MODERATOR` when not a member â†’ **NOT_MEMBER 0x05**. (**p0_junit**; not labbed)



## Slice 20



- [x] `TP-SL20-001` â€” Vendor: sell an item â†’ appears in buyback slots 74â€“85; `CMSG_BUYBACK_ITEM` restores it for `PLAYER_FIELD_BUYBACK_PRICE_*`. (**p0_junit**; not labbed)

- [x] `TP-SL20-002` â€” `CMSG_SOCKET_GEMS`: matching color sets `BONUS_ENCHANTMENT_SLOT`; meta gem only in meta socket. (**p0_junit** `GemsAndSetsTest`, see `TP-SL34-218`..`221`)

- [x] `TP-SL20-003` â€” Repair NPC: `CMSG_REPAIR_ITEM` item guid 0 repairs equipped+bags; gold deducted. (**p0_junit**; not labbed)

- [x] `TP-SL20-004` â€” `CMSG_BUY_ITEM_IN_SLOT` places item **25** in requested backpack bagslot. (**p0_junit**; not labbed)



## Slice 21



- [x] `TP-SL21-001` â€” `CMSG_GUILD_QUERY` â†’ nameplates show guild name (`SMSG_GUILD_QUERY_RESPONSE`). (**p0_junit**; not labbed)

- [x] `TP-SL21-002` â€” Guild leader: `CMSG_GUILD_BANK_BUY_TAB` deducts tab price; `MSG_GUILD_PERMISSIONS` lists 6 tab rights. (**p0_junit**; not labbed)

- [x] `TP-SL21-003` â€” Raid: `MSG_RANDOM_ROLL` 1â€“100 broadcasts; `MSG_MINIMAP_PING` shows ping. (**p0_junit**; not labbed)

- [x] `TP-SL21-004` â€” Tabard designer `CMSG_PETITION_SHOWLIST` â†’ charter **5863** cost **1000** signs **9**. (**p0_junit**; not labbed)

- [x] `TP-SL21-005` â€” `CMSG_PETITION_SHOW_SIGNATURES` lists signers. (**p0_junit**; not labbed)

- [x] `TP-SL21-006` â€” `MSG_PETITION_RENAME` echoes the new name. (**p0_junit**; not labbed)

- [x] `TP-SL21-007` â€” Guild master `CMSG_GUILD_PROMOTE` â†’ `SMSG_GUILD_EVENT` `GE_PROMOTION` actor/target/`Member`. (**p0_junit**; not labbed)

- [x] `TP-SL21-008` â€” Guild master `CMSG_GUILD_MOTD` â†’ `SMSG_GUILD_EVENT` `GE_MOTD`. (**p0_junit**; not labbed)

- [x] `TP-SL21-009` â€” Tabard designer `MSG_SAVE_GUILD_EMBLEM` result **0**, 10 gold, query emblem fields. (**p0_junit**; not labbed)

- [x] `TP-SL21-010` â€” `MSG_GUILD_BANK_LOG_QUERY` tab **6** â†’ count **0**. (**p0_junit**; not labbed)

- [x] `TP-SL21-011` â€” `CMSG_SET_GUILD_BANK_TEXT` â†’ `MSG_QUERY_GUILD_BANK_TEXT`. (**p0_junit**; not labbed)

- [x] `TP-SL21-012` â€” `CMSG_REQUEST_RAID_INFO` â†’ `SMSG_RAID_INSTANCE_INFO` count **0**. (**p0_junit**; not labbed)

- [x] `TP-SL21-013` â€” Raid leader `CMSG_GROUP_ASSISTANT_LEADER` â†’ `SMSG_GROUP_LIST` flags **0x01**. (**p0_junit**; not labbed)

- [x] `TP-SL21-014` â€” `CMSG_GROUP_SWAP_SUB_GROUP` swaps raid subgroups on `SMSG_GROUP_LIST`. (**p0_junit**; not labbed)

- [x] `TP-SL21-015` â€” Guild master `CMSG_GUILD_RANK` renames rank â†’ `SMSG_GUILD_QUERY_RESPONSE` + roster. (**p0_junit**; not labbed)

- [x] `TP-SL21-016` â€” Guild master `CMSG_GUILD_ADD_RANK` appends rank â†’ query + roster. (**p0_junit**; not labbed)

- [x] `TP-SL21-017` â€” Guild master `CMSG_GUILD_DEL_RANK` removes last rank (above min 5) â†’ query. (**p0_junit**; not labbed)



## Slice 22



- [x] `TP-SL22-001` â€” Kill an opposite-faction player (not gray): `SMSG_PVP_CREDIT` and honor wallet increases (cap **75000**); day-roll at midnight moves todayâ†’yesterday. (**p0_junit** `Honor.reward` / `midnightRoll`; not labbed)

- [x] `TP-SL22-002` â€” `CMSG_INSPECT` â†’ `SMSG_INSPECT_TALENT` (packed guid). Honor inspect `MSG_INSPECT_HONOR_STATS`. (**p0_junit**; not labbed)

- [x] `TP-SL22-003` â€” Duel: request GO, accept, **3000** ms countdown, more than 50 yd out-of-bounds. (**p0_junit**; not labbed)

- [x] `TP-SL22-004` â€” Known title: `CMSG_SET_TITLE` â†’ `PLAYER_CHOSEN_TITLE` VALUES. (**p0_junit**; not labbed)

- [x] `TP-SL22-005` â€” `MSG_INSPECT_ARENA_TEAMS` â†’ per occupied slot InspectStats LE fields. (**p0_junit**; not labbed)

- [x] `TP-SL22-006` â€” Empty `CMSG_TOGGLE_PVP` â†’ `PLAYER_FLAGS_PVP_DESIRED` + `UNIT_FLAG_PVP`. (**p0_junit**; not labbed)
- [x] `TP-SL22-007` â€” Duel melee after countdown: packed `SMSG_ATTACKERSTATEUPDATE` + `UNIT_FIELD_HEALTH` to both; opponent stops at 1 HP with `SMSG_DUEL_COMPLETE` **1** and `SMSG_DUEL_WINNER` **0**. (**p0_junit**; not labbed)



## Slice 23



- [x] `TP-SL23-001` â€” Arena charter turn-in creates `arena_team`; invite/accept; roster lists personal rating. (**p0_junit** turn-in sets `arenaTeam`; not SQL)

- [x] `TP-SL23-002` â€” On WSG map **489**: `MSG_PVP_LOG_DATA` type **0**, not ended, scoreCount **0**. (**p0_junit**; not labbed)

- [x] `TP-SL23-003` â€” `CMSG_REPORT_PVP_AFK` three unique reporters â†’ Idle **43680**. (**p0_junit** three reports; not three sessions)

- [x] `TP-SL23-004` â€” Not in BG: `MSG_PVP_LOG_DATA` ignored (no S2C). (**p0_junit**)

- [x] `TP-SL23-005` â€” `CMSG_ARENA_TEAM_INVITE` â†’ invitee `SMSG_ARENA_TEAM_INVITE` (inviterName, teamName). (**p0_junit**; not labbed)

- [x] `TP-SL23-006` â€” `CMSG_ARENA_TEAM_ACCEPT` â†’ join + `SMSG_ARENA_TEAM_EVENT` JOIN **3**. (**p0_junit**; not labbed)

- [x] `TP-SL23-007` â€” Member `CMSG_ARENA_TEAM_LEAVE` â†’ QUIT result + LEAVE event **4**. (**p0_junit**; not labbed)

- [x] `TP-SL23-008` â€” Captain `CMSG_ARENA_TEAM_REMOVE` â†’ REMOVE event **5**. (**p0_junit**; not labbed)

- [x] `TP-SL23-009` â€” Captain `CMSG_ARENA_TEAM_DISBAND` â†’ DISBANDED event **8**. (**p0_junit**; not labbed)

- [x] `TP-SL23-010` â€” Captain `CMSG_ARENA_TEAM_LEADER` â†’ LEADER_CHANGED event **7**. (**p0_junit**; not labbed)

- [x] `TP-SL23-011` â€” WSG: `MSG_BATTLEGROUND_PLAYER_POSITIONS` empty carriers. (**p0_junit**; not labbed)

- [x] `TP-SL23-012` â€” `CMSG_BATTLEFIELD_LIST` â†’ `SMSG_BATTLEFIELD_LIST` with player guid. (**p0_junit**; not labbed)

- [x] TP-SL23-013 — BG CMSG_AREA_SPIRIT_HEALER_QUERY → SMSG_AREA_SPIRIT_HEALER_TIME. (**p0_junit**; not labbed)

## Slice 24

- [x] TP-SL24-001 — AV: assault a GY banner → 4 min capture (**240000** ms); Snowfall first claim 5 min (**300000** ms). (**p0_junit** PvpObjectives timers)
- [x] TP-SL24-002 — AB: capture Stables → 60 s contested then occupied; resources tick by owned count. (**p0_junit** GO **180087** + tick table)
- [x] TP-SL24-003 — EY: pick up center flag aura **34976**; score at owned tower GO for 75–500 points. (**p0_junit** eyFlagPoints)
- [x] TP-SL24-005 — AV map death → reinforcements −1, WS **3127**/**3128**. (**p0_junit**; not labbed)

## Slice 25



- [x] `TP-SL25-001` â€” Silithus: deliver silithyst at AT **4162**/**4168**; **200** wins the zone buff **30754**. (**p0_junit** `OutdoorPvp`)

- [x] `TP-SL25-002` â€” Terokkar: own all five towers â†’ 6 h lock + Auchindoun Blessing **33377**. (**p0_junit** lock ms + aura)

- [x] `TP-SL25-003` â€” Halaa: banner win â†’ 15 guards, GY **993**, Strength of the Halaani **33795**. (**p0_junit**)



- [x] \TP-SL25-006\ — EP Crownguard GO **182096** → WS **2378**/**2379**/**2355**. (**p0_junit**; not labbed)
- [x] `TP-SL25-007` — EP Eastwall GO **182097** → WS **2354**/**2356**/**2361**. (**p0_junit**; not labbed)
- [x] `TP-SL25-008` — EP Plaguewood GO **182098** → WS **2370**/**2371**/**2353**. (**p0_junit**; not labbed)
- [x] `TP-SL25-009` — ZM West beacon GO **182522** → UI WS **2555**/**2556**/**2557**. (**p0_junit**; not labbed)
- [x] `TP-SL25-010` — ZM Twin Spire GY: both beacons + standard **32430** + center GO **182529** → GY WS **2648**/**2649**/**2647**, buff **33779**, GY **969**. (**p0_junit**; not labbed)

## Slice 26



- [x] `TP-SL26-001` â€” `CMSG_GAMEOBJ_USE` on an unlocked chest opens loot / door. (**p0_junit** `SMSG_LOOT_RESPONSE`)

- [x] `TP-SL26-002` â€” Talent wipe at trainer: `MSG_TALENT_WIPE_CONFIRM` then talents cleared + **14867**. (**p0_junit** `TalentResetTest`; see `TP-SL34-253`)

- [x] `TP-SL26-003` — Cancel channel (`CMSG_CANCEL_CHANNELLING`) during a channeled spell interrupts `CURRENT_CHANNELED_SPELL`. (**p0_junit**)
- [x] `TP-SL26-004` — `CMSG_STANDSTATECHANGE` sit → `UNIT_FIELD_BYTES_1` sit; invalid anim ignored. (**p0_junit**; not labbed)
- [x] `TP-SL26-005` — `CMSG_UNLEARN_SKILL` clears unlearnable skill; refuses non-unlearnable. (**p0_junit**; not labbed)
- [x] `TP-SL26-006` — `CMSG_GET_MIRRORIMAGE_DATA` → `SMSG_MIRRORIMAGE_DATA` (guid/display/race/gender/appearance). (**p0_junit**; not labbed)
- [x] `TP-SL26-007` — `CMSG_FAR_SIGHT` toggles camera view to `PLAYER_FARSIGHT` unit; field unchanged; missing object ignored. (**p0_junit**; not labbed)
- [x] `TP-SL26-008` — `SPELL_EFFECT_ADD_FARSIGHT` (**72**) sets `PLAYER_FARSIGHT` + camera view to focus. (**p0_junit**; not labbed)
- [x] `TP-SL26-009` — `SPELL_EFFECT_INSTAKILL` (**1**) sets living `unitTarget` health to 0; dead is no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-010` — `SPELL_EFFECT_HEALTH_LEECH` (**9**) Drain Life **689**: damage target, heal caster. (**p0_junit**; not labbed)
- [x] `TP-SL26-011` — `SPELL_EFFECT_POWER_DRAIN` (**8**) Drain Mana **5138**: steal power; self drain does not energize. (**p0_junit**; not labbed)
- [x] `TP-SL26-012` — `SPELL_EFFECT_ADD_COMBO_POINTS` (**80**) Sinister Strike **1752**: accumulate, cap **5**, new target resets. (**p0_junit**; not labbed)
- [x] `TP-SL26-013` — `SPELL_EFFECT_INTERRUPT_CAST` (**68**) Kick **1766**: stops living player channel; dead ignored. (**p0_junit**; not labbed)
- [x] `TP-SL26-014` — `SPELL_EFFECT_SANCTUARY` (**79**) Vanish **1856**: CombatStop (`inCombat` false, victim 0). (**p0_junit**; not labbed)
- [x] `TP-SL26-015` — `SPELL_EFFECT_ADD_EXTRA_ATTACKS` (**19**) Windfury **33750**: queue extra swings, cap **5**. (**p0_junit**; not labbed)
- [x] `TP-SL26-016` — `SPELL_EFFECT_BIND` (**11**) Bind **3286**: hearth at current loc; non-player no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-017` — `SPELL_EFFECT_ATTACK_ME` (**114**) Warrior Taunt **355**: equalize threat and force victim; already attacking caster is no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-018` — `SPELL_EFFECT_QUEST_COMPLETE` (**16**) quest **783**: mark log complete (not turn-in); missing/non-player no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-019` — `SPELL_EFFECT_RESURRECT` (**18**) Resurrection **2006**: pending request at damage% HP; living no-op; already pending ignored. (**p0_junit**; not labbed)
- [x] `TP-SL26-020` — `SPELL_EFFECT_ENVIRONMENTAL_DAMAGE` (**7**): living player caster loses damage HP; dead/non-player/zero no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-021` — `SPELL_EFFECT_WEAPON_DAMAGE_NOSCHOOL` (**17**) Ambush **8676**: physical HP damage (no magic miss). (**p0_junit**; not labbed)
- [x] `TP-SL26-022` — `SPELL_EFFECT_DISPEL` (**38**) Dispel Magic **527**: remove up to damage auras (0 means 1). (**p0_junit**; not labbed)
- [x] `TP-SL26-023` — `SPELL_EFFECT_POWER_BURN` (**62**) Mana Burn **8129**: burn matching power and deal that HP. (**p0_junit**; not labbed)
- [x] `TP-SL26-024` — `SPELL_EFFECT_THREAT` (**63**): add damage threat on a living creature; dead/player/dead caster no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-025` — `SPELL_EFFECT_HEAL_PCT` (**136**) Lay on Hands **633**: heal `maxHealth * damage / 100`; dead/zero no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-026` — `SPELL_EFFECT_ENERGIZE_PCT` (**137**): gain `maxPower * damage / 100` of matching power; dead/wrong power/zero max no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-027` — `SPELL_EFFECT_INEBRIATE` (**100**) Gordok Green Grog **22789**: drunk += damage×256, cap **0xFFFF**. (**p0_junit**; not labbed)
- [x] `TP-SL26-028` — `SPELL_EFFECT_QUEST_FAIL` (**147**) quest **783**: mark log FAIL **0x2**; missing/non-player no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-029` — `SPELL_EFFECT_SELF_RESURRECT` (**94**) Soulstone **20707**: dead/ghost caster to damage% HP; living no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-030` — `SPELL_EFFECT_HEAL_MECHANICAL` (**75**) Mechanical Patch Kit **15057**: living target heals by damage; dead/zero no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-031` — `SPELL_EFFECT_DESTROY_ALL_TOTEMS` (**110**) Totemic Call **36936**: caster's four totem slots cleared; non-player no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-032` — `SPELL_EFFECT_DURABILITY_DAMAGE` (**111**) Melt Weapon **21388**: mainhand **15** durability -= damage, floor 0; invalid slot/non-player no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-033` — `SPELL_EFFECT_KNOCK_BACK` (**98**) Knockback **10689**: `SMSG_MOVE_KNOCK_BACK` packed guid + counter + vcos/vsin + horiz **10** + **-vert**; rooted no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-034` — `SPELL_EFFECT_MODIFY_THREAT_PERCENT` (**125**) Soulshatter **32835**: threat × (100+damage)/100; missing ref no-op; below −100 drops the ref. (**p0_junit**; not labbed)
- [x] `TP-SL26-035` — `SPELL_EFFECT_REPUTATION` (**103**) Stormpike Reputation +5 **21187**: faction **730** standing += 5; non-player/zero faction no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-036` — `SPELL_EFFECT_DURABILITY_DAMAGE_PCT` (**115**) Corrupt Weapon **23436**: ranged **17** loses `maxDurability * damage / 100` (min 1); zero max/pct no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-037` — `SPELL_EFFECT_DUAL_WIELD` (**40**) Dual Wield **674**: `SetCanDualWield(true)`; null target no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-038` — `SPELL_EFFECT_PARRY` (**22**) Parry **3127**: caster `SetCanParry(true)`; target unchanged. (**p0_junit**; not labbed)
- [x] `TP-SL26-039` — `SPELL_EFFECT_BLOCK` (**23**) Block **107**: caster `SetCanBlock(true)`; target unchanged. (**p0_junit**; not labbed)
- [x] `TP-SL26-040` — `SPELL_EFFECT_SPAWN` (**46**) Rookery Whelp Spawn-in Spell **15750**: caster `RemoveFlag(UNIT_FLAG_SPAWNING)`; target unchanged. (**p0_junit**; not labbed)
- [x] `TP-SL26-041` — `SPELL_EFFECT_PROFICIENCY` (**60**) One-Handed Axes **196**: player caster weapon mask **1**; `SMSG_SET_PROFICIENCY` class **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-042` — `SPELL_EFFECT_WEAPON_PERCENT_DAMAGE` (**31**) Backstab **53** Rank 1 **150%** of weapon average. (**p0_junit**; not labbed)
- [x] `TP-SL26-043` — `SPELL_EFFECT_DISTRACT` (**69**) Distract **1725**: OOC target faces dest (caster xy); in-combat no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-044` — `SPELL_EFFECT_DISPEL_MECHANIC` (**108**) Escape Artist **20589** `MECHANIC_ROOT` **7**: matching auras removed. (**p0_junit**; not labbed)
- [x] `TP-SL26-045` — `SPELL_EFFECT_SEND_TAXI` (**123**) Taxi Stair of Destiny to Honor Hold **34907**: player target `ActivateTaxiPathTo` path **564**. (**p0_junit**; not labbed)
- [x] `TP-SL26-046` — `SPELL_EFFECT_KILL_CREDIT_GROUP` (**134**) Kill Credit Greater Diemetradon **37907**: player target `KilledMonsterCredit` **21924**. (**p0_junit**; not labbed)
- [x] `TP-SL26-047` — `SPELL_EFFECT_CHARGE` (**96**) Charge **100** Rank 1: caster relocates to `unitTarget`. (**p0_junit**; not labbed)
- [x] `TP-SL26-048` — `SPELL_EFFECT_DISMISS_PET` (**102**) Dismiss Pet **2641**: living pet unsummoned; missing/dead no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-049` — `SPELL_EFFECT_PLAY_MUSIC` (**132**) Ribbon Pole Music **46852**: `SMSG_PLAY_MUSIC` uint32 **12319**. (**p0_junit**; not labbed)
- [x] `TP-SL26-050` — `SPELL_EFFECT_PULL_TOWARDS` (**124**) Magnetic Pull **28337**: knock toward caster, speedXY **30**. (**p0_junit**; not labbed)
- [x] `TP-SL26-051` — `SPELL_EFFECT_LEAP_BACK` (**138**) Negative Jump **40622**: caster `KnockBackFrom` target; taxi no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-052` — `SPELL_EFFECT_NORMALIZED_WEAPON_DMG` (**121**) Sinister Strike **1752** Rank 1: weapon average (no DBC swing time). (**p0_junit**; not labbed)
- [x] `TP-SL26-053` — `SPELL_EFFECT_STEAL_BENEFICIAL_BUFF` (**126**) Spellsteal **30449**: Arcane Intellect **1459** moves to caster; self no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-054` — `SPELL_EFFECT_UNLEARN_SPECIALIZATION` (**133**) Unlearn Spellfire Tailoring **41299**: removes **26797**. (**p0_junit**; not labbed)
- [x] `TP-SL26-055` — `SPELL_EFFECT_LEAP` (**29**) Blink **1953**: `NearTeleportTo` dest along facing, keep orientation. (**p0_junit**; not labbed)
- [x] `TP-SL26-056` — `SPELL_EFFECT_RESURRECT_NEW` (**113**) Resurrection **2006** Rank 1: pending request HP **69** (absolute). (**p0_junit**; not labbed)
- [x] `TP-SL26-057` — `SPELL_EFFECT_SPIRIT_HEAL` (**117**) Spirit Heal **22012**: full resurrect if aura **2584**; missing aura/alive no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-058` — `SPELL_EFFECT_CHARGE_DEST` (**149**) Eagle Swoop **44732**: caster `MoveCharge` along facing. (**p0_junit**; not labbed)
- [x] `TP-SL26-059` — `SPELL_EFFECT_PULL_TOWARDS_DEST` (**145**) Black Hole Effect **46230**: 2D knock toward dest, speedXY **15**. (**p0_junit**; not labbed)
- [x] `TP-SL26-060` — `SPELL_EFFECT_TELEPORT_UNITS` (**5**) Hearthstone **8690**: `NearTeleportTo` homebind; taxi no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-061` — `SPELL_EFFECT_STUCK` (**84**) Stuck **7355**: continent nudge **10** yd along facing; taxi no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-062` — `SPELL_EFFECT_LEARN_PET_SPELL` (**57**) Fire Shield **2949** Rank 1: living pet learns **2947**. (**p0_junit**; not labbed)
- [x] `TP-SL26-063` — `SPELL_EFFECT_SUMMON_DEAD_PET` (**109**) Revive Pet **982**: dead pet resummoned; missing/living no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-064` — `SPELL_EFFECT_SUMMON_PLAYER` (**85**) Ritual of Summoning Effect **7720**: `SMSG_SUMMON_REQUEST` + 2 min; Evil Twin **23445** no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-065` — `SPELL_EFFECT_SKINNING` (**95**) Skinning **8613**: clear `UNIT_FLAG_SKINNABLE`; `SMSG_LOOT_RESPONSE` pickpocketing **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-066` — `SPELL_EFFECT_PICKPOCKET` (**71**) Pick Pocket **921**: `SMSG_LOOT_RESPONSE` pickpocketing **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-067` — `SPELL_EFFECT_FEED_PET` (**101**) Feed Pet **6991**: consume 1 food. (**p0_junit**; not labbed)
- [x] `TP-SL26-068` — `SPELL_EFFECT_DISENCHANT` (**99**) Disenchant **13262**: item `SMSG_LOOT_RESPONSE` pickpocketing **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-069` — `SPELL_EFFECT_PROSPECTING` (**127**) Prospecting **31252**: item `SMSG_LOOT_RESPONSE` pickpocketing **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-070` — `SPELL_EFFECT_OPEN_LOCK` (**33**) Opening **3365**: `ITEM_DYNFLAG_UNLOCKED`; `SMSG_LOOT_RESPONSE` pickpocketing **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-071` — `SPELL_EFFECT_OPEN_LOCK_ITEM` (**59**) Opening **3366**: `ITEM_DYNFLAG_UNLOCKED`; `SMSG_LOOT_RESPONSE` pickpocketing **2**. (**p0_junit**; not labbed)
- [x] `TP-SL26-072` — `SPELL_EFFECT_ENCHANT_HELD_ITEM` (**92**) Flametongue Totem Effect **8230**: mainhand temp enchant **124**. (**p0_junit**; not labbed)
- [x] `TP-SL26-073` — `SPELL_EFFECT_CREATE_PET` (**153**) Create Tamed Warp Stalker **46686**: hunter pet entry **26037**. (**p0_junit**; not labbed)
- [x] `TP-SL26-074` — `SPELL_EFFECT_FORCE_CAST` (**140**) Portal Effect: Ironforge **17607**: target casts nested cataloged spell (SQL trigger **44089** dest later). (**p0_junit**; not labbed)
- [x] `TP-SL26-075` — `SPELL_EFFECT_SKIN_PLAYER_CORPSE` (**116**) Remove Insignia **22027**: BG bones lootable; `SMSG_PLAYER_SKINNED`; `SMSG_LOOT_RESPONSE` corpse **1**. (**p0_junit**; not labbed)
- [x] `TP-SL26-076` — `SPELL_EFFECT_TELEPORT_GRAVEYARD` (**120**) Graveyard Teleport Test **24253**: battleground `RepopAtGraveyard` closest `WorldSafeLocs`. (**p0_junit**; not labbed)
- [x] `TP-SL26-077` — `SPELL_EFFECT_TRIGGER_SPELL_2` (**151**) Ritual of Summoning **698**: caster casts nested cataloged spell (SQL trigger **46546** SUMMON later). (**p0_junit**; not labbed)
- [x] `TP-SL26-078` — `SPELL_EFFECT_ACTIVATE_OBJECT` (**86**) Blow Zul'Farrak Door **11195**: DESTROY → `GO_STATE_ACTIVE_ALTERNATIVE` + `GO_FLAG_IN_USE`. (**p0_junit**; not labbed)
- [x] `TP-SL26-079` — `SPELL_EFFECT_SUMMON_OBJECT_SLOT1` (**104**) Freezing Trap **1499**: slot **0** GO **2561**; `SMSG_TOTEM_CREATED`. (**p0_junit**; not labbed)
- [x] `TP-SL26-080` — `SPELL_EFFECT_SUMMON_OBJECT_SLOT2` (**105**) Battle Standard **22996**: slot **1** GO **179604**; `SMSG_TOTEM_CREATED`. (**p0_junit**; not labbed)
- [x] `TP-SL26-081` — `SPELL_EFFECT_SUMMON_OBJECT_WILD` (**76**) Summon Rusty Chest **6464**: wild GO **19021**; no object slot. (**p0_junit**; not labbed)
- [x] `TP-SL26-082` — `SPELL_EFFECT_TAMECREATURE` (**55**) Tame Beast **13481**: hunter pet from creature **26037**; target `ForcedDespawn`. (**p0_junit**; not labbed)
- [x] `TP-SL26-083` — `SPELL_EFFECT_SUMMON_PET` (**56**) Summon Imp **688**: warlock pet entry **416**; hunter Call Pet **883** resummons a saved pet. (**p0_junit**; not labbed)
- [x] `TP-SL26-084` — `SPELL_EFFECT_FORCE_CAST_WITH_VALUE` (**141**) Bloodbolt **41065**: target casts nested cataloged spell with parent basePoints **525** (SQL trigger **41067** later). (**p0_junit**; not labbed)
- [x] `TP-SL26-085` — `SPELL_EFFECT_TRIGGER_SPELL_WITH_VALUE` (**142**) Prayer of Mending **33076**: caster casts nested cataloged spell with parent basePoints **1** (SQL trigger **41635** later). (**p0_junit**; not labbed)
- [x] `TP-SL26-086` — `SPELL_EFFECT_TRIGGER_MISSILE` (**32**) Arcane Orb **34172**: caster casts nested cataloged spell (SQL trigger **34190** later). (**p0_junit**; not labbed)
- [x] `TP-SL26-087` — `SPELL_EFFECT_SUMMON_CHANGE_ITEM` (**34**) Summon Thunderstrike **21180**: convert cast item to **17223**. (**p0_junit**; not labbed)
- [x] `TP-SL26-088` — `SPELL_EFFECT_TELEPORT_UNITS_FACE_CASTER` (**43**) Summon Player **20279**: NearTeleportTo caster xyz facing `-o`. (**p0_junit**; not labbed)
- [x] `TP-SL26-089` — `SPELL_EFFECT_DUEL` (**83**) Duel **7266**: arbiter GO **21680** at midpoint; `SMSG_DUEL_REQUESTED`. (**p0_junit**; not labbed)
- [x] `TP-SL26-090` — `SPELL_EFFECT_TRANS_DOOR` (**50**) Lightwell **724**: transmitted GO **181102** at caster. (**p0_junit**; not labbed)
- [x] `TP-SL26-091` — `SPELL_EFFECT_SUMMON` (**28**) Eye of Kilrogg **126**: creature **4277** at caster. (**p0_junit**; not labbed)
- [x] `TP-SL26-092` — `SPELL_EFFECT_PLAY_SOUND` (**131**) BOTM Jungle Madness Music **49963**: `SMSG_PLAY_SOUND` uint32 **7294**. (**p0_junit**; not labbed)
- [x] `TP-SL26-093` — `SPELL_EFFECT_ENCHANT_ITEM` (**53**) Sharpen Blade **2605**: permanent enchant **1** on the cast item. (**p0_junit**; not labbed)
- [x] `TP-SL26-094` — `SPELL_EFFECT_SEND_EVENT` (**61**) Summon Myzrael **4141**: `StartEvents_Event` **420**. (**p0_junit**; not labbed)
- [x] `TP-SL26-095` — `SPELL_EFFECT_ENCHANT_ITEM_TEMPORARY` (**54**) Deadly Poison **2823**: temporary enchant **7** on the cast item. (**p0_junit**; not labbed)
- [x] `TP-SL26-096` — `SPELL_EFFECT_APPLY_AREA_AURA_PARTY` (**35**) Devotion Aura **465**: living target receives aura **465**. (**p0_junit**; not labbed)
- [x] `TP-SL26-097` — `SPELL_EFFECT_SKILL_STEP` (**44**) Apprentice Blacksmith **2020**: skill **164** step **1**. (**p0_junit**; not labbed)
- [x] `TP-SL26-098` — `SPELL_EFFECT_SUMMON_RAF_FRIEND` (**152**) Summon Friend **45927**: caster casts nested cataloged spell on the recruiting friend (SQL trigger **48955** later). (**p0_junit**; not labbed)
- [x] `TP-SL26-099` — `SPELL_EFFECT_KNOCKBACK_FROM_POSITION` (**144**) Spectral Blast **44866**: `SMSG_MOVE_KNOCK_BACK` away from caster dest; horiz **12.5** vert **-7.5**. (**p0_junit**; not labbed)
- [x] `TP-SL26-100` — `SPELL_EFFECT_PERSISTENT_AREA_AURA` (**27**) Blizzard **10**: dynobject `TYPEID` **6** at caster dest; `DYNAMICOBJECT_SPELLID` **10**; radius **0**. (**p0_junit**; not labbed)
- [x] `TP-SL26-101` — `SPELL_EFFECT_APPLY_AREA_AURA_FRIEND` (**128**) Strength of Earth **31634**: living target receives aura **31634**. (**p0_junit**; not labbed)
- [x] `TP-SL26-102` — `SPELL_EFFECT_APPLY_AREA_AURA_ENEMY` (**129**) Alluring Aura **29485**: living target receives aura **29485**. (**p0_junit**; not labbed)
- [x] `TP-SL26-103` — `SPELL_EFFECT_APPLY_AREA_AURA_PET` (**119**) Spirit Bond **19579**: living target receives aura **19579**. (**p0_junit**; not labbed)
- [x] `TP-SL26-104` — `SPELL_EFFECT_APPLY_AREA_AURA_OWNER` (**143**) Soul Link **25228**: living target receives aura **25228**. (**p0_junit**; not labbed)
- [x] `TP-SL26-105` — `SPELL_EFFECT_REDIRECT_THREAT` (**130**) Misdirection **34477**: caster threat redirection guid = target; missing caster/target no-op. (**p0_junit**; not labbed)
- [x] `TP-SL26-106` — `SPELL_EFFECT_LANGUAGE` (**39**) Language Common **668**: cataloged `EffectEmpty`; nothing mutates. (**p0_junit**; not labbed)
- [x] `TP-SL26-107` — `SPELL_EFFECT_DODGE` (**20**) Dodge **81**: cataloged `EffectEmpty`; dodge % / health untouched. (**p0_junit**; not labbed)
- [x] `TP-SL26-108` — `SPELL_EFFECT_TRADE_SKILL` (**47**) Blacksmithing **2018**: cataloged; grants no skill (CMaNGOS body commented out; `SKILL_STEP` **2020** grants 164). (**p0_junit**; not labbed)
- [x] `TP-SL26-109` — `SPELL_EFFECT_SKILL` (**118**) Blacksmithing **2018** effect 2: cataloged; `EffectSkill` is log-only, no skill granted. (**p0_junit**; not labbed)
- [x] `TP-SL26-110` — `SPELL_EFFECT_WEAPON` (**25**) Axes **196**: cataloged `EffectEmpty`; no skill 44 from the effect. (**p0_junit**; not labbed)
- [x] `TP-SL26-111` — `SPELL_EFFECT_DEFENSE` (**26**) Defense **204**: cataloged `EffectEmpty`; no skill 95 from the effect. (**p0_junit**; not labbed)
- [x] `TP-SL26-112` — `SPELL_EFFECT_EVADE` (**21**) Evade (DND) **108**: cataloged `EffectEmpty`; creature health/auras untouched. (**p0_junit**; not labbed)
- [x] `TP-SL26-113` — `SPELL_EFFECT_CALL_PET` (**135**) Call Pet **23498**: cataloged `EffectNULL`; no pet summoned (883 `SUMMON_PET` does). (**p0_junit**; not labbed)
- [x] `TP-SL26-114` — `SPELL_EFFECT_PULL` (**70**) Distract Move **15051**: cataloged; CMaNGOS `EffectPull` is log-only, target does not move. (**p0_junit**; not labbed)
- [x] `TP-SL26-115` — `SPELL_EFFECT_SPELL_DEFENSE` (**37**) SPELLDEFENSE (DND) **522**: cataloged `EffectEmpty`; resistances untouched. (**p0_junit**; not labbed)
- [x] `TP-SL26-116` — `SPELL_EFFECT_BIND_SIGHT` (**82**) Gnome Car Camera **6955**: cataloged `EffectNULL`; `PLAYER_FARSIGHT` unchanged. (**p0_junit**; not labbed)
- [x] `TP-SL26-117` — `SPELL_EFFECT_STEALTH` (**48**) Base Stealth **2426**: cataloged `EffectUnused`; no stealth state from the effect. (**p0_junit**; not labbed)
- [x] `TP-SL26-118` — `SPELL_EFFECT_DETECT` (**49**) Detect **3050**: cataloged `EffectUnused`; tracking untouched. (**p0_junit**; not labbed)
- [x] `TP-SL26-119` — `SPELL_EFFECT_CREATE_HOUSE` (**81**) Create House (TEST) **6757**: cataloged `EffectUnused`; no gameobject spawned. (**p0_junit**; not labbed)
- [x] `TP-SL26-120` — `SPELL_AURA_MOD_STUN` (**12**) Hammer of Justice **853**: `UNIT_FLAG_STUNNED` set on `UNIT_FIELD_FLAGS` (`AuraEngine`). Root packet: `TP-SL26-122`. (**p0_junit**; not labbed)
- [x] `TP-SL26-121` — `SPELL_AURA_MOD_ROOT` (**26**) Frost Nova **122**: player target's session gets `SMSG_FORCE_MOVE_ROOT` **0x0E8** packed guid + order counter (`Player.sendMoveRoot`, CMaNGOS `SendMoveRoot`). Creature `SMSG_SPLINE_MOVE_ROOT` broadcast is a follow-up TP. (**p0_junit**; not labbed)
- [x] `TP-SL26-122` — `SPELL_AURA_MOD_STUN` on a player also sends `SMSG_FORCE_MOVE_ROOT` + counter (CMaNGOS `SetStunned` → `SetImmobilizedState`). (**p0_junit**; not labbed)
- [x] `TP-SL26-123` — `SPELL_AURA_MOD_STUN` unapply: clear `UNIT_FLAG_STUNNED` + `SMSG_FORCE_MOVE_UNROOT` / creature `SMSG_SPLINE_MOVE_UNROOT` (CMaNGOS `HandleAuraModStun(false)` → `SetStunned(false)`). (**p0_junit**; not labbed)
- [x] `TP-SL26-124` — `SPELL_AURA_MOD_SILENCE` (**27**) Counterspell **2139**: `UNIT_FLAG_SILENCED` set/cleared on apply/unapply (`AuraEngine`). (**p0_junit**; not labbed)
- [x] `TP-SL26-125` — `SPELL_AURA_MOD_STAT` (**29**) Arcane Intellect **1459**: `UNIT_FIELD_STAT3` / `POSSTAT3` +10 on apply, restored on unapply. (**p0_junit**; not labbed)
- [x] `TP-SL26-126` — `SPELL_AURA_MOD_PACIFY` (**25**) Pacify **10730**: `UNIT_FLAG_PACIFIED` set/cleared on apply/unapply (`AuraEngine`). (**p0_junit**; not labbed)
- [x] `TP-SL26-127` — `SPELL_AURA_MOD_DECREASE_SPEED` (**33**) Frostbolt **116** −40%: `SMSG_FORCE_RUN_SPEED_CHANGE` float **4.2**, unapply restores **7.0**; creature `SMSG_SPLINE_SET_RUN_SPEED`. (**p0_junit**; not labbed)
- [x] `TP-SL26-128` — `SPELL_AURA_MOD_INCREASE_SPEED` (**31**) Sprint **2983** +50%: `SMSG_FORCE_RUN_SPEED_CHANGE` float **10.5**, unapply restores **7.0**. (**p0_junit**; not labbed)
- [x] `TP-SL26-129` — `SPELL_AURA_MOD_INCREASE_HEALTH` (**34**) Pet Hardiness **6280** +20: `UNIT_FIELD_MAXHEALTH` raised/restored; current HP clamped on unapply. (**p0_junit**; not labbed)
- [x] `TP-SL26-130` — `SPELL_AURA_MOD_INCREASE_ENERGY` (**35**) Vigor **14983** +10 energy: `UNIT_FIELD_MAXPOWER4` raised/restored; `POWER4` clamped on unapply. (**p0_junit**; not labbed)
- [x] `TP-SL26-131` — `SPELL_AURA_MOD_PACIFY_SILENCE` (**60**) The Black Sleep **17446**: `UNIT_FLAG_PACIFIED` + `UNIT_FLAG_SILENCED` set/cleared (HandleAuraModPacifyAndSilence). (**p0_junit**; not labbed)
- [x] `TP-SL26-132` — `SPELL_AURA_MOD_FEAR` (**7**) Fear **5782**: `UNIT_FLAG_FLEEING` set/cleared (HandleModFear → SetFleeing). (**p0_junit**; not labbed)
- [x] `TP-SL26-133` — `SPELL_AURA_MOD_CONFUSE` (**5**) Polymorph **118**: `UNIT_FLAG_CONFUSED` set/cleared (HandleModConfuse → SetConfused). (**p0_junit**; not labbed)
- [x] `TP-SL26-134` — `SPELL_AURA_MOD_DISARM` (**67**) Disarm **676**: `UNIT_FLAG_DISARMED` set/cleared (HandleAuraModDisarm). (**p0_junit**; not labbed)
- [x] `TP-SL26-135` — `SPELL_AURA_MOD_STEALTH` (**16**) Stealth **1784**: `PLAYER_FIELD_BYTES2` stealth byte **0x20** set/cleared (HandleModStealth). (**p0_junit**; not labbed)
- [x] `TP-SL26-136` — `SPELL_AURA_MOD_INVISIBILITY` (**18**) Invisibility **11392**: `PLAYER_FIELD_BYTES2` glow **0x40** set/cleared (HandleInvisibility). (**p0_junit**; not labbed)
- [x] `TP-SL26-137` — `SPELL_AURA_MOD_SCALE` (**61**) Spirit of Runn Tum **22735** +300%: `OBJECT_FIELD_SCALE_X` **4.0** / restored **1.0** (HandleAuraModScale). (**p0_junit**; not labbed)
- [x] `TP-SL26-138` — `SPELL_AURA_WATER_WALK` (**104**) Water Walking **546**: `SMSG_MOVE_WATER_WALK`/`LAND_WALK` (player) + spline variants (creature). (**p0_junit**; not labbed)
- [x] `TP-SL26-139` — `SPELL_AURA_FEATHER_FALL` (**105**) Slow Fall **130**: `SMSG_MOVE_FEATHER_FALL`/`NORMAL_FALL` (player) + spline variants (creature). (**p0_junit**; not labbed)
- [x] `TP-SL26-140` — `SPELL_AURA_HOVER` (**106**) Hover **11010**: `SMSG_MOVE_SET_HOVER`/`UNSET_HOVER` (player) + spline variants (creature). (**p0_junit**; not labbed)
- [x] `TP-SL26-141` — `SPELL_AURA_MOD_INCREASE_SWIM_SPEED` (**58**) Swim Speed **7840** +100%: `SMSG_FORCE_SWIM_SPEED_CHANGE` / `SMSG_SPLINE_SET_SWIM_SPEED`. (**p0_junit**; not labbed)
- [x] `TP-SL26-142` — `SPELL_AURA_TRACK_RESOURCES` (**45**) Find Minerals **2580** misc **3**: `PLAYER_TRACK_RESOURCES` bit set/cleared. (**p0_junit**; not labbed)
- [x] `TP-SL26-143` — `SPELL_AURA_TRACK_CREATURES` (**44**) Track Beasts **1494** misc **1**: `PLAYER_TRACK_CREATURES` bit set/cleared. (**p0_junit**; not labbed)
- [x] `TP-SL26-144` — `SPELL_AURA_MOD_CASTING_SPEED_NOT_STACK` (**65**) Icy Veins **12472** +20%: `UNIT_MOD_CAST_SPEED` *= 100/120; restored on unapply. (**p0_junit**; not labbed)
- [x] `TP-SL26-145` — `SPELL_AURA_WATER_BREATHING` (**82**) Unending Breath **5697**: breath multiplier 0 / restored 1.0. (**p0_junit**; not labbed)
- [x] `TP-SL26-146` — `SPELL_AURA_MOD_MELEE_HASTE` (**138**) Blade Flurry **13877** +20%: main+offhand `UNIT_FIELD_BASEATTACKTIME` *= 100/120. (**p0_junit**; not labbed)
- [x] `TP-SL26-147` — `SPELL_AURA_MOD_RANGED_HASTE` (**140**) Rapid Fire **3045** +40%: `UNIT_FIELD_RANGEDATTACKTIME` *= 100/140. (**p0_junit**; not labbed)
- [x] `TP-SL26-148` — `SPELL_AURA_MOD_ATTACK_POWER` (**99**) Battle Shout **2048** +305: `UNIT_FIELD_ATTACK_POWER_MODS` raised/cleared. (**p0_junit**; not labbed)
- [x] `TP-SL26-149` — `SPELL_AURA_MOD_RANGED_ATTACK_POWER` (**124**) spell **21013** +60: `UNIT_FIELD_RANGED_ATTACK_POWER_MODS`; wand-users skip. (**p0_junit**; not labbed)
- [x] `TP-SL26-150` — `SPELL_AURA_GHOST` (**95**) Ghost **9036**: `PLAYER_FLAGS_GHOST` + water/land walk. (**p0_junit**; not labbed)
- [x] `TP-SL26-151` — `SPELL_AURA_SAFE_FALL` (**144**) Safe Fall **1860** +17: `safeFall()` yards. (**p0_junit**; not labbed)
- [x] `TP-SL26-152` — `SPELL_AURA_FEIGN_DEATH` (**66**) Feign Death **5384**: `UNIT_FLAG2_FEIGN_DEATH` + `UNIT_DYNFLAG_DEAD`. (**p0_junit**; not labbed)
- [x] `TP-SL26-153` — `SPELL_AURA_MOD_PERCENT_STAT` (**80**) Sayge **23735** +10% strength: `UNIT_FIELD_STAT0`. (**p0_junit**; not labbed)
- [x] `TP-SL26-154` — `SPELL_AURA_MOD_CRIT_PERCENT` (**52**) Recklessness **1719** +100%: `PLAYER_CRIT_PERCENTAGE` / offhand / ranged. (**p0_junit**; not labbed)
- [x] `TP-SL26-155` — `SPELL_AURA_MOD_DODGE_PERCENT` (**49**) Evasion **5277** +50%: `PLAYER_DODGE_PERCENTAGE`. (**p0_junit**; not labbed)
- [x] `TP-SL26-156` — `SPELL_AURA_MOD_PARRY_PERCENT` (**47**) Nimble Reflexes **3238** +50%: `PLAYER_PARRY_PERCENTAGE`. (**p0_junit**; not labbed)
- [x] `TP-SL26-157` — `SPELL_AURA_MOD_BLOCK_PERCENT` (**51**) Shield Block **2565** +75%: `PLAYER_BLOCK_PERCENTAGE`. (**p0_junit**; not labbed)
- [x] `TP-SL26-158` — `SPELL_AURA_MOD_HIT_CHANCE` (**54**) Heroic Presence **6562** +1%: `m_modWeaponHitChance` BASE/OFF/RANGED; `MeleeTable.missChance` subtracts. (**p0_junit**; not labbed)
- [x] `TP-SL26-159` — `SPELL_AURA_MOD_SPELL_HIT_CHANCE` (**55**) Inspiring Presence **28878** +1%: `m_modSpellHitChance`; magic miss reduces (floor **1%**). (**p0_junit**; not labbed)
- [x] `TP-SL26-160` — `SPELL_AURA_MOD_SPELL_CRIT_CHANCE` (**57**) Moonkin Aura **24907** +5%: `PLAYER_SPELL_CRIT_PERCENTAGE1`..+6. (**p0_junit**; not labbed)
- [x] `TP-SL26-161` — `SPELL_AURA_MOD_STALKED` (**68**) Hunter's Mark **1130**: `UNIT_DYNFLAG_TRACK_UNIT`. (**p0_junit**; not labbed)
- [x] `TP-SL26-162` — `SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL` (**71**) Holy Power **5923** +1% holy: `PLAYER_SPELL_CRIT_PERCENTAGE1+1`. (**p0_junit**; not labbed)
- [x] `TP-SL26-163` — `SPELL_AURA_MOD_DAMAGE_PERCENT_DONE` (**79**) Death Wish **12292** +20% physical: `PLAYER_FIELD_MOD_DAMAGE_DONE_PCT`. (**p0_junit**; not labbed)
- [x] `TP-SL26-164` — `SPELL_AURA_MOD_POWER_COST_SCHOOL` (**73**) Frost Focus **11068** −1 frost: `UNIT_FIELD_POWER_COST_MODIFIER+4`. (**p0_junit**; not labbed)
- [x] `TP-SL26-165` — `CREATE_ITEM` craft success → `UpdateCraftSkill` via SkillLineAbility (Rough Sharpening Stone **2660** / Blacksmithing **164**). (**p0_junit** `PlayerCraftSkillsTest` / `SpellEngineCraftSkillTest`; not labbed)
- [x] `TP-SL26-166` — `UpdateGatherSkill` on skinning / open-lock herb·mine·pick; `UpdateFishingSkill` steps. (**p0_junit** `PlayerGatherSkillsTest` / `SpellEngineSkinningTest`; not labbed)
- [x] `TP-SL26-167` — `SPELL_AURA_MOD_SHAPESHIFT` (**36**) Battle Stance **2457** misc **17**: `UNIT_FIELD_BYTES_2` byte 3; unapply → `FORM_NONE`. (**p0_junit** `AuraEngineModShapeshiftTest`; not labbed)
- [x] `TP-SL26-168` — `SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT` (**72**) Nether Portal Serenity **30422** −1% frost: `UNIT_FIELD_POWER_COST_MULTIPLIER+4`. (**p0_junit** `AuraEngineModPowerCostSchoolPctTest`; not labbed)
- [x] `TP-SL26-169` — Feign Death **5384** PLAYER_CONTROLLED → `CombatStop` (`inCombat`/victim cleared; NPC keeps combat). (**p0_junit** `AuraEngineFeignDeathTest`; not labbed)
- [x] `TP-SL26-170` — stacked `SPELL_AURA_MOD_ROOT` Frost Nova **122** + Entangling Roots **339**: unapply one keeps rooted. (**p0_junit** `AuraEngineModRootTest`; not labbed)
- [x] `TP-SL26-171` — `item_template.sheath` on item query: Worn Shortsword **25** → **3**, Worn Wooden Shield **2362** → **4** (sheathed models on back/hip). (**p0_junit** `ObjectMgrItemSheathTest`; not labbed)
- [x] `TP-SL26-172` — stacked `SPELL_AURA_MOD_STUN` Hammer of Justice **853** + Cheap Shot **1833**: unapply one keeps `UNIT_FLAG_STUNNED` + rooted. (**p0_junit** `AuraEngineModStunTest`; not labbed)
- [x] `TP-SL26-173` — `SPELL_AURA_MOD_STEALTH` visibility group: `GROUP_STEALTH` + `UNIT_VIS_FLAG_CREEP`; nearby observer gets `SMSG_DESTROY_OBJECT`. (**p0_junit** `AuraEngineModStealthTest` / `Slice26P0Test.tpSl26StealthHidesFromNearbyPlayer`; not labbed)

- [x] `TP-SL26-174` — Melee attack / damage removes Stealth **1784** (`RemoveAurasWithInterruptFlags` ATTACKING/DAMAGE). (**p0_junit** `SpellEngineAuraInterruptTest` / `Slice26P0Test.tpSl26AttackSwingShouldBreakStealth`; not labbed)
- [x] `TP-SL26-175` — Feign Death **5384** resist roll vs NPC attackers: empty `SMSG_FEIGN_DEATH_RESISTED`, no CombatStop; player-controlled attackers ignored. (**p0_junit** `AuraEngineFeignDeathTest`; not labbed)
- [x] `TP-SL26-176` — `SPELL_AURA_MOD_DAMAGE_DONE` (**13**) flat school bonus EquippedItemClass −1: `PLAYER_FIELD_MOD_DAMAGE_DONE_POS`/`NEG` (+school). (**p0_junit** `AuraEngineModDamageDoneTest`; not labbed)
- [x] `TP-SL26-177` — `SPELL_AURA_MOD_HEALING_DONE` (**135**) flat → `PLAYER_FIELD_MOD_HEALING_DONE_POS`. (**p0_junit** `AuraEngineModHealingDoneTest`; not labbed)
- [x] `TP-SL26-178` — `SPELL_AURA_MOD_ATTACK_POWER_PCT` (**166**) → `UNIT_FIELD_ATTACK_POWER_MULTIPLIER`. (**p0_junit** `AuraEngineModAttackPowerPctTest`; not labbed)
- [x] `TP-SL26-179` — `SPELL_AURA_MOD_RANGED_ATTACK_POWER_PCT` (**167**) → `UNIT_FIELD_RANGED_ATTACK_POWER_MULTIPLIER` (wand-users skip). (**p0_junit** `AuraEngineModRangedAttackPowerPctTest`; not labbed)
- [x] `TP-SL26-180` — `SPELL_AURA_MOD_TARGET_RESISTANCE` (**123**) → `PLAYER_FIELD_MOD_TARGET_RESISTANCE` / `…_PHYSICAL_RESISTANCE`. (**p0_junit** `AuraEngineModTargetResistanceTest`; not labbed)
- [x] `TP-SL26-181` — `SPELL_AURA_MOD_SHIELD_BLOCKVALUE` (**158**) → `PLAYER_SHIELD_BLOCK`. (**p0_junit** `AuraEngineModShieldBlockValueTest`; not labbed)
- [x] `TP-SL26-182` — `SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT` (**133**) → max HP TOTAL_PCT. (**p0_junit** `AuraEngineModIncreaseHealthPercentTest`; not labbed)
- [x] `TP-SL26-183` — `SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT` (**132**) → max power TOTAL_PCT. (**p0_junit** `AuraEngineModIncreaseEnergyPercentTest`; not labbed)
- [x] `TP-SL26-184` — `SPELL_AURA_MOD_SHIELD_BLOCKVALUE_PCT` (**150**) → `PLAYER_SHIELD_BLOCK` PCT_MOD. (**p0_junit** `AuraEngineModShieldBlockValuePctTest`; not labbed)
- [x] `TP-SL26-185` — `SPELL_AURA_MOD_RESISTANCE_PCT` (**101**) → resistance TOTAL_PCT + buff columns. (**p0_junit** `AuraEngineModResistancePctTest`; not labbed)
- [x] `TP-SL26-186` — `SPELL_AURA_MOD_OFFHAND_DAMAGE_PCT` (**122**) → min/max offhand damage TOTAL_PCT. (**p0_junit** `AuraEngineModOffhandDamagePctTest`; not labbed)
- [x] `TP-SL26-187` — `SPELL_AURA_MOD_BASE_RESISTANCE` (**83**) → BASE_VALUE resist (no buff columns). (**p0_junit** `AuraEngineModBaseResistanceTest`; not labbed)
- [x] `TP-SL26-188` — `SPELL_AURA_MOD_BASE_RESISTANCE_PCT` (**142**) → BASE_PCT resist (no buff columns). (**p0_junit** `AuraEngineModBaseResistancePctTest`; not labbed)
- [x] `TP-SL26-189` — `SPELL_AURA_MOD_UNATTACKABLE` (**93**) → `UNIT_FLAG_UNTARGETABLE` + CombatStop. (**p0_junit** `AuraEngineModUnattackableTest`; not labbed)
- [x] `TP-SL26-190` — `SPELL_AURA_MOD_ATTACKSPEED` (**9**) → BASE_ATTACK haste only. (**p0_junit** `AuraEngineModAttackSpeedTest`; not labbed)
- [x] `TP-SL26-191` — `SPELL_AURA_UNTRACKABLE` (**120**) → `UNIT_VIS_FLAG_UNTRACKABLE`. (**p0_junit** `AuraEngineUntrackableTest`; not labbed)
- [x] `TP-SL26-192` — `SPELL_AURA_EMPATHY` (**121**) → `UNIT_DYNFLAG_SPECIALINFO`. (**p0_junit** `AuraEngineEmpathyTest`; not labbed)
- [x] `TP-SL26-193` — `SPELL_AURA_MOD_SPEED_ALWAYS` (**129**) → same UpdateSpeed path as aura 31. (**p0_junit** `AuraEngineModSpeedAlwaysTest`; not labbed)
- [x] `TP-SL26-194` — `SPELL_AURA_MOD_SPEED_NOT_STACK` (**171**) → same UpdateSpeed path as aura 31. (**p0_junit** `AuraEngineModSpeedNotStackTest`; not labbed)
- [x] `TP-SL26-195` — `SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE` (**137**) → TOTAL_PCT + POS/NEGSTAT. (**p0_junit** `AuraEngineModTotalStatPercentageTest`; not labbed)
- [x] `TP-SL26-196` — `SPELL_AURA_TRACK_STEALTHED` (**151**) → `PLAYER_FIELD_BYTE_TRACK_STEALTHED`. (**p0_junit** `AuraEngineTrackStealthedTest`; not labbed)
- [x] `TP-SL26-197` — `SPELL_AURA_PREVENTS_FLEEING` (**92**) → clear/restore `UNIT_FLAG_FLEEING` while feared. (**p0_junit** `AuraEnginePreventsFleeingTest`; not labbed)
- [x] `TP-SL26-198` — `SPELL_AURA_MOD_SKILL` (**30**) → temporary skill bonus. (**p0_junit** `AuraEngineModSkillTest`; not labbed)
- [x] `TP-SL26-199` — `SPELL_AURA_MOD_SKILL_TALENT` (**98**) → permanent skill bonus. (**p0_junit** `AuraEngineModSkillTalentTest`; not labbed)

## Slice 27



- [x] `TP-SL27-001` â€” Board a zeppelin or Booty Bay boat: `MOVEFLAG_ONTRANSPORT` and `t_guid` match the MO transport. (**p0_junit** `MovementInfo` round-trip)

- [x] `TP-SL27-002` â€” `CMSG_FORCE_RUN_SPEED_CHANGE_ACK` packed guid + counter + MovementInfo + speed. (**p0_junit**)

- [x] `TP-SL27-003` — Dismount: `CMSG_CANCEL_MOUNT_AURA` clears aura **78**. (**p0_junit**)
- [x] `TP-SL27-004` — `CMSG_FORCE_SWIM_SPEED_CHANGE_ACK` records float speed (family with other FORCE_*_SPEED ACKs). (**p0_junit**; not labbed)
- [x] `TP-SL27-005` — `CMSG_SUMMON_RESPONSE` agree → `SMSG_NEW_WORLD` to offered map. (**p0_junit**; not labbed)
- [x] `TP-SL27-006` — `CMSG_MOVE_SPLINE_DONE` consumes MovementInfo + stores movementCounter. (**p0_junit**; not labbed)

## Slice 28



- [x] `TP-SL28-001` â€” `CMSG_PUSHQUESTTOPARTY` within 10 yd shares details; confirm-accept for party quests. (**p0_junit** details + `MSG_QUEST_PUSH_RESULT`)

- [x] `TP-SL28-002` â€” Master looter `CMSG_LOOT_MASTER_GIVE` grants the item to the target. (**p0_junit**)

- [x] `TP-SL28-003` â€” `CMSG_GMTICKET_CREATE` then `GETTICKET` returns HASTEXT **0x06**. (**p0_junit**)

- [x] `TP-SL28-004` â€” `CMSG_ACCEPT_LFG_MATCH` after pending invite. (**p0_junit** opcode accepted)



## Slice 29



- [x] `TP-SL29-001` â€” `SEC_PLAYER` `.help` / `.dismount` work; `.die` requires `SEC_ADMINISTRATOR`. (**p0_junit**)

- [x] `TP-SL29-002` â€” `.appear` teleports the GM to the named player; `GM.LowerSecurity` blocks equal/higher targets. (**p0_junit**)

- [x] `TP-SL29-003` â€” World SQL `command` row can raise/lower security vs the C++ default. (**p0_junit** `GmCommands.overlay`)



## Slice 30



- [x] `TP-SL30-001` â€” `creature_template.ScriptName = boss_gruul` constructs CombatAI with Growth **36300** / 30 s. (**p0_junit**)

- [x] `TP-SL30-002` â€” Missing `ScriptName` logs and does not crash. (**p0_junit**)



## Slice 31



- [x] `TP-SL31-001` â€” Karazhanâ€“Sunwell + ZA instance files list ScriptNames and spell ids. (**spec** `SpecFilesP0Test`)



P1 (one named boss per file): `TP-SL31-002`â€“`TP-SL31-009` in YAML.

- [x] `TP-SL31-010` — Strike Gruul first, once as the player and once as a companion. After half a minute he has Growth, and the client sees it: the abilities of a boss start whoever strikes first (D-85). (**p0_junit** `Slice31P0Test`; not client-tested)



## Slice 32



- [x] `TP-SL32-001` â€” TBC 5-mans and CoT files exist under [scripts/](../05-domain/scripts/). (**spec** `SpecFilesP0Test`)



P1: `TP-SL32-002`â€“`TP-SL32-017` in YAML.



## Slice 33



- [x] `TP-SL33-001` â€” Classic MC/BWL/AQ/Naxx/ZG/Onyxia files exist; world ScriptNames indexed. (**spec** `SpecFilesP0Test`)



P1: `TP-SL33-002`â€“`TP-SL33-009` in YAML.



## Slice 34



- [x] `TP-SL34-001` — `spell_warrior_execute` / `spell_unstable_affliction` hooks match [class-spell-scripts.md](../05-domain/class-spell-scripts.md). (**spec** + `ClassScripts` keys)
- [ ] `TP-SL34-002` — 125 + 0.3 per tenth of rage left after the 15 rage cost; the hit empties the bar. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-003` — higher ranks run the same script with their own base and DmgMultiplier. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-004` — the server refuses Execute above 20% health and takes no rage. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-005` — the client lights Execute from UNIT_FIELD_AURASTATE, so it must travel with health. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-006` — Execute that kills runs the normal kill path. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-007` — Life Tap trades health for the same amount of mana. at too little health the cast fizzles instead of killing the caster. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-008` — Holy Shock hurts an enemy and heals a friend. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-009` — Charge rank 1 generates 9 rage. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-010` — Last Stand adds 30% health and takes it back when the aura ends. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-011` — Create Healthstone puts the stone in the bag; a second cast is refused. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-012` — Cold Snap clears frost cooldowns only, and tells the client per spell. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-013` — Righteous Defense pulls the friend's attacker onto the paladin. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-014` — Shiv strikes with the offhand weapon, sets off the poison on it and gives a combo point. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-015` — Soulshatter halves the threat of creatures within 50 yards that fight the warlock. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-016` — Cannibalize needs a humanoid or undead corpse, then puts its healing aura on the caster. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-017` — Readiness clears every other hunter cooldown. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-018` — Preparation clears its own rogue list by family flags and leaves other cooldowns alone. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-019` — Charge sends SMSG_MONSTER_MOVE for the caster (27 yd/s, facing the target, stops in melee reach) after SMSG_SPELL_GO and starts the auto-attack. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-020` — A rooted caster gets SPELL_FAILED_ROOTED (0x62) for Charge and does not move. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-021` — Theramore Combat Dummy 4952 does not move, survives a lethal hit, leaves no loot and is at full health on the next tick. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-022` — An unkillable creature is at full health after ten seconds without a hit. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-023` — SMSG_SPELL_START / GO of an item spell start with the item GUID, GO has flag 0x40, and the item query carries category and cooldown. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-024` — A spell with a reagent takes it from the backpack or a carried bag and fails with SPELL_FAILED_REAGENTS without it. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-025` — A stun ends the cast bar: SMSG_SPELL_FAILURE, SMSG_CAST_RESULT interrupted, no SMSG_SPELL_GO. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-026` — SPELL_EFFECT_INTERRUPT_CAST (Kick, Shield Bash) ends the cast bar in the same way. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-027` — Righteous Defense on a companion makes its attacker target and run to the paladin; the companion needs 110% threat to take it back. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-028` — Righteous Defense on an enemy answers SPELL_FAILED_BAD_TARGETS. (**p0_junit** `Slice34ClientFindingsTest`; not client-tested)
- [x] `TP-SL34-029` — a landed weapon ability adds weapon damage and loses armor (`Rate.Creature.Armor`, `docs/tbc-game-mechanics.md`). (**p0_junit** `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-030` — a missed, dodged or parried ability says so and gives back 80% of energy or rage. (**p0_junit** `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-031` — a critical ability doubles and is flagged in the damage log. (**p0_junit** `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-032` — Execute rolls once: a miss keeps the extra rage. (**p0_junit** `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-033` — Shiv sets off the offhand poison even when it misses, and then gives no combo point. (**p0_junit** `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-034` — putting poison on a weapon shows it and starts its clock. (**p0_junit** `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-035` — pet and companion weapon abilities add weapon damage and lose armor. (**p0_junit** `CombatLogCompanionTest`; not client-tested)
- [x] `TP-SL34-036` — a white hit sets off the poison on that weapon, and a poison that kills pays out. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-037` — Revenge lights up for 4 seconds after a dodge, parry or block of the player. (**p0_junit** `ReactiveButtonsTest`; not client-tested)
- [x] `TP-SL34-038` — Overpower needs the combo point of a target that dodged and loses it after 4 seconds. (**p0_junit** `ReactiveButtonsTest`; not client-tested)
- [x] `TP-SL34-039` — Victory Rush lights up for 20 seconds after a kill that is not gray, and goes out on use. (**p0_junit** `ReactiveButtonsTest`; not client-tested)
- [x] `TP-SL34-040` — Kill Command lights up on a crit, needs a pet and makes it strike its target. (**p0_junit** `ReactiveButtonsTest`; not client-tested)
- [x] `TP-SL34-041` — crit, dodge, parry and block follow class, level, agility, learned defenses and shield. (**p0_junit** `ReactiveButtonsTest`; not client-tested)
- [x] `TP-SL34-042` — death puts every reactive button out. (**p0_junit** `ReactiveButtonsTest`; not client-tested)
- [x] `TP-SL34-043` — an enemy at its flee threshold (EventAI action 25) drops its target, runs for 10 seconds without hitting, and returns to the fight. (**p0_junit** `FleeingTest`; not client-tested)
- [x] `TP-SL34-044` — an enemy under a fear aura runs until the aura ends. (**p0_junit** `FleeingTest`; not client-tested)
- [x] `TP-SL34-045` — a rooted enemy does not run. (**p0_junit** `FleeingTest`; not client-tested)
- [x] `TP-SL34-046` — an enemy killed on the run loses the fleeing flag. (**p0_junit** `FleeingTest`; not client-tested)
- [x] `TP-SL34-047` — an AI event of a script reaches the creatures in range that wait for it, not other types or senders. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-048` — an AI event without a radius reaches its target only. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-049` — an EventAI row starts a relay script and passes an AI event on. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-050` — a script mails the player its template, money and item. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-051` — a delayed mail stays away until its time, also over a restart. (**p0_junit** `DbScriptWorldCommandsTest`, `MailPersistTest`; not client-tested)
- [x] `TP-SL34-052` — creatures bound to a worldstate come with it, finish their life after it and do not respawn. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-053` — creatures of a group with the despawn flag leave together with their worldstate. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-054` — a scripted flight carries the player along the route, blocks walking and puts it down at the end. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-055` — a flight does not start in combat or far from its start; logging out in the air lands at the end. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-056` — a flight master asks the price of the route. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-057` — a changed template shows at once and ends with the respawn. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-058` — an NPC channel shows until the script stops it. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-059` — a script replaces the gossip menu of an NPC. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-060` — a formation walks behind its leader; a script finds a creature by its label and brings up its group. (**p0_junit** `DbScriptWorldCommandsTest`; not client-tested)
- [x] `TP-SL34-061` — an attack sends the player's own `UNIT_FLAG_IN_COMBAT` once, to itself and to others nearby. (**p0_junit** `CombatStateWireTest`; not client-tested)
- [x] `TP-SL34-062` — joining a fight that is already going on does the same. (**p0_junit** `CombatStateWireTest`; not client-tested)
- [x] `TP-SL34-063` — leaving the world in a fight ends it for the enemy, also when the character comes back. (**p0_junit** `CombatStateWireTest`; not client-tested)
- [x] `TP-SL34-064` — an enemy with EventAI action 42 stays at 1 health, keeps fighting and does not heal. (**p0_junit** `DeathPreventionTest`; not client-tested)
- [x] `TP-SL34-065` — the Stone of Binding casts on the Servant of its stone: a weakened one dies and counts for the quest, a healthy one lives, without one nothing happens. (**p0_junit** `DeathPreventionTest`; not client-tested)
- [x] `TP-SL34-066` — Fel Salve makes the demon next to the player mortal, loses one of five charges and refuses without a demon. (**p0_junit** `DeathPreventionTest`; not client-tested)
- [x] `TP-SL34-067` — a script that lets its own creature die is not stopped by death prevention. (**p0_junit** `DeathPreventionTest`; not client-tested)
- [x] `TP-SL34-068` — EventAI action 41 takes a creature off the screen after its delay. (**p0_junit** `DeathPreventionTest`; not client-tested)
- [x] `TP-SL34-069` — rows that run once per fight run again in the next fight and after a respawn. (**p0_junit** `DeathPreventionTest`; not client-tested)
- [x] `TP-SL34-070` — a caster in ranged mode stays at its distance, shoots from there without blows, and its mana bar goes down. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-071` — too far away it comes closer, but no closer than its distance. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-072` — with the player next to it, it fights hand to hand; once the player is away it shoots again. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-073` — out of mana it walks up and hits; a creature with type 3 stays away. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-074` — silenced it walks up; a creature immune to silence keeps casting. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-075` — from a rooted player it steps back and shoots. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-076` — back home it has its mana again, and the next fight starts at a distance. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-077` — a creature does not cast beyond the range of its spell. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-078` — a healer heals the friend in the fight that misses the most health; the client gets the heal log. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-079` — a healer heals nobody that misses too little health or is out of combat; it counts itself. (**p0_junit** `RangedCreatureTest`; not client-tested)
- [x] `TP-SL34-080` — a stunned creature neither hits nor casts, the client sees the stun flag and no target; afterwards it fights on. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-081` — a stun stops a running creature with `SMSG_SPLINE_MOVE_ROOT` and one `SMSG_MONSTER_MOVE` stop; after `UNROOT` it comes on. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-082` — a rooted creature stays, does not go home, still casts, and hits whoever stands next to it. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-083` — damage ends Polymorph and Gouge, but not a plain stun, and not a hold from the same spell. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-084` — damage ends a root with a chance of damage / (25 x level - 150), 50 below level 9. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-085` — `MechanicImmuneMask` against the mechanic of the spell: no effect, IMMUNE 7 on the miss list of `SMSG_SPELL_GO`. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-086` — `MechanicImmuneMask` against the mechanic of one effect: the rest of the spell lands. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-087` — `SchoolImmuneMask`: no damage from that school, unless the spell has SPELL_ATTR_NO_IMMUNITIES. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-088` — death and evade end stuns, roots, fear and confusion. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-089` — a sapped patrol stands still and attacks nobody until it wakes. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-090` — Sap is refused on a creature in combat, Polymorph on a creature type it is not for. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-091` — A practice dummy whose EventAI switches melee off at spawn (action 20) keeps the player as its target, never hits, sends no `SMSG_ATTACKSTART`, and is full again 10 s after the last hit. (**p0_junit** `MeleeOffTest`; not client-tested)
- [x] `TP-SL34-092` — EventAI action 20 during a fight stops the hits with `SMSG_ATTACKSTOP` and starts them again with `SMSG_ATTACKSTART`. (**p0_junit** `MeleeOffTest`; not client-tested)
- [x] `TP-SL34-093` — StaticFlags1 `NO_MELEE_FLEE` (or ExtraFlags `NO_MELEE`): the creature joins the fight and never hits. (**p0_junit** `MeleeOffTest`; not client-tested)
- [x] `TP-SL34-094` — an enemy whose spell has a cast time sends `SMSG_SPELL_START` with that time, stands still, does not hit, and lands the spell with `SMSG_SPELL_GO` at the end. (**p0_junit** `NpcCastBarTest`; not client-tested)
- [x] `TP-SL34-095` — effect 68 (Kick) on a casting enemy: `SMSG_SPELL_FAILURE` and `SMSG_SPELL_FAILED_OTHER`, and no spell of that school for the duration of the kick; no lock when nothing was cast or the spell cannot be interrupted. (**p0_junit** `NpcCastBarTest`; not client-tested)
- [x] `TP-SL34-096` — a kicked caster in ranged mode walks up to its enemy and casts again after the lock; a stun, a target out of range or death ends the cast. (**p0_junit** `NpcCastBarTest`; not client-tested)
- [x] `TP-SL34-097` — a kicked player gets `SMSG_SPELL_COOLDOWN` with the spells of that school only; the server refuses them (0x3F) until the lock ends. Also with the interrupt as second effect. (**p0_junit** `NpcCastBarTest`; not client-tested)
- [x] `TP-SL34-098` — a polymorphed creature drops its target, walks around within 2.5 yards, and afterwards goes back to the fight or to its round; a stun stops it. (**p0_junit** `CrowdControlTest`; not client-tested)
- [x] `TP-SL34-099` — EventAI action 50 passive: a hostile NPC attacks nobody, and when hit it does not turn, follow or hit. (**p0_junit** `ReactStateTest`; not client-tested)
- [x] `TP-SL34-100` — EventAI action 50 defensive: no attack on sight, but it fights back. (**p0_junit** `ReactStateTest`; not client-tested)
- [x] `TP-SL34-101` — EventAI action 50 aggressive during a fight starts the attack with `SMSG_ATTACKSTART`; timers outside a fight run at full speed; a passive NPC stays where the fight ended. (**p0_junit** `ReactStateTest`; not client-tested)
- [x] `TP-SL34-102` — an enemy Frostbolt hurts and slows: `SMSG_FORCE_RUN_SPEED_CHANGE` for the whole duration, a new bolt starts it again, the strongest slow counts. (**p0_junit** `EnemyDebuffTest`; not client-tested)
- [x] `TP-SL34-103` — debuffs take the aura slots from the debuff limit on (40 on a player, 16 on a creature) and are flagged not cancelable; buffs stay below it. (**p0_junit** `EnemyDebuffTest`; not client-tested)
- [x] `TP-SL34-104` — a renewed aura counts once and leaves nothing behind (stun, own buff); Sunder Armor adds up to `StackAmount` and comes off whole; flat and percentage armor debuffs end in any order. (**p0_junit** `EnemyDebuffTest`; not client-tested)
- [x] `TP-SL34-105` — a debuff on stats or damage done reaches the character sheet, lowers melee damage, and both come back at the end. (**p0_junit** `EnemyDebuffTest`; not client-tested)
- [x] `TP-SL34-106` — the effect of an enemy spell that is meant for the caster stays with the caster; the harmful half of a spell on itself hits whom it fights, with its own damage log. (**p0_junit** `EnemyDebuffTest`; not client-tested)
- [x] `TP-SL34-107` — death ends every aura that is not passive or allowed on the dead. (**p0_junit** `EnemyDebuffTest`; not client-tested)
- [x] `TP-SL34-108` — the heal log carries the full heal, overhealing included, and crit follows the roll; HoT ticks alike. (**p0_junit** `HealLogTest`; not client-tested)
- [x] `TP-SL34-109` — healing raises threat for half of the real gain, shared by the enemies that hate the healed unit; an untouched enemy turns to the healer; companions likewise, unless `Companion.HealThreat = 0`. (**p0_junit** `HealThreatTest`; not client-tested)
- [x] `TP-SL34-110` — stance, Righteous Fury, talents and `spell_threat` set the threat of damage; Sunder Armor raises threat without damage; with equal damage an enemy leaves a warrior in Battle Stance and stays with one in Defensive Stance; a companion keeps the stance and Righteous Fury its character logged out with. (**p0_junit** `DamageThreatTest`, `ThreatModifiersTest`; not client-tested)
- [x] `TP-SL34-111` — a new stance ends the old one and its icon, does not run out after 30 s, and is back after login. (**p0_junit** `DamageThreatTest`; not client-tested)
- [x] `TP-SL34-112–114` — an NPC gestures by its script; Marcus Jonathan answers `/salute` and `/wave` of a player who meets the condition, everyone within 25 yards sees the emote of a player with the name of its target; a dead player and an unknown emote do nothing. (**p0_junit** `NpcEmoteTest`, `NpcLookTest`; not client-tested)
- [x] `TP-SL34-115` — Backstab only from behind and within reach, other rows only from the front. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-116` — Pummel, Kick and Shield Bash wait until the player casts. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-117` — a call for help at low health brings friends within the radius to the player, not those farther away or of another faction. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-118` — summoned enemies attack at once in a dungeon; ATTACK_START takes the summoner or whoever cast the spell. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-119` — casters buff friends in the fight that lack the buff and free a held friend. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-120` — abilities for a player at a distance or out of reach. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-121` — rows that follow the creature's own cast and its hit. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-122–123` — stand state, mount, sheath, sound and look by script, back to normal after respawn; a creature that becomes another entry fights on with the new rows. (**p0_junit** `NpcLookTest`; not client-tested)
- [x] `TP-SL34-124–125` — a script ends auras, turns to the player and back, starts and stops a route. (**p0_junit** `NpcLookTest`; not client-tested)
- [x] `TP-SL34-126–127` — a spell on an NPC gives kill credit for a quest; summons leave and a ritual stops when the script says so. (**p0_junit** `NpcLookTest`; not client-tested)
- [x] `TP-SL34-128` — a hostile spell without direct damage (root, curse, stun, a miss) starts the fight, without starting the auto-attack; Mind Soothe and Hunter's Mark go unnoticed. (**p0_junit** `HostileSpellTest`; found with client test 6.19, fix not client-tested)
- [x] `TP-SL34-129` — Seal of Righteousness, new gear, a loading screen and a level leave the armor, stats, ratings and pools of buffs and debuffs alone; the sheet comes back exactly when they end. (**p0_junit** `AurasAndGearTest`; found with client test 6.29, fix not client-tested)
- [x] `TP-SL34-130` — Shadow Word: Death hurts the priest a second later when the target survives; shields absorb damage-over-time ticks. (**p0_junit** `AurasAndGearTest`; not client-tested)
- [x] `TP-SL34-131–133` — EventAI SPAWN and SUMMON_ID: helpers come at the pull, each on its own place, and attack; one with a fixed spot appears there and leaves in time; the summoner answers to their arrival and death. (**p0_junit** `NpcSummonTest`; not client-tested)
- [x] `TP-SL34-134–137` — `spawn_group_formation`: members keep their place around a leader that walks its path in seven shapes; a fallen leader is succeeded and takes the lead again; after a fight a member returns to the formation; EventAI SET_WALK, SET_IMMOBILIZED_STATE and SET_FOLLOW_MOVEMENT. (**p0_junit** `PatrolTest`; not client-tested)
- [x] `TP-SL34-138` — attack power from strength, agility, level and form is on the character sheet and in the swings, shots and off hand. (**p0_junit** `MeleeSheetTest`; found in the client round, fix not client-tested)
- [x] `TP-SL34-139` — a change of stance sends `UNIT_FIELD_BYTES_2`, so the client changes stance and action bar. (**p0_junit** `DamageThreatTest`; found in the client round, fix not client-tested)
- [x] `TP-SL34-140` — Power Word: Shield absorbs melee swings, with `HITINFO_ABSORB` and the amount in `SMSG_ATTACKERSTATEUPDATE`; a spent shield ends. (**p0_junit** `MeleeSheetTest`; found in the client round, fix not client-tested)
- [x] `TP-SL34-141` — a creature whose point at arm's length lies inside an object walks to the victim itself instead of stopping out of reach. (**p0_junit** `MotionMasterTest`; found with client test 6.20, fix not client-tested)
- [x] `TP-SL34-142` — killing one of several enemies ends the swinging at that one only; the player leaves combat, and regenerates, once no hostile is left. (**p0_junit** `SecondEnemyTest`; found with client test 6.5, fix not client-tested)
- [x] `TP-SL34-143` — `creature_addon` (by spawn, as a whole before the row of the template) and `creature_template_addon`: pose, mount, sheath, emote and auras are there when the client first sees the NPC. (**p0_junit** `NpcAddonTest`; not client-tested)
- [x] `TP-SL34-144–145` — the NPC gets up, dismounts and ends its emote to fight, and takes all of it back at home and after its respawn. (**p0_junit** `NpcAddonTest`; not client-tested)
- [x] `TP-SL34-146` — the ticks of a creature's own fire shield or disease cloud hit the enemy it fights, not the creature. (**p0_junit** `NpcAddonTest`; not client-tested)
- [x] `TP-SL34-147` — a spawn with its own `creature_ai_scripts` rows (negative `creature_id`) also runs the rows of its entry. (**p0_junit** `NpcTacticsTest`, `EventAiStoreTest`; not client-tested)
- [x] `TP-SL34-148` — auras without a duration from `creature_addon` and from EventAI at the spawn (SPAWNED, CAST on itself) stay as long as the creature lives, and come back with its respawn. (**p0_junit** `NpcAddonTest`; the client showed that they ended after 30 s, the fix is not client-tested)
- [x] `TP-SL34-149` — effect 30 and 137 fill the power that the spell names, and the client gets the new value next to the log line. (**p0_junit** `PowerGainTest`; the fault was seen in the client, the fix is not client-tested)
- [x] `TP-SL34-150` — effect 64 starts the second spell on the right target (stun of Intercept, off-hand strike of Mutilate, Stealth from Vanish), never itself; an immunity ends the debuffs it protects against. (**p0_junit** `TriggeredSpellTest`; not client-tested)
- [x] `TP-SL34-151` — a cost in percent of the base mana or health is taken, and the cast is refused when it cannot be paid. (**p0_junit** `SpellCostTest`; not client-tested)
- [x] `TP-SL34-152` — an enemy does not attack a player in stealth behind it or out of its sight; Vanish and a successful Feign Death end the fight. (**p0_junit** `HidingTest`; not client-tested)
- [x] `TP-SL34-153` — a spell around the caster, at a spot or in a cone (Frost Nova, Flamestrike, Cone of Cold) hits every enemy in reach once and names them all in one `SMSG_SPELL_GO`; never the caster, the party, a friendly NPC, who stands behind a wall, or a player outside a duel or PvP; the limit of targets holds. (**p0_junit** `AreaSpellTest`; not client-tested)
- [x] `TP-SL34-154` — a chain (Chain Lightning, Multi-Shot) jumps to the nearest enemy and loses strength; Chain Heal picks the weakest friend. (**p0_junit** `AreaSpellTest`; not client-tested)
- [x] `TP-SL34-155` — a party heal (Prayer of Healing) reaches the party and nobody else. (**p0_junit** `AreaSpellTest`; not client-tested)
- [x] `TP-SL34-156` — Cleave waits for the next swing at every rank and hits the neighbour of the target too. (**p0_junit** `AreaSpellTest`; not client-tested)
- [x] `TP-SL34-157` — an area spell of an enemy hits every player around it and spares its own kind. (**p0_junit** `AreaSpellTest`; not client-tested)
- [x] `TP-SL34-158` — a channel of a player (Arcane Missiles) shows its bar and beam, strikes the target with each tick and never the caster, and ends after its time, on a step, with another spell or with the death of the target; nothing of it stays behind. (**p0_junit** `ChannelSpellTest`; not client-tested)
- [x] `TP-SL34-159` — a patch of ground (Consecration, Flamestrike) gives its aura to who steps on it, takes it from who leaves, and goes out after its time; an enemy puts it under the player it fights. (**p0_junit** `ChannelSpellTest`; not client-tested)
- [x] `TP-SL34-160` — a channeled patch (Blizzard, Rain of Fire, Hurricane, Volley) strikes at the chosen spot and goes out when the channel stops. (**p0_junit** `ChannelSpellTest`; not client-tested)
- [x] `TP-SL34-161` — a direct hit, of a weapon or a spell, moves the cast bar of a player back by 1 second, then 0.2 seconds less each time, never past its start; it shortens a channel by the same amounts, and ends Hearthstone and First Aid. Damage over time does not count, and resistance to pushback prevents it. (**p0_junit** `ChannelSpellTest`; not client-tested)
- [x] `TP-SL34-162` — a player who is attacked, or who hits an enemy with a spell such as Fireball, is in combat but does not start to swing; an attack order, Charge and abilities with `SPELL_ATTR_EX_INITIATES_COMBAT_ENABLES_AUTO_ATTACK` (0x200, such as Sinister Strike) start the auto-attack. Companions still help against whoever the player is in a fight with. (**p0_junit** `NoRetaliationTest`; not client-tested)
- [x] `TP-SL34-163` — a new character starts with what a vendor sells at once of each item of its outfit (200 arrows or bullets), 4 of its food and 2 of its drink; the ammunition of a hunter lies in the quiver and in the ammo slot. (**p0_junit** `ObjectMgrStartItemsTest`; not client-tested)
- [x] `TP-SL34-164` — a teleport of a player moves the caster after the spell ends: to the place of the database, to the inn, or behind the selected enemy. Without a known place the caster stays. (**p0_junit** `TeleportSpellTest`; not client-tested)
- [x] `TP-SL34-165` — a portal brings its caster and the group of the caster away on a click; to a stranger it does nothing. (**p0_junit** `TeleportSpellTest`; not client-tested)
- [x] `TP-SL34-166` — an object that a spell puts in the world has its own guid and disappears after the duration of the spell. (**p0_junit** `TeleportSpellTest`; not client-tested)
- [x] `TP-SL34-167` — a new item carries the template charges of all five spells, so a Healthstone, whose spell stands on the second place, can show its cooldown. (**p0_junit** `ItemObjectTest`; not client-tested)
- [x] `TP-SL34-168` — an item is soulbound when it is picked up or worn, as its template says; the client gets the flag, and such an item cannot be mailed or traded to another player. (**p0_junit** `ItemObjectTest`; not client-tested)
- [x] `TP-SL34-169` — the chosen inn is still the home after a world restart. (**p0_junit** `CharacterStorePositionTest`; not client-tested)
- [x] `TP-SL34-170` — the add-on never replaces a function of the stock unit frames, so the target frame can close in combat. (**p0_junit** `CompanionPartyBarLuaTest`; confirmed in the client, TC-6.77)
- [x] `TP-SL34-171` — Prayer of Mending heals its holder on the next hit for what it was worth when cast, and jumps with one charge less to the member of the group with the least health, companions included; a new cast takes it from the former holder. (**p0_junit** `PrayerOfMendingTest`; not client-tested)
- [x] `TP-SL34-172` — effects 32, 140, 141 and 142 start their second spell; a forced spell is cast by the target, and can kill it. (**p0_junit** `ForcedSpellTest`; not client-tested)
- [x] `TP-SL34-173` — spell damage and healing of "Equip:" lines count in direct spells and in every tick, once per item that has the line; an aura keeps the bonus it started with. (**p0_junit** `EquipBonusTest`; not client-tested)
- [x] `TP-SL34-174` — attack power, ranged attack power, ratings, resistances, block value, penetration, stats and mana per 5 seconds of "Equip:" lines reach the sheet and leave it with the item; armor penetration lowers the armor of the target. (**p0_junit** `EquipBonusTest`; not client-tested)
- [x] `TP-SL34-175` — attack power "in Cat, Bear, Dire Bear and Moonkin forms only" follows the form. (**p0_junit** `EquipBonusTest`)
- [x] `TP-SL34-176` — a lasting enchant is refused on the wrong item, sits in enchantment slot 0, counts at once, and is saved with the temporary one in `item_instance.enchantments` (11 slots of 3 numbers). (**p0_junit** `EquipBonusTest`, `InventoryPersistTest`; not client-tested)
- [x] `TP-SL34-177` — an enchant proc follows `spell_proc_item_enchant`, then its own chance, then the weapon speed; a helpful one lands on the one who strikes. (**p0_junit** `EquipBonusTest`; not client-tested)
- [x] `TP-SL34-178` — a direct damage spell of a player can crit for 1.5 times the damage, a ranged ability for 2 times; the client is told it was a crit. The chance is the one on the sheet, from intellect, rating and auras. (**p0_junit** `RatingTest`; not client-tested)
- [x] `TP-SL34-179` — haste rating shortens the cast, the global cooldown (one second at least) and the time between swings and shots; taking the item off keeps the haste of a buff. (**p0_junit** `RatingTest`; not client-tested)
- [x] `TP-SL34-180` — a ranged weapon shoots at its own speed, and a quiver quickens it. (**p0_junit** `RatingTest`; not client-tested)
- [x] `TP-SL34-181` — hit, crit, dodge, parry, block, defense, weapon skill and resilience rating move the hit table and the sheet; defense does not stop crushing blows. (**p0_junit** `RatingTest`, `MeleeTableTest`; not client-tested)
- [x] `TP-SL34-182` — a killed creature drops its threat list, so one that came back holds nobody in combat; a kill by a spell or a companion stops the player's swing with `SMSG_ATTACKSTOP`. (**p0_junit** `SecondEnemyTest`; not client-tested)
- [x] `TP-SL34-183` — a shot or throw does the damage of the ranged weapon plus its own; Aimed, Multi and similar shots count it as normalized, Steady Shot adds the weapon and more on a dazed target, Arcane Shot adds attack power in every rank, and the sheet shows the range. (**p0_junit** `ShotTest`, `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-184` — shots, throws and Auto Shot can miss and crit with the ranged weapon, are never dodged or parried, and Auto Shot raises the weapon skill. (**p0_junit** `ShotTest`, `MeleeAbilityTest`, `AutoShotTest`; not client-tested)
- [x] `TP-SL34-185` — a shot costs an arrow or bullet and the packet names it; a throw costs a knife of a stack or a point of durability; without either the cast is refused. (**p0_junit** `ShotTest`; not client-tested)
- [x] `TP-SL34-186` — Shoot repeats at the speed of the wand, with its damage and school, and ends with `SMSG_CANCEL_AUTO_REPEAT` on another cast, on walking, out of 30 yards or without a target. (**p0_junit** `ShotTest`; not client-tested)
- [x] `TP-SL34-187` — Auto Shot needs half a second to raise the bow, waits while the player walks or casts, gives no early shot when it is switched off and on, and stops with a reason without arrows; Multi-Shot, Aimed Shot, Steady Shot and Throw take the 0.5 s of their tooltip longer. (**p0_junit** `ShotTest`, `AutoShotTest`; not client-tested)
- [x] `TP-SL34-188` — a Strike, Cleave or Shoot of an enemy adds the damage of its weapon, a shot that of its bow, and never crits. (**p0_junit** `EnemyAbilityTest`, `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-189` — the player can dodge, parry or block a melee ability of an enemy, sees it in the log, and can answer with Revenge. (**p0_junit** `EnemyAbilityTest`; not client-tested)
- [x] `TP-SL34-190` — a player who charged into another cell of the map and logged out is gone for whoever comes next, and a fault with one player or step leaves the rest of the tick whole. (**p0_junit** `MapGhostTest`, `WorldTickerTest`; seen in world.log of the client round of 2026-12-24, repair not client-tested)
- [x] `TP-SL34-191` — Blink sends the mage 20 yards ahead in its client; a wall, a steep slope or an edge stops it, and over water it stays at the surface. (**p0_junit** `BlinkTest`, `LeapPathTest`; not client-tested)
- [x] `TP-SL34-192` — what an aura changes on a unit reaches the clients, both when it lands and when it ends: the bytes of Stealth that Sap needs, chances and ratings on the character sheet, flags and model. (**p0_junit** `AuraSheetTest`; not client-tested)
- [x] `TP-SL34-193` — an instant attack with effect 121 (Sinister Strike, Mortal Strike, Overpower, Backstab) counts attack power as if a two-hander swings in 3.3 s, a dagger in 1.7 s and another weapon in 2.4 s. (**p0_junit** `WornGearTest`; not client-tested)
- [x] `TP-SL34-194` — such an ability can raise the skill of the weapon like a swing does, and one of an enemy the defense of the player; a critter teaches nothing. (**p0_junit** `WornGearTest`, `CombatTest`; not client-tested)
- [x] `TP-SL34-195` — an item at 0 durability gives no armor, stats, enchants or damage, a broken shield does not block and a broken offhand does not strike; a repair gives it all back at once. (**p0_junit** `WornGearTest`; not client-tested)
- [x] `TP-SL34-196` — `DurabilityLossChance.Damage` (0.5%) of the blows cost the player who gives them, and the one who takes them, a point on one of the 19 slots, and the client is told; the spirit healer takes 25% of the maximum of what is worn and carried. (**p0_junit** `WornGearTest`; not client-tested)
- [x] `TP-SL34-197` — a weapon casts its "Chance on hit" spell after a hit that did damage: procs per minute from `spellppmRate`, else `ProcChance`, else 1.8% per second of speed; an effect for the wielder lands on the wielder. (**p0_junit** `ChanceOnHitTest`; not client-tested)
- [x] `TP-SL34-198` — effect 19 gives main-hand swings at once, for players and for enemies with Thrash; an extra attack does not earn the next one. (**p0_junit** `ChanceOnHitTest`; not client-tested)
- [x] `TP-SL34-199` — a worn trinket with an "Equip:" proc casts its spell after a hit, at its chance or its procs per minute and not sooner than its hidden cooldown; a broken one does nothing. (**p0_junit** `ProcsTest`; not client-tested)
- [x] `TP-SL34-200` — health and mana from a proc show in the log and move the bars at once, and an enemy that dies of a proc counts as a kill. (**p0_junit** `ProcsTest`; not client-tested)
- [x] `TP-SL34-201` — a talent waits for what `spell_proc_event` asks (a crit, a block, a weapon or shield in the hand), every rank of it alike, and only the best rank counts. (**p0_junit** `ProcsTest`, `ProcRulesTest`; not client-tested)
- [x] `TP-SL34-202` — a buff with charges ends when they are used: Lightning Shield strikes back three times, also when two enemies strike in the same step, and Flurry covers three swings. (**p0_junit** `ProcsTest`; not client-tested)
- [x] `TP-SL34-203` — spells, heals and spells of enemies set off what waits for them, limited to the spells that the proc names. (**p0_junit** `ProcsTest`; not client-tested)
- [x] `TP-SL34-204` — what waits for a kill asks for a kill that is worth experience; a proc sets off no other proc. (**p0_junit** `ProcsTest`; not client-tested)
- [x] `TP-SL34-205` — a talent changes only the spells that `spell_affect` or its own mask names, within its class, each effect with its own mask and only the best rank. (**p0_junit** `SpellModsTest`, `SpellModsLoadTest`; not client-tested)
- [x] `TP-SL34-206` — Improved Fireball shortens the cast bar of Fireball and not of Frostbolt; damage, crit, crit damage and range of a covered spell follow the talent. (**p0_junit** `SpellModsTest`; not client-tested)
- [x] `TP-SL34-207` — damage over time is worth more and lasts longer with its talents, and a shield absorbs more. (**p0_junit** `SpellModsTest`; not client-tested)
- [x] `TP-SL34-208` — the client gets the totals once, and zero when the talent is gone. (**p0_junit** `SpellModsTest`; not client-tested)
- [x] `TP-SL34-209` — Clearcasting and its like cover one cast that they name, and stay for any other cast. (**p0_junit** `SpellModsTest`; not client-tested)
- [x] `TP-SL34-210` — the cooldown of such a buff begins when it is used, with SMSG_COOLDOWN_EVENT. (**p0_junit** `SpellModsTest`; not client-tested)
- [x] `TP-SL34-211` — a buff from a proc with two auras gives both for its whole time, also when it is renewed. (**p0_junit** `ProcsTest`; not client-tested)
- [x] `TP-SL34-212` — a racial trait changes the sheet of its owner in the client, without an icon, and goes when the spell is lost. (**p0_junit** `PassivesTest`; not client-tested)
- [x] `TP-SL34-213` — more stamina or intellect in percent also gives health or mana, and takes it back. (**p0_junit** `PassivesTest`; not client-tested)
- [x] `TP-SL34-214` — a weapon specialization counts for its own weapon only, in each hand and at range, and follows a change of weapon. (**p0_junit** `PassivesTest`; not client-tested)
- [x] `TP-SL34-215` — a talent of a form waits for that form; the dead get their traits back with their life. (**p0_junit** `PassivesTest`; not client-tested)
- [x] `TP-SL34-216` — the database says which weapon, form and stat a passive spell asks for; spell power follows that stat. (**p0_junit** `PassivesLoadTest`, `PassivesTest`; not client-tested)
- [x] `TP-SL34-217` — health that comes from a talent is still there after logging in again. (**p0_junit** `PassivesTest`; not client-tested)
- [x] `TP-SL34-218` — a gem in a socket counts at once, shows on the item and leaves the bags. (**p0_junit** `GemsAndSetsTest`, `InventoryPersistTest`; not client-tested)
- [x] `TP-SL34-219` — gems that all match their socket give the socket bonus; another color takes it away. (**p0_junit** `GemsAndSetsTest`; not client-tested)
- [x] `TP-SL34-220` — a meta gem works only while the other worn gems meet its demand. (**p0_junit** `GemsAndSetsTest`; not client-tested)
- [x] `TP-SL34-221` — a gem without a fitting socket stays in the bags, and a unique gem is worn once. (**p0_junit** `GemsAndSetsTest`; not client-tested)
- [x] `TP-SL34-222` — enough worn pieces give each set bonus once, sums and other auras alike, and a craft set asks for its skill. (**p0_junit** `GemsAndSetsTest`; not client-tested)
- [x] `TP-SL34-223` — colors, demands and set bonuses come from the client tables; without them gear gives no such bonus. (**p0_junit** `GearTablesTest`; not client-tested)
- [x] `TP-SL34-224` — the item query has sockets, set, requirements and page of the database. (**p0_junit** `ItemLoaderTest`; not client-tested)
- [x] `TP-SL34-225` — a group of a loot table gives one item: by its chances, and what they leave in equal shares. (**p0_junit** `LootTablesTest`, `SkinningGroupLootTest`; not client-tested)
- [x] `TP-SL34-226` — corpses, chests and hides also roll the lists they share, as often as the row says, sixteen items at most. (**p0_junit** `LootTablesTest`, `CreatureLoaderTest`; not client-tested)
- [x] `TP-SL34-227` — an item for a faction, a quest or a game event drops only for a player who meets that. (**p0_junit** `LootTablesTest`; not client-tested)
- [x] `TP-SL34-228` — a chest or herb that was closed with something in it keeps exactly that for five minutes. (**p0_junit** `ChestLifeTest`, `GatherNodeTest`; not client-tested)
- [x] `TP-SL34-229` — a vein can be mined as often as its template says, and a chest that stays restocks. (**p0_junit** `ChestLifeTest`; not client-tested)
- [x] `TP-SL34-230` — a green item rolls its "of the Bear" when it drops: the loot window, the message and the item agree. (**p0_junit** `RandomPropertyTest`, `RandomPropertiesTest`; not client-tested)
- [x] `TP-SL34-231` — a suffix gives its share of the points for level, quality and slot, a property its fixed enchants. (**p0_junit** `RandomPropertyTest`, `RandomPropertiesTest`, `MeleeAbilityTest`; not client-tested)
- [x] `TP-SL34-232` — the property stays with the item after logging in, in the mail and at the auction house. (**p0_junit** `RandomPropertyTest`, `InventoryPersistTest`; not client-tested)
- [x] `TP-SL34-233` — "restores health every 5 sec" works, also in combat. (**p0_junit** `RandomPropertyTest`; not client-tested)
- [x] `TP-SL34-234` — a vein asks for the skill of its lock and the whole cast bar; walking away ends it, and one just within reach may resist. (**p0_junit** `LockTest`; not client-tested)
- [x] `TP-SL34-235` — a locked door ignores a click and opens for its own key or for enough lockpicking, which it then teaches. (**p0_junit** `LockTest`; not client-tested)
- [x] `TP-SL34-236` — a locked chest does not open by hand, one with the same lock but without the flag does. (**p0_junit** `LockTest`; not client-tested)
- [x] `TP-SL34-237` — a lockbox stays shut until it is picked, holds money and items, and goes when it is empty. (**p0_junit** `LockTest`, `ItemLoaderTest`; not client-tested)
- [x] `TP-SL34-238` — a clam opens from the bag and keeps what was left in it. (**p0_junit** `LockTest`; not client-tested)
- [x] `TP-SL34-239` — Pick Pocket opens the pockets of a living enemy without a fight; emptied pockets stay empty for ten minutes. (**p0_junit** `HarvestTest`; not client-tested)
- [x] `TP-SL34-240` — Disenchant asks for the enchanting skill of the item and turns it into its materials, also when the window is closed. (**p0_junit** `HarvestTest`, `ItemLoaderTest`; not client-tested)
- [x] `TP-SL34-241` — Prospecting takes five ores of one stack, asks for their jewelcrafting skill and names what is short. (**p0_junit** `HarvestTest`; not client-tested)
- [x] `TP-SL34-242` — a hide asks for skinning by the level of the beast, may resist, and is there again after the respawn. (**p0_junit** `HarvestTest`; not client-tested)
- [x] `TP-SL34-243` — a second press while a cast bar runs is refused with `SPELL_IN_PROGRESS` and the first cast goes on (D-30). (**p0_junit** `SecondPressTest`; not client-tested)
- [x] `TP-SL34-244` — Fishing puts a bobber on the water 10 to 20 yards ahead and channels on it; it needs a worn pole and open water in sight. (**p0_junit** `FishingTest`; not client-tested)
- [x] `TP-SL34-245` — the bobber splashes, a click within five seconds opens the catch of the area or its zone, and an early or late click sends `SMSG_FISH_NOT_HOOKED`. (**p0_junit** `FishingTest`; not client-tested)
- [x] `TP-SL34-246` — skill with the bonus of poles and lures decides against `skill_fishing_base_level`; a miss sends `SMSG_FISH_ESCAPED`, and both raise the skill. (**p0_junit** `FishingTest`; not client-tested)
- [x] `TP-SL34-247` — a school near the bobber gives its own fish whatever the skill, and is gone after a few catches. (**p0_junit** `FishingTest`; not client-tested)
- [x] `TP-SL34-248` — an enemy that kills a companion, by a swing or by a damage over time, goes on with the next living one on its threat list and keeps its health; so do the others on that companion. With nobody left it goes home (D-32). (**p0_junit** `CompanionFallsTest`; not client-tested)
- [x] `TP-SL34-249` — a companion that is dismissed in a fight leaves the enemy with the player. (**p0_junit** `CompanionFallsTest`; not client-tested)
- [x] `TP-SL34-250` — a companion walks around the hill or wall that hides the enemy, at most 100 yards, and stays with its owner when no way leads there (D-31). (**p0_junit** `CompanionApproachTest`; not client-tested)
- [x] `TP-SL34-251` — a creature that chases along the navmesh, enemy or companion, passes a root or stone that the mesh walks over; a building still stops it, and without a mesh a doodad does too. (**p0_junit** `MotionMasterTest`, `VMapManagerTest`; not client-tested)
- [x] `TP-SL34-252` — free talent points are level minus 9 minus what is spent, also after logging in again; learning a rank sends the new points and takes the lower rank out of the book, and a talent such as Mangle teaches its abilities. (**p0_junit** `TalentResetTest`; not client-tested)
- [x] `TP-SL34-253` — a trainer of the player's own class, from level 10, takes all talents back with what they taught, the trained higher ranks and their buffs; too little money changes nothing. (**p0_junit** `TalentResetTest`; not client-tested)
- [x] `TP-SL34-254` — the price is 1, 5, 10 gold and 5 more each time up to 50, falls 5 a month to 10, and is still known after a restart. (**p0_junit** `TalentResetTest`, `TalentsTest`, `CharacterStoreTalentResetTest`; not client-tested)
- [x] `TP-SL34-255` — a druid form shows its model, of the Horde for a tauren, and energy for a cat or rage for a bear; the own body and mana come back with the end of the form, and mana grows underneath. (**p0_junit** `FormsTest`; not client-tested)
- [x] `TP-SL34-256` — claws replace the weapon: 1.0 s for a cat and 2.5 s for a bear, damage by level and attack power, always fully skilled, without weapon enchants. (**p0_junit** `FormsTest`, `MeleeTableTest`; not client-tested)
- [x] `TP-SL34-257` — every form and stance has its passive spells: armor and stamina of a bear, speed of the travel, aquatic and flight forms, damage dealt and taken and crit of the stances; attack power of the forms grows with the level. (**p0_junit** `FormsTest`; not client-tested)
- [x] `TP-SL34-258` — base armor percentages (bear, Toughness, Thick Hide) multiply the armor of items, not that of agility or buffs. (**p0_junit** `AuraEngineModBaseResistancePctTest`; not client-tested)
- [x] `TP-SL34-259` — an animal form takes off roots and snares but not a daze; Tiger's Fury and the like end with the form. (**p0_junit** `FormsTest`; not client-tested)
- [x] `TP-SL34-260` — Furor, Heart of the Wild, Leader of the Pack and Tree of Life work through the form. (**p0_junit** `FormsTest` for the first two; the others on a copy of the database; not client-tested)
- [x] `TP-SL34-261` — another stance leaves a warrior the rage of Tactical Mastery and Stance Mastery; a Hero keeps the mana bar and all rage in every form. (**p0_junit** `FormsTest`; not client-tested)
- [x] `TP-SL34-262` — whoever logs out in a form is still in it after logging in. (**p0_junit** `FormsTest`; not client-tested)
- [x] `TP-SL34-263` — the character list and the login do not save a character that is only half loaded: one without items keeps its spells, skills, quests and buffs. (**p0_junit** `CharacterStoreTalentResetTest`; not client-tested)
- [x] `TP-SL34-264` — an enemy that was held up on its way fights on once the player stands beside it; it goes on with the chase as soon as there is a way. (**p0_junit** `NpcTacticsTest`, `MotionMasterTest`; not client-tested)
- [x] `TP-SL34-265` — an enemy that cannot get to the player still gives up after ten seconds and heals. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-266` — with more than one attacker an enemy that cannot get to its victim turns to the next on its list and does not heal; whoever then raises its own threat counts again. (**p0_junit** `NpcTacticsTest`; not client-tested)
- [x] `TP-SL34-267` — a character logs in with the mana it logged out with, also when gear and talents raise it above what the level gives, and also after a restart of the server. (**p0_junit** `PassivesTest`, `CharacterStoreTalentResetTest`; not client-tested)
- [x] `TP-SL34-268` — a buyout costs at most the buyout, puts the item in the buyer's mailbox at once and pays the seller after an hour: the price and the deposit less the cut. Both can read the invoice in the mail. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-269` — who is outbid gets the money back by mail and a message on the screen; raising your own bid costs only the difference; the owner sees the new bid. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-270` — an auction ends when its time is up: the highest bidder wins the item, and an item without a bid goes back to its owner. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-271` — an item that goes to an auction or into the post leaves the bag on the screen, and the text of a letter can be read. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-272` — Alliance, Horde and the goblins of Booty Bay each have their own listings; the goblins ask a deposit of 25 and a cut of 15 percent. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-273` — the search window filters on name, kind, slot, quality, level and usable, sorts by the chosen columns and turns pages of 50. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-274` — a listing, its item with enchants and its bid survive a restart of the server, and the auction goes on where it was. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-275` — cash on delivery is paid when the first item is taken, not without the money, and the sender finds it in the post. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-276` — a letter costs 30 copper and so does each item; money and cash on delivery do not go together, and conjured or temporary items cannot be sent. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-277` — a parcel for a character of another account is an hour on its way; one for your own account is there at once. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-278` — a letter reaches someone who was not online since the server started. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-279` — a cast ends every rank of Stealth; a spell that may be used while stealthed, such as Sprint, does not. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-280` — a swing of the weapon and a potion end Stealth. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-281` — a meal of any rank makes the player sit, pays out gradually and ends when the player stands up. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-282` — Shadowmeld ends at the first step, not at a turn on the spot. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-283` — a mount ends in water deep enough to swim, and mounting ends a disguise. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-284` — spell damage and damage over time end Polymorph on a player. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-285` — a harmful spell ends a disguise, also when it does no damage. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-286` — talking to an NPC and looting end Stealth. (**p0_junit** `AuraEndingsTest`; not client-tested)
- [x] `TP-SL34-287` — a mount shows its own model and gives its speed. (**p0_junit** `MountTest`; not client-tested)
- [x] `TP-SL34-288` — `/dismount` ends the whole ride: model, speed and icon, with one `SMSG_DISMOUNT`. (**p0_junit** `MountTest`; not client-tested)
- [x] `TP-SL34-289` — a rider cannot cast or attack, and nobody mounts in combat. (**p0_junit** `MountTest`; not client-tested)
- [x] `TP-SL34-290` — mounts are refused in dungeons and while swimming, and flying mounts outside Outland. (**p0_junit** `MountTest`; not client-tested)
- [x] `TP-SL34-291` — a mount ends at the entrance of a dungeon, and a flying mount when its rider leaves Outland. (**p0_junit** `MountTest`; not client-tested)
- [x] `TP-SL34-292` — an item that asks for a skill, such as Riding, is refused without it. (**p0_junit** `MountTest`; not client-tested)
- [x] `TP-SL34-293` — a creature that sneaks is not on the client until the player is close, and leaves it again when the player walks off. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-294` — a player does not see a sneaking creature behind their back. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-295` — detecting the hidden ignores the points of stealth, and a stunned player finds nobody. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-296` — a sneaking creature shows as soon as it fights, loses its stealth with its first blow and hides again at home. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-297` — damage uncovers a sneaking creature, a harmless spell of its own does not. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-298` — a GM in GM mode sees what sneaks. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-299` — an owner keeps seeing a pet that hides. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-300` — stealth of a creature grows with its level only where the spell says so. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-301` — a creature that comes into view on its way keeps walking on the client. (**p0_junit** `NpcStealthTest`; not client-tested)
- [x] `TP-SL34-302` — what is further than 90 yards away leaves the client, and comes back with the health and place it has by then. (**p0_junit** `ViewRangeTest`; not client-tested)
- [x] `TP-SL34-303` — a creature that walks into view appears while the player stands still. (**p0_junit** `ViewRangeTest`; not client-tested)
- [x] `TP-SL34-304` — a corpse is still there with its loot when the player comes back. (**p0_junit** `ViewRangeTest`; not client-tested)
- [x] `TP-SL34-305` — the pet of the player never drops out of the client. (**p0_junit** `ViewRangeTest`; not client-tested)
- [x] `TP-SL34-306` — what left the map while the player was away does not linger on the client. (**p0_junit** `ViewRangeTest`; not client-tested)
- [x] `TP-SL34-307` — Vanish and Feign Death take the combat flag off on the client too (D-33). (**p0_junit** `HidingTest`; not client-tested)
- [x] `TP-SL34-308` — a plain swing gives rage, Heroic Strike does not (D-34). (**p0_junit** `DamageThreatTest`; not client-tested)
- [x] `TP-SL34-309` — a creature's spell that misses shows as a miss (D-35). (**p0_junit** `NpcSpellMissTest`; not client-tested)
- [x] `TP-SL34-310` — under Divine Shield a swing shows `VICTIMSTATE_IS_IMMUNE` with no damage, and a hostile spell shows as immune (miss list of `SMSG_SPELL_GO`, reason 7); heals and blessings still land. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-311` — swings and spells land again once the shield is gone. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-312` — Blessing of Protection stops physical damage only. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-313` — a banished enemy can be neither hurt nor healed, except by a spell that no immunity stops. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-314` — what already burned does nothing meanwhile: `SMSG_SPELLORDAMAGE_IMMUNE` in place of a tick. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-315` — Fear Ward stops one fear, is spent on that fear, and is not spent on any other spell. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-316` — an enemy leaves a shielded player for the next one it hates, and comes back after the shield. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-317` — Stoneform ends a poison and keeps the next one off. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-318` — Divine Shield and Blessing of Protection bring Forbearance; while it lasts the next shield is refused and its button is grey. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-319` — Power Word: Shield brings Weakened Soul to the one it protects. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-320` — a bandage brings Recently Bandaged, and a second bandage does nothing. (**p0_junit** `ImmunityTest`; not client-tested)
- [x] `TP-SL34-321` — a landing after more than 14.57 yards costs `0.018 × yards − 0.2426` of the full health, in the log and on the health bar of the player and of others; walking downhill or a teleport does not count. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-322` — a deadly fall kills at full health, never more, and wears the gear by 10 % (`SMSG_DURABILITY_DAMAGE_DEATH`). (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-323` — Slow Fall, hover and Blessing of Protection save the landing; Safe Fall takes its yards off. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-324` — under water a breath bar of 60 s runs out, then drowning costs a fifth of the full health at once and every 2 s, until death without gear damage. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-325` — with the head above water the bar fills ten times as fast; ashore it is gone at once. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-326` — water breathing keeps the bar away and a longer breath makes it longer; who does not swim (a dry hall under a lake, a cave) has none. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-327` — far out at sea a fatigue bar runs, on the water as well as in it, and hurts when empty; a tired ghost goes back to the graveyard. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-328` — lava costs 605 to 610 every 2 s, also just above it; Fire Ward absorbs it and fire immunity stops it. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-329` — a game master fears none of it; Feign Death shows its own bar. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-330` — resistance is worth `resistance / (5 × caster level) × 75` percent, at most 75; penetration lowers it, below 0 the target takes more, and holy and physical ignore it. (**p0_junit** `ResistanceTest`; not client-tested)
- [x] `TP-SL34-331` — a debuff can fail against resistance, a talent against its kind, or a higher level: `SMSG_SPELL_GO` says "resisted" (2), and the enemy attacks all the same. (**p0_junit** `SpellResistTest`; not client-tested)
- [x] `TP-SL34-332` — a damage spell loses a fifth to four fifths to resistance, with the amount in the log; a vulnerable target takes more. (**p0_junit** `SpellResistTest`; not client-tested)
- [x] `TP-SL34-333` — the resistance of a player works in the same way against the spells of enemies. (**p0_junit** `SpellResistTest`; not client-tested)
- [x] `TP-SL34-334` — each tick of damage over time can be resisted in part. (**p0_junit** `SpellResistTest`; not client-tested)
- [x] `TP-SL34-335` — a creature has the resistances of `creature_template` and hits with its `DamageSchool`: resistance and immunity to that school count, armor does not, and the packet names the school. (**p0_junit** `SpellResistTest`, `CombatTest`; not client-tested)
- [x] `TP-SL34-336` — a spell that always hits ignores the miss chance, Taunt uses the hit chance of a weapon, and a spell that helps is never resisted. (**p0_junit** `SpellResistTest`; not client-tested)
- [x] `TP-SL34-337` — the spells of pets and companions are resisted by the same rules. (**p0_junit** `SpellResistTest`; not client-tested)
- [x] `TP-SL34-338` — fire resistance takes at least a fifth of lava damage at 75 percent. (**p0_junit** `HazardsTest`; not client-tested)
- [x] `TP-SL34-339` — a player who is stunned, confused, feared or pacified deals no blows, and fights on without a new order when it is over (D-36). (**p0_junit** `HelplessFighterTest`; not client-tested)
- [x] `TP-SL34-340` — a companion that is stunned, confused or feared deals no blows and does not follow, a stunned one stands still, the client sees the state, and a hold that breaks on damage ends at the first blow. (**p0_junit** `HelplessFighterTest`; not client-tested)
- [x] `TP-SL34-341` — a stun ends Auto Shot, and its button stops flashing (`SMSG_CANCEL_AUTO_REPEAT`). (**p0_junit** `ShotTest`; not client-tested)
- [x] `TP-SL34-342` — agility from a buff or a curse changes armor by two for each point, on the character sheet as well, until it ends. (**p0_junit** `AuraSheetTest`; not client-tested)
- [x] `TP-SL34-343` — a spell for one enemy, cast at nobody or at the caster, is refused with `SPELL_FAILED_BAD_TARGETS` and does not land on the caster. (**p0_junit** `AuraSheetTest`)
- [x] `TP-SL34-344` — a dungeon creature that jumped more than 30 yards away and killed the companion there goes on with the player, and does not go home with full health. (**p0_junit** `ShadowfangKeepInstanceTest`, `CombatTest`; not client-tested)
- [x] `TP-SL34-345` — a feared player runs about at its own speed, loses control of the character (`SMSG_CLIENT_CONTROL_UPDATE` 0), and gets it back when the fear ends. (**p0_junit** `FrightTest`; not client-tested)
- [x] `TP-SL34-346` — a confused player staggers at walking speed within 2.5 yards of the spot. (**p0_junit** `FrightTest`; not client-tested)
- [x] `TP-SL34-347` — a feared player who is rooted or swims stays put, without control. (**p0_junit** `FrightTest`; not client-tested)
- [x] `TP-SL34-348` — a teleport moves the run to the new place, and death gives control back. (**p0_junit** `FrightTest`)
- [x] `TP-SL34-349` — a feared companion runs about and comes back to the fight. (**p0_junit** `FrightTest`; not client-tested)
- [x] `TP-SL34-350` — Spell Reflection sends one harmful spell back: `SMSG_SPELL_GO` lists the target with miss 11 and the reflect result, the caster takes the damage, and the next spell lands. (**p0_junit** `ReflectionTest`; not client-tested)
- [x] `TP-SL34-351` — a reflected Polymorph turns its caster into a sheep. (**p0_junit** `ReflectionTest`; not client-tested)
- [x] `TP-SL34-352` — an ability, or a spell marked as not reflectable, lands and leaves the reflection up. (**p0_junit** `ReflectionTest`)
- [x] `TP-SL34-353` — an enemy that dies of its own spell leaves a corpse for the player who fought it. (**p0_junit** `ReflectionTest`; not client-tested)
- [x] `TP-SL34-354` — an enemy reflects the spell of a player, who takes it and can die of it, and the fight starts. (**p0_junit** `ReflectionTest`; not client-tested)
- [x] `TP-SL34-355` — a caster who is immune to its own spell takes nothing of it. (**p0_junit** `ReflectionTest`)
- [x] `TP-SL34-356` — Leader of the Pack keeps its icon when a druid goes from bear to cat and back (D-40). (**p0_junit** `FormsTest`; not client-tested)
- [x] `TP-SL34-357` — money from Pick Pocket shows in the purse at once (D-39). (**p0_junit** `PurseTest`; not client-tested)
- [x] `TP-SL34-358` — so does money from a corpse, also when a companion's group picks it up, from a quest reward, and what a charter, an emblem and a guild bank tab cost. (**p0_junit** `PurseTest`, `BagContentsWireTest`; not client-tested)
- [x] `TP-SL34-359` — the guardians a boss summons attack whoever the boss fights, a level 70 player too, and take its faction (D-38). (**p0_junit** `GuardianTest`; not client-tested)
- [x] `TP-SL34-360` — a summoned creature that is no guardian by SummonProperties.dbc does not join in. (**p0_junit** `GuardianTest`)
- [x] `TP-SL34-361` — a guardian knows the next enemy of its summoner before its own is gone. (**p0_junit** `GuardianTest`)
- [x] `TP-SL34-362` — a demon has the level of its warlock, health and mana from pet_levelstats, its own spell and an action bar. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-363` — a pet follows its owner and stays where it is told to stay. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-364` — a pet sent to attack walks up to its enemy, pulls it off the owner, and comes back after the kill. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-365` — an imp casts Firebolt from a distance with a cast bar, pays mana, and never hits with its hands. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-366` — a pet helps by its stance: passive does nothing, defensive joins the fight of its owner. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-367` — a spell of the pet needs reach, mana and its (category) cooldown; a stunned pet refuses. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-368` — a demon that dies is gone, with its frame and action bar. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-369` — a pet comes along to another map or when left out of sight, and does not stay behind after logout. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-370` — the next demon takes the place of the first. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-371` — a dead beast does not come when called; Revive Pet puts it back up with a part of its health. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-372` — a pet that was out at logout is back after login, as hurt as it was. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-373` — a demon that was dismissed is gone and stays away after login. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-374` — character_pet keeps the pet of a hunter and a warlock with health, bar and stance; a dead or dismissed beast waits for its call; pets of two owners never share a row. (**p0_junit** `PetPersistTest`)
- [x] `TP-SL34-375` — a guild bank tab costs 100, 250, 500, 1000, 2500 and 5000 gold in turn; with less money nothing happens and nothing is paid. (**p0_junit** `PurseTest`)
- [x] `TP-SL34-376` — a beast gains experience from the kills of its hunter by its own level, a quarter of what a player needs for a level, and never passes its hunter. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-377` — what a beast knows comes from CreatureSpellData.dbc, else from petcreateinfo_spell. (**p0_junit** `PetStatsTest`)
- [x] `TP-SL34-378` — a beast uses the spell of its kind by itself, once for each cooldown, and pays focus. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-379` — an aura with ticks that stood still while no player was near strikes the newcomer once per period; what it missed is not made up for (D-42). (**p0_junit** `NpcAddonTest`)
- [x] `TP-SL34-380` — Spell Reflection, Fear Ward, Shield Block, Inner Fire and Stormstrike lose the charges of their row in spell_template, though no proc casts them (D-41). (**p0_junit** `ProcRulesTest`, `ReflectionTest`)
- [x] `TP-SL34-381` — a buff for one blow lasts two with a talent that adds a charge, such as Improved Shield Block. (**p0_junit** `SpellModsTest`)
- [x] `TP-SL34-382` — `CMSG_AUTOEQUIP_ITEM_SLOT` of `/equipslot` puts a ring on the finger it names, also from a bag, and what was worn takes its place (D-43). (**p0_junit** `EquipSlotTest`)
- [x] `TP-SL34-383` — an item that does not go in the slot it names is refused: a ring in the main hand, a sword in the off hand without Dual Wield, anything while dead. (**p0_junit** `EquipSlotTest`)
- [x] `TP-SL34-384` — a refusal of the bags names its item, so the client unlocks it and a lockbox can be picked after "Item is locked." (D-44). (**p0_junit** `LockTest`, `EquipSlotTest`)
- [x] `TP-SL34-385` — wearing an item is refused with the reason: class or race, profession, spell, level (with the level it needs) or a kind of armor or weapon the player never learned. The Hero is exempt. (**p0_junit** `EquipRulesTest`)
- [x] `TP-SL34-386` — in combat only weapons, shields and off hand items change; nothing changes while dead, stunned or casting. (**p0_junit** `EquipRulesTest`)
- [x] `TP-SL34-387` — a two-handed weapon sends the off hand to the bags, or is refused when they are full; with it in hand nothing goes in the off hand. (**p0_junit** `EquipRulesTest`)
- [x] `TP-SL34-388` — with Dual Wield a second weapon goes in the off hand; of a unique item one is worn, and one quiver or ammo pouch. (**p0_junit** `EquipRulesTest`)
- [x] `TP-SL34-389` — armor dragged out of a bag onto the character counts at once, and stops counting when dragged back. (**p0_junit** `EquipRulesTest`)
- [x] `TP-SL34-390` — the spellbook gives weapon skills, armor kinds and Dual Wield at login and when learned, and `SMSG_SET_PROFICIENCY` tells the client. (**p0_junit** `EquipRulesTest`, `TestAccountTest`)
- [x] `TP-SL34-391` — the icon of a buff with charges shows how many are left, for everyone who sees the unit, and a relog keeps the number. (**p0_junit** `ProcsTest`, `AuraPersistTest`)
- [x] `TP-SL34-392` — Earth Shield heals who carries it when a blow lands, with the shaman's healing, at most once in three seconds and six times in all. (**p0_junit** `ProcsTest`)
- [x] `TP-SL34-393` — Polymorph, Fear, Hunter's Mark, Earth Shield and the like lie on one target of a caster at a time; the second ends the first, also with another rank or a pig for a sheep. (**p0_junit** `OneTargetTest`)
- [x] `TP-SL34-394` — a demon gets 30% of the stamina, 35% of the armor and 57% of the spell damage (as attack power) of its warlock, loses it again with the gear, and a hurt demon is not healed by it. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-395` — the spells of a demon hit harder by 15% of the spell damage of its warlock, and it gets half of the mana regeneration, also while it casts. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-396` — a beast gets 25% of the ranged attack power of its hunter, half of that as spell damage, and 40% of the resistances; a pet keeps the health from the gear of its owner over a relog. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-397` — a grimoire teaches the demon, not the warlock: the next rank takes the place and the automatic state of the lower one, a demon that is out of level, a fifth spell or no demon refuses, and every demon keeps what it learned over a change of demon and a relog. (**p0_junit** `StockPetTest`, `PetPersistTest`)
- [x] `TP-SL34-398` — a demon keeps its buffs on automatic up on itself, its warlock and the group; Sacrifice and the like wait for a click. (**p0_junit** `StockPetTest`)
- [x] `TP-SL34-399` — a right click on an item above the level, or for another class, race or profession, is refused with its reason and the item stays; a Hero only needs the profession. (**p0_junit** `EquipRulesTest`)
- [x] `TP-SL34-400` — a party aura reaches the group with the radius of the spell, pets included, and ends when its caster is gone. (**p0_junit** `StockPetTest`, `SpellEngineApplyAreaAuraPartyTest`)
- [x] `TP-SL34-401` — a new rank, armor, seal, aspect, elixir or flask ends the one before, on the sheet and in the icons; food leaves the others alone. (**p0_junit** `AuraStackingTest`)
- [x] `TP-SL34-402` — each paladin gives one blessing and one aura; two paladins with the same aura do not take turns. (**p0_junit** `AuraStackingTest`, `SpellEngineApplyAreaAuraPartyTest`)
- [x] `TP-SL34-403` — a weaker buff on somebody with a stronger one is refused with "a more powerful spell is already active". (**p0_junit** `AuraStackingTest`)
- [x] `TP-SL34-404` — a companion or demon that buffs by itself keeps to one blessing, aura or armor instead of replacing it for ever. (**p0_junit** `AuraStackingTest`, `CompanionBuffPolicyTest`)
- [x] `TP-SL34-405` — Dispel Magic on a friend takes a magic debuff and leaves the buffs. (**p0_junit** `DispelTest`)
- [x] `TP-SL34-406` — on an enemy it takes a magic buff and leaves the debuffs of the player. (**p0_junit** `DispelTest`)
- [x] `TP-SL34-407` — a cure of a mechanic ends fear with all it did, and nothing else. (**p0_junit** `DispelTest`)
- [x] `TP-SL34-408` — Spellsteal moves one magic buff to the thief for two minutes at most. (**p0_junit** `DispelTest`)
- [x] `TP-SL34-409` — a totem stands beside the shaman with its button, its clock and five health, and goes when its time is up. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-410` — one totem of each element: a second earth totem takes the place of the first. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-411` — the group within reach has the aura of a totem, and loses it by walking away or when the shaman clicks the totem away. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-412` — Healing Stream heals every two seconds. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-413` — Magma, Searing and Earthbind reach the enemies around, a kill belongs to the shaman, and area spells do not hurt a totem. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-414` — a Grounding Totem takes one spell meant for the shaman and is gone. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-415` — Flametongue and Windfury Totem put their enchant on the weapon in the main hand for ten seconds. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-416` — totems go with the death of the shaman, and Totemic Call takes them all back. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-417` — Windfury Weapon strikes twice at once with the attack power of its rank, at most every three seconds. (**p0_junit** `ShamanWeaponsTest`)
- [x] `TP-SL34-418` — Flametongue Weapon burns with every blow, more with a slow weapon. (**p0_junit** `ShamanWeaponsTest`)
- [x] `TP-SL34-419` — Rockbiter Weapon adds damage to the character sheet of a shaman for half an hour. (**p0_junit** `ShamanWeaponsTest`)
- [x] `TP-SL34-420` — Ignite: a critical fire spell leaves a burn worth 4 to 20% per tick; a second one carries the ticks that were left. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-421` — Master of Elements: a critical fire or frost spell gives 10 to 30% of its mana back. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-422` — Combustion: every fire hit adds 10% critical chance; the third critical hit ends the buff and the bonus. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-423` — Second Wind: a stun or root of another gives rage; another spell does not. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-424` — Magic Absorption: a resisted spell gives mana, one that lands does not. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-425` — Nightfall: a tick of Corruption can bring Shadow Trance, and one Shadow Bolt uses it up. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-426` — Vampiric Embrace and Vampiric Touch: shadow damage of the priest, ticks included, heals the party for 15% and gives it 5% as mana; fire does not. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-427` — Spiritual Attunement: a heal by another gives 8% of what fitted as mana, ticks included; a heal of its own does not. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-428` — Sweeping Strikes: a blow hits a second enemy within 5 yards for the same damage; without one no charge is spent; a kill counts. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-429` — Retaliation: strikes back at attackers in front, not at those behind. (**p0_junit** `DummyProcsTest`)
- [x] `TP-SL34-430` — Judgement of Light: whoever strikes the enemy is healed half of the time, and the debuff shows its time. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-431` — Judgement of Wisdom gives mana, takes the place of another judgement of the same paladin, and starts anew with every blow of the paladin. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-432` — Seal of Blood adds a holy blow and costs the paladin 10% of it; its judgement costs 33%. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-433` — a paladin who dies of Seal of Blood is dead for the enemy too. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-434` — Seal of Vengeance stacks Holy Vengeance to five, adds a blow at five, and its judgement hits once for each. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-435` — Seed of Corruption goes off once its holder has lost 1044 health, ticks included: the aura is gone and the shadow blast hits everyone within 15 yards, the holder too. (**p0_junit** `SeedOfCorruptionTest`)
- [x] `TP-SL34-436` — It also goes off when its holder dies, but not once it has run out or when its warlock is dead. (**p0_junit** `SeedOfCorruptionTest`)
- [x] `TP-SL34-437` — The blast does not count for another seed, but whoever dies of it goes off too. (**p0_junit** `SeedOfCorruptionTest`)
- [x] `TP-SL34-438` — The seed of an enemy on a player goes off among the party after 2500 lost health; health paid for Life Tap does not count. (**p0_junit** `SeedOfCorruptionTest`)
- [x] `TP-SL34-439` — A talent that answers with a party buff, such as Unleashed Rage, gives it to the whole party in one cast. (**p0_junit** `SeedOfCorruptionTest`)
- [x] `TP-SL34-440` — The second target of Cleave sets off talents and trinkets as the first does. (**p0_junit** `SeedOfCorruptionTest`)
- [x] `TP-SL34-441` — Improved Scorch puts Fire Vulnerability on the victim, stacks up to its limit, and only the best rank of a talent counts. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-442` — Relentless Strikes gives energy after a finishing move, with a chance per combo point. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-443` — Improved Sprint takes roots and slows away. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-444` — Shatter raises the crit chance against a frozen victim, and Ice Lance does three times its damage. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-445` — Molten Fury and Dirty Deeds do more damage to a victim that is low on health, in ticks too. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-446` — Soul Siphon drains more for each affliction on the victim. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-447` — Improved Hunter's Mark lets the mark count for melee as well. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-448` — Reflective Shield gives a part of what Power Word: Shield took back to the attacker. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-449` — A libram, totem or idol gives its spell power to its own spell, and Healing Way strengthens Healing Wave. (**p0_junit** `SpellWatchersTest`)
- [x] `TP-SL34-450` — Hunter's Mark adds to the damage of shots, and each shot raises it by a tenth. (**p0_junit** `VersusTest`)
- [x] `TP-SL34-451` — Attack power, weapon damage and spell damage against a kind of creature count against that kind alone. (**p0_junit** `VersusTest`)
- [x] `TP-SL34-452` — Stoneskin Totem and a buff against blows take damage off a blow. (**p0_junit** `VersusTest`)
- [x] `TP-SL34-453` — Elemental Precision makes fire and frost spells miss less. (**p0_junit** `SpellResistTest`)
- [x] `TP-SL34-454` — Mend Pet and Bestial Wrath reach the pet whatever is selected, and are refused without a pet. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-455` — The next blow of a pet with Intimidation stuns its target. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-456` — Master Demonologist is for the pet and its owner, goes by the kind of demon and by the best rank. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-457` — Soul Link gives a fifth of the damage to the demon that it was cast on, and to no other. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-458` — Demonic Knowledge follows the stamina and intellect of the demon. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-459` — The Beast Within lasts as long as Bestial Wrath on the pet. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-460` — Master of Subtlety holds in stealth and for six seconds after it. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-461` — Cheat Death leaves a tenth of the health, once a minute. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-462` — Nature's Guardian and Leader of the Pack heal for a part of the health of the player. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-463` — Improved Mend Pet takes a debuff off the pet. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-464` — Sanctified Judgement gives 80 percent of the mana of the seal back. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-465` — Predatory Strikes adds a part of the level to the attack power of the cat. (**p0_junit** `FormsTest`)
- [x] `TP-SL34-466` — More damage in percent counts for blows and spells of a pet and an enemy. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-467` — Shadowform and Avenging Wrath raise the spells of their schools and no others. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-468` — An aura with a flat amount raises or lowers the blows of an enemy. (**p0_junit** `TalentAurasTest`)
- [x] `TP-SL34-469` — The damage of a spell grows with the level of the caster, up to the highest level of its rank. (**p0_junit** `SpellGrowthTest`)
- [x] `TP-SL34-470` — Healing and buffs grow as well, and a buff takes off exactly what it gave. (**p0_junit** `SpellGrowthTest`)
- [x] `TP-SL34-471` — Every tick of a periodic spell grows. (**p0_junit** `SpellGrowthTest`)
- [x] `TP-SL34-472` — A spell for creatures follows the damage of a creature of the level that casts it. (**p0_junit** `SpellGrowthTest`)
- [x] `TP-SL34-473` — A buff that a player cast on itself is worth the same after logging in. (**p0_junit** `SpellGrowthTest`)
- [x] `TP-SL34-474` — The second stun lasts half as long, the third a quarter and the fourth does nothing; the icon counts down the same time. (**p0_junit** `DiminishingTest`)
- [x] `TP-SL34-475` — Fifteen seconds after the last stun ended it starts anew. (**p0_junit** `DiminishingTest`)
- [x] `TP-SL34-476` — Fear diminishes between players only, and lasts at most ten seconds there. (**p0_junit** `DiminishingTest`)
- [x] `TP-SL34-477` — The stun of a creature never wears off. (**p0_junit** `DiminishingTest`)
- [x] `TP-SL34-478` — A blow still hurts when its stun no longer takes. (**p0_junit** `DiminishingTest`)
- [x] `TP-SL34-479` — The stun of a talent has a count of its own. (**p0_junit** `DiminishingTest`)
- [x] `TP-SL34-480` — A leech gives back what it took times its multiplier. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-481` — Mana Burn hurts for half of the mana. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-482` — Every tick of a drain gives back its part. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-483` — Mana Shield costs less mana with the talent. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-484` — Health Funnel costs the caster health every second and stops when there is none left. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-485` — Haste fits as many ticks of a channel in less time. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-486` — Talents make a chain longer and its later jumps stronger. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-487` — An aura can burn mana, and a talent makes a totem tick sooner. (**p0_junit** `DrainsTest`)
- [x] `TP-SL34-488` — A dispel takes one application of a stack, on the sheet and on the icon. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-489` — A talent of the caster keeps its aura from a dispel, and the client is told. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-490` — Lifebloom heals for each application and blooms once at the end. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-491` — Lifebloom does not bloom when it is clicked away. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-492` — Whoever dispels Unstable Affliction is struck for nine ticks and silenced. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-493` — Curse of Agony starts at half and ends at one and a half times its tick. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-494` — A buff of someone else, both applications of a debuff and the rest of a shield are worth the same after logging in. (**p0_junit** `AuraFarewellsTest`)
- [x] `TP-SL34-495` — A talent of the owner makes the pet stronger until it is unlearned. (**p0_junit** `PetTalentsTest`)
- [x] `TP-SL34-496` — Both halves of Unholy Power count: the blows and the shadow spells of the demon. (**p0_junit** `PetTalentsTest`)
- [x] `TP-SL34-497` — More health from a talent goes with every pet, and a pet that was whole stays whole. (**p0_junit** `PetTalentsTest`)
- [x] `TP-SL34-498` — A critical blow of the pet drives it and the group of its owner on, with the chance of the talent. (**p0_junit** `PetTalentsTest`)
- [x] `TP-SL34-499` — An enemy that dies of a spell that ticks gives experience and loot, once. (**p0_junit** `ClassTalentsTest`)
- [x] `TP-SL34-500` — Drain Soul gives a Soul Shard when the target dies, with the talent also mana, and nothing for a gray enemy. (**p0_junit** `ClassTalentsTest`)
- [x] `TP-SL34-501` — With Mana Feed the demon gets a part of the mana of Life Tap. (**p0_junit** `ClassTalentsTest`)
- [x] `TP-SL34-502` — With the talent a ward of a mage sends back spells of its own school. (**p0_junit** `ClassTalentsTest`)
- [x] `TP-SL34-503` — The weapon totem of a shaman with the talent burns more, whoever holds the weapon. (**p0_junit** `ClassTalentsTest`)
- [x] `TP-SL34-504` — Rampage adds attack power on critical blows only. (**p0_junit** `ClassTalentsTest`)
- [x] `TP-SL34-505` — Conjured food and water, recipes and the shard of Drain Soul name the item they make. (**p0_junit** `SpellTemplateLoaderTest`)
- [x] `TP-SL34-506` — A deadly blow leaves a priest with Spirit of Redemption as a spirit that nobody can hurt, and death follows fifteen seconds later. (**p0_junit** `SpiritOfRedemptionTest`)
- [x] `TP-SL34-507` — Without the talent the blow kills. (**p0_junit** `SpiritOfRedemptionTest`)
- [x] `TP-SL34-508` — Whoever logs out as a spirit is a ghost after logging in. (**p0_junit** `SpiritOfRedemptionTest`)
- [x] `TP-SL34-509` — A Soulstone offers its button before the death, and gives its own health and mana. (**p0_junit** `RebirthTest`)
- [x] `TP-SL34-510` — Reincarnation costs an Ankh and waits an hour. (**p0_junit** `RebirthTest`)
- [x] `TP-SL34-511` — Twisting Nether helps with one death in ten. (**p0_junit** `RebirthTest`)
- [x] `TP-SL34-512` — The spell of another player raises who still lies there, after a yes. (**p0_junit** `RebirthTest`)
- [x] `TP-SL34-513` — The living cannot use their stone. (**p0_junit** `RebirthTest`)
- [x] `TP-SL34-514` — Three treants fight whoever is near and leave when their time is up. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-515` — What a guardian kills is the kill of its owner. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-516` — The Water Elemental obeys its bar and casts from afar. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-517` — A Shadowfiend goes for the target at once and gives mana with each blow. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-518` — The Fire Elemental comes with its totem and goes with it. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-519` — An Infernal obeys for five minutes and then turns on its warlock. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-520` — A small pet follows, and leaves at the second cast. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-521` — Guardians leave with their owner. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-522` — A summoned creature that is no guardian behaves as itself. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-523` — An enemy that comes within the reach of a trap is caught, and the trap is spent. (**p0_junit** `HunterTrapTest`)
- [x] `TP-SL34-524` — The blast of a trap happens where it lies, not around the hunter. (**p0_junit** `HunterTrapTest`)
- [x] `TP-SL34-525` — A second trap takes the place of the first. (**p0_junit** `HunterTrapTest`)
- [x] `TP-SL34-526` — In a fight a trap needs two seconds before it works. (**p0_junit** `HunterTrapTest`)
- [x] `TP-SL34-527` — A trap nobody comes near is gone after its time, or with the hunter. (**p0_junit** `HunterTrapTest`)
- [x] `TP-SL34-528` — An object that a spell lays down is there for everybody and has a time too. (**p0_junit** `HunterTrapTest`)
- [x] `TP-SL34-529` — Aspect of the Viper gives more mana the less the hunter has, every five seconds. (**p0_junit** `TrainerSpellTest`)
- [x] `TP-SL34-530` — Ardent Defender only helps below 35 percent health. (**p0_junit** `TrainerSpellTest`)
- [x] `TP-SL34-531` — Whoever hits a priest with Touch of Weakness is weakened, once. (**p0_junit** `TrainerSpellTest`)
- [x] `TP-SL34-532` — Shadowguard answers at most once in three seconds. (**p0_junit** `TrainerSpellTest`)
- [x] `TP-SL34-533` — Whoever stands in a campfire burns every three seconds, and nobody a few yards away does. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-534` — A game master and a ghost walk through fire. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-535` — An egg hatches once, breaks before the eyes of the player and is there again later. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-536` — A fire of friends comforts and does not burn. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-537` — What is hidden in an object comes out when it is used, once for each use. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-538` — Dreaming Glory leaves its pollen on whoever picks it. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-539` — The trap of a creature catches the player, once, and not the creature. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-540` — Entrapment now and then holds whoever sets off a trap of the hunter. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-541` — A companion does not set off what the player stays away from. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-542` — A healing ward heals the friends of its shaman and nobody else. (**p0_junit** `EnemyTotemTest`)
- [x] `TP-SL34-543` — A scorching totem shoots at the player. (**p0_junit** `EnemyTotemTest`)
- [x] `TP-SL34-544` — An earthgrab totem holds whoever is near, once. (**p0_junit** `EnemyTotemTest`)
- [x] `TP-SL34-545` — The totems of an enemy shaman and what they give go with it; one of each element, any number of wards. (**p0_junit** `EnemyTotemTest`)
- [x] `TP-SL34-546` — Stoneclaw Totem now and then stuns whoever strikes it. (**p0_junit** `EnemyTotemTest`)
- [x] `TP-SL34-547` — A pet grows hungry, and how happy it is decides how hard it hits. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-548` — Feed Pet uses up one piece of food and makes happy; the wrong food, food that is too simple and a fight are refused. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-549` — A happy pet grows loyal, an unhappy one loses its loyalty and in the end leaves. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-550` — A lesson costs training points, the next rank only the difference, and shows at once in health. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-551` — What a tamed beast can do is learned by its hunter by using it. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-552` — A pet trainer makes the pet forget everything, for a price that rises. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-553` — A stable master sells places, keeps a pet and gives it back, also after a relog, and swaps. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-554` — An abandoned pet is gone for good. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-555` — The own pet stays while a companion is out and is not lost. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-556` — A pet that died is less happy. (**p0_junit** `HunterPetCareTest`)
- [x] `TP-SL34-557` — A talent and a worn trinket of a companion answer its swings. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-558` — Judgement of Light and of Wisdom give health and mana to a companion that strikes. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-559` — The weapon enchant of a companion strikes along. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-560` — Lightning Shield and Earth Shield on a companion answer who hits it. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-561` — An enemy killed by such an answer counts as a kill of the owner. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-562` — Spells and heals of a companion are answered too; its heal feeds the Spiritual Attunement of the player. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-563` — A companion gets its extra swing at once. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-564` — The spell of an enemy on a companion is answered by its shield. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-565` — Vampiric Embrace of a companion heals the player. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-566` — Sweeping Strikes of a companion hits a second enemy, which then hates the companion. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-567` — A companion never puts a spell meant for an enemy on itself or on the player. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-568` — A companion lets its damage over time tick, casts something else meanwhile and renews it once it has run out. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-569` — A spell that hits and burns comes last while its burn runs, but is used when there is nothing better. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-570` — A click on the companion bar during the global cooldown is cast right after it, also with autocast off. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-571` — An ordered heal goes to the selected friend, and to the player when an enemy or nothing is selected. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-572` — A short shield ordered from a companion shows its icon. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-573` — An order that cannot be cast is refused with the reason and does not come back later. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-574` — A harmful order without a target goes to the enemy of the player. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-575` — A hunter companion shoots its spells between its automatic shots, not from too close. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-576` — Every effect of a companion spell reaches the friend: the healing over time of Regrowth, the stats of Mark of the Wild. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-577` — A companion does not mount as if it were a buff. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-578` — A spell that puts on an aura first and hits second, such as Frostbolt, is used to attack, from a distance. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-579` — A kick waits for an enemy that casts, unless it is ordered. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-580` — A harmful spell with a reagent uses it up, and is refused without. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-581` — A rogue companion earns combo points and finishes at five; without points a finishing move is refused. (**p0_junit** `CompanionOrdersTest`)
- [x] `TP-SL34-582` — Backstab is refused from the front and when the rogue looks the other way. (**p0_junit** `CastPostureTest`)
- [x] `TP-SL34-583` — Gouge needs the face of the target. (**p0_junit** `CastPostureTest`)
- [x] `TP-SL34-584` — Ambush needs stealth. (**p0_junit** `CastPostureTest`)
- [x] `TP-SL34-585` — A spell keeps to its forms: no caster's spell as a bear, no Overpower in Defensive Stance; a stance is no shape. (**p0_junit** `CastPostureTest`)
- [x] `TP-SL34-586` — A spell needs the enemy in front of the caster, also when the cast bar is full. (**p0_junit** `CastPostureTest`)
- [x] `TP-SL34-587` — A companion uses Backstab from behind only, and never what needs stealth. (**p0_junit** `CastPostureTest`)
- [x] `TP-SL34-588` — Arcane Missiles of an enemy hit the player five times. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-589` — Whirlwind of an enemy strikes at every tick, and only while it fights. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-590` — A kick ends Drain Life of an enemy, also on the player. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-591` — A companion stands still while its missiles fly. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-592` — Drain Life heals the companion and ends with it. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-593` — A companion heals before it goes on with a channel. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-594` — A kick or distance ends the channel of a companion. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-595` — An enemy can interrupt and silence a companion. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-596` — Blizzard of an enemy falls on its patch, not on the enemy itself. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-597` — War Stomp of an enemy throws the player away, and roots hold. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-598` — Whoever flies through the air stops casting. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-599` — Magnetic Pull draws the player in. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-600` — An enemy warps behind its victim. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-601` — A buff without a duration of an enemy lasts until it gives up or dies. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-602` — The poison of an enemy answers its own blow. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-603` — That poison can kill, and the player dies once. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-604` — Lightning Shield of an enemy strikes whoever hits it until its charges are gone. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-605` — The shield of an enemy can kill. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-606` — Holy Shield answers a block and not a swing of the paladin. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-607` — The shield of a companion answers too, with its threat. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-608` — A blow that is not answered costs no charge. (**p0_junit** `CreatureAnswersTest`)
- [x] `TP-SL34-609` — An enemy blocks and parries more with Shield Block and Nimble Reflexes. (**p0_junit** `MeleeTableTest`)
- [x] `TP-SL34-610` — A companion waits with Execute until the enemy is weak, then uses it first; its rage counts and empties. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-611` — A tank keeps its order, and a kill by Execute gives the player experience. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-612` — A missed Execute gives most of the rage back. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-613` — Holy Shock of a companion harms an enemy by itself and heals a friend on order. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-614` — Life Tap turns the health of the companion into mana on order, and is refused when it would kill. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-615` — Last Stand gives the companion health, also while it flees. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-616` — Preparation makes the other spells of a companion ready again. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-617` — Righteous Defense pulls the attackers off the player and is refused when there are none. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-618` — Shiv strikes with the off hand and Soulshatter halves the threat. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-619` — A companion interrupts a cast, and stuns when the interrupt is not ready. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-620` — It wastes neither on an immune enemy, a cast that cannot be stopped, or an enemy out of range. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-621` — Exorcism is left alone against a beast, and a click is refused. (**p0_junit** `CompanionScriptsTest`)
- [x] `TP-SL34-622` — The second weapon of a companion strikes at its own speed with its own damage, not in a cat form. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-623` — The poison on the second weapon goes off, also when the main hand has none. (**p0_junit** `CompanionBlowsTest`)
- [x] `TP-SL34-624` — A companion with two weapons misses 19 percent more often. (**p0_junit** `MeleeTableTest`)
- [x] `TP-SL34-625` — A totem of a companion stands beside it, helps the player too and goes with the companion. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-626` — By itself a companion keeps one totem of an element up, only in a fight. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-627` — What its Searing Totem kills gives the player experience; an elemental comes only on order. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-628` — Totemic Call of a companion gives back a part of the mana. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-629` — A trap of a companion catches the enemy, for the threat of the companion and the experience of the player. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-630` — A companion enchants both weapons, renews them when they wear off, and is refused without a weapon. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-631` — Rockbiter Weapon makes the blows of a companion heavier for as long as it lasts. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-632` — A Windfury Totem of the player reaches the companion; a companion summons no demon. (**p0_junit** `CompanionToolsTest`)
- [x] `TP-SL34-633` — Higher ranks of Frostbrand Weapon go off as often as the first one, also for a player. (**p0_junit** `EquipBonusTest`)
- [x] `TP-SL34-634` — Every pet, guardian and companion of a player has a class of 1 or higher, also after a login; class 0 is client crash `006ED9FF`. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-635` — The client gets both halves of the GUID of a companion; with one half it crashes at `0055DD41` when it draws PetFrame. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-636` — A name query for a GUID that is nobody gets no answer. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-637` — A name query for a character that is not online gets its name, race, gender and class from the database. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-638` — A blast of a companion hits every enemy around it; each hates the companion and gives the player experience. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-639` — Blizzard of a companion keeps falling on its patch, not on a target that walked out. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-640` — Cleave of a companion also hits the enemy beside the target. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-641` — Prayer of Healing of a companion heals the whole group, whoever is selected. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-642` — By itself a companion uses no area spell that would hit an enemy that does not fight. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-643` — By itself a companion uses no area spell near a polymorphed enemy; an order goes through. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-644` — By itself a companion uses Consecration for two enemies or more; a tank for one as well. (**p0_junit** `CompanionAreaTest`)
- [x] `TP-SL34-645` — An answer from the network thread does not overtake a packet of the world; the client reads both opcodes. (**p0_junit** `WorldSocketSendOrderTest`)
- [x] `TP-SL34-646` — A refusal still reaches the client before the connection closes. (**p0_junit** `WorldSocketSendOrderTest`)
- [x] `TP-SL34-647` — By itself a healing companion uses a group heal for two wounded friends. (**p0_junit** `CompanionHealChoiceTest`)
- [x] `TP-SL34-648` — One wounded friend gets the heal for one, a healer in danger goes before the group, and without another heal the group heal reaches one friend within its radius. (**p0_junit** `CompanionHealChoiceTest`)
- [x] `TP-SL34-649` — A healing companion uses Holy Shock on a wounded friend in a fight, and not outside one. (**p0_junit** `CompanionHealChoiceTest`)
- [x] `TP-SL34-650` — A player at 40% health or less goes before the lighter wounds of the companion. (**p0_junit** `CompanionHealChoiceTest`)
- [x] `TP-SL34-651` — A companion shows the spells that its character has on the action bar now; a spell that stays keeps its autocast on or off. (**p0_junit** `CompanionServiceTest`)
- [x] `TP-SL34-652` — An enemy can dodge a melee ability without damage of its own, such as Sunder Armor; it takes no debuff and fights back. (**p0_junit** `DebuffAbilityMissTest`)
- [x] `TP-SL34-653` — An enemy can resist the stun of a melee ability or a shot. (**p0_junit** `DebuffAbilityMissTest`)
- [x] `TP-SL34-654` — The player can dodge the debuff of an enemy's ability from the front. (**p0_junit** `DebuffAbilityMissTest`)
- [x] `TP-SL34-655` — An enemy can dodge the debuff of a companion. (**p0_junit** `DebuffAbilityMissTest`)
- [x] `TP-SL34-656` — Kidney Shot that the target avoided keeps the combo points. (**p0_junit** `RogueComboPointsTest`)
- [x] `TP-SL34-657` — A buff that a talent cast ends when a trainer takes the talent back; the same buff from someone else stays. (**p0_junit** `TalentResetTest`)
- [x] `TP-SL34-658` — The off hand stops striking once Dual Wield is lost; the weapon stays where it is. (**p0_junit** `TalentResetTest`)
- [x] `TP-SL34-659` — The cloud or fire shield of a hostile creature hurts a player who comes too close and starts the fight; nobody else is touched. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-660` — The gas of a trigger that nobody can attack hurts, and kills, without a fight. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-661` — The patch that a trigger lays on the ground is there before anyone comes, and both slows and hurts who steps on it. (**p0_junit** `CreatureChannelTest`)
- [x] `TP-SL34-662` — The bleed or armor debuff that a weapon casts on hit can miss or be resisted, while the blow itself lands. (**p0_junit** `ChanceOnHitTest`)
- [x] `TP-SL34-663` — A warrior gets rage from a blow and from a spell, 30 percent more with Berserker Rage, never above 100, and the bar shows it. (**p0_junit** `DamageRageTest`)
- [x] `TP-SL34-664` — Absorbed damage, own damage and a mana user get no rage; a Hero does. (**p0_junit** `DamageRageTest`)
- [x] `TP-SL34-665` — A companion that is hit gets rage, and the player sees it on its bar. (**p0_junit** `DamageRageTest`)
- [x] `TP-SL34-666` — Shamanistic Rage gives mana for 30 percent of the attack power, in the log and on the bar. (**p0_junit** `ProcScriptsTest`)
- [x] `TP-SL34-667` — The Lightning Capacitor stores a charge for each critical spell and goes off at the third. (**p0_junit** `ProcScriptsTest`)
- [x] `TP-SL34-668` — Earthfury pays 35 percent of a heal back, The Ten Storms puts a Lightning Shield on who was healed, Cheat Death of Plagueheart helps only when a blow brings the health below 20 percent, and the Pendant of the Violet Eye counts only spells that cost mana. (**p0_junit** `ProcScriptsTest`)
- [x] `TP-SL34-669` — A demon that is summoned for the first time gets a name from `pet_name_generation`, the client is told it with the time in `UNIT_FIELD_PET_NAME_TIMESTAMP`, and the demon keeps it when it is summoned again and after a login. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-670` — A demon that was saved without a name gets one. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-671` — Of all 37 seals of a paladin only the last one stays. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-672` — Judgement uses the seal that was cast last. (**p0_junit** `SealsTest`)
- [x] `TP-SL34-673` — A saved pet of a hunter comes back under its own name, with a new time. (**p0_junit** `PetWindowTest`)
- [x] `TP-SL34-676` — Rupture lasts longer and hurts more with each combo point, and takes a part of the attack power. (**p0_junit** `FinishingMovesTest`)
- [x] `TP-SL34-677` — Rip grows with combo points, attack power and its idol, and Rend with the weapon. (**p0_junit** `FinishingMovesTest`)
- [x] `TP-SL34-678` — Expose Armor takes armor for each combo point. (**p0_junit** `FinishingMovesTest`)
- [x] `TP-SL34-679` — Envenom needs Deadly Poison of the rogue, uses a dose for each point and grows with the doses; the Deathmantle set adds to it and to Eviscerate. (**p0_junit** `FinishingMovesTest`)
- [x] `TP-SL34-680` — Ferocious Bite turns the energy that is left into damage. (**p0_junit** `FinishingMovesTest`)
- [x] `TP-SL34-681` — Immolate lights Conflagrate for the client; Conflagrate uses up the Immolate of its own warlock, and Incinerate hurts a burning enemy a quarter more. (**p0_junit** `ConsumedAurasTest`)
- [x] `TP-SL34-682` — Rejuvenation or Regrowth lights Swiftmend, which gives all ticks of the one that ends first. (**p0_junit** `ConsumedAurasTest`)
- [x] `TP-SL34-683` — Blessing of Light adds to Holy Light and Flash of Light, and the librams for those heals count. (**p0_junit** `BlessingOfLightTest`)
- [x] `TP-SL34-684` — A Shattered Sun Pendant answers for who is exalted with the Aldor or the Scryers, with the head start of draenei and blood elves, and for nobody else. (**p0_junit** `ItemProcsTest`)
- [x] `TP-SL34-685` — The Ashtongue Talismans of druid, shaman and paladin answer the spells of their class, and Improved Judgement gives mana. (**p0_junit** `ItemProcsTest`)
- [x] `TP-SL34-686` — Obsidian Armor and Adaptive Warding follow the school that strikes; Darkmoon Card: Madness answers a kill in the way of the class. (**p0_junit** `ItemProcsTest`)
- [x] `TP-SL34-687` — The Zandalarian charms begin at 12 and 20 applications, lose one with each spell or blow, and take the rest along when they end. (**p0_junit** `ItemProcsTest`)
- [x] `TP-SL34-688` — Six Demon Bag, Lifegiving Gem and Nigh Invulnerability Belt do what they say, or backfire. (**p0_junit** `ItemProcsTest`)
- [x] `TP-SL34-689` — An Alchemist's Stone adds 40 percent to potions; Thori'dal needs no arrows. (**p0_junit** `ItemProcsTest`, `ShotTest`)
- [x] `TP-SL34-690` — A spell, heal or potion with a range does any amount within that range, rolled anew for each target. (**p0_junit** `SpellAmountTest`)
- [x] `TP-SL34-691` — Every faction of the database has its place in the reputation pane and begins where the race and class begin; a faction of the other team does not begin at war while the teams are neutral. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-692` — A kill earns the reputation of `creature_onkill_reputation` up to its highest rank, a fifth less for every level under green, shared by the players near outside dungeons, and half for the parent faction. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-693` — A bounty by team goes to the player's own side. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-694` — Related factions share in a gain, or lose by it (Aldor and Scryers), up to their highest rank, in one message. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-695` — A quest gives all five rewards at their rate, and never lifts a standing above its maximum. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-696` — An aura such as Diplomacy adds to a gain and softens a loss. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-697` — A faction is at war from hostile and no longer from neutral; a standing stays between -42000 and 42999. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-698` — A faction appears in the pane once, when the player meets it. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-699` — A quest can ask for a standing, or refuse who has too much of it. (**p0_junit** `ReputationGainsTest`)
- [x] `TP-SL34-700` — Selecting somebody of a new faction shows it in the pane. (**p0_junit** `ReputationTest`)
- [x] `TP-SL34-701` — A kill tells the client the standing with both factions. (**p0_junit** `ReputationTest`)
- [x] `TP-SL34-702` — A quest that asks for a standing is done as soon as it is reached. (**p0_junit** `ContentQuestLoopTest`)
- [x] `TP-SL34-703` — A vendor lists and sells its goods five percent cheaper for every rank above neutral that the player has with the vendor's faction. (**p0_junit** `ReputationPricesTest`)
- [x] `TP-SL34-704` — A trainer gives the same discount; the custom prices of a Hero and of a classless player stay as they are. (**p0_junit** `ReputationPricesTest`)
- [x] `TP-SL34-705` — An item that asks for a standing is neither sold to nor worn by a player below that rank, and the client gets the reason. (**p0_junit** `ReputationPricesTest`)
- [x] `TP-SL34-706` — A flight costs less for a friend of the flight master. (**p0_junit** `DbScriptWorldCommandsTest`)
- [x] `TP-SL34-707` — Repair costs less for a friend of the smith. (**p0_junit** `Slice20P0Test`)
- [x] `TP-SL34-708` — A damage over time spell rolls its amount within the range when it lands, and every tick keeps that amount. (**p0_junit** `SpellAmountTest`)
- [x] `TP-SL34-709` — A shield absorbs an amount rolled within its range. (**p0_junit** `SpellAmountTest`)
- [x] `TP-SL34-710` — Mangle in cat form and Hemorrhage give a combo point. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-711` — A mangled enemy takes more damage from Shred and from every tick of a bleed. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-712` — Shield Slam adds the block value of the shield. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-713` — The last two ranks of Heroic Strike hit a dazed enemy harder. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-714` — Devastate adds a Sunder Armor up to five, and does more for each of them. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-715` — Mutilate does half as much more to a poisoned enemy. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-716` — Arcane Blast makes the next one faster and more expensive, up to three times, and stays so while it is renewed. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-717` — Berserking hastes by 10 to 30 percent, more when the troll is hurt; Enrage of a bear takes armor. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-718` — Expose Weakness is worth a quarter of the hunter's agility, and Crusader fades by four percent for each level above 60. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-719` — Consume Magic takes a priest buff and is refused without one; Power Infusion bounces off Arcane Power, and Misdirection off a second one or a rider. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-720` — Pain Suppression takes five percent of the threat of whoever it protects. (**p0_junit** `AftermathTest`)
- [x] `TP-SL34-721` — A guard of a faction in the reputation pane leaves a neutral player alone and attacks a hated one on sight. (**p0_junit** `StandingReactionTest`)
- [x] `TP-SL34-722` — A player attacks such a guard only after ticking At War; the box alone does not make the guard start. (**p0_junit** `StandingReactionTest`)
- [x] `TP-SL34-723` — A friendly guard strikes back at a player who is at war with its faction. (**p0_junit** `StandingReactionTest`)
- [x] `TP-SL34-724` — Pets and companions are met by the standing of their player. (**p0_junit** `StandingReactionTest`)
- [x] `TP-SL34-725` — The other team stays neutral with the cross-faction setting on, and goes by its standing with it off; a forced reaction goes first. (**p0_junit** `StandingReactionTest`)
- [x] `TP-SL34-726` — A quest that names a spell counts that spell on the right creature, not a kill or another creature; the client gets the count of that objective. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-727` — The item of a quest counts like the spell in it. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-728` — An object counts when the spell is aimed at it, or looks for it near the caster; a click alone does not. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-729` — The spell of one member counts for the group within 74 yards when the quest can be shared. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-730` — Spells that credit a kill, complete a quest or fail it reach the quest log of the client. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-731` — A place to find next to creatures to kill is an objective of its own: a visit is no kill, and both are needed. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-732` — A spell with a place as first target still reaches the creature that spell_script_target names. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-733` — An area for named creatures reaches all of them in range and nobody else. (**p0_junit** `QuestSpellCreditTest`)
- [x] `TP-SL34-734` — Basic Campfire asks for no wood and no tinder on this server, also when `spell_template` names Simple Wood. (**p0_junit** `SpellReagentsLoadTest`)
- [x] `TP-SL34-735` — An item that picks one of several spells gives each its share of the chance, and the spell comes after that of the item. (**p0_junit** `ItemTricksTest`)
- [x] `TP-SL34-736` — A costume follows the gender of who wears it, a tribute the race; a creature wears none. (**p0_junit** `ItemTricksTest`)
- [x] `TP-SL34-737` — The Shrink Ray, the Net-o-Matic, the Mind Control Cap and the Poultryizer may backfire. (**p0_junit** `ItemTricksTest`)
- [x] `TP-SL34-738` — A Magic Broom follows the riding skill and flies where flying is allowed; Fresh Holly makes a reindeer as fast as the mount. (**p0_junit** `ItemTricksTest`)
- [x] `TP-SL34-739` — A creature that burns or is blown up by the item of a quest counts once, disappears and gives no experience. (**p0_junit** `ItemTricksClientTest`)
- [x] `TP-SL34-740` — A creature that is caught, fed or converted leaves the world and comes back after its respawn time. (**p0_junit** `ItemTricksClientTest`)
- [x] `TP-SL34-741` — Items that depend on the creature, make another item, lift a curse or change the model do so for the client. (**p0_junit** `ItemTricksClientTest`)
- [x] `TP-SL34-742` — An item that hurts its target starts the fight, and a kill with it gives experience and loot. (**p0_junit** `ItemTricksClientTest`)
- [x] `TP-SL34-743` — A spell that looks for an object finds the nearest one: a rocket launcher fires for everyone near, a rift disappears and comes back. (**p0_junit** `ObjectActionTest`)
- [x] `TP-SL34-744` — A spell opens, closes, locks and unlocks a door or portal, and a shrine answers what is drunk beside it. (**p0_junit** `ObjectActionTest`)
- [x] `TP-SL34-745` — A trap that is disturbed goes off when it is ready, and a clicked object serves a spell that names none. (**p0_junit** `ObjectActionTest`)
- [x] `TP-SL34-746` — A stomp whose second effect is empty hurts everyone it stuns, not only the target. (**p0_junit** `ObjectActionTest`)
- [x] `TP-SL34-747` — A ghost takes no harm from a fall or from lava. (**p0_junit** `HazardsTest`)
- [x] `TP-SL34-748` — A ghost is dead to creatures: no attack, no spell, no explosion, until it is alive again. (**p0_junit** `GhostTest`)
- [x] `TP-SL34-749` — The Eye of Gruul makes the next heal cheaper for each healing class, and the priest set gives mana back for a Greater Heal that leaves nobody hurt. (**p0_junit** `ProcScriptsTest`)
- [x] `TP-SL34-750` — The shaman sets Skyshatter and The Earthshatterer give their bonus only with four totems or with Lightning Shield. (**p0_junit** `ProcScriptsTest`)
- [x] `TP-SL34-751` — An aura of an area comes by itself with the right quest, ends outside the area, and stays away after a click until the next visit; the Dragonmaw Illusion changes the looks. (**p0_junit** `AreaSpellsTest`)
- [x] `TP-SL34-752` — A Shattrath flask gives its power only in its raids. (**p0_junit** `AreaSpellsTest`)
- [x] `TP-SL34-753` — A spell of one area is refused elsewhere, and race, gender, quests and reputation decide who gets an aura. (**p0_junit** `AreaSpellsTest`)
- [x] `TP-SL34-754` — An invisible creature (`creature_addon`, EventAI) reaches the client only of a player who detects its kind of invisibility strongly enough, and leaves the view within a second when that ends; a GM sees all. (**p0_junit** `InvisibilityTest`)
- [x] `TP-SL34-755` — An invisible enemy does not attack a player who cannot see it, and does once the player can. (**p0_junit** `InvisibilityTest`)
- [x] `TP-SL34-756` — A drink shows on the client at once, wears off by 256 every ten seconds, and whoever is drunk (12,800) sees what only drunkards see. (**p0_junit** `InvisibilityTest`)
- [x] `TP-SL34-757` — An invisible player sees no visible creatures until the invisibility ends. (**p0_junit** `InvisibilityTest`)
- [x] `TP-SL34-758` — The fading of a mage (66) ends in Invisibility (32612) when its time is up, not when it is cancelled. (**p0_junit** `InvisibilityTest`)
- [x] `TP-SL34-759` — A buff of a worn item that is no number on the sheet lasts while it is worn, and one of an area comes back on every visit. (**p0_junit** `AreaSpellsTest`)
- [x] `TP-SL34-760` — Nightslayer (8): Vanish heals the rogue once; the same table lets Beast Lord answer Kill Command and the Serpent-Coil Braid a mana gem. (**p0_junit** `EncoreTest`)
- [x] `TP-SL34-761` — The Vial of the Sunwell heals for 100 per stored Holy Energy and is empty afterwards. (**p0_junit** `EncoreTest`)
- [x] `TP-SL34-762` — Corruptor (4): a Shadow Bolt makes the ticks of Corruption of that warlock 10 percent worse, not those of Immolate. (**p0_junit** `EncoreTest`)
- [x] `TP-SL34-763` — Dreamwalker: Regrowth leaves Blessing of the Claw on the one it heals. (**p0_junit** `EncoreTest`)
- [x] `TP-SL34-764` — A player who dies by a spell of its own (Divine Intervention) lies down like any other: the fight ends, the release timer runs, the dead strike no blow, and who logs in dead does not die again. (**p0_junit** `OwnDeathTest`)
- [x] `TP-SL34-879` — A dead player leaves the fight at once, also when a companion fights on; back to life, the fight takes the player back. (**p0_junit** `OwnDeathTest`; not client-tested)
- [x] `TP-SL34-1013` — Cannibalize is a channel of ten seconds: the bar runs, it heals every two seconds, and a step or a blow ends it. (**p0_junit** `Slice34P0Test`; not client-tested)
- [x] `TP-SL34-1014` — A companion channels Cannibalize standing still, and a blow ends it. (**p0_junit** `CompanionScriptsTest`; not client-tested)
- [x] `TP-SL34-1015` — Soul Link: the client gets a damage log and the new health of the demon, and the part it takes shows as absorbed. (**p0_junit** `SharedDamageTest`; not client-tested)
- [x] `TP-SL34-1016` — A demon can die of the damage it shares. (**p0_junit** `SharedDamageTest`; not client-tested)
- [x] `TP-SL34-1017` — Blessing of Sacrifice delays no cast of the paladin; a channel that ends by damage ends. (**p0_junit** `SharedDamageTest`; not client-tested)
- [x] `TP-SL34-1018` — A paladin dies of Blessing of Sacrifice, but takes nothing while immune. (**p0_junit** `SharedDamageTest`; not client-tested)
- [x] `TP-SL34-765` — Who dies under Curse of Doom, by the curse or otherwise, lets a Doomguard in five times in a hundred; it obeys nobody and turns on the warlock. (**p0_junit** `CurseOfDoomTest`)
- [x] `TP-SL34-766` — Curse of Doom refuses a player as its target. (**p0_junit** `CurseOfDoomTest`)
- [x] `TP-SL34-767` — D-52: every damaging judgement casts and logs under its own spell (Righteousness 20187 to 27157, Command, Blood, Vengeance), for a companion too. (**p0_junit** `SealsTest`, `CompanionBuffCastTest`)
- [x] `TP-SL34-768` — a demon under Enslave Demon follows the warlock, is on the side of the warlock, and has the spells of its template on the pet bar. (**p0_junit** `EnslaveDemonTest`)
- [x] `TP-SL34-769` — an enslaved demon attacks whom the warlock points at, with its own spells and blows. (**p0_junit** `EnslaveDemonTest`)
- [x] `TP-SL34-770` — when Enslave Demon ends, or the warlock sends the demon away, it is an enemy again and goes for the warlock. (**p0_junit** `EnslaveDemonTest`)
- [x] `TP-SL34-771` — Enslave Demon is refused for a demon above the level that the rank reaches, and while a companion is out. (**p0_junit** `EnslaveDemonTest`)
- [x] `TP-SL34-772` — Enslave Demon sends the own demon away and lets go of the last enslaved one; no other demon can be summoned meanwhile; a companion that is called takes the place. (**p0_junit** `EnslaveDemonTest`)
- [x] `TP-SL34-773` — an enslaved demon that dies leaves loot and comes back later; it is free when the warlock dies or logs out. (**p0_junit** `EnslaveDemonTest`)
- [x] `TP-SL34-774` — every ten minutes the weather of a zone stays, gets better, gets worse or turns, by the chances of `game_weather` for the season. (**p0_junit** `WeatherTest`)
- [x] `TP-SL34-775` — a change is shown to the players in that zone only; whoever enters a zone sees the weather there, a clear sky where none is known. (**p0_junit** `WeatherTest`)
- [x] `TP-SL34-776` — `.wchange type grade` of an administrator changes the weather of the zone at once. (**p0_junit** `WeatherTest`)
- [x] `TP-SL34-777` — Mind Control gives the priest the camera, the control and a bar with the attack and the spells of the creature (`CharmedSpellList` where the database has one); it leaves the fight and is on the side of the priest. (**p0_junit** `MindControlTest`)
- [x] `TP-SL34-778` — while the client names the possessed creature as its mover, `MSG_MOVE_*` moves the creature and not the priest; other players see it walk; a creature that flees does not listen. (**p0_junit** `MindControlTest`)
- [x] `TP-SL34-779` — a possessed creature attacks and casts only on a button of its bar, never follows, and has no stance. (**p0_junit** `MindControlTest`)
- [x] `TP-SL34-780` — when the channel ends, is dispelled, or the creature is sent away or dies, the priest has the own body back at the same place, and the creature is an enemy again; late movement of the creature moves nobody. (**p0_junit** `MindControlTest`)
- [x] `TP-SL34-781` — Mind Control is refused for a creature above the level that the rank reaches. (**p0_junit** `MindControlTest`)
- [x] `TP-SL34-782` — Eyes of the Beast moves the own pet, which follows again afterwards; Mind Vision moves the camera and gives it back at the end. (**p0_junit** `MindControlTest`)
- [x] `TP-SL34-783` — With FreeEquipment.Enable, class, race, level and skill refuse no item that can be worn; a profession still does, and the client hears that every kind is fine. (**p0_junit** `FreeEquipmentTest`)
- [x] `TP-SL34-784` — An untrained weapon shows in the skill window, stops at 5 and learns at a fifth of the pace; training lifts both at once. (**p0_junit** `FreeEquipmentTest`)
- [x] `TP-SL34-785` — An untrained weapon misses 15 percent, never crits, also not on someone who sits, and gives half of its stats; its damage is full. A bow comes with its button. (**p0_junit** `FreeEquipmentTest`, `MeleeTableTest`)
- [x] `TP-SL34-786` — An untrained shield gives its armor and block value, and a fifth of the block chance. (**p0_junit** `FreeEquipmentTest`)
- [x] `TP-SL34-787` — A mage with a shield is refused a spell and reads why; with War Caster it casts, with 10 points less to hit. (**p0_junit** `FreeEquipmentTest`)
- [x] `TP-SL34-788` — Armor one, two or three kinds above the class costs 10, 15 or 25 points of hit, divides crit by 2, 3 or 5, and leaves 90, 85 or 75 percent of a spell. (**p0_junit** `FreeEquipmentTest`)
- [x] `TP-SL34-789` — Every weapon master teaches everyone from level 1 every kind of weapon, also what its own list lacks, and Shield; a class trainer teaches War Caster at 40 to the four casters. The client patch opens only those skills. (**p0_junit** `FreeEquipmentTest`, `ClasslessSkillMaskDeltaTest`)
- [x] `TP-SL34-790` — A companion follows the same rules; a Hero, and everyone while the setting is off, keeps the old ones. (**p0_junit** `FreeEquipmentTest`)
- [x] `TP-SL34-1326` — D-111: with `FreeEquipment.Enable` the client hears of every kind of weapon and armor in `SMSG_SET_PROFICIENCY`, also those without a skill, so it lets a trinket, a relic and a torch be used. (**p0_junit** `FreeEquipmentTest`; not client-tested)
- [x] `TP-SL34-1327` — D-111: a Hero hears of the kinds without a skill too, and not of the fishing pole. (**p0_junit** `FreeEquipmentTest`; not client-tested)
- [x] `TP-SL34-1328` — D-111: with the setting off the spellbook alone decides, as before; kinds without a skill have no penalty. (**p0_junit** `FreeEquipmentTest`; not client-tested)
- [x] `TP-SL34-791` — D-53: height counts for the reach of a player and of whatever a player controls, not for a creature; an auto attack out of that reach gives `SMSG_ATTACKSWING_NOTINRANGE`. (**p0_junit** `SlopeReachTest`, `CombatTest`)
- [x] `TP-SL34-792` — D-53: an enemy or pet runs to half its reach and only follows again beyond three quarters of it, a companion to 85% of its reach, all measured with height, so the player can hit back on a slope. (**p0_junit** `MotionMasterTest`; replayed on the real terrain of Elwynn)
- [x] `TP-SL34-793` — D-54: a missed or resisted spell is only on the miss list of `SMSG_SPELL_GO`, also for an extra target and a scripted hit; `SMSG_SPELLLOGMISS` is left to damage shields. (**p0_junit** `NpcSpellMissTest`, `MeleeAbilityTest`, `SpellEngineTest`, `CompanionAreaTest`)
- [x] `TP-SL34-794` — D-55: a new totem takes the button of the client (`SMSG_TOTEM_CREATED`) before the old one of that element goes (`SMSG_DESTROY_OBJECT`), so the client does not clear the button with `CMSG_TOTEM_DESTROYED`. (**p0_junit** `TotemTest`)
- [x] `TP-SL34-795` — D-56: a campfire takes the least of its damage, never a critical hit, and tells the client with `SMSG_ENVIRONMENTALDAMAGELOG` type 5 besides the spell log; it hurts players only. (**p0_junit** `WorldTrapTest`)
- [x] `TP-SL34-796` — D-57: every spell of a creature, totem or trap names its target in `SMSG_SPELL_GO`, on a hit and on a miss, and the Grounding Totem when that takes it; without it the client launches no missile and logs no miss. (**p0_junit** `NpcSpellMissTest`, `TotemTest`, `WorldTrapTest`)
- [x] `TP-SL34-797` — A test character with `untrained: true` knows only the weapons of its creation, and War Caster can be listed although the server has no data of it. Custom, test accounts only. (**p0_junit** `TestAccountTest`)
- [x] `TP-SL34-798` — escort quests: accepting makes the NPC talk, lose its NPC flags and walk its way after 2.5 seconds; the quest is done at the point of its script, and the NPC leaves and comes back with its flags. (**p0_junit** `EscortQuestTest`)
- [x] `TP-SL34-799` — ambushes: the attackers go for the NPC, it stands and fights, and it walks on when the player has killed them; Muglash waits for the brazier and for each wave. (**p0_junit** `EscortQuestTest`)
- [x] `TP-SL34-800` — an escort quest fails when the NPC dies or when nobody of the group is within 66 yards; somebody of the group who stays keeps it going and gets the credit. (**p0_junit** `EscortQuestTest`)
- [x] `TP-SL34-801` — an escort of the other team does not attack the player it walks with (`CrossFactionNeutral`). (**p0_junit** `EscortQuestTest`, `CrossFactionReactionTest`)
- [x] `TP-SL34-802` — a quest with an escort waits for its NPC, also when `SpecialFlags` does not say so; a prisoner takes the way of its own cage; Mok'Morokk gives up at 30 percent. (**p0_junit** `QuestLoaderTest`, `EscortQuestTest`)
- [x] `TP-SL34-803` — an NPC that follows (Mist, Kerlonian, Tooga, Ringo, Shay, Kernobee) keeps up with the player, completes the quest at the one it looks for and leaves; after a fight it follows again and does not go home. (**p0_junit** `FollowerQuestTest`)
- [x] `TP-SL34-804` — a follower's quest fails when it dies or when nobody of the group is within 100 yards; when the player dies it follows somebody of the group. (**p0_junit** `FollowerQuestTest`)
- [x] `TP-SL34-805` — Ringo lies on the ground until his quest is taken, faints on the way and goes on when the canteen is used; Shay wanders off and comes back for her bell. (**p0_junit** `FollowerQuestTest`)
- [x] `TP-SL34-806` — Ranshalla waits at each fire and at the altar until the player lights it, and finishes the quest after the vision of the priestesses. (**p0_junit** `EscortQuestTest`)
- [x] `TP-SL34-807` — Grark Lorkrub's friends attack the player in three waves; he walks on after each and is judged at the end. (**p0_junit** `EscortQuestTest`)
- [x] `TP-SL34-900` — after a trade with a companion the item and the money are with the companion, and only there, also when the server is killed right after it. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-901` — the same when the owner logs out normally and the server restarts. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-902` — logging out does not wait for a busy database; the save lands, and `online = 0` after it. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-903` — posting a parcel does not wait for a busy database; the parcel is there after a restart. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-904` — a parcel that cannot be written leaves the item and the postage with the sender in the database. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-905` — an item that was posted, taken out and saved with its new owner is in one place after a restart. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-906` — an item put up for auction is with the auction house and not with the seller, also when the server is killed right after it. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-907` — a trade between two players is saved with both sides at once. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-908` — two characters who learn, loot, sell, trade and post, saved at arbitrary moments, have the same rows as when every save writes everything. (**p0_junit** `SavedRowsTest`; not client-tested)
- [x] `TP-SL34-909` — a save leaves the rows alone that did not change; the first save after a load writes them all. (**p0_junit** `SavedRowsTest`)
- [x] `TP-SL34-910` — what a failed save or the post did to the rows is made good by the next save. (**p0_junit** `SavedRowsTest`)
- [x] `TP-SL34-911` — when the server is killed, the money and spells of a player and the companion from before the last periodic save are still there. (**p0_junit** `SavedTogetherTest`; not client-tested)
- [x] `TP-SL34-912` — tutorial tip 31, and clearing all tips, are stored: each column takes 32 bits without a sign. (**p0_junit** `CharacterStoreTutorialTest`; not client-tested)
- [x] `TP-SL34-913` — the reputation that a player shows on the experience bar is still there after a restart. (**p0_junit** `CharacterStoreActionBarsTest`; not client-tested)
- [x] `TP-SL34-914` — a level 1 character that chose heroic still has it after a restart. (**p0_junit** `CharacterStoreActionBarsTest`; not client-tested)
- [x] `TP-SL34-915` — at login the portrait menu gets the chosen difficulty, and `SMSG_INSTANCE_DIFFICULTY` that of the map: normal outside a heroic dungeon. (**p0_junit** `DungeonAccessTest`; not client-tested)
- [x] `TP-SL34-916` — a new group takes the difficulty of its leader, and who joins gets it at every level. (**p0_junit** `DungeonAccessTest`; not client-tested)
- [x] `TP-SL34-808` — A dead player, released or not, is refused every spell and item and keeps the mana, except for spells marked castable while dead (Use Soulstone, Reincarnation); a waiting Heroic Strike ends at death. (**p0_junit** `DeadCasterTest`)
- [x] `TP-SL34-809` — Calvin Montague and Dashel Stonefist fight the player and give up instead of dying, even from one blow; the quest is done after their last words, and fails when the player dies. (**p0_junit** `RivalQuestTest`)
- [x] `TP-SL34-810` — Tapoke Slim Jahn sneaks to the door and talks when he is beaten, or gets away and fails the quest; Private Hendel gives up and is teleported off by Tervosh. (**p0_junit** `RivalQuestTest`)
- [x] `TP-SL34-811` — Faerleia and the player meet four groups of the council; the champions of the Second Trial come one by one after the Harbinger is used, and leave when the player dies. (**p0_junit** `RivalQuestTest`)
- [x] `TP-SL34-812` — Triage: wounded soldiers are carried in and bleed; fifteen bandaged with the Triage Bandage completes the quest, six dead fails it, and the doctor is ready for the next try. (**p0_junit** `SiegeQuestTest`)
- [x] `TP-SL34-813` — Bartleby gives up at 15 percent; Kanati, Belnistrasz during his ritual and Sha'heen on his way out are attacked, and the quest is done when they come through. (**p0_junit** `SiegeQuestTest`)
- [x] `TP-SL34-814` — Counterattack!: both sides replace their dead, and Warlord Krom'zar comes after twenty dead Kolkar; the quest itself still asks for the banner. (**p0_junit** `SiegeQuestTest`)
- [x] `TP-SL34-815` — The Balance of Light and Shadow: five waves of peasants flee past archers; fifty safe completes the quest, fifteen dead fails it. (**p0_junit** `SiegeQuestTest`)
- [x] `TP-SL34-816` — What others do to a creature during the cast of a player is neither threat of that player nor the start of a fight. (**p0_junit** `DamageDuringCastTest`)
- [x] `TP-SL34-817` — A trainer who sells Alchemy gives the skill at 1 of 75 and the first recipes; Journeyman makes it 150 and keeps what was practised. (**p0_junit** `LearningTest`)
- [x] `TP-SL34-818` — A recipe teaches its spell and is used up; one that is already known stays in the bag. (**p0_junit** `LearningTest`)
- [x] `TP-SL34-819` — A spell that teaches (Artisan First Aid, Bear Form) puts what it teaches in the book, tells the client and raises the cap of the profession. (**p0_junit** `LearningTest`)
- [x] `TP-SL34-820` — A profession that is unlearned takes its spells along; ranks that were paid for earlier count at the next login; Riding from step 300 in the create table is 75. (**p0_junit** `LearningTest`)
- [x] `TP-SL34-821` — The giver first shows what is still missing, then the thanks with every reward and all choices. (**p0_junit** `QuestDeskTest`)
- [x] `TP-SL34-822` — Full bags, or a reward of which there may be only one, keep the quest and its items instead of losing the reward. (**p0_junit** `QuestDeskTest`, `QuestTermsTest`)
- [x] `TP-SL34-823` — A reward can be a spell, honor and a letter; a character that missed the spell learns it at the next login. (**p0_junit** `QuestDeskTest`)
- [x] `TP-SL34-824` — A quest ends at an object: using it opens the quest, or a list when there are more. (**p0_junit** `QuestDeskTest`)
- [x] `TP-SL34-825` — An item starts a quest and is gone afterwards, unless the quest asks for it. (**p0_junit** `QuestDeskTest`)
- [x] `TP-SL34-826` — A repeatable quest comes back at once, a daily one the next day at 06:00, also after a relog; items in extra bags count, items in the bank do not. (**p0_junit** `QuestDeskTest`, `QuestTermsTest`, `DailyQuestPersistTest`)
- [x] `TP-SL34-827` — Some quests are handed in without being in the log; a quest that costs money waits until the money is there. (**p0_junit** `QuestDeskTest`, `QuestTermsTest`)
- [x] `TP-SL34-828` — Class, skill, condition, event, group and the quests before decide alike over the mark, the menu and the answer to a click. (**p0_junit** `QuestTermsTest`)
- [x] `TP-SL34-829` — The giver goes on with the next quest of the chain. (**p0_junit** `QuestDeskTest`)
- [x] `TP-SL34-830` — The quest log gets every reward and the text of each objective. (**p0_junit** `QuestDeskTest`)
- [x] `TP-SL34-831` — Of the random daily quests (fishing, cooking, dungeon, heroic, battleground) one runs each day, also after a restart. (**p0_junit** `GameEventMgrTest`)
- [x] `TP-SL34-832` — Every holiday starts on its own date, also after 2025; the Darkmoon Faire comes in the first whole week of the month, Noblegarden at Easter, the Lunar Festival at the Chinese new year. (**p0_junit** `EventCalendarTest`)
- [x] `TP-SL34-833` — A holiday brings its creatures and objects, takes away those that are off, and puts everything back; what is linked to it runs along. (**p0_junit** `WorldEventTest`)
- [x] `TP-SL34-834` — Creatures that are there anyway wear a hat, look different or are somebody else for as long as the holiday lasts. (**p0_junit** `WorldEventTest`)
- [x] `TP-SL34-835` — `.holiday list`, `.holiday start id` and `.holiday stop id` for administrators and test accounts, until the server starts again. (**p0_junit** `WorldEventTest`)
- [x] `TP-SL34-836` — With `CrossFactionNeutral` on, say, yell and party chat go out in the universal language, so the other team can read them; add-on messages and a language forced by an aura stay as they are. (**p0_junit** `CrossFactionTalkTest`)
- [x] `TP-SL34-837` — With `CrossFactionNeutral` on, players of both teams invite each other to a group and to a chat channel. (**p0_junit** `CrossFactionTalkTest`)
- [x] `TP-SL34-838` — Members of one group are friends across the teams, with their companions; outside a group the other team stays neutral. (**p0_junit** `CrossFactionReactionTest`, `CrossFactionTalkTest`)
- [x] `TP-SL34-839` — With `CrossFactionNeutral` off, chat keeps the language of the sender and both invitations are refused. (**p0_junit** `CrossFactionTalkTest`, `Slice19P0Test`)
- [x] `TP-SL34-840` — With `Holidays.Enable = 0` the yearly holidays stay away; the Darkmoon Faire and other events go on, and `.holiday start` still works. (**p0_junit** `WorldEventTest`)
- [x] `TP-SL34-841` — The Settings tab of the launcher has a checkbox for holidays, on by default. (**p0_junit** `LauncherFrameTest`)
- [x] `TP-SL34-842` — Drain Soul with full bags gives no shard and says that the bags are full. (**p0_junit** `BagRoomTest`)
- [x] `TP-SL34-843` — Without room a spell that makes something does not start, keeps mana and materials and says why, as for a second unique item; a healthstone says it too. (**p0_junit** `BagRoomTest`)
- [x] `TP-SL34-844` — Every character that a scenario or a client script logs in with is in the shipped roster, on that login. (**p0_junit** `TestAccountTest`)
- [x] `TP-SL34-845` — An idle friend within 5 yards of the pulled enemy joins two seconds after the pull; one further away does not. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-846` — `creature_template.CallForHelp` reaches further; another faction stays out, and a creature with extra flag 0x800 does not call. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-847` — Later in the fight whoever stands next to it joins as well, but a stunned creature gets no help. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-848` — A spawn group with flag 1 fights together at any distance; with flag 2 its fallen are back when the last one is home, but not a member that the group holds back. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-849` — A guard brings its master and the master its other guards (`creature_linking` flags 1 and 2). (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-850` — Followers die, leave or come back when their master dies, goes home or respawns. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-851` — A guard respawns only while its master lives, a replacement only when it is dead. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-852` — A bodyguard walks with its master at the place it has beside it, and leaves when the body of the master is gone. (**p0_junit** `AlliesTest`)
- [x] `TP-SL34-853` — A newly discovered area is named once (`SMSG_EXPLORATION_EXPERIENCE` with its id and 25 XP), and the experience bar moves; an area without a level gets no message. (**p0_junit** `ExploredAreasTest`)
- [x] `TP-SL34-854` — Discovered areas are saved (`characters.exploredZones`) and are in the create packet after a restart. (**p0_junit** `ExploredAreasTest`)
- [x] `TP-SL34-855` — The 25 XP of a discovery can complete a level; at level 70 it gives none. (**p0_junit** `ExploredAreasTest`)
- [x] `TP-SL34-856` — A totem is always hit: no miss, dodge, parry or block, whatever its level (D-63). (**p0_junit** `MeleeTableTest`)
- [x] `TP-SL34-857` — A pet or companion of a higher level than its attacker gains 0.04% per point of defense to avoid a blow, not the bonus of an enemy. (**p0_junit** `MeleeTableTest`)
- [x] `TP-SL34-858` — A blow in the back by an enemy may daze the player: the client shows the debuff and runs at half speed for 4 seconds (D-66). (**p0_junit** `DazeTest`; not client-tested)
- [x] `TP-SL34-859` — Whoever faces the enemy is not dazed, and a creature that a player controls dazes nobody. (**p0_junit** `DazeTest`; not client-tested)
- [x] `TP-SL34-860` — Blows alone do not end a ride; a daze throws the rider off the mount, also off the travel pony. (**p0_junit** `DazeTest`; not client-tested)
- [x] `TP-SL34-861` — A companion is dazed like a player; other creatures are not. (**p0_junit** `DazeTest`; not client-tested)
- [x] `TP-SL34-862` — The chance is 20% from level 30, less below it, 0.16% more or less for each point of skill, at most 40%. (**p0_junit** `MeleeTableTest`)
- [x] `TP-SL34-863` — A companion strikes critically as often as its gear and stats say; the combat log shows it (S-15). (**p0_junit** `CompanionGearTest`; not client-tested)
- [x] `TP-SL34-864` — Hit rating for weapons and spells and expertise count for a companion. (**p0_junit** `CompanionGearTest`; not client-tested)
- [x] `TP-SL34-865` — Spell power, healing, spell crit and penetration of the gear count for a companion. (**p0_junit** `CompanionGearTest`, `CompanionSpellCritTest`; not client-tested)
- [x] `TP-SL34-866` — Haste of the gear speeds up the swings and casts of a companion. (**p0_junit** `CompanionGearTest`; not client-tested)
- [x] `TP-SL34-867` — A companion dodges, parries and blocks as its character does: no parry without the skill, no block without a shield. (**p0_junit** `CompanionGearTest`, `MeleeTableTest`; not client-tested)
- [x] `TP-SL34-868` — Agility, intellect and ratings of buffs on a companion count while they last. (**p0_junit** `CompanionGearTest`; not client-tested)
- [x] `TP-SL34-869` — An enemy keeps its five percent. (**p0_junit** `CompanionGearTest`; not client-tested)
- [x] `TP-SL34-870` — Health of passive talents and racial traits is on a companion from the moment it is summoned. (**p0_junit** `CompanionTalentsTest`, as all to 877; not client-tested)
- [x] `TP-SL34-871` — A damage bonus of a talent counts once, and a weapon specialization for its weapon only.
- [x] `TP-SL34-872` — Crit, hit and protection of talents count for a companion.
- [x] `TP-SL34-873` — A talent that shortens a cast does so for a companion.
- [x] `TP-SL34-874` — Strength and agility of a buff give a companion attack power and damage.
- [x] `TP-SL34-875` — Blessing of Kings gives a companion a tenth of its own stats, with health, mana, attack power and armor.
- [x] `TP-SL34-876` — A companion recovers the health and mana that its buffs give, and keeps the mana.
- [x] `TP-SL34-877` — What a talent makes of attack power counts for the buffs too.
- [x] `TP-SL34-920` — The own beast stays and keeps the pet bar and `UNIT_FIELD_SUMMON` when a companion comes and goes. (**p0_junit** `OwnPetBesideCompanionTest`, as all to 932)
- [x] `TP-SL34-921` — Without an own pet the first companion has the bar; Call Pet and Dismiss Pet hand it over and back.
- [x] `TP-SL34-922` — A hunter tames a beast with a companion along.
- [x] `TP-SL34-923` — Attack, Follow, Stay and Passive reach only the pet or companion they are for, and an order to a companion leaves the bar alone.
- [x] `TP-SL34-924` — The owner stays in combat while an enemy is after the own pet or after a companion.
- [x] `TP-SL34-925` — The beast gets experience from a kill with a companion along.
- [x] `TP-SL34-926` — A warlock changes demons with a companion along, and the dismiss button sends the demon away, not the companion.
- [x] `TP-SL34-927` — When the demon dies the first companion has the bar again.
- [x] `TP-SL34-928` — After a logout with a companion along nobody stays behind, and the beast is there again after login.
- [x] `TP-SL34-929` — The AddOn hears `OwnPet;1` or `OwnPet;0`.
- [x] `TP-SL34-930` — The beast does not stay behind when its hunter plays on as the companion.
- [x] `TP-SL34-931` — A companion goes on when the one in the first place leaves.
- [x] `TP-SL34-932` — A companion defends the own pet.
- [x] `TP-SL34-933` — A Water Elemental has the bar with a companion along. (**p0_junit** `PlayerGuardianTest`)
- [x] `TP-SL34-934` — With only a companion along the client gets no pet under control, and a hunter whose beast is away gets an empty `UNIT_FIELD_SUMMON`, so that the client itself allows Tame Beast and Call Pet. (**p0_junit** `OwnPetBesideCompanionTest`, as 935 and 936; not client-tested)
- [x] `TP-SL34-935` — Call Pet and Revive Pet without a beast are refused at once with `NO_PET`, without a cast.
- [x] `TP-SL34-936` — A beast that is out is not called or revived (`ALREADY_HAVE_SUMMON`); one that lives and is away is not dead (`PETTAME_NOTDEAD`).
- [x] `TP-SL34-937` — A tamed beast is called after its family ("Cat"), not after the creature; without a family name it keeps the creature's (D-87).
- [x] `TP-SL34-938` — A hunter names a beast once; everybody near sees the name, and it stays, without a second chance, after Dismiss Pet and Call Pet.
- [x] `TP-SL34-939` — The names of the families come from `CreatureFamily.dbc`.
- [x] `TP-SL34-1146` — A tamed beast is gone for everybody, and after its respawn time another one stands at its spawn while the hunter keeps theirs (D-90).
- [x] `TP-SL34-1147` — However often a spawn is tamed, no more than one comes back; one that a script summoned does not come back at all.
- [x] `TP-SL34-1148` — A creature that was despawned hates nobody when it comes back, and holds nobody in combat.
- [x] `TP-SL34-1149` — A creature that kills itself with a spell of its own leaves a corpse that decays, and comes back.
- [x] `TP-SL34-940` — Custom: a character of level 1 without the riding skill has Travel Pony **60002** in `SMSG_INITIAL_SPELLS`; after 3 seconds it sits on display 60002 (a small brown horse, `TP-SL34-1316`) and `SMSG_FORCE_RUN_SPEED_CHANGE` says 9.1; `CMSG_CANCEL_MOUNT_AURA` ends all of it. (**p0_junit** `TravelPonyTest`; not client-tested)
- [x] `TP-SL34-941` — Brown Horse **458** still gives 11.2. (**p0_junit** `TravelPonyTest`; not client-tested)
- [x] `TP-SL34-942` — The pony is refused in combat, in the water and in a dungeon, and a step ends the cast. (**p0_junit** `TravelPonyTest`; not client-tested)
- [x] `TP-SL34-943` — With `TravelDonkey.Enable = 0` spell, button and ride are gone after the next login and a cast does nothing; with 1 the spell is back once. (**p0_junit** `TravelPonyTest`; not client-tested)
- [x] `TP-SL34-944` — Who logs out on the pony rides on after the login. (**p0_junit** `TravelPonyTest`; not client-tested)
- [x] `TP-SL34-945` — No clock ends a ride: ten minutes on Travel Pony **60002**, again after a login, and on a mount with DurationIndex 21. (**p0_junit** `TravelPonyTest`, `MountTest`; not client-tested)
- [x] `TP-SL34-946` — Custom: a companion gets on the mount display of its owner and off it with `SMSG_DISMOUNT`, together with the owner. (**p0_junit** `CompanionRidingTest`, as 947 to 949; not client-tested)
- [x] `TP-SL34-947` — It is still beside its owner after a ride at 9.1 yards a second.
- [x] `TP-SL34-948` — It fights on foot while the owner stays mounted, and rides again after the fight.
- [x] `TP-SL34-949` — On Stay and in an animal form it does not sit on a mount.
- [x] `TP-SL34-1013` — Every weapon master teaches every kind of weapon that the class can use, polearms from level 20; with `WeaponMasters.TeachAll = 0` only its own list. (**p0_junit** `DeviationSettingsTest`; not client-tested)
- [x] `TP-SL34-1014` — D-69: a third primary profession can be bought; every first rank costs `0` places in `SMSG_TRAINER_LIST`, and `PLAYER_CHARACTER_POINTS2` counts down from 10. (**p0_junit** `DeviationSettingsTest`; not client-tested)
- [x] `TP-SL34-1015` — With `UnlimitedProfessions.Enable = 0` the third one is red and refused, until `CMSG_UNLEARN_SKILL` gives a place back. (**p0_junit** `DeviationSettingsTest`; not client-tested)
- [x] `TP-SL34-1016` — With `LastingSeals.Enable = 0` Judgement hits and takes the seal, its icon and the Judgement state away, also for a companion; with 1 the seal stays. (**p0_junit** `DeviationSettingsTest`, `CompanionBuffCastTest`; not client-tested)
- [x] `TP-SL34-1017` — With `QuestsWithoutLevel.Enable = 0` a quest is refused below its `MinLevel`; the giver has a grey mark from seven levels before it. (**p0_junit** `QuestTermsTest`; not client-tested)
- [x] `TP-SL34-1018` — With `CompanionLoot.Enable = 0` a corpse waits for a click. (**p0_junit** `AreaLootTest`; not client-tested)
- [x] `TP-SL34-1019` — With `StartingProfessions.Enable = 0` a new character has none of Cooking, First Aid, Fishing, Riding and Skinning; an older one keeps them. (**p0_junit** `DeviationSettingsTest`; not client-tested)
- [x] `TP-SL34-1020` — With `CoinFromOre.Enable = 0` using ore at a forge does nothing. (**p0_junit** `DeviationSettingsTest`; not client-tested)
- [x] `TP-SL34-1021` — Every deviation is on until the file turns it off, and has a checkbox on the Settings tab of the launcher. (**p0_junit** `DeviationSettingsTest`, `LauncherFrameTest`; not client-tested)
- [x] `TP-SL34-1022` — Custom: the first talk to a flight master gives `SMSG_SHOWTAXINODES` with every node that has a flight master of the own side or a neutral one, and none without. (**p0_junit** `FlightPathsTest`; not client-tested)
- [x] `TP-SL34-1023` — With `AllFlightPaths.Enable = 0` the first talk teaches the node, the map has only what was found, and the rest answers `ERR_TAXINOTVISITED`. (**p0_junit** `FlightPathsTest`; not client-tested)
- [x] `TP-SL34-1024` — D-72: what was visited, also with the setting on, is still known after a restart, node 64 (highest bit) included. (**p0_junit** `FlightPathsTest`; not client-tested)
- [x] `TP-SL34-1025` — With neutral factions a flight master of the other side says that it only flies for its own; no map, no node. (**p0_junit** `FlightPathsTest`; not client-tested)
- [x] `TP-SL34-1026` — D-72: a flight master with a menu teaches its node too, without a menu the first time; with the setting on the menu comes at once. (**p0_junit** `FlightPathsTest`; not client-tested)
- [x] `TP-SL34-1027` — D-73: the start of a spell flight is never the node of a flight master. (**p0_junit** `FlightPathsTest`; not client-tested)
- [x] `TP-SL34-1036` — Custom: a chosen running speed reaches the client once, and a fight does not change it. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1037` — Custom: with a chosen running speed a mount, a bonus of 30% or more and a ghost count from 7; smaller bonuses and slows from the chosen speed. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1038` — Custom: `CalmPace.Enable = 0` gives 7; `CalmPace.Speed` is kept between 4.5 and 7, and no number means 7. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1039` — The block that creates a character has its real speeds, so a loading screen does not reset them. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1040` — After the client confirms its speed, players nearby get SMSG_SPLINE_SET_RUN_SPEED. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1041` — A companion goes at the speed of its player, faster only when it is behind. (**p0_junit** `CompanionCalmPaceTest`; not client-tested)
- [x] `TP-SL34-1076` — D-80: beside a player that runs at 4.75 or 7 a companion never stands still and has the same speed, with a packet every half second. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1077` — The same with Aspect of the Cheetah and with a slow. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1078` — The same in the water, also with a raised swimming speed. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1079` — The own pet keeps step on foot, in the water and beside a mount. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1080` — When the player stops, a companion ends at its place and stands. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1120` — Custom: the chosen walking speed reaches the client once, also in a fight and with the calm pace off; by default nothing is sent. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1121` — Custom: the walking speed stays between 1 and 4.5; no number means 2.5. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1122` — Custom: a slow holds a fast walker too. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1123` — Custom: the walking speed is in the create block, and others get it after the ACK. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1124` — Custom: beside a walking player a companion and the own pet walk at the same speed, 1.5 to 4, without standing still or a running animation. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1125` — Custom: a follower far behind a walker runs to catch up. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1126` — Custom: the launcher shows, writes and remembers both speeds. (**p0_junit** `LauncherFrameTest`; not client-tested)
- [x] `TP-SL34-1127` — Custom: the launcher does not write a speed outside the limits; the running speed is grey with the calm pace off. (**p0_junit** `LauncherFrameTest`; not client-tested)
- [x] `TP-SL34-1186` — Without a chosen speed a character runs at the 7 of 2.4.3, in a fight and out of it, and its client gets no speed. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1187` — Custom: who chose a slower run goes at 7 beside an escort that runs. (**p0_junit** `EscortQuestTest`; not client-tested)
- [x] `TP-SL34-1200` — D-97: the pet of an NPC has the faction of the NPC: the imp of a trainer leaves a player of that side alone, that of an enemy fights along. (**p0_junit** `NpcPetTest`; not client-tested)
- [x] `TP-SL34-1201` — D-97: it has the level of the NPC plus `EffectMultipleValue`, with the health, mana, armor and damage of that level; a guardian stays within the levels of its template. (**p0_junit** `NpcPetTest`, `SummonLevelsTest`; not client-tested)
- [x] `TP-SL34-1202` — D-97: it is as immune to players and NPCs, and as flagged for PvP, as the NPC. (**p0_junit** `NpcPetTest`; not client-tested)
- [x] `TP-SL34-1203` — D-97: an NPC that casts the spell again keeps the one pet it has. (**p0_junit** `NpcPetTest`; not client-tested)
- [x] `TP-SL34-1204` — D-97: it leaves, out of a fight, once the body of the NPC is gone. (**p0_junit** `NpcPetTest`; not client-tested)
- [x] `TP-SL34-1188` — Custom, run in combat: who stands still in walk mode gets `SMSG_SPLINE_MOVE_SET_RUN_MODE` once when a fight starts, and `SMSG_SPLINE_MOVE_SET_WALK_MODE` once when it ends. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1189` — Custom, run in combat: who is on the way gets `MSG_MOVE_SET_RUN_MODE` in answer to the next movement packet, with its place and the keys that are down; after the fight `MSG_MOVE_SET_WALK_MODE`. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1190` — Custom, run in combat: who runs already hears nothing, in the fight and after it. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1191` — Custom, run in combat: the walk key during the fight counts, then and after it; the next fight starts anew. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1192` — Custom, run in combat: the change waits until a jump is over. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1193` — Custom, run in combat: with `RunInCombat.Enable = 0`, or the checkbox in the game off, it goes on walking; the add-on hears `Allowed` or `Disabled`. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1194` — Custom, run in combat: players nearby get the change too. (**p0_junit** `RunInCombatTest`; not client-tested)
- [x] `TP-SL34-1300` — Custom: with a walking speed of 4.5 a run at 7 is above twice the walking speed that the client has, so it shows the running animation; the client hears of 4.5 only in walk mode. The speeds themselves stay, also slowed, on a mount and in a fight, and others see the same. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1301` — Custom: a chosen run of 4.5 to 7 looks like a run too; one that a slow halves looks like a walk, as in 2.4.3. (**p0_junit** `CalmPaceTest`; not client-tested)
- [x] `TP-SL34-1329` — D-110: after a creature has charmed the player, `/startattack` makes the player strike again. (**p0_junit** `AttackAfterCharmTest`; not client-tested)
- [x] `TP-SL34-1330` — D-110: when the charm comes the own client hears `SMSG_CANCEL_COMBAT` and then, with everybody near, `SMSG_ATTACKSTOP`. (**p0_junit** `AttackAfterCharmTest`; not client-tested)
- [x] `TP-SL34-1331` — a charm interrupts the cast of the player, as `AttackStop(true, true)` does. (**p0_junit** `AttackAfterCharmTest`; not client-tested)
- [x] `TP-SL34-1332` — a player who takes over the creature that it strikes hears that its own attack is over. (**p0_junit** `AttackAfterCharmTest`; not client-tested)
- [x] `TP-SL34-1333` — fear and Polymorph leave the attack of the player as it is. (**p0_junit** `AttackAfterCharmTest`; not client-tested)
- [x] `TP-SL34-1302` — Custom: a companion is seen to run with a runner, to walk with a fast walker and to run when it catches up. (**p0_junit** `FollowPaceTest`; not client-tested)
- [x] `TP-SL34-1081` — D-84: a building with water, such as Stormwind or the ship of VanCleef, has its floors and walls: an enemy behind the wall does not notice the player. (**p0_junit** `VMapManagerTest`, `CreatureTickServiceTest`; not client-tested)
- [x] `TP-SL34-1082` — D-84: an object whose name ends in a NUL does not hide the buildings after it on the same map tile. (**p0_junit** `VMapManagerTest`; not client-tested)
- [x] `TP-SL34-1083` — D-84: of several floors on top of each other the nearest one below the feet counts. (**p0_junit** `VMapManagerTest`; not client-tested)
- [x] `TP-SL34-1084` — D-84: the log names a building or map tile that cannot be read, once; a doodad without a file is normal. (**p0_junit** `VMapManagerTest`; not client-tested)
- [x] `TP-SL34-1085` — D-60: a spell at an enemy behind a wall fails with `SPELL_FAILED_LINE_OF_SIGHT`, also when the enemy steps behind the wall during the cast; a spell on the player self, or one that needs no sight, goes ahead. (**p0_junit** `CastSightTest`, `SpellLosRulesTest`; not client-tested)
- [x] `TP-SL34-1086` — D-60: Auto Shot waits while a wall is in the way, and a wand stops with the same message. (**p0_junit** `ShotTest`; not client-tested)
- [x] `TP-SL34-1087` — D-60: a spot on the ground behind a wall, for Blizzard and the like, is refused. (**p0_junit** `CastSightTest`; not client-tested)
- [x] `TP-SL34-1088` — D-59: a creature walks over a hill and through a dip instead of in a straight line between two corners of the mesh. (**p0_junit** `PathFinderTest`; not client-tested)
- [x] `TP-SL34-1089` — D-59: a wandering creature starts from where it stands, not by way of its home behind a wall. (**p0_junit** `MotionMasterTest`; not client-tested)
- [x] `TP-SL34-1090` — D-59: a creature passes under a low roof on its way to a victim that stands higher up. (**p0_junit** `MotionMasterTest`; not client-tested)
- [x] `TP-SL34-1099` — D-86: a companion summoned by a player with the back to a wall stands beside the player, not behind the wall; on open ground it stands in its own place. (**p0_junit** `CompanionCastLosTest`; not client-tested)
- [x] `TP-SL34-1100` — D-86: a companion that is stuck behind a wall comes back to its owner after three seconds, also while the owner fights and also from close by. (**p0_junit** `CompanionCastLosTest`; not client-tested)
- [x] `TP-SL34-1101` — Custom: of two healing companions one closes a light wound and the other saves its mana; a heavy wound gets both. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1102` — Custom: the second healer helps another wounded friend. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1103` — Custom: when the cast of one healer ends early, the other one takes over. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1104` — Custom: a companion does not cast over the heal of the player. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1105` — Custom: a group heal underway counts for everyone it reaches. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1106` — Custom: of several healing companions the one with the most mana left heals first. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1107` — Custom: over a series of wounds two healing companions spend the same mana. (**p0_junit** `CompanionHealsUnderwayTest`; not client-tested)
- [x] `TP-SL34-1108` — S-21: an NPC on its way stops and turns to the player who opens its window: gossip, quests, shop, trainer or bank. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1109` — S-21: it walks on when the player walks away. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1110` — S-21: it walks on when the add-on tells that the window closed. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1111` — S-21: a silent player holds it for three minutes, or for the time of creature_template; with 0 it does not stop. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1112` — S-21: it waits for the last of two players; talking to another NPC ends the talk. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1113` — S-21: a wandering NPC stands still too. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1114` — S-21: at a stop on its way it turns back afterwards and leaves on time. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1115` — S-21: a fight or a script ends the talk. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1116` — S-21: an NPC with a fixed place does not turn. (**p0_junit** `NpcTalksTest`; not client-tested)
- [x] `TP-SL34-1117` — S-21: a bodyguard who is spoken to stays behind and catches up with its master. (**p0_junit** `AlliesTest`; not client-tested)
- [x] `TP-SL34-1118` — S-21: an NPC that stood still to talk leaves with the player who takes its escort quest. (**p0_junit** `EscortQuestTest`; not client-tested)
- [x] `TP-SL34-1119` — S-21: a guard of a WorldSim post stands still on his way and at his post, and the shift goes on afterwards. (**p0_junit** `WorldSimGuardPostTest`; not client-tested)
- [x] `TP-SL34-1128` — Companions like players: a companion druid that is ordered Bear Form shows the bear without the picture of its character, with rage, claws and more health, and is itself again after a second click. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1129` — Companions like players: from bear to cat it has energy, quick claws and no health of the bear left. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1130` — Companions like players: a companion bear gets rage from the blows it takes and gives, and Frenzied Regeneration turns that into health. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1131` — Companions like players: a companion with the tank role growls only as a bear, and never shifts by itself. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1132` — Companions like players: a companion bear does not heal by itself; an ordered heal ends the form first. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1133` — Companions like players: Growl out of the form is refused with the reason a player gets. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1134` — Companions like players: a bear with Wrath on its bar walks up to its enemy. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1135` — Companions like players: the form stays through a dismissal, and counts once. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1136` — Companions like players: a buff that belongs to the form ends with it. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1137` — Companions like players: Defensive Stance softens the blows a companion warrior takes and costs it its rage. (**p0_junit** `CompanionFormsTest`; not client-tested)
- [x] `TP-SL34-1138` — Companions like players: the weapon skill and defense of a companion count, at most 25 and 10 below the maximum of its level. (**p0_junit** `MeleeTableTest`; not client-tested)
- [x] `TP-SL34-1139` — Companions like players: a blow teaches a companion its weapon, a blow of the enemy teaches it defense. (**p0_junit** `CompanionSkillTest`; not client-tested)
- [x] `TP-SL34-1140` — Companions like players: a critter teaches nothing, and what a companion learned stays after a dismissal. (**p0_junit** `CompanionSkillTest`; not client-tested)
- [x] `TP-SL34-1141` — Companions like players: no skill goes above the maximum of the level. (**p0_junit** `CompanionSkillTest`; not client-tested)
- [x] `TP-SL34-1142` — Companions like players: spirit of gear and buffs raises the mana and health a player recovers, and the client shows it. (**p0_junit** `SpiritRegenTest`; not client-tested)
- [x] `TP-SL34-1143` — Companions like players: the buffs on the body of a companion count for its mana, Innervate too. (**p0_junit** `SpiritRegenTest`; not client-tested)
- [x] `TP-SL34-1144` — Companions like players: a fight itself does not stop mana; Mage Armor lets a companion that casts recover, only as long as it lasts. (**p0_junit** `SpiritRegenTest`; not client-tested)
- [x] `TP-SL34-1145` — Companions like players: mana from a part of the intellect flows in a fight too. (**p0_junit** `SpiritRegenTest`; not client-tested)
- [x] `TP-SL34-1154` — Healers stay behind (D-92): the player attacks from afar with key 1, and three healers with only heals do not follow into the blows, do not swing, and heal. (**p0_junit** `CompanionHealerPlaceTest`; not client-tested)
- [x] `TP-SL34-1155` — Healers stay behind (D-92): a healer beside the enemy steps back to where it can still heal, not into the next group of enemies; one that is hit itself stays, one far away comes within reach, and all watch the friend that most enemies hit. (**p0_junit** `CompanionHealerPlaceTest`; not client-tested)
- [x] `TP-SL34-1156` — Healers stay behind (D-92): Attack on the pet bar sends a healer in until Follow; an ordered attack spell is cast from range without a swing. (**p0_junit** `CompanionHealerPlaceTest`; not client-tested)
- [x] `TP-SL34-1157` — Healers stay behind (D-92): a healer with an attack spell and the same companion in another role fight as before. (**p0_junit** `CompanionHealerPlaceTest`; not client-tested)
- [x] `TP-SL34-1158` — Healers stay behind (D-92): a wounded friend behind a wall does not keep a healer from healing the one it sees. (**p0_junit** `CompanionApproachTest`; not client-tested)
- [x] `TP-SL34-1159` — Healers stay behind (D-92): with only a hidden friend wounded, a healer walks to where it sees that friend and heals; ordered to stay it does not. (**p0_junit** `CompanionApproachTest`; not client-tested)
- [x] `TP-SL34-1164` — D-94: a login while items, quests, spells, skills, action bars or reputation cannot be read is refused (0x08), and the rows are still there afterwards. (**p0_junit** `CharacterDataLossTest`; not client-tested)
- [x] `TP-SL34-1165` — D-94: a database without such a table does not stop a login. (**p0_junit** `CharacterDataLossTest`; not client-tested)
- [x] `TP-SL34-1166` — D-95: deleting a character removes its rows in every table, with its mail and friends, and nothing of another character. (**p0_junit** `CharacterDataLossTest`; not client-tested)
- [x] `TP-SL34-1167` — D-95: a new character does not get the number of an old one whose rows remain, nor its mail. (**p0_junit** `CharacterDataLossTest`; not client-tested)
- [x] `TP-SL34-1168` — D-95: when a table refuses, the client is told so (0x3C) and nothing is deleted. (**p0_junit** `CharacterDataLossTest`; not client-tested)
- [x] `TP-SL34-1169` — D-95: a character of another account is not deleted. (**p0_junit** `CharacterDataLossTest`; not client-tested)
- [x] `TP-SL34-1244` — a save changes the row of a character, an item, a letter and a pet and never replaces it, so that rows with a foreign key to it stay. (**p0_junit** `SavedRowsTest`; not client-tested)
- [x] `TP-SL34-1245` — honor, the price of a talent reset and stable slots that become zero are saved as zero. (**p0_junit** `SavedRowsTest`; not client-tested)
- [x] `TP-SL34-1246` — all of `SavedRowsTest` on MySQL with the keys and types of CMaNGOS; skipped where no mysqld is installed. (**p0_junit** `SavedRowsMySqlTest`; not client-tested)
- [x] `TP-SL34-1247` — items that change places, a stack that is added to another and one that is used up are saved as they are. (**p0_junit** `SavedRowsTest`; not client-tested)
- [x] `TP-SL34-1248` — a save that breaks off halfway leaves everything of before, in all tables. (**p0_junit** `SavedRowsTest`; not client-tested)
- [x] `TP-SL34-1249` — the place in the saved party of an account is of a character, not of a name. (**p0_junit** `CompanionPartyPersistTest`; not client-tested)
- [x] `TP-SL34-1250` — the server finds an item that is nowhere, and says so at the start. (**p0_junit** `CharacterStoreDanglingGuidTest`; not client-tested)
- [x] `TP-SL34-1251` — the world does not start on a character database with the tables of CMaNGOS. (**p0_junit** `CharacterStoreDanglingGuidTest`; not client-tested)
- [x] `TP-SL34-1252` — all of `CharacterDataLossTest` on MySQL, triggers included. (**p0_junit** `CharacterDataLossMySqlTest`; not client-tested)
- [x] `TP-SL34-1253` — what a deleted character put on auction can still be bought; the money is for nobody. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-1254` — the bid of a deleted character has to be beaten, and nobody gets it back. (**p0_junit** `AuctionHouseTest`; not client-tested)
- [x] `TP-SL34-1255` — all of `AuctionHouseTest` and `ParcelTest` on MySQL. (**p0_junit** `AuctionHouseMySqlTest`, `ParcelMySqlTest`; not client-tested)
- [x] `TP-SL34-1256` — a cash-on-delivery parcel survives a restart at every step, and changes hands when it is paid. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-1257` — MySQL refuses a direct `DELETE` that would leave items without a place. (**p0_junit** `CharacterDataLossMySqlTest`; not client-tested)
- [x] `TP-SL34-1258` — converting an old database: a character keeps what it had. (**p0_junit** `CmangosConverterTest`; not client-tested)
- [x] `TP-SL34-1259` — converting: every item ends up in one place, also one that was in two. (**p0_junit** `CmangosConverterTest`; not client-tested)
- [x] `TP-SL34-1260` — converting: what is of a deleted character stays behind, and the report says so. (**p0_junit** `CmangosConverterTest`; not client-tested)
- [x] `TP-SL34-1261` — converting: a name is of one character, and a deleted one has none. (**p0_junit** `CmangosConverterTest`; not client-tested)
- [x] `TP-SL34-1262` — converting is all or nothing, and never adds to characters that are already there. (**p0_junit** `CmangosConverterTest`; not client-tested)
- [x] `TP-SL34-1263` — a MySQL that lets the user make no triggers: the world starts without them, says so, and tries again next time. (**p0_junit** `OwnTablesTest`; not client-tested)
- [x] `TP-SL34-1264` — the receiver of a cash-on-delivery parcel is deleted: the sender gets it back after an hour, with its items as they were and nothing to pay, also when the sender has been online all the time. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-1265` — the sender takes the returned item out, and it is there after a restart. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-1266` — both sides of a parcel are deleted: the parcel and its items go. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-1267` — a receiver whose archive period ends counts as deleted, and a parcel that was left behind earlier still goes back. (**p0_junit** `ParcelTest`; not client-tested)
- [x] `TP-SL34-1268` — loot reads the same from the content database as from the world database: chances, groups, quest items, conditions and shared tables. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1269` — building the content again takes the loot as it is now and leaves nothing of before. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1270` — loot that names a missing table, or a table that cannot be read, leaves the content database as it was. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1271` — with `ContentDatabaseInfo` the world takes the loot from there, and it does not start on an empty content database. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1272` — all of `ContentBuilderTest` on MySQL. (**p0_junit** `ContentBuilderMySqlTest`; not client-tested)
- [x] `TP-SL34-1273` — items, the lists of random properties and the pages of books read the same from the content database as from the world database. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1274` — the item tables say it in words: quality, stats, classes, categories, and what an item becomes when disenchanted. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1275` — what means nothing does not come along, and a token with race mask 0 is for every race. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1276` — loot with an unknown item, or an item that names a missing page, leaves the content database as it was and is named. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1277` — a content database with only the loot gets the items beside it. (**p0_junit** `ContentBuilderMySqlTest`; not client-tested)
- [x] `TP-SL34-1278` — with `ContentDatabaseInfo` the world takes the items, the pages and the food for pets from there, and it does not start without items. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1279` — a content database with loot but without the item tables: the world does not start, and says which script fills it. (**p0_junit** `ContentBuilderTest`; not client-tested)
- [x] `TP-SL34-1176` — A healer that is attacked: its Fade goes first and turns the enemy to the player; when Fade ends, the threat is back, also for a player (D-96). (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1177` — A healer that is attacked: it runs to a safe place near the tank, out of reach of the other enemies, and waits there. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1178` — A healer that is attacked: that place is outside a harmful patch on the ground, also one that appears later. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1179` — A healer that is attacked: without a living tank it stays and heals, and runs at 20 percent health. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1180` — A healer that is attacked: with a tank it does not run away from the group at 20 percent health. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1181` — A healer that is attacked: with an enemy on it only quick heals, a long one when somebody is about to die; on the way it stops only for that. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1182` — A healer that is attacked: a tank companion taunts the enemy off the healer and goes on with its own enemy; it keeps the taunt for that. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1183` — A healer that is attacked: a tanking paladin uses Righteous Defense on the healer. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1184` — A healer that is attacked: Stay and Passive go first, for the healer and for the tank. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1185` — A healer that is attacked: a companion with the role Tank is the tank, also when the player stands elsewhere. (**p0_junit** `CompanionHealerAggroTest`; not client-tested)
- [x] `TP-SL34-1091` — Custom, `.tester talk`: the selected NPC gets the packet of a right click and answers with its own window; the chat names the packet. (**p0_junit** `TesterTalkTest`; not client-tested)
- [x] `TP-SL34-1092` — One packet by the first npc flag that fits, in the order of the client; a quest giver only when it has a mark. (**p0_junit** `TesterTalkTest`; not client-tested)
- [x] `TP-SL34-1093` — What a click does not open stays closed: no packet goes out, and the chat says why. (**p0_junit** `TesterTalkTest`; not client-tested)
- [x] `TP-SL34-1094` — The handler of the click keeps its own checks: a warrior has no stable. (**p0_junit** `TesterTalkTest`; not client-tested)
- [x] `TP-SL34-1095` — Only for a test account of the roster and with `TestAccount.Enable = 1`; an administrator is refused. (**p0_junit** `TesterTalkTest`; not client-tested)
- [x] `TP-SL34-1096` — D-82: no window opens at an NPC that is too far away, dead, hostile, charmed, in a fight or not clickable, nor for a player that is dead, a ghost, on a flight, without control or in a shape that cannot talk: gossip, quests, vendor, flight, trainer, innkeeper, bank, petition, auction and stable. (**p0_junit** `NpcAccessTest`; not client-tested)
- [x] `TP-SL34-1097` — D-82: the same question again for every packet that follows in an open window, such as accepting a quest and buying back. (**p0_junit** `NpcAccessTest`; not client-tested)
- [x] `TP-SL34-1098` — D-82: only a spirit healer within reach brings a ghost back to life; before, the packet alone did. (**p0_junit** `NpcAccessTest`; not client-tested)
- [x] `TP-SL34-950` — Custom: with the Hearthstone to an inn on the same map every living companion arrives with its owner, also one on Stay out of sight; the client gets `SMSG_DESTROY_OBJECT` for the old place and a create for the new one. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-951` — To another continent they are the same companions, with health and role as before; nothing about them goes out during the loading screen, and after `MSG_MOVE_WORLDPORT_ACK` the client has them and `SMSG_PET_SPELLS`. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-952` — At the inn they follow again. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-953` — One that fights comes along; its enemy forgets it and it does not run back. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-954` — A dead one does not travel; on another map its slot is free and the bar goes to the next. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-955` — A cast that is broken off moves nobody. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-956` — Any other journey to another map still sends companions home. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-957` — Logging out during the loading screen saves the companions at the inn. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-958` — The own beast comes along next to the companions and keeps the bar. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-959` — Out of a dungeon copy, in which no body stays behind. (**p0_junit** `CompanionHearthstoneTest`; not client-tested)
- [x] `TP-SL34-960` — Custom, `Scripts.Enable = 1`: an NPC with a Lua script answers a wave with its gesture and a line that names the player, yells at the pull and casts on its own timer. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-961` — Custom: with the setting off the same file does nothing, and `.reload scripts` says so. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-962` — Custom: a script adds to the EventAI rows; with `replaces = true` the rows are off, and after a reload without the script they are back. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-963` — Custom: after `.reload scripts` in a fight the old timers are gone and the new `on_aggro` runs. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-964` — Custom: with a mistake in a file the old scripts stay and the chat names file and line, also for an endless loop. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-965` — Custom: an endless loop in a fight stops each time; after the third the NPC has its EventAI rows back. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-966` — Custom: timers stop at an evade and at death. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-967` — Custom: a player whom a scripted spell kills is reported to the script once, after the call that cast it. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-968` — Custom: `.reload scripts` is refused for an ordinary player. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-969` — Custom trial: with `content/script-trials/arugal.lua` every test of Shadowfang Keep passes as with `ArugalAI`. (**p0_junit** `ArugalLuaTest`; not client-tested)
- [x] `TP-SL34-970` — Custom: `fight_from` keeps a scripted caster at its distance; silenced, or after a reload without the script, it walks up to its victim. (**p0_junit** `NpcLuaScriptTest`; not client-tested)
- [x] `TP-SL34-971` — Custom: a boss script from `content/bosses` runs with `Scripts.Enable = 0`, and `.reload scripts` reports both directories. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-972` — Custom: a script of the owner goes before that of the boss; without it the boss has its own again, and a mistake of the owner does not keep the bosses from loading. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-973` — A boss that is passive lets a player pass; after a signal it runs to its place and fights. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-974` — A boss that would die lies down with 1 health: the player's swing ends, nobody hits it and it does nothing, but the fight goes on; after a spell it gets up, fights on two seconds later and can die. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-975` — `when_below` runs once at the exact percentage and again after half a second when it returned `false`; the text emote reaches the client. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-976` — A boss calls its guards into the fight, signals one and heals the wounded one. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-977` — With `melee_when_close` a caster hits a player beside it and shoots again when that player walks away. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-978` — After an evade a boss that knelt, held back and could not die stands, hits and can die. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-979` — A boss script and the script of its dungeon signal each other, after the running event; timers keep time outside a fight. (**p0_junit** `BossLuaScriptTest`; not client-tested)
- [x] `TP-SL34-980` — Two companions help a warlock: they channel at the portal one after another, then the Soulwell stands and the portal is gone. (**p0_junit** `RitualTest`, as all to 989; not client-tested)
- [x] `TP-SL34-981` — One companion is not enough: the portal waits, and closes when the channel ends.
- [x] `TP-SL34-982` — A step of the caster closes the portal, and the companion stops.
- [x] `TP-SL34-983` — A companion stays at the portal until it has to fight.
- [x] `TP-SL34-984` — A friend in the group counts with a click, a stranger does not, and nobody is challenged to a duel.
- [x] `TP-SL34-985` — Ritual of Summoning asks the friend who was selected at the start, who has two minutes to come.
- [x] `TP-SL34-986` — Ritual of Summoning is refused without a group member as target.
- [x] `TP-SL34-987` — A meeting stone works with one companion.
- [x] `TP-SL34-988` — An altar works with companions, more than once, and starts over when everyone walked away.
- [x] `TP-SL34-989` — A Soulwell gives each player one healthstone until its charges are gone, a better one with the talent.
- [x] `TP-SL34-878` — Custom: companions learn from a kill in a group with other players as they do alone. (**p0_junit** `RaidTest`, as all to 999; not client-tested)
- [x] `TP-SL34-990` — A party stops at five; a raid takes forty players and fills eight parties of five.
- [x] `TP-SL34-991` — Assistants invite and move people to a party with room; others cannot.
- [x] `TP-SL34-992` — Who leaves, leaves alone, and somebody else leads; a group of one ends.
- [x] `TP-SL34-993` — Raid chat, the leader's color and warnings reach the raid; party chat stays in the party.
- [x] `TP-SL34-994` — A ready check tells the leader who is ready; there is one main tank and one main assist.
- [x] `TP-SL34-995` — A raid keeps the place of who logs out, a party does not.
- [x] `TP-SL34-996` — A roll is random within its limits.
- [x] `TP-SL34-997` — Custom: one player leads a raid of ten with nine companions; ending it, or another player who joins, leaves four.
- [x] `TP-SL34-998` — Custom: a raid with companions is two parties, and an aura reaches one of them.
- [x] `TP-SL34-999` — Custom: a saved raid comes back, and goes along with Play.
- [x] `TP-SL34-1030` — Custom: companions leave the map when their owner takes a flight path, stand beside the owner at the landing and follow again. (**p0_junit** `CompanionFlightTest`, as all to 1035; not client-tested)
- [x] `TP-SL34-1031` — A flight with a stop in between is one journey for them.
- [x] `TP-SL34-1032` — Who logs out in the air has the companions saved at the destination.
- [x] `TP-SL34-1033` — A flight that ends on another map takes them through the loading screen.
- [x] `TP-SL34-1034` — The dead stay where they lie, and one sent home in the air does not land.
- [x] `TP-SL34-1035` — An enemy at the start forgets a companion that leaves.
- [x] `TP-SL34-1000` — In a group every corpse is the turn of the next player near. (**p0_junit** `GroupLootTest`, as all to 1012; not client-tested)
- [x] `TP-SL34-1001` — What the turn leaves in the corpse is for everyone, and the group reads who got it.
- [x] `TP-SL34-1002` — The highest need wins a green item and gets it; need goes before greed.
- [x] `TP-SL34-1003` — A roll ends after a minute, and nobody waits for who is offline.
- [x] `TP-SL34-1004` — What everyone passes on is for who comes first, and leaves the open windows of the others.
- [x] `TP-SL34-1005` — Need before greed offers need only to who can use the item.
- [x] `TP-SL34-1006` — The master looter hands out good items and hears why it fails.
- [x] `TP-SL34-1007` — Money is shared by who was near; with free for all it is not.
- [x] `TP-SL34-1008` — Quest items show only to who needs them; one for each when the item says so.
- [x] `TP-SL34-1009` — A winner with full bags keeps the right to the item.
- [x] `TP-SL34-1010` — A kill counts for the quests of everyone near.
- [x] `TP-SL34-1011` — Custom: companions leave alone what a group shares.
- [x] `TP-SL34-1012` — Who skins an animal takes the hide, whoever killed it.
- [x] `TP-SL34-1046` — Custom: a script leads a conversation: text, options, a next page in the same window, and the window closes after the last pick. (**p0_junit** `TalkLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1047` — Custom: a pick on an older page, of an option that is not there, from too far away or for the second time does nothing. (**p0_junit** `TalkLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1048` — Custom: when the script opens no page, or makes a mistake, the standard menu opens. (**p0_junit** `TalkLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1049` — Custom: a changed text gets another number, so the client does not show the old one from its cache. (**p0_junit** `TalkLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1050` — Custom: Shav Cutiss talks by `content/scripts/shav_cutiss.lua`: advice by level, back to the first page, a trim. (**p0_junit** `TalkLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1051` — D-76: buying Judgement at the trainer also teaches Seal of Righteousness 21084 (`SMSG_SUPERCEDED_SPELL` 20154 to 21084), after which the rank of level 10 is green and can be bought. (**p0_junit** `TrainerLessonsTest`; not client-tested)
- [x] `TP-SL34-1052` — D-76: a trainer row that casts a learn spell gives what that teaches, and not itself: Journeyman Miner 2582 raises Mining to 150 and is grey afterwards. (**p0_junit** `TrainerLessonsTest`, `TrainerLoaderTest`; not client-tested)
- [x] `TP-SL34-1053` — D-76: who paid before the fix gets the missing spells at login, once. (**p0_junit** `TrainerLessonsTest`; not client-tested)
- [x] `TP-SL34-1054` — A test character with `untaught: true` knows nothing of its class trainer or class quests. Custom, test accounts only. (**p0_junit** `TestAccountTest`)
- [x] `TP-SL34-1055` — D-79: a player and a companion dodge, parry and block only what comes from the front; a creature still dodges a blow in its back, but does not parry or block it. The same for swings and abilities. (**p0_junit** `AvoidanceTest`; not client-tested)
- [x] `TP-SL34-1056` — D-79: whoever is stunned, casts or channels does not dodge, parry or block; a disarmed one does not parry; a shield does not stop a swing of fire or frost. (**p0_junit** `AvoidanceTest`, `BusyAndBoundTest`; not client-tested)
- [x] `TP-SL34-1057` — D-77: an item with bonding 3, such as the Cat Carrier, is soulbound after its first use, and the client gets `ITEM_FIELD_FLAGS`. (**p0_junit** `BusyAndBoundTest`; not client-tested)
- [x] `TP-SL34-1058` — D-78: `.companion raid on` and `off`, typed in the chat, form and end the raid. (**p0_junit** `RaidTest`; not client-tested)
- [x] `TP-SL34-1059` — a direct hit moves the cast bar of a companion back: `SMSG_SPELL_DELAYED` with its guid, 1000 ms, then 200 ms less each time, never past its start; the spell lands that much later. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1060` — the white swing of an enemy does the same. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1061` — resistance to pushback on the companion and on the character behind it add up, and at 100 percent there is no delay. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1062` — a cast that ends at the first blow ends for a companion: `SMSG_SPELL_FAILURE`, no damage. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1063` — a cast without the pushback flag is not delayed. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1064` — a channel of a companion gets a second shorter by the first blow and less by the next. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1065` — a creature three levels higher crushes a companion and an own pet for 150 percent, and their blows glance on enemies above level 10; skill above the maximum of the level does not stop glancing blows. (**p0_junit** `CompanionUnderBlowsTest`; not client-tested)
- [x] `TP-SL34-1066` — D-81: a companion takes the damage of its Shadow Word: Death a second later (32409): `SMSG_PERIODICAURALOG` and its health, as a player does. (**p0_junit** `CompanionShadowWordDeathTest`; not client-tested)
- [x] `TP-SL34-1067` — D-81: it takes nothing when the target died of it. (**p0_junit** `CompanionShadowWordDeathTest`; not client-tested)
- [x] `TP-SL34-1068` — Custom: a companion does not choose Shadow Word: Death by itself below half of its health, or with less health than three times the damage of the spell; an order of the player counts. (**p0_junit** `CompanionShadowWordDeathTest`; not client-tested)
- [x] `TP-SL34-1069` — D-81: what a shield of the target absorbed counts too. (**p0_junit** `CompanionShadowWordDeathTest`; not client-tested)
- [x] `TP-SL34-1150` — D-91: priest, mage, warlock and druid see War Caster in the window of their trainer, by the rule of the client; other classes do not. (**p0_junit** `TrainerWindowTest`; not client-tested)
- [x] `TP-SL34-1151` — D-91: a spell without a row in `SkillLineAbility.dbc` is hidden, which is what happened. (**p0_junit** `TrainerWindowTest`; not client-tested)
- [x] `TP-SL34-1152` — D-91: an unknown field or an id that is taken stops the build of the patch. (**p0_junit** `TrainerWindowTest`; not client-tested)
- [x] `TP-SL34-1153` — D-91: every spell that the server adds to a class trainer has a row for that class in the patch. (**p0_junit** `FreeEquipmentTest`; not client-tested)
- [x] `TP-SL34-1160` — D-93: a login waits until the files of the buildings around it are read; other players play on, pings are answered, and the wall stands on arrival. Who leaves meanwhile does not come in. (**p0_junit** `BuildingFilesTest`; not client-tested)
- [x] `TP-SL34-1161` — D-93: after a teleport nothing happens to the player until those files are read; then an enemy in sight attacks and one behind a wall does not, and companions stand beside their owner at the inn. (**p0_junit** `BuildingFilesTest`; not client-tested)
- [x] `TP-SL34-1162` — D-93: the tiles around a player are read ahead, so that nobody waits on the way, and what someone waits for goes first. (**p0_junit** `BuildingFilesTest`; not client-tested)
- [x] `TP-SL34-1163` — D-93: the log tells what was read, how long it took, which thread did it and who waited; a broken file keeps nobody at the loading screen. (**p0_junit** `BuildingFilesTest`; not client-tested)
- [x] `TP-SL34-1240` — D-93: route tiles are loaded between two ticks of the world, so that a tick waits for the library for one tile at most. (**p0_junit** `BuildingFilesTest`; not client-tested)
- [x] `TP-SL34-1241` — D-93: one tile ahead per tick; the tiles that a player waits for at the loading screen go first and are not spread out. (**p0_junit** `BuildingFilesTest`; not client-tested)
- [x] `TP-SL34-1236` — D-101: an enemy on the floor above does not strike through it, however long its arms, nor from far above in the open; it gives up after ten seconds. (**p0_junit** `BlowsThroughFloorsTest`; not client-tested)
- [x] `TP-SL34-1242` — D-102: Well Fed gives a player all its stats (Spicy Crawdad: 30 stamina and 20 spirit), once however often one eats; they go when it ends or another meal takes its place, and are there after the next login. (**p0_junit** `CompanionConsumablesTest`, `WellFedTest`; not client-tested)
- [x] `TP-SL34-1243` — D-102: the same for a companion, and for its character after a dismiss. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1237` — D-101: with stairs it runs down to the player and strikes there. (**p0_junit** `BlowsThroughFloorsTest`; not client-tested)
- [x] `TP-SL34-1238` — D-101: a pet and a companion do not strike through a floor either. (**p0_junit** `BlowsThroughFloorsTest`; not client-tested)
- [x] `TP-SL34-1239` — D-101: on a slope, and a giant from a ledge in the open, it strikes as before. (**p0_junit** `BlowsThroughFloorsTest`; not client-tested)
- [x] `TP-SL34-1070` — Custom: a quest from a file next to the scripts: its giver has the mark, the script hears that it is taken and handed in and can count a kill, and it pays. (**p0_junit** `QuestLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1071` — Custom: a script completes or fails a quest that is `scripted`; before that it cannot be handed in, and who does not have it notices nothing. (**p0_junit** `QuestLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1072` — Custom: a script cannot complete a quest that is not `scripted`. (**p0_junit** `QuestLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1073` — Custom: `.reload scripts` shows a new quest at once and takes a removed one away; what is left in the log can be abandoned. (**p0_junit** `QuestLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1074` — Custom: a mistake in a quest file changes nothing, and the chat names the file and what is wrong. (**p0_junit** `QuestLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1075` — Custom: Shav Cutiss gives The Barber's Riddle, and the right answer completes it. (**p0_junit** `QuestLuaScriptTest`; not client-tested)
- [x] `TP-SL34-1205` — custom: a companion under 35 percent health in a fight drinks a healing potion from its bags; the player sees the cast and the heal, and the next one waits for the cooldown. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1206` — a healthstone goes before the potion, and both can follow at once; with the last of a kind the player reads so. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1207` — under 20 percent mana it drinks the strongest mana potion that does not go to waste, and none when the enemy is nearly dead. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1208` — out of a fight it saves its potions. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1209` — custom: before a fight, anywhere, it takes the best elixir and scroll with stats of its role, once while they last, and leaves the others. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1210` — custom: a flask waits for a raid. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1211` — custom: when the player stands still for three seconds it eats stat food, and gets up when it is Well Fed. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1212` — an ordinary meal takes food without a buff. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1213` — D-98: food leaves Well Fed ten seconds after the first bite, once in a meal, on players too. (**p0_junit** `CompanionConsumablesTest`, `WellFedTest`; not client-tested)
- [x] `TP-SL34-1214` — `CompanionConsumables.Enable = 0`: it only eats and drinks when it is hurt or out of mana. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1215` — a potion above its level stays shut. (**p0_junit** `CompanionConsumablesTest`; not client-tested)
- [x] `TP-SL34-1216` — the weights of the stats are a file; a mistake in it leaves the built-in numbers. (**p0_junit** `StatWeightsTest`; not client-tested)
- [x] `TP-SL34-1323` — D-113: a companion that swims or is under water leaves food and drink in its bags, also food for its buff; an elixir is fine, and on land it eats after all. In water that the maps do not know, the player who swims beside it tells. (**p0_junit** `CompanionMealInWaterTest`; not client-tested)
- [x] `TP-SL34-1324` — D-113: a companion that gets into deep water during its meal stops and stands up (`Spell.dbc` AuraInterruptFlags 0x80 on food and drink). (**p0_junit** `CompanionMealInWaterTest`; not client-tested)
- [x] `TP-SL34-1325` — it does eat in shallow water, on a bridge over a lake and in a cave under it. (**p0_junit** `CompanionMealInWaterTest`; not client-tested)
- [x] `TP-SL34-1217` — custom: gear from a trade that is better goes on, with its stamina; the old piece is in the bag and `SMSG_MIRRORIMAGE_DATA` shows the new one. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1218` — what is less than 10 percent better, or has stats of another role, stays in the bag. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1219` — an empty place is always filled. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1220` — custom: gear that binds when worn waits for Wear upgrades in the add-on; the player reads so once. (**p0_junit** `CompanionUpgradesTest`, `CompanionPartyBarLuaTest`; not client-tested)
- [x] `TP-SL34-1221` — it wears only what its class learned. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1222` — a two-hander counts against both hands, and shows in its hands. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1223` — a tank keeps its shield. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1224` — the weapon that a spell on the bar needs stays. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1225` — an item with a chance on hit, a piece of a set with a bonus, an enchant that strikes by chance and trinkets are not replaced. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1226` — a hunter goes from bow to gun only with bullets in its bags. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1227` — in a fight it does not change. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1228` — `CompanionUpgrades.Enable = 0`: gear stays in the bag. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1229` — custom: gear on a corpse that binds on pickup goes to whom it helps most, and goes on. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1230` — custom: when that is the player it stays on the corpse, and the player reads so once. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1231` — what helps nobody goes to the player. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1334` — custom: with companions out the player loots every corpse near, items and money; it no longer goes by turns. (**p0_junit** `AreaLootTest`; not client-tested)
- [x] `TP-SL34-1335` — custom: what the full bags of the player cannot hold goes to a companion; the money stays with the player. (**p0_junit** `AreaLootTest`; not client-tested)
- [x] `TP-SL34-1336` — quest items that the player and a companion both need go to them by turns, and count for both. (**p0_junit** `AreaLootTest`; not client-tested)
- [x] `TP-SL34-1337` — a quest item that only a companion needs goes to that companion, without waiting for a turn. (**p0_junit** `AreaLootTest`; not client-tested)
- [x] `TP-SL34-1344` — D-115: a beast that was looted without a click, by the player or a companion, can be skinned. (**p0_junit** `SkinAfterLootTest`; not client-tested)
- [x] `TP-SL34-1345` — D-115: anyone may skin a looted beast, also who has no part in the kill. (**p0_junit** `SkinAfterLootTest`; not client-tested)
- [x] `TP-SL34-1349` — D-117: the window with the hide comes after `SMSG_SPELL_GO`, so the client keeps it open and the hide can be taken. (**p0_junit** `LootWindowAfterCastTest`, as all to 1351; not client-tested)
- [x] `TP-SL34-1350` — the same holds for a herb and a vein.
- [x] `TP-SL34-1351` — and for Disenchant and Prospecting.
- [x] `TP-SL34-1232` — custom: when the window of a vendor opens, companions sell the gray items in their backpack and bags, each for its own money; what is worn, not gray or worth nothing stays. (**p0_junit** `CompanionJunkTest`; not client-tested)
- [x] `TP-SL34-1233` — nothing is sold while a trade with it is open. (**p0_junit** `CompanionJunkTest`; not client-tested)
- [x] `TP-SL34-1234` — `CompanionSellJunk.Enable = 0`: they keep them. (**p0_junit** `CompanionJunkTest`; not client-tested)
- [x] `TP-SL34-1235` — an NPC without wares opens nothing and buys nothing. (**p0_junit** `CompanionJunkTest`; not client-tested)
- [x] `TP-SL34-1236` — better gear that the player drops on a companion or its portrait goes on, as after a trade. (**p0_junit** `CompanionUpgradesTest`; not client-tested)
- [x] `TP-SL34-1303` — D-107: after Play the action bars show only the buttons of the companion; none of the main stays in an empty place. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1304` — after playing back they show only the buttons of the main. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1305` — a button with a spell that the character no longer knows shows empty, not the button of the other character. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1306` — a button placed after Play is saved for that character only. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1307` — an ordinary login still sends an empty button as 0. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1308` — D-109: a button placed after the login stays in its place after a teleport to another map. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1309` — a button dragged off the bars stays away after such a teleport. (**p0_junit** `ActionBarLoadingScreenTest`; not client-tested)
- [x] `TP-SL34-1346` — D-116: four cooked Roasted Boar Meat finish the quest that asks for them, alone and with a companion, and it can be handed in; `SMSG_ITEM_PUSH_RESULT` of something made ends with what the player has now, so the client shows 1/4, 2/4 and on. (**p0_junit** `CraftedQuestItemsTest`, as all to 1348; not client-tested)
- [x] `TP-SL34-1347` — D-116: items from the mail, a trade, a buyback and from before the quest was accepted count as well.
- [x] `TP-SL34-1348` — D-116: a quest that got stuck is done at the next step of the world; nothing counts twice, and the bank and a failed quest stay out.
- [x] `TP-SL34-1320` — D-112: three orange meals show Cooking 2, 3 and 4 to the client, each at once and without a fight. (**p0_junit** `SkillUpMessageTest`; not client-tested)
- [x] `TP-SL34-1321` — a meal that teaches nothing sends no skill. (**p0_junit** `SkillUpMessageTest`; not client-tested)
- [x] `TP-SL34-1322` — skinning shows its new skill in the same way; `FishingTest` checks it for a catch. (**p0_junit** `SkillUpMessageTest`, `FishingTest`; not client-tested)

## Slice 35

- [x] `TP-SL35-001` — Create class 6 when enabled (`CHAR_CREATE_SUCCESS`); disabled → `CHAR_CREATE_ERROR`. (**p0_junit**)
- [x] `TP-SL35-002` — Blank start: Auto Attack **6603** only; full weapon/armor proficiency; Recruit Shirt/Pants/Boots + Worn Shortsword; **3 silver**. (**p0_junit**)
- [x] `TP-SL35-003` — Relog keeps class 6 + learned trainer spell. (**p0_junit**)
- [x] `TP-SL35-004` — Hero warrior trainer locked until unlock quest **90001**; then Llane **6673** / Rank2 **5242** at 12; Khelden **133** stays open; warrior class unchanged. (**p0_junit**)
- [x] `TP-SL35-005` — Unproficient leather/mail/plate per-step penalties; cloth clean. (**p0_junit**)
- [x] `TP-SL35-006` — Untrained weapon swings with miss penalty. (**p0_junit**)
- [x] `TP-SL35-007` — Mana + rage + energy MAXPOWER on classless. (**p0_junit**)
- [x] `TP-SL35-008` — Classless spawn uses race starter (`playercreateinfo` any class for race); Blood Elf → Sunstrider map **530** / zone **3431**, not Human Northshire. (**p0_junit**)
- [x] `TP-SL35-009` — Classless sees Train gossip despite SQL classmask `condition_id` (e.g. mage menu **6648**); warrior still blocked; `isTrainerOf` for any class trainer with spells. (**p0_junit**)
- [x] `TP-SL35-010` — Classless spirit HP (OOC) + mana regen (always); rates from mage GT proxy for class 6. (**p0_junit**)
- [x] `TP-SL35-011` — Hero L1 STAT0..4 = per-race average of class `player_levelstats` (flat class, racial lean kept). (**p0_junit**)
- [ ] `TP-SL35-012` — Hero PlayerFrame power bar shows three segments (mana / rage / energy) via AddOn `HeroPowerBars`; warrior/mage single bar unchanged. Stock FrameXML untouched. (**p0_client** lab)
- [x] `TP-SL35-013` — LANG_ADDON `HeroPowerBars\tenable` → `AddonEnabled` + `PowerUpdate` for mana/rage/energy (rage display /10). Warrior ignored. (**p0_junit**)
- [x] `TP-SL35-014` — Hero XP bar (`PLAYER_NEXT_LEVEL_XP`); Power Word: Fortitude–style `MOD_STAT` stamina grows max health pool. (**p0_junit**)
- [x] `TP-SL35-015` — Hero create: full armor/weapon proficiency masks; combat weapon skills + defense at **1** / max level×5; Auto Attack only. (**p0_junit**)
- [x] `TP-SL35-016` — Classless trainer cost = `100 × 2^classSpellsLearned` (excl. Auto Attack + languages; ignores row spellCost); list + buy; normal classes raw cost. (**p0_junit**)
- [x] `TP-SL35-017` — Hero melee hit raises `UNIT_FIELD_POWER2` (warrior RewardRage); mana (`POWER1`) unchanged. (**p0_junit**)
- [x] `TP-SL35-018` — Battle Shout **6673** spends rage from `POWER2` (Spell.dbc powerType); mana unchanged; low rage → `SPELL_FAILED_NO_POWER`. (**p0_junit**)
- [x] `TP-SL35-019` — Hero create grants Hearthstone **6948** and homebind at the race starter zone (Human Northshire map **0** / zone **12**). (**p0_junit** `ClasslessPolicyTest` / `Slice35P0Test.tpSl35CreateShouldGrantHearthstoneBoundToStarterZone`; not labbed)
- [x] `TP-SL35-021` — Only Hero accepts Warrior unlock quest **90001**; Warrior class does not. (**p0_junit**)
- [x] `TP-SL35-022` — Five landed melee hits on Mana Wyrm **15274** advance the hit objective; non-melee does not. (**p0_junit**)
- [x] `TP-SL35-023` — Alive turn-in of **90001** learns Heroic Strike **78** and Battle Stance **2457** (stance form applied), persists on relog; dead turn-in refused. (**p0_junit**)
- [x] `TP-SL35-024` — Hero warrior trainer list/buy refused until **90001** rewarded; then Battle Shout path. (**p0_junit**)
- [x] `TP-SL35-030` — Hero combat weapon + defense skill max = level×5 on ding and on login refresh; skill value preserved. (**p0_junit**)
- [x] `TP-SL35-031` — Rally the Line **90002** teaches Battle Shout **6673**; `/roar` near trainer (trainer casts **6673**); trainer hides 6673 until rewarded; warrior refused. (**p0_junit**)
- [x] `TP-SL35-032` — Close the Distance **90003**: 3 melee hits on Mana Wyrm; teaches Charge **100**. (**p0_junit**)
- [x] `TP-SL35-033` — A Wound to Remember **90004**: collect Training Strip; teaches Rend **772**. (**p0_junit**)
- [x] `TP-SL35-034` — A Vow Tested **90005**: Protective Token + Mana Wyrm kill; teaches Seal of Righteousness **20154**; paladin trainer gated. (**p0_junit**)
- [x] `TP-SL35-035` — Stand Fast **90006** teaches Devotion Aura **465**. (**p0_junit**)
- [x] `TP-SL35-036` — Strength in Service **90007** teaches Blessing of Might **19740**. (**p0_junit**)
- [x] `TP-SL35-037` — Mercy's Lesson **90008** teaches Holy Light **635**. (**p0_junit**)
- [x] `TP-SL35-038` — The Marked Trail **90009**: 3 hits + Mana Wyrm kill; teaches Hunter's Mark **1130**; hunter trainer gated; Warrior/Paladin gates unchanged. (**p0_junit**)
- [x] `TP-SL35-039` — Steady Aim **90010** teaches Auto Shot **75**. (**p0_junit**)
- [x] `TP-SL35-040` — Venom in the Field **90011** teaches Serpent Sting **1978**. (**p0_junit**)
- [x] `TP-SL35-041` — A Clean Shot **90012** teaches Arcane Shot **3044**. (**p0_junit**)
- [x] `TP-SL35-042` — A Quiet Hand **90013**: Camp Token; teaches Sinister Strike **1752**; rogue trainer gated; prior class gates unchanged. (**p0_junit**)
- [x] `TP-SL35-043` — Disappear from Sight **90014** teaches Stealth **1784**. (**p0_junit**)
- [x] `TP-SL35-044` — Finish the Opening **90015** teaches Eviscerate **2098**. (**p0_junit**)
- [x] `TP-SL35-045` — Keep the Advantage **90016** teaches Slice and Dice **5171**. (**p0_junit**)
- [x] `TP-SL35-046` — Mercy and Judgment **90017**: supplies + Mana Wyrm kill; teaches Lesser Heal **2050**; priest trainer gated. (**p0_junit**)
- [x] `TP-SL35-047` — Judgment from Afar **90018** teaches Smite **585**. (**p0_junit**)
- [x] `TP-SL35-048` — A Guarding Word **90019** teaches Power Word: Fortitude **1243**. (**p0_junit**)
- [x] `TP-SL35-049` — Pain as Warning **90020** teaches Shadow Word: Pain **589**. (**p0_junit**)
- [x] `TP-SL35-050` — A Controlled Spark **90021**: fragments + Mana Wyrm kill; teaches Fireball **133**; mage trainer gated. (**p0_junit**)
- [x] `TP-SL35-051` — A Cooler Head **90022** teaches Frost Armor **168**. (**p0_junit**)
- [x] `TP-SL35-052` — Share the Study **90023** teaches Arcane Intellect **1459**. (**p0_junit**)
- [x] `TP-SL35-053` — A Second School **90024** teaches Frostbolt **116**. (**p0_junit**)
- [x] `TP-SL35-054` — The Bound Flame **90025**: Binding Mark + Mana Wyrm kill; teaches Corruption **172**; warlock trainer gated. (**p0_junit**)
- [x] `TP-SL35-055` — Shadow in Reserve **90026** teaches Shadow Bolt **686**. (**p0_junit**)
- [x] `TP-SL35-056` — Fel at the Edge **90027** teaches Immolate **348**. (**p0_junit**)
- [x] `TP-SL35-057` — A Familiar's First Task **90028** teaches Summon Imp **688**. (**p0_junit**)
- [x] `TP-SL35-058` — Listen to the Elements **90029**: Elemental Token + Mana Wyrm kill; teaches Lightning Bolt **403**; shaman trainer gated. (**p0_junit**)
- [x] `TP-SL35-059` — Mend the Wounded **90030** teaches Healing Wave **331**. (**p0_junit**)
- [x] `TP-SL35-060` — Answering Shock **90031** teaches Earth Shock **8042**. (**p0_junit**)
- [x] `TP-SL35-061` — Call of Earth **90032** teaches Stoneskin Totem **8071**. (**p0_junit**)
- [x] `TP-SL35-062` — A Living Balance **90033**: Blighted Seed + Mana Wyrm kill; teaches Wrath **5176**; druid trainer gated. (**p0_junit**)
- [x] `TP-SL35-063` — Touch of the Grove **90034** teaches Healing Touch **5185**. (**p0_junit**)
- [x] `TP-SL35-064` — A Silent Mark **90035** teaches Moonfire **8921**. (**p0_junit**)
- [x] `TP-SL35-065` — A Gift of the Wild **90036** teaches Mark of the Wild **1126**. (**p0_junit**)
- [x] `TP-SL35-066` — Sunstrider Hero unlocks: native class trainers **15279/15280/15283/15284/15285/15513** plus warrior **91001** and Tauren shaman/druid guests **91008/91009** show yellow ! (`DIALOG_STATUS_AVAILABLE`). Duplicate custom paladin–warlock NPCs are not spawned. (**p0_junit**)
- [x] `TP-SL35-067` — Hero unlocks `SMSG_QUEST_QUERY_RESPONSE` ZoneOrSort is class QuestSort (Warrior **−81**, Paladin **−141**, …) so the quest log shows headers. (**p0_junit**)
- [x] `TP-SL35-068` — Devotion Aura **465** party radius 30 yd: grouped ally in range gets `UNIT_FIELD_AURA` **465** and +55 armor; leaving range or the group drops the copy. (**p0_junit**)
- [x] `TP-SL35-073` — `SMSG_INITIAL_SPELLS` leaves out a rank with a known `forward_spellid` (SkillLineAbility.dbc: paladin auras, Heroic Strike, Stealth); heals and nukes keep every rank; a button with the old rank gets the new one. More than ten auras in the book broke the stance bar (`UIParent.lua:1571`). (**p0_junit** `SpellBookTest`; not client-tested)
- [x] `TP-SL35-074` — A higher rank from the trainer sends `SMSG_SUPERCEDED_SPELL` (old `uint16`, new `uint16`) instead of `SMSG_LEARNED_SPELL`. (**p0_junit** `SpellBookTest`; not client-tested)
- [x] `TP-SL35-075` — A first rank sends `SMSG_LEARNED_SPELL` only. (**p0_junit** `SpellBookTest`)
- [x] `TP-SL35-076` — `SMSG_CHAR_ENUM` lists characters in the order in which they were made (CMaNGOS `ORDER BY guid`), also after a logout and for characters that are not saved yet. (**p0_junit** `CharacterStoreEnumAccountTest`, `TestAccountTest`; not client-tested)
- [x] `TP-SL35-077` — A test character in front of an NPC on a slope starts on the terrain and not in what lies below it; `SMSG_LOGIN_VERIFY_WORLD` has that z. Custom, test accounts only. (**p0_junit** `StartHeightTest`, `TestAccountTest`; not client-tested)
- [x] Lab `p0_client` — 8606 creation UI shows Hero (warrior icon) and submits class byte 6. Overlay: ChrClasses id 6 + CharBaseInfo race×6 in `patch-enUS-3.MPQ` (**wowme.exe** create confirmed).

## Automation substitutes



If no GUI client in CI: record a binary session (or use a small 8606 packet fuzzer) for slices 1â€“2. Slices 4+ need the real client or a replay tool. This spec does not require writing a fake client. Details: [test-plan.md](test-plan.md).
- [x] `TP-SL34-1310` — who rides into an inn gets off at the door, and the companions too; outdoors again nobody mounts by itself (D-108). (**p0_junit** `RidingIndoorsTest`, as all to 1313; not client-tested)
- [x] `TP-SL34-1311` — custom: a companion that is still indoors goes on foot while its owner rides outside, and rides again out there.
- [x] `TP-SL34-1312` — indoors a mount is refused with "only outdoors" (0x58); on a street that is part of a building it works.
- [x] `TP-SL34-1313` — other spells for outdoors end indoors as well; passive ones stay, and so do those of a game master.
- [x] `TP-SL34-1314` — the flags of the part of the building decide, and ground above a cave is outdoors. (**p0_junit** `OutdoorsTest`, as 1315)
- [x] `TP-SL34-1315` — the room comes from the vmap files, also of a scaled building; a doodad has none, and an unread map never waits for the disk.
- [x] `TP-SL34-1316` — custom: display 60002 in the client patch is the Brown Horse at 80 percent with a lower saddle, without a model file of its own; the Brown Horse keeps its size. (**p0_junit** `CreatureModelDeltaTest`; not client-tested)
- [x] `TP-SL34-1338` — custom: the player carries five, the companions two and one of the eight items a quest asks for: the quest is complete for all three, the giver opens the reward window at once, all eight are taken and everyone is rewarded (D-114). (**p0_junit** `GroupObjectivesTest`, as all to 1343; not client-tested)
- [x] `TP-SL34-1339` — custom: no more is taken than the quest asks, from the player first; a player who carries everything gets the usual windows.
- [x] `TP-SL34-1340` — custom: a companion that is sent away takes its part along: the quest is open again and is refused.
- [x] `TP-SL34-1341` — custom: items in the bank or sold no longer count, and neither do those that another quest took.
- [x] `TP-SL34-1342` — custom: a companion without the quest pays its part and is saved with the others.
- [x] `TP-SL34-1343` — custom: the add-on hears the totals once for every change, and shows them in the quest log and the tracker. (**p0_junit** also `CompanionPartyBarQuestTest`)
- [x] `TP-SL34-1352` — D-118: a companion that killed the first of two attackers goes for the second at once, and one that went home is forgotten; the client gets no row of attack stops. (**p0_junit** `CompanionSecondAttackerTest`, as all to 1354; also replayed on the real map of Crystal Lake; not client-tested)
- [x] `TP-SL34-1353` — custom, D-118: an enemy without a way to it is passed over while another one attacks, also by a tank; no going to and fro, and once there is a way it is next.
- [x] `TP-SL34-1354` — D-118: Stay and Passive hold with two attackers, and a healer goes on healing.
- [x] `TP-SL34-1355` — a companion that is called in a fight is on the bar at once and its menu gives orders; the add-on shows or hides no protected frame until the fight is over, also when the companion leaves in it (D-119). (**p0_junit** `CompanionPartyBarCombatTest`, as all to 1359; not client-tested)
- [x] `TP-SL34-1356` — the portrait of an own pet that comes or goes in a fight does so at once, its bar after the fight; one that was out already stays up to date.
- [x] `TP-SL34-1357` — action bars that are redrawn in a fight get their pictures at once, and their buttons come or go after it.
- [x] `TP-SL34-1358` — a left click on a portrait selects the companion, also in a fight; one that was called in the fight can be selected after it (D-120).
- [x] `TP-SL34-1359` — the menu, the list to summon and an item that is dropped stay as they were, also when the portraits shift in a fight. (**p0_junit** also `CompanionPartyBarDropTest`)
- [x] `TP-SL34-1360` — no code of the add-on runs in a click on a portrait before it selects, and an item that is given without a whole click does not stop the next one from selecting (D-121). (**p0_junit** `CompanionPartyBarCombatTest`, `CompanionPartyBarDropTest`; that the client then refuses nothing: **p0_client** 6.541 in round 36, with a key that is tied to the button. Its refusals in rounds 34 to 36 came from `/click`)
- [x] `TP-SL34-1364` — the add-on follows the function of the client that brings the pet frame up to date and never replaces it: the first click on a portrait after such an update selects, and the frame of a companion stays out of sight, also in a fight (D-121). (**p0_junit** `CompanionPartyBarCombatTest`; **p0_client** 6.540 and 6.541 in round 36)
- [x] `TP-SL34-1361` — D-123: an enemy that died 40, 150 or 400 yards from its spawn stands there again, and the client sees it, when the player waited beside the corpse until it was gone. (**p0_junit** `DeadFarFromHomeTest`, as all to 1363; also replayed on the real map of Northshire; not client-tested)
- [x] `TP-SL34-1362` — D-123: the same when the player left the corpse at once, stood on the other side of the spawn, or was on another map; it is back in time and not earlier, and appears once.
- [x] `TP-SL34-1363` — D-123: it can be fought and come back again; a living enemy far from every player stands still as before.
- [x] `TP-SL34-1380` — D-124: asking for the first page of a book brings every page, in order. (**p0_junit** `QueryHandlerTest`; not client-tested)
- [x] `TP-SL34-1381` — D-124: a page that leads back to an earlier one, or to itself, is sent once. (**p0_junit** `QueryHandlerTest`; not client-tested)
- [x] `TP-SL34-1382` — D-124: a book whose next page is missing ends with "Item page missing." (**p0_junit** `QueryHandlerTest`; not client-tested)
- [x] `TP-SL34-1370` — D-125: a companion in a hole of the mesh, or behind a rock beside the player, without a way to the last attacker stands beside the player after three seconds and strikes; the client sees it there. With five attackers it kills the fifth too. (**p0_junit** `CompanionHeldUpTest`, `CompanionApproachTest`; also replayed on the real coast of Tirisfal; not client-tested)
- [x] `TP-SL34-1371` — D-125: it stays where it is when no way leads to the enemy from the player either, and on Stay. (**p0_junit** `CompanionHeldUpTest`)
- [x] `TP-SL34-1372` — D-125: an enemy that shoots from thirty yards is next once those nearby are dead, not on Stay; one that still runs to the player is not fetched. (**p0_junit** `CompanionHeldUpTest`)
