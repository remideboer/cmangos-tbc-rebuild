# Feature: companions use what is in their bags

**Status:** built on 2026-12-30, green in `mvn test`, not yet tested in the client. Wishes of Rémi of the same day (W-26, W-27):
companions use potions, elixirs and stat food that help them, put on looted gear that is an upgrade for them, and sell their junk
when the player is at a vendor.
**Code:** `companion/CompanionConsumables` (when and what), `CompanionItemUse` (uses it), `CompanionUpgrades`, `CompanionJunk`,
`CompanionWorth` with `role/StatWeights` (points), `loot/AreaLoot` (who gets bound gear), `spell/EatDrink` (Well Fed).
**Tests:** `TP-SL34-1205` to `1235`, client 6.501 to 6.507, account `tester37`.

Choices marked (R) are Rémi's, those marked (C) are Claude's.

## In a fight

| Need | What it takes |
|---|---|
| health under 35 percent | a healthstone, else the strongest healing potion that it may use |
| mana under 20 percent | the strongest mana potion that does not restore more than is missing; nothing while the enemy has less than a quarter of its health left (C) |

- Potions only in need, in a fight (R). 35 percent is above the 20 at which a companion runs, so the potion comes first.
- The rules are those of a player: level, profession, and the cooldown that potions share. A healthstone has another cooldown, so
  one of each can follow at once.
- Not while it casts, channels or is held. Potions for rage or energy, and runes that cost health, stay in the bag (C).
- With the last one of a kind the player reads "Alt drinks the last Healing Potion."

## Before a fight

Everywhere, also in the open world (R). Every two seconds it takes at most one thing.

| Kind | When |
|---|---|
| elixir | it gives stats that its role counts, and takes the place of nothing stronger |
| flask | the same, but only in a raid (C); there it goes before the elixirs |
| scroll | the same as an elixir |
| stat food | the player has stood still for three seconds, and it is not Well Fed |

- After the food it gets up as soon as it is Well Fed and whole. An ordinary meal takes food without a buff if there is any.
- It neither eats nor drinks where it swims or walks on the bottom, and a meal ends there (D-113). `Spell.dbc` says the same
  for players: food and drink carry the flag that deep water ends. Wading is fine, and so are potions, elixirs and scrolls.

## Well Fed (D-98)

`Well Fed` never came, for players neither: food has a second effect that casts it after ten seconds, and the tick of the food
passed that by. It now lands once in a meal. This is a repair and has no setting.

## Better gear

- It compares gear that it gets by looting, by trade or dropped on it, as soon as it is out of combat, and puts on what is at least 10 percent better.
  An empty place is always filled.
- What becomes soulbound by wearing it waits: the player reads that it is an upgrade, and gives permission with **Wear upgrades** in
  the menu of the add-on CompanionPartyBar (R). That button looks at everything in its bags (C).
- Never replaced by itself: trinkets, relics, an item with an effect that is not a stat, a weapon with an enchant that strikes by chance,
  and a piece that would end a bonus of its set.
- A two-hander counts against both hands. A tank keeps its shield. A weapon that a spell on the bar needs stays, as the
  dagger for Backstab. A hunter goes from bow to gun only with bullets in its bags.
- It wears only what its class learned, also with `FreeEquipment.Enable`.
- The new look: the client takes `SMSG_MIRRORIMAGE_DATA` without having asked for it and builds the model again (Wow.exe
  `0x61B040`, `0x618D00`: the unit must exist and have the same display). Read in the client's code, not yet seen in the game.

## Gear that binds on pickup

From a corpse it goes to the member of the party whom it helps most. Is that the player, then it stays on the
corpse and the player reads so. What helps nobody goes to the player ([looting](companion-looting.md)). A quest item follows the rules of quest items.

## Points

`content/companions/stat-weights.yaml` says what a point of each stat is worth to a tank, a healer, a fighter with weapons and a caster.
A first estimate, to be tuned by playing (C). Strength and agility count for what they give the class: attack power, crit, dodge, armor.
The style follows the role; who deals damage is a caster when an attack spell on its bar is on autocast, and a hunter always
fights with weapons.

## Junk

When the window of a vendor opens, directly or through a conversation, every companion that is out sells its gray items. The rules are
those of the add-on SellJunk: everything of gray quality in the backpack and bags for which a vendor pays. What it wears stays. Each one keeps
its own money (C), and the player reads "Alt sells 8 gray items for 2 silver." Nothing is sold while a trade with it is open,
or of gear that it has not compared yet. There is no buyback.

## Settings

`CompanionConsumables.Enable`, `CompanionUpgrades.Enable` and `CompanionSellJunk.Enable`, on by default, each with a checkbox in the
launcher ([deviations](deviation-settings.md)).
