package org.tbc.world.tester;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.content.Content;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ProfessionSpells;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.content.RandomProperties;
import org.tbc.world.content.ReputationPrices;
import org.tbc.world.content.SkillRange;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.StartHeight;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.persist.ReputationPersist;
import org.tbc.world.session.TrainerHandler;
import org.tbc.world.session.TrainerService;
import org.tbc.world.spell.effects.LearningEffects;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.world.World;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns a freshly created level 1 character into the one the roster describes.
 *
 * <p>Changes when: a test needs something else on its character.
 * <p>Works with: {@link TestAccountService} (its only caller), {@link TestCharacter} (the description),
 * {@link TrainerSpell} (all lessons up to the level), {@link EquipRules} (wears the gear),
 * {@link ClasslessCharacterPolicy} (a Hero).
 */
final class TestCharacterBuilder {
    private static final int TRAINER_TYPE_CLASS = 0;
    private static final int SKILL_SLOTS = 127;
    private static final int SKILLS_PER_RANK = 75;
    private static final int BAR_SLOTS = 12;
    private static final int SLOT_MAINHAND = 15;
    private static final int SLOT_RANGED = 17;
    private static final float SINKS_IN_YARDS = 0.2f;
    /** First button of the bars the client swaps in: warrior stances, rogue stealth. */
    private static final Map<Integer, int[]> STANCE_BARS = Map.of(1, new int[]{72, 84, 96}, 4, new int[]{72});

    private final World world;
    private final ObjectMgr mgr;
    private final TestCharacter spec;
    private final List<Integer> questSpells;
    private final Player p;
    private final List<String> problems;

    TestCharacterBuilder(World world, TestCharacter spec, List<Integer> questSpells, Player p,
                         List<String> problems) {
        this.world = world;
        this.mgr = world.objectMgr;
        this.spec = spec;
        this.questSpells = questSpells;
        this.p = p;
        this.problems = problems;
    }

    void build() {
        p.level = spec.level();
        p.atLogin = 0;
        p.cinematic = 1;
        stats();
        learnSpells();
        if (!spec.untrained()) {
            world.spells.rules.proficiencies.weapons(p, mgr.skillLineAbilities)
                    .forEach(spell -> LearningEffects.learnSpell(world.spells, p, spell));
        }
        world.spells.rules.proficiencies.login(p);
        maximizeSkills();
        items();
        reputations();
        unfitGear();
        quests();
        bar();
        place();
        p.setMoney(spec.money());
        p.applyCreateFields();
        mgr.applyEquippedMelee(p);
        p.setInt(UpdateFields.UNIT_FIELD_HEALTH, p.maxHealth());
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
    }

    private void stats() {
        if (ClasslessCharacterPolicy.isClassless(p)) {
            p.hero.heroStats.backfillUnspent(mgr.levelStats, p.race, p.level);
            ClasslessCharacterPolicy.applyStartingStats(p, mgr.levelStats);
        } else {
            p.initStatsForLevel(mgr.levelStats);
        }
        p.experience.xp = Math.min(spec.xp(), Math.max(0, mgr.levelStats.xpForLevel(p.level) - 1));
        p.setInt(UpdateFields.PLAYER_XP, p.experience.xp);
    }

    /** Quest and talent spells first: a trainer teaches the higher ranks only after rank 1. */
    private void learnSpells() {
        for (int spell : spec.untaught() ? List.<Integer>of() : questSpells) {
            if (mgr.spellBaseLevel.getOrDefault(spell, 0) <= p.level) {
                LearningEffects.learnSpell(world.spells, p, spell);
            }
        }
        for (int spell : spec.spells()) {
            // War Caster is only a name: the server has no data of it.
            if (world.spells.catalog.info(spell) == null && spell != FreeEquipment.WAR_CASTER) {
                problem("unknown spell " + spell);
            } else {
                LearningEffects.learnSpell(world.spells, p, spell);
            }
        }
        Set<TrainerSpell> rows = classTrainerSpells();
        boolean learned = !spec.untaught();
        while (learned) {
            learned = false;
            for (TrainerSpell row : rows) {
                if (row.lessons().stream().allMatch(s -> mgr.skillLineAbilities.fitsClassAndRace(p, s))
                        && TrainerService.state(p, row, mgr) == TrainerHandler.TRAINER_SPELL_GREEN) {
                    row.lessons().forEach(s -> LearningEffects.learnSpell(world.spells, p, s));
                    learned = true;
                }
            }
        }
    }

