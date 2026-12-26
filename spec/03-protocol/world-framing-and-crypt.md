# World framing and AuthCrypt

Source: `WorldSocket.cpp`, `WorldSocket.h`, `AuthCrypt.cpp`.

## Packet layout

All multi-byte integers in the **payload** are little-endian unless a specific field says otherwise.

### Client → server header (6 bytes)

Packed struct `ClientPktHeader`:

| Offset | Type | Field | Endian after decrypt |
|--------|------|--------|----------------------|
| 0 | uint16 | `size` | **big-endian** (`EndianConvertReverse`) |
| 2 | uint32 | `cmd` | little-endian |

`size` = number of bytes **following the size field** = 4 (opcode) + payload.

Payload length = `size - 4`.

Reject if `size < 4` or `size > 0x2800` or `cmd >= 0x424`.

### Server → client header (4 bytes)

Packed struct `ServerPktHeader`:

| Offset | Type | Field | Endian after encrypt |
|--------|------|--------|----------------------|
| 0 | uint16 | `size` | **big-endian** |
| 2 | uint16 | `cmd` | little-endian |

`size` = 2 (opcode) + payload. CMaNGOS: `header.size = pct.size() + 2` then reverse endian.

Payload is **not** encrypted. Only the header bytes listed below are.

## Encryption window

| Direction | Bytes encrypted | Constant |
|-----------|-----------------|----------|
| Server send | first **4** header bytes | `CRYPTED_SEND_LEN` |
| Client recv (server decrypt) | first **6** header bytes | `CRYPTED_RECV_LEN` |

If `AuthCrypt` is not initialized, encrypt/decrypt are no-ops. That covers `SMSG_AUTH_CHALLENGE` and `CMSG_AUTH_SESSION`.

## Send order

Each encrypted header depends on the one before it (`send_j`), so packets must reach the client in the order in which they were encrypted. A lock around the encryption alone is not enough: Netty queues a write from the world thread, but performs a write from its own thread at once. An `SMSG_PONG` could overtake queued packets that way. `WorldSocket.send` therefore encrypts and queues under one lock, and never writes directly; `close` waits behind the queue as well.

What client 8606 does with a swapped header: it uses the opcode as an index in its handler table without checking it against `0x424` (read `0055F463`-`0055F46B`, `[ecx+edi*4+0x74]`), and calls whatever it finds there. The crash is an `ACCESS_VIOLATION` at a random address, with `0055F9F5` and `0055FF41` below it on the stack and the garbage opcode in `EDI`. Nine crash logs between 2026-09-11 and 2026-12-26 look like that.

## AuthCrypt algorithm (TBC)

Not RC4. Custom byte mixer keyed by HMAC-SHA1.

**Init** (`AuthCrypt::Init(K)`):

```
recvSeed = 38 A7 83 15 F8 92 25 30 71 98 67 B1 8C 04 E2 AA   # 16 bytes
key = HMAC-SHA1(key=recvSeed, data=K)   # 20 bytes
_send_i = _send_j = _recv_i = _recv_j = 0
initialized = true
```

`K` is the 40-byte SRP session key.

**EncryptSend** (server, each of 4 header bytes):

```
x = (data[t] XOR key[send_i % 20]) + send_j    # uint8 wrap
data[t] = send_j = x
send_i++
```

**DecryptRecv** (server, each of 6 header bytes):

```
x = (data[t] - recv_j) XOR key[recv_i % 20]    # uint8 wrap
recv_i++
recv_j = data[t]          # original ciphertext byte
data[t] = x
```

Client uses the matching inverse. Interoperability requires this exact mixer, not OpenSSL RC4.

Note: CMaNGOS `Init` currently derives **one** key from the recv seed only (the send-seed HMAC used in some other emulators is not applied here). Match this file, not Trinity/WotLK variants, unless you verify against a 2.4.3 client.

## Opcode in the header vs payload

The opcode lives in the header, not in the payload. `WorldPacket` payload is opcode-free.

## Cooldowns (server-side)

Default none. CMaNGOS sets 5000 ms for `CMSG_WHO`, `CMSG_WHOIS`, `CMSG_INSPECT`. Extra copies during cooldown are dropped.

## Ping

Handled on the network thread, not queued:

`CMSG_PING`: uint32 ping, uint32 latency → `SMSG_PONG`: uint32 ping.

If consecutive pings arrive &lt; 27 seconds apart, increment overspeed counter; kick players when counter exceeds `MaxOverspeedPings` (default 2).

## TCP

`TCP_NODELAY` default on. CMaNGOS uses Boost.Asio `AsyncSocket`.
