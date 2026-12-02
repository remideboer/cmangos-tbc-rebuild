# Sequence — account logon to realm list

Official client, auth process, MySQL. World process is not in this sequence except as a `realmlist` row.

```mermaid
sequenceDiagram
    autonumber
    participant C as Client 8606
    participant A as Auth process
    participant DB as tbcrealmd

    C->>A: TCP connect :3724
    C->>A: CMD_AUTH_LOGON_CHALLENGE username build 8606
    A->>DB: SELECT account v s bans token
    alt unknown or banned or bad IP
        A-->>C: error code
    else ok
        A->>A: SRP6 B from v s
        A-->>C: B g N s versionChallenge
        C->>C: compute A M1 K
        C->>A: CMD_AUTH_LOGON_PROOF A M1 crc
        A->>A: S K M1 verify
        alt M1 fail
            A-->>C: unknown account
        else M1 ok
            A->>A: M2
            A->>DB: UPDATE sessionkey os locale
            A-->>C: LOGON_PROOF M2 flags
            Note over C,A: status AUTHED
            C->>A: CMD_REALM_LIST
            A->>DB: SELECT realmlist realmcharacters
            A-->>C: realms name address population chars
        end
    end
```

Then the client connects to `address:port` for the world handshake ([seq-enter-world.md](seq-enter-world.md) starts there).
