# Feature: your own pet next to a companion

**Status:** built on 2026-12-27. Client round 21: a hunter could not tame with a companion along (D-64); fixed, not yet
tested again. Backlog S-14, a wish of
Rémi, who chose on the same day that the own pet gets the pet bar. (C) marks a choice of Claude.
**Code:** `companion/CompanionService` (`acting`, `settle`, `relinkStockPet`), `Player.ownPet`, `world/StockPets`,
`content/addons/CompanionPartyBar`. **Tests:** `TP-SL34-920` to `936`, client 6.420 to 6.426 with `Tamer` and `Demonist`.

## Why

The client has room for one pet. A companion used it, so the own beast or demon left as long as a companion was along, and a
hunter could not tame or feed. The AddOn hides the pet bar while a companion is out, because each companion has a menu on its
portrait. The bar was therefore free.

## Rules

- A beast or demon stays when a companion comes, and can be called, tamed, fed, taught, healed, stabled and dismissed as usual.
- The pet bar and the pet frame are for the own pet while it is out. Companions are commanded from their portraits.
- Without an own pet nothing changes: the first companion is the pet of the client, and the AddOn hides the bar.
- A companion does not count as a pet under control, so that the client lets a hunter tame. While a hunter has a beast that is
  away, a companion is not the `pet` of the client either, so that the client lets the hunter call it.
- An order to one does not reach the other. The dismiss button on the bar is for the one on the bar.
- A Water Elemental, Shadowfiend or Infernal gets the bar too. With a companion along they used to fight on their own.
- The beast gets its experience from a kill with a companion along, as it does without one.
- Companions defend the own pet as they defend each other (C). They do not heal it by themselves (C).
- After a logout, and after Play on a companion and back, the own pet is there again.

## Limits

- Without the AddOn a companion cannot be commanded while the own pet is out.
- A pet that is called during a fight with a companion along gets its bar when the fight is over: the client does not let an
  AddOn show that bar in combat.
- Enslave Demon and Mind Control are still refused with a companion along.
- The taming rods of the hunter quests at level 10 are refused with a companion along: they charm the beast.
- The own pet of a character that is along as a companion does not appear.
