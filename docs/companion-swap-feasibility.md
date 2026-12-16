# Seamless companion swap: 8606 feasibility

**Current experiment: [loading transfer without character select](#loading-transfer-tp-comp-swap-005).**
`SMSG_NEW_WORLD` resets the 8606 object manager (Ghidra `FUN_00403170`).
CompanionPartyBar **Play** begins `SMSG_TRANSFER_PENDING` + `SMSG_NEW_WORLD`,
then `MSG_MOVE_WORLDPORT_ACK` enters the companion and summons the former
player. Character selection is not used. Native verification is pending.

**Seamless switching (no loading) remains blocked.** Removing Alder during the
swap failed immediately (TP-COMP-SWAP-001). Retaining him failed on client
shutdown (TP-COMP-SWAP-002). Both sequences remain offline only, with the
interactive guard in place (TP-COMP-SWAP-003).

## Native result, 2026-12-16 11:53:40 (local time)

- On `wowme.exe` build 8606, `B` in session 1 produced error 132 in
  Northshire. The crash report identified local GUID 2 (Beryl) with name
  `Unknown`. It does not establish why the name wasn't resolved.
- The lab logged two `SMSG_DESTROY_OBJECT` sends. The first is the summoned
  pet during dismissal. The second follows `SMSG_WEATHER` and retires Alder
  (player GUID 1). This mapping is from the server code and wire replay;
  the terminal recorded opcode names, not the destroy payloads.
- The server processed item and name queries and an eight-byte
  `CMSG_SET_ACTIVE_MOVER` at 11:53:40.647. `player=Beryl` is the server's
  current binding, **not** the mover GUID. `MiscHandler.setActiveMover`
  consumes the value without comparing it. The trace doesn't establish
  which mover the client selected, whether it processed Alder's removal,
  or whether the camera or UI followed. No UI acknowledgment is inferred.
- The crash report is timestamped 11:53:40.770. The 123 ms difference is
  not a safe delay or a measure of successful handoff latency. Don't repeat
  the original sequence against the native client.

## What the client distinguishes

The headless `wow8606` Ghidra project identifies its `Wow.exe` as SHA-256
`8f8d7f4cf3909e61fd34b09df9c9b56c21aec76a9ad1883353f1fa5d9b8411e2`,
matching the lab's stock executable. The launcher prefers a separate
`wowme.exe`; this trace is not a live test of that build.

- **Map:** `SMSG_LOGIN_VERIFY_WORLD` reads the map and position. The traced
  handler compares the map with the current one. Its payload contains no
  character GUID. Same-map repositioning does not identify a different player.
- **Character:** compressed and plain [object updates](../spec/03-protocol/packets/update-object.md)
  converge on the same reader. Both CREATE types use the same creation path.
  For a **new** object, the instruction listing in `0046d510` tests the
  `UPDATEFLAG_SELF` bit at `0046d60f` and the branch at `0046d61b` copies
  the incoming GUID into the object manager before allocation. The flags
  come from `00469f30`; the decompiler omitted this branch as unreachable.
  For a player (type 4, mask `0x19`), the client compares the incoming GUID
  with the object manager's local player GUID. The field count is `0x638`
  (1,592) on a match and `0x28A` (650) otherwise. Allocation uses the same
  distinction: 6,368 versus 2,600 bytes of fields. See `0046a300`.
- **Return path:** an existing or cached object follows `0046cc80` instead
  of the fresh SELF branch. B's summoned body uses a different pet GUID.
  A, however, was previously local. Out-of-range removal can retain a cached
  object and skips current self. The normal object-manager initialization
  clears its local GUID; the existing-object path isn't equivalent to that
  initialization. A retained A cannot be assumed to support a fresh SELF.
- **Consequence:** the first private inventory field is index 650, immediately
  outside the shorter range. Coinage is index 1,461. See
  [update-fields.yaml](../spec/03-protocol/update-fields.yaml). Do not send
  a full private update for B while the client still considers A local.
- **Control:** `SMSG_CLIENT_CONTROL_UPDATE` resolves a unit and toggles control.
  A changed nonzero mover can cause `CMSG_SET_ACTIVE_MOVER` with its GUID.
  This is conditional, not an acknowledgment that the player UI switched.
  [Movement](../spec/03-protocol/packets/movement.md) itself carries no
  character GUID. The server's `MovementHandler.move` uses `s.player()`.
- **Camera:** the stock world-entry path in `004a7ef0` guards initial
  camera attachment. Changing SELF does not repeat that initialization.
  The local-view reset in `0049ccf0` can resolve the current player, but
  `SMSG_CLEAR_FAR_SIGHT_IMMEDIATE` only clears an active remote view.
  It is not a general request to follow a newly created SELF.
- **UI:** `SMSG_ACTION_BUTTONS` reads 132 entries and `SMSG_INITIAL_SPELLS`
  reads a separate spell list and cooldowns. Neither packet selects the
  local character. Seeing B's buttons alone would be a false positive.
- **Player name:** stock `UnitName("player")` (`00543dc0`) takes a special
  branch that reads a stored name (`005b3f20`) before the ordinary unit
  lookup. `UnitGUID("player")` (`00543ca0`) instead resolves the unit token
  via `00541e70`. A correct GUID or world tooltip does not prove the player
  name changed. The trace does not establish what refreshes that name.

To reproduce, use the [client-path workflow](client-path-tests.md) on the
matching image. Follow packet registrations, not raw constant hits. From the
object-update handler follow CREATE types 2/3, then compare the type-4
allocation decision with the type-mask `0x19` values-loop bound. No draft
reaction is promoted: the existing teleport path does not cover identity.

## Why the existing server paths cannot serve as the proof

`CompanionService` builds a pet GUID for the visible creature and keeps the
character snapshot detached. Its live body is not a player object.
`WorldSession.logout` removes the player and sends `SMSG_LOGOUT_COMPLETE`;
`enterWorld` calls the [login burst](../spec/03-protocol/packets/login-burst.md).
These are separate lifecycle operations, not an in-world transition.
CMaNGOS `HandlePlayerLogin`, `SendInitialPacketsBeforeAddToMap`,
`BuildCreateUpdateBlockForPlayer` and `LogoutPlayer` likewise distinguish
initialization, owner-only fields and teardown.

## Reproducible experiment (2026-12-16)

The independent backup and disposable restore each matched all 3,032 files
in the original SHA-256 manifest before launch. No executable was modified.
The disposable copy has the read-only `CompanionSwapCheck` observer.
`/swapcheck` compares identity, money, item positions, spells, actions and
quest titles with the preceding sample. It forgets the baseline on world
exit/entry. It does not initiate swaps or confirm the camera or movement.

The [wire scenarios](../tbc-tests/src/test/resources/features/companion_swap_lab.feature)
use one `WowClientDouble` each and a test-only `CompanionSwapLab`. The original
order is: dismiss B's pet and retain its synchronized snapshot; detach A;
use the normal same-map entry burst (including `SMSG_LOGIN_VERIFY_WORLD`,
initial spells, action buttons, item creates, CREATE_OBJECT2 SELF); destroy
A's player object by raw GUID. Repeat with the saved A and destroy B. This
is an **offline replay only**, not an approved handshake. The lab does not
resummon A, test AI ownership, or implement a production input barrier.

The test decodes both self GUIDs, money, backpack item GUIDs, quest, spells
and buttons, excludes new-world, logout-complete and cinematic packets,
then verifies the B-only button clear on subsequent normal logins. Those
logins are outside the measured interval. The Lua 5.1 check in
`tools/companion-swap/check.lua` tests the observer only.

**Local checkpoint:** the wire scenario, realm smoke test, Lua 5.1 checks
and full reactor with JaCoCo passed. Two live command matrix tests skipped
because the normal auth service on 3724 was down. Neither those skips nor
the test double count as `p0_client`.

## One-way diagnostic (TP-COMP-SWAP-002, offline only)

The server still detaches Alder and binds Beryl. Only the pet is destroyed
on the client. The test compares every raw destroy GUID through the next
world tick against the pet GUID from `SMSG_PET_SPELLS`. It also checks
Beryl's self fields and that a return attempt sends nothing. The console
does not expose the original replay. A lingering Alder model is expected
to be possible and is **not** an AI companion.

**Native result, 2026-12-16 12:02:57 (two humans):** Beryl was controllable
and the spellbook and inventory switched. The camera stayed on Alder and
the visible action-bar layout did not switch. Both characters had the same
appearance, so the portrait result was inconclusive. There was no immediate
crash. This does not prove that retiring Alder is safe.

The one-way fixture now uses different races and a distinct first action
page. Compare the **player frame** portrait, not the target or companion
frame. Compare `/swapcheck`'s `actions` change with the visible buttons:
the observer samples all 132 slots, not which page the UI is displaying.
The original round-trip replay still uses two humans. No camera behavior
or packet order changed in this fixture revision.

**Native result, 2026-12-16 (human → gnome):** the camera remained on
Alder. The action bar appeared to change only after trying to equip Beryl's
robe. `LoginBurst` sends `SMSG_ACTION_BUTTONS` before Beryl's SELF create;
the equipment path does not resend it. A delayed UI refresh is plausible,
but there are no before/after action samples to distinguish that from a
change of active page.

Beryl could summon Alder through the companion bar. `CompanionSwapLab.present`
removes Alder from the server map and marks him offline without reserving a
companion slot. `CompanionService.summon` can therefore create a new body
from his snapshot while his old player object remains on the client.
This is not evidence of two active player sessions or a completed reversal.

**Native result, 2026-12-16 13:34:11 (session 1):** the lab bound Beryl
(race 7) and logged the action buttons during the swap. The auto-equip
request followed at 13:34:21. The screenshots establish the following:

- `/swapcheck` read `Alder 0x0000000000000002 (202c)`: Alder's name with
  Beryl's GUID and wallet. `unchanged` compares consecutive samples, not
  the result against the intended character.
- The player frame showed the gnome portrait but still said Alder. The
  tooltip identified Beryl as a level 1 gnome mage. Fireball was visible
  in slot 6 by the screenshot, not necessarily immediately after the swap.
- The companion sample preceded dismissal. After the summoned Alder was
  dismissed, the companion slots were empty but the camera still followed
  the original human Alder. Dismissing the companion did not remove him.

## Cleanup failure and lab guard (TP-COMP-SWAP-003)

On 2026-12-16 at 13:44:52, closing the client after the 13:34 swap crashed
with Beryl, GUID 2, still reported as local. Five Swap Lab reports
(11:53:40, 12:04:45, 12:14:59, 12:20:24 and 13:44:52) share the first
three frames `00469617`, `00469662`, `0046A612`. The first run came
through packet dispatch. The other four have `0046D07F` as the next frame.
The 12:20:24 stack also matches the stock disconnect path.

In the stock client trace, explicit destruction and world shutdown both
reach object cleanup. Cleanup chooses how to release an object by comparing
its GUID with the **current** local GUID. Alder was created as local, but
Beryl is local at shutdown. A mismatch between creation and cleanup is a
plausible explanation, not proof of which object failed in `wowme.exe`.
Delaying removal is not a fix. Refreshing the portrait or name alone
does not establish that the client can exit safely.

The manager initialization paths traced were world entry and
[map transfer](../spec/03-protocol/packets/instance.md). `SMSG_NEW_WORLD`
tears down the old manager before creating another. It is not a recovery
step after a second SELF. Ordinary [logout](../spec/03-protocol/packets/logout.md)
returns to character selection. Neither meets the seamless requirement.
No supported in-world transition or client extension has been demonstrated.

The console no longer dispatches `B`. The login-backed fixture also rejects
the replay before dismissal. The guard scenario verifies zero outgoing
packets and then dismisses the original pet normally. This is not a
client fix or proof of a safe swap.

## Loading transfer (TP-COMP-SWAP-005)

Automated handoff on one connection: dismiss the companion body (pose
synced to the character snapshot), detach the current player without
`SMSG_LOGOUT_COMPLETE`, send `SMSG_TRANSFER_PENDING` + `SMSG_NEW_WORLD`
(even on the same map), and on `MSG_MOVE_WORLDPORT_ACK` run the normal
login burst for the companion character then summon the former player.
Wire: `companion_swap_lab.feature` `@tp-comp-swap-005`. Native: enable
CompanionPartyBar, summon Beryl as Alder, press **Play**, confirm loading,
then `/swapcheck`, camera, name and clean exit.

## Logout and character selection (TP-COMP-SWAP-004)

Only `companion-swap-lab.conf` sets `InstantLogout = 0`. A normal player
can go straight to character selection when logout is allowed. Combat,
duel and falling restrictions still apply. The client initiates logout
and explicitly chooses the next character. There is no forced login,
second SELF in the same world, or PowerShell switch command.

The packet test uses one `WowClientDouble` for Alder → Beryl → Alder
and a final Beryl login. It checks pet removal before logout completes,
both entries on the character screen, Beryl's login position against
her summoned body's CREATE, distinct character data and the saved
Fireball edit. It cannot verify the camera, UI or clean client exit.
Automatic companion reversal is outside this first login test. Leave
the companion slots empty after switching to isolate the login behavior.

### Running the disposable realm

1. Run `mvn -f tbc-server/pom.xml test`. In a private PowerShell window run
   `.\tbc-server\tools\companion-swap\run-lab.ps1` from the workspace root.
   It uses the Maven test classpath and the normal auth/world handlers on
   loopback ports **13724 / 18085**. H2 and both characters exist only in
   this test process. H2 warns on MySQL bitwise realm-flag updates at
   startup/shutdown; the single seeded realm is already online. The smoke
   test checks its address, port and flags. No normal realm config is used.
2. With only the **disposable** client closed, set its `realmlist.wtf` to
   `set realmlist 127.0.0.1:13724`. Relaunch that copy. Use only `SWAPLAB`
   and the temporary password shown in the lab terminal. If the realm name
   isn't **Swap Lab**, stop. Enable `CompanionPartyBar` and `Companion Swap
   Check (lab)`. Never share passwords or the entire terminal.
3. In **Transfer lab ready**, enter as **Alder** (human warrior,
   101 copper, Brackwater Vest, Heroic Strike). Run `.companion summon Beryl`
   and `/swapcheck`. While stationary and out of combat, press CompanionPartyBar
   **Play** (preferred) or `/logout` and select Beryl.
4. Expect a loading screen. Before moving gear, check `/swapcheck`, player
   name, gnome portrait, camera, movement, 202 copper, Seer's Robe and
   Fireball in slot 6. After **Play**, Alder should appear as the companion.
   Look for duplicate bodies. A fresh `/swapcheck` baseline is expected on
   each world entry.
5. Add Fireball from the spellbook to Beryl's slot 1. Use `/logout` and
   select **Alder**. Verify his name, camera, bags and Heroic Strike.
   Log out to **Beryl** again and confirm her slot 1 edit persisted.
6. Verify the disposable client exits cleanly. `Q` and Enter discards the lab.
   Restore `set realmlist 127.0.0.1` in the disposable copy for normal use.

The launcher writes a live trace to `tbc-tests/target/swap-login-lab.log`,
replaced on each launch, separate from the original `swap-lab.log`.
It includes session login markers and selected incoming opcode names/sizes.
The temporary password stays in the private PowerShell window. The log
does not capture `/swapcheck`, rendered UI or camera state. `InboundOpcodeTrace`
filters movement and certain replies; absence from this log does not
prove absence on the wire.

## Separate seamless acceptance (still blocked)

1. Launch a verified restored client on an isolated lab realm. Confirm normal
   login and companion summon. Use two living, same-account characters whose
   bags, money, spells, quests and action bars visibly differ. Record both
   baselines before the experiment.
2. With a supported in-world identity transition, demonstrate A → B → A
   on one connection on the same outdoor map. Record local player identity,
   camera and movement, private inventory, talents, resources, cooldowns,
   spellbook, quest log and action bars at each step. Verify a bag move as B
   persists only for B after switching back and reconnecting.
3. Check the client view for loading or character selection and the trace
   for `SMSG_NEW_WORLD` or `SMSG_LOGOUT_COMPLETE`. Any of these fails the
   seamless criterion. Require clean logout, disconnect and client exit
   after the round trip. Record actual ordering and replies before specifying
   any server handoff. If the transition cannot be demonstrated, leave the
   server and AddOn disabled for this feature.
