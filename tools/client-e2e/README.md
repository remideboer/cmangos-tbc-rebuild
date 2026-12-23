# Automated client tests

Runs rows of the client test list in the real 8606 client: starts `wowme.exe`, logs in, enters with the character of the
test, presses its normal action buttons and compares what the client shows with the expectation.

```powershell
powershell -ExecutionPolicy Bypass -File tools\client-e2e\run-client-test.ps1 -Test 2.1 -Runs 3
```

`-DryRun` shows login, character, keys and plan of a test and starts nothing.

Needs: auth and world running, `TestAccount.Enable = 1`, `DebugMcp.Enable = 1`, no client open and nobody online.
The running world must have the commit that the test names; the script stops otherwise.

| Part | Does |
|---|---|
| `tests/<name>.ps1` | One test: character, steps with their keys, what to watch, expected result, what it does not prove |
| `run-client-test.ps1` | Start, login, key messages to the window, cleanup. Results in `logs/client-e2e/<run>/` |
| `write-plan.ps1` | Turns a test into the plan of the add-on |
| `ClientE2E/` | Observer add-on: records facts, takes the pictures. Presses nothing, judges nothing |
| `evaluate.ps1` | Compares the record with the test: `PASS`, `FAIL` or `INCONCLUSIVE` |
| `check.lua`, `evaluate-check.ps1` | Test the observer and every evaluation without a game |

| Test | Checks | Seconds | Again without a world restart |
|---|---|---|---|
| `2.1` | Execute below 20%, rage to 0, more rage is more damage | 300 (estimate) | yes |
| `2.4` | Charge: run, stop, own swing; dummy whole after a lethal blow and after 10 quiet seconds, never hits back | 240 | yes |
| `2.5-healthstone` | Making a Healthstone costs a shard | 65 | no, the stone stays |
| `2.5-threat` | Soulshatter costs a shard and halves `.threat` | 110 | yes, after 5 minutes |
| `2.6-alone` | Holy Shock on an enemy and on yourself; Righteous Defense: "Invalid target" | 110 | no |
| `2.6-companion` | Holy Shock on a companion; Righteous Defense takes its enemy over | 120 | yes |
| `2.11` | Snap Kick stops the cast, "Interrupted" on the screen, no heal | 60 to 190 | no, if the character died |

Times are estimates. `2.6-companion` has not yet run to the end in a client. `2.6-alone` fails on purpose as long as
"Invalid target" does not appear: the client only asks for a target, also after a click on the portrait of the enemy.

Order after a start of the world: `2.5-healthstone`, place Lifetap and Holyshock, `2.5-threat`, `2.4`, `2.1`,
`2.6-companion`, `2.11`, `2.6-alone`.

## How a test goes

- The observer takes a picture (jpg) when it sees the condition of a step; that tells the runner to go on with the keys
  of the next step. One tga picture means that the test is over.
- The ability under test always goes through its action button. Helper keys (F6 to F11) only prepare: select, start the
  swing, chat commands.
- A step with `setup` that is not reached makes the run `INCONCLUSIVE`, with the reason in `Setup` of `result.json`.
  That is no verdict about the ability. Other steps are judged from the record.
- Lua errors of the client are in `LuaErrors` of `result.json`; the player still sees them.
- Critical hits are recorded; test 2.1 counts them for half.
- `NotProven` in `result.json` lists what only a person can judge, such as animations. Use the pictures for that.
- The add-on is in the client only during a run; `Config.wtf` is put back afterwards.
- The script stops if a client is already open and closes only the client that it started.
- `KeysWithFocus` in `result.json` tells how many keys were sent while the client had the focus.
- A new crash report in `Errors` makes the run fail. Do not resize the window while a companion is out.

## Traps in the setup

- A character stays in the world for a minute after its client was closed in a fight, and can die then. Fight practice
  dummies where possible. Holyshock dies after `2.6-alone`, also after Lay on Hands, and Knocked can die in `2.11`.
  Only a new start of the world brings them back.
- `2.5-threat` and `2.6-companion` need their character at the practice dummies: run `place-execute.ps1 -Who Lifetap` and
  `-Who Holyshock` once per start of the world. It needs Readiness there and a living character, and resets nobody.
- The practicing guards hit dummies too. Such a dummy resets on its own clock and that ends the attack of the player, so
  `2.4` only takes a dummy at 100%.
- Execute rank 7 at full rage is lethal below 20%, and the dummy is whole again at once. `2.1` therefore goes on for a
  second round, in which Heroic Strike keeps the rage low.
- `recent_packets` keeps 64 packets. The runner stops looking after the first `CMSG_CAST_SPELL`, so `packets.json` proves
  that one cast reached the server and says nothing about later ones.

## What stays manual

- The look of movement: the run of Charge, the fall after Snap Kick, an enemy that walks to another target.
- That a dummy stays on its spot: an add-on cannot read the place of a creature. Compare the pictures.
- `2.5`: a second player or pet on the threat list. `2.6`: Righteous Defense with more than one attacker, and a click on
  the enemy itself in the world.
- `2.11`: the word on the cast bar is written down, not judged.
- Mouse clicks in the world, sound, and everything in `NotProven` of a test.

## A new test

The time of the first step runs from the login; the runner presses its first key about 12 seconds later (`Loading`).

Add the cases to `evaluate-check.ps1` first: at least one good record, one failing and one with a setup problem.
Then write `tests/<name>.ps1`. The conditions are in the table `conditions` of `ClientE2E.lua`.
