# CompanionPartyBar

Companion-only controls for the offline-character companion. The movable frame appears beside the party frames by default and shows:

- Attack, Follow, and Stay
- the four spell slots supplied by the server
- Aggressive, Defensive, and Passive
- **Role** button (Tank / Heal / DPS) — cycles party role so the companion picks abilities for that job
- **Play** — become this summoned character. The loading screen runs, you enter as them, and your previous character is summoned in the same left-to-right line
- health / mana / rage / focus bars, plus level, XP, and a threat % strip (green = has aggro) for the summoned alt

Action buttons are **30×30** squares (same as the stock pet bar), icon-only, with vitals on the left and the 2×5 grid on the right so the row stays short. The title is the summoned character's name and level. Buttons send their slot and the current target GUID through `LANG_ADDON`; the server validates the slot and executes it through the normal pet-action handler.

Right-click a spell button to toggle its autocast, like the stock pet bar. A gold edge means the companion will use that spell on its own in combat; a plain edge means it only casts it when you left-click. The melee Attack ability never appears as a spell: the Attack command already covers it.

## Play

**Play** is on each summoned row, between the role buttons and Trade. You must be alive, standing, and out of combat, on the same map as that companion.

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

## Install

From `tbc-server` run:

```bat
content\install-addons.bat
```

Or run `build.bat`, which packages the server and installs all AddOns when the lab client is available. Enable **CompanionPartyBar** on the character-select AddOns screen, then log in or `/reload`.

## Move and reset

- Outside combat, drag the frame by its header/background.
- Use `/cpb reset` to return to the default party-frame position.

The position is stored in `CompanionPartyBarDB`.

## Stock pet bar and rollback

The AddOn hides the stock pet bar only while the server reports an active offline-character companion. Dismissing the companion restores normal pet UI behavior, and hunter/warlock pets do not activate this frame.

To roll back, disable the AddOn or delete `Interface\AddOns\CompanionPartyBar`. No FrameXML, MPQ, or client binary is modified.
