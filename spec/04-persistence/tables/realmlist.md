# Table `realmlist` (tbcrealmd)

One row per world process.

| Column | Role |
|--------|------|
| `id` | `mangosd.conf` `RealmID` |
| `name` | Realm list display |
| `address` | Host clients use for world TCP |
| `port` | World port (8085) |
| `icon` | PvE/PvP/RP (Cfg_Configs.dbc) |
| `realmflags` | Bit 0x2 offline, 0x4 show build, 0x1 invalid, 0x20 new, 0x40 recommended |
| `timezone` | Category |
| `allowedSecurityLevel` | Min gmlevel to see/enter |
| `population` | Float; world updates |
| `realmbuilds` | Comma list; world writes `8606` |

World process: clear offline on start, set offline on stop (`Master.cpp`). `uptime` table stores start time and max players.

Source: `sql/base/realmd.sql`.
