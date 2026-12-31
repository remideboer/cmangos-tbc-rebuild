-- From the character database of CMaNGOS to db/game. Read by persist/CmangosConverter, which leaves out a statement
-- when one of its tables does not exist. {old.x} is table x there; {old.x.y|0} is column y of it, or 0 without it.
-- Rows of characters that do not exist (any more) drop out by the JOIN.

INSERT INTO owner (id, kind) SELECT guid, 'character' FROM {old.characters};

INSERT INTO player_character (id, account_id, race_id, class_id, gender, skin, face, hair_style, hair_color,
  facial_hair, level, xp, money, honor, map_id, area_id, x, y, z, facing, health, mana, energy, flags, login_tasks,
  intro_seen, heroic, action_bars, stable_stalls, online, resting, rested_xp, logged_out_at)
SELECT guid, IF(IFNULL(deleteDate, 0) = 0, account, IFNULL(deleteInfos_Account, account)), race, class, gender,
  playerBytes & 255, playerBytes >> 8 & 255, playerBytes >> 16 & 255, playerBytes >> 24 & 255, playerBytes2 & 255,
  GREATEST(level, 1), xp, LEAST(money, 2147483647), totalHonorPoints, map, zone, position_x, position_y, position_z,
  orientation, health, power1, power4, playerFlags, at_login, cinematic, dungeon_difficulty = 1, actionBars,
  IF(class = 3, stable_slots, 0), 0, is_logout_resting <> 0, rest_bonus, logout_time * 1000
FROM {old.characters};

INSERT INTO character_name (character_id, name)
SELECT guid, name FROM (SELECT guid, name, ROW_NUMBER() OVER (PARTITION BY name ORDER BY guid) AS n
  FROM {old.characters} WHERE name <> '' AND IFNULL(deleteDate, 0) = 0) named WHERE n = 1;

INSERT INTO archived_character (character_id, former_name, deleted_at)
SELECT guid, IFNULL(deleteInfos_Name, name), deleteDate * 1000 FROM {old.characters} WHERE deleteDate > 0;

INSERT INTO character_declined_name (character_id, genitive, dative, accusative, instrumental, prepositional)
SELECT d.guid, genitive, dative, accusative, instrumental, prepositional
FROM {old.character_declinedname} d JOIN player_character p ON p.id = d.guid;

INSERT INTO character_home (character_id, map_id, area_id, x, y, z)
SELECT h.guid, h.map, h.zone, h.position_x, h.position_y, h.position_z
FROM {old.character_homebind} h JOIN player_character p ON p.id = h.guid;

INSERT INTO character_ammo (character_id, item_kind_id)
SELECT guid, ammoId FROM {old.characters} WHERE ammoId <> 0;

INSERT INTO character_watched_faction (character_id, list_index)
SELECT guid, watchedFaction FROM {old.characters} WHERE watchedFaction <= 2147483647;

INSERT INTO character_talent_reset (character_id, cost, reset_at)
SELECT guid, resettalents_cost, resettalents_time * 1000 FROM {old.characters}
WHERE resettalents_cost <> 0 OR resettalents_time <> 0;

INSERT INTO character_spell (character_id, spell_id)
SELECT s.guid, s.spell FROM {old.character_spell} s JOIN player_character p ON p.id = s.guid
WHERE s.disabled = 0 AND s.spell <> 0;

INSERT INTO character_skill (character_id, skill_id, points, maximum)
SELECT s.guid, s.skill, s.value, s.max FROM {old.character_skills} s JOIN player_character p ON p.id = s.guid;

INSERT INTO character_action_button (character_id, button, action_type, action_id)
SELECT a.guid, a.button, a.type, a.action FROM {old.character_action} a JOIN player_character p ON p.id = a.guid
WHERE a.button < 132 AND (a.action <> 0 OR a.type <> 0);

INSERT INTO character_spell_cooldown (character_id, spell_id, ready_at)
SELECT s.guid, s.SpellId, s.SpellExpireTime * 1000
FROM {old.character_spell_cooldown} s JOIN player_character p ON p.id = s.guid
WHERE s.SpellExpireTime > UNIX_TIMESTAMP();

