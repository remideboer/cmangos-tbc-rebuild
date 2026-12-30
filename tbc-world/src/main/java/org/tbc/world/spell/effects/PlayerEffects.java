package org.tbc.world.spell.effects;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Unit;
import org.tbc.world.pvp.Honor;
import org.tbc.world.spell.SpellEngine;

import static org.tbc.world.spell.SpellEngine.EFFECT_ADD_FARSIGHT;
import static org.tbc.world.spell.SpellEngine.EFFECT_ADD_HONOR;
import static org.tbc.world.spell.SpellEngine.EFFECT_DUEL;
import static org.tbc.world.spell.SpellEngine.EFFECT_INEBRIATE;
import static org.tbc.world.spell.SpellEngine.EFFECT_KILL_CREDIT_GROUP;
import static org.tbc.world.spell.SpellEngine.EFFECT_PLAY_MUSIC;
import static org.tbc.world.spell.SpellEngine.EFFECT_PLAY_SOUND;
import static org.tbc.world.spell.SpellEngine.EFFECT_QUEST_COMPLETE;
import static org.tbc.world.spell.SpellEngine.EFFECT_QUEST_FAIL;
import static org.tbc.world.spell.SpellEngine.EFFECT_REPUTATION;

import org.tbc.world.entity.Player;

/**
 * Effects on the course of a character: quests, honor, reputation, a duel, drink, far sight, and the sounds a player
 * hears.
 *
 * <p>Changes when: one of these effects works in another way. What a character learns is in {@link LearningEffects}.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@code ScriptStart} (quest events),
 * {@code ReputationGains} and {@code Honor} (what is gained).
 */
public final class PlayerEffects {

