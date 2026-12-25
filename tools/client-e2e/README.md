# Automated client tests

Runs rows of the client test list in the real 8606 client: starts `wowme.exe`, logs in, enters with the character of the
test, presses its normal action buttons and compares what the client shows with the expectation.

```powershell
powershell -ExecutionPolicy Bypass -File tools\client-e2e\run-client-test.ps1 -Test 2.1 -Runs 3
```

`-DryRun` shows login, character, keys and plan of a test and starts nothing.

Needs: auth and world running, `TestAccount.Enable = 1`, `DebugMcp.Enable = 1`, no client open and nobody online.
The running world must have the commit that the test names; the script stops otherwise. It also stops when the world runs
without `tbcnav.dll`, or when `world.log` says `Navigation: NOT loaded` after its last start: then enemies do not walk around
obstacles. A world from before 32a2c66c writes no such line; for that one only the library counts. `start-world.ps1` starts the
world with it and checks that. Do not start the world from Git Bash yourself: its own libraries keep `tbcnav.dll` out.

| Part | Does |
|---|---|
| `tests/<name>.ps1` | One test: character, steps with their keys, what to watch, expected result, what it does not prove |
| `run-client-test.ps1` | Start, login, key messages to the window, cleanup. Results in `logs/client-e2e/<run>/` |
| `write-plan.ps1` | Turns a test into the plan of the add-on |
| `ClientE2E/` | Observer add-on: records facts, takes the pictures. Presses nothing, judges nothing |
| `evaluate.ps1` | Compares the record with the test: `PASS`, `FAIL` or `INCONCLUSIVE` |
| `start-world.ps1` | Starts the world with the path library and checks that it is loaded |
| `walk-up.ps1`, `cooldown-reset.ps1`, `kill-xp.ps1`, `dummies.ps1` | Parts that several tests share |
| `scenarios.csv`, `scenario.ps1` | What each test needs from the world, and the refusal of a test that failed the check before a round |
| `navigation.ps1` | Reads the `Navigation:` line of the last start |
| `tick-errors.ps1` | Counts the ticks that the world broke off during a run. A test then gives no verdict; one with `Ticks` fails |
| `check.lua`, `evaluate-check.ps1` | Test the observer and every evaluation without a game |

