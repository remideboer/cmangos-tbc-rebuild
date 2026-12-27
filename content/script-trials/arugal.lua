-- Archmage Arugal of Shadowfang Keep, a trial next to the Java version (spec/05-domain/scripts/shadowfang-keep.md).
-- The server does not read this directory. To play it: copy this file to content/scripts and type .reload scripts.
local VOID_BOLT, THUNDERSHOCK, CURSE = 7588, 7803, 7621
local UPPER_LEDGE = 2
local SHADOW_PORT = { 7586, 7587, 7136 } -- to the spawn ledge, the upper ledge and the stairs

creature("boss_arugal", {
  replaces = true,

  on_aggro = function(self, enemy)
    local place = 1

    local function bolt()
      if not self:cast(self:victim(), VOID_BOLT) then return false end
      self:after(math.random(2900, 4800), bolt)
    end

    local function shock()
      if not self:in_melee(self:victim()) or not self:cast_around(THUNDERSHOCK, 5) then return false end
      self:after(math.random(30000, 38000), shock)
    end

    local function curse()
      if not self:cast(self:random_enemy{ except_top = true }, CURSE) then return false end
      self:yell("Release your rage!", 5797)
      self:after(math.random(20000, 35000), curse)
    end

    -- Staying on the upper ledge is allowed, so that he never leaves the tank alone for long.
    local function port()
      local next = math.random(#SHADOW_PORT)
      if next == place and place ~= UPPER_LEDGE then
        self:after(math.random(10000, 15000), port)
        return
      end
      self:stop_casting()
      if not self:cast(self, SHADOW_PORT[next]) then return false end
      place = next
      self:after(next == UPPER_LEDGE and math.random(2000, 2200) or math.random(48000, 55000), port)
    end

    self:fight_from(50, { VOID_BOLT, THUNDERSHOCK })
    self:yell("You, too, shall serve!", 5793)
    self:cast(enemy, VOID_BOLT)
    self:after(1000, bolt)
    self:after(1000, shock)
    self:after(math.random(20000, 30000), curse)
    self:after(math.random(22000, 26000), port)
  end,

  on_kill = function(self, victim)
    if victim:is_player() then self:yell("Another falls!", 5795) end
  end,
})
