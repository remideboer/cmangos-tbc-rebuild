-- Every level takes 1000 XP (stock: 400 at level 1, 779700 at level 69). Goes with the flat kill and quest XP of
-- XpFormulas and QuestXp: at 1 to 8 XP per kill the stock table would never fill.
UPDATE `player_xp_for_level` SET `xp_for_next_level` = 1000;
