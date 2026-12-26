# Death, corpse, spirit healer

Player death, ghost, corpse reclaim, spirit healer, and resurrect request. Domain: [combat-and-threat.md](../../05-domain/combat-and-threat.md). Corpse GUIDs and NPC GUIDs on this path are **raw uint64**.

All integers little-endian. `CORPSE_RECLAIM_RADIUS = 39` yd. Reclaim delays (seconds): **30 / 60 / 120** for death-counts 0 / 1 / 2 (`MAX_DEATH_COUNT = 3`). Period between counts: `DEATH_EXPIRE_STEP = 5` minutes.

```mermaid
flowchart TB
  die[KillPlayer]
  timer[deathTimer 6 min]
  rel[CMSG_REPOP_REQUEST]
  ghost[BuildPlayerRepop]
  gy[RepopAtGraveyard]
  reclaim[CMSG_RECLAIM_CORPSE]
  spirit[CMSG_SPIRIT_HEALER_ACTIVATE]
  die --> timer
  timer --> rel
  rel --> ghost
  ghost --> gy
  gy --> reclaim
  gy --> spirit
```

## Kill (server)

`Player::KillPlayer`: root, death state `CORPSE`, `PLAYER_FIELD_BYTE_RELEASE_TIMER` on **non-instance** maps, `m_deathTimer = 6 × MINUTE` ms. No corpse yet (player may still be falling). On world tick, if the timer expires on a continent: `BuildPlayerRepop` + `RepopAtGraveyard`. Equipped durability **10%** (`DurabilityLossAll(0.10, inventory=false)`) when a player is killed (PvP/PvE).

Ghost spells on release: **8326** (`SPELL_AURA_GHOST`). Night elf also **20584** (wisp).

## Release spirit

### `CMSG_REPOP_REQUEST` (`0x15A`)

| Field | Type |
|-------|------|
| unk | uint8 | skipped |

Ignore if alive or already `PLAYER_FLAGS_GHOST`. If `JUST_DIED` (killed this tick, not yet updated): `KillPlayer` first. Then `RemovePet(PET_SAVE_REAGENTS)`, `BuildPlayerRepop`, `RepopAtGraveyard`.

`BuildPlayerRepop`: create `Corpse` at the death position (`CORPSE_RESURRECTABLE_PVP` if `PLAYER_EXTRA_PVP_DEATH`), map-add, health **1** VALUES, `UNIT_FIELD_BYTES_1` stand + `UNIT_BYTE1_FLAG_ALWAYS_STAND`, unroot if not immobilized (`SMSG_FORCE_MOVE_UNROOT`), `SendCorpseReclaimDelay`, `FailQuestsOnDeath`. `ResurrectPlayer` clears ALWAYS_STAND and unroots.

`RepopAtGraveyard`: closest `WorldSafeLocs` for the team (`GetClosestGraveYard`: area `game_graveyard_zone` AREALINK, then **zone** AREALINK, then map MAPLINK). Need-fly zone or on a transport while dead: resurrect 50% HP and bones first. Teleport to the grave. If still dead: `SMSG_DEATH_RELEASE_LOC`.

### `SMSG_DEATH_RELEASE_LOC` (`0x378`)

Minimap spirit-healer pin. Clear on resurrect: map **−1**, xyz 0.

| Field | Type |
|-------|------|
| mapId | uint32 | grave map, or `uint32(-1)` to hide |
| x, y, z | float | |

### `SMSG_CORPSE_RECLAIM_DELAY` (`0x269`)

| Field | Type |
|-------|------|
| delayMs | uint32 | `delaySeconds × 1000` |

Login while dead also sends this ([login-burst.md](login-burst.md)). Config `Death.CorpseReclaimDelay.PvP` / `.PvE` (default true) enable the 30/60/120 ladder; else delay 0.

## Corpse query / reclaim

### `MSG_CORPSE_QUERY` (`0x216`)

C2S empty.

S2C if no corpse: uint8 **0**.

S2C if found:

