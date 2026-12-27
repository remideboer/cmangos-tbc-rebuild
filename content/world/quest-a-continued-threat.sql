-- Repeatable quest of Balir Frosthammer (713) in Coldridge Valley, after "A New Threat" (170).
REPLACE INTO `quest_template`
    (`entry`, `Method`, `ZoneOrSort`, `MinLevel`, `MaxLevel`, `QuestLevel`, `RequiredRaces`, `QuestFlags`, `SpecialFlags`, `PrevQuestId`, `Title`, `Details`, `Objectives`, `OfferRewardText`, `RequestItemsText`, `ReqCreatureOrGOId1`, `ReqCreatureOrGOId2`, `ReqCreatureOrGOCount1`, `ReqCreatureOrGOCount2`, `RewChoiceItemId1`, `RewChoiceItemId2`, `RewChoiceItemId3`, `RewChoiceItemId4`, `RewChoiceItemCount1`, `RewChoiceItemCount2`, `RewChoiceItemCount3`, `RewChoiceItemCount4`, `RewRepFaction1`, `RewRepFaction2`, `RewRepValue1`, `RewRepValue2`, `RewMaxRepValue1`, `RewMaxRepValue2`, `RewMaxRepValue3`, `RewMaxRepValue4`, `RewMaxRepValue5`, `RewMoneyMaxLevel`, `DetailsEmote1`, `DetailsEmote2`, `IncompleteEmote`, `CompleteEmote`, `OfferRewardEmote1`)
VALUES
    (300000, 2, 132, 1, 255, 1, 1101, 8, 1, 170, 'A Continued Threat', 'Hi $c! Thank you for last time, If you can find the time we could still use your help.$b$bI these buggers have keep popping up! $b$bWe''re a still bit shorthanded here, $g lad : lass;, and we continue to need your strong arms to help drive the troggs back, for a reward of course.', 'Balir Frosthammer wants you to kill 4 Rockjaw Troggs and 4 Burly Rockjaw Troggs.', 'I can only hope that the king and Senate are taking steps to deal with the threat the troggs pose. In the mean time you can come any time to lend us a hand.', 'Tenacious little buggers, aren''t they?', 707, 724, 4, 4, 3239, 2862, 20744, 2687, 1, 1, 1, 1, 54, 47, 250, 250, 42999, 42999, 42999, 42999, 42999, 90, 2, 1, 1, 1, 1);

REPLACE INTO `creature_questrelation`
    (`id`, `quest`)
VALUES
    (713, 300000);

REPLACE INTO `creature_involvedrelation`
    (`id`, `quest`)
VALUES
    (713, 300000);
