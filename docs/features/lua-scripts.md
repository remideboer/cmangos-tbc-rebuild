# Feature: NPC scripts in Lua, without a build

**Status:** built on 2026-12-27: the host, one test NPC, `.reload scripts`, what a boss needs, conversations, and quests. In the
client only the test NPC is tested (6.440 and 6.441, build bf2d676). Wish of Rémi of the same day: the server must be easy to extend with scripts, without a build.
**Decision of Rémi (2026-12-27):** new bosses are written in Lua, bosses that already have a Java script stay Java. Scripts of
bosses always run; the setting is only for the scripts of the owner of the server.
**Code:** `ai/NpcEvents` (what happens to an NPC, in one place), `scripting` (the host), `scripting/lua` (the only package
that knows the engine). **Tests:** `NpcLuaScriptTest` (`TP-SL34-960` to `970`), `BossLuaScriptTest` (`971` to `979`), `TalkLuaScriptTest` (`1046` to `1050`), `QuestLuaScriptTest` (`1070` to `1075`), `ArugalLuaTest`, client 6.440 to 6.444, 6.464 and 6.465,
account `tester26`.

## Settings

- `Scripts.BossDir`, default `content/bosses`: the bosses of the game. Always read.
- `Scripts.Enable` in `mangosd.conf`, default 0: whether the scripts of `Scripts.Dir` are read.
- `Scripts.Dir`, default `content/scripts`: your own scripts. One for the same NPC goes before that of a boss, so a boss can
  be changed without touching its file.
- Of both directories the world reads every `*.lua` file, also in subdirectories, in the order of its path.
- `world.log` names at every load the files, the NPCs that listen to a script, and every script that replaces standard behaviour.

## What a script is

```lua
creature(13157, {                      -- creature_template entry, or a ScriptName such as "boss_arugal"
  on_aggro = function(self, enemy)
    self:yell("Fresh meat!")
    self:every(6000, 9000, function() return self:cast(self:victim(), 9532) end)
  end,
})
```

- A script **adds** to what the NPC already does. Only `replaces = true` switches the standard script (EventAI rows or the
  Java script of a ScriptName) off; walking, aggro on sight and white blows stay. Every replacement is in `world.log`.
- One NPC has at most one script. An entry goes before a ScriptName. The same key twice in one directory is a load error.
- Companions, pets and totems never run a script.
- A name without `local` stays inside its own file. `print` writes to `world.log`.

### Events

| Event | When |
|---|---|
| `on_aggro(self, enemy)` | the fight starts |
| `on_kill(self, victim)` | it killed a player or an NPC |
| `on_death(self, killer)` | it died; `self.data` is empty in its next life |
| `on_evade(self)` | it gives up and goes home |
| `on_emote(self, player, emote)` | a player makes a gesture at it, such as `TEXT_EMOTE.WAVE` |
| `on_spell_hit(self, caster, spell)` | a spell lands on it |
| `on_gossip(self, player)` | a player starts to talk to it; see Conversations |
| `on_quest_accept(self, player, quest)` | a player took this quest from it |
| `on_quest_reward(self, player, quest)` | a player handed this quest in to it |
| `on_reset(self)` | it is there for a new fight: it came into the world, came back to life, or is home after a fight; also after a reload |
| `on_last_stand(self)` | a blow would have killed it, but `cannot_die(true)` left it 1 health |
| `on_arrive(self)` | the walk of `move_to` ended, there or because something else stopped it |
| `on_signal(self, name, from)` | another NPC sent this signal, or the script of the dungeon (then `from` is `nil`) |

### What `self` can do

