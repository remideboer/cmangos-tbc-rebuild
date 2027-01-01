-- Lua 5.1, from this folder: lua5.1 check.lua [generated plans] (texluajit works too).
-- Exercises the observer against a small fake client.
local now, unit, color, combat, logouts, shots, final, format, range, macros, items, cooldown, position, bartext
local onEvent, onUpdate, bound, started
local frames
local function blank() return { health = 100, max = 100, power = 60, dead = false } end
function GetTime() return now end
function UnitName(u) return unit[u] and unit[u].name end
function UnitGUID(u) return u == "player" and "P" or unit[u] and "E" or nil end
function UnitMana(u) return unit[u].power end
function UnitManaMax(u) return unit[u].manaMax or 0 end
function UnitAttackPower() return 100, unit.player.attack or 0, 0 end
function UnitXP() return unit.player.xp or 0 end
function UnitXPMax() return 1000 end
function UnitLevel() return 4 end
local bags
function GetContainerNumSlots() return 2 end
function GetContainerItemLink(bag, slot) return bags[bag * 10 + slot] and "|Hitem:" .. bags[bag * 10 + slot][1] .. ":0:0|h[It]|h" end
function GetContainerItemCooldown(bag, slot) return bags[bag * 10 + slot][2] > 0 and now or 0, bags[bag * 10 + slot][2], 1 end
function UnitHealth(u) return unit[u] and unit[u].health or 0 end
function UnitHealthMax(u) return unit[u] and unit[u].max or 0 end
function UnitExists(u) return unit[u] ~= nil end
function UnitIsDead(u) return unit[u] and unit[u].dead end
function UnitIsDeadOrGhost(u) return unit[u].dead or unit[u].ghost end
function UnitIsGhost(u) return unit[u].ghost end
local airborne
function IsFalling() return airborne end
StaticPopup1 = { IsVisible = function() return unit.player.dead end }
function UnitAffectingCombat() return combat end
function InCombatLockdown() return combat end
function IsActionInRange(slot) return range[slot] end
local buttons, combo = nil, 0
function GetComboPoints() return combo end
local held = {}
function GetActionCooldown(slot) if buttons[slot] then return now, buttons[slot], held[slot] and 0 or 1 end return cooldown, 0, 1 end
function GetItemCount(id) return items[id] or 0 end
-- The client gives 0, 0 while its map shows another zone.
local mapped
function GetPlayerMapPosition() if mapped ~= GetRealZoneText() then return 0, 0 end return position[1], position[2] end
function SetMapToCurrentZone() mapped = GetRealZoneText() end
local swords
PlayerAttackIcon = { IsVisible = function() return swords end }
PetFrame = { IsVisible = PlayerAttackIcon.IsVisible, GetAlpha = function() return 0.5 end }
PetActionBarFrame = PlayerAttackIcon
local dungeon, clock
function IsInInstance() if dungeon then return 1, "party" end end
function GetRealZoneText() return dungeon or "Silverpine Forest" end
function time() return clock end
local forms, shown, handler
function GetNumShapeshiftForms() return #forms end
local form, poison
function GetShapeshiftFormInfo(i) return "icon", forms[i], form.shown == i and 1 or nil, 1 end
function GetWeaponEnchantInfo() return nil, nil, nil, poison, 1000, 1 end
function geterrorhandler() return handler end
function seterrorhandler(f) handler = f end
local choosing
function SpellIsTargeting() return choosing end
function SetCVar(name, value) assert(name == "screenshotFormat"); format = value end
function Screenshot() if format == "tga" then final = final + 1 else shots = shots + 1 end end
function Logout() logouts = logouts + 1 end
local pressed = {}
function SetOverrideBindingClick(_, _, key, button, mouse) assert(not started, "too late for a binding"); bound[key], pressed[key] = button, mouse end
CastingBarFrame = { IsVisible = function() return bartext ~= nil end }
function getglobal(frame)
    if frame == "CastingBarFrameText" then return { GetText = function() return bartext end } end
    if frames[frame] then return frames[frame] end
    if ClientE2EPlan.watch.windows then return nil end
    assert(string.find(frame, "^ActionButton%d+Icon$"), frame)
    return { GetVertexColor = function() return color, color, color end }
end
local worn, usable, plates, enemycast, close, book, named
function UnitDebuff(u, i) if worn.debuff[u] and worn.debuff[u][i] then return worn.debuff[u][i], "", "", worn.count end end
function UnitArmor() return 60, worn.armor, worn.armor, 0, 0 end
function UnitBuff(u, i) if worn.buff[u] and worn.buff[u][i] then return worn.buff[u][i], "", "", worn.count end end
function IsUsableAction() return usable[1], usable[2] end
function IsUsableSpell(name) assert(name == "Swiftmend"); return usable[1], usable[2] end
local towns, standing = {}, {}
function GetTotemInfo(slot) return standing[slot] ~= nil, standing[slot] or "", now, 60 end
function GetNumFactions() return #towns end
function GetFactionInfo(i) return towns[i][1], "", 4, 0, 3000, towns[i][2] end
function CheckInteractDistance(_, kind) assert(kind == 3); return close end
function GetShapeshiftForm() return form.number end
local mine
function UnitChannelInfo(u) if u == "player" and mine and mine[3] then return mine[1], "", "", "", 0, mine[2] * 1000 end end
function GetItemCooldown(id) return items["wait" .. id] and now or 0, items["wait" .. id] or 0, 1 end
local dressed
function GetInventoryItemLink(u, slot) if dressed then return slot == 5 and "|Hitem:" .. dressed .. ":0:0|h[It]|h" or nil end assert(u == "player" and (slot == 0 or slot == 16 or slot == 17)); if slot == 17 then return items.off and "|Hitem:" .. items.off .. ":0:0|h[It]|h" end if slot == 16 then return items.hand and "|Hitem:" .. items.hand .. ":0:0|h[It]|h" end return items.ammo and "|Hitem:" .. items.ammo .. ":0:0|h[It]|h" end
function GetInventoryItemCount(u, slot) assert(u == "player" and slot == 0); return items.ammo and items[items.ammo] or 1 end
function UnitCastingInfo(u) if u == "player" and mine and not mine[3] then return mine[1], "", "", "", 0, mine[2] * 1000 end if u == "target" and enemycast then return enemycast[1], "", "", "", 0, enemycast[2] * 1000 end end
function GetSpellName(i) return book[i] and book[i][1] end
function GetSpellCooldown(i) return book[i][2] > 0 and now or 0, book[i][2] end
function ShowNameplates() named = true end
TargetFrameSpellBar = { IsVisible = function() return enemycast ~= nil end }
WorldFrame = { GetWidth = function() return 1000 end, GetChildren = function() return unpack(plates) end }
local function plate(name, x, alpha)
    return { GetName = function() end, IsShown = function() return true end, GetAlpha = function() return alpha end,
        GetCenter = function() return x, 300 end,
        GetRegions = function() return { GetObjectType = function() return "Texture" end },
            { GetObjectType = function() return "FontString" end, GetText = function() return name end } end }
end
ITEM_SOULBOUND = "Soulbound"
local sheet, talents, loot, gems
function UnitStat(_, i) return 1, ({ sheet.strength, 0, 82 })[i], 0, 0 end
function UnitDamage() return sheet.low, sheet.high end
function UnitAttackSpeed() return 2.5 end
function UnitDefense() return 350, 60 end
function UnitPowerType() return sheet.kind or 0 end
function GetCritChance() return 4.04 end
function GetParryChance() return 7.4 end
function GetBlockChance() return 18.3 end
function GetExpertise() return 8 end
function GetCombatRating(id) assert(id == 9 or id == 6); return 12 end
function GetSpellBonusDamage(school) assert(school == 3); return 1033 end
function GetSpellCritChance() return 8.1 end
function GetMoney() return 250 end
function UnitCharacterPoints() return talents.free end
function GetNumTalentTabs() return 1 end
function GetNumTalents() return 2 end
function GetTalentInfo(_, i) return "Talent" .. i, "", 1, i, talents[i], 5 end
function GetNumLootItems() return #loot end
function GetLootSlotInfo(i) return "", loot[i][1], loot[i][2] end
function PickupContainerItem(bag, slot) table.insert(gems, "pick" .. bag .. slot) end
function ClickSocketButton(socket) table.insert(gems, "socket" .. socket) end
function GetContainerItemInfo(bag, slot) return "", 1, bags[bag * 10 + slot][3] end
function GetCurrentDungeonDifficulty() return sheet.mode end
function GetDodgeChance() return sheet.dodge end
function UnitRangedDamage() return 2.9, sheet.low, sheet.high, 0, 0, 1 end
function IsAutoRepeatAction() return sheet.repeats end
function CreateFrame(kind, name)
    if kind == "GameTooltip" then
        return { SetOwner = function() end, ClearLines = function() end, SetBagItem = function(_, bag, slot) frames.tip = bags[bag * 10 + slot].tip end, SetAction = function(_, button)
                assert(type(button) == "number"); frames.tip = { "Heroic Strike" }; frames.ClientE2ETipTextLeft1 = { GetText = function() return frames.tip[1] end }
            end, SetInventoryItem = function(_, u, slot) assert(u == "player" and (slot == 1 or slot == 16 or slot == 17 or slot == 18 or slot == 7)) end,
            NumLines = function() return #frames.tip end }
    end
    return { RegisterEvent = function() end,
        SetAttribute = function(_, key, value) if key == "macrotext" then macros[name] = value end end,
        GetAttribute = function() return macros[name] end,
        SetScript = function(_, s, fn) if s == "OnEvent" then onEvent = fn else onUpdate = fn end end }
end
local function tick(n) for _ = 1, n or 1 do now = now + 0.1; onUpdate(nil, 0.1) end end
local function log(kind, from, to, ...)
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, kind, from == unit.player.name and "P" or "E", from, 0,
        to == unit.player.name and "P" or "E", to, 0, ...)
end
local function has(text)
    for _, l in ipairs(ClientE2EResult.lines) do if l:find(text, 1, true) then return true end end
end
local function run(plan, previous)
    now, color, combat, logouts, shots, final, format = 100, 0.4, true, 0, 0, 0, "jpg"
    unit = { player = blank() }
    range, macros, items, cooldown, position, bartext = {}, {}, {}, 0, { 0.5, 0.5 }, nil
    onEvent, onUpdate, bound, ClientE2EResult = nil, nil, {}, previous
    ClientE2EPlan, started = plan, false
    forms, shown = {}, {}
    worn, usable, plates, enemycast, close, book, named = { debuff = {}, buff = {}, armor = 0 }, {}, {}, nil, nil, {}, false
    form, poison = { number = 1, shown = 1 }, nil
    sheet = { mode = 1, dodge = 5.04, low = 331.6, high = 477.2, strength = 120 }
    buttons, bags, mine = {}, {}, nil
    talents, loot, gems = { free = 61, 0, 0 }, {}, {}
    dungeon, clock = nil, 7200
    mapped = GetRealZoneText()
    local window = { bar = 0 }
    local button = { IsVisible = function() end }
    frames = { window = window, tip = {}, StaticPopup1Button1 = button, StaticPopup1Button2 = button, ClientE2ETipTextLeft1 = { GetText = function() return frames.tip[1] end },
        ClientE2ETipTextLeft2 = { GetText = function() return frames.tip[2] end }, TargetFrame = { IsVisible = function() return window.shown end }, TargetName = { GetText = function() return window.name end },
        TargetFrameHealthBar = { GetValue = function() return window.bar end, GetMinMaxValues = function() return 0, 200 end },
        TargetDeadText = { IsVisible = function() return window.dead end } }
    handler = function(message) table.insert(shown, message); return message end
    ClientE2E = nil
    dofile("ClientE2E/ClientE2E.lua")
    dofile("ClientE2E/Windows.lua")
    started = true
    if plan then
        unit.player.name = plan.character
        onEvent(nil, "PLAYER_ENTERING_WORLD")
    end
end
local function plan(steps, watch, spell)
    return { run = "r1", character = "Execute", seconds = 400, spell = spell, watch = watch or {},
        helpers = { F9 = "/targetenemy", F7 = "/startattack" }, steps = steps }
end
local function target(name, health) unit.target = blank(); unit.target.name, unit.target.health = name, health or 100 end

run(nil)
assert(not onEvent and not ClientE2EResult, "idle without a plan")

-- 2.1: a whole fight.
local fight = {
    { name = "select", cond = "target", unit = "Dummy", full = 90, range = 4, seconds = 30, clear = "F9", setup = "no whole dummy" },
    { name = "swing", cond = "damaged", seconds = 15, setup = "no swing landed" },
    { name = "button lit", cond = "lit", button = 4, seconds = 300 }, { name = "hits", cond = "hits", count = 2, seconds = 60 } }
