# The game database

What happened in the game: the characters and what is theirs, letters, auctions, saved companions and habitats. It must
never be lost; the world (`tbcmangos`) can always be installed again. Why it looks like this:
[ADR-0007](adr/0007-own-data-model.md) to [ADR-0014](adr/0014-money-without-a-receiver-lapses.md).

## Rules

| Rule | In the database |
|---|---|
| No column is `NULL`. What can be absent has a table of its own; no row means that it is not there. | `character_aura_timer`: no row, so the aura stays until it is taken away |
| An item has one owner and one place. | `item.owner_id`, and `item.place`, which names the one table that has the place |
| An item on auction is owned by the auction house (-1), one in a cash-on-delivery parcel by the post office (-2). | `owner` |
| Who is gone has no row: no `auction_seller`, `auction_bidder`, `parcel_receiver` or `mail_from_character`. | [ADR-0014](adr/0014-money-without-a-receiver-lapses.md) says who gets the money |
| A character is deleted with `DELETE FROM owner WHERE id = ...`; the keys do the rest. | Triggers refuse a direct `DELETE` of a character, a letter with items or a filled bag |
| No foreign key to an account (another database) or to the world (replaced as a whole). | `account_id`, `item_kind_id`, `spell_id` |

The tables are in `tbc-world/src/main/resources/db/game`, with a word of explanation where the name is not enough.
A change is a new numbered file, listed in `OwnTables.GAME`; the world applies it at the start
([ADR-0005](adr/0005-own-tables-in-numbered-sql-files.md)). A table for something of one character gets a key to
`player_character` with `ON DELETE CASCADE`.

## A new database

```
CREATE DATABASE tbcgame DEFAULT CHARACTER SET utf8mb4;
GRANT ALL PRIVILEGES ON tbcgame.* TO 'mangos'@'localhost';
```

Set `CharacterDatabaseInfo` in `mangosd.conf` to `...;tbcgame`. The first start of the world makes the tables.

A MySQL with a binary log, which is the standard, lets only root make triggers. The world then says so in its log and
runs without the three triggers; they only guard against a slip in a query by hand. To get them, run this once as root
and start the world again:

```
SET PERSIST log_bin_trust_function_creators = 1;
```

## Convert a database of CMaNGOS

The world refuses to start on a character database with the old tables. `CmangosConverter` reads such a database and
fills a new, empty one on the same MySQL server. It only reads the old one, and it writes everything or nothing.

1. Stop the world, so every character is saved.
2. Make a backup: `mysqldump -u root -p --single-transaction --result-file=tbccharacters.sql tbccharacters`.
3. Make the new database as above, on the same server, and set `CharacterDatabaseInfo` to it. Its user must also be
   able to read the old one.
4. Convert:

   ```
   java -cp tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar org.tbc.world.persist.CmangosConverter conf/mangosd.conf tbccharacters
   ```

5. Read what it says. The first line counts what was copied, the others say what was not, with the numbers of the rows.
6. Start the world.

Not copied, and in the report when there is any:

- rows of characters that no longer exist, and items that are nowhere or belong to nobody;
- every other table with rows in it, because this server does not use it: guilds, arena teams, saved instances, corpses,
  and what other cores added, such as achievements or playerbots.

Not copied and not in the report: who made an item, its gift paper and how long it lasts. This server does not read
them either.

It refuses a new database that already has characters. To convert again, drop that database and make it again.

### The way back

The old database stays as it is. Stop the world, set `CharacterDatabaseInfo` back to `...;tbccharacters` and start a
server of before the change. What was played on the new database is not in the old one: there is no conversion back.
Keep the old database until you no longer want to go back.
