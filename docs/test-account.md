# Test accounts with ready-made characters

Custom, local only, off by default. No packet or standard rule changes.

## Why

Open client tests need a level 70 warrior with Execute, a character with a finished quest, and so on.
Levelling one by hand takes longer than the test.

## Behaviour

- `TestAccount.Enable = 1` in `mangosd.conf`: at every world start the login `tester` / `1234` exists and its
  characters from `content/testers/*.yaml` are deleted and built again in their start state.
- `.tester refresh` does the same without a restart. With a test character in the world it waits until the
  tester is back at the character screen. Only the test account itself and administrators may use it.
- `.tester talk` opens the window of the selected NPC as a right click would, for client tests that cannot use the
  mouse. Only the test accounts have it: docs/features/tester-talk.md.
- A new account is an ordinary player (`gmlevel` 0), because the password is weak and the world listens on all
  interfaces. A `gmlevel` set by hand stays.
- Only characters of these accounts whose name is in the roster (or under `retired`) are replaced. A name that
  another account already has is skipped with a warning in `world.log`.
- Refreshing runs inside the world process: the world caches characters and hands out guids, so a script that
  writes the database beside it would be overwritten.

## Adding a character for a new test

Add an entry to `content/testers/roster.yaml`, or put a new `.yaml` file beside it, then restart or refresh.
No build is needed.

| Key | Meaning |
|---|---|
| `name` | 2 to 12 letters. The client accepts no digits, so name the feature, not the test number. |
| `tests` | Rows of the test list, for the reader. |
| `race`, `class`, `gender`, `level`, `money`, `xp` | Level defaults to 70, money is in copper, `xp` is the start of the XP bar. Class `hero` gets no trainer spells by itself. |
| `near: {npc, distance}` | In front of the first spawn of that npc, facing it, on the ground there. |
| `at: {map, x, y, z, o}` | Exact place, when `near` does not fit. |
| `zone` | Zone id shown at the character screen. |
| `spells` | Talents. Class trainer spells, quest spells (`classSpells`) and the weapon skills of the class come by themselves. |
| `untrained` | `true`: only the weapons of its creation, not those that a weapon master teaches the class. |
| `untaught` | `true`: only the spells of its creation and `spells`, nothing of its class trainer or class quests. |
| `skills` | `{186: 375}`: value per profession, such as mining, or per other skill that the level does not set. |
| `bar` | Spell ids for the main bar; also on the stance and stealth bars. |
| `items`, `ammo` | Item ids or `{id, count, durability, property, carried}`. Weapons are equipped, unless `carried: true` keeps them in the backpack. `property` is the id in `ItemRandomProperties.dbc`, or the negative id in `ItemRandomSuffix.dbc`, for "of the Bear" and the like. |
| `questsActive` | In the log with nothing done yet. |
| `questsComplete`, `questsRewarded` | In the log ready to turn in, with the required items; or already done. |

The 8606 character screen shows ten characters, so an account stops at ten. When it is full, start a new file with
`account: tester2` at the top (up to `tester39`, same password): its characters go on that login. Any other account
name is refused, because a refresh resets the password. Characters can summon companions of their own account only.
Put a name you drop under `retired:`
and the next refresh deletes it.

Talent points are not spent: a talent spell is simply known, so the talent window does not add up.