local function start() run(plan(fight, { lit = 4, stayDamaged = true }, "Execute")) end
local function execute(kind, ...) log(kind, "Execute", "Dummy", 20647, "Execute", 1, ...) end
start(); combat = false
assert(ClientE2EResult.run == "r1" and bound.F9 == "ClientE2EF9" and bound.F7 == "ClientE2EF7")
target("Guard"); range[4] = 1; tick(3)
target("Dummy"); range[4] = 0; tick(3)
target("Dummy", 40); range[4] = 1; tick(3)
assert(macros.ClientE2EF9 == "/targetenemy" and not has("target|"), "another enemy, out of range, damaged")
target("Dummy"); tick(20)
assert(macros.ClientE2EF9 == "" and macros.ClientE2EF7 == "/startattack" and has("target|health=100") and shots == 1)
combat = true
execute("SPELL_CAST_FAILED", "You can't do that yet")
assert(has("combat|SPELL_CAST_FAILED You can't do that yet"))
unit.target.health = 60; tick(20)
assert(has("met|swing") and has("health=60;rage=60;lit=0") and shots == 2)
unit.target.health, color = 19, 1; tick(20)
assert(has("met|button lit") and shots == 3)
unit.player.power = 0; execute("SPELL_DAMAGE", 260, 1, 0, 0, 0, nil); tick(8)
assert(has("hit|health=19;rage=60;damage=260;after=0;crit=0"))
unit.player.power = 20; tick(12); unit.player.power = 0; execute("SPELL_DAMAGE", 280, 1, 0, 0, 0, 1); tick(20)
assert(has("hit|health=19;rage=20;damage=280;after=0;crit=1"), "rage before the second hit, and the critical flag")
assert(has("done|hits=2") and shots == 4)
unit.target.health = 100; tick(130)
assert(logouts == 0 and shots == 4 and final == 1 and not has("setup|"), "no logout in combat; a reset after the end is normal")
combat = false; tick(2)
assert(logouts == 1)
tick(150); assert(logouts == 1, "the countdown is left alone")

-- Setup problems end the run, with a reason. The pictures of steps that were not reached stay away.
local function ends(reason, reached)
    assert(has("setup|" .. reason), reason)
    tick(40)
    assert(shots == reached and final == 1 and has("done|"), "pictures " .. shots)
end
local function selected() target("Dummy"); range[4] = 1; tick(3) end
start(); tick(310); ends("no whole dummy", 0)
start(); selected(); tick(160); ends("no swing landed", 1)
start(); selected(); unit.target.health = 60; tick(5); unit.target.health = 100; tick(2)
ends("dummy back at full health during the fight", 2)
start(); unit.player.dead = true; tick(2); ends("the character died", 0)

-- What players say: word for word, from the right one, in the right way.
do
    local function fire(...) onEvent(nil, ...) end
    local hello = { name = "hello", cond = "talk", say = "say", from = "Orcspeaker", text = "Well met. How are you?", seconds = 9 }
    run(plan({ hello, { name = "group", cond = "member", unit = "Orcspeaker", seconds = 9 } }, { talk = true, member = true })); tick(1)
    fire("CHAT_MSG_SAY", "Well met. How are", "Orcspeaker", "Orcish"); fire("CHAT_MSG_YELL", hello.text, "Orcspeaker", "Orcish")
    fire("CHAT_MSG_SAY", hello.text, "Commoner", "Common"); tick(1); assert(not has("met|hello"))
    fire("CHAT_MSG_SAY", hello.text, "Orcspeaker", "Orcish"); tick(1)
    assert(has("met|hello") and has("talk|kind=say;from=Orcspeaker;language=Orcish;text=Well met. How are you?"))
    fire("PARTY_INVITE_REQUEST", "Commoner"); assert(has("talk|kind=invite;from=Commoner"))
    function GetSummonConfirmSummoner() return "Ritualist" end
    function GetSummonConfirmAreaName() return "Theramore Isle" end
    local asked = { name = "asked", cond = "talk", say = "summon", from = "Ritualist", seconds = 9 }
    run(plan({ asked }, {})); tick(1); fire("CONFIRM_SUMMON"); tick(1); assert(not has("met|asked") and not has("talk|"))
    run(plan({ asked }, { talk = true })); tick(1); assert(not has("met|asked"))
    fire("CONFIRM_SUMMON"); tick(1); assert(has("met|asked") and has("talk|kind=summon;from=Ritualist;text=Theramore Isle"))
end

-- A raid: who is in which group, its chat, a warning and a ready check.
do
    local function fire(...) onEvent(nil, ...) end
    local members = { { "Raidlead", 1 }, { "Commoner", 1 } }
    function GetNumRaidMembers() return #members end
    function GetRaidRosterInfo(i) if members[i] then return members[i][1], 0, members[i][2] end end
    local answers = { raid1 = "ready", raid2 = "waiting" }
    function GetReadyCheckStatus(u) return answers[u] end
    local words = { name = "words", cond = "talk", say = "raid", from = "Raidlead", text = "Go.", seconds = 9 }
    run(plan({ { name = "in", cond = "raid", unit = "Commoner", group = 1, seconds = 9 }, { name = "moved", cond = "raid", unit = "Commoner", group = 2, seconds = 9 }, words,
        { name = "asked", cond = "talk", say = "readycheck", from = "Raidlead", seconds = 9 }, { name = "ready", cond = "talk", say = "ready", from = "Commoner", seconds = 9 } }, { talk = true, raid = true }))
    tick(2); assert(has("met|in") and has("raid|names=Commoner=1/Raidlead=1") and not has("met|moved"))
    members[2][2] = 2; tick(2); assert(has("met|moved") and has("raid|names=Commoner=2/Raidlead=1"))
    fire("CHAT_MSG_RAID_LEADER", "Stop.", "Raidlead", ""); tick(1); assert(not has("met|words"))
    fire("CHAT_MSG_RAID_WARNING", "Go.", "Raidlead", ""); tick(1); assert(has("met|words") and has("talk|kind=raid_warning;from=Raidlead;"))
    fire("READY_CHECK", "Raidlead", 30); tick(1); assert(has("met|asked") and not has("met|ready"))
    fire("READY_CHECK_CONFIRM"); tick(1); assert(has("talk|kind=ready;from=Raidlead;text=1") and not has("met|ready"))
    answers.raid2 = "notready"; fire("READY_CHECK_CONFIRM"); tick(1); assert(has("met|ready") and has("talk|kind=ready;from=Commoner;text=0"))
    members = {}
end

-- The buffs of the target with its name, and an enemy that strikes the companion.
do
    local kept, buffs = unit.target, worn.buff.target
    run(plan({ { name = "foul", cond = "foul", by = "Kobold", seconds = 9 } }, { targetBuffs = true, log = true, ally = "Raidtank" })); unit.target = blank(); unit.target.name = "Raidtank"; worn.buff.target = { "Devotion Aura" }; tick(2)
    assert(has("targetbuffs|of=Raidtank;names=Devotion Aura") and not has("met|foul"))
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SWING_DAMAGE", "K", "Kobold", 0, "R", "Raidtank", 0, 5, 1, 0, 0, 0, nil, nil, nil); tick(2); assert(has("met|foul"))
    unit.target, worn.buff.target = kept, buffs
end

-- A pet of the own, and not the companion that the client calls the pet.
do
    local kept = unit.pet
    run(plan({ { name = "tame", cond = "petother", unit = "Outfitter", seconds = 9 } }, { portrait = true })); unit.pet = nil; tick(1); assert(not has("met|tame"))
    unit.pet = blank(); unit.pet.name = "Outfitter"; tick(1); assert(not has("met|tame"))
    unit.pet.name = "Cat"; tick(2); assert(has("met|tame") and has("name=Cat;drawn=0;bar=") and has("alpha=50"))
    unit.pet = kept
end

-- 6.541: a key that is tied to the button of an add-on, without a macro.
do
    local p = plan({ { name = "load", cond = "wait", wait = 1, seconds = 3 } })
    p.helpers = { F3 = "click:CompanionPartyBarTarget1 RightButton", F7 = "/startattack" }
    run(p); assert(bound.F3 == "CompanionPartyBarTarget1" and pressed.F3 == "RightButton")
    assert(bound.F7 == "ClientE2EF7" and pressed.F7 == "LeftButton")
end

-- 6.540: the open menu of a companion.
do
    local open, plain = true, getglobal
    local function line(text, on)
        return { IsShown = function() return true end, GetText = function() return text end }, { IsShown = function() return on end }
    end
    local parts = {}
    parts.DropDownList1Button1, parts.DropDownList1Button1Check = line("Follow", nil)
    parts.DropDownList1Button2, parts.DropDownList1Button2Check = line("Stay", 1)
    parts.DropDownList1Button3, parts.DropDownList1Button3Check = line("Defensive", 1)
    parts.DropDownList1Button4 = { IsShown = function() end }
    DropDownList1 = { IsVisible = function() return open end }
    function getglobal(name) if string.find(name, "^DropDown") then return parts[name] end return plain(name) end
    run(plan({ { name = "look", cond = "wait", wait = 9, seconds = 19 } }, { menu = true }))
    tick(1); assert(has("menu|on=Stay/Defensive")); open = false; tick(1); assert(has("menu|closed"))
    getglobal, DropDownList1 = plain, nil
end

-- The empty places in the bags.
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 9 } }, { room = true })); bags = {}; tick(1)
do
    local places = 0
    for bag = 0, 4 do places = places + GetContainerNumSlots(bag) end
    assert(has("room|free=" .. places))
    bags = { [1] = { 30, 0 }, [12] = { 7, 0 } }; tick(1); assert(has("room|free=" .. places - 2))
end

-- What a character has goes along to the next run; the order in the bags does not matter.
dressed = 12
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 9 } }, { kept = true }))
position, bags, items[7], items[30] = { 0.5, 0.25 }, { [1] = { 30, 0 }, [12] = { 7, 0 } }, 2, 1; tick(3)
assert(has("kept|all=50000/25000/250/12,30x1,7x2"))
do
    local before = ClientE2EResult
    run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 9 } }, { kept = true, previous = true }), before); tick(2)
    assert(has("kept=50000/25000/250/12,30x1,7x2"))
end
-- Everything below asks for three places only.
dressed = nil

-- A test about a death goes on after it, tells what the window offers, and follows the ghost.
do
    local shown = { "Release Spirit", "Use Soulstone" }
    run(plan({ { name = "dies", cond = "dead", seconds = 9 }, { name = "ghost", cond = "ghost", seconds = 9 }, { name = "up", cond = "alive", seconds = 9 } }, { life = true }))
    for i = 1, 2 do frames["StaticPopup1Button" .. i] = { IsVisible = function() return shown[i] end, GetText = function() return shown[i] end } end
    unit.player.health = 50; tick(2); assert(has("life|state=alive;health=50;mana=60") and has("popup|one=none;two=none") and has("falling|on=0"))
    unit.player.health, unit.player.dead = 0, true; tick(2)
    assert(has("met|dies") and has("life|state=dead;health=0") and has("popup|one=Release Spirit;two=Use Soulstone") and not has("setup|"))
    shown[2] = nil; tick(2); assert(has("popup|one=Release Spirit;two=none"))
    unit.player.dead, unit.player.ghost, unit.player.health, airborne = false, true, 1, 1; tick(2)
    assert(has("met|ghost") and has("life|state=ghost;health=1") and has("falling|on=1"))
    unit.player.ghost, airborne = false, nil; tick(2); assert(has("met|up") and has("done|"))
end

-- A step of the test itself that never comes is no setup problem: the evaluation judges the record.
run(plan({ { name = "charge", cond = "cast", spell = "Charge", seconds = 5 } }, { cast = true })); tick(60)
assert(has("timeout|charge") and has("done|") and not has("setup|"))

-- 2.4: position, melee range, the lethal blow and the quiet time.
run(plan({ { name = "charge", cond = "log", kind = "SWING_", by = "by=Execute", seconds = 15 },
    { name = "lethal", cond = "full", low = 15, seconds = 200 }, { name = "hurt", cond = "damaged", seconds = 20, setup = "x" },
    { name = "quiet", cond = "full", low = 98, seconds = 25 } },
    { position = true, melee = 4, enemy = "Dummy", log = true, cast = true }))
target("Dummy"); tick()
onEvent(nil, "UNIT_SPELLCAST_SUCCEEDED", "player", "Charge", "Rank 3")
onEvent(nil, "UNIT_SPELLCAST_SUCCEEDED", "target", "Bite")
for i = 1, 4 do position[2] = 0.5 - i * 0.001; tick() end
range[4] = 1; tick()
assert(has("cast|succeeded;spell=Charge") and not has("Bite") and has("position|x=500000;y=498000") and has("melee|near=1"))
-- 6.433: after the Hearthstone the map is that of the new zone.
dungeon = "Elwynn Forest"; tick(); assert(not has("position|x=0;y=0"), "the map of the old zone"); dungeon = nil; tick()
log("SWING_MISSED", "Guard", "Rat", "MISS"); tick()
assert(not has("met|charge"), "somebody else")
log("SWING_DAMAGE", "Execute", "Dummy", 700, 1, 0, 0, 0, 1); tick()
assert(has("log|SWING_DAMAGE;spell=Attack;by=Execute;to=Dummy;amount=700;crit=1") and has("met|charge"))
unit.target.health = 50; tick(2); unit.target.health = 100; tick(2)
assert(not has("met|lethal"), "was never low")
unit.target.health = 5; tick(2); unit.target.health = 100; tick(2)
assert(has("met|lethal"))
tick(5); assert(not has("met|hurt"))
unit.target.health = 93; tick(2); assert(has("met|hurt") and not has("met|quiet"))
tick(100); unit.target.health = 100; tick(); assert(has("met|quiet") and has("enemy|health=93;dead=0"))

