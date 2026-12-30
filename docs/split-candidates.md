# Split candidates

Classes whose header (`.cursor/rules/class-docs.mdc`) cannot name one reason to change. This is a list, not a plan: a
split is a `refac/` branch of its own, see [maintainability-refactoring-plan.md](maintainability-refactoring-plan.md) §4.

| Class | Reasons to change | A natural cut |
|---|---|---|
| `tbc-auth` `AuthSession` | the login protocol; the account, ban and realm tables | the SQL into an account store, as `persist` does for the world |
| `tbc-editor` `QuestDomain` | the layout of the screen; what each button does; the form of an NPC | the form of an NPC |
