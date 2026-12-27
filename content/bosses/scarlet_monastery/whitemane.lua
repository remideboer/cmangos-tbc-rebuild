-- High Inquisitor Whitemane (spec/05-domain/scripts/scarlet-monastery.md). She waits behind her door until Mograine
-- (mograine.lua) has fallen, and at half health she puts everyone to sleep and brings him back.
local HOLY_SMITE, HEAL, POWER_WORD_SHIELD = 9481, 12039, 22187
local DEEP_SLEEP, SCARLET_RESURRECTION, DOMINATE_MIND = 9256, 9232, 14515
local MOGRAINE = 3976
local CHAPEL = { 1163.113, 1398.857, 32.528 }
local EMOTE_SALUTE = 66

-- self.data.scene: waiting, coming, fighting, going (to Mograine), raising, raised, over

local function fighting(self)
  return self.data.scene == "fighting" or self.data.scene == "over"
end

local function pray(self)
  local function again()
    if self.data.scene ~= "raising" then return end
    self:cast(self:find(MOGRAINE), SCARLET_RESURRECTION)
    return false
  end

  self.data.scene = "raising"
  self:yell("Arise, my champion!", 5840)
  self:cast(self:find(MOGRAINE), SCARLET_RESURRECTION)
  self:after(2500, again) -- when something broke it off
end

local function go_to_mograine(self)
  local mograine = self:find(MOGRAINE)
  if not mograine then return false end
  self.data.scene = "going"
  self:stop_casting()
  self:cast(self, DEEP_SLEEP)
  self:stop_fighting()
  self:move_to(mograine, 2)
end

local function fight(self, heal_after, shield_after, smite_after)
  local function heal()
    if not fighting(self) then return end
    if not self:cast(self:wounded_friend(50, 1), HEAL) then return false end
    self:after(13000, heal)
  end

  local function shield()
    if not fighting(self) then return end
    if not self:cast(self, POWER_WORD_SHIELD) then return false end
    self:after(math.random(22000, 45000), shield)
  end

  local function smite()
    if not fighting(self) then return end
    if not self:cast(self:victim(), HOLY_SMITE) then return false end
    self:after(self:at_range() and math.random(2000, 3000) or math.random(3500, 8000), smite)
  end

  -- Whoever is charmed is no enemy for a while, so a last enemy would end the fight by it.
  local function dominate()
    if math.random(51) == 1 and self:random_enemy{ except_top = true }
        and self:cast(self:random_enemy{ players = true }, DOMINATE_MIND) then
      self:after(math.random(20000, 30000), dominate)
    else
      self:after(100, dominate)
    end
  end

  if self.data.scene == "fighting" then
    self:when_below(50, function() return go_to_mograine(self) end) -- goes before a heal that is due
  end
  self:fight_from(25, { HOLY_SMITE }, { melee_when_close = true })
  self:after(heal_after, heal)
  self:after(shield_after, shield)
  self:after(smite_after, smite)
  if self.data.scene == "over" then
    self:after(math.random(5000, 10000), dominate)
  end
end

creature("boss_high_inquisitor_whitemane", {
  on_reset = function(self)
    self.data.scene = "waiting"
    self:passive()
    self:cannot_die(true)
  end,

  on_signal = function(self, name)
    if name == "alone" then -- Mograine is dead: she fights like anybody else
      self.data.scene = "over"
      self:cannot_die(false)
      self:fight_on()
    elseif name == "mograine_fallen" then
      self.data.scene = "coming"
      self:yell("Mograine has fallen? You shall pay for this treachery!", 5838)
      self:move_to(CHAPEL[1], CHAPEL[2], CHAPEL[3])
    elseif name == "raised" and self.data.scene == "raising" then
      self.data.scene = "raised"
      self:after(1400, function() self:emote(EMOTE_SALUTE) end)
      self:after(3700, function()
        self.data.scene = "over"
        self:cannot_die(false)
        self:fight_on()
        fight(self, 13000, math.random(22000, 45000), math.random(2000, 3000))
      end)
    end
  end,

  on_arrive = function(self)
    if self.data.scene == "coming" then
      self:fight_on()
      self:join_zone_combat()
    elseif self.data.scene == "going" then
      self:face(self:find(MOGRAINE))
      self:after(3000, function() pray(self) end)
    end
  end,

  on_aggro = function(self)
    if self.data.scene == "coming" then
      self.data.scene = "fighting"
      self:fight_on()
    end
    if fighting(self) then fight(self, 10000, 15000, 100) end
  end,

  on_kill = function(self, victim)
    if victim:is_player() then self:yell("The Light has spoken!", 5839) end
  end,
})
