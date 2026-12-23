-- Records what the player sees during one test and logs out. It judges nothing and presses nothing:
-- the runner sends real key messages and compares the record with the expectation.
-- The plan is a list of steps. The observer moves on when it sees the condition of a step and takes a picture;
-- the runner counts the pictures (jpg) to know which keys come next. One tga picture tells that the test is over.
local plan = ClientE2EPlan
if not plan then return end

local HISTORY = 1.0  -- seconds of rage and health kept, to know the state a cast started in
local SETTLE = 0.6   -- seconds after a hit in which the rage bar must have emptied
local PICTURE = 1.6  -- seconds between pictures: the file name has whole seconds, a second one would overwrite the first
local LOGOUT = 12    -- seconds after the end; meanwhile the server may refuse because of the combat
local lines, history, seen, facts = {}, {}, {}, {}
local started, ending, index, step, since
local owed, pictured, closed = 0, 0, false
local pending, hits, blow = nil, 0, nil
local first, lowest = 100, 100
local casting, kicked = nil, false

local function note(kind, text)
    -- A quote or backslash in a game text would make the record harder to read back.
    table.insert(lines, string.format("%.2f|%s|%s", GetTime() - (started or GetTime()), kind,
        (string.gsub(text, '["\\]', ""))))
end

-- A line only when something changed.
local function fact(kind, text)
    if facts[kind] ~= text then
        facts[kind] = text
        note(kind, text)
    end
end

-- Setup only: keys for selecting, starting the swing and chat commands. They work in combat because the macros
-- are fixed beforehand. The ability under test is pressed on the normal action bar.
local helpers = {}
for key, macro in pairs(plan.helpers or {}) do
    local button = CreateFrame("Button", "ClientE2E" .. key, UIParent, "SecureActionButtonTemplate")
    button:SetAttribute("type", "macro")
    button:SetAttribute("macrotext", macro)
    helpers[key] = button
    -- Now, because an enemy can attack during the login and in combat the client refuses it.
    SetOverrideBindingClick(button, true, key, "ClientE2E" .. key)
end

local function lit(button)
    -- The colour of the icon is what the player sees; stock UI darkens a button that cannot be used.
    local r, g, b = getglobal("ActionButton" .. button .. "Icon"):GetVertexColor()
    return r > 0.9 and g > 0.9 and b > 0.9
end

-- The message still goes to the window that the player sees.
local before, known = geterrorhandler(), {}
seterrorhandler(function(message)
    local text = string.gsub(tostring(message), "\\", "/")
    if not known[text] then
        known[text] = true
        note("lua", text)
    end
    return before(message)
end)

local function percent(unit)
    if not UnitExists(unit) or UnitHealthMax(unit) <= 0 then return 0 end
    local health = math.floor(UnitHealth(unit) * 100 / UnitHealthMax(unit) + 0.5)
    -- 0 means dead or missing. Some creatures stay at 1 health and go on fighting.
    return health == 0 and UnitHealth(unit) > 0 and 1 or health
end

local function flag(value) return value and 1 or 0 end

local function ready(button)
    local start = GetActionCooldown(button)
    return start == 0
end

-- True when a line of this kind with all these texts was written since the step began.
local function happened(kind, ...)
    for _, entry in ipairs(seen) do
        if entry.kind == kind then
            local all = true
            for i = 1, select("#", ...) do
                local text = select(i, ...)
                if text and not string.find(entry.text, text, 1, true) then all = false end
            end
            if all then return true end
        end
    end
    return false
end

local function event(kind, text)
    note(kind, text)
    table.insert(seen, { kind = kind, text = text })
end

local conditions = {
    target = function(s)
        if UnitName("target") == s.unit and percent("target") > 0 and percent("target") >= s.full
            and (not s.range or IsActionInRange(s.range) == 1) then
            first, lowest = percent("target"), percent("target")
            note("target", "health=" .. first)
            return true
        end
    end,
    damaged = function() return percent("target") > 0 and percent("target") < first end,
    lit = function(s) return percent("target") > 0 and lit(s.button) end,
    hits = function(s) return hits >= s.count end,
    -- Whole again after having been damaged.
    full = function(s) return lowest <= s.low and percent("target") >= 99 end,
    log = function(s) return happened("log", s.kind, s.spell, s.by, s.to) end,
    cast = function(s) return happened("cast", "succeeded;spell=" .. s.spell) end,
    chat = function(s) return happened("chat", s.text) end,
    error = function(s) return happened("error", s.text) end,
    unit = function(s) return UnitName(s.who) == s.unit end,
    -- The start of a test that uses up items.
    bags = function(s) return (not s.none or GetItemCount(s.none) == 0) and GetItemCount(s.item) >= s.atLeast end,
    made = function(s) return GetItemCount(s.item) > 0 end,
    hurt = function(s)
        return percent(s.who) > 0 and UnitHealth(s.who) < UnitHealthMax(s.who) and ready(s.button)
    end,
    kicked = function() return kicked end,
    healthy = function(s) return percent(s.who) >= s.full end,
    wait = function(s, now) return now - since >= s.wait end,
}

