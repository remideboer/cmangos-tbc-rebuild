-- Scarlet Commander Mograine (spec/05-domain/scripts/scarlet-monastery.md). The first time he only seems to die, and lies
-- there until Whitemane (whitemane.lua) has brought him back. The door and a lost fight: ScarletMonasteryInstance.
local CRUSADER_STRIKE, HAMMER_OF_JUSTICE = 14518, 5589
local RETRIBUTION_AURA, DIVINE_SHIELD, LAY_ON_HANDS = 8990, 642, 9257
local SCARLET_RESURRECTION = 9232 -- of Whitemane
local WHITEMANE = 3977
local CHAPEL = { 4299, 4300, 4301, 4302, 4303, 4540 } -- Chaplain, Wizard, Centurion, Champion, Abbot, Monk
local FAKE_DEATH_SOUND = 1326
local EMOTE_ROAR = 15

local function fight(self, strike_after, hammer_after, shield_after)
  local function strike()
    if self.data.down then return end
    if not self:cast(self:victim(), CRUSADER_STRIKE) then return false end
    self:after(math.random(6000, 15000), strike)
  end

  local function hammer()
    if self.data.down then return end
    if not self:cast(self:victim(), HAMMER_OF_JUSTICE) then return false end
    self:after(math.random(7000, 18500), hammer)
  end

  local function shield()
    if self.data.down then return end
    if self:health_pct() > 50 or not self:cast(self, DIVINE_SHIELD) then return false end
  end

  self:cast(self, RETRIBUTION_AURA)
  self:after(strike_after, strike)
  self:after(hammer_after, hammer)
  self:after(shield_after, shield)
end

local function rise(self)
  self:cannot_die(false)
  self:pose(POSE.STAND)
  self:yell("At your side, milady!", 5837)
  self:cast(self:find(WHITEMANE), LAY_ON_HANDS)
  self:after(500, function() self:emote(EMOTE_ROAR) end)
  self:after(2000, function()
    self.data.down = false
    self:fight_on()
    fight(self, math.random(6000, 15000), math.random(7000, 18500), 100)
  end)
end

creature("boss_scarlet_commander_mograine", {
  on_reset = function(self)
    self.data.down = false
    self:cannot_die(true)
  end,

  on_aggro = function(self)
    self:yell("Infidels! They must be purified!", 5835)
    self:call_help(80, CHAPEL)
    fight(self, 8400, 9600, 40000)
  end,

  on_last_stand = function(self)
    if not self:find(WHITEMANE) then
      self:cannot_die(false) -- nobody would bring him back
      return
    end
    self.data.down = true
    self:join_zone_combat()
    self:play_dead(FAKE_DEATH_SOUND)
    self:signal_dungeon("mograine_fallen")
  end,

  on_spell_hit = function(self, caster, spell)
    if spell == SCARLET_RESURRECTION and self.data.down and not self.data.raised then
      self.data.raised = true
      self:signal(caster, "raised")
      self:after(3000, function() self.data.raised = false rise(self) end)
    end
  end,

  on_signal = function(self, name)
    if name == "alone" then self:cannot_die(false) end
  end,

  on_kill = function(self, victim)
    if victim:is_player() then self:yell("Unworthy.", 5836) end
  end,
})
