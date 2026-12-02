# Addon handshake (`CMSG_AUTH_SESSION` tail + `SMSG_ADDON_INFO`)

After the SHA1 digest in `CMSG_AUTH_SESSION`, the official 2.4.3 client appends a **zlib-compressed addon list**. The server **must parse it and reply `SMSG_ADDON_INFO`**, or the client hangs on the realm→character-screen transition.

Slice 2 may skip CRC / public-key checks but must still inflate, walk every addon, and send one reply block per addon.

Source: `AddonHandler::BuildAddonPacket` (`src/game/Addons/AddonHandler.cpp`). This tree’s world socket actually calls anticheat `ReadAddonInfo` when that module is linked; the **wire layout below is the same zlib blob**. Fingerprint extra is out of v1 (Warden/anticheat).

## Where it sits in `CMSG_AUTH_SESSION`

Prefix (already in [session-handshake.md](../session-handshake.md)):

| Field | Type |
|-------|------|
| build | uint32 | 8606 |
| unk2 | uint32 | ignored |
| account | string | |
| clientSeed | uint32 | |
| digest | uint8[20] | |

Then **this blob** (remainder of the packet):

| Field | Type |
|-------|------|
| uncompressedSize | uint32 | size after inflate; reject `0` and `> 0xFFFFF` |
| compressed | bytes | zlib (`uncompress`) through end of packet |

CMaNGOS inflates `Source.size() - rpos()` bytes into a buffer of `uncompressedSize`.

## Uncompressed addon list

Repeat until the inflated buffer is consumed:

| Field | Type |
|-------|------|
| name | string | addon folder name, null-terminated |
| crc | uint32 | modulus CRC |
| unk7 | uint32 | |
| unk6 | uint8 | |

Standard Blizzard addon CRC: **`0x1c776d01`**.

## `SMSG_ADDON_INFO` (`0x2EF`) — one block per addon, same order

For each addon:

| Field | Type | Value |
|-------|------|--------|
| type | uint8 | `2` |
| infoEnabled | uint8 | `1` |
| *(if infoEnabled)* | | |
| sendPublicKey | uint8 | `1` if `crc != 0x1c776d01`, else `0` |
| *(if sendPublicKey)* publicKey | uint8[256] | Blizzard addon public key (`tdata` below) |
| unkUint32 | uint32 | `0` |
| bannedUrlFlag | uint8 | `0` |
| *(if bannedUrlFlag)* url | string | not sent when flag is 0 |

Do **not** omit the public key for a non-standard CRC: the client expects 256 bytes.

There is no trailing count in TBC CMaNGOS. Packet length = sum of per-addon blocks.

Send `SMSG_ADDON_INFO` **after** `AuthCrypt.Init` (encrypted) and **before** `SMSG_AUTH_RESPONSE`. Malformed inflate → drop the socket (CMaNGOS kicks).

## Public key (`tdata`, 256 bytes)

Hex, same bytes as `AddonHandler.cpp`:

```
C3 5B 50 84 B9 3E 32 42 8C D0 C7 48 FA 0E 5D 54
5A A3 0E 14 BA 9E 0D B9 5D 8B EE B6 84 93 45 75
FF 31 FE 2F 64 3F 3D 6D 07 D9 44 9B 40 85 59 34
4E 10 E1 E7 43 69 EF 7C 16 FC B4 ED 1B 95 28 A8
23 76 51 31 57 30 2B 79 08 50 10 1C 4A 1A 2C C8
8B 8F 05 2D 22 3D DB 5A 24 7A 0F 13 50 37 8F 5A
CC 9E 04 44 0E 87 01 D4 A3 15 94 16 34 C6 C2 C3
FB 49 FE E1 F9 DA 8C 50 3C BE 2C BB 57 ED 46 B9
AD 8B C6 DF 0E D6 0F BE 80 B3 8B 1E 77 CF AD 22
CF B7 4B CF FB F0 6B 11 45 2D 7A 81 18 F2 92 7E
98 56 5D 5E 69 72 0A 0D 03 0A 85 A2 85 9C CB FB
56 6E 8F 44 BB 8F 02 22 68 63 97 BC 85 BA A8 F7
B5 40 68 3C 77 86 6F 4B D7 88 CA 8A D7 CE 36 F0
45 6E D5 64 79 0F 17 FC 64 DD 10 6F F3 F5 E0 A6
C3 FB 1B 8C 29 EF 8E E5 34 CB D1 2A CE 79 C3 9A
0D 36 EA 01 E0 AA 91 20 54 F0 72 D8 1E C7 89 D2
```

## OS / platform allow-list

Not in the addon blob. `account.os` / `account.platform` from realmd:

| Field | Allowed |
|-------|---------|
| os | `Win`, `OSX` |
| platform | `x86`; `PPC` only with `OSX` |

Unknown values: CMaNGOS logs and **rejects the session** (no `AUTH_OK`). See [session-handshake.md](../session-handshake.md).

## Source

- `mangos-tbc/src/game/Addons/AddonHandler.cpp`
- `mangos-tbc/src/game/Server/WorldSocket.cpp` (`HandleAuthSession`, after digest)
