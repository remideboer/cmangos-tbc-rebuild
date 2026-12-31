# Implementation order

Vertical slices. Each slice ends with a **real 2.4.3 client** milestone. Do not start slice N+1 until a player would see slice N’s **Milestone** and **Build**, and every P0 `TP-SLnn-*` for N in [test-cases.yaml](test-cases.yaml) is **pass** (human index: [acceptance-tests.md](acceptance-tests.md)) — **except** unfinished PvP/BG (see Priority below) does not gate non-PvP work. YAML names those checks; it is not a cap — append a `TP-*` if the milestone needs something the list forgot. After protocol or login changes, also pass `TP-INV-*`. How to fill a slice: [rebuild-method.md](rebuild-method.md). Gates: [test-plan.md](test-plan.md).

Read [what-to-reuse.md](what-to-reuse.md) first (MySQL + tbc-db + DataDir).

## Slice 1 — Auth

**Docs:** [auth-srp6.md](../03-protocol/auth-srp6.md), [packets/auth.md](../03-protocol/packets/auth.md), [c4-realmd.md](../01-architecture/c4-realmd.md)

**Build:** TCP 3724, SRP6, realm list from `realmlist`.

**Milestone:** Client reaches realm select. US-001, US-002.

## Slice 2 — World session

**Docs:** [world-framing-and-crypt.md](../03-protocol/world-framing-and-crypt.md), [session-handshake.md](../03-protocol/session-handshake.md), [packets/addons.md](../03-protocol/packets/addons.md)

**Build:** TCP 8085, `SMSG_AUTH_CHALLENGE`, `CMSG_AUTH_SESSION` (including addon zlib + `SMSG_ADDON_INFO`), AuthCrypt, `SMSG_AUTH_RESPONSE`, ping.

**Milestone:** Client leaves realm list and shows character screen (even if empty/wrong enum). US-003 optional.

## Slice 3 — Characters

**Docs:** [packets/character.md](../03-protocol/packets/character.md), [enums.md](../03-protocol/enums.md), [dbc-files.md](../03-protocol/dbc-files.md), [session-and-player.md](../05-domain/session-and-player.md), [tables/characters.md](../04-persistence/tables/characters.md)

**Build:** enum/create/delete against the character database. `playercreateinfo*`.

**Milestone:** Create a human warrior, see it after restart. US-010–012.

## Slice 4 — Enter world, move, chat

**Docs:** [seq-enter-world.md](../06-uml/seq-enter-world.md), [packets/login-burst.md](../03-protocol/packets/login-burst.md), [packets/create-self.md](../03-protocol/packets/create-self.md), [packets/update-object.md](../03-protocol/packets/update-object.md), [update-fields.yaml](../03-protocol/update-fields.yaml), [packets/session-misc.md](../03-protocol/packets/session-misc.md), [packets/movement.md](../03-protocol/packets/movement.md), [packets/chat.md](../03-protocol/packets/chat.md), [packets/queries.md](../03-protocol/packets/queries.md), [packets/logout.md](../03-protocol/packets/logout.md), [dbc-files.md](../03-protocol/dbc-files.md), [maps-grids-visibility.md](../05-domain/maps-grids-visibility.md)

**Build:** login burst from spec (not a C++ port of `SendInitialPackets*`), load slice-4 DBC + `maps/` for the starting continent, create-self with `UPDATEFLAG_SELF`, `MovementInfo` heartbeat, say/yell/whisper. Nearby players replicate. Reply to name query and time-sync. Logout handshake.

**Milestone:** Two clients see each other run and talk in Elwynn or Durotar. US-013, US-020, US-021.

This is the **first playable rebuild**. Later slices add game systems.

## Slice 5 — Persistence hardening

**Docs:** [player-persistence.md](../05-domain/player-persistence.md), [tables/characters.md](../04-persistence/tables/characters.md), [tables/item_instance.md](../04-persistence/tables/item_instance.md), [databases.md](../04-persistence/databases.md), [packets/logout.md](../03-protocol/packets/logout.md) (LogoutPlayer camp/save)

