# DBC and map files (build 8606)

Client data the world process loads from `DataDir`. Extract with the CMaNGOS tools from a 2.4.3 client. Column layouts below match `DBCStructure.h` + `DBCfmt.h`. Do not invent extra required columns.

CMaNGOS load entry: `LoadDBCStores` in `DBCStores.cpp`. Some tables that exist as DBC in the client are loaded from **MySQL** instead (see below).

## WDBC header

Every file is little-endian. Loader: `DBCFileLoader.cpp`.

| Offset | Type | Name |
|--------|------|------|
| 0 | uint32 | magic `WDBC` = `0x43424457` |
| 4 | uint32 | `recordCount` |
| 8 | uint32 | `fieldCount` |
| 12 | uint32 | `recordSize` (bytes per record) |
| 16 | uint32 | `stringBlockSize` |

Then `recordCount × recordSize` bytes of records, then the string block (`stringBlockSize` bytes). String fields in records are **uint32 offsets** into that block (0 = empty string).

## fmt alphabet (`DBCfmt.h` / `FieldFormat`)

CMaNGOS maps each DBC column with one character. **Skipped columns are not stored** in the C++ struct.

| Char | Name | Stored | Size in file |
|------|------|--------|----------------|
| `n` | index id (`FT_IND`) | yes, uint32; also the lookup key | 4 |
| `i` | int (`FT_INT`) | yes, uint32 | 4 |
| `f` | float | yes | 4 |
| `s` | string | yes, pointer into string block | 4 (offset) |
| `x` | skip (`FT_NA`) | **no** | 4 |
| `X` | skip byte | no | 1 |
| `b` | uint8 | yes | 1 |
| `d` | sort key | not copied into the struct | 4 |

`i` and `n` are both integers on disk. Locale name arrays that are `x` in fmt must not be treated as required.

## Slice 4 minimum (enter world / move / chat)

A rebuild can log in, see terrain, move, and chat with:

| File | fmt symbol | Slice-4 fields |
|------|------------|----------------|
| `ChrRaces.dbc` | `ChrRacesEntryfmt` | `RaceID`, `FactionID`, `model_m` / `model_f`, `TeamID`, `CinematicSequence`, `expansion` |
| `ChrClasses.dbc` | `ChrClassesEntryfmt` | `ClassID`, `powerType`, `spellfamily` |
| `Map.dbc` | `MapEntryfmt` | `MapID`, `map_type`, `addon`; continent test `MapID` in `{0, 1, 530}` |
| `AreaTable.dbc` | `AreaTableEntryfmt` | `ID`, `mapid`, `zone`, `flags`, `area_name[16]`, `team` |
| `FactionTemplate.dbc` | `FactionTemplateEntryfmt` | `ID`, `faction`, masks, 4 enemy + 4 friend ids |
| Spell data | SQL | client has `Spell.dbc`; CMaNGOS serves spells from `spell_template`. Slice 4 may stub unused ids; still send starter spell ids from `playercreateinfo_spell` |
| `maps/` tiles | (not DBC) | ADT/WDT for the **starting continent** (0 Eastern Kingdoms and/or 1 Kalimdor). Without maps the client shows a void and movement fails |

Optional for a prettier first zone: `CharStartOutfit.dbc`, `CharSections.dbc`, `CreatureDisplayInfo.dbc` (if any NPC creates are sent), `WorldMapArea.dbc`.

`vmaps/` / `mmaps/` are not required to *enter* the world; LOS and NPC pathing need them later.

Create-self field mapping from these DBCs: [packets/create-self.md](packets/create-self.md).

### `ChrRaces.dbc`

fmt: `nxixiixxixxxxissssssssssssssssxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxi`

| Member | Column | Type | Slice-4 use |
|--------|--------|------|-------------|
| `RaceID` | 0 | `n` | create/enum race id |
| `FactionID` | 2 | `i` | → `UNIT_FIELD_FACTIONTEMPLATE` |
| `model_m` | 4 | `i` | copied onto `PlayerInfo`, then `UNIT_FIELD_DISPLAYID` / `NATIVEDISPLAYID` (male) |
| `model_f` | 5 | `i` | same, female |
| `TeamID` | 8 | `i` | **language**, not PvP team: `1` Horde, `7` Alliance. Map to team 67/469 in code (`Player::TeamForRace`). Do **not** write 67/469 into this column |
| `CinematicSequence` | 13 | `i` | first-login `SMSG_TRIGGER_CINEMATIC` |
| `expansion` | 68 | `i` | Blood Elf / Draenei need account expansion ≥ 1 |

