# Split candidates

Classes whose header (`.cursor/rules/class-docs.mdc`) cannot name one reason to change. This is a list, not a plan: a
split is a `refac/` branch of its own, see [maintainability-refactoring-plan.md](maintainability-refactoring-plan.md) §4.

| Class | Reasons to change | A natural cut |
|---|---|---|
| `tbc-auth` `AuthSession` | the login protocol; the account, ban and realm tables | the SQL into an account store, as `persist` does for the world |
| `entity` `Unit` | what auras can change; speed; visibility; standing and sitting; shields; immunity | one class per family of modifiers, as `Invisibility` and `ManaAuras` already are |
| `entity` `Player` | what a character remembers; regeneration and stats; skills; experience and rest; duels; control over other units | the pure calculations first; the quest log stays deferred, see [architecture.md](architecture.md) |
| `entity` `Creature` | what a creature remembers; how a companion and a totem borrow the stats of their owner | the borrowed stats |
| `world` `World` | the services and the tick; accounts; finding players and maps; teleporting | the accounts, and the register of maps |
| `session` `WorldSession` | the course of a connection; the tick of a player; account data | the tick of a player |
| `combat` `Combat` | the course of a fight; what is taken from a corpse | the loot packets, to the `loot` package |
| `session` `SocialHandler` | the friends list; joining a party; trade; mail | one handler for each |
| `session` `InventoryHandler` | moving items; vendors; the bank | the vendors, then the bank |
| `session` `GuildHandler` | membership and ranks; the guild bank | the guild bank |
| `companion` `CompanionBehavior` | following and walking; blows and shots; casting | casting, as `CompanionOrders` and `HealerPlace` already are |
| `spell` `SpellEngine` | the course of a cast; the life of an aura; what common effects do | the effects, as the `spell/effects` package already does for some |
| `content` `QuestGiver` | taking and keeping a quest; counting objectives; the reward | the reward, to `QuestDesk` |
| `tbc-editor` `QuestDomain` | the layout of the screen; what each button does; the form of an NPC | the form of an NPC |
