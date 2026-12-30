# Run in Combat

A character that walks runs as long as it is in combat, and walks again after it (`docs/features/run-in-combat.md`). The server does that; this add-on is the checkbox for it in the game: Interface Options, tab AddOns, **Run in Combat**. It is on by default and counts for every character of the account.

The launcher has a checkbox for the whole server. When that one is off, the one in the game is grey.

Enable **Run in Combat** on the character AddOns list, then `/reload`. Install with `build.bat` or [`install-addons.bat`](../../install-addons.bat).

To remove it, disable the AddOn or delete `Interface\AddOns\RunInCombat\`. The server then follows the launcher alone.