-- 2.5: items and chat.
run(plan({ { name = "bags", cond = "bags", none = 2, item = 1, atLeast = 3, seconds = 3, setup = "bags" },
    { name = "stone", cond = "made", item = 2, seconds = 9 }, { name = "before", cond = "chat", text = "1. You ", seconds = 9 },
    { name = "after", cond = "chat", text = "1. You ", seconds = 9 }, { name = "still", cond = "wait", wait = 2, seconds = 5 } },
    { items = { used = 1, made = 2 }, chat = true }))
items[1] = 10; tick(2); assert(has("met|bags") and has("items|used=10;made=0"))
items[1], items[2] = 9, 1; tick(2); assert(has("met|stone") and has("items|used=9;made=1"))
onEvent(nil, "CHAT_MSG_SYSTEM", '1. You "1201" (100%)'); tick(2)
assert(has("chat|1. You 1201 (100%)") and has("met|before") and not has("met|after"), "one answer counts once; quotes are dropped")
onEvent(nil, "CHAT_MSG_SYSTEM", "1. You 601 (100%)"); tick(2); assert(has("met|after") and not has("met|still"))
tick(25); assert(has("met|still"))
run(plan({ { name = "bags", cond = "bags", none = 2, item = 1, atLeast = 3, seconds = 3, setup = "bags" } }))
items[1], items[2] = 9, 1; tick(40); assert(has("setup|bags"), "items of an earlier run")

-- An enemy that cannot die: 1 health of 3300 is not dead, and not "no target".
local servant = { { name = "select", cond = "target", unit = "Servant", full = 0, seconds = 9, setup = "no enemy" } }
run(plan(servant, { enemy = "Servant" }))
target("Servant", 1); unit.target.max = 3300; tick(2)
assert(has("met|select") and has("enemy|health=1;dead=0"), "1 health")
run(plan(servant, { enemy = "Servant" }))
target("Servant", 0); unit.target.dead = true; tick(2)
assert(not has("met|select"), "a corpse is no enemy")
run(plan({ { name = "hurt", cond = "hurt", who = "player", button = 2, seconds = 9 } }))
unit.player.health, unit.player.max = 1, 9000; tick(2); assert(has("met|hurt"))

-- A dummy that should have died is whole at once; that is no reset. After a smaller blow it is.
for _, blow in ipairs({ { 2710, true }, { 1200, false } }) do
    run(plan(fight, { lit = 4, stayDamaged = true, health = 10000 }, "Execute"))
    selected(); unit.target.health = 60; tick(5); unit.target.health, color = 19, 1; tick(20)
    unit.player.power = 0; execute("SPELL_DAMAGE", blow[1], 1, 0, 0, 0, nil); unit.target.health = 100; tick(10)
    assert(has("damage=" .. blow[1]) == blow[2] or not blow[2])
    assert((has("setup|dummy back at full health during the fight") or false) ~= blow[2], blow[1])
end
-- The same for an ordinary swing, also when the bar is full before the log line comes.
for _, blow in ipairs({ { 640, true }, { 100, false } }) do
    run(plan(fight, { lit = 4, stayDamaged = true, health = 10000 }, "Execute"))
    selected(); unit.target.health = 60; tick(5); unit.target.health = 3; tick(3); unit.target.health = 100
    log("SWING_DAMAGE", unit.player.name, "Dummy", blow[1], 0, 1); tick(10)
    assert(has("swing|health=3;damage=" .. blow[1]))
    assert((has("setup|dummy back at full health during the fight") or false) ~= blow[2], blow[1])
end

-- Lua errors: recorded once, and still shown to the player. Also one from before the character is in the world.
run(plan(servant, {}))
handler("Interface\\FrameXML\\UIParent.lua:1571: attempt to index a nil value"); handler("Interface\\FrameXML\\UIParent.lua:1571: attempt to index a nil value")
assert(#shown == 2 and has("lua|Interface/FrameXML/UIParent.lua:1571: attempt to index a nil value"))
local errors = 0
for _, l in ipairs(ClientE2EResult.lines) do if l:find("|lua|", 1, true) then errors = errors + 1 end end
assert(errors == 1, "once")

-- Auras and stances on the bar.
run(plan(servant, { forms = true }))
forms = { "Devotion Aura", "Devotion Aura", "Retribution Aura" }; tick()
assert(has("forms|count=3;names=Devotion Aura/Devotion Aura/Retribution Aura"))
run(plan({ { name = "recover", cond = "healthy", who = "player", full = 90, seconds = 9 } }))
unit.player.health = 40; tick(2); assert(not has("met|recover")); unit.player.health = 95; tick(2); assert(has("met|recover"))

-- 2.6: refusal, heal, cooldown and who the enemy hits.
run(plan({ { name = "refused", cond = "error", text = "Invalid target", seconds = 9 },
    { name = "hurt", cond = "hurt", who = "player", button = 2, seconds = 9 },
    { name = "heal", cond = "log", kind = "SPELL_HEAL", spell = "Holy Shock", by = "to=Execute", seconds = 9 },
    { name = "turn", cond = "unit", who = "targettargettarget", unit = "Execute", seconds = 9 } }, { own = true, log = true, aggro = true }))
onEvent(nil, "UI_ERROR_MESSAGE", "Out of range."); tick(2); assert(not has("met|refused") and has("choose|0"))
choosing = 1; tick(); choosing = nil; assert(has("choose|1"), "the hand")
onEvent(nil, "UI_ERROR_MESSAGE", "Invalid target"); tick(2); assert(has("met|refused"))
unit.player.health, cooldown = 90, 95; tick(2); assert(not has("met|hurt"), "still on cooldown")
cooldown = 0; tick(2); assert(has("met|hurt") and has("own|health=90") and has("aggro|on=nil"))
log("SPELL_HEAL", "Execute", "Execute", 33074, "Holy Shock", 2, 950, 1); tick()
assert(has("log|SPELL_HEAL;spell=Holy Shock;by=Execute;to=Execute;amount=950;crit=1") and has("met|heal"))
unit.targettargettarget = blank(); unit.targettargettarget.name = "Execute"; tick()
assert(has("aggro|on=Execute") and has("met|turn"))

-- 2.11: a kick counts only during a cast.
local function healer()
    run(plan({ { name = "cast", cond = "kicked", seconds = 100 }, { name = "watch", cond = "wait", wait = 3.5, seconds = 6 } },
        { bar = true, log = true, cast = true, kick = "Snap Kick" }))
end
local function kick() log("SPELL_AURA_APPLIED", "Bandit", "Execute", 8646, "Snap Kick", 1, "DEBUFF") end
local function cast(event) onEvent(nil, "UNIT_SPELLCAST_" .. event, "player", "Holy Light", "Rank 1") end
healer()
kick(); tick(); assert(has("kick|casting=0") and not has("met|cast"), "not casting")
cast("START"); bartext = "Holy Light"; tick(25); cast("SUCCEEDED"); cast("STOP"); bartext = nil; tick(10)
kick(); tick(); assert(not has("met|cast"), "between two casts")
cast("START"); tick(5); cast("SUCCEEDED"); cast("STOP"); tick(3)
kick(); tick(); assert(not has("met|cast"), "just after a cast that was finished")
cast("START"); bartext = "Holy Light"; tick(5); cast("FAILED"); kick(); cast("INTERRUPTED"); bartext = "Interrupted"; tick(2)
assert(has("kick|casting=1") and has("bar|Interrupted") and has("met|cast"), "a refused second press does not end the cast")
healer()
cast("START"); tick(5); cast("INTERRUPTED"); kick(); tick()
assert(has("met|cast"), "the bar may stop just before the kick is logged")

-- Step 6: steering by the nameplate of the target. Others of the same name are dimmed; no plate means not in view.
run(plan({ { name = "view", cond = "view", seconds = 9 }, { name = "turn", cond = "ahead", seconds = 9 },
    { name = "near", cond = "near", seconds = 9 }, { name = "melee", cond = "reach", range = 2, seconds = 9 } }, { plates = true, near = true }))
target("Bear"); tick(2); assert(named and not has("met|view"))
plates = { plate("Bear", 500, 0.5), plate("Boar", 500, 1) }; tick(2); assert(not has("met|view"), "another bear, another name")
plates[3] = plate("Bear", 900, 1); tick(2); assert(has("met|view") and not has("met|turn"), "at the edge of the view")
plates[3] = plate("Bear", 450, 1); tick(2); assert(has("met|turn") and not has("met|near") and has("near|ten=0"))
close = 1; tick(2); assert(has("met|near") and has("near|ten=1") and not has("met|melee")); range[2] = 1; tick(2); assert(has("met|melee"))

-- 6.3 and 6.4: a dodge of the enemy, a dodge or partial block of the player, and the button.
run(plan({ { name = "dodge", cond = "log", kind = "SWING_MISSED", by = "by=Execute", how = "how=DODGE", seconds = 9 },
    { name = "avoid", cond = "avoided", seconds = 9 }, { name = "block", cond = "avoided", seconds = 9 },
    { name = "dark", cond = "dark", button = 3, seconds = 9 }, { name = "stance", cond = "stance", form = 2, seconds = 9 } }, { log = true, button = 3 }))
target("Bandit"); usable = { nil, 1 }; tick(2); assert(has("button|usable=0;power=1;lit=0"))
log("SWING_MISSED", "Execute", "Bandit", "MISS"); tick(2); assert(not has("met|dodge"))
log("SWING_MISSED", "Execute", "Bandit", "DODGE"); tick(2); assert(has("to=Bandit;how=DODGE") and has("met|dodge") and not has("met|avoid"), "not the player")
log("SWING_DAMAGE", "Bandit", "Execute", 9, 1, 0, 0, 0, nil); log("SWING_MISSED", "Bandit", "Execute", "MISS"); tick(2); assert(not has("met|avoid"))
usable, color = { 1, nil }, 1
log("SWING_MISSED", "Bandit", "Execute", "PARRY"); tick(2); assert(has("met|avoid") and not has("met|block") and has("button|usable=1;power=0;lit=1"))
log("SWING_DAMAGE", "Bandit", "Execute", 5, 1, 0, 4, 0, nil); tick(2); assert(has("amount=5;crit=0;blocked=4") and has("met|block") and not has("met|dark"))
color = 0.4; tick(2); assert(has("met|dark") and not has("met|stance")); form.number = 2; tick(2)
assert(not has("met|stance"), "the server says so, the button does not"); form.shown = 2; tick(2); assert(has("met|stance"))

-- 6.18, 6.19 and 6.28: a debuff comes and goes, on the target and on the player.
run(plan({ { name = "stun", cond = "debuff", who = "target", spell = "Hammer of Justice", seconds = 9 },
    { name = "free", cond = "clean", who = "target", spell = "Hammer of Justice", seconds = 9 },
    { name = "frost", cond = "debuff", who = "player", spell = "Frostbolt", seconds = 9 } }, { marks = true, auras = true }))
target("Bear"); worn.debuff.target = { "Judgement" }; worn.buff.player = { "Devotion Aura" }; tick(2)
assert(has("marks|names=Judgement") and has("buffs|names=Devotion Aura") and has("debuffs|names=") and not has("met|stun"))
worn.debuff.target = { "Judgement", "Hammer of Justice" }; tick(2); assert(has("met|stun") and has("marks|names=Judgement/Hammer of Justice") and not has("met|free"))
worn.debuff.target = {}; tick(2); assert(has("met|free")); worn.debuff.player = { "Frostbolt" }; tick(2); assert(has("met|frost") and has("debuffs|names=Frostbolt"))

-- 6.29: armor per application.
run(plan({ { name = "aura", cond = "buff", who = "player", spell = "Devotion Aura", seconds = 9 } }, { armor = "Sunder Armor" }))
worn.armor = 220; tick(2); assert(has("armor|now=220;stacks=0") and not has("met|aura"))
worn.buff.player = { "Devotion Aura" }; worn.debuff.player, worn.count, worn.armor = { "Sunder Armor" }, 0, 130; tick(2)
assert(has("met|aura") and has("armor|now=130;stacks=1")); worn.count, worn.armor = 2, 40; tick(2); assert(has("armor|now=40;stacks=2"))

-- 6.29: the number of applications; one that does not stack has count 0.
run(plan({ { name = "two", cond = "stacks", spell = "Sunder Armor", count = 2, seconds = 9 } }))
worn.debuff.player, worn.count = { "Frostbolt", "Sunder Armor" }, 0; tick(2); assert(not has("met|two")); worn.count = 2; tick(2); assert(has("met|two"))

-- 6.39: the highlighted stance, and what the record of the login before says.
run(plan({ { name = "stance", cond = "stance", form = 2, seconds = 9 } }, { stance = true, previous = true }))
forms = { "Battle Stance", "Defensive Stance" }; tick(2); assert(has("stance|form=1;active=Battle Stance") and not has("met|stance") and not has("previous|"))
form = { number = 2, shown = 2 }; tick(2); assert(has("met|stance"))
assert(ClientE2EResult.stance == "Defensive Stance" and ClientE2EResult.character == ClientE2EPlan.character)
form = { number = 0 }; tick(2); assert(has("stance|form=0;active=") and ClientE2EResult.stance == "")
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 9 } }, { previous = true }), { character = "Bulwark", stance = "Defensive Stance", killed = "Bandit" })
assert(has("previous|character=Bulwark;active=Defensive Stance;killed=Bandit"))

