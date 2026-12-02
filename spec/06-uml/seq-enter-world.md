# Sequence — world auth, character enum, enter world

```mermaid
sequenceDiagram
    autonumber
    participant C as Client 8606
    participant W as World process
    participant Login as tbcrealmd
    participant Char as tbccharacters
    participant WorldDB as tbcmangos
    participant Tick as World tick

    C->>W: TCP connect :8085
    W-->>C: SMSG_AUTH_CHALLENGE serverSeed
    C->>W: CMSG_AUTH_SESSION build account clientSeed digest addonZlib
    W->>Login: SELECT account sessionkey expansion bans os platform
    W->>W: SHA1 digest check
    W->>W: AuthCrypt.Init K
    W-->>C: SMSG_ADDON_INFO
    W->>Tick: enqueue Session
    W-->>C: SMSG_AUTH_RESPONSE AUTH_OK expansion
    C->>W: CMSG_CHAR_ENUM
    W->>Char: SELECT characters plus pet guild equipment
    W-->>C: SMSG_CHAR_ENUM
    C->>W: CMSG_PLAYER_LOGIN guid
    W->>Char: LoginQueryHolder full graph
    Char-->>W: rows
    W->>WorldDB: templates already in memory
    W-->>C: MSG_SET_DUNGEON_DIFFICULTY
    W-->>C: SMSG_LOGIN_VERIFY_WORLD
    W-->>C: SMSG_ACCOUNT_DATA_TIMES
    W-->>C: SMSG_FEATURE_SYSTEM_STATUS
    W-->>C: SMSG_EXPECTED_SPAM_RECORDS SMSG_MOTD
    W-->>C: rest bind tutorials difficulty spells unlearn actions factions timeSpeed
    opt first login cinematic 0
        W-->>C: SMSG_TRIGGER_CINEMATIC
    end
    W->>W: Map.add player load grids
    W-->>C: SMSG_UPDATE_OBJECT createSelf plus nearby
    W-->>C: SMSG_INIT_WORLD_STATES
    W-->>C: SMSG_TIME_SYNC_REQ
    Note over C: Player in world STATUS_LOGGEDIN
    C->>W: CMSG_NAME_QUERY CMSG_TIME_SYNC_RESP
    C->>W: MSG_MOVE_HEARTBEAT
    C->>W: CMSG_MESSAGECHAT
```

Ordered payloads: [packets/login-burst.md](../03-protocol/packets/login-burst.md). Create-self: [packets/update-object.md](../03-protocol/packets/update-object.md), [packets/create-self.md](../03-protocol/packets/create-self.md). Addons: [packets/addons.md](../03-protocol/packets/addons.md).

Create-character inserts into `characters` + child tables before enum would show them. See [packets/character.md](../03-protocol/packets/character.md).
