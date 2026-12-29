# Npc Farewell

An NPC on its way stands still while you talk to it (`docs/features/npc-stands-still-to-talk.md`). The 2.4.3 client does not tell the server that you closed the window. This add-on does, half a second after the last window closed, so the NPC walks on at once. Without it the NPC walks on when you walk away, or after three minutes.

Enable **Npc Farewell** on the character AddOns list, then `/reload`. Install with `build.bat` or [`install-addons.bat`](../../install-addons.bat).

To remove it, disable the AddOn or delete `Interface\AddOns\NpcFarewell\`.