**Build:** Periodic `SaveToDB` (`PlayerSave.Interval` 15 min, jittered first save), logout/disconnect save of the character graph, `Master::clearOnlineAccounts` at world start, item GUID max+1 + dangling-row cleanup. No new opcodes.

**Milestone:** Relog keeps gold/position/items; kill world process, restart, `online=0`, login works, no duplicate character. US-014, US-040.

## Slice 6 — Combat

**Docs:** [combat-and-threat.md](../05-domain/combat-and-threat.md), [packets/combat-log.md](../03-protocol/packets/combat-log.md), [packets/loot.md](../03-protocol/packets/loot.md), [state-unit-combat.md](../06-uml/state-unit-combat.md)

**Build:** auto-attack, `SMSG_ATTACKERSTATEUPDATE`, death, `SMSG_LOOT_RESPONSE`, evade/respawn.

**Milestone:** Attack a starter-zone mob; it dies; loot window. US-030.

## Slice 7 — Spells

**Docs:** [spells-and-auras.md](../05-domain/spells-and-auras.md), [packets/spell.md](../03-protocol/packets/spell.md), [packets/combat-log.md](../03-protocol/packets/combat-log.md), [seq-spell-cast.md](../06-uml/seq-spell-cast.md)

**Build:** `CMSG_CAST_SPELL` + SpellCastTargets, `SMSG_SPELL_START`/`GO`, `SMSG_CAST_RESULT`, non-melee damage log. Effects registry incrementally.

**Milestone:** Cast a class starter spell; mana spent; combat log line. US-031.

## Slice 8 — Content load

**Docs:** [quests-loot-inventory.md](../05-domain/quests-loot-inventory.md), [packets/gossip.md](../03-protocol/packets/gossip.md), [packets/quest.md](../03-protocol/packets/quest.md), [packets/inventory-gossip-quest.md](../03-protocol/packets/inventory-gossip-quest.md), [tables/creature.md](../04-persistence/tables/creature.md), [tables/quest_template.md](../04-persistence/tables/quest_template.md)

**Build:** `ObjectMgr` from tbc-db: creatures, GOs, gossip, vendors, quests. Grid spawn.

**Milestone:** Gossip vendor buy 1 item; accept and complete one starter quest. US-032.

## Slice 9 — Social / economy

**Docs:** [social-and-economy.md](../05-domain/social-and-economy.md), [packets/group.md](../03-protocol/packets/group.md), [packets/chat.md](../03-protocol/packets/chat.md), [packets/trade.md](../03-protocol/packets/trade.md), [packets/who.md](../03-protocol/packets/who.md), [packets/friends.md](../03-protocol/packets/friends.md), [packets/mail.md](../03-protocol/packets/mail.md), [packets/guild.md](../03-protocol/packets/guild.md), [packets/auction.md](../03-protocol/packets/auction.md), [tables/social-economy-instance.md](../04-persistence/tables/social-economy-instance.md)

**Build:** party invite/list/disband, party chat, trade handshake, who, add/del friend, mail send+take item, guild invite, AH hello/sell/bid.

**Milestone:** Two accounts: group, party chat, trade an item; mail an item to an alt and collect. US-021, FR-SOC-003 (invite), FR-ECO-001/003.

## Slice 10 — Instances / PvP

**Priority:** Instance half is normal (tier 1). WSG / FR-PVP half is **lowest** (PvP/BG) — does not gate non-PvP slices.

**Docs:** [instances-and-pvp.md](../05-domain/instances-and-pvp.md), [packets/instance.md](../03-protocol/packets/instance.md), [packets/battleground.md](../03-protocol/packets/battleground.md), [packets/movement.md](../03-protocol/packets/movement.md) (far-teleport pointer), [tables/social-economy-instance.md](../04-persistence/tables/social-economy-instance.md)

**Build (instances — normal priority):** area-trigger dungeon enter, `SMSG_NEW_WORLD` / worldport ack, group bind (RFC same instance id), reset/difficulty C2S, hourly instance cap.

**Build (BG — lowest priority):** WSG queue/join/port/leave.

**Milestone (instances — gates later non-PvP work):** Two grouped players enter Ragefire Chasm (map 389) on the same instance id; leave and re-enter while bound. FR-INS-001.

