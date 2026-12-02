# State — player / session

```mermaid
stateDiagram-v2
    [*] --> SocketOpen: TCP accept
    SocketOpen --> Authed: CMSG_AUTH_SESSION ok
    SocketOpen --> [*]: digest fail or timeout

    Authed --> Authed: CHAR_ENUM CREATE DELETE
    Authed --> Loading: CMSG_PLAYER_LOGIN
    Loading --> Authed: login fail
    Loading --> InWorld: added to map packets sent

    InWorld --> Transfer: teleport new map
    Transfer --> InWorld: WORLDPORT_ACK
    InWorld --> LogoutTimer: CMSG_LOGOUT_REQUEST
    LogoutTimer --> InWorld: CMSG_LOGOUT_CANCEL
    LogoutTimer --> Authed: logout complete saved
    InWorld --> DeadGhost: player died
    DeadGhost --> InWorld: resurrect
    DeadGhost --> Authed: logout

    Authed --> [*]: disconnect
    InWorld --> OfflineWait: socket closed
    OfflineWait --> InWorld: reconnect within 60s
    OfflineWait --> Authed: 60s then LogoutPlayer save
    InWorld --> [*]: process killed no save
```

Disconnect while in-world is `SetOffline` + 60 s (`ShouldDisconnect`), then `LogoutPlayer` with default save. Killing the world process skips logout; only the last committed `SaveToDB` remains. See [player-persistence.md](../05-domain/player-persistence.md).

CMaNGOS session status overlay:

- Authed → `STATUS_AUTHED`
- InWorld → `STATUS_LOGGEDIN`
- Transfer → `STATUS_TRANSFER`