    private PlayerEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_QUEST_COMPLETE, (e, caster, target, sp, now) -> {
            questComplete(e, target, sp.misc());
            return 0;
        });
        t.register(EFFECT_QUEST_FAIL, (e, caster, target, sp, now) -> {
            questFail(e, target, sp.misc());
            return 0;
        });
        t.register(EFFECT_KILL_CREDIT_GROUP, (e, caster, target, sp, now) -> {
            killCreditGroup(e, target, sp.misc());
            return 0;
        });
        t.register(EFFECT_PLAY_MUSIC, (e, caster, target, sp, now) -> {
            playMusic(target, sp.misc());
            return 0;
        });
        t.register(EFFECT_PLAY_SOUND, (e, caster, target, sp, now) -> {
            playSound(target, sp.misc());
            return 0;
        });
        t.register(EFFECT_REPUTATION, (e, caster, target, sp, now) -> {
            modifyReputation(target, sp.misc(), (sp.minDmg() + sp.maxDmg()) / 2);
            return 0;
        });
        t.register(EFFECT_DUEL, (e, caster, target, sp, now) -> {
            duel(caster, target, sp.misc());
            return 0;
        });
        t.register(EFFECT_INEBRIATE, (e, caster, target, sp, now) -> {
            inebriate(e, target, Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2));
            return 0;
        });
        t.register(EFFECT_ADD_HONOR, (e, caster, target, sp, now) -> {
            addHonor(target, Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2));
            return 0;
        });
        t.register(EFFECT_ADD_FARSIGHT, (e, caster, target, sp, now) -> {
            if (caster instanceof Player p) {
                addFarsight(p, target.guid);
            }
            return 0;
        });
    }

    /** Effect 16 — SPELL_EFFECT_QUEST_COMPLETE. CMaNGOS AreaExploredOrEventHappens(misc). */
    public static void questComplete(SpellEngine e, Unit target, int questId) {
        if (!(target instanceof Player p)) {
            return;
        }
        e.rules.scripts.questEvent(p, questId, true);
    }

    /** Effect 100 — SPELL_EFFECT_INEBRIATE. CMaNGOS: player target, drunk += damage * 256, cap 0xFFFF. */
    public static void inebriate(SpellEngine e, Unit target, int drinks) {
        if (!(target instanceof Player p) || drinks <= 0) {
            return;
        }
        org.tbc.world.world.Drink.take(e.effectMap(), p, drinks);
    }

    /** Effect 147 — SPELL_EFFECT_QUEST_FAIL. CMaNGOS FailQuest(misc). */
    public static void questFail(SpellEngine e, Unit target, int questId) {
        if (!(target instanceof Player p)) {
            return;
        }
        e.rules.scripts.questEvent(p, questId, false);
    }

    /**
     * Effect 134 — SPELL_EFFECT_KILL_CREDIT_GROUP. CMaNGOS RewardPlayerAndGroupAtEventCredit(misc).
     * Kill Credit Greater Diemetradon 37907 is creature 21924. Solo only in v1.
     */
    public static void killCreditGroup(SpellEngine e, Unit target, int creatureId) {
        if (!(target instanceof Player p)) {
            return;
        }
        e.rules.scripts.questKill(p, creatureId);
    }

    /**
     * Effect 83 — SPELL_EFFECT_DUEL. CMaNGOS arbiter GO at midpoint; SMSG_DUEL_REQUESTED.
     * Duel 7266 misc GO 21680.
     */
    public static void duel(Unit caster, Unit target, int flagEntry) {
        if (!(caster instanceof Player a)) {
            return;
        }
        if (!(target instanceof Player b) || a == b) {
            return;
        }
        if (a.duel.duelOpponent != null || b.duel.duelOpponent != null) {
            return;
        }
        if (flagEntry <= 0) {
            return;
        }
        GameObject flag = new GameObject();
        flag.entry = flagEntry;
        flag.guid = Guid.HIGH_GAMEOBJECT | (a.guid & 0xFFFFFFFFL);
        flag.relocate((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f, a.z, a.o);
        a.duel.setDuelFlag(flag);
        a.duel.duelArbiterGuid = flag.guid;
        b.duel.duelArbiterGuid = flag.guid;
        a.duel.duelOpponent = b;
        b.duel.duelOpponent = a;
    }

    /**
     * Effect 132 — SPELL_EFFECT_PLAY_MUSIC. CMaNGOS PlayMusic(misc) to player target.
     * Ribbon Pole Music 46852 is SoundEntries 12319. SMSG_PLAY_MUSIC 0x277 uint32.
     */
    public static void playMusic(Unit target, int soundId) {
        if (!(target instanceof Player p)) {
            return;
        }
        p.playMusic(soundId);
    }

    /**
     * Effect 131 — SPELL_EFFECT_PLAY_SOUND. CMaNGOS PlayDirectSound(misc) to player target.
     * BOTM Jungle Madness Music 49963 is SoundEntries 7294. SMSG_PLAY_SOUND 0x2D2 uint32.
     */
    public static void playSound(Unit target, int soundId) {
        if (!(target instanceof Player p)) {
            return;
        }
        p.playSound(soundId);
    }

    /**
     * Effect 103 — SPELL_EFFECT_REPUTATION. CMaNGOS ModifyReputation(misc faction, damage).
     * Stormpike Reputation +5 is spell 21187, faction 730.
     */
    public static void modifyReputation(Unit target, int factionId, int amount) {
        if (!(target instanceof Player p) || factionId <= 0 || amount == 0) {
            return;
        }
        org.tbc.world.content.ReputationGains.spell(p, factionId, amount, org.tbc.world.world.Broadcaster.sink(p));
    }

    /**
     * Effect 72 — SPELL_EFFECT_ADD_FARSIGHT. CMaNGOS creates a dynobject focus then
     * Camera::SetView (updates PLAYER_FARSIGHT). Java: bind focus unit guid + camera.
     */
    public static void addFarsight(Player caster, long focusGuid) {
        if (caster == null || focusGuid == 0) {
            return;
        }
        caster.charms.setFarSightGuid(focusGuid);
        caster.charms.setCameraViewGuid(focusGuid);
    }

    /** Effect 45 — add honor points from damage (spell-algorithms.md). */
    public static void addHonor(Unit target, int amount) {
        if (!(target instanceof Player p) || amount <= 0) {
            return;
        }
        Honor.reward(p, null, 0, amount);
    }
}