| Field | Type |
|-------|------|
| found | uint8 | `1` |
| mapId | int32 | display map (dungeon corpse uses `ghost_entrance_map` + xy from `Map.dbc`, z from terrain) |
| x, y, z | float | |
| corpseMapId | uint32 | actual corpse map |

### `CMSG_RECLAIM_CORPSE` (`0x1D2`)

| Field | Type |
|-------|------|
| corpse | uint64 | **raw** |

Must be ghost, not in arena, corpse exists, reclaim delay elapsed (`ghostTime + delay`), within **39** yd. `ResurrectPlayer`: **100%** HP in a BG, else **50%**. Then `SpawnCorpseBones` (corpse → bones). No resurrection sickness on this path.

## Resurrect request (spell / other player)

### `SMSG_RESURRECT_REQUEST` (`0x15B`)

| Field | Type |
|-------|------|
| caster | uint64 | **raw** |
| nameLen | uint32 | `strlen(name)+1` |
| name | string | |
| isSpiritHealer | uint8 | |
| noResTimer | uint8 | CMaNGOS `EffectResurrect` writes `!HasAttribute(SPELL_ATTR_EX3_NO_RES_TIMER)`: `1` unless the spell has it. Not checked in the client |

### `CMSG_RESURRECT_RESPONSE` (`0x15C`)

| Field | Type |
|-------|------|
| caster | uint64 | **raw** |
| status | uint8 | `0` decline, else accept |

Decline: `clearResurrectRequestData`. Accept: must match pending guid; teleport to caster if a player, then `ResurrectPlayer(0)` and set HP/mana from the request. Bones spawned.

## Spirit healer

Gossip option casts spell **17251** → `SMSG_SPIRIT_HEALER_CONFIRM` (**raw** healer guid). Client then sends activate.

### `CMSG_SPIRIT_HEALER_ACTIVATE` (`0x21C`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** `UNIT_NPC_FLAG_SPIRITHEALER` |

`ResurrectPlayer(0.5, applySickness=true)`, `DurabilityLossAll(0.25, inventory=true)`, bones, teleport to the graveyard nearest the **corpse** if that differs from the ghost’s grave.

Resurrection sickness: spell **15007**. Config `Death.SicknessLevel` default **11**. Level &lt; 11: none. Level 11–19: duration `(level − 10) × 1` minute. Level ≥ 20: 10 minutes.

### `SMSG_SPIRIT_HEALER_CONFIRM` (`0x222`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** |

## Self-res

### `CMSG_SELF_RES` (`0x2B3`)

Empty. If `PLAYER_SELF_RES_SPELL` is set, cast that spell (triggered none) and clear the field (soulstone / reincarnation).

## Instance corpse

Entering a dungeon while ghost: corpse must be in that instance chain (`CheckAndRevivePlayerOnDungeonEnter`); else area-trigger message. Success: resurrect 50% and bones at the entrance.

## Persistence

`corpse` table (`characters.sql`). `character.death_expire_time` feeds the reclaim ladder across sessions.

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp` (`HandleRepopRequestOpcode`, `HandleReclaimCorpseOpcode`, `HandleResurrectResponseOpcode`)
- `mangos-tbc/src/game/Entities/QueryHandler.cpp` (`HandleCorpseQueryOpcode`)
- `mangos-tbc/src/game/Entities/NPCHandler.cpp` (`HandleSpiritHealerActivateOpcode`, `SendSpiritResurrect`)
- `mangos-tbc/src/game/Entities/Player.cpp` (`KillPlayer`, `BuildPlayerRepop`, `RepopAtGraveyard`, `ResurrectPlayer`, `SendCorpseReclaimDelay`, `SendResurrectRequest`)
- `mangos-tbc/src/game/Entities/Corpse.h` (`CORPSE_RECLAIM_RADIUS`)
- `mangos-tbc/src/game/Spells/SpellHandler.cpp` (`HandleSelfResOpcode`)
- `mangos-tbc/src/game/Spells/SpellEffects.cpp` (dummy 17251)
