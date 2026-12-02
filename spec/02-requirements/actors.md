# Actors

| Id | Actor | Description |
|----|-------|-------------|
| A-PLAYER | Player | Person using the official 2.4.3 client. Untrusted. |
| A-GM | Game master | Player with `account.gmlevel` ≥ 1. In-game commands, tickets, appear-offline options. |
| A-ADMIN | Operator | Starts processes, edits conf, SQL, DataDir. Not on the 8606 protocol. |
| A-SYSTEM | System | Tick, timers, respawns, instance resets, mail expiry, auction expiry. |
| A-CLIENT | Official client | Software actor: enforces UI, prediction, DBC. Server must match its expectations. |

GM levels in CMaNGOS (`AccountTypes`): Player 0, Moderator 1, GameMaster 2, Administrator 3. `PlayerLimit` negative values restrict who may enter the world.
