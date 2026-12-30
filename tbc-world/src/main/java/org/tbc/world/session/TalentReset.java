package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.SpellBook;
import org.tbc.world.content.Talent;
import org.tbc.world.content.Talents;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.LearningEffects;
import org.tbc.world.spell.effects.PetEffects;
import org.tbc.world.world.World;

import java.util.Set;

/**
 * Talents that come and go: the spells with them, and a class trainer who takes all back (Player::resetTalents).
 *
 * <p>Changes when: another thing comes with a talent, or giving talents back costs something else.
 * <p>Works with: {@link Talents} (points and ranks), {@link SpellBook} (learns and forgets), {@link UpdateBuilder}
 * (shows the free points), {@link PetitionHandler} (says that there is not enough money), {@link SpellCancelHandler}
 * (takes off the buffs that go with it).
 */
final class TalentReset {
    /** "Untalent Visual Effect", cast by the trainer. */
    static final int SPELL_VISUAL = 14867;
    /** ItemPrototype.h BUY_ERR_NOT_ENOUGHT_MONEY. */
    private static final int NOT_ENOUGH_MONEY = 2;

    private TalentReset() {
    }

    /** MSG_TALENT_WIPE_CONFIRM: the player accepted the price. */
    static void confirm(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            return;
        }
        Player p = s.player();
        Creature trainer = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), in.getU64(),
                Content.UNIT_NPC_FLAG_TRAINER);
        if (trainer == null || !p.alive()
                || !Talents.canReset(world.objectMgr, p, trainer)) {
            return;
        }
        int cost = Talents.spent(world.objectMgr, p) == 0 ? 0 : Talents.resetCost(p);
        if (p.money < cost) {
            PetitionHandler.buyFailed(s, 0, 0, NOT_ENOUGH_MONEY);
            Talents.sendConfirm(0, 0, s::send);
            return;
        }
        Set<Integer> ranks = Talents.ranks(world.objectMgr);
        for (Talent t : Talents.own(world.objectMgr, p)) {
            for (int i = 0; i < Talents.MAX_RANK; i++) {
                forget(s, world, t.rank(i), ranks);
            }
        }
        if (cost > 0) {
            p.setMoney(p.money - cost);
            p.talentResetCost = cost;
            p.talentResetSec = System.currentTimeMillis() / 1000;
        }
        world.spells.bindEffectMap(world.map(p.mapId, p.instanceId));
        PetEffects.dismissPet(world.spells, p);
        sendPoints(s, world);
        world.creatureCast(trainer, p, SPELL_VISUAL);
    }

    /** Free points, and the purse that may have paid for them. */
    static void sendPoints(WorldSession s, World world) {
        Player p = s.player();
        Talents.refreshPoints(world.objectMgr, p);
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_CHARACTER_POINTS1,
                UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(upd.opcode(), upd.payload());
    }

    /** Player::learnSpell for a talent: it takes the place of the lower ranks and brings its own spells along. */
    static void learn(WorldSession s, World world, Talent talent, int spell) {
        Set<Integer> ranks = Talents.ranks(world.objectMgr);
        for (int i = 0; i < Talents.MAX_RANK; i++) {
            forget(s, world, talent.rank(i), ranks);
        }
        teach(s, world, spell);
        for (int also : world.spells.rules.learnsWith.of(spell)) {
            teach(s, world, also);
        }
    }

    private static void teach(WorldSession s, World world, int spell) {
        Player p = s.player();
        if (!p.spells.contains(spell)) {
            LearningEffects.learnSpell(world.spells, p, spell);
            SpellBook.sendLearned(p, world.objectMgr.skillLineAbilities, spell, s::send);
        }
    }

    /** Player::removeSpell: also what it taught, the trainer's higher ranks, and the buffs or the form of it. */
    private static void forget(WorldSession s, World world, int spell, Set<Integer> talentRanks) {
        Player p = s.player();
        if (!p.spells.contains(spell)) {
            return;
        }
        p.removeSpell(spell);
        for (int also : world.spells.rules.learnsWith.of(spell)) {
            forget(s, world, also, talentRanks);
        }
        for (int higher : Talents.builtOn(world.objectMgr, p, spell)) {
            if (!talentRanks.contains(higher)) {
                forget(s, world, higher, talentRanks);
            }
        }
        end(s, world, spell);
        world.spells.rules.procRules.brings(spell).forEach(buff -> end(s, world, buff));
        WowBuffer gone = new WowBuffer(2);
        gone.putU16(spell);
        s.send(Opcodes.SMSG_REMOVED_SPELL, gone.array());
    }

    /** Unit::RemoveAurasByCasterSpell: the same buff from someone else stays. */
    private static void end(WorldSession s, World world, int spell) {
        Player p = s.player();
        if (p.auras.stream().anyMatch(a -> a.spellId() == spell && a.casterGuid() == p.guid)) {
            SpellCancelHandler.cancelAura(s, world, spell);
        }
    }

    /** At login: points are not stored, and characters from before {@code LearnsWith} miss what a talent taught. */
    static void restore(World world, Player p) {
        for (Talent t : Talents.own(world.objectMgr, p)) {
            int rank = Talents.spent(p, t);
            for (int also : rank == 0 ? Set.<Integer>of() : world.spells.rules.learnsWith.of(t.rank(rank - 1))) {
                if (!p.spells.contains(also)) {
                    p.spells.add(also);
                }
            }
        }
        Talents.refreshPoints(world.objectMgr, p);
    }
}
