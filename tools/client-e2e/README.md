# Automated client test (proof: test 2.1, Execute)

Runs one row of the client test list in the real 8606 client: starts `wowme.exe`, logs in as `tester`, enters with
`Execute`, presses the normal action button and compares what the client shows with the expectation.

```powershell
powershell -ExecutionPolicy Bypass -File tools\client-e2e\run-client-test.ps1 -Runs 3
```

Needs: auth and world running, `TestAccount.Enable = 1`, `DebugMcp.Enable = 1`, no client open and nobody online.

| Part | Does |
|---|---|
| `run-client-test.ps1` | Start, login, key messages to the window, cleanup. Results in `logs/client-e2e/<run>/` |
| `ClientE2E/` | Observer add-on: health, rage, icon colour, damage, screenshots. Presses nothing, judges nothing |
| `evaluate.ps1` | Compares the record with the expectation: `PASS`, `FAIL` or `INCONCLUSIVE` |
| `check.lua`, `evaluate-check.ps1` | Test the observer and the evaluation without a game |

- The add-on is in the client only during a run; `Config.wtf` is put back afterwards.
- The script stops if a client is already open and closes only the client that it started.
- `KeysWithFocus` in `result.json` tells how many keys were sent while the client had the focus.
- A new crash report in `Errors` makes the run fail.
- `INCONCLUSIVE` with `Setup` in `result.json` means that the test could not be done: wrong place, no whole dummy in
  melee range, no swing, or a dummy that became whole again during the fight. That is no verdict about Execute.
- The running world must have commit 6409fd70 (practice dummies that stay whole); the script stops otherwise.
- `place-execute.ps1` puts Execute back at the dummies. It needs Readiness there and resets no other character.
- Only "You can't do that yet" counts as a refusal of Execute.
- Targeting and the first swing use a helper key (F9). Execute itself goes through action button 4.
- It does not judge animation or sound.
