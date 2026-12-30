package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.HeroTrainerXp;
import org.tbc.world.content.Content;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.ProfessionSpells;
import org.tbc.world.content.SkillRanks;
import org.tbc.world.content.ReputationPrices;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.content.SpellChainNode;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.SpellBook;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Learning;
import org.tbc.world.spell.effects.LearningEffects;
import org.tbc.world.training.PrimaryProfessions;
import org.tbc.world.world.World;
import org.tbc.world.training.FreeEquipment;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * The window of a trainer: which lessons there are, which of them this player can take, and buying one. Layout:
 * spec/03-protocol/packets/trainer.md
 *
 * <p>Changes when: lessons are shown, paid or taught in another way. Whether a player is ready for one is in
 * {@link TrainerService}.
 * <p>Works with: {@link TrainerSpell} (one lesson), {@link PrimaryProfessions} (how many professions somebody may
 * have), {@code ClasslessTrainerPolicy} and {@link HeroTrainer} (a Hero at a class trainer), {@link ObjectMgr} (which
 * lessons an NPC has).
 */
public final class TrainerHandler {
    /** Player.h TRAINER_SPELL_GREEN. */
    public static final int TRAINER_SPELL_GREEN = 0;
    /** Player.h TRAINER_SPELL_RED. */
    public static final int TRAINER_SPELL_RED = 1;
    /** Player.h TRAINER_SPELL_GRAY. */
    public static final int TRAINER_SPELL_GRAY = 2;
    /** SharedDefines.h TRAINER_TYPE_CLASS. */
    public static final int TRAINER_TYPE_CLASS = 0;
    /** SharedDefines.h TRAINER_TYPE_MOUNTS. */
    public static final int TRAINER_TYPE_MOUNTS = 1;
    /** SharedDefines.h TRAINER_TYPE_TRADESKILLS. */
    public static final int TRAINER_TYPE_TRADESKILLS = 2;
    /** SharedDefines.h TRAINER_TYPE_PETS. */
    public static final int TRAINER_TYPE_PETS = 3;
    /** mangos.sql mangos_string 51 LANG_NPC_TAINER_HELLO. */
    public static final String DEFAULT_GREETING = "Hello! Ready for some training?";
    /** Spell.dbc Apprentice Blacksmith — EFFECT_SKILL_STEP skill 164. */
    public static final int SPELL_APPRENTICE_BLACKSMITH = 2020;
    public static final int SKILL_BLACKSMITHING = 164;
    /** SpellVisualKit.dbc — trainer cast-on-self VFX when a spell/skill is bought. */
    public static final int TRAINER_LEARN_VISUAL_KIT = 0xB3;
    /** SpellVisualKit.dbc — player learn impact (8606 learn SFX). */
    public static final int PLAYER_LEARN_IMPACT_KIT = 0x016A;

