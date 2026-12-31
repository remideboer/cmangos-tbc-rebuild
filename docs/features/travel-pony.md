# Feature: everyone rides a pony from level 1

**Status:** built on 2026-12-27, green in `mvn test`, not yet tested in the client. Wish of Rémi of the same day: riding at
level 1, untrained, only 30% faster, on a travel donkey, with a setting that is on by default.
Since 2026-12-31 it is a **Travel Pony** with the model of a brown pony, also a wish of Rémi; that change is not yet tested in the client.
**Code:** `training/TravelPony`. **Tests:** `TP-SL34-940` to `945`, client 6.430 to 6.432, 6.451 and 6.527, account `tester23`.

Choices marked (C) are Claude's, because the wish left them open.

## Behaviour

- Every character, also a Hero, has the spell **Travel Pony** (60002) in the spellbook, on the General tab: from creation,
  and an existing character from its next login. It is a spell and not an item, so it takes no bag space and cannot be lost (C).
- It asks no level and no riding skill. Running becomes 30% faster (7 to 9.1 yards a second); the first horse gives 60%.
- Everything else is as for a horse: a cast of 3 seconds that a step ends; not in a fight, in the water, in a form, indoors
  or in a dungeon. `/dismount` or a click on the icon ends the ride.
- Riding into a building ends the ride, as for every mount. Streets, bridges and cities such as Ironforge are outdoors.
- The animal is a small brown horse with a saddle. The client has no pony (no model or display in its DBC files has that name),
  so it is the Brown Horse at 80 percent (C). Riders keep their own size; companions ride the same pony.
- The ride has no end of its own: only an action or an event that ends every mount does. Until 2026-12-27 it ended after 30 seconds,
  the fallback for a spell without a known duration.
- Items that make a rider faster count as on any mount (C).

## Setting

- `TravelDonkey.Enable` in `mangosd.conf`, default 1, with a checkbox on the Settings tab of the launcher. Read when the world starts.
- The setting kept its name when the donkey became a pony, so the choice in an existing `mangosd.conf` stays as it was.
- 0: the spell, its button and a ride in progress are gone at the next login. Turning it on again brings the spell back, not the button.
- `world.log` says `Setting: TravelDonkey.Enable is on` or `off` at every start.

## What stays

Every character still begins with Apprentice Riding (75), an older deviation of this server. Ordinary mounts keep their
level and skill, so training still pays: 60% and 100%, and flying.

## Client

- The client needs the patch with spell 60002 (`content/spells/travel-pony.yaml`, a copy of Brown Horse 458) and
  display 60002 (`content/models/travel-pony.yaml`). Nothing changes in the world database: the server has the spell in code.
- Display 60002 is a copy of 2404 (Brown Horse) with `CreatureModelScale` 0.8, on a copy of model 216 with `MountHeight` 1.5
  instead of 1.87. The patch holds no model file, so the compiler does not need a client for it.
- The size does not touch the rider. Read in `Wow.exe` 8606, not tried: `006216b0` puts the scale of the display on the mount
  and one divided by that scale on the rider. Kodos (0.6) and wolves (1.2) depend on it too.
- Until 2026-12-31 the animal was the gray pack mule without its load. The compiler can still make such a model: a `creaturemodel`
  with a `Model` part (`CreatureModelDeltaTest`).
- A macro with the old name, `/cast Travel Donkey`, does nothing with the new patch. The button on the bar goes by number and stays.
- Not known: what a client shows that has the spell but an older patch without display 60002. Install the patch together with the server.
- Without the patch the client leaves the spell out of the book. Read in `Wow.exe` 8606, not tried: `005eec10` compares the id
  with the highest one in Spell.dbc, writes `NOSPELLIDFOUND|<id>` and returns.