| Test | Checks | Seconds | Again without a world restart |
|---|---|---|---|
| `2.1` | Execute below 20%, rage to 0, more rage is more damage | 300 (estimate) | yes |
| `2.4` | Charge: run, stop, own swing; dummy whole after a lethal blow and after 10 quiet seconds, never hits back | 240 | yes |
| `2.5-healthstone` | Making a Healthstone costs a shard | 65 | no, the stone stays |
| `2.5-cooldown` | A used Healthstone heals; the next one shows a cooldown of 2 minutes | 60 | yes, after 2 minutes |
| `2.5-threat` | Soulshatter costs a shard and halves `.threat` | 110 | yes, after 5 minutes |
| `2.6-alone` | Holy Shock on an enemy and on yourself | 110 | no |
| `2.6-companion` | Holy Shock on a whole companion and a whole paladin shows the full heal; Righteous Defense takes its enemy over | 120 | yes |
| `2.7-preparation`, `2.8-coldsnap`, `2.8-readiness` | Preparation, Cold Snap and Readiness make other spells ready again | 25 | after 10 minutes |
| `2.11` | Snap Kick stops the cast, "Interrupted" on the screen, no heal | 60 to 190 | no, if the character died |
| `4.1`, `4.2`, `4.3` | Experience for a rare (6), an elite (9) and an ordinary (3) yellow enemy; the companion Helper kills it. In `4.1` also row 6.149: Helper walks around the hill to the enemy by itself (D-31) | 50 | after the respawn; the rare after a new start of the world |
| `6.2` | Rows 6.2 and 2.7a: Shiv puts Crippling Poison on the target at once. Row 6.76: the worn weapon is soulbound and the poison asks nothing | 100 | yes |
| `6.3` | Overpower lights up after a dodge of the dummy, goes out by itself and after use | 200, at most 600 | yes |
| `6.4` | Revenge lights up after an own dodge, parry or block, goes out by itself after 4 seconds, and using it does not change that | 130 | after the respawn of the bandit |
| `6.5` | Victory Rush lights up after a kill, goes out after use and by itself after 20 seconds. Row 6.50: a kill does not end the fight with the second enemy | 130 | after the respawn of both |
| `6.7` | An enemy runs away at 15% health, strikes nobody meanwhile and comes back | 140 | after 5 minutes |
| `6.7-logger` | Row 6.7b: the same with the Venture Co. Logger, whose rule is in the database snapshot of November | 100 | yes, it stays alive |
| `6.12` | Swords in the portrait with the first blow, no logout, and gone after the fight | 60 | after the respawn of the Logger |
| `6.13` | Row 6.13a: the Servant of Allistarj stays at 1 health and strikes on | 100 | yes |
| `6.14` | The same enemy runs away again in the next fight | 140 | only after `6.7` |
| `6.15` | The wizard keeps its distance until its mana is gone, then walks up and strikes | 115 | after the respawn of the wizard |
| `6.16` | Silence stops a cast, 5 seconds without a spell, the wizard walks up | 110 | after the respawn of the wizard |
| `6.17` | A Mystic heals the wounded Enforcer for 129 or more | 120 | yes, if the Enforcer lives |
| `6.18` | Hammer of Justice: 3 seconds without blows or steps, then the bear fights on | 130 | after the respawn of the bear |
| `6.19` | Entangling Roots: the bear stays away, and comes afterwards | 120 | after the respawn of the bear |
| `6.20` | Polymorph: no blows as a sheep, damage ends it, the bear fights on | 110 | after the respawn of the bear |
| `6.21` | Rows 6.21a to c: Sap from Stealth, Sap refused in the fight, Gouge | 140 | after the respawn of the wizard |
| `6.22` | Hammer of Justice shows "Immune" on a golem, which strikes on | 110 | after the respawn of the golem |
| `6.25` | Cast bar of the wizard, Kick, 5 seconds without Frostbolt | 130 | after the respawn of the wizard |
| `6.26` | Pummel stops Fireball, fire waits 5 seconds, Frostbolt works | 130 | no, if the character died |
| `6.27` | A Winterfall Runner attacks only after it is struck | 35 | no, the character can die |
| `6.28` | Frostbolt is a debuff, halves the speed, full speed afterwards | 150 | after the respawn of the wizard |
| `6.29` | Sunder Armor is a debuff, takes 90 armor each time, up to five times, with Seal of Righteousness on, and the old armor comes back | 240 | after the respawn of the enemy |
| `6.30` | Bloodrage puts 10 rage on the bar; Battle Shout twice counts once, and the attack power is the old one afterwards | 155 | yes |
| `6.33` | A heal raises threat for half of the health gained, at full health for nothing | 150 | after the respawn of the enemy |
| `6.36` | Threat of Sunder Armor: 240 in Battle Stance and 390 in Defensive Stance | 190 | yes |
| `6.41` | The Highwayman uses Backstab only from behind | 75 | after the respawn |
| `6.42` | The Bloodscalp Warrior keeps Shield Bash until a cast, and stops it | 80 | after the respawn |
| `6.44` | Rows 6.44 and 6.45: Shadow Word: Death costs the priest as much a second later; Power Word: Shield takes that | 90 | yes, after 30 seconds |
| `6.37` | Righteous Fury: 1.6 times the threat for holy damage, once for a swing | 160 | when Righteous Fury is gone |
| `6.39` | A stance stays highlighted for a minute | 150 | yes |
| `6.39-relog` | and is still there after a new login | 60 | only right after `6.39` |
| `6.46` | A Defias Dockmaster calls three bodyguards after the pull, and they attack | 210 | after 5 minutes |
| `6.49` | A small Power Word: Shield takes blows, the log says absorbed, the icon goes when it is used up | 45 | yes |
| `6.53` | Fire Shield of a Blazing Elemental burns its enemy every 3 seconds, not itself | 100 | yes |
| `6.55` | The same of a Searing Ghoul, which casts it at its spawn: it still burns after 45 seconds | 140 | yes |
| `6.56`, `6.57` | Intercept stuns for 3 seconds; Bloodrage costs 711 health and gives 10 rage and then 10 more | 80, 60 | `6.57` first; `6.56` moves the character |
| `6.58` | Rows 6.58 and 6.59: Stealth past a Plaguehound Runt, and Vanish out of the fight. Row 6.121 first: the cooldown of Stealth begins when it ends | 170 | no, it moves the character |
| `6.60` | Blink costs 470 mana and moves the mage 20 yards, who walks on from there. Row 6.104; right after `6.56` also 6.78 and 6.106 | 55 | no, it moves the character |
| `6.61` | A new hunter has 200 Rough Arrows in the slot and shoots at once | 80 | no, it moves the character |
| `6.62` to `6.65`, `6.68` | The number of targets of Frost Nova, Arcane Explosion, Cone of Cold, Whirlwind, Cleave, Chain Lightning, Prayer of Healing, Holy Nova and Consecration between six dummies | 65 to 90 | yes; `6.62` moves the character |
| `6.66` | Arcane Missiles: 5 seconds, five missiles, a step stops it | 75 | no, it moves the character |
| `6.69` | Blows move the bar of Fireball back, shorten Arcane Missiles and end the cast of the Hearthstone | 150 | yes; it first waits up to 6 minutes for its health |
| `6.70` | Who is attacked strikes back only after an order to attack | 80 | no, it moves the character |
| `6.71` | Teleport: Ironforge: a cast of 10 seconds, one rune, Ironforge | 70 | no, it moves the character |
| `6.74` | Shadowstep ends behind the target with the face to it: Backstab works at once | 60 | no, it moves the character |
| `6.77` | The window of the target closes after a kill, also while a second Dockworker fights on (D-25). Needs the add-on CompanionPartyBar | 185 | after the respawn of the Dockworkers, 5 minutes |
| `6.98` | The fight ends after a kill, also beside an enemy that came back after 3 minutes, and with a companion (D-26) | 360 | after half an hour |
| `6.99`, `6.102` | Aimed, Steady and Arcane Shot do the damage of the bow and take an arrow; Auto Shot waits while the hunter walks | 150, 165 | `6.99` yes; `6.102` moves the character |
| `6.100` | Throw does the damage of the thrown weapon, which wears | 140 | yes |
| `6.101` | A wand shoots every 1.7 seconds until another spell or a step | 150 | no, it moves the character |
| `6.103` | Heroic Strike of a Razormane Defender does 38 to 50 | 190 | yes |
| `6.107` | Sinister Strike with a fast sword. Row 6.105: Evasion adds 50% to Dodge | 170 | after 5 minutes |
| `6.110`, `6.111` | Thunderfury strikes by itself; Flurry Axe gives extra blows | 185, 250 | `6.110` first; `6.111` changes the weapon |
| `6.112` | Flurry comes with a critical blow, makes three blows faster and goes; Deep Wounds bleeds | 95 | yes |
| `6.114` | Lightning Shield strikes back three times and is gone | 70 | yes, when the character lives |
| `6.115` | Seal of Command strikes 2 to 13 times in a minute | 90 | yes |
| `6.116` | Rows 6.116, 6.117 and 6.143: the bars of Fireball and Frostbolt, Presence of Mind, Clearcasting, and pressing again during a cast (D-30) | 160 | after 3 minutes |
| `6.118` | Heroic Strike costs 12 rage | 55 | yes |
| `6.119` | Shadow Word: Pain lasts 24 seconds; Inner Focus makes one spell free | 75 | after 3 minutes |
| `6.120` | Cold Blood makes the next Eviscerate critical | 55 | after 3 minutes |
| `6.148` | An enemy that kills the companion goes on with the player and keeps its wounds (D-32) | 130 | no, the character can die |
| `8.1` | The Ruins of Ahn'Qiraj alone at level 8, a minute long. Row 8.2: heroic below level 70 | 205 | no, it stays inside |
| `3.8` | Rows 3.8 and 3.9: Mr. Smite stuns everybody below 66% and 33% and walks to his chest; a companion goes on afterwards | 165 | no |
| `3.10` | VanCleef calls two Blackguards below half his health | 130 | no |
| `7.11` | Rows 7.11 and 7.12: Thundershock for 5 seconds, once in 30; Arugal's Curse for 10 seconds. Some runs also show row 6.199: he fights on from afar | 160 | no |
| `5.1` | `.habitat` says 25 of 25 wolves, and one less after a kill | 90 | yes, without the first count |
| `6.125` | Rows 6.125, 6.126 and 6.128: gems, the bonus of the sockets, a meta gem, the tooltip of a set | 110 | no, the gems are set |
| `6.135` | Rows 6.135 and 6.136: Pick Lock on a box in the bags, a box that is too hard, a clam | 105 | no, the box is gone |
| `6.139` | Pick Pocket from Stealth: money, no fight, empty the second time | 100 | after 10 minutes |
| `6.140` | Rows 6.140 and 6.141: Disenchant and Prospecting, and what they refuse | 135 | no, the knife and ore are gone |
| `6.170` | Rows 6.170 and 6.171: Dire Bear Form and Cat Form in the character window | 100 | yes, after leaving the form |
| `6.174` | At most 10 rage after a change of stance; damage and critical strike of each stance | 95 | yes, after a minute |
| `6.184` | Rows 6.186 and 6.184: a mount, `/dismount`, and what ends Stealth | 125 | after a minute |
| `6.189` | Rows 6.189 and 6.190: Divine Shield, Forbearance, Blessing of Protection | 185 | after 5 minutes |
| `7.1` | Shadowfang Keep: Arugal appears at the entrance, speaks four lines in 15 seconds and leaves | 130 | after a new start of the world |
| `7.1-again` | On a second visit he stays away | 85 | only right after `7.1`, within half an hour |
| `7.10` | Archmage Arugal from a distance: Void Bolt every 3 to 5 seconds, a first teleport after 22 seconds or later, that stops the running bolt | 130 | after a new start of the world |

