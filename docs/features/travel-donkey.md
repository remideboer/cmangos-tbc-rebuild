# Feature: everyone rides a donkey from level 1

**Status:** built on 2026-12-27, green in `mvn test`, not yet tested in the client. Wish of Rémi of the same day: riding at
level 1, untrained, only 30% faster, on a travel donkey, with a setting that is on by default.
**Code:** `training/TravelDonkey`. **Tests:** `TP-SL34-940` to `945`, client 6.430 to 6.432 and 6.451, account `tester23`.

Choices marked (C) are Claude's, because the wish left them open.

## Behaviour

- Every character, also a Hero, has the spell **Travel Donkey** (60002) in the spellbook, on the General tab: from creation,
  and an existing character from its next login. It is a spell and not an item, so it takes no bag space and cannot be lost (C).
- It asks no level and no riding skill. Running becomes 30% faster (7 to 9.1 yards a second); the first horse gives 60%.
- Everything else is as for a horse: a cast of 3 seconds that a step ends; not in a fight, in the water, in a form, indoors
  or in a dungeon. `/dismount` or a click on the icon ends the ride.
- Riding into a building ends the ride, as for every mount. Streets, bridges and cities such as Ironforge are outdoors.
- The animal is the gray pack mule of the client without its load. The load hid the rider almost completely in the client
  test of 2026-12-27. It has the seat and gaits of the riding horse, and nearly its shape: the client has no other donkey.
- The ride has no end of its own: only an action or an event that ends every mount does. Until 2026-12-27 it ended after 30 seconds,
  the fallback for a spell without a known duration.
- Items that make a rider faster count as on any mount (C).

## Setting

- `TravelDonkey.Enable` in `mangosd.conf`, default 1, with a checkbox on the Settings tab of the launcher. Read when the world starts.
- 0: the spell, its button and a ride in progress are gone at the next login. Turning it on again brings the spell back, not the button.
- `world.log` says `Setting: TravelDonkey.Enable is on` or `off` at every start.

## What stays

Every character still begins with Apprentice Riding (75), an older deviation of this server. Ordinary mounts keep their
level and skill, so training still pays: 60% and 100%, and flying.

## Client

- The client needs the patch with spell 60002 (`content/spells/travel-donkey.yaml`, a copy of Brown Horse 458) and
  display 60002 (`content/models/travel-donkey.yaml`). Nothing changes in the world database: the server has the spell in code.
- The compiler makes the model from `PackMule.m2` in the client it finds (`CONTENT_CLIENT_DATA`, else `../WoW-2.4.3-client/Data`).
  It keeps the parts drawn with the skin of the creature (texture type 11) and drops the rest from the draw list: eight
  parts of bags, barrels and rope, and a small strip at the mouth. The model goes into the patch and never into git. The pack mules of the
  world (displays 14546 to 14551 and 16075) keep their load.
- A smaller scale does not help: the load surrounds the seat, from 1.2 yards to each side up to 1.7 yards above it. It would need a patch as well.
- Not known: what a client shows that has the spell but an older patch without display 60002. Install the patch together with the server.
- Without the patch the client leaves the spell out of the book. Read in `Wow.exe` 8606, not tried: `005eec10` compares the id
  with the highest one in Spell.dbc, writes `NOSPELLIDFOUND|<id>` and returns.
