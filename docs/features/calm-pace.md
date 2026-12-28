# Feature: a calm pace on foot

**Status:** built on 2026-12-27, not yet tested in the client. Wish of Rémi of the same day: the normal running speed lies
between running and walking, to enjoy the world more without getting slow; the donkey is for travelling.
**Code:** `world/CalmPace`, `Unit.footPace`. **Settings:** `CalmPace.Enable` (default 1, a checkbox in the launcher, see
[deviation settings](deviation-settings.md)) and `CalmPace.Speed` (default 4.75), read at world start.
**Tests:** `TP-SL34-1036` to `1041` and `1076` to `1080`, client 6.460 to 6.463 and 6.470, account `tester31`, 6.462 with `Rambler` and `Outrider` on `tester23`.

Choices marked (C) are Claude's.

## Rules

- On foot and out of combat a character runs at 4.75 yards per second, halfway between walking (2.5) and running (7).
- The speed can be 4.5 to 7 (C). Below 4.5, the speed of running backwards, going back would be the faster way.
- In combat the speed is 7 from the first world step of the fight; the end of combat brings the calm pace back. Rémi agreed.
- Full speed as well (C): on a mount, as a ghost, in a battleground or arena, and while an escort NPC of the player or its
  group runs, because the quest fails when the NPC gets too far ahead.
- A bonus of 30% or more is meant for travelling and counts from 7 (C): Aspect of the Cheetah, Ghost Wolf, Travel Form,
  Sprint, Dash. Smaller ones, such as boots with 8%, count from the calm pace; so do slows.
- Swimming (4.72), walking, running backwards and flying stay as they are.
- A follower, a companion as well as the own pet, goes exactly as fast as its player: at the calm pace, in a fight, with Aspect
  of the Cheetah or a slow, on a mount and in the water (wish of Rémi, 2026-12-28). See "Keeping step".
- Jumps get shorter, because the client takes the speed of the run into the jump.

## Keeping step

`entity/KeepingStep`. The client of a moving player tells its place every half second, so a follower gets a new way that often.

- With half a second plus one yard to go it has the speed of the player. The spare yard keeps it running when a packet is late.
- Farther behind it goes faster in proportion, up to 7 or 1.2 times the speed of the player; nearer it goes slower.
- A new way comes after three quarters of a half second of the player's speed, at most 2.5 yards.
- When the player stands, a follower less than 2.5 yards from its place walks there. In walk mode it only walks.
- D-80: before this a companion ran every way at 7. At 4.75 a new way came once a second, because one step of the client was
  less than 2.5 yards, and the companion stood still for more than half of the time.

## Protocol

- The client gets SMSG_FORCE_RUN_SPEED_CHANGE only when the speed changes. After its ACK the players nearby get
  SMSG_SPLINE_SET_RUN_SPEED, for every change of speed. They were never told before and saw the character jump.
- The create block had constant speeds, so a loading screen or coming into view reset the client to 7, also with a slow or
  a mount. It has the real speeds now.
