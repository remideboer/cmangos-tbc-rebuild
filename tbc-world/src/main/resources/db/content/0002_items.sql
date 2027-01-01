-- What kinds of item there are. docs/content-database.md
-- No row in a table means that the item does not have it. ItemTables has the same tables in Java.

CREATE TABLE item_category (  -- "Weapon, One-Handed Axe": the numbers are those of the client
  class_number INT NOT NULL,
  subclass_number INT NOT NULL,
  class_name VARCHAR(40) NOT NULL,
  name VARCHAR(60) NOT NULL,
  PRIMARY KEY (class_number, subclass_number)
);

INSERT INTO item_category (class_number, subclass_number, class_name, name) VALUES
  (0, 0, 'Consumable', 'Consumable'),
  (0, 1, 'Consumable', 'Potion'),
  (0, 2, 'Consumable', 'Elixir'),
  (0, 3, 'Consumable', 'Flask'),
  (0, 4, 'Consumable', 'Scroll'),
  (0, 5, 'Consumable', 'Food & Drink'),
  (0, 6, 'Consumable', 'Item Enhancement'),
  (0, 7, 'Consumable', 'Bandage'),
  (0, 8, 'Consumable', 'Other'),
  (1, 0, 'Container', 'Bag'),
  (1, 1, 'Container', 'Soul Bag'),
  (1, 2, 'Container', 'Herb Bag'),
  (1, 3, 'Container', 'Enchanting Bag'),
  (1, 4, 'Container', 'Engineering Bag'),
  (1, 5, 'Container', 'Gem Bag'),
  (1, 6, 'Container', 'Mining Bag'),
  (1, 7, 'Container', 'Leatherworking Bag'),
  (2, 0, 'Weapon', 'One-Handed Axe'),
  (2, 1, 'Weapon', 'Two-Handed Axe'),
  (2, 2, 'Weapon', 'Bow'),
  (2, 3, 'Weapon', 'Gun'),
  (2, 4, 'Weapon', 'One-Handed Mace'),
  (2, 5, 'Weapon', 'Two-Handed Mace'),
  (2, 6, 'Weapon', 'Polearm'),
  (2, 7, 'Weapon', 'One-Handed Sword'),
  (2, 8, 'Weapon', 'Two-Handed Sword'),
  (2, 9, 'Weapon', 'Obsolete'),
  (2, 10, 'Weapon', 'Staff'),
  (2, 11, 'Weapon', 'Exotic'),
  (2, 12, 'Weapon', 'Two-Handed Exotic'),
  (2, 13, 'Weapon', 'Fist Weapon'),
  (2, 14, 'Weapon', 'Miscellaneous'),
  (2, 15, 'Weapon', 'Dagger'),
  (2, 16, 'Weapon', 'Thrown'),
  (2, 17, 'Weapon', 'Spear'),
  (2, 18, 'Weapon', 'Crossbow'),
  (2, 19, 'Weapon', 'Wand'),
  (2, 20, 'Weapon', 'Fishing Pole'),
  (3, 0, 'Gem', 'Red'),
  (3, 1, 'Gem', 'Blue'),
  (3, 2, 'Gem', 'Yellow'),
  (3, 3, 'Gem', 'Purple'),
  (3, 4, 'Gem', 'Green'),
  (3, 5, 'Gem', 'Orange'),
  (3, 6, 'Gem', 'Meta'),
  (3, 7, 'Gem', 'Simple'),
  (3, 8, 'Gem', 'Prismatic'),
  (4, 0, 'Armor', 'Miscellaneous'),
  (4, 1, 'Armor', 'Cloth'),
  (4, 2, 'Armor', 'Leather'),
  (4, 3, 'Armor', 'Mail'),
  (4, 4, 'Armor', 'Plate'),
  (4, 5, 'Armor', 'Buckler'),
  (4, 6, 'Armor', 'Shield'),
  (4, 7, 'Armor', 'Libram'),
  (4, 8, 'Armor', 'Idol'),
  (4, 9, 'Armor', 'Totem'),
  (5, 0, 'Reagent', 'Reagent'),
  (6, 0, 'Projectile', 'Wand'),
  (6, 1, 'Projectile', 'Bolt'),
  (6, 2, 'Projectile', 'Arrow'),
  (6, 3, 'Projectile', 'Bullet'),
  (6, 4, 'Projectile', 'Thrown'),
  (7, 0, 'Trade Goods', 'Trade Goods'),
  (7, 1, 'Trade Goods', 'Parts'),
  (7, 2, 'Trade Goods', 'Explosives'),
  (7, 3, 'Trade Goods', 'Devices'),
  (7, 4, 'Trade Goods', 'Jewelcrafting'),
  (7, 5, 'Trade Goods', 'Cloth'),
  (7, 6, 'Trade Goods', 'Leather'),
  (7, 7, 'Trade Goods', 'Metal & Stone'),
  (7, 8, 'Trade Goods', 'Meat'),
  (7, 9, 'Trade Goods', 'Herb'),
  (7, 10, 'Trade Goods', 'Elemental'),
  (7, 11, 'Trade Goods', 'Other'),
  (7, 12, 'Trade Goods', 'Enchanting'),
  (7, 13, 'Trade Goods', 'Materials'),
  (8, 0, 'Generic', 'Generic'),
  (9, 0, 'Recipe', 'Book'),
  (9, 1, 'Recipe', 'Leatherworking'),
  (9, 2, 'Recipe', 'Tailoring'),
  (9, 3, 'Recipe', 'Engineering'),
  (9, 4, 'Recipe', 'Blacksmithing'),
  (9, 5, 'Recipe', 'Cooking'),
  (9, 6, 'Recipe', 'Alchemy'),
  (9, 7, 'Recipe', 'First Aid'),
  (9, 8, 'Recipe', 'Enchanting'),
  (9, 9, 'Recipe', 'Fishing'),
  (9, 10, 'Recipe', 'Jewelcrafting'),
  (10, 0, 'Money', 'Money'),
  (11, 0, 'Quiver', 'Old Quiver'),
  (11, 1, 'Quiver', 'Old Quiver'),
  (11, 2, 'Quiver', 'Quiver'),
  (11, 3, 'Quiver', 'Ammo Pouch'),
  (12, 0, 'Quest', 'Quest'),
  (13, 0, 'Key', 'Key'),
  (13, 1, 'Key', 'Lockpick'),
  (14, 0, 'Permanent', 'Permanent'),
  (15, 0, 'Miscellaneous', 'Junk'),
  (15, 1, 'Miscellaneous', 'Reagent'),
  (15, 2, 'Miscellaneous', 'Pet'),
  (15, 3, 'Miscellaneous', 'Holiday'),
  (15, 4, 'Miscellaneous', 'Other'),
  (15, 5, 'Miscellaneous', 'Mount');