INSERT INTO character_category_cooldown (character_id, category_id, spell_id, ready_at)
SELECT guid, Category, SpellId, CategoryExpireTime * 1000 FROM (SELECT s.*,
    ROW_NUMBER() OVER (PARTITION BY guid, Category ORDER BY CategoryExpireTime DESC, SpellId) AS n
  FROM {old.character_spell_cooldown} s WHERE Category <> 0 AND CategoryExpireTime > UNIX_TIMESTAMP()) c
JOIN player_character p ON p.id = c.guid WHERE n = 1;

INSERT INTO character_category_cooldown_item (character_id, category_id, item_kind_id)
SELECT c.character_id, c.category_id, s.ItemId FROM character_category_cooldown c
JOIN {old.character_spell_cooldown} s ON s.guid = c.character_id AND s.SpellId = c.spell_id AND s.ItemId <> 0;

-- 0 left: it ran out. A negative number: until it is taken away, or for its whole duration when it has one.
CREATE TEMPORARY TABLE old_aura AS
SELECT a.*, CAST(a.caster_guid AS SIGNED) AS caster, IF(remaintime < 0, GREATEST(maxduration, 0), remaintime) AS time_left,
  ROW_NUMBER() OVER (PARTITION BY a.guid, a.spell, a.caster_guid ORDER BY a.remaintime DESC, a.item_guid) AS n
FROM {old.character_aura} a JOIN player_character p ON p.id = a.guid
WHERE a.spell NOT IN (0, 2457) AND a.remaintime <> 0;

INSERT INTO character_aura (character_id, spell_id, caster_guid, stacks, duration_ms, tick_ms)
SELECT guid, spell, caster, GREATEST(stackcount, 1), maxduration, periodictime0 FROM old_aura WHERE n = 1;

INSERT INTO character_aura_timer (character_id, spell_id, caster_guid, remaining_ms)
SELECT guid, spell, caster, time_left FROM old_aura WHERE n = 1 AND time_left > 0;

INSERT INTO character_aura_charge (character_id, spell_id, caster_guid, charges)
SELECT guid, spell, caster, remaincharges FROM old_aura WHERE n = 1 AND remaincharges > 0;

-- Bit 128: this server put in what the effects were worth.
INSERT INTO character_aura_amount (character_id, spell_id, caster_guid, effect, amount)
SELECT guid, spell, caster, effect, ELT(effect + 1, basepoints0, basepoints1, basepoints2)
FROM old_aura JOIN (SELECT 0 AS effect UNION ALL SELECT 1 UNION ALL SELECT 2) e
WHERE n = 1 AND effIndexMask & 128 AND effIndexMask >> effect & 1;

DROP TEMPORARY TABLE old_aura;

INSERT INTO character_reputation (character_id, faction_id, standing, flags)
SELECT r.guid, r.faction, r.standing, r.flags FROM {old.character_reputation} r JOIN player_character p ON p.id = r.guid;

INSERT INTO character_quest (character_id, quest_id, state, event_done)
SELECT q.guid, q.quest, CASE q.status WHEN 1 THEN 'complete' WHEN 5 THEN 'failed' ELSE 'active' END, q.explored <> 0
FROM {old.character_queststatus} q JOIN player_character p ON p.id = q.guid WHERE q.rewarded = 0;

INSERT INTO character_quest_progress (character_id, quest_id, kind, slot, progress)
SELECT guid, quest, kind, slot, progress FROM (
  SELECT q.guid, q.quest, 'objective' AS kind, s.slot, ELT(s.slot, mobcount1, mobcount2, mobcount3, mobcount4) AS progress
  FROM {old.character_queststatus} q JOIN (SELECT 1 AS slot UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) s
  UNION ALL
  SELECT q.guid, q.quest, 'item', s.slot, ELT(s.slot, itemcount1, itemcount2, itemcount3, itemcount4)
  FROM {old.character_queststatus} q JOIN (SELECT 1 AS slot UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) s
) counted JOIN character_quest n ON n.character_id = guid AND n.quest_id = quest WHERE progress <> 0;