Times are estimates. In a client these passed: `2.1`, `2.4`, `2.6-alone`, `2.7-preparation`, `2.8-coldsnap`, `2.8-readiness`, `6.3`,
`6.15`, `6.16`, `6.18`, `6.19`, `6.20`, `6.22`, `6.25`, `6.26`, `6.28`, `6.29`, `6.33`, `6.36`, `6.37`, `6.39`, `6.39-relog`, `6.41`, `6.44`,
`6.46`, `6.49`, `7.1`, `7.1-again`, `7.10`, and row 6.50 within `6.5`.

The round of 24 December on a4bda200 gave no pass on the others. Server faults, which the scripts now catch or avoid:

| Test | Fault of the server |
|---|---|
| `6.53` | Fire Shield goes out after 30 seconds (D-20), repaired in 7bdd38d4 |
| `2.5-cooldown` | A new Healthstone shows no cooldown (D-21), repaired in aec49411 |
| `6.30` | Bloodrage does not send the new rage (D-22), repaired in d19462ae; the script checks it and gets the rage for the shouts from blows |

Script faults, repaired since but not yet run in a client:

| Test | Why | Changed |
|---|---|---|
| `6.2` | The client asked whether the poison may bind the weapon (D-24, repaired in aec49411) | The key also answers a question |
| `6.5` | The second enemy was of level 1 and gave a level 8 no experience, or stood too far away | Victory is of level 5; the script walks up to the second enemy; a kill without experience gives no verdict |
| `6.7-logger` | It fled within 10 yards, and only the distance was measured | The emote is recorded; no blows without distance gives no verdict |
| `6.12` | The fight began in the loading screen, before the first key | More time for the logout, also a refusal in the chat; a fail needs the request on the server |
| `4.2`, `4.3` | Nobody within range | The character walks up |
| `4.1` | Two enemies killed the character in the loading screen | A start place on the other side of Blackmoss |
| `6.17` | A wall stood between the character and the Mystic | A start place between the Mystic and an Enforcer |
| `6.21` | The wizard was not found in front | Smaller turns, with a step forward now and then |
| `6.27` | The Runner had walked off | The character walks up to it |
| `6.42` | The mage died before the step with the cast | The quiet part is now the loading screen |