`name[16]` (columns 14–29) is loaded (locale detection) but is not required to enter the world. All other columns are `x` (skipped).

### `ChrClasses.dbc`

fmt: `nxixssssssssssssssssxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxix`

| Member | Column | Type | Slice-4 use |
|--------|--------|------|-------------|
| `ClassID` | 0 | `n` | create/enum class id |
| `powerType` | 2 | `i` | → `UNIT_FIELD_BYTES_0` byte 3 (`UNIT_BYTES_0_OFFSET_POWER_TYPE`) |
| `spellfamily` | 56 | `i` | spell family for later spell slices; store it, unused in slice 4 movement/chat |

`name[16]` (columns 4–19) is loaded; remaining name locales are skipped.

### `Map.dbc`

fmt: `MapEntryfmt` in `DBCfmt.h` (long; many skipped locale/intro columns).

| Member | Column | Type | Slice-4 use |
|--------|--------|------|-------------|
| `MapID` | 0 | `n` | map id in login-verify, world states, movement |
| `map_type` | 2 | `i` | `MAP_COMMON = 0`, `MAP_INSTANCE = 1`, `MAP_RAID = 2`, `MAP_BATTLEGROUND = 3`, `MAP_ARENA = 4`. Starters must be `MAP_COMMON` |
| `addon` | 124 | `i` | expansion id (`0` classic continents, `1` Outland) |

Continent test (CMaNGOS `MapEntry::IsContinent`): `MapID` is `0` (Eastern Kingdoms), `1` (Kalimdor), or `530` (Outland). Starting zones: Human/Dwarf/Gnome/Undead/Blood Elf → 0; Night Elf/Orc/Troll/Tauren → 1; Draenei → 530.

Also loaded but not required to enter a starter continent: `name[16]`, `linked_zone`, `multimap_id`, ghost-entrance map/x/y, raid/heroic reset times.

### `AreaTable.dbc`

fmt: `iiinixxxxxissssssssssssssssxiiiiixx`

| Member | Column | Type | Slice-4 use |
|--------|--------|------|-------------|
| `ID` | 0 | `i` | area id |
| `mapid` | 1 | `i` | parent continent / instance map |
| `zone` | 2 | `i` | parent zone id (`0` if this row is a zone) |
| `flags` | 4 | `i` | area flags |
| `area_name[16]` | 11–26 | `s` | display name (locale 0 is enough for slice 4) |
| `team` | 28 | `i` | `m_factionGroupMask` |

Also loaded: `exploreFlag` (column 3, fmt `n` — CMaNGOS index key), `area_level`, `LiquidTypeOverride[4]`. Bindpoint / `SMSG_INIT_WORLD_STATES` / chat zone use `ID` + parent `zone` + `mapid`.

### `FactionTemplate.dbc`

fmt: `niiiiiiiiiiiii` (every column stored).

| Member | Columns | Type | Slice-4 use |
|--------|---------|------|-------------|
| `ID` | 0 | `n` | value written to `UNIT_FIELD_FACTIONTEMPLATE` (from `ChrRaces.FactionID`) |
| `faction` | 1 | `i` | `Faction.dbc` / SQL `faction` id |
| `factionFlags` | 2 | `i` | template flags |
| `factionGroupMask` | 3 | `i` | this template’s group bits |
| `friendGroupMask` | 4 | `i` | friendly to these groups |
| `enemyGroupMask` | 5 | `i` | hostile to these groups |
| `enemyFaction[4]` | 6–9 | `i` | explicit enemy faction ids |
| `friendFaction[4]` | 10–13 | `i` | explicit friend faction ids |

Group bits (`DBCEnums.h`): `PLAYER = 1`, `ALLIANCE = 2`, `HORDE = 4`, `MONSTER = 8`.

Hostility helpers (domain, not extra columns): enemy-id list wins over group masks; then `friendGroupMask & other.factionGroupMask` (friendly) / `enemyGroupMask & other.factionGroupMask` (hostile). `IsHostileToPlayers` = `enemyGroupMask & PLAYER`. Slice 4 only needs the local player’s template so the client shows the correct PvP/faction tint; NPC hostility waits on content load.

## SQL substitutes (CMaNGOS does not LoadDBC these)

| Client DBC | CMaNGOS store |
|------------|----------------|
| `Spell.dbc` | `spell_template` (`sSpellTemplate`) |
| `Faction.dbc` | `faction_store` (`sFactionStore`) |

