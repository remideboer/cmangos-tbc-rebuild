-- What creatures, objects and items hold. docs/content-database.md

CREATE TABLE loot_table (
  id INT PRIMARY KEY,
  source VARCHAR(16) NOT NULL CHECK (source IN ('creature', 'object', 'skinning', 'item', 'disenchanting',
      'prospecting', 'pickpocketing', 'fishing', 'mail', 'shared')),
  source_number INT NOT NULL,  -- as in TBC-DB: the loot number of the creature or object, the item, the area
  UNIQUE (source, source_number)
);

CREATE TABLE loot_entry (  -- kind names the one table that says what drops
  loot_table_id INT NOT NULL,
  position INT NOT NULL,
  kind VARCHAR(8) NOT NULL CHECK (kind IN ('item', 'table')),
  chance DOUBLE NOT NULL CHECK (chance >= 0),  -- percent; 0 in a group: an equal share of what the others leave
  for_quest INT NOT NULL CHECK (for_quest IN (0, 1)),  -- 1: only for who has a quest that asks for it
  PRIMARY KEY (loot_table_id, position),
  UNIQUE (loot_table_id, position, kind),
  FOREIGN KEY (loot_table_id) REFERENCES loot_table(id) ON DELETE CASCADE
);

CREATE TABLE loot_entry_item (
  loot_table_id INT NOT NULL,
  position INT NOT NULL,
  kind VARCHAR(8) NOT NULL DEFAULT 'item' CHECK (kind = 'item'),
  item_kind_id INT NOT NULL,
  min_count INT NOT NULL CHECK (min_count >= 0),
  max_count INT NOT NULL,
  PRIMARY KEY (loot_table_id, position),
  CHECK (max_count >= min_count),
  FOREIGN KEY (loot_table_id, position, kind) REFERENCES loot_entry(loot_table_id, position, kind) ON DELETE CASCADE
);

CREATE TABLE loot_entry_table (  -- another table is rolled, this many times
  loot_table_id INT NOT NULL,
  position INT NOT NULL,
  kind VARCHAR(8) NOT NULL DEFAULT 'table' CHECK (kind = 'table'),
  nested_table_id INT NOT NULL,
  times INT NOT NULL CHECK (times >= 0),
  PRIMARY KEY (loot_table_id, position),
  FOREIGN KEY (loot_table_id, position, kind) REFERENCES loot_entry(loot_table_id, position, kind) ON DELETE CASCADE,
  FOREIGN KEY (nested_table_id) REFERENCES loot_table(id)
);

CREATE TABLE loot_entry_group (  -- of the entries of a group one drops; without a row it drops by itself
  loot_table_id INT NOT NULL,
  position INT NOT NULL,
  choice_group INT NOT NULL CHECK (choice_group > 0),
  PRIMARY KEY (loot_table_id, position),
  FOREIGN KEY (loot_table_id, position) REFERENCES loot_entry(loot_table_id, position) ON DELETE CASCADE
);

CREATE TABLE loot_entry_condition (  -- what the player must meet: a row of conditions in the world database
  loot_table_id INT NOT NULL,
  position INT NOT NULL,
  condition_id INT NOT NULL,
  PRIMARY KEY (loot_table_id, position),
  FOREIGN KEY (loot_table_id, position) REFERENCES loot_entry(loot_table_id, position) ON DELETE CASCADE
);