After the round of 24 December on c5d0cfce, every place and level below was tried outside the client first:

| Test | What went wrong | Now |
|---|---|---|
| `4.1` | The hunter of level 4 died of Blackmoss (13), and had no arrows in the slot | Level 13; the slot is filled |
| `4.2` | Hogger is at one of six places, chosen at the start of the world | Old Icebeard in Dun Morogh, who walks past |
| `4.3` | Shared the mage and the place of `4.2` | A character of its own, Ordinary, at a gnoll that stands alone |
| `6.5` | Victory Rush was dodged once | It is pressed again; level 7 with mail |
| `6.12` | The Logger was still fighting after `6.7-logger` | A character of its own, Brawler, at another Logger |
| `6.14` | `6.7` left the character with its back to the enemy | It walks up first |
| `6.17`, `6.55` | Two ogres killed a level 30, the Ghoul a level 40 | Level 60 with plate; level 70 |
| `6.21` | The wizard saw the rogue of level 10 | Level 20, behind it |
| `6.27` | The Runners walk a route and were gone | The character waits on the route; plate |
| `6.42` | The login failed once | The runner starts the client a second time |
| `2.5`, `2.6-alone`, `6.53` | Another enemy can join | Lifetap at the dummies; Holyshock and Hotplate at a quieter place |
| `2.11`, `6.4`, `6.22`, `6.25`, `6.28`, `6.42` | The character could come close to death | Higher level or mail |

