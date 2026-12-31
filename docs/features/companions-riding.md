# Feature: companions ride along

**Status:** built on 2026-12-27, green in `mvn test`, not yet tested in the client. Wish of Rémi of the same day: when the main
mounts, the companions have to mount too. Backlog W-21. (C) marks a choice of Claude.
**Code:** `companion/CompanionRiding`, `CompanionBehavior.tickOne` and `CompanionFollow.followSpeed`. **Tests:** `TP-SL34-946` to `949`, client 6.452
and 6.453 with `Wayfarer` and `Outrider` on `tester23`.

## Why

A companion followed at 7 yards a second, whatever its owner did, so a rider left it behind.

## Rules

- When the owner sits on a mount, every companion that follows sits on the same animal at once, without a cast, a mount of its own or
  a riding skill (C). This holds for every mount, also the Travel Donkey.
- It follows as fast as the owner rides. It gets off when the owner gets off, for whatever reason.
- A companion fights on foot. When the party is attacked, or the owner orders an attack, it gets off, and gets on again
  when the fight is over and the owner still rides. The owner stays on the mount (C).
- Nobody rides indoors. The owner gets off at the door, and so do the companions. One that is still inside while its owner rides
  outside goes on foot until it is out.
- For a spell the owner orders it gets off as well. By itself it does not heal, buff, eat or drink while it rides (C).
- On Stay it waits on foot. The dead stay where they are.
- A druid in an animal form keeps that form and runs along as fast as the mount (C).

On foot nothing changes. There is no setting: without a companion or a mount the feature does nothing.

## Limits

- A companion does not fly. With an owner in the air it follows over the ground, as fast as the owner flies, on the flying animal.
- With a flight master companions do what they did before.
- After a fight the owner may be far ahead: companions catch up when the owner slows down or stops.
