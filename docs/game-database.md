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

On Windows a script does all of it. Stop the world and auth, so every character is saved, build the server, and run this
from `tbc-server`:

```
powershell -ExecutionPolicy Bypass -File tools\convert-database.ps1
```

It asks for the password of the database user in `conf\local-mangosd.conf` (`-Conf` names another file), or
takes it from that file with `-PasswordFromConf`. It never shows or stores it. Then it

1. makes a backup of the old database in `..\database_backup`;
2. fills the new database, and writes what was copied and what was not to a report beside the backup;
3. compares money, level, items, letters, parcels and auctions of every character, with queries of its own;
4. sets `CharacterDatabaseInfo` to the new database.

With `-CheckOnly` it only looks whether all of this can be done, also while the server runs.

It stops at the first thing that is wrong, and then the server still uses the old database. It does not start the server.

By hand, or on another system: make a backup with `mysqldump`, make the new database as above on the same server, set
`CharacterDatabaseInfo` to it with a user that can also read the old one, and run

```
java -cp tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar org.tbc.world.persist.CmangosConverter conf/mangosd.conf tbccharacters
```

Not copied, and in the report when there is any:

- rows of characters that no longer exist, and items that are nowhere or belong to nobody;
- every other table with rows in it, because this server does not use it: guilds, arena teams, saved instances, corpses,
  and what other cores added, such as achievements or playerbots.

Not copied and not in the report: who made an item, its gift paper and how long it lasts. This server does not read
them either.

It refuses a new database that already has characters. To convert again, drop that database and make it again.

### The way back

**What was played after the conversion is lost on the way back**: it is only in the new database, and there is no
conversion back.

The old database stays as it is. Stop the world, set `CharacterDatabaseInfo` back to `...;tbccharacters` and start a
server of before the change. Keep the old database until you no longer want to go back.
