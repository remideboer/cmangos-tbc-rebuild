# CompanionPartyBar

Companion portraits sit in a short row under the player frame. Up to four companions can be out, or nine in a raid: **Form raid** in the right-click menu opens five more places, in a second row for the second party, and **End raid** sends those companions home. A raid with companions is for one player; in a group with other players each brings up to four. A dim circle on the right opens the summon list when a slot is free.

Left-click a portrait to target that companion, also in a fight; one that you call during a fight can be targeted there when the fight is over. Right-click it for Attack, Follow, Stay, react mode, Tank / Heal / DPS, spells, Play, Trade, Wear upgrades, and Dismiss. Wear upgrades makes the companion put on everything in its bags that is better than what it wears, also what becomes soulbound by wearing it. The same menu ends with group commands: Center on me (put the character you are playing in the middle of the V), Stop attacking, Dismiss all, Save party, and Summon party. Save party remembers you and whoever is out. Summon party, also the button on the empty-slot list, brings that group back except the character you are playing. Shift-click a spell line to toggle autocast. Hover a portrait for health, power, level, and threat. The melee Attack ability never appears as a spell: the Attack command already covers it.

Drop an item from your bags on a companion to give it at once: on the portrait, on the companion itself in the world, or on the target frame. Dragging and click-then-click both work, and a part of a stack that you split off goes as that part. When the bags of the companion are full, it says "No room in my bags for that." and you keep the item; the Trade window does the same for what does not fit. Rules: [give-to-companion.md](../../../docs/features/give-to-companion.md).

**Play** becomes that summoned character. The loading screen runs, you enter as them, and your previous character is summoned in the same left-to-right line.

## Play

**Play** is on the portrait's right-click menu. You must be alive, standing, and out of combat, on the same map as that companion.

```mermaid
flowchart LR
  subgraph before [You are Alder]
    direction LR
    b1[Beryl left] --- a1[Alder]
    a1 --- c1[Third right]
  end
  subgraph after [After Play on Beryl]
    direction LR
    b2[Beryl] --- a2[Alder right]
    a2 --- c2[Third]
  end
```

The server sends `PlayAs`, then `SMSG_TRANSFER_PENDING` and `SMSG_NEW_WORLD`. After `MSG_MOVE_WORLDPORT_ACK` you are the companion, and the previous player is summoned where the line says they stand. The addon then sets the player-frame name and redraws the action bars. The stock client would otherwise keep the name and icons from the character screen.

## Quest items of the group

While companions are out, the quest log and the tracker show what the group carries together ("Large Candle: 8/8") and mark the quest complete, because the client itself counts only your own bags. Handing in works without the AddOn too.

## Install

From `tbc-server` run:

```bat
content\install-addons.bat
```

Or run `build.bat`, which packages the server and installs all AddOns when the lab client is available. Enable **CompanionPartyBar** on the character-select AddOns screen, then log in or `/reload`.

## Move and reset

The portraits stay under the player frame. `/cpb reset` puts them back there if the frame was moved.

## Stock pet bar and rollback

The AddOn hides the stock pet bar and the stock pet portrait while a companion is out and you have no beast or demon of your own beside you. Your own pet always has the bar and the portrait; companions keep their right-click menu. A pet that you call during a fight gets its bar and portrait when the fight is over, because the client lets no AddOn show or hide those in combat. A companion that you call during a fight is in the row at once, with its menu. The portrait stays hidden because a window resize lays `PetFrame` out again and the 8606 client crashes when that frame has no hunter-pet happiness data. Crash bytes, and the recreate steps for a fresh client, are in [petframe-resize-8606.md](../../petframe-resize-8606.md). Dismissing the companion restores normal pet UI behavior, and hunter/warlock pets do not activate this frame.

To roll back, disable the AddOn or delete `Interface\AddOns\CompanionPartyBar`. No FrameXML, MPQ, or client binary is modified.