-- 6.5 and 6.7: a death, an enemy that is low and one that ran. 6.33 and 6.2: health that is missing, a poisoned weapon.
run(plan({ { name = "low", cond = "low", at = 15, seconds = 9 }, { name = "runs", cond = "apart", seconds = 9 }, { name = "dies", cond = "death", unit = "Bandit", seconds = 9 },
    { name = "hurt", cond = "missing", health = 30, seconds = 9 }, { name = "poison", cond = "poisoned", seconds = 9 } }, { deaths = true, near = true }))
target("Bandit"); close = 1; tick(2); assert(not has("met|low")); unit.target.health = 14; tick(2); assert(has("met|low") and not has("met|runs"))
close = nil; tick(2); assert(has("met|runs") and not has("met|dies"))
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "E", "Boar", 0); tick(2); assert(has("death|Boar") and not has("met|dies"))
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "E", "Bandit", 0); tick(2)
assert(has("met|dies") and ClientE2EResult.killed == "Bandit" and not has("met|hurt"))
unit.player.health = 65; tick(2); assert(has("met|hurt") and not has("met|poison")); poison = 1; tick(2); assert(has("met|poison"))
-- Run 20261225-135823 of 6.69 began with 320 of 3723 health, the wounds of the run before.
run(plan({ { name = "rested", cond = "whole", at = 95, seconds = 9 } }))
unit.player.health = 65; tick(2); assert(not has("met|rested")); unit.player.health = 100; tick(2); assert(has("met|rested"))

-- 6.25: a cast bar of the target, with enough time left to press a key.
run(plan({ { name = "cast", cond = "casting", spell = "Frostbolt", left = 1.6, seconds = 9 } }, { enemyCast = true }))
target("Wizard"); tick(2); assert(has("enemycast|spell=none;bar=0"))
enemycast = { "Frostbolt", now + 1 }; tick(2); assert(has("enemycast|spell=Frostbolt;bar=1") and not has("met|cast"), "almost done")
enemycast = { "Frostbolt", now + 3 }; tick(2); assert(has("met|cast"))
-- Run 20261224-140507 of 6.16: the pictures of the steps before were still on their way, so the key came when the cast was over.
run(plan({ { name = "one", cond = "wait", wait = 0, seconds = 9 }, { name = "two", cond = "wait", wait = 0, seconds = 9 },
    { name = "cast", cond = "casting", spell = "Frostbolt", left = 1.4, seconds = 20 } }, { enemyCast = true }))
target("Wizard"); enemycast = { "Frostbolt", now + 3 }; tick(5); assert(has("met|two") and not has("met|cast"), "a picture is due")
tick(45); enemycast = { "Frostbolt", now + 3 }; tick(2); assert(has("met|cast") and shots == 3, "the picture comes at once")
enemycast = nil

-- 6.26: Pummel has no aura, only damage. A refusal in the global cooldown does not count.
run(plan({ { name = "kicked", cond = "kicked", seconds = 9 }, { name = "refused", cond = "refused", text = "not ready yet", later = 1.6, seconds = 9 },
    { name = "frost", cond = "started", spell = "Frostbolt", seconds = 9 } },
    { log = true, cast = true, kick = "Pummel", kickBy = "SPELL_DAMAGE", cooldowns = { 1, 2 }, school = { "Fireball", "Scorch" } }))
target("Knuckleduster"); book = { { "Fireball", 0 }, { "Frostbolt", 0 }, { "Scorch", 1.5 } }; tick(2)
assert(has("cooldown1|tenths=0") and has("school|waiting=;idle=Fireball/Scorch"), "the global cooldown is no waiting")
-- 6.121: the button of Stealth is dark while it lasts, but its cooldown runs only from the end.
buttons[2] = 10; held[2] = true; tick(2); assert(not has("cooldown2|tenths=100"), "it waits for the end of Stealth")
held[2] = nil; tick(2); assert(has("cooldown2|tenths=100")); buttons[2] = nil
onEvent(nil, "UNIT_SPELLCAST_START", "player", "Fireball", "Rank 1"); tick(5)
log("SPELL_DAMAGE", "Knuckleduster", "Execute", 12555, "Pummel", 1, 15, 1, 0, 0, 0, nil); book[1][2], book[3][2] = 5, 5; tick(2)
assert(has("kick|casting=1") and has("met|kicked") and has("school|waiting=Fireball/Scorch;idle="))
onEvent(nil, "UI_ERROR_MESSAGE", "Spell is not ready yet."); tick(10); assert(not has("met|refused"), "too early")
tick(8); onEvent(nil, "UI_ERROR_MESSAGE", "Spell is not ready yet."); tick(2); assert(has("met|refused") and not has("met|frost"))
onEvent(nil, "UNIT_SPELLCAST_START", "player", "Frostbolt", "Rank 1"); tick(2); assert(has("met|frost"))

-- 6.46: every enemy of that name counts once, and only when it strikes at the player.
run(plan({ { name = "come", cond = "foes", count = 2, seconds = 9 } }, { foes = "Defias Bodyguard", combat = true, who = true }))
local function strike(guid, name, to) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SWING_MISSED", guid, name, 0, to, "x", 0, "MISS") end
combat = false; tick(); assert(has("combat|on=0") and has("who|name=none")); combat = true; target("Defias Dockmaster"); tick()
assert(has("combat|on=1") and has("who|name=Defias Dockmaster"))
strike("A", "Defias Bodyguard", "P"); strike("A", "Defias Bodyguard", "P"); strike("B", "Defias Bodyguard", "Q"); strike("C", "Defias Dockmaster", "P"); tick(2)
assert(has("foe|n=1;guid=A") and not has("foe|n=2") and not has("met|come")); strike("B", "Defias Bodyguard", "P"); tick(2); assert(has("foe|n=2;guid=B") and has("met|come"))

-- 6.532: every kind of kobold counts, and nothing else.
run(plan({ { name = "kobolds", cond = "death", family = "Kobold", count = 2, seconds = 9 } }, { deaths = true }))
for _, who in ipairs({ "Kobold Vermin", "Timber Wolf" }) do onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "E", who, 0) end
tick(2); assert(not has("met|kobolds"))
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "E", "Kobold Worker", 0); tick(2); assert(has("met|kobolds"))
run(plan({ { name = "workers", cond = "death", unit = "Defias Dockworker", count = 2, seconds = 9 } }, { deaths = true }))
local function dies(name) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "E", name, 0); tick(2) end
dies("Defias Dockworker"); dies("Rabbit"); assert(not has("met|workers")); dies("Defias Dockworker"); assert(has("met|workers"))

-- 7.1: into the dungeon, speech, an enemy that leaves; and what the next login knows of it.
run(plan({ { name = "enter", cond = "inside", seconds = 9 }, { name = "speech", cond = "said", text = "Your moldering", seconds = 9 }, { name = "leaves", cond = "gone", seconds = 9 } },
    { inside = true, who = true, said = "Arugal" }))
tick(2); assert(has("inside|on=0;zone=Silverpine Forest") and not has("met|enter")); dungeon = "Shadowfang Keep"
onEvent(nil, "PLAYER_ENTERING_WORLD"); tick(2); assert(has("inside|on=1;zone=Shadowfang Keep") and has("met|enter"), "the same record goes on")
target("Arugal"); onEvent(nil, "CHAT_MSG_MONSTER_SAY", 'If you will "not"', "Arugal"); onEvent(nil, "CHAT_MSG_MONSTER_SAY", "Hello", "Landen"); tick(2)
assert(has("said|by=Arugal;text=If you will not") and has("said|by=Landen;text=Hello") and not has("met|speech"))
clock = 7500; onEvent(nil, "CHAT_MSG_MONSTER_YELL", "Your moldering remains", "Arugal"); tick(2); assert(has("met|speech") and not has("met|leaves"))
unit.target = nil; tick(2); assert(has("met|leaves") and has("who|name=none") and ClientE2EResult.said == 2 and ClientE2EResult.time == 7500)
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 9 } }, { previous = true }), { character = "Shadowfang", said = 4, time = 7200 - 150 })
assert(has("previous|character=Shadowfang;active=nil;killed=nil;said=4;minutes=2"))

-- 7.10: the spells of the enemy by number, where its plate is, and out of the range of a button. The client logs nothing of a jump.
run(plan({ { name = "port", cond = "far", range = 2, seconds = 9 } }, { caster = "Archmage Arugal", bearing = true }))
local function spell(kind, name, id, text) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, kind, "E", name, 0, nil, nil, 0, id, text, 32) end
target("Archmage Arugal"); plates = { plate("Archmage Arugal", 540, 1) }; tick(2); assert(has("bearing|at=0.0"))
spell("SPELL_CAST_START", "Son of Arugal", 7588, "Void Bolt"); tick(2); assert(not has("caster|"), "somebody else")
spell("SPELL_CAST_START", "Archmage Arugal", 7588, "Void Bolt"); tick(2); assert(has("caster|start;spell=Void Bolt;id=7588"))
assert(not has("met|port"), "the range is unknown"); range[2] = 1; tick(2); assert(not has("met|port"), "near")
plates = {}; range[2] = 0; tick(2); assert(has("met|port") and has("bearing|at=none"))

-- 2.5, 2.7 and 2.8: cooldowns on buttons and in the bags. The global cooldown is none.
run(plan({ { name = "both", cond = "cooling", buttons = { 5, 6 }, seconds = 9 }, { name = "free", cond = "idle", buttons = { 5, 6 }, seconds = 9 },
    { name = "eaten", cond = "consumed", item = 22103, seconds = 9 } }, { stone = 22103 }))
buttons[5], buttons[6] = 180, 1.5; items[22103] = 1; tick(2); assert(not has("met|both") and has("stone|seconds=-1"))
bags[11] = { 22103, 0 }; buttons[6] = 210; tick(2); assert(has("met|both") and not has("met|free") and has("stone|seconds=0"))
bags[11] = { 22103, 120 }; buttons[5] = nil; tick(2); assert(not has("met|free") and has("stone|seconds=120"))
assert(has("stonelist|seconds=0")); items.wait22103 = 120; tick(2); assert(has("stonelist|seconds=120"))
buttons[6] = 1.5; tick(2); assert(has("met|free") and not has("met|eaten")); items[22103] = 0; tick(2); assert(has("met|eaten"))

-- 6.15, 6.30 and 4.2: mana of the enemy, attack power and experience. A buff that ends.
run(plan({ { name = "gnoll", cond = "target", unit = "Riverpaw", starts = "Riverpaw", full = 90, seconds = 9 },
    { name = "gone", cond = "faded", who = "player", spell = "Battle Shout", seconds = 9 } }, { power = true, xp = true, mana = true, enemy = "Riverpaw Runt" }))
unit.player.xp = 12; target("Hogger"); tick(2); assert(not has("met|gnoll") and not has("mana|") and has("power|attack=100") and has("xp|now=12;max=1000;level=4"))
worn.buff.player = { "Battle Shout" }; unit.player.attack = 305; target("Riverpaw Runt"); unit.target.manaMax, unit.target.power = 200, 50; tick(2)
assert(has("met|gnoll") and has("mana|percent=25") and has("power|attack=405") and not has("met|gone"))
worn.buff.player = {}; tick(2); assert(has("met|gone"))

-- 6.17: an enemy heals another enemy. 6.49: what a shield takes.
run(plan({ { name = "heal", cond = "heal", to = "to=Enforcer", seconds = 9 } }, { healer = "Mystic", log = true }))
log("SPELL_HEAL", "Shaman", "Enforcer", 547, "Healing Wave", 8, 130, nil); log("SPELL_HEAL", "Mystic", "Mystic", 547, "Healing Wave", 8, 131, nil); tick(2)
assert(has("heal|spell=Healing Wave;to=Mystic;amount=131") and not has("to=Enforcer") and not has("met|heal"))
log("SPELL_HEAL", "Mystic", "Enforcer", 547, "Healing Wave", 8, 132, nil); tick(2); assert(has("met|heal") and not has("log|SPELL_HEAL"))
log("SWING_DAMAGE", "Logger", unit.player.name, 22, 1, 0, 0, 10, nil); assert(has("to=Execute;amount=22;crit=0;absorbed=10"))

