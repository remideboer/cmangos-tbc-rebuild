# The content database

What the world is, in tables of our own: for now only the loot. The rest still comes from the world database of CMaNGOS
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

## Use it

```
CREATE DATABASE tbccontent DEFAULT CHARACTER SET utf8mb4;
GRANT ALL PRIVILEGES ON tbccontent.* TO 'mangos'@'localhost';
```

Put `ContentDatabaseInfo = "127.0.0.1;3306;mangos;mangos;tbccontent"` in the settings, fill the database and restart the
world:

```
java -cp tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar org.tbc.world.persist.ContentBuilder conf/mangosd.conf
```

It only reads the world database, and it writes everything or nothing. Run it again after a change of the loot there. The
world does not start on an empty content database.

The way back: take `ContentDatabaseInfo` out of the settings and restart. Nothing is lost.