**Milestone (BG — lowest priority leftover):** WSG queue pops (`STATUS_WAIT_JOIN`) and port lands on map 489. FR-PVP-001.

## Slice 11 — Script plugins

EventAI interpreter + dbscripts + ScriptName registry (filled in slice 30).

**Docs:** [scripting-plugin-contract.md](../05-domain/scripting-plugin-contract.md), [eventai-catalog.md](../05-domain/eventai-catalog.md), [dbscripts-catalog.md](../05-domain/dbscripts-catalog.md)

**Build:** EventAI interpreter from ACID as-is; dbscripts command ids from the catalog; ScriptName registry starts empty here and is **filled in slice 30** from `spec/05-domain/scripts/`. Missing names log and fall back to generic AI.

**Milestone:** A creature with EventAI in ACID casts its listed spell in combat. Per-boss ScriptDevAI stays C++.

## Slice 12 — Combat math

**Docs:** [combat-and-threat.md](../05-domain/combat-and-threat.md), [packets/combat-log.md](../03-protocol/packets/combat-log.md)

**Build:** one-roll melee table (miss/dodge/parry/block/glance/crit/crush) from the domain formulas; threat = damage × multiplier. No new opcodes.

**Milestone:** Level-1 warrior vs Kobold Vermin (entry 6): stacked 5% miss and 5% creature avoid; no glance. FR-CMB-001.

## Slice 13 — Spell effect / aura catalogs

**Docs:** [spells-and-auras.md](../05-domain/spells-and-auras.md), [spell-effects-catalog.md](../05-domain/spell-effects-catalog.md), [spell-auras-catalog.md](../05-domain/spell-auras-catalog.md), [packets/spell.md](../03-protocol/packets/spell.md)

**Build:** effect/aura id registry; SCHOOL_DAMAGE / HEAL / APPLY_AURA / WEAPON_DAMAGE / ENERGIZE / LEARN_SPELL / CREATE_ITEM / OPEN_LOCK / TRIGGER_SPELL; DUMMY/SCRIPT_EFFECT plugin. No new opcodes.

**Milestone:** Class starter damage/heal uses the cataloged effect; dummy with no plugin logs. FR-SPL-002–004. Class spell scripts stay C++.

## Slice 14 — Living world

**Docs:** [inventory.md](../03-protocol/packets/inventory.md), [trainer.md](../03-protocol/packets/trainer.md), [taxi.md](../03-protocol/packets/taxi.md), [talents.md](../03-protocol/packets/talents.md), [weather.md](../03-protocol/packets/weather.md), [world-loop.md](../05-domain/world-loop.md), [movement-and-pathfinding.md](../05-domain/movement-and-pathfinding.md)

**Build:** item swap/split/destroy, vendor `CMSG_BUY_ITEM`, player bank, trainer list/buy, taxi activate, `CMSG_LEARN_TALENT`, zone weather, `GameEventMgr` start/stop. Regenerated opcodes.yaml for those names.

**Milestone:** Train one class skill; take a flight path; swap two bag items; `SMSG_WEATHER` in a weather zone. FR-CNT-003, FR-ECO-004, FR-MOV-005, FR-WLD-007.

## Slice 15 — Social leftover

**Docs:** [group.md](../03-protocol/packets/group.md), [loot.md](../03-protocol/packets/loot.md), [guild.md](../03-protocol/packets/guild.md), [auction.md](../03-protocol/packets/auction.md), [social-and-economy.md](../05-domain/social-and-economy.md), [tables/social-economy-instance.md](../04-persistence/tables/social-economy-instance.md)

**Build:** group loot / need-before-greed rolls, raid convert / ready check / icons, `SMSG_GUILD_ROSTER`, guild bank activate/query/swap/deposit/withdraw, charter buy/sign/turn-in, AH `BuildListAuctionItems`. Regenerated opcodes.yaml. AH-bot stays out.

**Milestone:** Two grouped players need vs greed on a green; deposit/withdraw one item in the guild bank; AH search returns a listed item. FR-SOC-003/004, FR-CNT-005, FR-ECO-002.

## Slice 16 — PvP leftover