| Call | Meaning |
|---|---|
| `say(text)`, `yell(text [, sound])`, `emote(EMOTE.WAVE)` | what players near it see and hear |
| `cast(target, spell)` | with its own cast time, range and mana; `false` when it cannot now |
| `stop_casting()` | ends its cast bar |
| `victim()`, `random_enemy{except_top = true, players = true}` | whom it fights; `nil` when nobody fits |
| `after(ms, fn)`, `every(min, max, fn)` | timers of 100 ms and up; `fn` that returns `false` comes back after half a second |
| `cast_around(spell, yards)` | everyone it fights within that range; `false` when it cannot now |
| `fight_from(yards, {spells})` | in a fight, from `on_aggro`: it stays at that distance as long as one of these spells works, and walks up to its victim when it is silenced or out of mana |
| `fight_from(yards, {spells}, {melee_when_close = true})` | the same, and it turns to blows while its victim stands beside it |
| `at_range()` | whether it now keeps the distance of `fight_from` |
| `when_below(percent, fn)` | once, as soon as its health is that low; `false` brings `fn` back after half a second; goes before other timers that are due |
| `text_emote(text)` | an orange line such as `"%s becomes enraged!"`; `%s` is its name |
| `casting()` | whether it is busy with a spell; call `stop_casting()` first to let a new cast break off the old one |
| `in_combat()`, `distance(unit)`, `in_melee(unit)` | |
| `data` | a table of this one NPC |

For the scenes of a boss:

| Call | Meaning |
|---|---|
| `passive()` | looks for no enemy and answers no attack; usually in `on_reset` |
| `stop_fighting()` | stands where it is and does not hit, but keeps its enemies, its timers and its spells |
| `cannot_die(true)`, `cannot_die(false)` | a deadly blow leaves 1 health and causes `on_last_stand` |
| `play_dead([sound])` | lies down as if dead: its cast and auras end, attackers and companions let go, nobody can target it; the fight and its timers go on |
| `fight_on()` | the end of `passive`, `stop_fighting` and `play_dead`: up, and after its victim again |
| `pose(POSE.KNEEL)` | `STAND`, `SIT`, `SLEEP`, `DEAD` or `KNEEL` |
| `move_to(x, y, z)`, `move_to(unit, yards)` | runs there, or to that many yards beside the unit; in a fight call `stop_fighting()` first |
| `face(unit)` | |
| `find(entry)` | the nearest living NPC with that entry in this copy of the map; `nil` without one |
| `call_help(yards, {entries})` | those NPCs within that range join the fight |
| `join_zone_combat()` | everyone in the dungeon is its enemy |
| `wounded_friend(yards, health)` | the fighting friend that misses the most, if more than that many points; can be itself |
| `signal(unit, name)`, `signal_dungeon(name)` | `on_signal` of another NPC, or `InstanceScript.onSignal` in Java; back with `NpcEvents.signal` |
| `remove_aura(spell)` | |

After a fight all of this is as it was, before `on_reset` runs. A scene looks like this:

```lua
on_reset = function(self) self:cannot_die(true) end,
on_last_stand = function(self)
  self:play_dead(1326)
  self:signal(self:find(WHITEMANE), "fallen")
end,
```

### Conversations

```lua
on_gossip = function(self, player)
  self:talk(player, "Welcome, $N!", {
    { "A trim, please.", function() self:say("There.") end },
    { "Tell me more.", function() self:talk(player, "That was all.") end },
  })
end,
```

- `talk(player, text, {{option, fn}, ...})` opens the window, or shows the next page when an option calls it. An option that
  does not call it closes the window. At most 32 options and 2,000 characters; without options the player can only close it.
- When `on_gossip` does not call `talk`, or fails, the standard menu opens. So a script can talk to some players only. The
  quests of the NPC are below the options of every page. A shop or trainer is not: leave those NPCs their standard menu.
- The client fills in `$N` (name), `$C` (class) and `$R` (race) in the text. Prefer that to `player:name()`: the client keeps every text that it
  ever got on disk. Its number follows from the text, so a changed text shows at once, also after a reload.
- The client only lets a player talk to a friendly NPC with the gossip flag (1) in `NpcFlags` of `creature_template`. In a
  fight a script does not answer.
- A pick counts once, on the last page only, and within reach of the NPC.

### Quests

A quest is a `*.yaml` file in `Scripts.Dir`, one for each file. `.reload scripts` reads it together with the scripts.

