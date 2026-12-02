# Client-command matrix

Coverage harness for **every client-to-server command** in build 8606: auth TCP cmds plus world `CMSG_*` / client-sent `MSG_*` from [opcodes.yaml](../03-protocol/opcodes.yaml). This is **not** a slice P0 gate and not an official-client test.

IDs are copied from spec. Do not invent opcodes.

## How to run

From the repo root, with Java 21:

```
mvn -f tbc-server/pom.xml -q test
```

In-process world matrix always runs (`World.inMemory()`). Live TCP tests run only when the process is listening:

| Env | Default | Used for |
|-----|---------|----------|
| (none) | ports 3724 / 8085 | Live **auth negatives** if auth is up |
| `TBC_ACCOUNT` | empty | Live auth success + live world matrix |
| `TBC_PASSWORD` | empty | Same |
| `TBC_AUTH_HOST` / `TBC_AUTH_PORT` | `127.0.0.1` / `3724` | Auth TCP |
| `TBC_WORLD_HOST` / `TBC_WORLD_PORT` | `127.0.0.1` / `8085` | World TCP |

Example (PowerShell):

```
$env:TBC_ACCOUNT = "PLAYER"
$env:TBC_PASSWORD = "PLAYER"
mvn -f tbc-server/pom.xml -q test
```

Report: `tbc-server/tbc-tests/target/client-command-matrix.md` (gitignored `target/`).

Regenerate the opcode catalog after YAML changes:

```
python tbc-server/tools/gen_opcodes.py
```

## Outcomes

| Result | Meaning |
|--------|---------|
| `pass` | Dedicated `WorldSession` handler **or** `STATUS_NEVER` stub; session survived (`SMSG_PONG` after the opcode). Auth: expected error/success bytes. Unused `CMD_XFER_*`: process still listening. |
| `unimplemented` | Opcode did not crash or drop the session; no dedicated handler. Not a feature pass. |
| `fail` | Exception, missing expected oracle, or session/process death. |
| `skip` | Live world: no credentials; or opcode reserved (logout, second `CMSG_AUTH_SESSION`, delete, ping probe). |

The JUnit suite **passes** if there are no `fail` rows. Hundreds of `unimplemented` rows are expected until those opcodes are implemented.

## What is in the catalog

- World: `direction: c2s`, or `direction: both` named `CMSG_*` / `MSG_*`. No `SMSG_*` / `UMSG_*`.
- Auth: `0x00`–`0x03`, `0x10`. Probe unused `0x30`–`0x34` and one unknown cmd (must not kill auth).

Oracles for handlers that already exist: ping, char enum, query time, name query, contact list, who, `SMSG_CAST_RESULT` **0x130** (never `SMSG_CAST_FAILED`), logout response, auth challenge/proof/realm list/reconnect.

See `TP-INV-017` in [test-cases.yaml](test-cases.yaml).