-- 6.12: the icon in the portrait. 4.1: an arrow. 4.3: the health of an enemy of which only the start of the name is known.
run(plan({ { name = "shot", cond = "log", kind = "RANGE_DAMAGE", by = "by=Execute", seconds = 9 } }, { icon = true, log = true, starts = "Riverpaw" }))
swords = nil; target("Hogger"); tick(2); assert(has("icon|on=0") and not has("enemy|"))
swords = 1; target("Riverpaw Runt"); tick(2); assert(has("icon|on=1") and has("enemy|health=100") and not has("met|shot"))
log("RANGE_DAMAGE", unit.player.name, "Riverpaw Runt", 75, "Auto Shot", 1, 9, 1, 0, 0, 0, nil); tick(2)
assert(has("log|RANGE_DAMAGE;spell=Auto Shot;by=Execute;to=Riverpaw Runt;amount=9;crit=0") and has("met|shot"))

-- 6.61: what is in the ammo slot. An arrow that misses.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 19 } }, { ammo = true, log = true }))
tick(2); assert(has("ammo|item=none;count=0")); items.ammo, items["2512"] = "2512", 200; tick(2); assert(has("ammo|item=2512;count=200"))
log("RANGE_MISSED", unit.player.name, "Boar", 75, "Auto Shot", 1, "MISS"); assert(has("log|RANGE_MISSED;spell=Auto Shot;by=Execute;to=Boar;how=MISS"))

-- 6.62 to 6.68: which of six enemies with one name was hit, and damage over time. Not in the record of other tests.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 19 } }, { log = true }))
log("SPELL_PERIODIC_DAMAGE", unit.player.name, "Dummy", 1, "Consecration", 2, 64, 2, 0, 0, 0, nil); assert(not has("PERIODIC"))
log("SPELL_DAMAGE", unit.player.name, "Dummy", 1, "Frost Nova", 16, 100, 16, 0, 0, 0, nil); assert(not has("unit="))
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 19 } }, { log = true, units = true, periodic = true }))
log("SPELL_PERIODIC_DAMAGE", unit.player.name, "Dummy", 1, "Consecration", 2, 64, 2, 0, 0, 0, nil)
assert(has("log|SPELL_PERIODIC_DAMAGE;spell=Consecration;by=Execute;to=Dummy;amount=64;crit=0;unit=E"))
log("SPELL_MISSED", unit.player.name, "Dummy", 1, "Frost Nova", 16, "RESIST"); assert(has("how=RESIST;unit=E"))

-- 6.66 and 6.69: the end of the own cast bar in hundredths, which a blow moves; a channel; and nothing any more.
run(plan({ { name = "struck", cond = "delayed", count = 2, seconds = 9 }, { name = "channel", cond = "channeling", seconds = 9 }, { name = "over", cond = "still", seconds = 9 } }, { bars = true }))
tick(2); assert(has("bars|spell=none"))
mine = { "Fireball", 103.5 }; tick(2); assert(has("bars|spell=Fireball;channel=0;ends=350")); mine[2] = 104.5; tick(2); assert(has("ends=450") and not has("met|struck"))
mine[2] = 108; tick(2); mine[2] = 109; tick(2); assert(not has("met|struck"), "the blow of an earlier cast")
mine[2] = 109.8; tick(2); assert(has("met|struck") and not has("met|channel"))
mine = { "Arcane Missiles", 113, true }; tick(2); assert(has("bars|spell=Arcane Missiles;channel=1;ends=1300") and has("met|channel") and not has("met|over"))
mine = nil; tick(2); assert(has("met|over"))

-- 6.77: the window of the target as the player sees it, apart from what the client knows of the target; and what it refuses an add-on.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 19 } }, { frame = true }))
tick(2); assert(has("frame|shown=0;unit=none;name=nil;bar=0;dead=0"))
target("Dockworker", 40); frames.window.shown, frames.window.name, frames.window.bar = 1, "Dockworker", 80; tick(2)
assert(has("frame|shown=1;unit=Dockworker;name=Dockworker;bar=40;dead=0"))
unit.target = nil; tick(2); assert(has("frame|shown=1;unit=none;name=Dockworker;bar=40;dead=0"))
target("Dockworker", 0); frames.window.bar, frames.window.dead = 0, 1; tick(2); assert(has("frame|shown=1;unit=Dockworker;name=Dockworker;bar=0;dead=1"))
onEvent(nil, "ADDON_ACTION_BLOCKED", "CompanionPartyBar", "TargetFrame:Hide()"); assert(has("blocked|by=CompanionPartyBar;call=TargetFrame:Hide()"))
onEvent(nil, "ADDON_ACTION_FORBIDDEN", "CompanionPartyBar", "TargetUnit()"); assert(has("blocked|by=CompanionPartyBar;call=TargetUnit()"))

-- 6.76: the tooltip of a worn weapon, and the question of the client that comes when it is not bound.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 19 } }, { bound = 17 }))
tick(2); assert(has("bound|lines=0;soulbound=0")); frames.tip = { "Shiv", "Soulbound" }; tick(2); assert(has("bound|lines=2;soulbound=1"))
onEvent(nil, "BIND_ENCHANT"); assert(has("asked|BIND_ENCHANT")); onEvent(nil, "REPLACE_ENCHANT", "a", "b"); assert(has("asked|REPLACE_ENCHANT"))

-- 6.98 to 6.111: durability of a worn item, dodge and ranged damage of the character window, a shot that repeats, the weapon, and which enemy.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 19 } }, { worn = 18, dodge = true, ranged = true, repeats = 4, guid = true, hand = true, difficulty = true }))
tick(2); assert(has("dodge|tenths=50") and has("ranged|low=332;high=477") and has("repeats|on=0") and has("hand|item=none") and has("guid|name=none;guid=nil") and not has("worn|"))
frames.tip = { "Nethershrike", "Durability 74 / 75" }; sheet.dodge, sheet.repeats, items.hand = 55.04, 1, "871"; target("Bear"); tick(2)
sheet.mode = 2; tick(2); assert(has("difficulty|mode=1") and has("difficulty|mode=2") and has("worn|now=74;max=75") and has("dodge|tenths=550") and has("repeats|on=1") and has("hand|item=871") and has("guid|name=Bear;guid=E"))

-- 6.71: in another city.
run(plan({ { name = "there", cond = "zone", zone = "Ironforge", seconds = 9 } }))
tick(2); assert(not has("met|there")); dungeon = "Ironforge"; tick(2); assert(has("met|there"))

-- Dying in a spare step, after everything was measured, does not spoil the test.
run(plan({ { name = "finish", cond = "over", spare = true, seconds = 9 } }))
target("Bear"); tick(5); assert(not has("met|finish")); unit.player.dead = true; tick(2); assert(has("done|") and not has("setup|"))
run(plan({ { name = "finish", cond = "over", spare = true, seconds = 9 } }))
target("Bear"); tick(5); unit.target.dead = true; tick(2); assert(has("met|finish"))

-- Run 20261224-211033 of 4.1: after the first arrow the character was not in combat yet, which is not the end of the fight.
run(plan({ { name = "kill", cond = "over", seconds = 9 } }))
target("Bear"); combat = false; tick(5); assert(not has("met|kill")); combat = true; tick(20); assert(not has("met|kill"))
combat = false; tick(12); assert(not has("met|kill")); tick(6); assert(has("met|kill"))
run(plan({ { name = "wait", cond = "wait", wait = 3, seconds = 9 }, { name = "kill", cond = "over", seconds = 9 } }))
target("Bear"); combat = false; tick(32); assert(has("met|wait")); tick(8); assert(not has("met|kill"), "the calm of the step before does not count")
unit.target = nil; tick(2); assert(has("met|kill"))

-- The client drops a target that dies (D-25), so only the log tells that the selected enemy is dead.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 12 } }, { enemy = "Bear" }))
target("Bear"); tick(2); unit.target = nil; tick(2); assert(has("enemy|health=100;dead=0") and not has("dead=1"))
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "F", "Bear", 0); tick(2); assert(not has("dead=1"), "another bear")
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "UNIT_DIED", nil, nil, 0, "E", "Bear", 0); tick(2); assert(has("enemy|health=0;dead=1"))

-- 4.1, 6.77, 6.120 and 6.148: a companion and its blows, whom the enemy fights, combo points, and an end of the combat that lasts.
run(plan({ { name = "help", cond = "ally", kind = "_DAMAGE", by = "by=Helper", to = "to=Bear", seconds = 9 }, { name = "five", cond = "combo", count = 5, seconds = 9 },
    { name = "calm", cond = "quiet", seconds = 9 }, { name = "falls", cond = "death", unit = "Helper", pet = true, seconds = 9 } }, { ally = "Helper", victim = true, pet = true, combo = true }))
target("Bear"); tick(2); assert(has("victim|name=none") and has("pet|name=none;health=0") and has("combo|count=0"))
unit.pet = { name = "Helper", health = 50, max = 100, power = 0 }; unit.targettarget = unit.pet; tick(2); assert(has("victim|name=Helper") and has("pet|name=Helper;health=50"))
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SWING_DAMAGE", "E", "Bear", 0, "H", "Helper", 0, 9, 1, 0, 0, 0, nil); tick(2)
assert(has("ally|SWING_DAMAGE;spell=Attack;by=Bear;to=Helper") and not has("met|help"), "the blow on the companion is not its own")
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SWING_DAMAGE", "H", "Helper", 0, "E", "Bear", 0, 9, 1, 0, 0, 0, nil); tick(2); assert(has("met|help"))
combo, combat = 4, true; tick(2); assert(not has("met|five")); combo = 5; tick(20); assert(has("met|five") and has("combo|count=5") and not has("met|calm"))
combat = false; tick(10); combat = true; tick(2); combat = false; tick(10); assert(not has("met|calm")); tick(8); assert(has("met|calm"))
tick(2); assert(not has("met|falls")); unit.pet.dead = true; tick(2); assert(has("met|falls"))
unit.pet, unit.targettarget, combo = nil, nil, 0

-- 6.406: blows that landed. 6.275 and 6.278: what the spells of a companion do later. 6.233: its buffs.
run(plan({ { name = "two", cond = "blows", by = "Bear", count = 2, seconds = 9 }, { name = "tick", cond = "ally", kind = "SPELL_PERIODIC_DAMAGE", by = "by=Helper", seconds = 9 } },
    { ally = "Helper", allyPeriodic = true, log = true, petBuffs = true }))
do
    local function struck(kind, by, ...) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, kind, "E", by, 0, "P", UnitName("player"), 0, ...); tick(2) end
    struck("SWING_DAMAGE", "Bear", 9, 1, 0, 0, 0, nil); struck("SWING_MISSED", "Bear", "DODGE"); struck("SWING_DAMAGE", "Wolf", 9, 1, 0, 0, 0, nil)
    assert(not has("met|two"), "a miss and a wolf do not count"); struck("SWING_DAMAGE", "Bear", 9, 1, 0, 0, 0, nil); tick(12); assert(has("met|two"))
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SPELL_PERIODIC_DAMAGE", "H", "Helper", 0, "E", "Bear", 0, 12654, "Ignite", 4, 70, 4, 0, 0, 0, nil); tick(2)
    assert(has("met|tick") and has("ally|SPELL_PERIODIC_DAMAGE;spell=Ignite;by=Helper;to=Bear;amount=70") and has("petbuffs|names="))
end

-- 6.468 and 6.469: the cast bar of a companion that is hit, and the two kinds of blows between unequal levels.
run(plan({ { name = "wait", cond = "wait", wait = 60, seconds = 90 } }, { ally = "Helper", targetCasts = true }))
do
    local old = UnitCastingInfo
    unit.target = { name = "Helper", health = 100, max = 100 }
    UnitCastingInfo = function() return "Fireball", "Rank 5", "Fireball", "", 0, (GetTime() + 3) * 1000 end
    onEvent(nil, "UNIT_SPELLCAST_START", "target", "Fireball", "Rank 5"); assert(has("targetcast|start;spell=Fireball;by=Helper;left=3.00"))
    onEvent(nil, "UNIT_SPELLCAST_DELAYED", "target"); assert(has("targetcast|delayed;spell=Fireball;by=Helper;left=3.00"))
    UnitCastingInfo = function() end
    onEvent(nil, "UNIT_SPELLCAST_SUCCEEDED", "target", "Fireball"); assert(has("targetcast|succeeded;spell=Fireball;by=Helper"))
    onEvent(nil, "UNIT_SPELLCAST_DELAYED", "party1"); assert(not has("by=party1"))
    UnitCastingInfo, unit.target = old, nil
    local function swing(by, to, ...) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SWING_DAMAGE", by, by, 0, to, to, 0, ...); tick(1) end
    swing("Bear", "Helper", 90, 1, 0, 0, 0, nil, nil, 1); assert(has("by=Bear;to=Helper;amount=90;crit=0;crushing=1"))
    swing("Helper", "Bear", 7, 1, 0, 0, 0, nil, 1, nil); assert(has("by=Helper;to=Bear;amount=7;crit=0;glancing=1"))
