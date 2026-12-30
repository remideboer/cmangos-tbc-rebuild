package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.SpellEffect;
import org.tbc.world.gamedata.SpellTables;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;
import org.tbc.world.spell.SpellEngine;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads from the database what trainers teach, for which price and to whom, and which spells follow on each other.
 *
 * <p>Changes when: a lesson needs another column.
 * <p>Works with: {@link ObjectMgrLoad} (calls it), {@link ObjectMgr} (keeps what it reads), {@link TrainerSpell} (one
 * lesson), {@link SpellChainNode} (the place of a spell among its ranks).
 */
final class TrainerLoader {
    private static final Logger log = LoggerFactory.getLogger(TrainerLoader.class);
    /** SpellTargetDefines.h TARGET_UNIT_CASTER_PET: the hunter learns such a spell and teaches the pet with it. */
    private static final int TARGET_UNIT_CASTER_PET = 5;
    private final ObjectMgr m;
    private final Map<Integer, List<Integer>> lessons = new HashMap<>();

    private TrainerLoader(ObjectMgr m) {
        this.m = m;
    }

    /** Same order and failure handling as ObjectMgr.load. */
    static void load(ObjectMgr m, Connection c, GameData data) {
        TrainerLoader l = new TrainerLoader(m);
        l.loadSpells(data.spells());
        try {
            l.loadTrainers(c);
        } catch (Exception e) {
            log.debug("npc_trainer load skipped: {}", e.getMessage());
        }
        try {
            l.loadTrainerMeta(c);
        } catch (Exception e) {
            log.debug("trainer meta load skipped: {}", e.getMessage());
        }
        for (SpellTables.Rank r : data.tables().ranks()) {
            m.spellChain.put(r.spell(), new SpellChainNode(r.spell(), r.previous(), r.first(), r.rank(), r.required()));
        }
    }

    private void loadSpells(SpellTemplates spells) {
        for (SpellTemplate s : spells) {
            if (s.levels().base() != 0) {
                m.spellBaseLevel.put(s.id(), s.levels().base());
            }
            for (SpellEffect e : s.effects()) {
                if (e.kind() == SpellEngine.EFFECT_LEARN_SPELL && e.trigger() != 0 && e.targetA() != TARGET_UNIT_CASTER_PET) {
                    // TrainerSpell::learnedSpell: the spells that a learn spell teaches the player.
                    lessons.computeIfAbsent(s.id(), k -> new ArrayList<>()).add(e.trigger());
                } else if (e.kind() == SpellEngine.EFFECT_SKILL) {
                    // Alchemy (Journeyman), Riding (Artisan) and the like: the skill and the step.
                    m.skillLineAbilities.ranks.put(s.id(), new SkillLineAbility.Rank(e.misc(), e.basePoints() + 1));
                }
            }
        }
    }

    /** CMaNGOS ObjectMgr::LoadTrainers — separate entry vs template maps (ids may collide). */
    private void loadTrainers(Connection c) throws Exception {
        loadTrainerTable(c, "npc_trainer", m.trainerSpells);
        loadTrainerTable(c, "npc_trainer_template", m.trainerTemplateSpells);
        log.info("loaded trainer spell lists for {} creature entries and {} templates",
                m.trainerSpells.size(), m.trainerTemplateSpells.size());
    }

    private void loadTrainerTable(Connection c, String table, Map<Integer, List<TrainerSpell>> into) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT entry, spell, spellcost, reqskill, reqskillvalue, reqlevel, "
                        + "ReqAbility1, ReqAbility2, ReqAbility3 FROM " + table);
        ResultSet rs = ps.executeQuery();
        int n = 0;
        while (rs.next()) {
            int entry = rs.getInt(1);
            int spell = rs.getInt(2);
            if (spell <= 0) {
                continue;
            }
            int cost = rs.getInt(3);
            int reqSkill = rs.getInt(4);
            int reqSkillValue = rs.getInt(5);
            int reqLevel = rs.getInt(6);
            int a0 = rs.getObject(7) == null ? 0 : rs.getInt(7);
            int a1 = rs.getObject(8) == null ? 0 : rs.getInt(8);
            int a2 = rs.getObject(9) == null ? 0 : rs.getInt(9);
            boolean firstProf = spell == Content.SPELL_APPRENTICE_BLACKSMITH;
            TrainerSpell row = new TrainerSpell(spell, cost, reqLevel, reqSkill, reqSkillValue, a0, a1, a2, firstProf)
                    .teaching(lessons.getOrDefault(spell, List.of()));
            into.computeIfAbsent(entry, k -> new ArrayList<>()).add(row);
            n++;
        }
        log.info("loaded {} rows from {}", n, table);
    }

    /** creature_template TrainerType / TrainerClass / TrainerTemplateId (CMaNGOS Creature::IsTrainerOf). */
    private void loadTrainerMeta(Connection c) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT Entry, TrainerType, TrainerClass, TrainerTemplateId FROM creature_template");
        ResultSet rs = ps.executeQuery();
        int n = 0;
        while (rs.next()) {
            int entry = rs.getInt(1);
            m.trainerTypeByEntry.put(entry, rs.getInt(2));
            int clazz = rs.getInt(3);
            if (clazz != 0) {
                m.trainerClass.put(entry, clazz);
            }
            int tmpl = rs.getInt(4);
            if (tmpl != 0) {
                m.trainerTemplateId.put(entry, tmpl);
            }
            n++;
        }
        log.info("loaded trainer meta for {} creature_template rows", n);
    }
}