local function begin(now)
    index = index + 1
    step, since, seen, kicked = plan.steps[index], now, {}, false
    lowest = percent("target") > 0 and percent("target") or 100
    if step then note("step", step.name) end
end

local function finish(now)
    ending, step = now, nil
    note("done", "hits=" .. hits)
end

local function setupProblem(now, reason)
    note("setup", reason)
    finish(now)
end

local function advance(now)
    if conditions[step.cond](step, now) then
        note("met", step.name)
        owed = owed + 1
        local clear = step.clear and helpers[step.clear]
        -- One more press of the runner must not select another enemy.
        if clear and not InCombatLockdown() then clear:SetAttribute("macrotext", "") end
        begin(now)
        if not step then finish(now) end
    elseif now - since > step.seconds then
        note("timeout", step.name)
        if step.setup then
            setupProblem(now, string.format("%s (last target %s at %d%%)", step.setup, tostring(UnitName("target")), percent("target")))
        else
            finish(now)
        end
    end
end

local function sample(now)
    local rage, health = UnitMana("player"), percent("target")
    table.insert(history, { at = now, rage = rage, health = health })
    while history[1].at < now - HISTORY do table.remove(history, 1) end
    if pending then
        if rage < pending.after then pending.after = rage end
        if now - pending.at >= SETTLE then
            note("hit", string.format("health=%d;rage=%d;damage=%d;after=%d;crit=%d",
                pending.health, pending.rage, pending.damage, pending.after, pending.crit))
            pending = nil
            hits = hits + 1
        end
    end
    local watch = plan.watch
    if health > 0 and not ending then
        if watch.lit then fact("state", string.format("health=%d;rage=%d;lit=%d", health, rage, flag(lit(watch.lit)))) end
        lowest = math.min(lowest, health)
        -- Not while choosing: the key also passes damaged dummies.
        if watch.stayDamaged and index > 1 and lowest < 70 and health >= 90 then
            -- One that should have died is whole at once, and the fight goes on.
            local lethal = blow and watch.health and now - blow.at < 1.5 and blow.damage >= (blow.health - 1) / 100 * watch.health
            if lethal then lowest = health else return setupProblem(now, "dummy back at full health during the fight") end
        end
    end
    if watch.enemy and UnitName("target") == watch.enemy then
        fact("enemy", string.format("health=%d;dead=%d", health, flag(UnitIsDead("target"))))
    end
    if watch.melee then fact("melee", "near=" .. flag(IsActionInRange(watch.melee) == 1)) end
    if watch.own then fact("own", "health=" .. UnitHealth("player")) end
    if watch.position then
        local x, y = GetPlayerMapPosition("player")
        fact("position", string.format("x=%.0f;y=%.0f", x * 1000000, y * 1000000))
    end
    if watch.items then
        fact("items", string.format("used=%d;made=%d", GetItemCount(watch.items.used), GetItemCount(watch.items.made)))
    end
    if watch.forms then
        local names = {}
        for i = 1, GetNumShapeshiftForms() do
            local _, name = GetShapeshiftFormInfo(i)
            names[i] = tostring(name)
        end
        fact("forms", string.format("count=%d;names=%s", #names, table.concat(names, "/")))
    end
    -- The hand that asks for a target.
    if watch.log then fact("choose", tostring(flag(SpellIsTargeting()))) end
    if watch.aggro then fact("aggro", "on=" .. tostring(UnitName("targettargettarget"))) end
    if watch.bar then
        fact("bar", CastingBarFrame:IsVisible() and tostring(getglobal("CastingBarFrameText"):GetText()) or "hidden")
    end
    if UnitIsDeadOrGhost("player") and not ending then setupProblem(now, "the character died") end
end

-- Position of the critical flag after the amount, in the 2.4 combat log.
local CRITICAL = { SWING_DAMAGE = 6, SPELL_DAMAGE = 6, SPELL_HEAL = 2 }

local function combat(kind, source, sourceName, target, targetName, ...)
    local me = UnitGUID("player")
    local swing = string.sub(kind, 1, 5) == "SWING"
    local spell = swing and "Attack" or select(2, ...)
    local from = swing and 1 or 4
    if plan.spell and source == me and spell == plan.spell then
        if kind == "SPELL_DAMAGE" then
            local rage, health = 0, 0
            for _, h in ipairs(history) do
                rage, health = math.max(rage, h.rage), math.max(health, h.health)
            end
            pending = { at = GetTime(), rage = rage, after = UnitMana("player"), damage = select(from, ...), health = health,
                crit = flag((select(from + CRITICAL[kind] - 1, ...))) }
            blow = pending
        else
            -- For a failed cast the text after the spell is the reason.
            note("combat", kind .. " " .. tostring(kind == "SPELL_CAST_FAILED" and select(from, ...) or targetName))
        end
    end
    if not plan.watch.log or (source ~= me and target ~= me) then return end
    if CRITICAL[kind] then
        event("log", string.format("%s;spell=%s;by=%s;to=%s;amount=%d;crit=%d", kind, tostring(spell), tostring(sourceName),
            tostring(targetName), select(from, ...), flag((select(from + CRITICAL[kind] - 1, ...)))))
    elseif kind == "SWING_MISSED" or kind == "SPELL_MISSED" or kind == "SPELL_AURA_APPLIED" then
        event("log", string.format("%s;spell=%s;by=%s;to=%s", kind, tostring(spell), tostring(sourceName), tostring(targetName)))
        if kind == "SPELL_AURA_APPLIED" and spell == plan.watch.kick and target == me then
            -- The client may already have ended the cast bar, in the same moment.
            local during = casting and (not casting.ended or GetTime() - casting.ended < 0.3)
            event("kick", "casting=" .. flag(during))
            kicked = kicked or during
        end
    end
end

local CASTS = { UNIT_SPELLCAST_START = "start", UNIT_SPELLCAST_STOP = "stop", UNIT_SPELLCAST_SUCCEEDED = "succeeded",
    UNIT_SPELLCAST_FAILED = "failed", UNIT_SPELLCAST_INTERRUPTED = "interrupted" }

local events = CreateFrame("Frame")
local elapsed = 0
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("COMBAT_LOG_EVENT_UNFILTERED")
events:RegisterEvent("UI_ERROR_MESSAGE")
events:RegisterEvent("CHAT_MSG_SYSTEM")
for name in pairs(CASTS) do events:RegisterEvent(name) end
events:SetScript("OnEvent", function(_, name, ...)
    if name == "PLAYER_ENTERING_WORLD" then
        if started or UnitName("player") ~= plan.character then return end
        -- Not earlier: the client loads the previous record after this file has run.
        ClientE2EResult = { run = plan.run, lines = lines }
        started, index = GetTime(), 0
        if plan.watch.position then SetMapToCurrentZone() end
        note("ready", UnitName("player"))
        begin(started)
    elseif not started then
        return
    elseif name == "UI_ERROR_MESSAGE" then
        event("error", tostring((...)))
    elseif name == "CHAT_MSG_SYSTEM" then
        if plan.watch.chat then event("chat", tostring((...))) end
    elseif CASTS[name] then
        local unit, spell = ...
        if unit ~= "player" or not plan.watch.cast then return end
        event("cast", CASTS[name] .. ";spell=" .. tostring(spell))
        if CASTS[name] == "start" then
            casting = {}
        elseif casting and CASTS[name] ~= "failed" then
            -- "failed" also comes for a second press during the cast.
            casting.ended = casting.ended or GetTime()
        end
    else
        local _, kind, source, sourceName, _, target, targetName, _ = ...
        combat(kind, source, sourceName, target, targetName, select(9, ...))
    end
end)
events:SetScript("OnUpdate", function(_, delta)
    elapsed = elapsed + delta
    if not started or elapsed < 0.05 then return end
    elapsed = 0
    local now = GetTime()
    if owed > 0 and now - pictured >= PICTURE then
        owed, pictured = owed - 1, now
        Screenshot()
    elseif ending and not closed and now - pictured >= PICTURE then
        -- Another kind of file, because an early end must not look like the next step. The runner puts Config.wtf back.
        closed = true
        SetCVar("screenshotFormat", "tga")
        Screenshot()
    end
    sample(now)
    if step then
        if now - started > plan.seconds then
            note("timeout", step.name)
            finish(now)
        else
            advance(now)
        end
    elseif ending and not UnitAffectingCombat("player") and now - ending > LOGOUT then
        ending = now + 18 -- 30 s, longer than the logout countdown; retry only if the client is still here after that
        note("logout", "")
        Logout()
    end
end)