An attacked character no longer strikes back by itself (fe786336). Every script that needs a blow presses `/startattack`; `2.4` uses
that Charge starts the attack. Blows push a cast back (bbce5674), so `2.11` asks for its heal every 5 seconds.

`2.6-companion` ran once on 3ae64f82 and failed on a heal of 0 for a whole companion; 807f08b5 repairs that.

Order after a start of the world: place Holyshock, `2.6-companion`, `2.5-healthstone`, `2.5-threat`, `2.4`,
`2.1`, `2.11`, `6.3`, `6.18`, `6.26`, `6.25`, `6.19`. `6.18` and `6.19` share a bear: leave time for a respawn. `2.6-alone` needs
Holyshock at its own enemies: run it after another start of the world, before Holyshock is placed.

### The next round

20 tests, about 48 minutes, after a new start of the world with these scripts and characters. The column `round` of
`scenarios.csv` is the order. First the 8 of last time:

1. `6.148` (D-32): the lion turned on the player and kept its wounds, but the mage had not hurt it yet.
2. `6.58` with rows 6.59 and 6.121, `6.118`, `6.53`: after the repair of D-33, D-34 and D-35.
3. `6.77`: only the window of a dead target is still open.
4. `6.99`: with the right arrows. `8.1`: the Ruins of Ahn'Qiraj. `6.112`: at level 25.

Then 12 new ones, with 21 cases that never ran: `3.8`, `3.10`, `7.11`, `6.189`, `6.135`, `6.140`, `6.139`, `6.184`, `6.170`, `6.174`,
`6.125` and `5.1`. `3.8` and `7.11` also check that who is stunned does not strike (D-36, repaired in 5b8dc8c9).

A second run of `6.148`, `6.58`, `6.77` or a new one on the same world is of no use: the character is dead or stands elsewhere, or its
items are used up. Only `6.170`, `6.174` and `5.1` can run again.
After the round, on the same world: `6.7`, and at least 5 minutes later `6.14`, which needs the enemy that `6.7` killed.
In reserve: `6.103`, `2.11`, `6.30`, `6.16`, `6.41`.

A character of level 10 or higher has free talent points after a login, so the talent button of the client lights up.

`seconds` in `scenarios.csv` is the whole run for the tests of a round, from the start of the client to the start of the next one. A
character that is closed in a fight stays in the world for a minute, and the next test waits for that.

### The check before a round

`scenarios.csv` has one row per script: its character, start place and enemies, the distance within which the first enemy must be,
how long the character has to live, what it casts and carries, if it kills the enemy or walks off, and its place in the next round.
`ClientScenarioTest` (in `tbc-tests`, part of the ordinary tests) starts the world of the lab in memory, with the classes of the
server, the spawns of `database_backup` and the levels of `tbc-db`, and lets every character stand there for that time. It fails when

- the start place is another one than in `content/testers`, or the enemy does not come near enough;
- something stands between the character and its enemy all the time: then no spell reaches it;
- the character dies or falls below 10% health, twice out of two, or an enemy that is not in the row attacks it;
- a bow or gun has no ammunition in its slot, an item is missing, a spell is unknown or costs more than the character has;
- two tests of the round need the same enemy or a character that has walked off, or the round takes more than an hour.

A row with `no` in the column `round` may not run; `run-client-test.ps1` refuses it with the reason. Without the two database
files or the maps the check is skipped with the reason: that is not a pass. Such a test must not enter a round either.

