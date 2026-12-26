# Weather

Per-zone weather on continents. No C2S. Domain: [world-loop.md](../../05-domain/world-loop.md).

### `SMSG_WEATHER` (`0x2F4`)

`Weather::SendWeatherUpdateToPlayer` / `SendWeatherForPlayersInZone`.

| Field | Type |
|-------|------|
| state | uint32 | `WeatherState` (fine / rain / snow / sandstorm, …) |
| grade | float | intensity 0–1 after `NormalizeGrade` |
| instant | uint8 | `0` smooth (CMaNGOS always writes 0 on this path); `1` would be instant |

Sent when the zone weather timer fires (`CONFIG_UINT32_INTERVAL_CHANGEWEATHER`) and when a player needs a snapshot. Chances: `game_weather` SQL.

The state follows from type and grade: below 0.27 fine, below 0.40 light, below 0.70 medium, else heavy.

| Type | Light | Medium | Heavy |
|------|-------|--------|-------|
| rain | 3 | 4 | 5 |
| snow | 6 | 7 | 8 |
| storm | 22 | 41 | 42 |

Rebuild: one timer for all zones, and the packet goes out at login and after every `CMSG_ZONEUPDATE`.

## Source

- `mangos-tbc/src/game/Weather/Weather.cpp`