end

-- 6.204 to 6.214: the bar, the cast and the distance of a pet, whose name nobody knows before; the other hand; the number on an icon.
local petbar
function GetPetActionInfo(i) return petbar[i] end
petbar = {}
run(plan({ { name = "imp", cond = "petspell", spell = "Firebolt", seconds = 9 }, { name = "away", cond = "petnear", on = false, seconds = 9 }, { name = "bolt", cond = "ally", kind = "_DAMAGE", by = "by=Zim", seconds = 9 },
    { name = "gone", cond = "pet", on = false, seconds = 9 } }, { ally = "pet", petbar = true, off = true, charges = { "Lightning Shield" }, tips = { 7 } }))
tick(6); assert(has("petbar|level=0;names=") and has("petnear|ten=none") and has("off|item=none") and has("charges1|now=0") and not has("met|imp"))
unit.pet, petbar, close = { name = "Zim", health = 100, max = 100, power = 0 }, { "PET_ACTION_ATTACK", nil, nil, "Firebolt" }, 1; tick(2)
assert(has("met|imp") and has("petbar|level=4;names=PET_ACTION_ATTACK/Firebolt") and has("petnear|ten=1") and has("petcast|spell=none") and not has("met|away"))
close = nil; items.off, worn.buff.player, worn.count = "2129", { "Lightning Shield" }, 3; tick(12); assert(has("met|away") and has("petnear|ten=0") and has("off|item=2129") and has("charges1|now=3"))
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SPELL_DAMAGE", "X", "Zam", 0, "E", "Bear", 0, 9, "Firebolt", 4, 50, 4, 0, 0, 0, nil); tick(2); assert(not has("met|bolt"), "the imp of somebody else")
onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "SPELL_DAMAGE", "Z", "Zim", 0, "E", "Bear", 0, 9, "Firebolt", 4, 50, 4, 0, 0, 0, nil); tick(12)
assert(has("met|bolt") and has("ally|SPELL_DAMAGE;spell=Firebolt;by=Zim;to=Bear;amount=50;crit=0") and not has("met|gone")); unit.pet = nil; tick(2); assert(has("met|gone"))

-- 6.303 and 6.218: autocast and rank of the spells of a pet. 6.217 its health, 6.244 heals over time, 6.1b glancing blows.
do
    local spell = { "Cat Form", "Rank 1", "", nil, nil, 1, nil }
    local old, log = GetPetActionInfo, function(...) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, ...) end
    GetPetActionInfo = function(i) if i == 4 then return unpack(spell, 1, 7) end end
    run(plan({ { name = "auto", cond = "petauto", spell = "Cat Form 1", seconds = 9 }, { name = "rank", cond = "petrank", spell = "Cat Form", rank = "Rank 2", seconds = 9 } },
        { petAuto = true, petRank = "Cat Form", pet = true, log = true, periodicHeal = true, markStacks = "Holy Vengeance" }))
    tick(2); assert(has("petauto|names=") and has("petrank|spell=Cat Form;rank=none") and has("markstacks|now=0"))
    unit.pet = { name = "Helper", health = 50, max = 200, power = 0 }; tick(2); assert(has("petauto|names=Cat Form 0/none 0/none 0/none 0") and has("health=25;max=200") and not has("met|auto"))
    spell[7] = 1; tick(12); assert(has("met|auto") and has("petrank|spell=Cat Form;rank=Rank 1") and not has("met|rank")); spell[2] = "Rank 2"; tick(2); assert(has("met|rank"))
    log("SPELL_PERIODIC_HEAL", "P", "Execute", 0, "P", "Execute", 0, 33763, "Lifebloom", 8, 50, nil)
    log("SWING_DAMAGE", "P", unit.player.name, 0, "E", "Bear", 0, 9, 1, 0, 0, 0, nil, 1)
    assert(has("SPELL_PERIODIC_HEAL;spell=Lifebloom;by=Execute;to=Execute;amount=50") and has("amount=9;crit=0;glancing=1"))
    unit.pet, GetPetActionInfo = nil, old
end

-- The character window, a tooltip, what is in the bags, the money and the kind of power.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 12 } }, { sheet = true, tips = { 1 }, bag = { 7005, 4632 }, money = true, powerType = true }))
sheet.strength, frames.tip = 288, { "Gladiator's Plate Helm", 'Socket "Bonus"' }; tick(8)
assert(has("sheet|armor=0;health=100;strength=288;stamina=82;attack=100;low=332;high=477;speed=250;crit=404;dodge=504;parry=740;block=1830;defense=410;expertise=8;rating=12;fire=1033;firecrit=810;ranged=290"))
assert(ClientE2EResult.health == 100)
assert(has("tip1|text=Gladiator's Plate Helm/Socket Bonus") and has("bag|i7005=0;i4632=0") and has("money|copper=250") and has("powertype|kind=0"))
items[4632], sheet.kind = 1, 3; tick(8); assert(has("bag|i7005=0;i4632=1") and has("powertype|kind=3"))

run(plan({ { name = "cat", cond = "power", kind = 3, seconds = 9 } })); tick(3); assert(not has("met|cat")); sheet.kind = 3; tick(2); assert(has("met|cat"))

-- 6.516: the tooltip of an item in the bags, and nothing while the client only knows its name or the item is not there.
run(plan({ { name = "wait", cond = "wait", wait = 9, seconds = 12 } }, { texts = { 28429, 30972 } }))
bags[1] = { 28429, 0, tip = { "Retrieving item information" } }; tick(8); assert(not has("text28429|"))
bags[1].tip = { "Lionheart Champion", "+49 Strength" }; frames.ClientE2ETipTextLeft1 = { GetText = function() return frames.tip[1] end }
frames.ClientE2ETipTextLeft2 = { GetText = function() return frames.tip[2] end }; tick(8)
assert(has("text28429|text=Lionheart Champion/+49 Strength") and not has("text30972|"))

-- The tips for new players, and what a second login knows of the first.
local tips = 1
function TutorialsEnabled() return tips end
run(plan({ { name = "tip", cond = "tutorial", seconds = 9 } }, { tutorials = true })); tick(2)
assert(has("tutorials|count=0;on=1") and not has("met|tip"))
onEvent(nil, "TUTORIAL_TRIGGER", 5); tips = nil; tick(2)
assert(has("tutorial|id=5") and has("tutorials|count=1;on=0") and has("met|tip") and ClientE2EResult.tutorials == 1)
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 3 } }, { previous = true }), { character = "Sturdy", health = 5664, tutorials = 2 })
assert(has("health=5664;tutorials=2"))

-- Talents, spells in the book, and both again after a new login.
run(plan({ { name = "learned", cond = "known", spell = "Mangle (Bear)", seconds = 9 } }, { talents = true, known = { "Mangle (Bear)", "Mangle (Cat)" } }))
tick(8); assert(has("talents|free=61;spent=0;names=") and has("known|names=") and not has("met|learned"))
talents.free, talents[1], book = 58, 3, { { "Mangle (Bear)", 0 }, { "Attack", 0 } }; tick(8)
assert(has("talents|free=58;spent=3;names=Talent1 3") and has("known|names=Mangle (Bear)") and has("met|learned") and ClientE2EResult.talents == "Talent1 3")
local before = ClientE2EResult
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 3 } }, { previous = true }), before); assert(has("talents=Talent1 3"))

-- The window with loot: every line of it once, and its end.
run(plan({ { name = "open", cond = "loot", seconds = 9 }, { name = "shut", cond = "closed", seconds = 9 } }, { loot = true }))
tick(2); loot = { { "35 Silver\n12 Copper", 0 }, { "Zesty Clam Meat", 2 } }; onEvent(nil, "LOOT_OPENED"); tick(2)
assert(has("loot|n=1;count=0;item=35 Silver 12 Copper") and has("loot|n=2;count=2;item=Zesty Clam Meat") and has("met|open") and not has("met|shut"))
tick(20); onEvent(nil, "LOOT_CLOSED"); tick(2); assert(has("closed|") and has("met|shut"))
-- With auto loot on, the window is open and shut again before the next step begins.
run(plan({ { name = "open", cond = "loot", seconds = 9 }, { name = "shut", cond = "closed", seconds = 9 } }, { loot = true })); tick(2)
onEvent(nil, "LOOT_OPENED"); onEvent(nil, "LOOT_CLOSED"); tick(20); assert(has("met|open") and has("met|shut"), "auto loot")
run(plan({ { name = "open", cond = "loot", seconds = 9 } }, { loot = true })); loot = {}; onEvent(nil, "LOOT_OPENED"); tick(2); assert(has("loot|n=0") and has("met|open"), "an empty window is one too")

-- A gem from the bags into a socket; one that is on its way already is passed over.
run(plan({ { name = "wait", cond = "wait", wait = 1, seconds = 3 } }))
bags = { [1] = { 24027, 0, 1 }, [2] = { 24027, 0 } }; ClientE2E_Gem(24027, 2); assert(table.concat(gems, ",") == "pick02,socket2")
bags = {}; ClientE2E_Gem(24027, 1); assert(#gems == 2)

-- A helper that uses an item follows it through the bags.
do
    local p = plan({ { name = "wait", cond = "wait", wait = 5, seconds = 8 } })
    p.helpers = { F2 = "/cast Disenchant\n/use item:25110", F7 = "/startattack" }
    run(p); combat = false; bags = { [2] = { 25110, 0, 1 } }; tick(2)
    assert(macros.ClientE2EF2 == "/cast Disenchant\n/use 0 2" and macros.ClientE2EF7 == "/startattack")
    bags = { [11] = { 25110, 0, 1 } }; tick(2)
    assert(macros.ClientE2EF2 == "/cast Disenchant\n/use 1 1")
    bags = {}; tick(2)
    assert(macros.ClientE2EF2 == "/cast Disenchant\n/use item:25110")
end

-- The world itself: a fall, breath, fear, the skills, and what of a spell was resisted.
do
    local skills, bar, control = { { "Class Skills", 1 }, { "Fishing", nil, 1, 100, 0, 45, 150 } }, nil, true
    GetNumSkillLines = function() return #skills end
    GetSkillLineInfo = function(i) return unpack(skills[i], 1, 7) end
    HasFullControl = function() return control end
    GetMirrorTimerInfo = function(i) if i == 1 and bar then return bar[1], bar[2], 60000, -1, 0, "Breath" end return "UNKNOWN", 0, 0, 0, 0, "" end
    GetMirrorTimerProgress = function(name) assert(name == bar[1]); return bar[2] end
    run(plan({ { name = "dive", cond = "timer", timer = "BREATH", on = true, seconds = 9 }, { name = "hurt", cond = "env", type = "DROWNING", count = 2, seconds = 9 },
        { name = "up", cond = "timer", timer = "BREATH", on = false, seconds = 9 }, { name = "afraid", cond = "control", on = false, seconds = 9 },
        { name = "free", cond = "control", on = true, seconds = 9 } }, { skill = "Fishing", control = true, timers = true, log = true }))
    tick(3); assert(has("skill|name=Fishing;rank=100;bonus=45;max=150") and has("control|on=1") and has("timers|names=") and not has("met|dive"))
    bar = { "BREATH", 59400 }; tick(3); assert(has("met|dive") and has("timers|names=BREATH;seconds=59"))
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "ENVIRONMENTAL_DAMAGE", nil, nil, 0, "P", unit.player.name, 0, "DROWNING", 900, 1, 0, 0, 0)
    tick(2); assert(has("env|type=DROWNING;amount=900") and not has("met|hurt"))
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "ENVIRONMENTAL_DAMAGE", nil, nil, 0, "E", "Boar", 0, "DROWNING", 1, 1, 0, 0, 0)
    tick(2); assert(not has("amount=1") and not has("met|hurt"), "somebody else")
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "ENVIRONMENTAL_DAMAGE", nil, nil, 0, "P", unit.player.name, 0, "DROWNING", 900, 1, 0, 0, 0)
    tick(2); assert(has("met|hurt") and not has("met|up"))
    bar = nil; tick(2); assert(has("met|up")); control = false; tick(2); assert(has("met|afraid") and has("control|on=0")); control = true; tick(2); assert(has("met|free"))
    -- Absorbed whole: no damage, and still a line.
    onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, "ENVIRONMENTAL_DAMAGE", nil, nil, 0, "P", unit.player.name, 0, "LAVA", 0, 4, 0, 0, 600)
    assert(has("env|type=LAVA;amount=0;absorbed=600"))
    log("SPELL_DAMAGE", unit.player.name, "Boar", 133, "Fireball", 4, 90, 4, 30, 0, 0, nil); assert(has("amount=90;crit=0;resisted=30"))
    log("SWING_DAMAGE", "Boar", unit.player.name, 12, 16, 0, 0, 0, nil); assert(has("amount=12;crit=0;school=16"))
    log("SWING_DAMAGE", "Boar", unit.player.name, 13, 1, 0, 0, 0, nil); assert(has("amount=13;crit=0") and not has("amount=13;crit=0;"))
end

