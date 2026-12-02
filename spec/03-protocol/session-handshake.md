# World session handshake

Sequence after the client chooses a realm. See also [06-uml/seq-login.md](../06-uml/seq-login.md).

## Steps

1. Client connects to `realmlist.address:port`.
2. Server sends **unencrypted** `SMSG_AUTH_CHALLENGE` (opcode 0x1EC) payload: `uint32 serverSeed` (`m_seed`, random).
3. Client sends **unencrypted** `CMSG_AUTH_SESSION` (0x1ED).
4. Server looks up `account` by username, reads `sessionkey` as `K`, checks bans, build, security.
5. Server computes `SHA1(account_name || uint32(0) || clientSeed || serverSeed || K)` and compares to the 20-byte digest.
6. On success: `AuthCrypt.Init(K)`, parse addon zlib, send encrypted `SMSG_ADDON_INFO` ([packets/addons.md](packets/addons.md)), construct `WorldSession`, `sWorld.AddSession`.
7. Session sends `SMSG_AUTH_RESPONSE` (`AUTH_OK` 0x0C or `AUTH_WAIT_QUEUE` 0x1B) **encrypted**.

`CMSG_AUTH_SESSION` a second time on the same socket → close.

## CMSG_AUTH_SESSION payload (prefix)

Little-endian. CMaNGOS reads:

| Field | Type | Notes |
|-------|------|--------|
| build | uint32 | Must be 8606 |
| unk2 | uint32 | Ignored |
| account | string | Null-terminated, same username as SRP |
| clientSeed | uint32 | Client random |
| digest | uint8[20] | SHA1 proof |

After digest, the client appends a zlib **addon list**. Parse and reply `SMSG_ADDON_INFO` or the official client hangs. Full layout: [packets/addons.md](packets/addons.md). Malformed inflate → drop the socket.

## Digest

```
SHA1( account_utf8 || 00 00 00 00 || clientSeed_le || serverSeed_le || K_40bytes )
```

`account` is the string as sent (typically uppercase).

## SMSG_AUTH_RESPONSE

Success (`WorldSession::SendAuthOk`):

| Field | Type |
|-------|------|
| result | uint8 = 0x0C `AUTH_OK` |
| billingTimeRemaining | uint32 = 0 |
| billingPlanFlags | uint8 = 0 |
| billingTimeRested | uint32 = 0 |
| expansion | uint8 | 0 classic, 1 TBC |

Queued (`SendAuthQueued`): same, but result `0x1B` and extra `uint32 queuePosition`.

Failures send **only** `uint8` result (`AUTH_FAILED`, `AUTH_UNKNOWN_ACCOUNT`, `AUTH_BANNED`, `AUTH_UNAVAILABLE`, `AUTH_VERSION_MISMATCH`, …). See `ResponseCodes` in `SharedDefines.h`.

## After AUTH_OK

Client sends `CMSG_CHAR_ENUM` (no payload). Server replies `SMSG_CHAR_ENUM`. Then create/delete/login as in [packets/character.md](packets/character.md).

## Addon / OS checks

OS/platform come from `account.os` / `account.platform` (written by realmd), not from `CMSG_AUTH_SESSION`. Allow-list: `Win` / `OSX`; platform `x86`, or `PPC` only with `OSX`. Unknown → reject (no `AUTH_OK`).

Addon blob + `SMSG_ADDON_INFO`: [packets/addons.md](packets/addons.md). Send the addon reply **encrypted**, **before** `SMSG_AUTH_RESPONSE`.

## Invariants

- `K` must already be in MySQL from a successful realmd proof.
- Crypt starts **after** digest success, before `SMSG_ADDON_INFO` and `SMSG_AUTH_RESPONSE`.
- Expansion byte must not exceed what the client has installed (`MAX_EXPANSION = 1`).