    private Set<TrainerSpell> classTrainerSpells() {
        Set<TrainerSpell> rows = new LinkedHashSet<>();
        for (Map.Entry<Integer, Integer> trainer : mgr.trainerClass.entrySet()) {
            if (trainer.getValue() == p.clazz
                    && mgr.trainerTypeByEntry.getOrDefault(trainer.getKey(), -1) == TRAINER_TYPE_CLASS) {
                rows.addAll(mgr.spellsForTrainer(trainer.getKey()));
            }
        }
        return rows;
    }

    private void maximizeSkills() {
        int max = SkillRange.maxForLevel(p.level);
        for (int slot = 0; slot < SKILL_SLOTS; slot++) {
            int skill = p.getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3) & 0xFFFF;
            if (skill != 0 && SkillRange.isLevelRange(skill)) {
                p.skills.learnSkill(skill, FreeEquipment.untrainedSkill(p, skill) ? 1 : max, FreeEquipment.skillMax(p, skill), 0);
            }
        }
        spec.skills().forEach((skill, value) -> {
            if (SkillRange.isLevelRange(skill)) {
                p.skills.learnSkill(skill, value, FreeEquipment.skillMax(p, skill), 0);
                return;
            }
            int rank = (value + SKILLS_PER_RANK - 1) / SKILLS_PER_RANK;
            p.skills.learnSkill(skill, value, rank * SKILLS_PER_RANK, rank);
            ProfessionSpells.grant(p, skill, mgr.skillLineAbilities, null);
        });
    }

    private void undress(int slot) {
        if (slot >= 0) {
            p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot
                    && spec.items().stream().noneMatch(listed -> listed.id() == i.entry));
        }
    }

    /** Listed gear replaces the start weapons and the start clothes in its place; other start clothes stay on. */
    private void items() {
        if (!spec.items().isEmpty()) {
            p.items.values().removeIf(i -> i.bag == 0 && i.slot >= SLOT_MAINHAND && i.slot <= SLOT_RANGED);
        }
        for (TestCharacter.Stack stack : spec.items()) {
            if (mgr.item(stack.id()) == null) {
                problem("unknown item " + stack.id());
            } else if (stack.count() == 1 && !stack.carried()) {
                undress(mgr.destEquipSlot(p, mgr.item(stack.id()).inventoryType));
                mgr.giveNamedStartItems(p, new int[]{stack.id()}, world::nextItemGuid);
            } else {
                mgr.storeNewItem(p, stack.id(), stack.count(), world::nextItemGuid);
            }
            if (stack.durability() != TestCharacter.Stack.WHOLE) {
                p.items.values().stream().filter(i -> i.entry == stack.id())
                        .forEach(i -> i.durability = Math.min(i.maxDurability, stack.durability()));
            }
        }
        for (TestCharacter.Stack stack : spec.items()) {
            for (var it : p.items.values()) {
                if (stack.property() != 0 && it.entry == stack.id()) {
                    it.randomProperty = stack.property();
                    RandomProperties.apply(it, mgr.item(it.entry));
                }
            }
        }
        // With nothing listed the character keeps what its creation put in the slot.
        if (!spec.items().isEmpty() || spec.ammo() != 0) {
            p.setInt(UpdateFields.PLAYER_AMMO_ID, spec.ammo());
            AutoShot.equipCarriedAmmo(world, p);
        }
        if (AutoShot.shootsAmmo(world, p) && !AutoShot.canShoot(world, p)) {
            problem("no ammunition for its bow or gun");
        }
    }

    /** The standing its items ask for. */
    private void reputations() {
        ReputationPersist.begin(p, mgr);
        for (Item it : p.items.values()) {
            ItemTemplate t = mgr.item(it.entry);
            if (t != null && !ReputationPrices.earned(p, t)) {
                p.reputations.raise(t.requiredReputationFaction, t.requiredReputationRank);
            }
        }
    }

    /** What the player could not put back on after taking it off. */
    private void unfitGear() {
        for (Item it : List.copyOf(p.items.values())) {
            if (it.bag == 0 && it.slot < Player.EQUIPMENT_SLOT_END
                    && EquipRules.wear(p, it, it.slot, mgr::item) != EquipRules.OK) {
                problem("cannot wear item " + it.entry);
            }
        }
    }

    private void quests() {
        p.rewardedQuests.addAll(spec.questsRewarded());
        int slot = 0;
        for (int id : spec.questsComplete()) {
            QuestTemplate q = mgr.quest(id);
            if (q == null) {
                problem("unknown quest " + id);
                continue;
            }
            p.questLogId[slot] = id;
            p.questLogState[slot] = Content.QUEST_STATE_COMPLETE;
            p.questLogCounts[slot] = new int[]{q.reqCreatureOrGOCount1(), q.reqCreatureOrGOCount2(),
                    q.reqCreatureOrGOCount3(), q.reqCreatureOrGOCount4()};
            p.questLogItemCount[slot] = new int[]{
                    questItem(q.reqItemId1(), q.reqItemCount1()), questItem(q.reqItemId2(), q.reqItemCount2()),
                    questItem(q.reqItemId3(), q.reqItemCount3()), questItem(q.reqItemId4(), q.reqItemCount4())};
            slot++;
        }
        for (int id : spec.questsActive()) {
            if (mgr.quest(id) == null) {
                problem("unknown quest " + id);
                continue;
            }
            p.questLogId[slot++] = id;
        }
        Content.syncQuestLogFields(p);
    }

    private int questItem(int item, int count) {
        if (item != 0) {
            mgr.storeNewItem(p, item, count, world::nextItemGuid);
        }
        return count;
    }

    private void bar() {
        if (spec.bar().isEmpty()) {
            return;
        }
        Arrays.fill(p.actionButtons, 0);
        for (int i = 0; i < Math.min(BAR_SLOTS, spec.bar().size()); i++) {
            int spell = spec.bar().get(i);
            if (!p.spells.contains(spell)) {
                problem("does not know bar spell " + spell);
                continue;
            }
            p.actionButtons[i] = spell;
            for (int first : STANCE_BARS.getOrDefault(p.clazz, new int[0])) {
                p.actionButtons[first + i] = spell;
            }
        }
    }

    /**
     * The client lifts a character that starts just under the ground, but now and then it falls out of the world. One
     * that starts deeper stands in a cave or a mine.
     */
    private void place() {
        TestCharacter.Place at = spec.place();
        if (spec.npc() != 0) {
            at = inFrontOf(spec.npc());
        }
        if (at == null) {
            return;
        }
        float under = world.terrain.at(at.map(), at.x(), at.y(), at.z()) - at.z();
        if (under > SINKS_IN_YARDS && under < LineOfSight.FLOOR_STEP_YARDS) {
            problem("starts %.1f yards under the ground, z should be %.1f".formatted(under, at.z() + under));
        }
        p.mapId = at.map();
        p.zoneId = spec.zone();
        p.relocate(at.x(), at.y(), at.z(), at.o());
    }

    private TestCharacter.Place inFrontOf(int npc) {
        for (Spawn s : mgr.creatureSpawns()) {
            if (s.entry() == npc) {
                float x = s.x() + spec.distance() * (float) Math.cos(s.o());
                float y = s.y() + spec.distance() * (float) Math.sin(s.o());
                return new TestCharacter.Place(s.map(), x, y, ground(s, x, y), (float) ((s.o() + Math.PI) % (2 * Math.PI)));
            }
        }
        problem("npc " + npc + " has no spawn, left at the race start");
        return null;
    }

    /** The floor there; the height of the npc when this server has no map data. */
    private float ground(Spawn npc, float x, float y) {
        return StartHeight.of(world.surfaces(), world.terrain.asHeight(), npc.map(), npc.x(), npc.y(), npc.z(), x, y);
    }

    private void problem(String what) {
        problems.add(spec.name() + ": " + what);
    }
}