    private TrainerHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_TRAINER_BUY_SPELL, TrainerHandler::buySpell)
                .register(Opcodes.CMSG_TRAINER_LIST, TrainerHandler::list);
    }

    public static void list(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        Player player = s.player();
        long guid = in.getU64();
        Creature npc = world.content.npcs.find(player, world.map(player.mapId, player.instanceId), guid,
                Content.UNIT_NPC_FLAG_TRAINER);
        if (npc == null) {
            return;
        }
        sendList(player, npc, world.objectMgr, s::send);
    }

    public static void sendList(Player p, Creature c, ObjectMgr mgr, BiConsumer<Integer, byte[]> send) {
        byte[] payload = encodeList(p, c, mgr);
        if (payload != null) {
            send.accept(Opcodes.SMSG_TRAINER_LIST, payload);
        }
    }

    static byte[] encodeList(Player p, Creature c, ObjectMgr mgr) {
        if ((c.npcFlags & Content.UNIT_NPC_FLAG_TRAINER) == 0) {
            return null;
        }
        if (!isTrainerOf(p, c, mgr)) {
            return null;
        }
        List<TrainerSpell> rows = rowsFor(p, c.entry, mgr);
        java.util.ArrayList<TrainerSpell> listed = new java.util.ArrayList<>();
        boolean hero = HeroTrainer.active(p, c, mgr);
        int openTier = hero ? HeroTrainer.openTier(p, c, mgr) : 0;
        for (TrainerSpell s : rows) {
            if (hero && HeroTrainerXp.tierOf(HeroTrainer.requiredLevel(s, mgr)) > openTier) {
                continue;
            }
            if (!org.tbc.world.classless.ClasslessTrainerPolicy.listIncludes(p, s.spell())) {
                continue;
            }
            // CMaNGOS IsSpellFitByClassAndRace — classless always fits (no SkillLineAbility classmask).
            if (!mgr.skillLineAbilities.fitsClassAndRace(p, s.spell())) {
                continue;
            }
            listed.add(s);
        }
        // CMaNGOS still sends TRAINER_LIST with count 0 + greeting (empty UI, not silent drop).
        int trainerType = mgr.trainerType(c.entry);
        String greeting = hero ? HeroTrainer.greeting(p, c, mgr) : DEFAULT_GREETING;
        boolean paysXp = hero && HeroTrainerXp.paysXp(p);
        WowBuffer b = new WowBuffer(16 + listed.size() * 38 + greeting.length() + 1);
        b.putU64(c.guid);
        b.putU32(trainerType);
        b.putU32(listed.size());
        for (TrainerSpell s : listed) {
            int state = TrainerService.state(p, s, mgr);
            if (paysXp && state == TRAINER_SPELL_GREEN && p.experience.xp < HeroTrainer.spellPrice(s, mgr)) {
                state = TRAINER_SPELL_RED;
            }
            int reqAb0 = s.reqAbility0();
            int reqAb1 = s.reqAbility1();
            int reqAb2 = s.reqAbility2();
            if (reqAb0 == 0 && reqAb1 == 0) {
                SpellChainNode chain = mgr.spellChain.get(s.spell());
                if (chain != null) {
                    // NPCHandler SendTrainerSpellHelper — fill prev/req from spell_chain when SQL null.
                    if (chain.prev() != 0) {
                        reqAb0 = chain.prev();
                    } else if (chain.req() != 0) {
                        reqAb0 = chain.req();
                    }
                    if (chain.prev() != 0 && chain.req() != 0) {
                        reqAb1 = chain.req();
                    }
                }
            }
            b.putU32(s.spell());
            b.putU8(state);
            b.putU32(copperCost(p, c, s, hero, mgr));
            b.putU32(0);
            b.putU32(PrimaryProfessions.cost(mgr, s));
            b.putU8(hero ? HeroTrainer.requiredLevel(s, mgr) : s.reqLevel());
            b.putU32(s.reqSkill());
            b.putU32(s.reqSkillValue());
            b.putU32(reqAb0);
            b.putU32(reqAb1);
            b.putU32(reqAb2);
        }
        b.putCString(greeting);
        return b.array();
    }

    /** An XP price is sent as 0 copper: the client disables Train when the purse is too small. */
    private static int copperCost(Player p, Creature npc, TrainerSpell row, boolean heroXpRules, ObjectMgr mgr) {
        if (!heroXpRules) {
            int full = org.tbc.world.classless.ClasslessTrainerPolicy.effectiveCost(p, row.cost());
            // A Hero has prices of its own.
            return org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)
                    ? full : ReputationPrices.price(mgr, p, npc, full);
        }
        return HeroTrainerXp.paysXp(p) ? 0 : Math.max(0, row.cost());
    }

    /** Extra gossip row for a Hero, or null. */
    public static GossipMenuItem heroTierOption(Player p, Creature c, ObjectMgr mgr, int menuId, int index) {
        return HeroTrainer.tierOption(p, c, mgr, menuId, index);
    }

    /** @return false when the gossip option is not the Hero tier option */
    public static boolean selectHeroTier(int option, Player p, Creature c, ObjectMgr mgr,
                                         BiConsumer<Integer, byte[]> send) {
        if (option != HeroTrainer.GOSSIP_OPTION_OPEN_TIER) {
            return false;
        }
        HeroTrainer.openNextTier(p, c, mgr, send);
        return true;
    }

    /**
     * Class trainers whose entry list was seeded for heroes also have the real class template.
     * A class character sees the template. A hero sees the seed rows, plus template spells the seed does not repeat.
     * Every path remaps trainer Judgement 10321 → 20271 so the client gets the tipped spell.
     */
    static List<TrainerSpell> rowsFor(Player p, int entry, ObjectMgr mgr) {
        return FreeEquipment.offers(p, mgr.trainerType(entry) == TRAINER_TYPE_CLASS, ownRows(p, entry, mgr));
    }

    private static List<TrainerSpell> ownRows(Player p, int entry, ObjectMgr mgr) {
        List<TrainerSpell> merged = mgr.spellsForTrainer(entry);
        if (mgr.trainerType(entry) != TRAINER_TYPE_CLASS) {
            return offerJudgement(merged);
        }
        int tmpl = mgr.trainerTemplateId.getOrDefault(entry, 0);
        List<TrainerSpell> fromTemplate = tmpl == 0
                ? List.of()
                : mgr.trainerTemplateSpells.getOrDefault(tmpl, List.of());
        List<TrainerSpell> direct = mgr.trainerSpells.getOrDefault(entry, List.of());
        if (fromTemplate.isEmpty() || direct.isEmpty()) {
            return offerJudgement(merged);
        }
        if (!org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return offerJudgement(fromTemplate);
        }
        java.util.HashSet<Integer> heroIds = new java.util.HashSet<>();
        for (TrainerSpell row : direct) {
            heroIds.add(offerJudgementSpell(row.spell()));
        }
        java.util.ArrayList<TrainerSpell> out = new java.util.ArrayList<>();
        for (TrainerSpell row : fromTemplate) {
            TrainerSpell offered = offerJudgementRow(row);
            if (!heroIds.contains(offered.spell())) {
                out.add(offered);
            }
        }
        out.addAll(direct);
        return offerJudgement(out);
    }

    /** npc_trainer 10321 is a blank learn-spell; offer Judgement 20271 instead. */
    static List<TrainerSpell> offerJudgement(List<TrainerSpell> rows) {
        if (rows == null || rows.isEmpty()) {
            return rows == null ? List.of() : rows;
        }
        java.util.ArrayList<TrainerSpell> out = new java.util.ArrayList<>(rows.size());
        java.util.HashSet<Integer> seen = new java.util.HashSet<>();
        for (TrainerSpell row : rows) {
            TrainerSpell offered = offerJudgementRow(row);
            if (seen.add(offered.spell())) {
                out.add(offered);
            }
        }
        return out;
    }

    static TrainerSpell offerJudgementRow(TrainerSpell row) {
        if (row == null) {
            return null;
        }
        return row.withSpell(offerJudgementSpell(row.spell()));
    }

    static int offerJudgementSpell(int spell) {
        return spell == org.tbc.world.spell.Judgement.TRAINER_SPELL
                ? org.tbc.world.spell.Judgement.SPELL
                : spell;
    }

    /** Delegates to ObjectMgr — gossip and trainer packets share one rule. */
    static boolean isTrainerOf(Player p, Creature c, ObjectMgr mgr) {
        return mgr.isTrainerOf(p, c);
    }

    public static void buySpell(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        int spell = in.remaining() >= 4 ? in.getU32() : 0;
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), guid,
                Content.UNIT_NPC_FLAG_TRAINER);
        if (npc == null) {
            return;
        }
        if (!isTrainerOf(p, npc, world.objectMgr)) {
            return;
        }
        TrainerSpell row = null;
        List<TrainerSpell> rows = rowsFor(p, npc.entry, world.objectMgr);
        for (TrainerSpell t : rows) {
            if (t.spell() == spell) {
                row = t;
                break;
            }
        }
        if (row == null) {
            return;
        }
        boolean hero = HeroTrainer.active(p, npc, world.objectMgr);
        int cost = copperCost(p, npc, row, hero, world.objectMgr);
        int xpPrice = hero && HeroTrainerXp.paysXp(p) ? HeroTrainer.spellPrice(row, world.objectMgr) : 0;
        if (p.money < cost || p.experience.xp < xpPrice) {
            return;
        }
        if (hero && HeroTrainerXp.tierOf(HeroTrainer.requiredLevel(row, world.objectMgr))
                > HeroTrainer.openTier(p, npc, world.objectMgr)) {
            return;
        }
        if (!org.tbc.world.classless.ClasslessTrainerPolicy.listIncludes(p, spell)) {
            return;
        }
        if (!world.objectMgr.skillLineAbilities.fitsClassAndRace(p, spell)) {
            return;
        }
        if (TrainerService.state(p, row, world.objectMgr) != TRAINER_SPELL_GREEN) {
            return;
        }
        p.setMoney(p.money - cost);
        // ModifyMoney → client bag copper (vendor buy / bank slot same pattern).
        var coin = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(coin.opcode(), coin.payload());
        if (xpPrice > 0) {
            HeroTrainer.payXp(p, xpPrice, s::send);
        }
        // CMaNGOS HandleTrainerBuySpellOpcode — learn VFX before teach / SUCCEEDED.
        WowBuffer visual = new WowBuffer(12);
        visual.putU64(guid);
        visual.putU32(TRAINER_LEARN_VISUAL_KIT);
        s.send(Opcodes.SMSG_PLAY_SPELL_VISUAL, visual.array());
        WowBuffer impact = new WowBuffer(12);
        impact.putU64(p.guid);
        impact.putU32(PLAYER_LEARN_IMPACT_KIT);
        s.send(Opcodes.SMSG_PLAY_SPELL_IMPACT, impact.array());
        if (row.teaches().isEmpty()) {
            teach(p, world, spell, row);
        }
        WowBuffer ok = new WowBuffer(12);
        ok.putU64(guid);
        ok.putU32(spell);
        s.send(Opcodes.SMSG_TRAINER_BUY_SUCCEEDED, ok.array());
        if (row.teaches().isEmpty()) {
            SpellBook.sendLearned(p, world.objectMgr.skillLineAbilities, spell, s::send);
        }
        row.teaches().forEach(lesson -> Learning.teach(world.spells, p, lesson));
        if (world != null) {
            SkillRanks.grant(p, world.objectMgr.skillLineAbilities, spell, s::send);
            ProfessionSpells.grantKnown(p, world.objectMgr.skillLineAbilities, s::send);
        }
        if (PrimaryProfessions.refresh(p)) {
            var places = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_CHARACTER_POINTS2));
            s.send(places.opcode(), places.payload());
        }
        if (hero) {
            // The client only knows copper: a new list shows the XP left and what is now too expensive.
            sendList(p, npc, world.objectMgr, s::send);
        }
    }

    /** learnSpell + profession skill step when the trainer row is a primary first-rank. */
    static void teach(Player p, World world, int spell, TrainerSpell row) {
        if (!p.spells.contains(spell)) {
            p.spells.add(spell);
        }
        if (world != null && world.spells != null) {
            LearningEffects.learnSpell(world.spells, p, spell);
        }
        if (row.primaryProfessionFirstRank()) {
            int skill = skillForProfessionSpell(spell);
            if (skill != 0) {
                p.skills.learnSkill(skill, 1, 75, 1);
            }
        }
        if (spell == SPELL_APPRENTICE_BLACKSMITH && !p.skills.hasSkill(SKILL_BLACKSMITHING)) {
            p.skills.learnSkill(SKILL_BLACKSMITHING, 1, 75, 1);
        }
        int gather = gatherSkill(world, spell);
        if (gather != 0 && p.skills.skillValue(gather) < 1) {
            p.skills.learnSkill(gather, 1, 75, 1);
        }
    }

    /** Skill line of a gather profession spell. Other professions stay on their own trainer path. */
    static int gatherSkill(World world, int spell) {
        if (world == null) {
            return 0;
        }
        SkillLineAbility.Entry e = world.objectMgr.skillLineAbilities.bySpell(spell);
        if (e == null) {
            return 0;
        }
        int skill = e.skillId();
        if (skill == Content.SKILL_HERBALISM || skill == Content.SKILL_MINING || skill == Content.SKILL_SKINNING) {
            return skill;
        }
        return 0;
    }

    static int skillForProfessionSpell(int spell) {
        if (spell == SPELL_APPRENTICE_BLACKSMITH) {
            return SKILL_BLACKSMITHING;
        }
        return 0;
    }
}
