# D-21: een nieuwe Healthstone toont geen cooldown

Testcase TC-2.5b, run `20261224-151111-2.5-cooldown-1` op build a4bda20. Vermoedelijke oorzaak, hersteld in `aec49411` en nog niet in de client bevestigd: de Healthstone heeft zijn spell op de tweede plaats, en de server stuurde alleen de ladingen van de eerste plaats en daar altijd 0. CMaNGOS stuurt de ladingen van alle vijf plaatsen.

## Wat de speler ziet

| Tijd | Gebeurtenis |
|---|---|
| 21,66 s | Lifetap gebruikt Master Healthstone (item 22103, spell 27235) en krijgt health |
| 21,70 s | De steen is weg uit de tas |
| 44,90 s | Een nieuwe steen is gemaakt. `GetContainerItemCooldown` geeft 0, ook 1,5 s later. Verwacht: 120 s |

## Vergelijking met CMaNGOS

| Onderdeel | CMaNGOS | Deze server | Gelijk |
|---|---|---|---|
| `SMSG_SPELL_START` | Eerste guid is het item, flags 0x0002 | `SpellCastPackets.encodeStart` | ja |
| `SMSG_SPELL_GO` | Eerste guid is het item, flags 0x0140 (0x100 en 0x40) | `SpellCastPackets.encodeGo` | ja |
| Volgorde | `SendSpellGo` komt voor `TakeCastItem` | `InventoryHandler.useItem` haalt de steen weg na `SMSG_SPELL_GO` | ja |
| Cooldown op de server | `Player::AddCooldown` met de waarden van het item | `p.cooldowns.add(categories.forItem(...))` | ja |
| Apart cooldownpakket | Geen. `SMSG_ITEM_COOLDOWN` komt alleen bij uitrusten, `SMSG_COOLDOWN_EVENT` alleen na een cooldown die op een gebeurtenis wacht | Geen | ja |
| Itemgegevens | Cooldown -1, categorie 1153, categoriecooldown 120000 | `QueryHandler.encodeItemQuery` stuurt dezelfde waarden; de itemcache van de client bevat ze | ja |

De client moet de cooldown dus zelf starten uit `SMSG_SPELL_GO` en de itemgegevens. In de code is geen verschil gevonden dat het
ontbreken verklaart. TP-SL34-023 controleert de inhoud van beide pakketten, maar niet wat de client ermee doet.

## Wat de opgenomen pakketten zeggen

Niets over deze stap. Het script stopte met opnemen na de eerste `CMSG_CAST_SPELL`, dus voor het gebruik van de steen. Vanaf nu
neemt `2.5-cooldown` op tot en met de `SMSG_SPELL_GO` na `CMSG_USE_ITEM`. De opname geeft naam, volgorde en lengte, niet de inhoud.

## Wat overblijft voor Ghidra

1. `006fca70` (`SMSG_SPELL_GO`): onder welke voorwaarde start de client een cooldown als flag 0x40 aan staat, en zoekt hij het item
   dan op in de objecten of in de itemcache?
2. Welke waarden bewaart hij: spell, item, categorie, en de categorie van het item (1153) of die van Spell.dbc (30)?
3. `GetContainerItemCooldown`: waarmee vergelijkt hij een nieuw item met dezelfde spell en categorie?

Zonder Ghidra kan een proef helpen: gebruik een drankje uit een stapel. Toont de rest van de stapel wel een cooldown, dan ligt het
aan het verdwijnen van het item. Toont hij die ook niet, dan start geen enkele itemcooldown.
