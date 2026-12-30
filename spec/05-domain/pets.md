# Pets, stables, totems

Hunter pets, warlock demons, guardians, minipets, charm/possess, and shaman totems. Packets: [pet.md](../03-protocol/packets/pet.md). Summon effect **56** `SPELL_EFFECT_SUMMON_PET`.

Actors: player (owner), `Pet` / `Totem` creatures, stable-master NPC.

## Invariants

- One **current** controlled pet (`PET_SAVE_AS_CURRENT` slot 0) plus up to **`MAX_PET_STABLES = 2`** hunter stable slots.
- Only `HUNTER_PET` uses the stable and rename/unlearn/loyalty/happiness.
- `SUMMON_PET` (warlock) always matches owner level; hunter pet cannot exceed owner level.
- Totems occupy four exclusive slots; replacing a slot unsummons the previous totem.
- Action bar has **10** indices (`ACTION_BAR_INDEX_START..END`). Spell slots 3–6.
- Missing owner or dead owner: totem unsummons; pet follows `RemovePet` save mode.

```mermaid
flowchart TB
  spell[SUMMON_PET / tame]
  current[slot 0 current]
  stable[slots 1-2]
  totem[4 totem slots]
  spell --> current
  current --> stable
  spell --> totem
```

## Pet types (`PetType`)

| Value | Name | Persist | Notes |
|-------|------|---------|-------|
| 0 | `SUMMON_PET` | `character_pet` while summoned | Warlock demons; dismiss despawns; no hunter stable |
| 1 | `HUNTER_PET` | always (unless abandon) | Tame, loyalty, happiness, rename once, unlearn |
| 2 | `GUARDIAN_PET` | no | Temporary; `PetAI`/`GuardianAI` |
| 3 | `MINI_PET` | no | Companion; not combat |

## Summon / dismiss / death

`Spell::EffectSummonPet`: create or reload `character_pet` for that owner. Hunter tame creates `HUNTER_PET` with rename flag. The wild beast is despawned (`ForcedDespawn`): it is gone for everybody at once, its spawn fills again after its own respawn time, and one that a script summoned stays away.

A tamed beast is called after its family, as named in column 8 (enUS) of `CreatureFamily.dbc` ("Cat"), and after the creature itself only when that family has no name (`Pet::CreateBaseAtCreature`). A beast that was saved keeps the name it was saved with. The hunter names it once: the server sets the name, clears `UNIT_CAN_BE_RENAMED` and renews `UNIT_FIELD_PET_NAME_TIMESTAMP` on the body in the world, and tells everybody near, whose client then asks for the name again.

Dismiss command (`COMMAND_DISMISS`): hunter pets ignore it (client uses spell **2641** Dismiss Pet → `Unsummon` current). Warlock: `ForcedDespawn`. Charm: `BreakCharmOutgoing`.

Player death: `RemovePet(PET_SAVE_REAGENTS)` (slice 17). Mount / taxi: temporary unsummon (`GetTemporaryUnsummonedPetNumber`); restable as current when landing.

### Pets of NPCs

`spell/PetBodies.summon`, `SummonProperties`, `SummonLevels`; sources `Spell::EffectSummonType`, `DoSummonPet`, `DoSummonGuardian`, `EffectSummonPet`, `Creature::SelectLevel`, `Pet::Update`.

| Called with | Side | Level |
|---|---|---|
| effect 28, SummonProperties group 2 (only property 67: Summon Imp 11939 and the like); effect 56 | faction of the NPC | that of the NPC + `EffectMultipleValue`, at least 1 |
| effect 28, group 1, title pet or guardian (property 61) | faction of the NPC | that of the NPC within MinLevel and MaxLevel; `EffectMultipleValue` only counts when it is not above 0 |
| effect 28, group 1, another title | faction of the NPC | template |
| effect 28, group 0 (wild) | template | template |

- `creature_template` cannot be used as it is: Imp Minion 12922 is level 46 and faction 90 there, hostile to everybody, also when a trainer of level 8 calls it.
- Pets and guardians take PvP and the immunity to players and NPCs from the NPC. They fight whoever the NPC fights.
- An NPC has one pet of property 67 at a time. Out of a fight a pet or guardian leaves once the body of its NPC is gone.
- Not built: they stay where they were called and do not walk along with an NPC that moves.

Hunter pet “broken”: empty `SMSG_PET_BROKEN` when loyalty/happiness collapse forces despawn.

### Living with a hunter pet

| What | Rule |
|------|------|
| Happiness | 0 to 1,000,000, a mood per 333,000; damage dealt 75, 100 or 125 percent |
| Hunger | every 7.5 s, more in combat and less the more loyal it is; a meal (1539) gives happiness every 2 s and ends in combat |
| Feed Pet (6991) | the food must be in the diet of the family (`CreatureFamily.dbc`) and at most 14 levels below the pet |
| Loyalty | six levels; points every 12 s by mood and from kills; an unloved pet at the lowest level leaves (`SMSG_PET_BROKEN`) |
| Training points | level x (loyalty - 1), minus what its lessons cost (`SkillLineAbility.dbc`); shown negated in `UNIT_TRAINING_POINTS` |
| Call Pet | without a beast `NO_PET`, a dead one `PETTAME_DEAD`, one that is out `ALREADY_HAVE_SUMMON` |
| Revive Pet | without a beast `NO_PET`, a living one that is away `PETTAME_NOTDEAD`, one that is out `ALREADY_HAVE_SUMMON` |
| Unlearn | gossip option 17: 10 silver, 50 silver, 1 gold, then 1 gold more each time up to 10 gold; 10 silver again after a day |
| Companion out | the own pet stays, with the pet bar; see "Own pet and companions" |