**Priority:** lowest (PvP/BG) — does not gate non-PvP slices. LFG list stays ordinary social if ever reopened.

**Docs:** [instances-and-pvp.md](../05-domain/instances-and-pvp.md), [battleground.md](../03-protocol/packets/battleground.md), [lfg.md](../03-protocol/packets/lfg.md)

**Build:** `CMSG_BATTLEMASTER_JOIN_ARENA` (AA template → random 559/562/572), OutdoorPvP manager + Hellfire towers, TBC LFG list, WSG flag pickup/drop/capture. AV/AB/EY: same queue, different `bgTypeId`. Other outdoor zones: same manager, different script.

**Milestone:** Arena queue ports onto map 562 (or 559/572). Hellfire tower world state changes. `MSG_LOOKING_FOR_GROUP` list returns a posted player. WSG flag pickup visible (world state / aura 23333 or 23335). FR-PVP-002/003, FR-INS-002, rest of FR-PVP-001.

## Slice 17 — Death / corpse / spirit

**Docs:** [combat-and-threat.md](../05-domain/combat-and-threat.md), [packets/death.md](../03-protocol/packets/death.md)

**Build:** `KillPlayer` timer, `CMSG_REPOP_REQUEST`, corpse object, graveyard teleport, reclaim / spirit healer / resurrect request / `CMSG_SELF_RES`.

**Milestone:** Die in Elwynn, release, reclaim at corpse or spirit healer. FR-CMB-003/004.

## Slice 18 — Pets / stables / totems

**Docs:** [pets.md](../05-domain/pets.md), [packets/pet.md](../03-protocol/packets/pet.md)

**Build:** summon (`SUMMON_PET`), `SMSG_PET_SPELLS` bar, `CMSG_PET_ACTION`, hunter stable, `CMSG_TOTEM_DESTROYED`.

**Milestone:** Hunter tames and stables a pet; warlock summons a demon with a working action bar; shaman destroys a totem. FR-PET-001.

## Slice 19 — Channels, emotes, voice

**Docs:** [packets/chat.md](../03-protocol/packets/chat.md)

**Build:** join/leave/password/moderation, zone channels, emote/text emote. Voice handlers are stubs (do not invent a voice server).

**Milestone:** Join General, list members, `/wave` text emote. FR-SOC-005 (channels/emotes; inspect/duel in slice 22).

## Slice 20 — Item leftover

**Docs:** [packets/inventory.md](../03-protocol/packets/inventory.md), [quests-loot-inventory.md](../05-domain/quests-loot-inventory.md)

**Build:** autoequip, sell, buy-in-slot, buyback, wrap, ammo, autobank, open/read, sockets, cancel temp enchant, repair.

**Milestone:** Sell to a vendor, buyback, socket a gem matching color, repair all at a smith. FR-ECO-004.

## Slice 21 — Guild / petition leftover + group leftover

**Docs:** [packets/guild.md](../03-protocol/packets/guild.md), [packets/group.md](../03-protocol/packets/group.md)

**Build:** guild query/promote/ranks/MOTD/emblem/bank tab buy/logs/text; petition showlist/signatures/decline/rename; subgroup swap, assistant, minimap ping, random roll, raid info.

**Milestone:** Promote a member, buy a guild-bank tab, `/roll 100`, ping the minimap. FR-SOC-003/004.

## Slice 22 — Honor, titles, inspect, duel

**Priority:** lowest (PvP/BG) — does not gate non-PvP slices.

**Docs:** [honor.md](../05-domain/honor.md), [packets/inspect-duel.md](../03-protocol/packets/inspect-duel.md)

**Build:** `RewardHonor`, inspect talent/honor/arena, duel request/accept/countdown, `CMSG_TOGGLE_PVP`, `CMSG_SET_TITLE`.

**Milestone:** Honorable kill grants honor (capped 75000); inspect shows honor stats; duel countdown 3 s. FR-HNR-001, FR-SOC-005.

## Slice 23 — Arena teams + BG leftover packets

**Priority:** lowest (PvP/BG) — does not gate non-PvP slices.

**Docs:** [packets/battleground.md](../03-protocol/packets/battleground.md)

