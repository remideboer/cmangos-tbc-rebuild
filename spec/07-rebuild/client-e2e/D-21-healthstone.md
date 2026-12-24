# D-21: een nieuwe Healthstone toont geen cooldown

Testcase TC-2.5b, run `20261224-151111-2.5-cooldown-1` op build a4bda20. De oorzaak is gevonden in de code van de client en van de
server. De server is hersteld in `aec49411`; in de client is dat nog niet bevestigd.

## Wat de speler ziet

| Tijd | Gebeurtenis |
|---|---|
| 21,66 s | Lifetap gebruikt Master Healthstone (item 22103, spell 27235) en krijgt health |
| 21,70 s | De steen is weg uit de tas |
| 44,90 s | Een nieuwe steen is gemaakt. `GetContainerItemCooldown` geeft 0, ook 1,5 s later. Verwacht: 120 s |

## Oorzaak

De server stuurt voor een nieuw item 0 ladingen in `ITEM_FIELD_SPELL_CHARGES`. De itemgegevens zeggen -1. De client ziet het item
daardoor als opgebruikt en geeft voor de tas altijd cooldown 0, zonder in zijn lijst met cooldowns te kijken.

| Onderdeel | CMaNGOS | Deze server | Gelijk |
|---|---|---|---|
| Ladingen van een nieuw item | `Item::Create` zet de ladingen van alle vijf spells uit de itemgegevens (`Item.cpp:238`) | `UpdateBuilder.createItem` stuurt `it.charges` en dat is 0, alleen voor de eerste spell | **nee** |
| `SMSG_SPELL_START` en `SMSG_SPELL_GO` | Eerste guid is het item | `SpellCastPackets` | ja |
| Volgorde | `SendSpellGo` komt voor `TakeCastItem` | `InventoryHandler.useItem` haalt de steen weg na `SMSG_SPELL_GO` | ja |
| Itemgegevens | Cooldown -1, categorie 1153, categoriecooldown 120000 | `QueryHandler.encodeItemQuery` stuurt dezelfde waarden | ja |

## Antwoorden uit Ghidra

Adressen en gedrag staan in `client-re/notes/p5-item-cooldown.md`.

1. **Wanneer start de cooldown?** Bij `SMSG_SPELL_GO`, als de eerste guid niet de speler is en het item dan nog bestaat. De cast flags
   0x40 en 0x100 doen hierbij niet mee.
2. **Wat bewaart de client?** Spell, itemnummer en de categorie van het item (1153). Alleen als het item geen categorie heeft, telt
   die van Spell.dbc.
3. **Waarmee vergelijkt hij een nieuw item?** Met spell plus itemnummer, of met de categorie. Een nieuwe steen past dus bij de oude.

## Herstel

- Stuur bij een item de ladingen van alle vijf spells uit de itemgegevens. Bij item 22103 staat de spell op de **tweede** plaats
  (`spellid_2` 27235, `spellcharges_2` -1). Alleen het eerste veld vullen is dus niet genoeg.
- `takeCastItem` leest 0 als "gebruik de itemgegevens" en `item_instance.charges` bewaart alleen het eerste getal. Beide moeten mee
  veranderen, en bestaande items met 0 moeten bij het laden de waarden van de itemgegevens krijgen.
- Het geldt voor elk item met ladingen, ook voor drankjes in de tas.

## Bewijs dat nog nodig is

Het script `2.5-cooldown` legt twee waarden vast: `GetItemCooldown(22103)`, de cooldown die de client zelf bewaart, en
`GetContainerItemCooldown`, wat het icoon in de tas toont. Na het herstel moeten beide twee minuten zijn en slaagt TC-2.5b. Is
alleen de tweede 0, dan ligt het nog steeds aan de gegevens van het item; zijn beide 0, dan aan de start van de cooldown.