### Own pet and companions

Own feature, see `docs/features/own-pet-with-companion.md`. The client knows one pet: `UNIT_FIELD_SUMMON` and one pet bar.

| Out | `Player.pet`, `UNIT_FIELD_SUMMON` and bar | `Player.waitingPet` |
|-----|------|------|
| Own pet, with or without companions | own pet | none |
| Companions only | the first companion; for a hunter with a beast that is away the field is 0 | the own pet when it was dismissed or is still to come back |

`PLAYER_FIELD_BYTE_CONTROLLING_PET` is on for an own pet only. Client 8606 refuses some casts itself, without a word to the
server: Tame Beast while that bit is on, and effect 55 or 56 or an aura of charm or possession while `UNIT_FIELD_CHARM` or
`UNIT_FIELD_SUMMON` is filled, unless the spell dismisses the pet first (AttributesEx 1: the demons, Enslave Demon, Mind
Control; not Call Pet).

`CompanionService.settle` looks at this after each step. While a companion acts, `CompanionService.acting` puts it in
`Player.pet` and the own pet in `waitingPet`, so rules about the own pet ask `Player.ownPet()`, or `controlledPet()` when an
enslaved creature counts too.

### Creatures under control (Enslave Demon, Mind Control)

`Unit::TakeCharmOf` / `Unit::Uncharm`, in `spell/Enslaving` (the cast) and `world/Enslaved` (the rest).

| What | Rule |
|------|------|
| Level | the value of the effect with the levels of the caster; above that `HIGHLEVEL` |
| Own demon | the ranks of Enslave Demon send it away and let go of the last enslaved one, also when resisted |
| Meanwhile | `UNIT_FIELD_CHARM` and `CHARMEDBY`, the faction of the player, the pet bar with `CharmedSpellList`, or else `creature_template_spells`; no talents or stats of the owner; summoning a pet gives `ALREADY_HAVE_CHARM` |
| It ends | with the aura, the dismiss button, death of either, another map, more than the visible distance, or logout |
| Then | it goes for its former master when it can, else home; it stays a creature of the world, so a dead one has loot and respawns |

Choice of the rebuild: with a companion out the cast gives `ALREADY_HAVE_SUMMON`, and
a companion that is called sets the demon free. Not built: the charm that breaks early by chance.

`Unit::TakePossessOf` (Mind Control, aura 2) adds to this:

| What | Rule |
|------|------|
| Movement | the client moves the creature (`session/PossessedMover`, session-misc.md); the priest stands still |
| Bar | attack on button 1, spells from button 4; no stance, no follow, nothing on automatic |
| It ends | also with the channel, which ends when the aura is dispelled |

Eyes of the Beast (aura 128) does the same with the own pet, which stays a pet with its own bar. Not built: units around
the creature that are out of sight of the player itself; possession of another player; the summoned eyes (Kilrogg).

## Action bar and AI

`CharmInfo` holds bar + command (`STAY/FOLLOW/ATTACK/DISMISS`) + react (`PASSIVE/DEFENSIVE/AGGRESSIVE`). `PetAI` follows command state: stay at saved xyz, follow owner, attack victim.

Autocast: `ACT_ENABLED` vs `ACT_DISABLED` on spell buttons; `CMSG_PET_SPELL_AUTOCAST` toggles.

## Hunter stable

`m_stableSlots` (bought, 0–2). Buy via `StableSlotPrices.dbc` at a stable master. `CMSG_STABLE_PET` finds the lowest free slot in `[1, m_stableSlots]` and `Unsummon(that slot)`. Unstable loads `character_pet` by `id` (pet number) and may swap the current pet into the vacated slot.

`CMSG_STABLE_REVIVE_PET` is a stub (no-op).

## Totems

`Unit::m_TotemSlot[4]`. Summon selects slot from totem spell; duration from spell; owner-race display override. `CMSG_TOTEM_DESTROYED` unsummons that slot. Totem AI is `TotemAI` (plugin selectAI).

## Persistence

`character_pet`: `id` (pet number), `entry`, `owner`, `modelid`, `CreatedBySpell`, `PetType`, `level`, `exp`, `Reactstate`, `loyaltypoints`, `loyalty`, `xpForNextLoyalty`, `trainpoint`, `name`, `renamed`, `slot` (`PetSaveMode`), health/mana/happiness, `savetime`, unlearn cost/time, `abdata` (action bar), `teachspelldata`.

`character_pet_declinedname`: five Russian cases for the pet number.

`characters.stable_slots` (or player field) is `m_stableSlots`.

## 8606 mapping

Bar init after summon: `SMSG_PET_SPELLS`. Hide: same opcode with guid 0. Stable UI: `MSG_LIST_STABLED_PETS`. Failures: `SMSG_PET_TAME_FAILURE` / `SMSG_STABLE_RESULT`.

## Source

- `mangos-tbc/src/game/Entities/Pet.cpp`, `Pet.h`, `PetAI.cpp`, `Totem.cpp`
- `mangos-tbc/src/game/Entities/PetHandler.cpp`, `NPCHandler.cpp` stable
- `mangos-tbc/src/game/Spells/SpellEffects.cpp` `EffectSummonPet`
- `mangos-tbc/sql/base/characters.sql` `character_pet`
