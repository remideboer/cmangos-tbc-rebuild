# Test plan (guard rail)

Contract for **human QA** and **automated development**. Canonical cases live in [test-cases.yaml](test-cases.yaml). The human P0 index is [acceptance-tests.md](acceptance-tests.md). How to implement: [rebuild-method.md](rebuild-method.md). Do not invent opcodes, world-state ids, or spell ids; copy them from the cited spec files or the CMaNGOS handler.

Client: official **2.4.3 build 8606** only. Do not patch the client.

Scenarios, results and defects of the tests in the real client (Dutch Gherkin, outside `mvn test`): [client-e2e/README.md](client-e2e/README.md).

```mermaid
flowchart LR
  sliceN[Implement_slice_N]
  p0n[P0_TP_SLn]
  inv[TP_INV]
  prev[P0_slices_1_to_N]
  gate{all_pass}
  next[Slice_N_plus_1]
  sliceN --> p0n
  p0n --> inv
  inv --> prev
  prev --> gate
  gate -->|yes| next
  gate -->|no| sliceN
```

## Audiences

| Who | Reads | Does |
|-----|-------|------|
| Human QA | this file + [acceptance-tests.md](acceptance-tests.md) | Lab + 8606 client; tick P0 checkboxes; optional P1 |
| Implementing agent / CI | this file + [test-cases.yaml](test-cases.yaml) + [implementation-order.md](implementation-order.md) + [rebuild-method.md](rebuild-method.md) | Must not mark slice N complete or start N+1 until every `severity: P0` case with `slice: N` is **pass** (or **blocked**: opcode/id missing from spec **and** C++) **and** a player would see that slice’s Milestone and Build. After every protocol/login change, run `slice: inv` |

YAML is the source of truth for case **IDs**, oracles, and severity. It is not a cap: if the Milestone/Build needs a check YAML forgot, append a `TP-*`. Acceptance-tests.md lists the same P0 IDs with one-line scenarios so QA does not need YAML. Continue-rebuild: fill the lowest hollow **non-PvP/BG** Milestone/Build first; skip PvP/Battlegrounds (slice 10 WSG, 16, 22–25) until other Vision-In gaps are closed ([implementation-order.md](implementation-order.md) Priority).

## Lab

Follow [what-to-reuse.md](what-to-reuse.md).

| Need | Value |
|------|--------|
| MySQL | Four DBs: `tbcrealmd`, `tbcmangos`, `tbccharacters`, `tbclogs` |
| World content | tbc-db via `InstallFullDB.sh` |
| DataDir | Extracted `dbc/`, `maps/`; `vmaps/`/`mmaps/` for LOS/path |
| Ports | Auth **3724**, world **8085** (unless configured) |
| Accounts | ≥2 player accounts (sample rows in `realmd.sql`); one `gmlevel` 3 for GM cases |
| Client | Unmodified 2.4.3 build **8606** (two instances for social/PvP) |
| Maps used in P0 | Elwynn / Durotar starters; RFC **389**; WSG **489**; arena **559** / **562** / **572** |

Do not commit MPQ, DBC binaries, or `maps/` into the spec repo.

## Case IDs and schema

IDs are stable. Do not renumber when adding cases; append.

| Prefix | `slice` field | When it runs |
|--------|---------------|--------------|
| `TP-SL{nn}-{nnn}` | `1`–`34` | Slice gate for that slice |
| `TP-INV-{nnn}` | `inv` | Every CI / after every protocol or login change |
| `TP-NEG-{nnn}` | `neg` | v1 must-not; failing means someone implemented vision-Out as a pass criterion |

Fields in YAML: `id`, `slice`, `severity` (`P0` gate / `P1` coverage / `P2` soak), `method` (`client` / `sql` / `packet` / `log` / `spec`), `fr`, `us`, `spec` (paths under `spec/`), `preconditions`, `steps`, `expect`, `automation`.

Result values used by agents: `pass` | `fail` | `blocked` (opcode/id missing from **both** spec and C++; cite both) | `skip` (precondition not met, e.g. no second client).

**`skip` is not a pass.** A slice with skipped P0 is not complete. Obtain the lab (second client, hunter character, etc.) or mark **blocked** with a spec gap.

## Oracles

| `method` | Pass if |
|----------|---------|
| `client` | Official 8606 UI/behavior matches `expect` |
| `packet` | Capture/decode matches opcode, field order, endianness, packed vs raw GUID in the cited packet file |
| `sql` | Query in `expect` holds after the steps |
| `log` | Server log contains the cited message (e.g. missing `ScriptName`) and process did not crash |
| `spec` | Named spec file exists and contains the cited ScriptName / spell id / opcode (docs-era until code exists) |

