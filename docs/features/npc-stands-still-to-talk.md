# Feature: an NPC on its way stands still to talk

**Status:** built on 2026-12-29, green in `mvn test`, not yet tested in the client. Wish of Rémi of 2026-12-28: "if talking to a NPC that is
walking, it should stop to talk to you and face the player. When stop talking, it should continue on it's way". Backlog S-21.
(C) marks a choice of Claude.
**Code:** `world/NpcTalks`, `session/Interactions`, `session/FarewellAddon`, add-on `content/addons/NpcFarewell`.
**Tests:** `TP-SL34-1108` to `1119`, client 6.480 with `Loiterer` on `tester34`.

## Why

Nothing stopped an NPC. One that walks a round (1,230 spawns with an npc flag wander or follow a path) left while its window was open,
and the client closes that window as soon as the NPC is too far away.

## Rules

- Whoever opens a window of an NPC on its round (gossip, quest, shop, trainer, bank and so on) makes it stand still and turn to them.
  CMaNGOS does the first for gossip, quests, shops and battlemasters (`PauseWaypoints`); every kind of window (C).
- It stands still for at most `creature_template.InteractionPauseTimer`: three minutes, less for six NPCs, and four do not stop at all.
  Every purchase, quest or choice in the window starts that time again (C).
- It goes on sooner when nobody talks to it any more (C, for the wish). A player stops talking by closing the window, walking away, dying,
  logging out or talking to another NPC. With several players it waits for the last one.
- At a stop on its way it turns back to what it was doing, and leaves when it would have left without the talk (C).
- A fight ends the talk. So does a script or an escort that sends the NPC on.
- Members of a formation, bodyguards and the guards of a WorldSim post stand still as well, and take their place again afterwards.
- An NPC that has a fixed place does nothing new: it does not turn.

## The closed window

The 2.4.3 client sends nothing when a window of an NPC closes: `CloseGossip` (`0x4DA500`) and `CloseMerchant` (`0x4CDF60`) only clear their
own state. The add-on **NpcFarewell** therefore tells the server, half a second after the last window closed. Without the add-on the other
rules still hold: the NPC waits until the player walks away, or for three minutes.