The check plays no keys and no script: a wrong key, a turn that goes wrong or bad luck with a dodge shows only in the client. The
database file is a snapshot, so a spawn that changed later is not in it.

`contact` says what the character does at the enemy: `none`, `leave` (it stays where it is), `meet` (it stands beside the enemy and
is struck, with the second at which that begins) or `strike`. `heals` is the spell with which the script heals it. `|` stands
between two names when the world chooses one of them at its start.

In `6.46` the character first waits beside the route of three Defias Dockworkers and kills them, so that they do not mix with the
bodyguards; they are back after 5 minutes. In `7.10` no teleport within 90 seconds is `INCONCLUSIVE` too: one roll in three is the
place where he already stands.

`-PlaceOnScreen` gives the place on the character screen when it differs from the order in `content/testers`.

The scenarios, every result and the defects are in [spec/07-rebuild/client-e2e](../../spec/07-rebuild/client-e2e/README.md); add a
line there after a run.

## How a test goes

- The observer takes a picture (jpg) when it sees the condition of a step; that tells the runner to go on with the keys
  of the next step. One tga picture means that the test is over.
- The ability under test always goes through its action button. Helper keys (F2 to F12) only prepare: select, start the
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

## Walking up to an enemy

An add-on cannot read the place of an enemy, but the nameplate of the target tells its direction within 20 yards. The runner
taps A until the observer sees the plate in the middle of the view (`ahead`), then W until a button is in range (`reach`) or
the enemy is within 10 yards (`near`). `After` holds the first tap back until the picture of the step before is there.

A step with `spare` comes after everything that is judged. It ends the fight, so that the character can log out; dying in it
does not spoil the test.

## Traps in the setup

- A practice dummy that nobody hits for 10 seconds starts over, with an empty threat list.
- A test with `previous` reads the record of the last login on that account, so it must come right after its first part.
- Many enemies come back only after an hour (the wizards after 72 minutes, by the snapshot of November), so a round can kill them once.
- Enemies wander: the bear up to 5 yards, the wizard 7. When it is not found, the run is `INCONCLUSIVE`.
- Two enemies with the same name look the same in the record. Another enemy with another name makes the run `INCONCLUSIVE`.

- A character stays in the world for a minute after its client was closed in a fight, and can die then. Fight practice
  dummies where possible. Holyshock dies after `2.6-alone`, also after Lay on Hands, and Knocked can die in `2.11`.
  Only a new start of the world brings them back.
- `2.6-companion` needs its character at the practice dummies: run `place-execute.ps1 -Who Holyshock` once per start of the
  world. It needs Readiness there and a living character, and resets nobody.
- The practicing guards hit dummies too. Such a dummy resets on its own clock and that ends the attack of the player, so
  `2.4` only takes a dummy at 100%.
- Execute rank 7 at full rage is lethal below 20%, and the dummy is whole again at once. `2.1` therefore goes on for a
  second round, in which Heroic Strike keeps the rage low.
- `recent_packets` keeps 64 packets. The runner stops looking after the first `CMSG_CAST_SPELL`, so `packets.json` proves
  that one cast reached the server and says nothing about later ones.

## The cases that never ran

154 of the 265 cases have no result yet. Sorted by what a script needs (`6.8-11` means 6.8 up to 6.11):