```yaml
id: 95100                              # 95000 to 99999, the range of content/quests/README.md
title: The Barber's Riddle
details: Answer my riddle, $N.         # when the player takes it
objectives: Answer the riddle of Shav Cutiss.
requestText: Well?                     # when something is still missing
offerText: A comb. Here, you earned this.
minLevel: 1
questLevel: 5
rewMoney: 500                          # in copper
rewItem: {id: 5278, count: 1}
reqCreature: [{id: 13157, count: 1}]   # at most four, and four of reqItem
giverNpc: 190012
turnInNpc: 190012
scripted: true                         # a script decides that it is done
```

Also possible: `type`, `rewSpell`, `prevQuestId`, `requiredRaces`, `zoneOrSort` and `reqItem`. An NPC that gives or takes a
quest gets the quest giver flag for as long as the quest is loaded.

| Call | Meaning |
|---|---|
| `player:quest_status(quest)` | `"none"`, `"active"`, `"complete"`, `"failed"` or `"done"` (handed in) |
| `self:complete_quest(player, quest)` | what a `scripted` quest asks has happened; other objectives stay |
| `self:fail_quest(player, quest)` | the quest failed |
| `self:credit(player, entry)` | counts as one kill of that NPC for `reqCreature` |

- A mistake in a quest file keeps all scripts and quests as they were, as with a mistake in a script.
- A quest cannot take the place of one in the database, and cannot bring a new NPC along.
- The client keeps the title and objectives of a quest in the log on disk under its id. After a change of these, give the quest a new
  id or remove `questcache.wdb` in the `Cache/WDB` directory of the client. The windows of the NPC show the new text at once.
- When a quest file is gone, who has the quest keeps it in the log and can abandon it.

`self` and every other unit have `name()`, `level()`, `health_pct()`, `alive()`, `is_player()` and `has_aura(spell)`. A unit
that left the map answers `nil`. Timers stop when the NPC dies or goes home, and wait while it is stunned or flees. They also
run outside a fight, as long as a player is near enough for the NPC to live.

## Safety

- A script cannot reach files, the network, the database or Java.
- One call may take 100,000 steps of Lua and 200 ms, so an endless loop stops and the world goes on.
- An error stays with its script. `world.log` has the file and the line. After three errors the script is off until the next
  reload, and its NPCs have their standard behaviour back.
- An event that a script causes itself (its spell kills someone) runs after the current one, 32 deep at most.

## Reload

`.reload scripts` is for administrators and the test accounts. It is all or nothing for each of the two directories:
with an error in any file its old scripts stay, and the chat names the file and the line. After a reload `self.data` is empty, timers are gone, and an NPC in a fight
gets `on_aggro` again.

## Engine

Luava 0.3.0 (Lua 5.4, Java, MPL 2.0) behind `ScriptEngine`. The host and its API do not name an engine: Typhon can come
behind the same interface later (backlog O-3).

## Trial: a boss of the game

`content/script-trials/arugal.lua` is Archmage Arugal in Lua, next to the Java version `ArugalAI` that stays the standard. The
server does not read that directory: copy the file to `content/scripts` and type `.reload scripts` to play it, remove the
copy and reload to go back. `ArugalLuaTest` runs every test of the dungeon with it. It asked for `fight_from`, `cast_around` and
`in_melee`, and led to the decision above.

Measured on 2026-12-27 in the test world, 120 fights of ten minutes each: per fight 142 to 143 Void Bolts, 20 to 21 Curses
and 17 to 18 jumps in both versions. A whole world tick took 7 to 9 µs with either, of the 50 ms there are.

## Test NPC

`content/scripts/makasgar.lua`: Makasgar (13157), a level 12 troll alone on an islet off the coast of Durotar, without a script of his own. He
answers a wave, and in a fight he shouts and casts Lightning Bolt.

`content/scripts/shav_cutiss.lua`: Shav Cutiss (190012), the barber of `content/world/npcs.sql` in Stormwind and Orgrimmar.
An example of a conversation of two pages; he does not cut hair yet. His quest, The Barber's Riddle (95100), is in
`shav_cutiss.yaml` beside it.
