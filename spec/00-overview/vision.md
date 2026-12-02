# Vision

## What this system is

A **TBC 2.4.3 game service** that the official Windows client can log into without patches. Players authenticate, pick a realm, create characters, enter Azeroth and Outland, fight, quest, group, and persist progress.

The service is two processes plus MySQL plus extracted client data:

- **Auth process** (`realmd`) — SRP6 logon and realm list on TCP 3724.
- **World process** (`mangosd`) — game simulation and world protocol on TCP 8085.
- **MySQL** — four databases (login, world, characters, logs).
- **DataDir** — `dbc/`, `maps/`, `vmaps/`, `mmaps/` extracted from the 2.4.3 client.

There is **no socket IPC** between auth and world. They share the login database (`account.sessionkey`, `realmlist`).

## Goals of a rebuild

1. A real 2.4.3 client reaches the character screen, enters the world, moves, and chats.
2. Domain logic is expressed in a modern, language-agnostic model (entities, maps, spells), not as a copy of C++ class layout.
3. The 8606 protocol is an **adapter** around that model: packet codecs, update fields, AuthCrypt.
4. World content is **reused**: same `tbc-db` schema and rows, same DBC/map files.
5. Scripting is a **plugin**: EventAI and dbscripts stay data-driven; ScriptName bosses can be Java (or any language) later.

## Non-goals of v1

- Matching CMaNGOS C++ internals, singletons, or thread model exactly.
- Copying CMaNGOS C++ ScriptDevAI bodies (fight algorithms live in `spec/05-domain/scripts/`).
- Re-authoring creature/quest/loot data.
- Playerbots, Warden, SOAP remote admin, extractors.
- Supporting other client builds (5875, WotLK, etc.). realmd in CMaNGOS accepts extra builds; this spec targets **8606 only**.

## Success definition

A rebuild is successful when:

- Official 2.4.3 client logs in via SRP6 and sees the realm.
- Character create/enum/login works and the avatar appears in the starting zone.
- Nearby creatures/players are visible; movement and chat work.
- Combat, loot, and a trivial quest work.
- Restarting the world process restores the same character state from MySQL.
- Further systems can be added by following this spec without inventing a new protocol.

## Design stance

| Concern | Stance |
|---------|--------|
| Client | Official 2.4.3 only; do not require a custom client |
| Protocol | Documented adapter; implement byte-for-byte for listed packets |
| Domain | Clean types (Player, Unit, Map, SpellCast) independent of C++ |
| Data | Reuse tbc-db + extracted assets; do not invent a new schema in v1 |
| Scripts | Interpreter + registry, not a port of every C++ script |
| Language | Spec is language-agnostic; Java is a suggested first implementation |
