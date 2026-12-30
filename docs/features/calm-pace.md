# Feature: the pace on foot

**Status:** built on 2026-12-27 as a run of 4.75 out of combat, which passed in the client on 2026-12-28. Rémi decided on
2026-12-30 that a run is the normal run again: at a lower speed the running animation looks like a manic walk. Who wants to
go calmly walks, at a higher walking speed. The run in combat has no speed of its own any more.
**Code:** `world/CalmPace`, `Speeds.footPace`, `Speeds.walkSpeed`, launcher `SpeedPanel`. **Settings:** `CalmPace.Enable` (default 1, a checkbox in the launcher, see
[deviation settings](deviation-settings.md)) and `CalmPace.Speed` (default 7), and `CalmPace.WalkSpeed`
(default 2.5), read at world start. Both speeds have a field in the launcher (wish of Rémi, 2026-12-28).
**Tests:** `TP-SL34-1036` to `1041`, `1076` to `1080`, `1120` to `1127`, `1186` and `1187`, client 6.460 to 6.463, 6.470 and 6.481 to 6.483, account `tester31`, 6.462 with `Rambler` and `Outrider` on `tester23`.

Choices marked (C) are Claude's.

## Rules

- By default a character runs at 7 yards per second, as in 2.4.3, in combat and out of it, and the client is told nothing.
- `CalmPace.Speed` still gives a slower run, if somebody wants one. It counts in combat as well. The rules below are about
  such a chosen speed.
- The speed can be 4.5 to 7 (C). Below 4.5, the speed of running backwards, going back would be the faster way.
- Full speed (C): on a mount, as a ghost, in a battleground or arena, and while an escort NPC of the player or its
  group runs, because the quest fails when the NPC gets too far ahead.
- A bonus of 30% or more is meant for travelling and counts from 7 (C): Aspect of the Cheetah, Ghost Wolf, Travel Form,
  Sprint, Dash. Smaller ones, such as boots with 8%, count from the chosen speed; so do slows.
- Swimming (4.72), running backwards and flying stay as they are.
- A follower, a companion as well as the own pet, goes exactly as fast as its player: at any chosen speed, with Aspect
  of the Cheetah or a slow, on a mount and in the water (wish of Rémi, 2026-12-28). See "Keeping step".
- Jumps get shorter, because the client takes the speed of the run into the jump.

## The walking speed

For who walks with the walk key. The default of 2.5 is that of 2.4.3, and then the client is told nothing.

- It can be 1 to 4.5 (C): the slowest calm run is 4.5, so a walk is never faster than a run.
- It stands apart from `CalmPace.Enable` and counts in combat, in a battleground and on a mount as well, because in 2.4.3
  nothing changes how fast somebody walks (`Unit::UpdateSpeed`, `MOVE_WALK`).
- One exception (C): a slow that brings the run below the chosen speed holds a walker too, down to 2.5. Else walking would be
  the way out of a slow.
- Followers walk along at the same speed and are seen to walk. One that is more than 6 yards behind runs to catch up (C).
- NPCs walk at 2.5.

## The launcher

Settings tab, "Speed in yards per second (next world start)": two fields with steps of 0.25. A number within the limits is
written to `conf/local-mangosd.conf` at once; anything else is not, and the field goes back to the last good number. The
running field is grey while the checkbox "Calm running speed out of combat" is off, because then the character runs at 7. The
server keeps to the same limits for a file that was changed by hand.

## Keeping step

`entity/KeepingStep`. The client of a moving player tells its place every half second, so a follower gets a new way that often.

- With half a second plus one yard to go it has the speed of the player. The spare yard keeps it running when a packet is late.
- Farther behind it goes faster in proportion, up to 7 or 1.2 times the speed of the player; nearer it goes slower.
- A new way comes after three quarters of a half second of the player's speed, at most 2.5 yards.
- When the player stands, a follower less than 2.5 yards from its place walks there. For a player in walk mode see "The walking speed".
- D-80: before this a companion ran every way at 7. At 4.75 a new way came once a second, because one step of the client was
  less than 2.5 yards, and the companion stood still for more than half of the time.

## Protocol

- The client gets SMSG_FORCE_RUN_SPEED_CHANGE only when the speed changes. After its ACK the players nearby get
  SMSG_SPLINE_SET_RUN_SPEED, for every change of speed. They were never told before and saw the character jump.
- SMSG_FORCE_WALK_SPEED_CHANGE is the packed guid, the counter and the speed, without the byte that a run has. After its ACK
  the players nearby get SMSG_SPLINE_SET_WALK_SPEED.
- The create block had constant speeds, so a loading screen or coming into view reset the client to 7, also with a slow or
  a mount. It has the real speeds now.