-- 6.317, 6.323, 6.324 and 6.327: a spell without a button, reputation, and mana that was spent.
run(plan({ { name = "low", cond = "spent", mana = 1000, seconds = 60 }, { name = "back", cond = "rested", mana = 2800, seconds = 60 } },
    { usable = "Swiftmend", factions = { "Booty Bay", "Ratchet" } }))
unit.player.manaMax, unit.player.power = 3000, 2500; tick(8)
assert(has("usable|on=0;power=0") and has("factions|names=") and not has("met|low"))
towns, usable = { { "Steamwheedle Cartel", 0 }, { "Ratchet", 502 }, { "Booty Bay", 505 }, { "Stormwind", 9 } }, { 1, nil }
onEvent(nil, "CHAT_MSG_COMBAT_FACTION_CHANGE", "Reputation with Booty Bay increased by 5.")
unit.player.power = 2000; tick(8)
assert(has("usable|on=1;power=0") and has("factions|names=Booty Bay:505/Ratchet:502") and has("met|low") and not has("met|back"))
assert(has("reputation|Reputation with Booty Bay increased by 5."))
unit.player.power = 2800; tick(8); assert(has("met|back"))
run(plan({ { name = "look", cond = "wait", wait = 1, seconds = 2 } }, { previous = true }), ClientE2EResult)
assert(has("factions=Booty Bay:505/Ratchet:502"))
towns = {}

-- 6.221, 6.246 and 6.259: totems, a wounded demon and what the elementals do; 6.236: how much a miss would have done.
run(plan({ { name = "one", cond = "totems", count = 2, seconds = 60 }, { name = "earth", cond = "totem", slot = 2, starts = "Earthbind", seconds = 60 },
    { name = "wounded", cond = "petlow", at = 75, seconds = 60 } }, { totems = true, petMana = true, log = true, helpers = { "Greater Fire" }, enemy = "Boar" }))
standing = { [2] = "Stoneskin Totem IV" }; tick(8)
assert(has("totems|names=none/Stoneskin Totem IV/none/none") and has("petmana|now=0") and not has("met|one"))
standing[1] = "Searing Totem IV"; tick(8); assert(has("met|one") and not has("met|earth"))
standing[2] = "Earthbind Totem"; tick(20); assert(has("met|earth") and has("names=Searing Totem IV/Earthbind Totem/none/none"))
unit.pet = blank(); unit.pet.name, unit.pet.power, unit.pet.health = "Grim", 300, 80; tick(8); assert(has("petmana|now=300") and not has("met|wounded"))
unit.pet.health = 74; tick(20); assert(has("met|wounded"))
log("SPELL_DAMAGE", "Greater Fire Elemental", "Boar", 1, "Fire Nova", 4, 70, 4, 0, 0, 0, nil)
log("SWING_DAMAGE", "Fire Elemental", "Boar", 12, 1, 0, 0, 0, nil)
assert(has("helper|SPELL_DAMAGE;spell=Fire Nova;by=Greater Fire Elemental;to=Boar;amount=70") and not has("by=Fire Elemental"))
log("SWING_MISSED", "Boar", unit.player.name, "ABSORB", 40); assert(has("how=ABSORB;missed=40"))
log("SWING_MISSED", "Boar", unit.player.name, "DODGE"); assert(has("how=DODGE") and not has("how=DODGE;"))
standing = {}