CREATE TABLE item_kind (
  id INT PRIMARY KEY,  -- the client keeps names per number, so it stays
  name VARCHAR(255) NOT NULL,
  class_number INT NOT NULL,
  subclass_number INT NOT NULL,
  quality VARCHAR(30) NOT NULL CHECK (quality IN ('poor', 'common', 'uncommon', 'rare', 'epic', 'legendary',
      'artifact')),
  binds VARCHAR(30) NOT NULL CHECK (binds IN ('never', 'on_pickup', 'on_equip', 'on_use', 'quest')),
  material VARCHAR(30) NOT NULL CHECK (material IN ('consumable', 'unknown', 'metal', 'wood', 'liquid',
      'jewelry', 'chain', 'plate', 'cloth', 'leather')),
  display_id INT NOT NULL,  -- icon and model, in the files of the client
  item_level INT NOT NULL CHECK (item_level >= 0),
  required_level INT NOT NULL CHECK (required_level >= 0),
  max_stack INT NOT NULL CHECK (max_stack > 0),
  buy_price_copper INT NOT NULL CHECK (buy_price_copper >= 0),
  buy_count INT NOT NULL CHECK (buy_count > 0),  -- a vendor sells this many for that price
  sell_price_copper INT NOT NULL CHECK (sell_price_copper >= 0),
  FOREIGN KEY (class_number, subclass_number) REFERENCES item_category(class_number, subclass_number)
);

CREATE INDEX item_kind_name ON item_kind (name);

