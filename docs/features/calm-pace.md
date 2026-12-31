# Feature: the pace on foot

**Status:** built on 2026-12-27 as a run of 4.75 out of combat, which passed in the client on 2026-12-28. Rémi decided on
2026-12-30 that a run is the normal run again: at a lower speed the running animation looks like a manic walk. Who wants to
go calmly walks, at a higher walking speed. The run in combat has no speed of its own any more.
**Code:** `world/CalmPace`, `Speeds.footPace`, `Speeds.walkSpeed`, launcher `SpeedPanel`. **Settings:** `CalmPace.Enable` (default 1, a checkbox in the launcher, see
[deviation settings](deviation-settings.md)) and `CalmPace.Speed` (default 7), and `CalmPace.WalkSpeed`
(default 2.5), read at world start. Both speeds have a field in the launcher (wish of Rémi, 2026-12-28).
**Tests:** `TP-SL34-1036` to `1041`, `1076` to `1080`, `1120` to `1127`, `1186`, `1187` and `1300` to `1302`, client 6.460 to 6.463, 6.470, 6.481 to 6.483 and 6.521, account `tester31`, 6.462 with `Rambler` and `Outrider` on `tester23`.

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

## Walk or run: what the client shows

The client looks at the speed only (Wow.exe `006068c0`, `client-re/notes/p5-spline-speed.md`): faster than twice the walking
speed of the unit is the running animation, anything else a walk that is played faster. So with a walk of 3.5 or more a run
at 7 looked like a hasty walk, and so did a run of up to 5 with the walk of 2.5.

- A character hears of the chosen walking speed only while it is in walk mode. Otherwise it has 2.5, or with a chosen slower
  run as much less in proportion (4.5 gives 1.6), so that a run always looks like a run.
- After the walk key, or when [a fight starts or ends](run-in-combat.md), the same or the next step of the world tells the
  new walking speed, and the client then chooses the animation again. Until then a walker still goes at 2.5.
- Clients never hear more than 2.5 of a follower. So one that walks along at 4.5 is seen to walk and one that catches up to run.
- A slow of 30% or more makes a walk of the run at 7, as in 2.4.3.

## The launcher

Settings tab, "Speed in yards per second (next world start)": two fields with steps of 0.25. A number within the limits is
written to `conf/local-mangosd.conf` at once; anything else is not, and the field goes back to the last good number. The
running field is grey while the checkbox "Custom running speed" is off, because then the character runs at 7. The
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
