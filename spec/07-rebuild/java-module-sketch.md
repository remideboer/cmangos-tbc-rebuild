# Java module sketch

Suggestion only. The spec is language-agnostic.

## Processes

Two JARs (or two Spring Boot apps): `tbc-auth` and `tbc-world`. Shared Maven module `tbc-common` (GUID, packed GUID, ByteBuffer, SRP6, config, JDBC).

## Packages (`tbc-world`)

```
org.tbc.world
  net.wow8606     # headers, AuthCrypt, opcode codecs, WorldSocket
  session         # Session, packet queue, status
  world           # World, timers, tick loop
  entity          # Guid, Entity, Unit, Player, Creature, Item
  map             # MapManager, Map, Grid, visibility
  spell           # Spell, Aura, effects registry
  combat          # Threat, melee
  ai              # EventAI, MotionMaster
  script          # ScriptName registry, dbscripts
  persist         # DAOs for four databases
  content         # ObjectMgr, DbcStore
  social          # chat, group, guild
  pvp             # BG, arena, outdoor
```

`tbc-auth`:

```
org.tbc.auth
  net              # AuthSocket commands
  srp6             # port of SRP6.cpp
  persist          # account, realmlist
```

## Stack choices (non-normative)

| Concern | Option |
|---------|--------|
| IO | Netty (length-field frames are custom — write a `ByteToMessageDecoder` for 6-byte headers) |
| Tick | Single `ScheduledExecutorService` at 50 ms **or** a dedicated thread with sleep (closer to CMaNGOS) |
| DB | HikariCP + jOOQ/MyBatis; keep SQL close to CMaNGOS for tbc-db compatibility |
| BigInt | `java.math.BigInteger` for SRP |
| HMAC/SHA1 | `javax.crypto.Mac` HmacSHA1 |
| Zlib | `java.util.zip.Deflater` for compressed updates |
| Navmesh | JNI to Detour later; slice 4 can skip NPC pathing |

## ByteBuffer

Port `src/shared/Util/ByteBuffer.h` (LE, packed GUID, string with null). All codecs depend on it.

## Do not

- Use Java serialization on the wire.
- Put world opcodes on the auth port.
- Share a heap between auth and world (keep two processes like CMaNGOS).

## Testing

- Unit: SRP6 against CMaNGOS test vectors (create account in C++ tool, log in from Java).
- Unit: AuthCrypt encrypt/decrypt roundtrip with known `K`.
- Client: slices in [implementation-order.md](implementation-order.md).
