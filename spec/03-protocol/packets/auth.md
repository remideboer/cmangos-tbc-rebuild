# Auth TCP packets (build 8606)

All integers little-endian unless noted. First byte of every message is `cmd`.

## Client LOGON_CHALLENGE (0x00)

Header then body. After `cmd`:

`sAuthLogonChallengeHeader` (not including cmd — cmd is read first):

CMaNGOS reads `cmd` then `error` (uint8) + `size` (uint16) as header, then `size` bytes of body.

Body `sAuthLogonChallengeBody`:

| Field | Type | Notes |
|-------|------|--------|
| gamename | uint8[4] | `"WoW\0"` reversed on wire as `WoW` little-endian chars |
| version1,2,3 | uint8 | 2, 4, 3 |
| build | uint16 | 8606 |
| platform | uint8[4] | reversed → `"x86"` |
| os | uint8[4] | reversed → `"Win"` |
| country | uint8[4] | locale, reversed |
| timezone_bias | uint32 | |
| ip | uint32 | client self-reported |
| userName_len | uint8 | 1–16 |
| userName | uint8[len] | **not** necessarily null-terminated; uppercase |

## Server LOGON_CHALLENGE

On success:

| Field | Type |
|-------|------|
| cmd | uint8 = 0 |
| unk | uint8 = 0 |
| error | uint8 = 0 (`AUTH_LOGON_SUCCESS`) |
| B | uint8[32] |
| g_len | uint8 = 1 |
| g | uint8[g_len] | 7 |
| N_len | uint8 = 32 |
| N | uint8[32] |
| s | uint8[32] |
| versionChallenge | uint8[16] | constant in auth-srp6.md |
| securityFlags | uint8 | 0, or 0x04 authenticator |

If `securityFlags & 0x04`: extra `uint8` (CMaNGOS writes `1`) prompting authenticator.

On failure: `cmd`, `unk=0`, `error` (no SRP fields).

## Client LOGON_PROOF (0x01)

| Field | Type |
|-------|------|
| A | uint8[32] |
| M1 | uint8[20] |
| crc_hash | uint8[20] |
| number_of_keys | uint8 |
| securityFlags | uint8 |
| pinData | 16+20 bytes if PIN was requested |

## Server LOGON_PROOF (8606)

`sAuthLogonProof_S`:

| Field | Type |
|-------|------|
| cmd | uint8 = 1 |
| error | uint8 |
| M2 | uint8[20] | only meaningful if error=0 |
| accountFlags | uint32 | CMaNGOS sets `ACCOUNT_FLAG_PROPASS` (0x00800000) |
| surveyId | uint32 | 0 |
| unkFlags | uint16 | 0 |

Failure packets may be shorter (2–4 bytes). Match CMaNGOS `logonProofUnknownAccount*` constants.

## Client REALM_LIST (0x10)

`cmd` + uint32 unused (CMaNGOS `ReadSkip(4)`).

## Server REALM_LIST (8606)

| Field | Type |
|-------|------|
| cmd | uint8 = 0x10 |
| size | uint16 | bytes following this field |
| unused | uint32 = 0 |
| realmCount | uint16 |
| realms | repeated |
| unused2 | uint16 = 0x0010 |

Per realm:

| Field | Type |
|-------|------|
| icon | uint8 | realm type |
| lock | uint8 | 1 if GM-locked for this account |
| flags | uint8 | `RealmFlags` (offline 0x2, specify build 0x4, …) |
| name | string | null-terminated |
| address | string | `"ip:port"` null-terminated |
| population | float | |
| chars | uint8 | from `realmcharacters` |
| category | uint8 | timezone category |
| unk | uint8 | CMaNGOS writes `0x2C` |
| version | optional | if flags & specify-build: 3×uint8 + uint16 build |

`address` is `realmlist.address` + `:` + `realmlist.port`.

## Reconnect (0x02 / 0x03)

Reconnect challenge server sends random 16-byte proof seed; client proves knowledge of `K`. See `_HandleReconnectChallenge` / `_HandleReconnectProof`. Required for US-003; implement by reading those functions byte-for-byte.