INSERT INTO character_finished_quest (character_id, quest_id)
SELECT q.guid, q.quest FROM {old.character_queststatus} q JOIN player_character p ON p.id = q.guid WHERE q.rewarded <> 0;

INSERT INTO character_daily_quest (character_id, quest_id, quest_day)
SELECT q.guid, q.quest, q.quest_day FROM {old.character_daily_quest} q JOIN player_character p ON p.id = q.guid;

INSERT INTO character_contact (character_id, contact_id, flags, note)
SELECT s.guid, s.friend, s.flags, IFNULL(s.note, '') FROM {old.character_social} s
JOIN player_character p ON p.id = s.guid JOIN player_character f ON f.id = s.friend;

INSERT INTO character_client_setting (character_id, type_id, saved_at, content)
SELECT a.guid, a.type, a.time * 1000, a.data FROM {old.character_account_data} a JOIN player_character p ON p.id = a.guid;

INSERT INTO account_client_setting (account_id, type_id, saved_at, content)
SELECT account, type, time * 1000, data FROM {old.account_data};

-- Number 0 is the pet of now, or the first that waits; a hunter has one of those, a warlock one of each kind.
CREATE TEMPORARY TABLE old_pet AS
SELECT pet.*, class, IF(class = 3 AND slot BETWEEN 1 AND 2, slot, ROW_NUMBER() OVER (
    PARTITION BY owner, class = 3 AND slot BETWEEN 1 AND 2 ORDER BY slot = 0 AND curhealth > 0 DESC, slot, pet.id) - 1) AS number
FROM {old.character_pet} pet JOIN {old.characters} o ON o.guid = pet.owner WHERE class IN (3, 9);

DELETE FROM old_pet WHERE class = 3 AND number <> 0 AND slot NOT BETWEEN 1 AND 2;

INSERT INTO character_pet (character_id, number, creature_id, place, pet_type, level, xp, health, power, happiness,
  reaction, loyalty, loyalty_points, loyalty_xp, training_points, can_rename)
SELECT owner, number, entry, IF(slot = 0 AND number = 0, 'with_owner', IF(class = 3 AND slot BETWEEN 1 AND 2, 'stabled', 'away')),
  PetType, GREATEST(level, 1), exp, curhealth, curmana, curhappiness, Reactstate, LEAST(GREATEST(loyalty, 1), 6),
  IF(loyaltypoints > 0, loyaltypoints, 1000), xpForNextLoyalty, trainpoint, renamed = 0
FROM old_pet;

INSERT INTO character_pet_name (character_id, number, name) SELECT owner, number, name FROM old_pet WHERE name <> '';

INSERT INTO character_pet_training_reset (character_id, number, cost, reset_at)
SELECT owner, number, resettalents_cost, resettalents_time * 1000 FROM old_pet
WHERE resettalents_cost <> 0 OR resettalents_time <> 0;

INSERT INTO character_pet_spell (character_id, number, spell_id)
SELECT o.owner, o.number, s.spell FROM {old.pet_spell} s JOIN old_pet o ON o.id = s.guid;

INSERT INTO companion_seat (account_id, slot, character_id, role)
SELECT account, slot, character_id, role FROM (SELECT s.account, s.slot, n.character_id, LOWER({old.account_companion_party.role|'dps'}) AS role,
    ROW_NUMBER() OVER (PARTITION BY n.character_id ORDER BY s.account, s.slot) AS seat
  FROM {old.account_companion_party} s JOIN character_name n ON n.name = s.name) seats WHERE seat = 1;

INSERT INTO hero (character_id, unspent, strength, agility, stamina, intellect, spirit, resets)
SELECT h.guid, unspent, str, agi, sta, inte, spi, {old.character_hero_stats.reset_count|0}
FROM {old.character_hero_stats} h JOIN player_character p ON p.id = h.guid;

INSERT INTO hero_trainer_tier (character_id, class_id, tier)
SELECT t.guid, t.class, t.tier FROM {old.character_hero_trainer_tier} t JOIN player_character p ON p.id = t.guid;

INSERT INTO habitat (name, next_return_ms, saved_at) SELECT id, next_in_ms, saved_at_ms FROM {old.worldsim_habitat};
