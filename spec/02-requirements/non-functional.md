# Non-functional requirements

| ID | Requirement |
|----|-------------|
| NFR-001 | Official 2.4.3 build 8606 client shall connect without a custom patch. |
| NFR-002 | World tick shall target 50 ms. Overtime ticks skip sleep but must not skip `Update`. |
| NFR-003 | Default listen ports: auth 3724, world 8085, bind 0.0.0.0 unless configured. |
| NFR-004 | `PlayerLimit` default 100 concurrent players (excluding GM exemptions as in CMaNGOS). |
| NFR-005 | Packet headers after auth shall be AuthCrypt-compatible with CMaNGOS `AuthCrypt.cpp`. |
| NFR-006 | Update field layout shall match `UpdateFields.h` for 8606 (`PLAYER_END = UNIT_END + 0x054E`). |
| NFR-007 | Opcode ids shall match `Opcodes.h` (`NUM_MSG_TYPES = 0x424`). |
| NFR-008 | MySQL shall be the v1 datastore; connection string format `host;port;user;password;database`. |
| NFR-009 | World content shall load from tbc-db-compatible schema; no parallel content format in v1. |
| NFR-010 | DBC files shall load from `DataDir/dbc`; server shall refuse start if expected DBC version mismatches (`DBCStores.cpp` checks `EXPECTED_MANGOSD_CLIENT_BUILD`). |
| NFR-011 | Map tiles shall page from disk; full-world preload is optional (`LoadAllGridsOnMaps`). |
| NFR-012 | Visibility distances: 100 / 170 / 533 yards (continent / instance / BG) unless configured. |
| NFR-013 | Network reads shall reject client packets with size &lt; 4, size &gt; 0x2800, or opcode ≥ 0x424. |
| NFR-014 | Auth connections idle 30 s without a completed command shall close. |
| NFR-015 | Passwords shall never be stored in plaintext; only `v` and `s` (and session `K`). |
| NFR-016 | Rebuild language may differ; wire bytes and SQL schema shall not. |
| NFR-017 | Logging shall be sufficient to diagnose auth failures and opcode dumps (CMaNGOS `outWorldPacketDump`). |
| NFR-018 | A single-host lab (1 auth, 1 world, 1 MySQL) shall be a supported deployment. |
| NFR-019 | Time values on the wire are little-endian integers unless a field is documented as big-endian (header size). |
| NFR-020 | Endianness: world opcode in client header is uint32 LE; size is uint16 BE (`EndianConvertReverse` on size). |
| NFR-021 | Deployment shall be containerized: Docker images for auth and world and a Docker Compose setup that includes the database ([deployment.md](../01-architecture/deployment.md#containers-java-rebuild)). |
