-- The tables that this server adds to the characters database of CMaNGOS. Older versions of the server made them while
-- the game ran, so they can be there already, and two of them without their last column.

CREATE TABLE IF NOT EXISTS character_tutorial (
  account INT UNSIGNED NOT NULL PRIMARY KEY,
  tut0 INT UNSIGNED NOT NULL DEFAULT 0,
  tut1 INT UNSIGNED NOT NULL DEFAULT 0,
  tut2 INT UNSIGNED NOT NULL DEFAULT 0,
  tut3 INT UNSIGNED NOT NULL DEFAULT 0,
  tut4 INT UNSIGNED NOT NULL DEFAULT 0,
  tut5 INT UNSIGNED NOT NULL DEFAULT 0,
  tut6 INT UNSIGNED NOT NULL DEFAULT 0,
  tut7 INT UNSIGNED NOT NULL DEFAULT 0
);

-- The points that a Hero put into stats.
CREATE TABLE IF NOT EXISTS character_hero_stats (
  guid INT PRIMARY KEY,
  unspent INT NOT NULL,
  str INT NOT NULL,
  agi INT NOT NULL,
  sta INT NOT NULL,
  inte INT NOT NULL,
  spi INT NOT NULL,
  reset_count INT NOT NULL DEFAULT 0
);
ALTER TABLE character_hero_stats ADD COLUMN reset_count INT NOT NULL DEFAULT 0;

-- The tiers that a Hero bought from the trainers of each class.
CREATE TABLE IF NOT EXISTS character_hero_trainer_tier (
  guid INT NOT NULL,
  class INT NOT NULL,
  tier INT NOT NULL,
  PRIMARY KEY (guid, class)
);

-- quest_day keeps a daily quest from staying closed when the server was off at the reset.
CREATE TABLE IF NOT EXISTS character_daily_quest (
  guid INT NOT NULL,
  quest INT NOT NULL,
  quest_day INT NOT NULL,
  PRIMARY KEY (guid, quest)
);

-- The party of companions, one row per seat; slot -1 is the character that was being played.
CREATE TABLE IF NOT EXISTS account_companion_party (
  account INT NOT NULL,
  slot INT NOT NULL,
  name VARCHAR(12) NOT NULL,
  role VARCHAR(8) NOT NULL DEFAULT 'DPS',
  PRIMARY KEY (account, slot)
);
ALTER TABLE account_companion_party ADD COLUMN role VARCHAR(8) NOT NULL DEFAULT 'DPS';

-- How far each WorldSim habitat is from its full number of animals.
CREATE TABLE IF NOT EXISTS worldsim_habitat (
  id VARCHAR(64) NOT NULL PRIMARY KEY,
  missing TEXT NOT NULL,
  next_in_ms BIGINT NOT NULL,
  saved_at_ms BIGINT NOT NULL
);
