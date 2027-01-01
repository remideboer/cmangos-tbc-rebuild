# TBC 8606 Java server

A Java rebuild of the CMaNGOS TBC server (client build 8606). Two goals: see how far AI can carry a complete rebuild from written specs, and keep a Java single-player server for personal play and tweaking. The work began with Cursor and continues with Claude: see [Development history](#development-history).

Auth (`tbc-auth`) listens on TCP **3724**. World (`tbc-world`) listens on TCP **8085**. The two processes share one MySQL handoff, `account.sessionkey`.

Requires **Java 21** and **Maven 3.9+**.

## At a glance

Three bands. **Live** means a real 8606 client has shown it (`p0_client`). **Wire** means the suite decodes the packet, and the client lab is still open (`p0_junit`). **Out** means this server does not build it. Only the Maven scaffold is `done`.

```mermaid
flowchart TB
  subgraph live [Live on 8606]
    direction LR
    login[Login] --> characters[Characters] --> enterWorld[Enter world]
    hero[Hero class]
  end
  subgraph wire [On the wire]
    direction LR
    combat[Combat and death] --> spells[Spells and auras] --> quests[Quests and vendors]
    social[Group guild mail trade]
    pets[Pets]
    companions[Companions]
  end
  subgraph later [On the wire, later play]
    direction LR
    instances[Instances] --> battlegrounds[Battlegrounds and outdoor PvP]
    bosses[A few boss scripts]
  end
  subgraph out [Not in v1]
    direction LR
    warden[Warden] --- bots[Playerbots] --- soap[SOAP and RA]
  end
  enterWorld --> combat
  enterWorld --> hero
  enterWorld --> companions
  quests --> instances
```

Login through enter world, and the Hero class, are the live clicks. Combat, spells, quests, social, pets, and companions are on the wire. Instances, battlegrounds, and outdoor PvP are on the wire and sit behind the open-world loop. Raid and dungeon pages name bosses; a handful of those scripts run. A full instance clear is still ahead. Voice, the auction-house bot, and client builds other than 8606 sit with the vision-out row.

## Where it stands

Slices 1–4 have been seen on a real 8606 client: SRP6 login, the character screen, and entering the world. The rest of the playable loop is `p0_junit`. `WowClientDouble` and Gherkin decode the same server-to-client bytes the 8606 client uses. A second live client is the lab step that moves a later slice to `p0_client`. [progress.md](progress.md) is the ledger for every slice. From slice 4, a row is `done` only after that live click.

The bands above follow that ledger. Since 23 December 2026, scripted tests in the real client also cover combat, spells, quests, companions and three dungeons, per test case instead of per slice. Their results are in the [client test report](spec/07-rebuild/client-e2e/testrapport.md) (in Dutch).

Warden, playerbots, and SOAP/RA are vision-out for v1.

## How it is built

```mermaid
flowchart LR
  spec[Spec names the packet] --> cmangos[Read the CMaNGOS handler]
  cmangos --> red[Failing test]
  red --> java[Smallest Java change]
  java --> refactor[Refactor on green]
  refactor --> prove[Full test suite]
```

The spec is the gate. Packet files under `spec/` name the opcode, the little-endian fields, and whether a GUID is packed or raw. Opcodes and spell ids are taken from those files and the database.

`mangos-tbc/` is read-only. Its handlers supply the control flow: when a decision happens, and in which order the packets go out. Java keeps that behavior in small types (`Combat`, `SpellEngine`, `CharacterStore`, and the rest). The C++ file layout stays in the C++ tree.

Each behavior starts as a failing test that names the public contract. A client opcode gets Gherkin and `WowClientDouble`. A domain rule gets one JUnit on the type's public method. The smallest production change makes that test pass, and refactor waits until the suite is green. The proof run is the full reactor:

```
mvn -f pom.xml test
```

Run it from this directory. Module boundaries and where new code goes: [docs/architecture.md](docs/architecture.md). The method write-up: [spec/07-rebuild/rebuild-method.md](spec/07-rebuild/rebuild-method.md).

## Development history

The server was built with AI from the first commit on 2 September 2026, in two periods.

- **Cursor, September to 20 December.** First breadth: nearly every slice of the spec was set up within two days, many as stubs, and then filled one packet or effect per commit. Then the aura catalog, the Hero class and companions in October, a refactoring that the owner began after inspecting the code and that Fable 5.1, a Claude model, planned and partly did, and repairs to what turned up while playing.
- **Claude, from 21 December.** First depth: spells and scripts that passed the suite but did nothing in the game were found and repaired. Then dungeons, companions as a full party, Docker, and a data model of our own.

The rebuild began from the spec alone. When Composer, the first model in Cursor, kept choosing inefficient solutions, the owner made CMaNGOS the baseline, with a better method where possible. Since then the core is the same: the spec as gate, CMaNGOS for the control flow, a failing test first. The proof changed too. A green suite was enough at first; now scripted tests in the real 8606 client show what the player sees.

The owner decided to continue with Claude because of the higher quality of its work: it goes about the work more like a developer and seems to reason from a broader perspective, where Cursor often repeated the same mistakes and left messy code. The commit history fits that judgement but does not prove it, since the two periods differ in starting point and method.

Phases, figures and the reasoning: [docs/development-history.md](docs/development-history.md).

## Standard play (8606)

What a TBC client already expects, in the order a player meets it. Coverage below is `p0_junit` unless the line names a live client.

- **Login and characters.** SRP6, realm list, create, enum, delete, enter world, movement, and chat. Live client through enter world (slices 1–4).
- **Combat and death.** Melee, chase, loot, experience, level-up, regen, ghost, and graveyard.
- **Spells.** Cast bar, global cooldown, cooldowns, and aura icons. The aura catalog through id 261 is on the wire.
- **World.** Quests, vendors, trainers, gossip, taxi, bank, weather, and spawns.
- **Social.** Group, guild, mail, trade, auction, and channels.
- **Instances, battlegrounds, and outdoor PvP.** On the wire. Day-to-day play on this server is the open world.
- **Path and sight.** Movement maps and vmaps. A step stops at world models and doodads. Aggro and a straight chase use that same block, plus a floor between the two heights, so a cave ceiling is not a target.

## Custom

Personal additions on top of the 8606 loop.

- **Hero** (class id 6). A classless character with its own starting stats. Three power bars come from the HeroPowerBars addon. Each class trainer has an unlock quest before that class's spells appear. Seen on the lab client (slice 35, `p0_client`).
- **Companions.** An offline alt summoned as a pet, off the group list. It follows, stays, and attacks. It eats and drinks from its own bags. Player party auras land on the body and change its stats and ability numbers. It casts a missing buff on itself first, then the owner, other companions, and same-subgroup players, when it can pay the cost (`p0_junit`). **Play** on that bar takes over the alt. Details below.
- **Cross-faction play.** Horde and Alliance start Neutral to each other. On by default. A launcher checkbox turns it off. Details below.
- **Content YAML** under [content/](content/). Spell and class deltas compile to world SQL and a client MPQ. The client shows the change after compile and install. Checklist: [content/README.md](content/README.md).
- **Operator tools.** Three Swing apps beside the servers. The table below is the feature list.

### Play as a companion

Enable **CompanionPartyBar**, summon an offline alt on the same account, and press **Play** on that companion's row. You get the loading screen, then you are that character at the spot where the companion stood, with their bags, spells, and action bars. Your previous character is summoned beside you. Press **Play** on them to switch back.

The swap stays on the same outdoor map. It runs while you are alive, standing, and out of combat. A loading screen is part of the handoff: the 8606 client resets its object manager on `SMSG_NEW_WORLD`, which is what lets the portrait, camera, and unit follow the new character.

```mermaid
sequenceDiagram
  participant You
  participant Bar as CompanionPartyBar
  participant Server
  participant Client as 8606 client
  You->>Bar: Play on Beryl
  Bar->>Server: PlayAs slot
  Server->>Client: TRANSFER_PENDING then NEW_WORLD
  Note over Client: Loading screen
  Client->>Server: WORLDPORT_ACK
  Server->>Client: Enter world as Beryl
  Server->>Client: Summon Alder on her right
  Server->>Bar: Played Beryl
  Bar->>Client: Player-frame name and action bars
```

The people already out stay in the same left-to-right line. Slot 0 stands on your left. Slot 1 stands on your right. After you become the character who was on the left, the old player is on your right, and anyone who stood to their right is still there.

```mermaid
flowchart LR
  subgraph before [Playing as Alder]
    direction LR
    b1[Beryl] --- a1[Alder]
    a1 --- c1[Third]
  end
  subgraph after [After Play on Beryl]
    direction LR
    b2[Beryl] --- a2[Alder]
    a2 --- c2[Third]
  end
```

The stock client still remembers the name and bar icons from the character you picked on the character screen. CompanionPartyBar writes the current name onto the player frame and redraws the bars after **Play**. `/swapcheck` reads that frame name.

### Cross-faction play

Horde and Alliance characters start Neutral with the other side's cities, and those cities are not at war. Stormwind, Ironforge, Darnassus, Exodar, and Gnomeregan are the Alliance cities. Orgrimmar, Thunder Bluff, Undercity, Darkspear, and Silvermoon are the Horde cities. Your own cities stay on their usual standing.

The launcher checkbox **Neutral opposing factions** is on by default. It writes `CrossFactionNeutral` into `conf/local-mangosd.conf`. Restart the world after you change it. Characters who already exist receive the Neutral rows on the next login while the setting is on.

```mermaid
flowchart TD
  login[Login or create]
  login --> rows[Opposing cities visible at Neutral]
  rows --> world[Walk the other faction's towns]
  world --> quest{Parent city still Neutral or better?}
  quest -->|yes| take[Other side's quests are offered]
  quest -->|no| hidden[Those quests stay hidden]
  take --> harm[A quest that kills the other side's friends]
  harm --> drop[That parent city loses standing]
  drop --> quest
```

Guards and quest givers whose hostility is only the other team treat you as Neutral, so you can talk to them. A creature whose template hates every player stays hostile. Two players of opposite teams are Neutral to each other, so neither side aggros on sight. The server tells the client to paint those factions Neutral, which is the yellow nameplate.

Quests limited to the other team's races are offered while that side's parent city is Neutral or better. Alliance quests, including a human-only quest, use Stormwind. Horde quests, including an orc-only quest, use Orgrimmar. The yellow `!` and the gossip list follow that rule. When the city falls below Neutral, those quests close. A quest you already match by your own race is unchanged.

Finishing a quest that kills a creature friendly to the other team lowers that parent city. The loss is the quest's positive reputation reward, or 100 when the quest grants none.

A companion uses the character it represents while this setting is on. A Horde alt in Elwynn is Neutral to Stormwind guards, the same as that Horde character. An Alliance alt keeps the Alliance side. With the setting off, a companion wears your faction and stands on your side.

## Operator tools

Swing apps for this machine. They talk to the same MySQL catalogs as auth and world. Closing the launcher stops auth and world. Admin and the editor keep running.

| App | Feature | What it does |
|---|---|---|
| `tbc-launcher` | Servers | Start, stop, and restart auth (3724) and world (8085). World stops first. `conf/local-realmd.conf` and `conf/local-mangosd.conf` win over the plain conf files. |
| `tbc-launcher` | Logs | Live auth and world panes, 500 lines each, also written to `logs/auth.log` and `logs/world.log`. |
| `tbc-launcher` | Other apps | Opens account admin, the character editor, and the quest editor in their own processes. |
| `tbc-launcher` | Client | Remembers the 8606 exe in `conf/local-launcher.conf`. Starts `wowme.exe` beside `Wow.exe` when that unsigned binary is there. |
| `tbc-launcher` | Realmlist | Settings tab: host and port in `realmlist.wtf` beside the client exe. Other lines stay. Port 3724 is left out. The client reads the file at its next start. The world address the client connects to afterwards comes from `tbcrealmd.realmlist`. |
| `tbc-launcher` | Neutral opposing factions | Checkbox, on by default. Writes `CrossFactionNeutral` into `conf/local-mangosd.conf`. Restart world after a change. |
| `tbc-launcher` | Package | `mvn package` also builds `TbcLauncher.exe` (Launch4j). A jar older than its compiled classes is refused until you package again. |
| `tbc-admin` | Accounts | Lists id, username, role, and expansion from `tbcrealmd.account`. |
| `tbc-admin` | Create | Username (stored uppercase, 16 characters), password with confirm, role, and expansion Classic (0) or TBC (1). |
| `tbc-admin` | Password | Stored only as an SRP6 verifier and salt. Change password writes a new pair. |
| `tbc-admin` | Role | Player, Moderator, Gamemaster, or Administrator. |
| `tbc-admin` | Delete | Removes the account row. Character rows stay. |
| `tbc-editor` | Characters | Search by account or name. Create on an account: name, race, class (the nine TBC classes and Hero), gender, and appearance bytes. Blood elf and draenei need a TBC account. |
| `tbc-editor` | Character edit | Offline only: name, gender, appearance, level through 70, XP, money, map, zone, position, bind point, at-login flags, and cinematic. Revert reloads the saved row. |
| `tbc-editor` | Character delete | Offline only. A guild leader stays. |
| `tbc-editor` | Quest map | Named zone map from the client art, or a height picture when that art is missing. Place giver, turn-in, kill, object, area, route, and note. Move and face one spawn. |
| `tbc-editor` | Quest chain | Graph of the previous quest and the follow-up. Fit and collapse the graph. Search creatures by level, faction, and zone, then use one as giver, turn-in, or kill objective. |
| `tbc-editor` | Draft and publish | A catalog quest opens read-only until you copy it as a draft. Validate, save the draft, and publish YAML under `content/quests/published`. |
| `tbc-editor` | NPC look | Name, race, creature type, gear, and faction apply to every NPC of that entry. Position applies to the one spawn. Save writes the map changes. |

## Lab

1. MySQL with `tbcrealmd`, `tbcmangos`, `tbclogs` (mangos-tbc SQL + `tbc-db/InstallFullDB.sh`), and an empty database `tbcgame` for the characters: `CREATE DATABASE tbcgame DEFAULT CHARACTER SET utf8mb4;`. The world makes the tables. Characters of before: [docs/game-database.md](docs/game-database.md).
2. Extract `DataDir` (`dbc/`, `maps/`) from a legal 2.4.3 client. Do not commit it.
3. Stop CMaNGOS if it holds the same ports.
4. Copy `conf/realmd.conf.dist` → `conf/realmd.conf` and `conf/mangosd.conf.dist` → `conf/mangosd.conf`. Connection string: `host;port;user;password;database`.
5. Client `realmlist.wtf`: `SET realmlist <auth-ip>`, or use the Settings tab of the launcher.

## Run in Docker

`docker compose up -d --build` starts MySQL, auth and world together and fills the databases the first time.
Settings, taking over existing characters, and daily commands: [docker/README.md](docker/README.md).

## Build and run

From this directory:

```
mvn -q package
java -jar tbc-auth/target/tbc-auth-0.1.0-SNAPSHOT.jar conf/realmd.conf
java -jar tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar conf/mangosd.conf
```

Start MySQL, then auth, then world.

## Tests

```
mvn -q test
```

That run is the wire and domain proof. It does not launch the official client. From slice 4, [progress.md](progress.md) records a live 8606 click separately from a green suite.

## Read next

- [progress.md](progress.md) — slice status
- [docs/architecture.md](docs/architecture.md) — modules and packages
- [docs/development-history.md](docs/development-history.md) — how the server was built, and with which tools
- [docs/test-account.md](docs/test-account.md) — login `tester` with ready-made characters for client tests
- [spec/](spec/) — the spec that gates the rebuild
- [spec/07-rebuild/test-plan.md](spec/07-rebuild/test-plan.md) — what `p0_junit` and `p0_client` mean
