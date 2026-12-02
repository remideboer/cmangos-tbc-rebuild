# C4 Level 3 — Auth process (`realmd`)

```mermaid
flowchart TB
    Client[Official client TCP]
    Listener[AsyncListener AuthSocket]
    Sock[AuthSocket state machine]
    SRP[SRP6]
    Realms[RealmList cache]
    DB[(tbcrealmd)]

    Client --> Listener --> Sock
    Sock --> SRP
    Sock --> Realms
    Sock --> DB
    Realms --> DB
```

## Components

| Component | Source | Responsibility |
|-----------|--------|----------------|
| `main` | `src/realmd/Main.cpp` | Load `realmd.conf` (`Realmd_` env prefix), OpenSSL, `LoginDatabase`, signals, `io_context` |
| `AsyncListener<AuthSocket>` | `src/shared/Network/` | Accept on `BindIP`:`RealmServerPort` |
| `AuthSocket` | `src/realmd/AuthSocket.cpp` | Per-connection auth state machine |
| `SRP6` | `src/shared/Auth/SRP6.cpp` | Verifier, B, S, K, M1/M2 |
| `RealmList` | `src/realmd/RealmList.cpp` | In-memory copy of `realmlist`, refresh interval |
| `LoginDatabase` | shared DB layer | MySQL pool + delay thread |

## AuthSocket states

From `AuthSocket::eStatus`:

| State | Allowed commands |
|-------|------------------|
| `STATUS_CHALLENGE` | `CMD_AUTH_LOGON_CHALLENGE` (0x00), `CMD_AUTH_RECONNECT_CHALLENGE` (0x02) |
| `STATUS_LOGON_PROOF` | `CMD_AUTH_LOGON_PROOF` (0x01) |
| `STATUS_RECON_PROOF` | `CMD_AUTH_RECONNECT_PROOF` (0x03) |
| `STATUS_AUTHED` | `CMD_REALM_LIST` (0x10), reconnect not required |
| `STATUS_CLOSED` | none |

Idle connections close after **30 seconds** without a completed command (`m_timeoutTimer`).

## Database writes on success

After valid M1:

- Store hex `K` in `account.sessionkey`
- Store OS / platform / locale on the account row
- Insert `account_logons`
- Reset `failed_logins`

World process later **reads** `sessionkey` and never talks to this socket.

## Threading

- N listener threads (`ListenerThreads`, default 1) run `boost::asio::io_context`.
- One DB delay thread for async queries.
- No world tick. CPU cost is crypto + SQL.

## Rebuild mapping

Implement as a standalone service:

- `auth.net` — accept + command dispatcher
- `auth.srp6` — math identical to `SRP6.cpp`
- `auth.realms` — poll `realmlist`
- `auth.persist` — `account` / `account_banned` / `ip_banned` / `realmcharacters`
