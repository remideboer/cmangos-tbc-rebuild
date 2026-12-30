package org.tbc.world.dbscript;

import org.tbc.world.spell.SpellInfo;

import java.util.Set;

import org.tbc.world.content.QuestPage;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.pvp.Honor;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

/** What a quest gives besides items, money, experience and reputation. CMaNGOS Player::RewardQuest. */
public final class QuestGifts {
    /** Effects that the giver has to do: teach a spell, make an item. */
    private static final Set<Integer> BY_GIVER = Set.of(SpellEngine.EFFECT_LEARN_SPELL, SpellEngine.EFFECT_CREATE_ITEM);

    private QuestGifts() {}

    /** Honor, a letter and the spell at the end. {@code giver} is null at an object. */
    static void give(World world, GameMap map, Player p, Creature giver, int quest) {
        QuestTemplate q = world.objectMgr.quest(quest);
        QuestPage.Rewards rewards = world.objectMgr.questBook.page(q).rewards();
        if (rewards.honorKills() > 0) {
            Honor.reward(p, p.session, 0, Honor.ofKills(p.level, rewards.honorKills()));
        }
        if (rewards.mail() != 0) {
            TemplateMail.send(world, rewards.mail(), giver == null ? 0 : giver.entry, 0, rewards.mailDelaySecs(), p);
        }
        cast(world, map, p, giver, rewards.received());
    }

    private static void cast(World world, GameMap map, Player p, Creature giver, int spell) {
        SpellInfo info = spell == 0 ? null : world.spells.catalog.info(spell);
        if (info != null) {
            boolean byGiver = giver != null
                    && (BY_GIVER.contains(info.effect()) || world.spells.rules.auraTargets.forOneUnit(spell));
            Unit caster = byGiver ? giver : p;
            world.sendEventAiCast(map, caster, p, spell);
        }
    }

    /**
     * At login: a character that did the quest before the server knew what it teaches, still learns it. CMaNGOS
     * Player::learnQuestRewardedSpells.
     */
    public static void missed(World world, Player p) {
        for (int quest : p.rewardedQuests) {
            QuestTemplate q = world.objectMgr.quest(quest);
            int spell = q == null ? 0 : world.objectMgr.questBook.page(q).rewards().cast();
            for (int taught : world.spells.rules.learnsWith.of(spell)) {
                boolean higherRank = world.objectMgr.spellChain.containsKey(taught)
                        && world.objectMgr.spellChain.get(taught).rank() > 1;
                if (!higherRank && !p.spells.contains(taught)) {
                    p.spells.add(taught);
                }
            }
        }
    }
}
