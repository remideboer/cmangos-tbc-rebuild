-- What every script file sees besides the standard library: creature{}, print, EMOTE, TEXT_EMOTE and POSE.
-- Loaded once per ScriptProgram, before the files. __host, __define and __log come from LuavaProgram.
local host, define, log = __host, __define, __log
__host, __define, __log = nil, nil, nil

local Unit, Npc = {}, {}
Unit.__index, Npc.__index = Unit, Npc
Unit.__eq = function(a, b) return host(a._h, "same", b._h) end
Unit.__metatable, Npc.__metatable = false, false

local function wrap(v)
  if type(v) == "userdata" then return setmetatable({ _h = v }, Unit) end
  return v
end

local function plain(v)
  if type(v) == "table" then return rawget(v, "_h") or v end
  return v
end

local function method(name)
  return function(self, a, b, c)
    local handle = type(self) == "table" and rawget(self, "_h")
    if not handle then error("write a colon before " .. name .. ", as in self:" .. name .. "()", 2) end
    local result, problem = host(handle, name, plain(a), plain(b), plain(c))
    if problem then error(problem, 2) end
    return wrap(result)
  end
end

for name in __npc_methods:gmatch("%S+") do Npc[name] = method(name) end
for name in __unit_methods:gmatch("%S+") do Npc[name] = method(name); Unit[name] = method(name) end

local events = {}
for name in __events:gmatch("%S+") do events[name] = true end
__npc_methods, __unit_methods, __events = nil, nil, nil

local npcs = {}

function creature(key, script)
  if math.type(key) ~= "integer" and type(key) ~= "string" or key == "" then
    error("creature: argument 1 must be an entry or a ScriptName", 2)
  end
  if type(script) ~= "table" then error("creature: argument 2 must be a table with functions", 2) end
  local heard = {}
  for name, value in pairs(script) do
    if events[name] then
      if type(value) ~= "function" then error("creature: " .. name .. " must be a function", 2) end
      heard[#heard + 1] = name
    elseif name ~= "replaces" then
      error("creature: unknown event " .. tostring(name), 2)
    elseif type(value) ~= "boolean" then
      error("creature: replaces must be true or false", 2)
    end
  end
  local problem = define(key, script.replaces == true, table.concat(heard, " "))
  if problem then error(problem, 2) end
  npcs[key] = script
end

function print(...)
  local parts = table.pack(...)
  for i = 1, parts.n do parts[i] = tostring(parts[i]) end
  log(table.concat(parts, "\t"))
end

-- Emotes.dbc: what the NPC plays.
EMOTE = { TALK = 1, BOW = 2, WAVE = 3, CHEER = 4, EXCLAMATION = 5, QUESTION = 6, LAUGH = 11, ROAR = 15, KNEEL = 16,
  CRY = 18, POINT = 25, SALUTE = 66 }
-- EmotesText.dbc: what a player typed.
TEXT_EMOTE = { BOW = 17, CHEER = 21, DANCE = 34, HELLO = 55, KNEEL = 59, LAUGH = 60, RUDE = 77, SALUTE = 78, THANK = 97,
  WAVE = 101 }

-- What an NPC does with its body.
POSE = { STAND = 0, SIT = 1, SLEEP = 3, DEAD = 7, KNEEL = 8 }

-- Entry points of LuavaProgram; the files run in a table of their own, so they cannot replace these.
function __environment() return setmetatable({}, { __index = _G, __metatable = false }) end
function __start(file) file() end
function __open(handle) return setmetatable({ _h = handle, data = {} }, Npc) end
function __fire(key, event, self, a, b) npcs[key][event](self, wrap(a), wrap(b)) end
function __run(fn) return fn() end
