-- What happened in the game: the characters and what is theirs. This may never be lost; the content of the game is in
-- another database. Why it looks like this: docs/adr/0007 to 0014.
--
-- No column is NULL. What can be absent has a table of its own: no row means that it is not there.
-- Foreign keys are lines of their own: MySQL 8.0 silently ignores REFERENCES behind a column.
-- *_at is a time in milliseconds since 1970 (UTC), *_ms a duration. Money is copper. Nothing is UNSIGNED.
-- An *_id without a foreign key points to the content of the game, to a DBC of the client or to the login database.

-- Who can own items: a character, the auction house or the post office. Deleting a character is DELETE FROM owner:
-- everything that is only of that character goes with it.
CREATE TABLE owner (
  id INT PRIMARY KEY,  -- of a character: the low part of the GUID that the client sees
  kind VARCHAR(16) NOT NULL CHECK (kind IN ('character', 'auction_house', 'post_office'))
);
INSERT INTO owner (id, kind) VALUES (-1, 'auction_house'), (-2, 'post_office');

CREATE TABLE player_character (
  id INT PRIMARY KEY,
  account_id INT NOT NULL,
  race_id INT NOT NULL,
  class_id INT NOT NULL,
  gender INT NOT NULL,
  skin INT NOT NULL,
  face INT NOT NULL,
  hair_style INT NOT NULL,
  hair_color INT NOT NULL,
  facial_hair INT NOT NULL,
  level INT NOT NULL CHECK (level >= 1),
  xp INT NOT NULL,
  money INT NOT NULL CHECK (money >= 0),
  honor INT NOT NULL,
  map_id INT NOT NULL,
  area_id INT NOT NULL,
  x DOUBLE NOT NULL,
  y DOUBLE NOT NULL,
  z DOUBLE NOT NULL,
  facing DOUBLE NOT NULL,
  health INT NOT NULL,
  mana INT NOT NULL,
  energy INT NOT NULL,
  flags INT NOT NULL,  -- PLAYER_FLAGS of the client, such as being a ghost
  login_tasks INT NOT NULL,  -- bits: what has to happen at the next login, such as a new name
  intro_seen INT NOT NULL,
  heroic INT NOT NULL,  -- the chosen difficulty of dungeons
  action_bars INT NOT NULL,  -- bits: which extra bars the client shows
  stable_stalls INT NOT NULL,
  online INT NOT NULL,
  resting INT NOT NULL,  -- logged out in an inn or a city
  rested_xp DOUBLE NOT NULL,
  logged_out_at BIGINT NOT NULL,  -- or saved, while online
  FOREIGN KEY (id) REFERENCES owner(id) ON DELETE CASCADE
);
CREATE INDEX characters_of_account ON player_character(account_id);

