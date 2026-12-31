# Feature: the group counts together for quest items

**Status:** built on 2026-12-31, green in `mvn test`, not tested in the client. Rule of Rémi: when the group has enough of an item for a quest, the objective is
reached for everyone, the items stay lootable for everyone, and the group hands them in together. (C) marks a choice of Claude.
**Code:** `content/QuestObjectives`, `content/GroupQuest`, `content/QuestRewards`, `content/QuestDesk`, `companion/GroupQuestLog`, add-on `CompanionPartyBar`.
**Tests:** `TP-SL34-1338` to `TP-SL34-1343`, client 6.533 to 6.535 with `Chandler`, `Candlemaid` and `Waxwright` on `tester42`.

## Rules

A quest asks for eight Large Candles. The player carries five, one companion two and another one.

| Situation | Result |
|---|---|
| Together they have eight | The quest is complete for the player and for every companion that has it |
| The player hands in | Eight candles leave the bags, the player's first and then those of the companions (C); more than eight are never taken. Companions with the quest are rewarded too |
| The companions carry a part | The quest giver opens the window with the reward at once, without the text in between (C, see below) |
| The player has all eight | The usual windows, as in the original game |
| Items are sold, handed on or put in the bank, or a companion is sent away | The quest is open again when too few are left. The bank does not count (C) |
| A companion without the quest carries a part | That part counts and is taken |

The group is the player with the own companions (C). Items of another human player do not count, as in the original game. Distance does not matter (C).
The server counts again every half second while companions are out, and once more after the last has gone.

## In the client

The 8606 client counts only the bags of the player and ignores what the server says about items. That is why the button Continue stayed grey while the
server had the quest complete. The window with the reward has no such check, so the server opens that one.

The quest log and the tracker get the totals from the server through the add-on (`GroupQuest;<quest>;<done>;<have>;<item>...`). Without the add-on
handing in works the same, but the log shows only what the player carries.

Addresses: `client-re/notes/group-quest-items.md` (outside git).