-- The windows of an NPC, and the hands that work them.
do
    local pressed, trainer, wares, routes, filter = {}, {}, {}, {}, nil
    local function widget(name, text, grey)
        local w = { shown = true, text = text, grey = grey }
        w.IsVisible = function() return w.shown and 1 or nil end
        w.GetText = function() return w.text end
        w.IsEnabled = function() return w.grey and 0 or 1 end
        w.Click = function() table.insert(pressed, name) end
        frames[name] = w
        return w
    end
    local function count(text)
        local n = 0
        for _, l in ipairs(ClientE2EResult.lines) do if l:find(text, 1, true) then n = n + 1 end end
        return n
    end
    local available, active, options = {}, {}, {}
    function GetGossipAvailableQuests() return unpack(available) end
    function GetGossipActiveQuests() return unpack(active) end
    function GetGossipOptions() return unpack(options) end
    function GetTitleText() return "The Barber's Riddle" end
    function GetRewardText() return "A comb;\nso simple." end
    function GetTrainerServiceLevelReq(i) return trainer[i][5] end
    function GetNumTrainerServices() return #trainer end
    function GetTrainerServiceInfo(i) return trainer[i][1], trainer[i][2], trainer[i][3], 1 end
    function GetTrainerServiceCost(i) return trainer[i][4] end
    function SetTrainerServiceTypeFilter(kind, on) filter = kind .. on end
    function ClassTrainer_SetSelection(i) table.insert(pressed, "select" .. i) end
    function ClassTrainerFrame_Update() end
    function GetMerchantNumItems() return #wares end
    function GetMerchantItemInfo(i) return wares[i][1], "", wares[i][2], 1 end
    function BuyMerchantItem(i) table.insert(pressed, "buy" .. i) end
    function NumTaxiNodes() return #routes end
    function TaxiNodeGetType(i) return routes[i][2] end
    function TaxiNodeName(i) return routes[i][1] end
    function TaxiNodeCost(i) return routes[i][3] end

    run(plan({ { name = "open", cond = "window", window = "gossip", text = "Welcome", seconds = 60 },
        { name = "riddle", cond = "entry", window = "gossip", entry = "The Barber's Riddle", seconds = 60 },
        { name = "lesson", cond = "entry", window = "trainer", entry = "Heroic Strike", kind = "available", rank = "Rank 2", seconds = 60 },
        { name = "closed", cond = "nowindow", window = "trainer", seconds = 60 } }, { windows = true }))
    tick(4); assert(not has("window|") and not has("met|"))
    -- A conversation: colours, line ends and the marks of the record itself never spoil a line.
    unit.npc = blank(); unit.npc.name = "Shav Cutiss"
    widget("GossipFrame"); widget("GossipGreetingText", "Hail,\nHaircut; |cffff0000sit|r.")
    options = { "What would suit me?", "gossip", "Train me.", "trainer" }; available = { "The Barber's Riddle", 5, nil }
    tick(4)
    assert(has("window|name=gossip;by=Shav Cutiss;text=Hail, Haircut, sit.") and not has("met|open"))
    assert(has("entry|window=gossip;kind=gossip;name=What would suit me?") and has("kind=available;name=The Barber's Riddle"))
    frames.GossipGreetingText.text = "Welcome"; options = { "Train me.", "trainer" }; available = { "[60] The Barber's Riddle", 60, nil }; tick(4)
    tick(4); assert(has("name=[60] The Barber's Riddle") and has("met|riddle")) -- a step names a title without its level
    assert(has("met|open") and has("entrygone|window=gossip;kind=gossip;name=What would suit me?") and count("name=Train me.") == 1)
    -- A button by the words it begins with; a hidden one and a grey one are not pressed.
    widget("GossipTitleButton1", "The Barber's Riddle"); widget("GossipTitleButton2", "Train me.").shown = false
    assert(ClientE2E_Choose("The Barber") and pressed[1] == "GossipTitleButton1" and has("pressed|what=The Barber;done=1"))
    assert(not ClientE2E_Choose("Train me.") and #pressed == 1 and has("pressed|what=Train me.;done=0;why=not there"))
    widget("QuestFrameCompleteButton", "Continue", true)
    assert(not ClientE2E_Quest() and has("pressed|what=QuestFrameCompleteButton;done=0;why=grey") and #pressed == 1)
    frames.QuestFrameCompleteButton.grey = false
    assert(ClientE2E_Quest() and pressed[2] == "QuestFrameCompleteButton")
    -- With more than one reward the client asks for a choice first.
    local choices, before = 1, #pressed
    function GetNumQuestChoices() return choices end
    frames.QuestFrameCompleteButton.shown = false
    widget("QuestFrameCompleteQuestButton", "Complete Quest"); widget("QuestRewardItem1", "Boar Belt")
    assert(ClientE2E_Quest() and #pressed == before + 1 and pressed[before + 1] == "QuestFrameCompleteQuestButton")
    choices = 2
    assert(ClientE2E_Quest() and pressed[before + 2] == "QuestRewardItem1" and pressed[before + 3] == "QuestFrameCompleteQuestButton")
    while #pressed > before do table.remove(pressed) end
    frames.QuestFrameCompleteQuestButton.shown = false; frames.QuestRewardItem1.shown = false; frames.QuestFrameCompleteButton.shown = true
    -- The level that the server puts before a title is no part of it; other brackets are.
    frames.GossipTitleButton1.text = "|cff000000[5] The Barber's Riddle|r"
    assert(ClientE2E_Choose("The Barber") and not ClientE2E_Choose("Barber") and #pressed == 3)
    table.remove(pressed)
    widget("QuestFrameRewardPanel"); tick(4); assert(has("window|name=reward;by=Shav Cutiss;text=The Barber's Riddle: A comb, so simple.")); frames.QuestFrameRewardPanel.shown = false
    -- A trainer: what is known shows too, and a line that turns from red to green is a new line.
    frames.GossipFrame.shown = false
    trainer = { { "Fury", nil, "header" }, { "Heroic Strike", "Rank 2", "unavailable", 100, 8 }, { "Heroic Strike", "Rank 3", "unavailable", 900 } }
    widget("ClassTrainerFrame"); widget("ClassTrainerGreetingText", "Hello"); widget("ClassTrainerTrainButton", "Train", true)
    tick(4)
    assert(filter == "used1" and has("windowgone|name=gossip") and has("kind=unavailable;name=Heroic Strike;rank=Rank 2;cost=100;level=8") and not has("name=Fury"))
    assert(not has("met|lesson") and not ClientE2E_Learn("Heroic Strike", "Rank 2") and pressed[3] == "select2")
    trainer[2][3] = "available"; frames.ClassTrainerTrainButton.grey = false; tick(4)
    assert(has("met|lesson") and has("entrygone|window=trainer;kind=unavailable;name=Heroic Strike;rank=Rank 2") and not has("met|closed"))
    assert(ClientE2E_Learn("Heroic Strike", "Rank 3") and pressed[4] == "select3" and pressed[5] == "ClassTrainerTrainButton")
    assert(not ClientE2E_Learn("Fury") and not ClientE2E_Learn("Slam"))
    -- Learned only counts when the window says so, and for the rank that was chosen.
    assert(ClientE2EResult.learned == nil); trainer[2][3] = "used"; tick(4); assert(ClientE2EResult.learned == nil)
    trainer[3][3] = "used"; tick(4); assert(ClientE2EResult.learned == "Heroic Strike (Rank 3)")
    -- Without its window no hand reaches anything.
    frames.ClassTrainerFrame.shown = false; tick(4)
    assert(has("met|closed") and not ClientE2E_Learn("Heroic Strike") and not ClientE2E_Buy("Bread") and not ClientE2E_Fly("Booty Bay"))
    wares = { { "Bread", 25 } }; widget("MerchantFrame"); widget("MerchantNameText", "Shav Cutiss"); tick(4)
    assert(has("window=merchant;kind=item;name=Bread;price=25;count=1") and ClientE2E_Buy("Bread") and pressed[#pressed] == "buy1" and not ClientE2E_Buy("Milk"))
    -- A book: every page is a new text of the same window.
    local leaf = 1
    function ItemTextGetPage() return leaf end
    function ItemTextGetItem() return "The Story" end
    function ItemTextGetText() return leaf == 1 and "A great\n\nknight" or "The end" end
    widget("ItemTextFrame"); tick(4); assert(has("window|name=book;") and has("text=page 1 of The Story: A great knight"))
    leaf = 2; tick(4); assert(has("text=page 2 of The Story: The end")); frames.ItemTextFrame.shown = false; tick(4); assert(has("windowgone|name=book"))
    routes = { { "Stormwind, Elwynn", "CURRENT", 0 }, { "Nowhere", "NONE", 0 }, { "Booty Bay, Stranglethorn", "REACHABLE", 730 } }
    widget("TaxiFrame"); widget("TaxiMerchant", "Dungar"); widget("TaxiButton3"); tick(4)
    assert(has("window=taxi;kind=reachable;name=Booty Bay, Stranglethorn;cost=730") and has("kind=current;name=Stormwind") and not has("name=Nowhere"))
    assert(ClientE2E_Fly("Booty Bay") and pressed[#pressed] == "TaxiButton3" and not ClientE2E_Fly("Ironforge"))
    -- What a profession can make, and a quest that leaves the log.
    function GetTradeSkillLine() return "Alchemy", 1, 75 end
    function GetNumTradeSkills() return 2 end
    function GetTradeSkillInfo(i) if i == 1 then return "Potion", "header" end return "Minor Healing Potion", "optimal" end
    widget("TradeSkillFrame"); tick(4); assert(has("window|name=trade;") and has("text=Alchemy") and has("window=trade;kind=optimal;name=Minor Healing Potion") and not has("name=Potion"))
    local logged = { "Stormwind City", "[40] Return to Jaina" }
    function GetNumQuestLogEntries() return #logged, 1 end
    function GetQuestLogTitle(i) return logged[i] end
    function SelectQuestLogEntry(i) table.insert(pressed, "log" .. i) end
    function SetAbandonQuest() table.insert(pressed, "set") end
    function AbandonQuest() table.insert(pressed, "abandon"); table.remove(logged) end
    assert(ClientE2E_Abandon("Return to Jaina") and pressed[#pressed - 2] == "log2" and pressed[#pressed] == "abandon" and has("pressed|what=Return to Jaina;done=1"))
    assert(not ClientE2E_Abandon("Return to Jaina") and has("pressed|what=Return to Jaina;done=0;why=not there"))
    -- The auction house: an item from the bags, its price, a search, and the name of a pet.
    local tab, prices, searched, free = nil, {}, nil, 1
    function AuctionFrameTab_OnClick(i) tab = i end
    function PickupContainerItem(bag, slot) table.insert(pressed, "pick" .. bag .. slot) end
    function ClickAuctionSellItemButton() table.insert(pressed, "drop") end
    function MoneyInputFrame_SetCopper(field, copper) prices[field] = copper end
    function AuctionsFrameAuctions_ValidateAuction() end
    function GetAuctionItemClasses() return "Weapon", "Trade Goods" end
    function GetNumAuctionItems() return 0 end
    StartPrice, BuyoutPrice, AuctionFrameBrowse = "start", "buyout", { selectedClassIndex = 9 }
    BrowseName = { SetText = function(_, text) searched = text end }
    assert(not ClientE2E_Offer("It") and not ClientE2E_Search("") and tab == nil)
    widget("AuctionFrame"); bags = { [1] = { 2589, 0 } }
    assert(ClientE2E_Offer("It") and tab == 3 and pressed[#pressed - 1] == "pick01" and pressed[#pressed] == "drop")
    assert(not ClientE2E_Offer("I") and has("pressed|what=offer I;done=0;why=not there") and not ClientE2E_Sell(1, 2))
    AuctionsCreateAuctionButton = widget("AuctionsCreateAuctionButton", "Create", true)
    assert(not ClientE2E_Sell(5000, 10000) and prices.start == 5000 and prices.buyout == 10000 and has("pressed|what=sell;done=0;why=grey"))
    AuctionsCreateAuctionButton.grey = false; assert(ClientE2E_Sell(5000, 10000) and pressed[#pressed] == "AuctionsCreateAuctionButton")
    BrowseSearchButton = widget("BrowseSearchButton", "Search")
    assert(ClientE2E_Search("Moss") and tab == 1 and searched == "Moss" and AuctionFrameBrowse.selectedClassIndex == nil and pressed[#pressed] == "BrowseSearchButton")
    assert(ClientE2E_Search("", "Trade Goods") and AuctionFrameBrowse.selectedClassIndex == 2 and not ClientE2E_Search("", "Fish"))
    frames.AuctionFrame.shown, bags = false, {}
    function PetCanBeRenamed() return free end
    function PetRename(name) table.insert(pressed, name); free = nil end
    assert(ClientE2E_Rename("Mimi") and pressed[#pressed] == "Mimi" and not ClientE2E_Rename("Mimi") and has("pressed|what=rename;done=0;why=grey"))
    widget("StaticPopup1"); widget("StaticPopup1Text", "Unlearn?"); widget("StaticPopup1MoneyFrameGoldButton", "5"); widget("StaticPopup1MoneyFrameSilverButton", "20"); tick(4)
    assert(has("window|name=popup;") and has("text=Unlearn? cost=52000")); frames.StaticPopup1.shown = false
    widget("StaticPopup1Button1", "Accept"); assert(ClientE2E_Press("StaticPopup1Button1") and pressed[#pressed] == "StaticPopup1Button1")
end

-- 6.358 to 6.363: skills that begin, red lines of an item in the bags, words of the server, two companions.
do
    local skills = {}
    GetNumSkillLines = function() return #skills end
    GetSkillLineInfo = function(i) return unpack(skills[i], 1, 7) end
    run(plan({ { name = "sword", cond = "skill", skill = "Swords", rank = 5, seconds = 60 }, { name = "said", cond = "error", text = "War Caster", seconds = 60 } },
        { skill = { "Swords", "Two-Handed Swords" }, red = { 2131, 2362 }, ally = { "Plate", "Cloth" } }))
    local function line(text, r, g, b, hidden)
        return { GetText = function() return text end, GetTextColor = function() return r, g, b end, IsShown = function() return not hidden end }
    end
    -- An item that the client does not know yet has one line.
    bags = { [2] = { 2131, 0, tip = { "Retrieving item information" } } }; frames.ClientE2ETipTextLeft1 = line("Retrieving item information", 1, 0.12, 0.12); tick(8)
    assert(not has("red2131") and not has("skill1|") and not has("met|sword"))
    bags[2].tip = { "Shortsword", "Main Hand", "Requires Level 16" }
    frames.ClientE2ETipTextLeft1, frames.ClientE2ETipTextLeft2, frames.ClientE2ETipTextLeft3 = line("Shortsword", 1, 1, 1), line("Main Hand", 1, 1, 1), line("Requires Level 16", 1, 0.12, 0.12)
    frames.ClientE2ETipTextRight1, frames.ClientE2ETipTextRight2, frames.ClientE2ETipTextRight3 = line(nil, 1, 1, 1), line("Sword", 1, 0.12, 0.12), line("Old", 1, 0.12, 0.12, true)
    tick(8); assert(has("red2131|text=Sword/Requires Level 16") and not has("red2362"))
    skills = { { "Weapon Skills", 1 }, { "Two-Handed Swords", nil, nil, 1, 0, 0, 5 }, { "Swords", nil, nil, 4, 0, 0, 5 } }; tick(2)
    assert(has("skill1|name=Swords;rank=4;bonus=0;max=5") and has("skill2|name=Two-Handed Swords;rank=1;bonus=0;max=5") and not has("met|sword"))
    skills[3][4] = 5; tick(2); assert(has("met|sword"))
    onEvent(nil, "SYSMSG", "You cannot cast with a shield before you learn War Caster.", 1, 0, 0); tick(2)
    assert(has("error|You cannot cast with a shield") and has("met|said"))
    log("SPELL_DAMAGE", "Plate", "Dummy", 9, "Fireball", 4, 75, 4, 20, 0, 0, 1); log("SWING_MISSED", "Cloth", "Dummy", "MISS"); log("SWING_DAMAGE", "Other", "Dummy", 9, 1, 0, 0, 0, nil)
    assert(has("ally|SPELL_DAMAGE;spell=Fireball;by=Plate;to=Dummy;amount=75;crit=1;resisted=20") and has("ally|SWING_MISSED;spell=Attack;by=Cloth") and not has("by=Other"))
end

-- 6.472: as soon as a fight begins, before the first blow.
run(plan({ { name = "front", cond = "fight", seconds = 9 } })); combat = nil
tick(3); assert(not has("met|front")); combat = 1; tick(1); assert(has("met|front")); combat = nil

-- 9.7: Mograine can fall while a step before it still runs.
run(plan({ { name = "hammer", cond = "wait", wait = 3, seconds = 9 }, { name = "strict", cond = "said", text = "has fallen", seconds = 1 } }, { said = "Whitemane" }))
tick(5); onEvent(nil, "CHAT_MSG_MONSTER_YELL", "Mograine has fallen!", "Whitemane"); tick(60); assert(has("met|hammer") and has("timeout|strict"))
run(plan({ { name = "hammer", cond = "wait", wait = 3, seconds = 9 }, { name = "fall", cond = "said", text = "has fallen", ever = true, seconds = 9 } }, { said = "Whitemane" }))
tick(5); onEvent(nil, "CHAT_MSG_MONSTER_YELL", "Mograine has fallen!", "Whitemane"); tick(60); assert(has("met|fall"))

-- 6.24 and 6.178: what stands on a button, and the letter beside the minimap.
do
    local mail
    function HasNewMail() return mail end
    run(plan({ { name = "open", cond = "wait", wait = 9, seconds = 60 } }, { action = 2, mail = true }))
    frames.ClientE2ETipTextRight1 = { GetText = function() return "Rank 1" end, IsShown = function() return true end }; tick(8)
    assert(has("action|name=Heroic Strike;rank=Rank 1") and has("mail|waiting=0")); mail = 1; tick(2); assert(has("mail|waiting=1"))
end

-- 6.523, 6.530 and 6.531: indoors, in the water, in the saddle, and a point of a profession.
do
    local inside, swims, rides
    run(plan({ { name = "open", cond = "wait", wait = 9, seconds = 60 } }, { place = true, gains = true })); tick(3)
    assert(not has("place|"))
    function IsIndoors() return inside end
    function IsSwimming() return swims end
    function IsMounted() return rides end
    tick(2); assert(has("place|inside=0;swims=0;rides=0"))
    rides = 1; tick(2); assert(has("place|inside=0;swims=0;rides=1"))
    inside, rides = 1, nil; tick(2); assert(has("place|inside=1;swims=0;rides=0"))
    inside, swims = nil, 1; tick(2); assert(has("place|inside=0;swims=1;rides=0"))
    onEvent(nil, "CHAT_MSG_SKILL", "Your skill in Cooking has increased to 2."); tick(1)
    assert(has("gain|Your skill in Cooking has increased to 2."))
end

-- 6.533 and 6.537: the quest log as the player reads it, and the yellow words. 6.538: both and the buttons for the next login.
do
    local quests = { { "Elwynn Forest", header = 1 }, { "[7] Kobold Candles", lines = { "Large Candle: 5/8" } }, { "Delivery", lines = {} } }
    function GetNumQuestLogEntries() return #quests, #quests - 1 end
    function GetQuestLogTitle(i) local q = quests[i]; return q[1], 5, nil, nil, q.header, nil, q.complete end
    function GetNumQuestLeaderBoards(i) return #quests[i].lines end
    function GetQuestLogLeaderBoard(n, i) return quests[i].lines[n], "item", nil end
    function HasAction(slot) return slot == 1 end
    function GetActionInfo() return "spell", 1, "spell" end
    function GetActionTexture() return "icon" end
    PlayerName = { GetText = function() return "Execute" end }
    run(plan({ { name = "open", cond = "wait", wait = 9, seconds = 60 } }, { quests = true, news = true, buttons = true })); book = { { "Attack", 0 } }; tick(3)
    assert(has("quests|log=Delivery [open]  & Kobold Candles [open] Large Candle: 5/8"))
    quests[2].lines[1], quests[2].complete, quests[3].complete = "Large Candle: 8/8", 1, -1; tick(3)
    assert(has("quests|log=Delivery [failed]  & Kobold Candles [done] Large Candle: 8/8"))
    assert(ClientE2EResult.quests == "Delivery [failed]  & Kobold Candles [done] Large Candle: 8/8" and ClientE2EResult.buttons == "1:Attack")
    onEvent(nil, "UI_INFO_MESSAGE", "Roasted Boar Meat: 1/4"); tick(1); assert(has("news|Roasted Boar Meat: 1/4"))
    run(plan({ { name = "open", cond = "wait", wait = 9, seconds = 60 } }, { previous = true, windows = true }), ClientE2EResult); tick(3)
    assert(has("buttons=1:Attack;quests=Delivery [failed]"))
    onEvent(nil, "UI_INFO_MESSAGE", "Roasted Boar Meat: 2/4"); tick(1); assert(not has("news|") and not has("quests|"))
    -- An own auction out of the house again.
    local out
    function GetNumAuctionItems(kind) assert(kind == "owner"); return 2 end
    function GetAuctionItemInfo(_, i) return ({ "Linen Cloth", "Moss Agate" })[i] end
    function CancelAuction(i) out = i end
    assert(not ClientE2E_CancelAuction("Moss Agate") and has("pressed|what=cancel Moss Agate;done=0;why=not there"))
    frames.AuctionFrame = { IsVisible = function() return true end }
    assert(ClientE2E_CancelAuction("Moss Agate") and out == 2 and not ClientE2E_CancelAuction("Silk"))
end

-- The generated plans load, bind their keys and end by themselves when nothing happens.
local plans = 0
for _, file in ipairs(arg or {}) do
    dofile(file)
    local p = ClientE2EPlan
    dressed = p.watch.kept and 12 or nil
    run(p)
    for key in pairs(p.helpers) do
        assert(bound[key] == "ClientE2E" .. key and macros["ClientE2E" .. key] ~= "", file)
    end
    tick(p.seconds * 10 + 300)
    -- A plan that only waits needs nothing to happen, and in these empty bags every item is used up, and there is no pet.
    local waits = 0
    for _, step in ipairs(p.steps) do if step.cond == "wait" or step.cond == "consumed" or step.cond == "pet" and not step.on then waits = waits + 1 end end
    assert(has("ready|" .. p.character) and has("done|") and final == 1, file)
    assert(waits == #p.steps and shots == waits or shots < #p.steps, file)
    plans = plans + 1
end
print("ok, " .. plans .. " plans")