CREATE TABLE item_kind_description (
  item_kind_id INT PRIMARY KEY,
  description VARCHAR(255) NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_flag (  -- one row for each bit of Flags
  item_kind_id INT NOT NULL,
  flag VARCHAR(30) NOT NULL,
  PRIMARY KEY (item_kind_id, flag),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_max_owned (
  item_kind_id INT PRIMARY KEY,
  max_owned INT NOT NULL CHECK (max_owned > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_lifetime (
  item_kind_id INT PRIMARY KEY,
  lifetime_seconds INT NOT NULL CHECK (lifetime_seconds > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

-- Worn ---------------------------------------------------------------------------------------------------------------

CREATE TABLE item_kind_worn (
  item_kind_id INT PRIMARY KEY,
  worn_as VARCHAR(30) NOT NULL CHECK (worn_as IN ('head', 'neck', 'shoulders', 'shirt', 'chest', 'waist',
      'legs', 'feet', 'wrists', 'hands', 'finger', 'trinket', 'one_hand', 'shield', 'ranged', 'cloak',
      'two_hand', 'bag', 'tabard', 'robe', 'main_hand', 'off_hand', 'held', 'ammo', 'thrown', 'wand_or_gun',
      'quiver', 'relic')),
  sheath VARCHAR(30) NOT NULL CHECK (sheath IN ('not_shown', 'main_hand', 'off_hand', 'back_left',
      'back_right', 'hip_left', 'hip_right', 'shield')),  -- where it hangs when put away
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_durability (
  item_kind_id INT PRIMARY KEY,
  max_durability INT NOT NULL CHECK (max_durability > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_armor (
  item_kind_id INT PRIMARY KEY,
  armor INT NOT NULL CHECK (armor > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_bonus (  -- ArmorDamageModifier: more than usual for its level, shown green
  item_kind_id INT PRIMARY KEY,
  amount DOUBLE NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_block (
  item_kind_id INT PRIMARY KEY,
  block_value INT NOT NULL CHECK (block_value > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_resistance (
  item_kind_id INT NOT NULL,
  school VARCHAR(30) NOT NULL CHECK (school IN ('fire', 'nature', 'frost', 'shadow', 'arcane')),
  amount INT NOT NULL CHECK (amount > 0),
  PRIMARY KEY (item_kind_id, school),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_stat (  -- position is the line in the tooltip
  item_kind_id INT NOT NULL,
  position INT NOT NULL CHECK (position BETWEEN 1 AND 10),
  stat VARCHAR(30) NOT NULL CHECK (stat IN ('mana', 'health', 'agility', 'strength', 'intellect', 'spirit',
      'stamina', 'defense_rating', 'dodge_rating', 'parry_rating', 'block_rating', 'melee_hit_rating',
      'ranged_hit_rating', 'spell_hit_rating', 'melee_crit_rating', 'ranged_crit_rating', 'spell_crit_rating',
      'melee_hit_taken_rating', 'ranged_hit_taken_rating', 'spell_hit_taken_rating', 'melee_crit_taken_rating',
      'ranged_crit_taken_rating', 'spell_crit_taken_rating', 'melee_haste_rating', 'ranged_haste_rating',
      'spell_haste_rating', 'hit_rating', 'crit_rating', 'hit_taken_rating', 'crit_taken_rating',
      'resilience_rating', 'haste_rating', 'expertise_rating')),
  amount INT NOT NULL CHECK (amount <> 0),
  PRIMARY KEY (item_kind_id, position),
  UNIQUE (item_kind_id, stat),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_set (  -- the set is in the files of the client
  item_kind_id INT PRIMARY KEY,
  set_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

-- Weapons ------------------------------------------------------------------------------------------------------------

CREATE TABLE item_kind_swing (
  item_kind_id INT PRIMARY KEY,
  swing_ms INT NOT NULL CHECK (swing_ms > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_damage (
  item_kind_id INT NOT NULL,
  position INT NOT NULL CHECK (position BETWEEN 1 AND 5),
  school VARCHAR(30) NOT NULL CHECK (school IN ('physical', 'holy', 'fire', 'nature', 'frost', 'shadow',
      'arcane')),
  min_damage DOUBLE NOT NULL CHECK (min_damage >= 0),
  max_damage DOUBLE NOT NULL CHECK (max_damage >= 0),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_range (
  item_kind_id INT PRIMARY KEY,
  range_percent DOUBLE NOT NULL CHECK (range_percent > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_ammo (  -- what it shoots
  item_kind_id INT PRIMARY KEY,
  ammo VARCHAR(30) NOT NULL CHECK (ammo IN ('arrows', 'bullets', 'itself')),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

-- Who may use it -----------------------------------------------------------------------------------------------------

CREATE TABLE item_kind_class (  -- no row at all: every class
  item_kind_id INT NOT NULL,
  class_id INT NOT NULL CHECK (class_id IN (1, 2, 3, 4, 5, 7, 8, 9, 11)),
  PRIMARY KEY (item_kind_id, class_id),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_race (  -- no row at all: every race
  item_kind_id INT NOT NULL,
  race_id INT NOT NULL CHECK (race_id IN (1, 2, 3, 4, 5, 6, 7, 8, 10, 11)),
  PRIMARY KEY (item_kind_id, race_id),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_required_skill (
  item_kind_id INT PRIMARY KEY,
  skill_id INT NOT NULL,
  skill_rank INT NOT NULL CHECK (skill_rank >= 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_required_spell (
  item_kind_id INT PRIMARY KEY,
  spell_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_required_honor (
  item_kind_id INT PRIMARY KEY,
  honor_rank INT NOT NULL CHECK (honor_rank > 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_required_reputation (
  item_kind_id INT PRIMARY KEY,
  faction_id INT NOT NULL,
  standing VARCHAR(30) NOT NULL CHECK (standing IN ('hated', 'hostile', 'unfriendly', 'neutral', 'friendly',
      'honored', 'revered', 'exalted')),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_only_in_area (
  item_kind_id INT PRIMARY KEY,
  area_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_only_on_map (
  item_kind_id INT PRIMARY KEY,
  map_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

-- What it does -------------------------------------------------------------------------------------------------------

CREATE TABLE item_kind_spell (
  item_kind_id INT NOT NULL,
  position INT NOT NULL CHECK (position BETWEEN 1 AND 5),
  spell_id INT NOT NULL,
  cast_when VARCHAR(30) NOT NULL CHECK (cast_when IN ('used', 'worn', 'on_hit', 'other', 'soulstone',
      'carried', 'learned')),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_spell_charges (  -- no row: as often as you like
  item_kind_id INT NOT NULL,
  position INT NOT NULL,
  charges INT NOT NULL CHECK (charges > 0),
  gone_when_empty INT NOT NULL CHECK (gone_when_empty IN (0, 1)),  -- the sign of spellcharges
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id, position) REFERENCES item_kind_spell(item_kind_id, position) ON DELETE CASCADE
);

CREATE TABLE item_kind_spell_cooldown (  -- no row here and below: that of the spell
  item_kind_id INT NOT NULL,
  position INT NOT NULL,
  cooldown_ms INT NOT NULL CHECK (cooldown_ms >= 0),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id, position) REFERENCES item_kind_spell(item_kind_id, position) ON DELETE CASCADE
);

CREATE TABLE item_kind_spell_category (  -- shares its cooldown with the same category, such as all potions
  item_kind_id INT NOT NULL,
  position INT NOT NULL,
  category_id INT NOT NULL CHECK (category_id > 0),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id, position) REFERENCES item_kind_spell(item_kind_id, position) ON DELETE CASCADE
);

CREATE TABLE item_kind_spell_category_cooldown (  -- how long the rest of the category waits
  item_kind_id INT NOT NULL,
  position INT NOT NULL,
  cooldown_ms INT NOT NULL CHECK (cooldown_ms >= 0),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id, position) REFERENCES item_kind_spell(item_kind_id, position) ON DELETE CASCADE
);

CREATE TABLE item_kind_spell_proc (
  item_kind_id INT NOT NULL,
  position INT NOT NULL,
  procs_per_minute DOUBLE NOT NULL CHECK (procs_per_minute > 0),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id, position) REFERENCES item_kind_spell(item_kind_id, position) ON DELETE CASCADE
);

CREATE TABLE item_kind_quest (  -- the quest that it starts
  item_kind_id INT PRIMARY KEY,
  quest_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_food (  -- which pets eat it
  item_kind_id INT PRIMARY KEY,
  food VARCHAR(30) NOT NULL CHECK (food IN ('meat', 'fish', 'cheese', 'bread', 'fungus', 'fruit', 'raw_meat',
      'raw_fish')),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_tool (  -- a skinning knife, an earth totem
  item_kind_id INT PRIMARY KEY,
  tool_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

-- What is in it, and what comes out of it ------------------------------------------------------------------------------

CREATE TABLE item_kind_bag (
  item_kind_id INT PRIMARY KEY,
  slots INT NOT NULL CHECK (slots BETWEEN 1 AND 36),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_bag_family (  -- the special bags it fits in; of a bag: what fits in it
  item_kind_id INT NOT NULL,
  family VARCHAR(30) NOT NULL CHECK (family IN ('arrows', 'bullets', 'soul_shards', 'leatherworking',
      'inscription', 'herbs', 'enchanting', 'engineering', 'keys', 'gems', 'mining', 'soulbound_equipment',
      'vanity_pets', 'currency', 'quest_items')),
  PRIMARY KEY (item_kind_id, family),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_lock (
  item_kind_id INT PRIMARY KEY,
  lock_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_money (
  item_kind_id INT PRIMARY KEY,
  min_copper INT NOT NULL CHECK (min_copper >= 0),
  max_copper INT NOT NULL,
  CHECK (max_copper >= min_copper),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_disenchant (
  item_kind_id INT PRIMARY KEY,
  loot_table_id INT NOT NULL,
  required_skill INT NOT NULL CHECK (required_skill >= 0),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE,
  FOREIGN KEY (loot_table_id) REFERENCES loot_table(id)
);

-- Sockets and random properties --------------------------------------------------------------------------------------

CREATE TABLE item_kind_socket (
  item_kind_id INT NOT NULL,
  position INT NOT NULL CHECK (position BETWEEN 1 AND 3),
  color VARCHAR(30) NOT NULL CHECK (color IN ('meta', 'red', 'yellow', 'blue', 'any')),
  PRIMARY KEY (item_kind_id, position),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_socket_bonus (
  item_kind_id INT PRIMARY KEY,
  enchantment_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_gem (
  item_kind_id INT PRIMARY KEY,
  gem_property_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE
);

CREATE TABLE random_list (  -- "of the Bear": one of the list is rolled when the item drops
  id INT PRIMARY KEY,
  kind VARCHAR(8) NOT NULL CHECK (kind IN ('property', 'suffix'))  -- fixed values, or points that grow with the item
);

CREATE TABLE random_list_entry (
  random_list_id INT NOT NULL,
  number INT NOT NULL,  -- the property or suffix, in the files of the client
  chance DOUBLE NOT NULL CHECK (chance >= 0),
  PRIMARY KEY (random_list_id, number),
  FOREIGN KEY (random_list_id) REFERENCES random_list(id) ON DELETE CASCADE
);

CREATE TABLE item_kind_random (
  item_kind_id INT PRIMARY KEY,
  random_list_id INT NOT NULL,
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE,
  FOREIGN KEY (random_list_id) REFERENCES random_list(id)
);

-- Books and letters --------------------------------------------------------------------------------------------------

CREATE TABLE page (  -- signs and books in the world use these too
  id INT PRIMARY KEY,
  text LONGTEXT NOT NULL
);

CREATE TABLE page_next (
  page_id INT PRIMARY KEY,
  next_page_id INT NOT NULL,
  FOREIGN KEY (page_id) REFERENCES page(id) ON DELETE CASCADE,
  FOREIGN KEY (next_page_id) REFERENCES page(id)
);

CREATE TABLE item_kind_page (
  item_kind_id INT PRIMARY KEY,
  page_id INT NOT NULL,
  language_id INT NOT NULL,  -- 0: everyone can read it
  background VARCHAR(30) NOT NULL CHECK (background IN ('plain', 'parchment', 'stone', 'marble', 'silver',
      'bronze', 'valentine', 'illidan')),
  FOREIGN KEY (item_kind_id) REFERENCES item_kind(id) ON DELETE CASCADE,
  FOREIGN KEY (page_id) REFERENCES page(id)
);

-- Loot that is there already was written before there were items; ContentBuilder replaces it right after this.
SET FOREIGN_KEY_CHECKS = 0;
ALTER TABLE loot_entry_item ADD FOREIGN KEY (item_kind_id) REFERENCES item_kind(id);
SET FOREIGN_KEY_CHECKS = 1;