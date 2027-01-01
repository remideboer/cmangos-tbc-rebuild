# The content database

What the world is, in tables of our own: for now the loot and the items. The rest still comes from the world database of CMaNGOS
(`tbcmangos`). Why: [ADR-0009](adr/0009-separate-content-from-game-data.md) and
[ADR-0016](adr/0016-convert-the-content-by-subject.md). The characters are elsewhere, see
[game-database.md](game-database.md).

## Loot

Ten `*_loot_template` tables became one `loot_table` with a `source`, and one `loot_entry` for each thing that can drop.

| Question | CMaNGOS | Here |
|---|---|---|
| Item or another table? | `mincountOrRef` below zero | `loot_entry.kind`, with a row in `loot_entry_item` or `loot_entry_table` |
| Only for a quest? | `ChanceOrQuestChance` below zero | `loot_entry.for_quest` |
| How often is the other table rolled? | `maxcount` | `loot_entry_table.times` |
| One of several? | `groupid` | `loot_entry_group`; no row, so it drops by itself |
| Only for some players? | `condition_id` | `loot_entry_condition` |

What a kobold vermin (creature 6) can hold:

```sql
SELECT e.position, e.chance, i.item_kind_id, i.min_count, i.max_count, s.source_number AS shared_table
FROM loot_table t
JOIN loot_entry e ON e.loot_table_id = t.id
LEFT JOIN loot_entry_item i ON i.loot_table_id = e.loot_table_id AND i.position = e.position
LEFT JOIN loot_entry_table n ON n.loot_table_id = e.loot_table_id AND n.position = e.position
LEFT JOIN loot_table s ON s.id = n.nested_table_id
WHERE t.source = 'creature' AND t.source_number = 6;
```

## Items

`item_template` (141 columns) became `item_kind` with what every item has, and a table for each thing that an item can
have. No row means that it does not have it. Codes became words, and a list is a row for each.

| Question | CMaNGOS | Here |
|---|---|---|
| How rare? | `Quality = 4` | `item_kind.quality = 'epic'` |
| Agility or stamina? | `stat_type1` to `stat_type10` | `item_kind_stat`, one row for each line of the tooltip |
| Gone after the last charge? | `spellcharges_1` below zero | `item_kind_spell_charges.gone_when_empty` |
| Who may use it? | `AllowableClass`, a sum of bits | `item_kind_class`; no row at all means every class |
| "of the Bear"? | `item_enchantment_template` | `random_list`, named by `item_kind_random` |
| What does a book say? | `page_text` | `page` and `page_next`, named by `item_kind_page` |

Every epic that gives stamina:

```sql
SELECT k.name, s.amount
FROM item_kind k
JOIN item_kind_stat s ON s.item_kind_id = k.id AND s.stat = 'stamina'
WHERE k.quality = 'epic'
ORDER BY s.amount DESC;
```

What does not come along, because it means nothing or the server never reads it:

- The bits of classes and races that do not exist. Race mask 0 becomes "every race": it is on 18 items, mostly the
  tokens of Tier 4. So the client gets another mask for some 4,000 items; the classes and races that exist are the same.
- What belongs to something that the item does not have: a language without a page, charges without a spell.
- `RequiredCityRank` (one item), `ExtraFlags`, `unk0`, `ScriptName` and `item_required_target`.

## Use it

```
powershell -ExecutionPolicy Bypass -File tools\fill-content.ps1
```

It makes the database, fills it, and puts `ContentDatabaseInfo` in `conf/local-mangosd.conf` when that is not there
yet. Then restart the world. By hand, for another setup:

```
CREATE DATABASE tbccontent DEFAULT CHARACTER SET utf8mb4;
GRANT ALL PRIVILEGES ON tbccontent.* TO 'mangos'@'localhost';
java -cp tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar org.tbc.world.persist.ContentBuilder conf/mangosd.conf
```

with `ContentDatabaseInfo = "127.0.0.1;3306;mangos;mangos;tbccontent"` in the settings.

It only reads the world database, and it writes everything or nothing. Run it again after a change of the
loot or the items there, and after an update of the server that adds tables here. The world does not start on a content
database without loot or items. When the world names something that does not exist, such as loot with an unknown item,
it says which and changes nothing.

The way back: take `ContentDatabaseInfo` out of the settings and restart. Nothing is lost.
