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

## Source

- `mangos-tbc/src/game/Weather/Weather.cpp`
