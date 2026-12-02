# Update fields (build 8606)

Auto-generated layout from `src/game/Entities/UpdateFields.h` via [update-fields.yaml](update-fields.yaml) (`python spec/03-protocol/_gen_update_fields.py`). The client has a matching table; **offsets must not change**.

Each field is a 32-bit slot. 64-bit values occupy two consecutive slots (GUID = 2). “Size” in the header comments is in slots.

## Type ends (slot counts)

| Object | First extra slot | End exclusive |
|--------|------------------|---------------|
| Object | 0 | `OBJECT_END = 0x0006` |
| Item | `OBJECT_END` | `ITEM_END = OBJECT_END + 0x0036` |
| Container | `ITEM_END` | `CONTAINER_END = ITEM_END + 0x004A` |
| Unit | `OBJECT_END` | `UNIT_END = OBJECT_END + 0x00E4` |
| Player | `UNIT_END` | `PLAYER_END = UNIT_END + 0x054E` |
| GameObject | `OBJECT_END` | `GAMEOBJECT_END = OBJECT_END + 0x0014` |
| DynamicObject | `OBJECT_END` | `DYNAMICOBJECT_END = OBJECT_END + 0x000A` |
| Corpse | `OBJECT_END` | `CORPSE_END = OBJECT_END + 0x0022` |

Player total slots = `PLAYER_END` = `0x0006 + 0x00E4 + 0x054E` = **0x0638** (1592 uint32s).

## Object (all types)

| Name | Offset | Slots | Type |
|------|--------|-------|------|
| `OBJECT_FIELD_GUID` | 0x0000 | 2 | LONG (GUID) |
| `OBJECT_FIELD_TYPE` | 0x0002 | 1 | type mask |
| `OBJECT_FIELD_ENTRY` | 0x0003 | 1 | template id (0 for players) |
| `OBJECT_FIELD_SCALE_X` | 0x0004 | 1 | float |
| `OBJECT_FIELD_PADDING` | 0x0005 | 1 | |

`TYPEID`: Object=0, Item=1, Container=2, Unit=3, Player=4, GameObject=5, DynamicObject=6, Corpse=7.

`OBJECT_FIELD_TYPE` is a bitmask of those type ids (player includes object+unit+player bits).

## Unit (subset)

| Name | Rel. offset | Meaning |
|------|-------------|---------|
| `UNIT_FIELD_CHARM` … `CHANNEL_OBJECT` | 0x00–0x0F | GUIDs (2 slots each) |
| `UNIT_FIELD_HEALTH` / `MAXHEALTH` | 0x10 / 0x16 | DYNAMIC visibility |
| `UNIT_FIELD_POWER1–5` / `MAXPOWER1–5` | 0x11–0x15 / 0x17–0x1B | mana, rage, focus, energy, happiness |
| `UNIT_FIELD_LEVEL` | (see header) | |
| `UNIT_FIELD_FACTIONTEMPLATE` | | |
| `UNIT_FIELD_BYTES_0` | race, class, gender, power type | |
| `UNIT_FIELD_DISPLAYID` / `NATIVEDISPLAYID` | | |
| `UNIT_FIELD_FLAGS` / `FLAGS_2` | | |
| `UNIT_FIELD_AURA*` | aura slots | |
| `UNIT_END` | 0x00E4 relative to OBJECT_END | |

Full list: [update-fields.yaml](update-fields.yaml) (`object: UNIT`). Do not copy offsets by hand.

## Player (subset)

Player fields start at `UNIT_END`. Notable:

- `PLAYER_FLAGS`, `PLAYER_GUILDID`, `PLAYER_BYTES` (appearance)
- `PLAYER_QUEST_LOG_1_1` … `_25_4` — 25 quest log rows × 4 slots
- `PLAYER_VISIBLE_ITEM_1_*` … `_19_*` — equipment display
- Inventory, skills, farsight, combopoints, etc. through `PLAYER_END`

Full list: [update-fields.yaml](update-fields.yaml) (`object: PLAYER`). Do not compact or reorder.

## Visibility flags (comments in header)

| Flag | Who receives the field |
|------|------------------------|
| PUBLIC | Everyone who sees the object |
| PRIVATE / OWNER_ONLY | Owner |
| PARTY_ONLY / GROUP_ONLY | Group |
| DYNAMIC | Depends on observer (health for enemies vs self) |

Rebuild: send PUBLIC to all in-range; OWNER_ONLY only to the owning session.

## SMSG_UPDATE_OBJECT

Create / values / out-of-range block layouts, compression, and create-self flags: [packets/update-object.md](packets/update-object.md).

Machine-readable offsets: [update-fields.yaml](update-fields.yaml) (regenerate with `_gen_update_fields.py`).

## Packed GUID

`appendPackGUID`:

- First byte: bitmask of which of the 8 GUID bytes are non-zero
- Then those non-zero bytes in order (low to high)

Empty guid → single `0x00`.

## Rebuild

Treat [update-fields.yaml](update-fields.yaml) as the normative table (generated from `UpdateFields.h`). A Java rebuild should generate constants from the YAML rather than hand-typing 1500 offsets.