A from-scratch rebuild may load the DBC files directly; keep column meaning identical to `DBCStructure.h` / those SQL formats.

## Full `LoadDBCStores` list

Loaded from `dbc/` (locale fallback via `availableDbcLocales`):

- AreaTable.dbc
- AreaTrigger.dbc
- AuctionHouse.dbc
- BankBagSlotPrices.dbc
- BattlemasterList.dbc
- CharStartOutfit.dbc
- CharTitles.dbc
- ChatChannels.dbc
- CharacterFacialHairStyles.dbc
- CharSections.dbc
- ChrClasses.dbc
- ChrRaces.dbc
- CinematicCamera.dbc
- CinematicSequences.dbc
- CreatureDisplayInfo.dbc
- CreatureDisplayInfoExtra.dbc
- CreatureFamily.dbc
- CreatureModelData.dbc
- CreatureSpellData.dbc
- CreatureType.dbc
- DurabilityCosts.dbc
- DurabilityQuality.dbc
- Emotes.dbc
- EmotesText.dbc
- EmotesTextSound.dbc (playerbots build only)
- FactionTemplate.dbc
- GameObjectArtKit.dbc
- GameObjectDisplayInfo.dbc
- GemProperties.dbc
- GMSurveyCurrentSurvey.dbc
- GMSurveyQuestions.dbc
- GMSurveySurveys.dbc
- GMTicketCategory.dbc
- gtCombatRatings.dbc
- gtChanceToMeleeCritBase.dbc
- gtChanceToMeleeCrit.dbc
- gtChanceToSpellCritBase.dbc
- gtChanceToSpellCrit.dbc
- gtOCTRegenHP.dbc
- gtNPCManaCostScaler.dbc
- gtRegenHPPerSpt.dbc
- gtRegenMPPerSpt.dbc
- Item.dbc
- ItemBagFamily.dbc
- ItemClass.dbc
- ItemExtendedCost.dbc
- ItemRandomProperties.dbc
- ItemRandomSuffix.dbc
- ItemSet.dbc
- LFGDungeons.dbc
- Light.dbc
- LiquidType.dbc
- Lock.dbc
- MailTemplate.dbc
- Map.dbc
- QuestSort.dbc
- RandPropPoints.dbc
- SkillLine.dbc
- SkillLineAbility.dbc
- SkillRaceClassInfo.dbc
- SkillTiers.dbc
- SoundEntries.dbc
- SpellCastTimes.dbc
- SpellCategory.dbc
- SpellDuration.dbc
- SpellFocusObject.dbc
- SpellItemEnchantment.dbc
- SpellItemEnchantmentCondition.dbc
- SpellRadius.dbc
- SpellRange.dbc
- SpellShapeshiftForm.dbc
- SpellVisual.dbc
- StableSlotPrices.dbc
- SummonProperties.dbc
- Talent.dbc
- TalentTab.dbc
- TaxiNodes.dbc
- TaxiPath.dbc
- TaxiPathNode.dbc
- TransportAnimation.dbc
- TotemCategory.dbc
- WorldMapArea.dbc
- WMOAreaTable.dbc

Commented out in CMaNGOS (not required to match this core): `Faction.dbc` (SQL), `gtOCTRegenMP.dbc`, `ItemDisplayInfo.dbc`, `ItemCondExtCosts.dbc`, `WorldMapOverlay.dbc`, `WorldSafeLocs.dbc`.

Remaining files are needed before combat/content slices (talents, taxis, items, BG lists, …). Do not load WotLK/Cata DBC.

## Map tiles

`maps/` is extracted map geometry (not DBC). `Map.dbc` id 0 = Eastern Kingdoms, 1 = Kalimdor, 530 = Outland (includes Azuremyst). Starting zones: Human/Dwarf/Gnome/Undead/Blood Elf → map 0; Night Elf/Orc/Troll/Tauren → map 1; Draenei → map 530.

## Source

- `mangos-tbc/src/game/Server/DBCStores.cpp` (`LoadDBCStores`)
- `mangos-tbc/src/game/Server/DBCStructure.h`
- `mangos-tbc/src/game/Server/DBCfmt.h`
- `mangos-tbc/src/shared/Database/DBCFileLoader.cpp`
- `mangos-tbc/src/game/Server/SQLStorages.cpp` (`sSpellTemplate`, `sFactionStore`)
