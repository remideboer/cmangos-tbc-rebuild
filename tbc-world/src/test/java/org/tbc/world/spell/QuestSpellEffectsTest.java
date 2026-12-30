package org.tbc.world.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.effects.EffectTable;

/** TP-SL26-018, TP-SL26-028 and effect 134: what a spell tells the quests of the player it reaches. */
class QuestSpellEffectsTest {
    private static final int QUEST = 783;
    private static final int CREDIT = 21924;

    private final SpellEngine engine = new SpellEngine();
    private final Player player = new Player();
    private final List<String> told = new ArrayList<>();

    @BeforeEach
    void listen() {
        engine.rules.scripts = new SpellRules.ScriptStart() {
            @Override
            public void spell(Unit caster, Unit target, int spellId) {
            }

            @Override
            public void event(Unit caster, Unit target, int eventId) {
            }

            @Override
            public void questKill(Player who, int creature) {
                told.add("kill " + creature + (who == player));
            }

            @Override
            public void questEvent(Player who, int quest, boolean ok) {
                told.add((ok ? "done " : "failed ") + quest + (who == player));
            }
        };
    }

    private void land(int effect, int misc, Unit target) {
        engine.apply(player, target, new SpellEngine.SpellInfo(1, effect, 0, 0, 0, 0, 0, 0f, misc));
    }

    @Test
    void applyWhenSpellNamesAQuestShouldTellThatPlayersQuests() {
        assertTrue(EffectTable.known(SpellEngine.EFFECT_QUEST_COMPLETE));
        assertTrue(EffectTable.known(SpellEngine.EFFECT_QUEST_FAIL));
        assertTrue(EffectTable.known(SpellEngine.EFFECT_KILL_CREDIT_GROUP));
        land(SpellEngine.EFFECT_QUEST_COMPLETE, QUEST, player);
        land(SpellEngine.EFFECT_QUEST_FAIL, QUEST, player);
        land(SpellEngine.EFFECT_KILL_CREDIT_GROUP, CREDIT, player);
        assertEquals(List.of("done 783true", "failed 783true", "kill 21924true"), told);
    }

    @Test
    void applyWhenTargetIsACreatureShouldTellNobody() {
        Creature creature = new Creature();
        land(SpellEngine.EFFECT_QUEST_COMPLETE, QUEST, creature);
        land(SpellEngine.EFFECT_QUEST_FAIL, QUEST, creature);
        land(SpellEngine.EFFECT_KILL_CREDIT_GROUP, CREDIT, creature);
        assertEquals(List.of(), told);
    }
}
