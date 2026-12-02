# Auth protocol — SRP6 (build 8606)

Auth process TCP stream. **Not** world opcodes. Each message starts with a `uint8` command (`eAuthCmd`).

Source: `src/realmd/AuthCodes.h`, `AuthSocket.cpp`, `src/shared/Auth/SRP6.cpp`.

## Commands

| Cmd | Id | Direction | When |
|-----|-----|-----------|------|
| `CMD_AUTH_LOGON_CHALLENGE` | 0x00 | both | First logon |
| `CMD_AUTH_LOGON_PROOF` | 0x01 | both | After challenge |
| `CMD_AUTH_RECONNECT_CHALLENGE` | 0x02 | both | Session resume |
| `CMD_AUTH_RECONNECT_PROOF` | 0x03 | both | After reconnect challenge |
| `CMD_REALM_LIST` | 0x10 | both | After authed |
| `CMD_XFER_*` | 0x30–0x34 | unused in CMaNGOS | Patch transfer (do not implement) |

## WoW SRP6 parameters

These differ from RFC 5054. Copy them exactly.

| Symbol | Value |
|--------|--------|
| `N` | hex `894B645E89E1535BBDAD5B8B290650530801B18EBFBF5E8FAB3C82872A3E9BB7` (256-bit prime) |
| `g` | `7` |
| `k` | `3` (server public `B = (k*v + g^b) mod N`, implemented as `v*3 + g^b`) |
| `s` | 32-byte salt, stored hex in `account.s` |
| `v` | verifier, stored hex in `account.v` |
| `b` | server private ephemeral, 19 random bytes |
| `B` | server public, 32 bytes big-endian on wire |
| `A` | client public, 32 bytes |
| `K` | 40-byte interleaved SHA1 session key, stored hex in `account.sessionkey` |

Username on the wire and in hashes is **uppercase ASCII** as the client sends it.

### Verifier (account creation)

Client and server share:

```
I = SHA1( username + ":" + password )   # 20 bytes, username UPPER
x = SHA1( s | reverse_bytes(I) )        # I is reversed if stored as BigNumber hex
v = g^x mod N
```

CMaNGOS `CalculateVerifier`:

1. Parse `I` from hex (`sha1(USERNAME:PASSWORD)` as hex string).
2. Write `I` to 20 bytes, **reverse** those bytes.
3. `x = SHA1(s_bytes || reversed_I)`.
4. `v = g^x mod N`.

### Server challenge

1. Load `v`, `s` from DB.
2. `b` random 19 bytes.
3. `B = (3*v + g^b) mod N`, padded to 32 bytes.
4. Send B, g, N, s, version challenge (see packets).

### Session key

Safeguard: abort if `A == 0` or `A % N == 0`.

```
u = SHA1(A || B)                         # 20 bytes as integer
S = (A * v^u)^b mod N                    # 32-byte S
```

**Interleaved K** (`HashSessionKey`): split even/odd bytes of 32-byte `S`, SHA1 each 16-byte half, interleave the two 20-byte digests into 40-byte `K`.

### Proofs

`M1` (server computes, client must match):

```
NgHash = SHA1(N) XOR SHA1(g)             # 20 bytes, SHA1(g) of the 1-byte generator
UHash  = SHA1(username)
M1     = SHA1( NgHash || UHash || s || A || B || K )
```

`M2` (send only if M1 matches):

```
M2 = SHA1( A || M1 || K )
```

CMaNGOS `Finalize` fills a `Sha1Hash` with that M2 digest (`SendProof`).

## Result codes (logon)

See `AuthLogonResult` in `AuthCodes.h`. Common:

| Code | Name |
|------|------|
| 0x00 | `AUTH_LOGON_SUCCESS` |
| 0x03 | `AUTH_LOGON_FAILED_BANNED` |
| 0x04 | `AUTH_LOGON_FAILED_UNKNOWN_ACCOUNT` |
| 0x09 | `AUTH_LOGON_FAILED_VERSION_INVALID` |
| 0x0C | `AUTH_LOGON_FAILED_SUSPENDED` |
| 0x0D | `AUTH_LOGON_FAILED_FAIL_NOACCESS` |

Password mismatch is typically sent as unknown-account (0x04) so the client does not lock further attempts (comment in `AuthCodes.h`).

## Version challenge

16 bytes constant:

```
BA A3 1E 99 A0 0B 21 57 FC 37 3F B3 69 CD D2 F1
```

Client proves executable integrity (`crc_hash` in logon proof). CMaNGOS `VerifyVersion` checks against build-specific keys in `RealmList.cpp` for 8606.

## Rebuild notes

- Use a BigInteger library that can do `modExp` on 256-bit `N`.
- All SRP integers on the wire are **little-endian byte arrays** as CMaNGOS `AsByteArray()` emits.
- Persist `K` immediately after success; world auth depends on it.
- Idle timeout: 30 seconds per command.

Packet layouts: [packets/auth.md](packets/auth.md).
