-- Lua 5.1, from this folder: lua5.1 check.lua (or texluajit). Exercises the observer against a small fake client.
local now, rage, health, color, combat, logouts, shots, name, range, macro
local onEvent, onUpdate, bound
function GetTime() return now end
function UnitName(unit) if unit == "player" then return "Execute" end return name end
function UnitGUID() return "P" end
function UnitMana() return rage end
function UnitHealth() return health end
function UnitHealthMax() return 100 end
function UnitExists() return name ~= nil end
function UnitAffectingCombat() return combat end
function IsActionInRange(slot) assert(slot == 4) return range end
function Screenshot() shots = shots + 1 end
function Logout() logouts = logouts + 1 end
function SetOverrideBindingClick(_, _, key, button) bound[key] = button end
function getglobal(frame)
    assert(frame == "ActionButton4Icon")
    return { GetVertexColor = function() return color, color, color end }
end
function CreateFrame()
    return { RegisterEvent = function() end,
        SetAttribute = function(_, key, value) if key == "macrotext" then macro = value end end,
        SetScript = function(_, s, fn) if s == "OnEvent" then onEvent = fn else onUpdate = fn end end }
end
local function tick(n) for _ = 1, n or 1 do now = now + 0.1; onUpdate(nil, 0.1) end end
local function log(kind, amount) onEvent(nil, "COMBAT_LOG_EVENT_UNFILTERED", 0, kind, "P", "Execute", 0, "T", "Dummy", 0, 20647, "Execute", 1, amount) end
local function hit(amount) log("SPELL_DAMAGE", amount) end
local function has(text)
    for _, l in ipairs(ClientE2EResult.lines) do if l:find(text, 1, true) then return true end end
end
local function load(plan)
    now, rage, health, color, combat, logouts, shots, name, range, macro = 100, 60, 100, 0.4, true, 0, 0, nil, 0, nil
    onEvent, onUpdate, bound = nil, nil, {}
    ClientE2EPlan = plan and { run = "r1", character = "Execute", target = "Dummy", button = 4, spell = "Execute",
        hits = 2, seconds = 60, full = 90, chooseSeconds = 30, swingSeconds = 15, startKey = "F9" }
    ClientE2EResult = nil
    dofile("ClientE2E/ClientE2E.lua")
    if plan then onEvent(nil, "PLAYER_ENTERING_WORLD") end
end
local function choose() name, range = "Dummy", 1; tick() end

load(false)
assert(not onEvent and not ClientE2EResult, "idle without a plan")

-- A whole fight.
load(true)
ClientE2EResult = { run = "old", lines = {} }
load(true)
assert(ClientE2EResult.run == "r1" and bound.F9 == "ClientE2EStart" and macro == "/targetenemy")
name, range = "Guard", 1; tick(3)
assert(macro == "/targetenemy", "another enemy")
name, range = "Dummy", 0; tick(3)
assert(macro == "/targetenemy", "a dummy out of range")
range, health = 1, 40; tick(3)
assert(macro == "/targetenemy" and not has("target|"), "a damaged dummy")
health = 100; choose()
assert(macro == "/startattack" and has("target|health=100"))
tick()
assert(has("health=100;rage=60;lit=0") and shots == 0)
log("SPELL_CAST_FAILED", "You can't do that yet")
assert(has("combat|SPELL_CAST_FAILED You can't do that yet"))
health = 60; tick()
health, color = 19, 1; tick(12)
assert(has("health=19;rage=60;lit=1") and shots == 1)
rage = 0; hit(260); tick(8)
assert(has("hit|health=19;rage=60;damage=260;after=0"))
rage = 20; tick(12); rage = 0; hit(140); tick(8)
assert(has("hit|health=19;rage=20;damage=140;after=0"), "rage before the second hit")
assert(has("done|hits=2") and shots == 2)
health = 100; tick(130)
assert(logouts == 0 and shots == 2 and not has("setup|"), "no logout in combat; a reset after the end is normal")
combat = false; tick(2)
assert(logouts == 1)
tick(250); assert(logouts == 1, "the countdown is left alone")

-- Setup problems end the run quickly, with a reason and two pictures as the signal for the runner.
load(true); tick(310)
assert(has("setup|no whole dummy in melee range") and has("done|hits=0"))
tick(20); assert(shots == 2)

load(true); choose(); tick(160)
assert(has("setup|no swing landed on the dummy"))
tick(20); assert(shots == 2)

load(true); choose(); health = 60; tick(5); health = 100; tick(2)
assert(has("setup|dummy back at full health during the fight"))
tick(20); assert(shots == 2)
print("ok")
