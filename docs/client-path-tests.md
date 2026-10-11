# Client-path tests (8606 choreography)

Ghidra RE exports **client reaction scripts**. CI runs them through `WowClientDouble` — not a live Ghidra process, and not a substitute for lab `p0_client`.

```text
Ghidra + MCP (research)
        ↓ export
client-paths/*.path
        ↓ ClientPathRunner
WowClientDouble → WorldSession (p0_junit)
        ↓ ui_visible: true still needs
official 8606 click (p0_client / done)
```

## When to use

| Goal | Tool |
|------|------|
| Discover which handler reads an opcode / which C2S follows an S2C | Ghidra MCP (`OGhidra/docs/cursor-mcp-operation.md`) |
| Freeze that handshake as a CI contract | `*.path` + `ClientPathRunner` |
| Domain math / SQL | Domain JUnit (unchanged) |
| UI / two-client / MPQ | Lab `p0_client` |

`ui_visible: false` means wire-only confidence is enough for that choreography step. `ui_visible: true` means the path can still run in CI, but ticking `p0_client` / `done` still needs a human 8606 click.

## `.path` format

Classpath: `tbc-tests/src/main/resources/client-paths/`.

```
# comment
id: teleport-ack-same-map
tp: TP-SL17-026
ui_visible: false
source: spec/03-protocol/packets/movement.md
ghidra: short note from decompile / xrefs
reaction: MSG_MOVE_TELEPORT_ACK -> teleport_ack
reaction: SMSG_NEW_WORLD -> worldport_ack
reaction: SMSG_FORCE_MOVE_ROOT -> force_root_ack
reaction: SMSG_FORCE_MOVE_UNROOT -> force_unroot_ack
```

| Payload kind | C2S | Body |
|---|---|---|
| `teleport_ack` | `MSG_MOVE_TELEPORT_ACK` | raw u64 guid + counter (from S2C) + time |
| `worldport_ack` | `MSG_MOVE_WORLDPORT_ACK` | empty |
| `force_root_ack` | `CMSG_FORCE_MOVE_ROOT_ACK` | raw guid + counter + MovementInfo at player |
| `force_unroot_ack` | `CMSG_FORCE_MOVE_UNROOT_ACK` | same |

Opcode names must match `Opcodes.name(id)`.

## API

```java
ClientPath path = ClientPathLoader.load("client-paths/teleport-ack-same-map.path");
client.clear();
// … trigger server S2C …
int sent = ClientPathRunner.react(client, world, path);
```

## Pilot

- Path: `teleport-ack-same-map.path`
- TP: `TP-SL17-026`
- Tests: `ClientPathRunnerTest`, `Slice17P0Test.tpSl17TeleportAckAfterRepopShouldKeepGhostAtSpiritHealer`

## Export session (scripted Ghidra)

Maven never starts Ghidra. To **produce drafts** automatically:

1. Copy `OGhidra/export-session.env.example` → `OGhidra/export-session.env` and set `WOW_CLIENT_BIN` to local 8606 `Wow.exe`.
2. Run:

```bat
cd OGhidra
export_client_path_session.bat -Tp TP-SL17-026
```

That runs `analyzeHeadless` (import/analyze once into `OGhidra/projects/wow8606`) then `ExportClientPathHints.java`, writing `client-paths/drafts/<id>.path.draft` (gitignored).

Options: `-SkipAnalyze` (re-export only), `-OpenGui` (launch Ghidra for Cursor MCP).

Promote a draft: uncomment `reaction:` lines, save as `client-paths/<id>.path`, add/adjust a `ClientPathRunner` test. Do not treat drafts as `p0_client`.

## Export checklist (interactive MCP)

1. Open 8606 client in Code Browser with OGhidraMCP up (or use `-OpenGui` after the script).
2. Find the S2C handler (string / opcode xref).
3. Note the C2S reply layout (packed vs raw GUID, counters).
4. Add a `reaction:` line; cite packet file in `source:`.
5. Write a failing collaboration test that loads the path, then green with `ClientPathRunner`.
6. Set `ui_visible` honestly — do not mark lab done from the path alone.