**Build:** arena team invite/roster/query/leave/remove/disband/leader; `MSG_PVP_LOG_DATA`, positions, area spirit healer, `CMSG_BATTLEFIELD_LIST`, `CMSG_REPORT_PVP_AFK`.

**Milestone:** Create a 2v2 team via charter, invite, roster. End a WSG and see PvP log. FR-PVP-002.

## Slice 24 — AV / AB / EY

**Priority:** lowest (PvP/BG) — does not gate non-PvP slices.

**Docs:** [battleground-av.md](../05-domain/battleground-av.md), [battleground-ab.md](../05-domain/battleground-ab.md), [battleground-ey.md](../05-domain/battleground-ey.md)

**Build:** AV nodes/mines/generals, AB five-node ticks, EY towers + flag.

**Milestone:** AV reinforcements drop on death; AB node capture starts 60 s; EY flag scores at owned tower. FR-PVP-004.

## Slice 25 — Outdoor PvP remaining

**Priority:** lowest (PvP/BG) — does not gate non-PvP slices.

**Docs:** [outdoor-pvp.md](../05-domain/outdoor-pvp.md)

**Build:** SI silithyst, EP towers, ZM beacons+GY, TF five-tower lock, NA Halaa guards.

**Milestone:** Capture a Terokkar tower; Halaa banner win applies Strength of the Halaani. FR-PVP-005.

## Slice 26 — Spell/aura algorithms + GO use

**Docs:** [spell-algorithms.md](../05-domain/spell-algorithms.md), [packets/spell.md](../03-protocol/packets/spell.md)

**Build:** every effect 0–153 and aura 0–261; `CMSG_GAMEOBJ_USE`, cancel channel, far sight, talent wipe, unlearn skill, sheathe, stand, mirror image.

**Milestone:** Open a chest via `CMSG_GAMEOBJ_USE`; talent wipe at a trainer. FR-SPL-001–004.

## Slice 27 — Transports, mounts, movement ACKs

**Docs:** [movement-and-pathfinding.md](../05-domain/movement-and-pathfinding.md), [packets/movement.md](../03-protocol/packets/movement.md)

**Build:** MO transports (DB period), mount aura 78, all `CMSG_FORCE_*_ACK`, spline done, summon response.

**Milestone:** Ride the Booty Bay boat; ACK a speed change; mount/dismount. FR-MOV-006.

## Slice 28 — Quest leftover, loot master, tickets, RAF, LFG match, queries

**Docs:** [packets/quest.md](../03-protocol/packets/quest.md), [loot.md](../03-protocol/packets/loot.md), [lfg.md](../03-protocol/packets/lfg.md), [misc-player.md](../03-protocol/packets/misc-player.md)

**Build:** abandon/share/status, master loot give, skinning, tickets, RAF, LFG accept, page-text, binder.

**Milestone:** Share a quest in party; master-loot an item; create a GM ticket. FR-INS-002 complete, FR-CNT-004/005.

## Slice 29 — GM command encyclopedia

**Docs:** [gm-commands.md](../05-domain/gm-commands.md)

**Build:** `.`/`!` parser, `SEC_*` gates, SQL overlay, all leaf `Handle*` except anticheat/ahbot.

**Milestone:** `.appear`, `.die`, `.revive`, `.additem` work at the documented security. FR-GM-001.

## Slice 30 — ScriptDevAI index + template

**Docs:** [scripts/README.md](../05-domain/scripts/README.md), [scripting-plugin-contract.md](../05-domain/scripting-plugin-contract.md)

**Build:** ScriptName registry filled from `scripts/`; boss template (ids, map, encounter bits, timers, spells).

**Milestone:** Registry resolves `boss_gruul`; missing names still log. FR-SCR-004.

## Slice 31 — TBC raid fights

**Docs:** [scripts/karazhan.md](../05-domain/scripts/karazhan.md) through [sunwell.md](../05-domain/scripts/sunwell.md) + [zulaman.md](../05-domain/scripts/zulaman.md)

**Milestone:** Gruul Growth 36300 every 30 s; SSC/TK/Hyjal/BT/SWP/ZA pages list every `boss_*` ScriptName and spells.

