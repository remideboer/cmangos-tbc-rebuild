-- Herod, the Scarlet Champion of the armory (spec/05-domain/scripts/scarlet-monastery.md).
-- His trainees come from the script of the dungeon, ScarletMonasteryInstance.
local RUSHING_CHARGE, CLEAVE, WHIRLWIND, ENRAGE = 8260, 15496, 8989, 8269

creature("boss_herod", {
  on_aggro = function(self)
    local function cleave()
      if not self:cast(self:victim(), CLEAVE) then return false end
      self:after(math.random(7500, 17500), cleave)
    end

    local function whirlwind()
      if not self:cast(self, WHIRLWIND) then return false end
      self:yell("Blades of light!", 5832)
      self:after(math.random(15000, 25000), whirlwind)
    end

    self:yell("Ah - I've been waiting for a real challenge!", 5830)
    self:cast(self, RUSHING_CHARGE)
    self:when_below(30, function()
      if not self:cast(self, ENRAGE) then return false end
      self:text_emote("%s becomes enraged!")
      self:yell("Light, give me strength!", 5833)
    end)
    self:after(7500, cleave)
    self:after(14500, whirlwind)
  end,

  on_kill = function(self, victim)
    if victim:is_player() then self:yell("Is that all?", 5831) end
  end,
})
