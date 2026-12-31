# Run the server in Docker

Four containers from one `compose.yaml`: MySQL (`db`), a one-shot step before the servers start (`realm`), and
the two server processes (`auth`, `world`). The WoW client stays outside Docker. The rules this setup follows:
[spec/01-architecture/deployment.md](../spec/01-architecture/deployment.md#containers-java-rebuild).

## Needed

- Docker with Compose v2.
- `mangos-tbc` and `tbc-db` beside `tbc-server`; other places go in `.env` as `MANGOS_SQL_DIR` (the `sql` folder of
  mangos-tbc) and `TBC_DB_DIR`. They are read on the first start only.
- A DataDir with `dbc`, `maps`, `vmaps` and `mmaps` from your own 2.4.3 client. It is mounted read-only and never
  copied into an image.

## Start

Run these from `tbc-server`.

1. Copy `.env.example` to `.env`. Fill in the two passwords and `DATA_DIR`.
2. Stop auth and world on this computer if they use ports 3724 and 8085, or choose other ports in `.env`.
3. Start:

   ```
   docker compose up -d --build
   ```

   The first start fills the databases. Follow it with `docker compose logs -f db`; the last line is
   `tbc: databases ready`. Auth and world start after that.
4. `docker compose ps` shows `healthy` for `db`, `auth` and `world`. In the client: `SET realmlist 127.0.0.1`.

The standard login database contains the CMaNGOS sample accounts, such as `ADMINISTRATOR` with the same word as its
password. Change or delete them before you set `BIND_ADDRESS` to anything but `127.0.0.1`.

## Daily use

| Goal | Command |
|---|---|
| Stop; the world saves all characters first | `docker compose stop` |
| Start again | `docker compose start` |
| New version of the code or of `content/` | `docker compose up -d --build` |
| Own change to the world database: add it to `content/`, then | `docker compose up -d --build` |
| Log of the world | `docker compose logs -f world` |
| Other settings: change the `WORLD_CONF` file, then | `docker compose restart world` |
| Copy of the characters | `docker compose exec db sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysqldump --single-transaction --no-tablespaces -umangos -r /tmp/tbcgame.sql tbcgame'` then `docker compose cp db:/tmp/tbcgame.sql .` |

`docker compose down` removes the containers and keeps the databases. `docker compose down -v` also deletes the
databases, with every account and character.

`WORLD_CONF=./conf/local-mangosd.conf` uses the settings of the launcher. DataDir, databases, address and port in that
file are ignored: Compose sets them through `Mangosd_` variables, which win over the file.

The containers do not start by themselves with Docker or Windows.

## Changes of this server to the world database

Every start applies them to `tbcmangos` before auth and world start, so an existing volume gets a new one too:

- `content/spells/*.yaml`, the `server:` part: seals and blessings of a paladin last 30 minutes.
- `content/world/*.sql`: every level takes 1000 XP, the own NPCs and their places, and the quest "A Continued Threat".

Write a statement in `content/world` so that it can run on every start. Removing it does not bring the old value back.
A change made in the running database by hand or with `tbc-editor` stays, unless one of these files sets the same value.

## Take over existing databases

Works on the first start only, with an empty volume.

1. Stop the old world, so every character is saved.
2. Export each database into `docker/import`. MySQL asks for the password:

   ```
   mysqldump -u root -p --single-transaction --result-file=docker/import/tbcrealmd.sql tbcrealmd
   mysqldump -u root -p --single-transaction --result-file=docker/import/tbcgame.sql tbcgame
   mysqldump -u root -p --single-transaction --result-file=docker/import/tbcmangos.sql tbcmangos
   mysqldump -u root -p --single-transaction --result-file=docker/import/tbclogs.sql tbclogs
   ```

   Leave out `tbcmangos` for the standard world. Changes made by hand in the old world are then missing.
   The 189 AI rules that were added by hand to a TBC-DB 1.10.0 world are not such a change: the standard world has them
   all, from `tbc-db/ACID/acid_tbc.sql`.
3. Start as above. The old databases stay as they are; from here on the two sets go their own way.

### Characters in the tables of CMaNGOS

Until December 2026 the characters were in `tbccharacters`. Put an export of it in `docker/import` in place of
`tbcgame`, start as above, and convert it:

```
docker compose stop world
docker compose run --rm --no-deps --entrypoint java world -cp tbc-world.jar org.tbc.world.persist.CmangosConverter conf/mangosd.conf tbccharacters
docker compose start world
```

It prints what it copied and what it did not. Do this before you make a new character.

A volume of before that date has the characters, but no `tbcgame`. Make it once, with the root password of `.env`,
then convert as above:

```
docker compose up -d db
docker compose exec db mysql -uroot -p -e "CREATE DATABASE tbcgame DEFAULT CHARACTER SET utf8mb4; GRANT ALL PRIVILEGES ON tbcgame.* TO 'mangos'@'%'"
```

What is converted, and the way back: [docs/game-database.md](../docs/game-database.md).

## Tools

- `tbc-admin` and `tbc-editor` reach the database at `127.0.0.1`, port `DB_PORT` (3307), user `mangos`.
- The inspect MCP (`DebugMcp.Enable = 1`) listens inside the world container only. As a stdio MCP server:

  ```
  docker compose exec -T world java -jar tbc-world.jar --mcp-stdio 18765
  ```

- The launcher shows and stops only the servers it started itself, not these containers.

## When the first start fails

`docker compose ps -a` shows `db` as exited. An older Compose, such as 2.2, keeps waiting instead of saying so: press
Ctrl+C. `docker compose logs db` names the file that failed. A half-filled database never becomes healthy, so auth and
world do not start on it. Fix the cause and run `docker compose down -v`, as long as nothing you want to keep is in the volume.
Then start again.
