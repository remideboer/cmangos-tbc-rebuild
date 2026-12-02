# Talents

`Talent.dbc` / `TalentTab.dbc`. No extra GUID. Domain: [session-and-player.md](../../05-domain/session-and-player.md).

All integers little-endian.

## Learn

### `CMSG_LEARN_TALENT` (`0x251`)

| Field | Type |
|-------|------|
| talentId | uint32 | `Talent.dbc` id |
| requestedRank | uint32 | 0-based rank |

`Player::LearnTalent`. Spends talent points; teaches the rank spell. In-world: `SMSG_LEARNED_SPELL` (`0x12B`, uint32 spell id). If a pet exists, recast owner talent auras on the pet.

Prereqs (tab points, previous rank, talent points remaining) live in `LearnTalent` — fail silently (no extra opcode) if illegal.

Wipe: `MSG_TALENT_WIPE_CONFIRM` (`0x2AA`) at a trainer — catalog beyond this slice’s milestone.

## Source

- `mangos-tbc/src/game/Entities/SkillHandler.cpp`
- `mangos-tbc/src/game/Entities/Player.cpp` (`LearnTalent`, `SMSG_LEARNED_SPELL`)