## Slice 32 — TBC 5-man + CoT

**Docs:** HFC / Coilfang / Auchindoun / TK satellites / Magisters / Hillsbrad / Black Morass under [scripts/](../05-domain/scripts/README.md)

**Milestone:** Ramparts / Steamvault / Mechanar / Magisters ScriptNames implementable from spec.

## Slice 33 — Classic raids + world

**Docs:** MC, BWL, AQ20/40, Naxx, ZG, Onyxia, [world-remaining.md](../05-domain/scripts/world-remaining.md)

**Milestone:** Onyxia and MC bosses have spell+timer tables; zone helpers listed by ScriptName.

## Slice 34 — Class spell scripts

**Docs:** [class-spell-scripts.md](../05-domain/class-spell-scripts.md)

**Build:** 9 class files + ScalingAuras `RegisterSpellScript` keys and hooks.

**Milestone:** Warrior Execute and Warlock UA scripts match hook table. README: player+GM+bosses deep; C++ only vision-Out.

## Slice 35 — Classless character mode

**Docs:** [enums.md](../03-protocol/enums.md) (class id 6), [character.md](../03-protocol/packets/character.md), [trainer.md](../03-protocol/packets/trainer.md), [inventory.md](../03-protocol/packets/inventory.md), [dbc-files.md](../03-protocol/dbc-files.md) ChrClasses

**Build:** Optional classless mode (`ChrClasses` id **6**) gated by `ClasslessConfig.enabled`. Package `org.tbc.world.classless`: create/login policy, blank Auto Attack **6603** loadout, trainer eligibility catalog, per-item armor penalties (cloth 0 / leather 1 / mail 2 / plate 3), untrained-weapon miss add. Ascension-style mana+rage+energy pools (primary power mana). Lab overlay patches `ChrClasses.dbc` via content pipeline; LUA multi-bar UI later.

**Milestone:** Player creates a classless character in 8606 (lab), starts with Auto Attack only, learns abilities at trainers, sees armor/weapon proficiency penalties on the wire; normal classes unchanged.

## Parallelism

Slices 1–4 are strictly serial (client path). After 4, combat and persistence can proceed in parallel; spells depend on combat+units; content load can start as soon as maps exist (slice 4).

## Priority

Do not renumber slices. PvP/Battlegrounds stay Vision-In but are the **last** fill tier. Continue-rebuild picks the lowest hollow **non-PvP** criterion first.

1. **Core world / PvE** — slices 1–9, slice 10 **instances only** (RFC bind/reset/difficulty), 11–15, 17–21, 26–29, and any open Tier A/B gaps for those slices.
2. **Content / scripts** — slices 30–35 (ScriptDevAI, raids, 5-mans, class scripts, classless).
3. **PvP / Battlegrounds (lowest)** — only when tiers 1–2 have no hollow player-visible Milestone/Build and no open Tier A/B gap outside this list:
   - Slice 10 BG half (WSG queue/port, FR-PVP-001)
   - Slice 16 (arena join, OutdoorPvP Hellfire, WSG flags; LFG list is ordinary social if reopened)
   - Slice 22 (honor, titles, duel, `CMSG_TOGGLE_PVP`)
   - Slices 23–25 (arena teams, BG leftover packets, AV/AB/EY, outdoor PvP)
   - Lab `p0_client` / `done` promotion for the above

**Gate exception:** unfinished PvP/BG Milestone/Build (or missing `p0_client` on 10-BG / 16 / 22–25) must **not** block filling a hollow non-PvP slice or continuing content.

## When to open C++

Always, for the current slice’s **behavior** — including `spec_status: deep` packet files. `deep` is the wire layout; CMaNGOS is *when* that packet is sent. If `spec_status: catalog` in [opcodes.yaml](../03-protocol/opcodes.yaml), there is no packet file yet: implement from the listed handler. Do not invent opcodes. Method: [rebuild-method.md](rebuild-method.md). Do not open C++ for Vision-Out (Warden, bots, SOAP/RA) or for systems this slice’s Milestone does not need (vmaps/mmaps, pack assist, ScriptDevAI bosses until slice 30).
