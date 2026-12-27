# Feature: companions take the flight path along

**Status:** built on 2026-12-27, green in `mvn test`, not yet tested in the client. Wish of Rémi of the same day: when the main travels
with a flight path, the companions are there at the landing too. Backlog W-23. (C) marks a choice of Claude.
**Code:** `companion/CompanionTravel` (`board`, `land`), called by `CompanionBehavior.tick` and `world/TaxiFlight`. **Tests:** `TP-SL34-1030`
to `1035`, client 6.454 and 6.455 with `Hearther` and `Voyager` on `tester25`.

## Why

During a flight companions ran after their owner over the ground at 7 yards a second, against 32 in the air. They were far behind at the
landing, and went home when a flight ended on another map.

## Rules

- At the start of the flight the living companions leave the map, wherever they stand. They are not visible on the way (C).
- They stand beside their owner at the landing, on any map, with the health, mana, auras, role and orders they had. A flight with
  stops in between is one journey.
- One that fights comes along: its enemy forgets it. The dead stay where they lie.
- Who logs out in the air is saved at the destination, and so are the companions.
- A flight that a script or spell starts counts as well.
- A companion that is sent home during the flight does not land.

There is no setting. Without companions nothing changes.