| Group | Cases | Which |
|---|---|---|
| Possible with the add-on and runner as they were | 52 | Script ready (10): `3.8-10`, `7.11-12`, `5.1`, `6.184`, `6.186`, `6.189-190`. To do (42): `6.1a`, `6.1b`, `6.1c`, `3.3`, `2.6d`, `6.44b`, `6.90`, `6.6`, `O.8`, `2.9`, `O.6`, `6.31`, `O.7`, `4.4`, `4.5`, `6.34`, `6.35`, `6.38`, `6.43`, `6.40`, `6.54`, `7.5`, `7.7-9`, `5.2`, `5.5`, `5.7`, `O.5`, `6.92`, `6.94-96`, `6.113`, `6.127`, `6.133`, `6.150`, `6.175-176`, `6.177`, `6.185`, `6.199` |
| Possible with a small general addition | 26 | Script ready (11): `6.125-126`, `6.128`, `6.135-136`, `6.139-141`, `6.170-171`, `6.174`. To do (15): `6.23b`, `6.48`, `6.91`, `6.93`, `6.97`, `6.122-124`, `6.132`, `6.147`, `6.151-152`, `6.172-173`, `O.9` |
| By hand: a mouse click on somebody, an object, a corpse or the ground | 41 | `2.10`, `3.1`, `3.6`, `3.7`, `4.6-10`, `6.8-11`, `6.13b`, `6.24`, `6.67`, `6.72`, `6.73`, `6.75`, `6.108`, `6.129-131`, `6.134`, `6.137`, `6.138`, `6.142`, `6.144-146`, `6.153`, `6.178-183`, `6.188`, `7.2-4` |
| By hand: only to be seen (a model, a pose, a door, a walk) or outside the game world | 22 | `2.11b`, `3.2`, `3.4`, `3.5`, `5.8`, `5.10-13`, `6.47`, `6.51`, `6.52`, `6.187`, `7.6`, `7.15`, `A.1`, `A.2`, `O.1-4`, `O.10` |
| By hand: a restart, another setting, or a wait or a road too long for a round | 12 | `3.11-13`, `5.3`, `5.4`, `5.6`, `5.9`, `6.46b`, `6.55b`, `6.109`, `7.13`, `7.14` |
| Refused by the check before a round: another enemy joins | 1 | `6.13a` |

The addition reads the character window (`sheet`), a tooltip (`tips`), talents, spells in the book (`known`), items in the bags
(`bag`), money and the kind of power, and records the window with loot. A helper key takes the loot (`LootSlot`), sets gems or uses
one item on another (`/cast Pick Lock` and `/use`). `6.147` and `O.9` also need the skills of the character, which it does not read yet.
Most cases that are left ask for a character or a place of their own; `6.6`, `2.9` and `6.31` have the notes below.

**Why a click is not possible:** the client takes the place of the real mouse for every mouse message and ignores the place in the
message, so a click that is sent to the window lands where the mouse of the user is. The client has no command for an add-on
to talk to somebody or to open an object either. That needs the mouse itself, or a Windows session of its own.

## What stays manual

- The look of movement: the run of Charge, the fall after Snap Kick, an enemy that walks to another target.
- That a dummy stays on its spot: an add-on cannot read the place of a creature. Compare the pictures.
- `2.5`: a second player or pet on the threat list. `2.6`: Righteous Defense with more than one attacker, and on an
  enemy: the client asks for a friend and never sends the cast.
- `2.11`: the word on the cast bar is written down, not judged.
- `6.14`: a second fight with an enemy that lived on. `6.34` and `6.35`: they need a second player.
- `6.25`: that the wizard does not walk during the cast. `6.19`: that damage of the player can end the root.
- `6.46`: where the bodyguards appear, and that they leave two minutes later. `7.1`: that Vincent falls, and the gestures.
- `7.10`: to which place he jumps, as the client logs nothing of a jump, and the second jump from the stairs after 48 to 55 seconds.
- `6.67`: Blizzard and Flamestrike need a click on the ground. `6.72` and `6.73`: a click on the portal and on the innkeeper.
- `6.108`: a click on the smith. `6.109`: another setting and a restart. `6.104`: Blink against a wall. `6.111`: Skullforge Reaver.
- `6.75`: it needs a restart of the server in the middle. `6.90` to `6.93`: no script yet.
- Mouse clicks in the world, sound, and everything in `NotProven` of a test.

- `2.9` Cannibalize: the humanoid near the undead character hardly hurts a level 70, and at a low level the ordinary recovery is
  about as large as the heal. It needs a stronger enemy and a character for it.
- `6.6` Kill Command: the bear strikes for 32 to 41 every 2 seconds and taming takes 20; the hunter of level 10 does not live that long.
- `6.31` Debuffs at death: to rise again the character has to talk to the spirit healer or walk to its corpse.
- `6.51` and `6.52` sleeping lionesses, and `7.15` the look of a sheep: the client tells an add-on nothing of a pose or a model.

## A new test

It needs a row in `scenarios.csv`; run `ClientScenarioTest` before the first run in the client.

The time of the first step runs from the login; the runner presses its first key about 12 seconds later (`Loading`).

Add the cases to `evaluate-check.ps1` first: at least one good record, one failing and one with a setup problem.
Then write `tests/<name>.ps1`. The conditions are in the table `conditions` of `ClientE2E.lua`.
