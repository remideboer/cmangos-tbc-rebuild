# Opcode catalog

Machine-readable table generated from `mangos-tbc/src/game/Server/Opcodes.cpp`.

- File: [opcodes.yaml](opcodes.yaml) — **1060** entries, `id` 0x000–0x423
- Enum source: `Opcodes.h` (`NUM_MSG_TYPES = 0x424`)
- Regenerators: `python spec/03-protocol/_gen_opcodes.py`, `python spec/03-protocol/_gen_update_fields.py`

## spec_status

| Value | Meaning |
|-------|---------|
| `deep` | Layout documented under [packets/](packets/) or handshake/update-field docs |
| `catalog` | Implemented in CMaNGOS; rebuild from the named `handler` |
| `stub` | `Handle_NULL` / `Handle_ServerSide` / `STATUS_NEVER` — do not accept from client |

## Session status (handler gate)

| Status | Meaning |
|--------|---------|
| `STATUS_AUTHED` | Session exists, no player in world |
| `STATUS_LOGGEDIN` | Player in world |
| `STATUS_TRANSFER` | Map change in progress |
| `STATUS_LOGGEDIN_OR_RECENTLY_LOGGEDOUT` | Queries allowed shortly after logout |
| `STATUS_NEVER` | Server-to-client or deprecated |
| `STATUS_UNHANDLED` | Not implemented in CMaNGOS |

## Processing

`PROCESS_THREADUNSAFE` → world tick. `PROCESS_THREADSAFE` → map update (movement). `PROCESS_INPLACE` → receive path.

`CMSG_AUTH_SESSION` is listed `STATUS_NEVER` + `Handle_EarlyProccess` because `WorldSocket` handles it **before** a session exists.