-- Of the characters in play. A character that lost its name gets a new one at login.
CREATE TABLE character_name (
  character_id INT PRIMARY KEY,
  name VARCHAR(12) NOT NULL UNIQUE,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- Deleted by the player and kept for some time. Its name is free.
CREATE TABLE archived_character (
  character_id INT PRIMARY KEY,
  former_name VARCHAR(12) NOT NULL,
  deleted_at BIGINT NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- The cases of the name in Russian.
CREATE TABLE character_declined_name (
  character_id INT PRIMARY KEY,
  genitive VARCHAR(15) NOT NULL,
  dative VARCHAR(15) NOT NULL,
  accusative VARCHAR(15) NOT NULL,
  instrumental VARCHAR(15) NOT NULL,
  prepositional VARCHAR(15) NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- The inn of the Hearthstone.
CREATE TABLE character_home (
  character_id INT PRIMARY KEY,
  map_id INT NOT NULL,
  area_id INT NOT NULL,
  x DOUBLE NOT NULL,
  y DOUBLE NOT NULL,
  z DOUBLE NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_ammo (
  character_id INT PRIMARY KEY,
  item_kind_id INT NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- The bar with reputation: a number of the list of the client, not a faction id.
CREATE TABLE character_watched_faction (
  character_id INT PRIMARY KEY,
  list_index INT NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- No row: never paid for a reset.
CREATE TABLE character_talent_reset (
  character_id INT PRIMARY KEY,
  cost INT NOT NULL,
  reset_at BIGINT NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_spell (
  character_id INT NOT NULL,
  spell_id INT NOT NULL,
  PRIMARY KEY (character_id, spell_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_skill (
  character_id INT NOT NULL,
  skill_id INT NOT NULL,
  points INT NOT NULL,
  maximum INT NOT NULL,
  PRIMARY KEY (character_id, skill_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_action_button (
  character_id INT NOT NULL,
  button INT NOT NULL,
  action_type INT NOT NULL,  -- of the client: 0 spell, 64 macro, 128 item
  action_id INT NOT NULL,
  PRIMARY KEY (character_id, button),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_spell_cooldown (
  character_id INT NOT NULL,
  spell_id INT NOT NULL,
  ready_at BIGINT NOT NULL,
  PRIMARY KEY (character_id, spell_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- All spells of a category wait for the one that was used.
CREATE TABLE character_category_cooldown (
  character_id INT NOT NULL,
  category_id INT NOT NULL,
  spell_id INT NOT NULL,
  ready_at BIGINT NOT NULL,
  PRIMARY KEY (character_id, category_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_category_cooldown_item (  -- the item that was used, such as a potion
  character_id INT NOT NULL,
  category_id INT NOT NULL,
  item_kind_id INT NOT NULL,
  PRIMARY KEY (character_id, category_id),
  FOREIGN KEY (character_id, category_id) REFERENCES character_category_cooldown(character_id, category_id) ON DELETE CASCADE
);

-- Buffs and debuffs at logout.
CREATE TABLE character_aura (
  character_id INT NOT NULL,
  spell_id INT NOT NULL,
  caster_guid BIGINT NOT NULL,  -- the whole GUID: the caster can be a creature
  stacks INT NOT NULL,
  duration_ms INT NOT NULL,
  tick_ms INT NOT NULL,
  PRIMARY KEY (character_id, spell_id, caster_guid),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_aura_timer (  -- no row: it lasts until it is taken away
  character_id INT NOT NULL,
  spell_id INT NOT NULL,
  caster_guid BIGINT NOT NULL,
  remaining_ms INT NOT NULL,
  PRIMARY KEY (character_id, spell_id, caster_guid),
  FOREIGN KEY (character_id, spell_id, caster_guid)
    REFERENCES character_aura(character_id, spell_id, caster_guid) ON DELETE CASCADE
);

CREATE TABLE character_aura_charge (
  character_id INT NOT NULL,
  spell_id INT NOT NULL,
  caster_guid BIGINT NOT NULL,
  charges INT NOT NULL,
  PRIMARY KEY (character_id, spell_id, caster_guid),
  FOREIGN KEY (character_id, spell_id, caster_guid)
    REFERENCES character_aura(character_id, spell_id, caster_guid) ON DELETE CASCADE
);

CREATE TABLE character_aura_amount (  -- what each effect was worth when it was cast
  character_id INT NOT NULL,
  spell_id INT NOT NULL,
  caster_guid BIGINT NOT NULL,
  effect INT NOT NULL,
  amount INT NOT NULL,
  PRIMARY KEY (character_id, spell_id, caster_guid, effect),
  FOREIGN KEY (character_id, spell_id, caster_guid)
    REFERENCES character_aura(character_id, spell_id, caster_guid) ON DELETE CASCADE
);

CREATE TABLE character_reputation (
  character_id INT NOT NULL,
  faction_id INT NOT NULL,
  standing INT NOT NULL,
  flags INT NOT NULL,  -- bits of the client, such as at war
  PRIMARY KEY (character_id, faction_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_taxi_node (
  character_id INT NOT NULL,
  taxi_node_id INT NOT NULL,
  PRIMARY KEY (character_id, taxi_node_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_explored_area (
  character_id INT NOT NULL,
  area_bit INT NOT NULL,  -- AreaTable.dbc: AreaBit
  PRIMARY KEY (character_id, area_bit),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- The quest log.
CREATE TABLE character_quest (
  character_id INT NOT NULL,
  quest_id INT NOT NULL,
  state VARCHAR(16) NOT NULL CHECK (state IN ('active', 'complete', 'failed')),
  event_done INT NOT NULL,  -- the part of a quest that is no kill and no item, such as reaching a place
  PRIMARY KEY (character_id, quest_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_quest_progress (
  character_id INT NOT NULL,
  quest_id INT NOT NULL,
  kind VARCHAR(16) NOT NULL CHECK (kind IN ('objective', 'item')),
  slot INT NOT NULL CHECK (slot BETWEEN 1 AND 4),
  progress INT NOT NULL,
  PRIMARY KEY (character_id, quest_id, kind, slot),
  FOREIGN KEY (character_id, quest_id) REFERENCES character_quest(character_id, quest_id) ON DELETE CASCADE
);

CREATE TABLE character_finished_quest (
  character_id INT NOT NULL,
  quest_id INT NOT NULL,
  PRIMARY KEY (character_id, quest_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- Done on that day. With the day beside it, a server that was off at the reset does not keep a quest closed.
CREATE TABLE character_daily_quest (
  character_id INT NOT NULL,
  quest_id INT NOT NULL,
  quest_day INT NOT NULL,
  PRIMARY KEY (character_id, quest_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- Friends and ignored players.
CREATE TABLE character_contact (
  character_id INT NOT NULL,
  contact_id INT NOT NULL,
  flags INT NOT NULL,  -- bits: 1 friend, 2 ignored
  note VARCHAR(48) NOT NULL,
  PRIMARY KEY (character_id, contact_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE,
  FOREIGN KEY (contact_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- What the client keeps on the server, such as key bindings and macros.
CREATE TABLE character_client_setting (
  character_id INT NOT NULL,
  type_id INT NOT NULL,
  saved_at BIGINT NOT NULL,
  content MEDIUMBLOB NOT NULL,
  PRIMARY KEY (character_id, type_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE account_client_setting (
  account_id INT NOT NULL,
  type_id INT NOT NULL,
  saved_at BIGINT NOT NULL,
  content MEDIUMBLOB NOT NULL,
  PRIMARY KEY (account_id, type_id)
);

CREATE TABLE account_tutorial (  -- the tips of the client that were seen
  account_id INT NOT NULL,
  tutorial_id INT NOT NULL,
  PRIMARY KEY (account_id, tutorial_id)
);

CREATE TABLE character_pet (
  character_id INT NOT NULL,
  number INT NOT NULL,  -- 0 is the own pet of now; a stabled one has the number of its stall
  creature_id INT NOT NULL,
  place VARCHAR(16) NOT NULL CHECK (place IN ('with_owner', 'stabled', 'away')),
  pet_type INT NOT NULL,  -- 0 of a warlock, 1 of a hunter
  level INT NOT NULL,
  xp INT NOT NULL,
  health INT NOT NULL,  -- 0: dead
  power INT NOT NULL,
  happiness INT NOT NULL,
  reaction INT NOT NULL,  -- 0 passive, 1 defensive, 2 aggressive
  loyalty INT NOT NULL,
  loyalty_points INT NOT NULL,
  loyalty_xp INT NOT NULL,
  training_points INT NOT NULL,
  can_rename INT NOT NULL,
  PRIMARY KEY (character_id, number),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE character_pet_name (
  character_id INT NOT NULL,
  number INT NOT NULL,
  name VARCHAR(100) NOT NULL,
  PRIMARY KEY (character_id, number),
  FOREIGN KEY (character_id, number) REFERENCES character_pet(character_id, number) ON DELETE CASCADE
);

CREATE TABLE character_pet_training_reset (  -- no row: never paid to make it forget
  character_id INT NOT NULL,
  number INT NOT NULL,
  cost INT NOT NULL,
  reset_at BIGINT NOT NULL,
  PRIMARY KEY (character_id, number),
  FOREIGN KEY (character_id, number) REFERENCES character_pet(character_id, number) ON DELETE CASCADE
);

CREATE TABLE character_pet_spell (
  character_id INT NOT NULL,
  number INT NOT NULL,
  spell_id INT NOT NULL,
  PRIMARY KEY (character_id, number, spell_id),
  FOREIGN KEY (character_id, number) REFERENCES character_pet(character_id, number) ON DELETE CASCADE
);

CREATE TABLE character_pet_button (  -- no rows: the first bar of its kind
  character_id INT NOT NULL,
  number INT NOT NULL,
  button INT NOT NULL,
  action_type INT NOT NULL,  -- of the client: a command, a reaction, or a spell with autocast on or off
  action_id INT NOT NULL,
  PRIMARY KEY (character_id, number, button),
  FOREIGN KEY (character_id, number) REFERENCES character_pet(character_id, number) ON DELETE CASCADE
);

-- An item has one owner, and place says which one table holds where it is. That table repeats place, so a row in a
-- second table is refused. An item without a place cannot be refused: the server looks for those at the start.
CREATE TABLE item (
  id INT PRIMARY KEY,
  owner_id INT NOT NULL,
  place VARCHAR(16) NOT NULL CHECK (place IN ('carried', 'in_bag', 'mail', 'auction')),
  item_kind_id INT NOT NULL,
  stack INT NOT NULL CHECK (stack >= 1),
  durability INT NOT NULL,
  bound INT NOT NULL,
  UNIQUE (id, owner_id, place),
  UNIQUE (id, owner_id),
  UNIQUE (id, place),
  FOREIGN KEY (owner_id) REFERENCES owner(id) ON DELETE CASCADE
);

CREATE TABLE item_carried (  -- worn, in the backpack or in the bank
  item_id INT PRIMARY KEY,
  owner_id INT NOT NULL,
  place VARCHAR(16) NOT NULL DEFAULT 'carried' CHECK (place = 'carried'),
  slot INT NOT NULL,  -- from 1000 on: there was no room for it, it gets a free slot at login
  UNIQUE (owner_id, slot),
  FOREIGN KEY (item_id, owner_id, place) REFERENCES item(id, owner_id, place) ON DELETE CASCADE
);

CREATE TABLE item_in_bag (  -- the bag has the same owner
  item_id INT PRIMARY KEY,
  owner_id INT NOT NULL,
  place VARCHAR(16) NOT NULL DEFAULT 'in_bag' CHECK (place = 'in_bag'),
  bag_id INT NOT NULL,
  slot INT NOT NULL,
  UNIQUE (bag_id, slot),
  FOREIGN KEY (item_id, owner_id, place) REFERENCES item(id, owner_id, place) ON DELETE CASCADE,
  FOREIGN KEY (bag_id, owner_id) REFERENCES item(id, owner_id) ON DELETE CASCADE
);

CREATE TABLE item_enchantment (
  item_id INT NOT NULL,
  slot INT NOT NULL,  -- 0 for good, 1 for a while, 2 to 4 the gems, 5 the bonus of the sockets
  enchantment_id INT NOT NULL,
  PRIMARY KEY (item_id, slot),
  FOREIGN KEY (item_id) REFERENCES item(id) ON DELETE CASCADE
);

CREATE TABLE item_enchantment_timer (
  item_id INT NOT NULL,
  slot INT NOT NULL,
  remaining_ms INT NOT NULL,
  PRIMARY KEY (item_id, slot),
  FOREIGN KEY (item_id, slot) REFERENCES item_enchantment(item_id, slot) ON DELETE CASCADE
);

CREATE TABLE item_spell_charge (  -- a negative number: the item is used up with its last charge
  item_id INT NOT NULL,
  slot INT NOT NULL,
  charges INT NOT NULL,
  PRIMARY KEY (item_id, slot),
  FOREIGN KEY (item_id) REFERENCES item(id) ON DELETE CASCADE
);

CREATE TABLE item_random_property (  -- such as "of the Bear"
  item_id INT PRIMARY KEY,
  random_property_id INT NOT NULL,
  FOREIGN KEY (item_id) REFERENCES item(id) ON DELETE CASCADE
);

-- An ordinary letter is owned by its receiver. A cash-on-delivery parcel is owned by the post office, because it also
-- concerns the sender: it stays when one of them goes.
CREATE TABLE mail (
  id INT PRIMARY KEY,
  owner_id INT NOT NULL,
  sender_kind VARCHAR(16) NOT NULL CHECK (sender_kind IN ('character', 'auction_house', 'creature', 'object', 'item')),
  subject VARCHAR(255) NOT NULL,
  body TEXT NOT NULL,
  money INT NOT NULL CHECK (money >= 0),
  stationery_id INT NOT NULL,
  flags INT NOT NULL,  -- bits: 1 read, 2 returned, 4 copied, 8 payment for a parcel
  deliver_at BIGINT NOT NULL,
  expires_at BIGINT NOT NULL,
  UNIQUE (id, owner_id),
  FOREIGN KEY (owner_id) REFERENCES owner(id) ON DELETE CASCADE
);

CREATE TABLE mail_item (  -- the item has the same owner as the letter
  item_id INT PRIMARY KEY,
  owner_id INT NOT NULL,
  place VARCHAR(16) NOT NULL DEFAULT 'mail' CHECK (place = 'mail'),
  mail_id INT NOT NULL,
  FOREIGN KEY (item_id, owner_id, place) REFERENCES item(id, owner_id, place) ON DELETE CASCADE,
  FOREIGN KEY (mail_id, owner_id) REFERENCES mail(id, owner_id) ON DELETE CASCADE
);

CREATE TABLE mail_from_character (  -- no row with kind 'character': the sender is gone
  mail_id INT PRIMARY KEY,
  character_id INT NOT NULL,
  FOREIGN KEY (mail_id) REFERENCES mail(id) ON DELETE CASCADE,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE mail_from_world (  -- of the other kinds: the house, or the creature, object or item of the content
  mail_id INT PRIMARY KEY,
  sender_id INT NOT NULL,
  FOREIGN KEY (mail_id) REFERENCES mail(id) ON DELETE CASCADE
);

CREATE TABLE mail_from_template (  -- the client has the text
  mail_id INT PRIMARY KEY,
  template_id INT NOT NULL,
  FOREIGN KEY (mail_id) REFERENCES mail(id) ON DELETE CASCADE
);

CREATE TABLE parcel (  -- cash on delivery
  mail_id INT PRIMARY KEY,
  price INT NOT NULL CHECK (price > 0),
  FOREIGN KEY (mail_id) REFERENCES mail(id) ON DELETE CASCADE
);

CREATE TABLE parcel_receiver (  -- no row: the receiver is gone
  mail_id INT PRIMARY KEY,
  character_id INT NOT NULL,
  FOREIGN KEY (mail_id) REFERENCES parcel(mail_id) ON DELETE CASCADE,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE auction (  -- the item is owned by the auction house as long as it runs
  id INT PRIMARY KEY,
  house_id INT NOT NULL,
  item_id INT NOT NULL UNIQUE,
  place VARCHAR(16) NOT NULL DEFAULT 'auction' CHECK (place = 'auction'),
  start_bid INT NOT NULL,
  deposit INT NOT NULL,
  ends_at BIGINT NOT NULL,
  FOREIGN KEY (item_id, place) REFERENCES item(id, place) ON DELETE RESTRICT
);

CREATE TABLE auction_seller (  -- no row: the seller is gone, the proceeds lapse
  auction_id INT PRIMARY KEY,
  character_id INT NOT NULL,
  FOREIGN KEY (auction_id) REFERENCES auction(id) ON DELETE CASCADE,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE auction_buyout (
  auction_id INT PRIMARY KEY,
  price INT NOT NULL CHECK (price > 0),
  FOREIGN KEY (auction_id) REFERENCES auction(id) ON DELETE CASCADE
);

CREATE TABLE auction_bid (  -- the highest
  auction_id INT PRIMARY KEY,
  amount INT NOT NULL CHECK (amount > 0),
  FOREIGN KEY (auction_id) REFERENCES auction(id) ON DELETE CASCADE
);

CREATE TABLE auction_bidder (  -- a bid without this row: the bidder is gone
  auction_id INT PRIMARY KEY,
  character_id INT NOT NULL,
  FOREIGN KEY (auction_id) REFERENCES auction_bid(auction_id) ON DELETE CASCADE,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- Only of this server: companions, the Hero class and the habitats of WorldSim.

CREATE TABLE companion_seat (  -- the party that an account saved
  account_id INT NOT NULL,
  slot INT NOT NULL,  -- -1 is the character that was being played
  character_id INT NOT NULL UNIQUE,
  role VARCHAR(16) NOT NULL CHECK (role IN ('tank', 'healer', 'dps')),
  PRIMARY KEY (account_id, slot),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- The points that a Hero put into stats.
CREATE TABLE hero (
  character_id INT PRIMARY KEY,
  unspent INT NOT NULL,
  strength INT NOT NULL,
  agility INT NOT NULL,
  stamina INT NOT NULL,
  intellect INT NOT NULL,
  spirit INT NOT NULL,
  resets INT NOT NULL,
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

-- The tiers that a Hero bought from the trainers of each class.
CREATE TABLE hero_trainer_tier (
  character_id INT NOT NULL,
  class_id INT NOT NULL,
  tier INT NOT NULL,
  PRIMARY KEY (character_id, class_id),
  FOREIGN KEY (character_id) REFERENCES player_character(id) ON DELETE CASCADE
);

CREATE TABLE habitat (
  name VARCHAR(64) PRIMARY KEY,
  next_return_ms BIGINT NOT NULL,  -- counted from saved_at
  saved_at BIGINT NOT NULL
);

CREATE TABLE habitat_missing (  -- killed, and not back yet
  habitat VARCHAR(64) NOT NULL,
  spawn_id INT NOT NULL,
  PRIMARY KEY (habitat, spawn_id),
  FOREIGN KEY (habitat) REFERENCES habitat(name) ON DELETE CASCADE
);