A case may list several methods; all listed must pass.

## Four gates

### 1. Slice gate

[implementation-order.md](implementation-order.md): do not start slice N+1 until slice N is done.

**Done** means: a player would see that slice’s **Milestone** and **Build**, and every `severity: P0` case with `slice: N` in [test-cases.yaml](test-cases.yaml) is **pass**. Named YAML is necessary, not sufficient. CI stand-in: `WowClientDouble` decodes the S2C the 8606 client uses to show that behavior (not an internal flag). Official 8606 click is still required for `p0_client` / `done` from slice 4.

### 2. Regression gate

After finishing slice N, re-run all P0 cases for slices **1 … N** plus `TP-INV-*`. A new slice that breaks login or MovementInfo is a fail, even if the new feature works.

### 3. Invariant gate (`TP-INV`)

Always fail the run if any `TP-INV-*` fails. These encode [constraints.md](../00-overview/constraints.md) and handshake rules: build 8606, header layout, AuthCrypt window, no `SMSG_CAST_FAILED`, packed vs raw GUID per packet file, login-burst order, `catalog` opcodes not treated as player features.

### 4. Negative gate (`TP-NEG`)

Vision-Out stays Out. v1 is **not** complete because Warden, playerbots, SOAP/RA, or AH-bot internals exist. Those must not appear as P0 pass criteria. See [vision.md](../00-overview/vision.md) non-goals.

### Boss gate (slices 30–33)

P0 is **not** every ScriptName.

| Severity | What |
|----------|------|
| P0 | Missing `ScriptName` logs and does not crash (FR-SCR-003); Gruul Growth **36300** / **30 s**; instance spec files exist |
| P1 | One named boss per instance file under [scripts/](../05-domain/scripts/) with a spell-id oracle from that file |

## Agent loop

1. Read slice N docs listed in [implementation-order.md](implementation-order.md) **and** the CMaNGOS handler for that behavior ([rebuild-method.md](rebuild-method.md)).
2. Implement **only** that slice (plus fixes for failing INV/regression).
3. Execute all `slice: N` P0 cases (`client` and/or `automation` substitute).
4. Execute `TP-INV-*` and all earlier slices’ P0.
5. If any fail: **fix the implementation**. Do not edit a test to match a wrong opcode, GUID packing, or world-state id.
6. Mark slice complete only when those YAML cases are **pass** **and** the Milestone/Build is player-visible on the wire. If YAML is thinner than the milestone, append a `TP-*` first.

Method: [rebuild-method.md](rebuild-method.md). `spec_status: deep` is the packet layout — still open the CMaNGOS handler for *when* that packet is sent. If `spec_status: catalog`, implement from the listed handler; still do not invent opcodes.

## Automation substitutes

| Slices | Without a GUI client |
|--------|----------------------|
| 1–2 | Binary session capture or a small 8606 packet fuzzer (auth command stream + world handshake) |
| 3+ SQL | Direct `SELECT` on `account`, `characters`, `item_instance`, `instance` |
| 4+ world | Real 8606 client **or** a replay of a recorded session. This spec does **not** require writing a fake client |
| 30–34 `spec` | File existence + ScriptName/spell-id grep until a world process exists |

Honesty: a packet fuzzer that never enters world does not pass slice 4.

## Out of this test plan

- Official 8606 GUI client is lab-only (not GitHub Actions). Java P0 runs on every push: `tbc-server/.github/workflows/test.yml` (`mvn test`).
- No fake client.
- No fight scripts or opcodes that are not already in domain/protocol files.
- Vision-Out: playerbots, Warden scans, SOAP (`7878`), RA (`3443`), AH-bot internals, extractors, Calendar, player vehicles, client builds other than 8606.

## How to add a case

1. Append to [test-cases.yaml](test-cases.yaml) with the next free `TP-SL{nn}-{nnn}` / `TP-INV` / `TP-NEG` id.
2. If it is P0, add one checkbox line under that slice in [acceptance-tests.md](acceptance-tests.md).
3. Cite an existing spec path (and the CMaNGOS handler when the layout is catalog-only). **blocked** means the opcode, spell id, or world-state id is missing from **both** spec and C++ — not a license to invent ids. Thin YAML is not blocked: append a `TP-*`.
