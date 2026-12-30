package org.tbc.world.session;

import org.tbc.world.classless.HeroTrainerXp;
import org.tbc.world.content.Content;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * A Hero at a class trainer when {@link HeroTrainerXp} is on: price, tiers and what the trainer says.
 *
 * <p>Changes when: the price, the tiers or the talk of a class trainer for a Hero changes. An ordinary class is served
 * by {@link TrainerHandler} alone.
 * <p>Works with: {@link HeroTrainerXp} (whether this is on, and what it costs), {@link TrainerHandler} (asks it for
 * each lesson and tier), {@link GossipMenuItem} (the option to open a tier), {@link TrainerSpell} (one lesson).
 */
final class HeroTrainer {
    /** Not a CMaNGOS option id (GossipDef.h stops at 18, bots use 99). */
    static final int GOSSIP_OPTION_OPEN_TIER = 200;
    private static final int GOSSIP_ICON_TRAINER = 3;

    private HeroTrainer() {}

    static boolean active(Player p, Creature c, ObjectMgr mgr) {
        return HeroTrainerXp.active(p) && (c.npcFlags & Content.UNIT_NPC_FLAG_TRAINER) != 0
                && mgr.trainerType(c.entry) == TrainerHandler.TRAINER_TYPE_CLASS && mgr.isTrainerOf(p, c);
    }

    static int requiredLevel(TrainerSpell row, ObjectMgr mgr) {
        return row.reqLevel() > 0 ? row.reqLevel() : mgr.spellBaseLevel.getOrDefault(row.spell(), 0);
    }

    /** Bought, or already used before tiers existed: a Hero who knows a spell of a tier has that tier. */
    static int openTier(Player p, Creature c, ObjectMgr mgr) {
        int tier = Math.max(1, p.hero.heroTrainerTiers.bought(trainerClass(c, mgr)));
        for (TrainerSpell row : TrainerHandler.rowsFor(p, c.entry, mgr)) {
            if (p.spells.contains(row.spell())) {
                tier = Math.max(tier, HeroTrainerXp.tierOf(requiredLevel(row, mgr)));
            }
        }
        return tier;
    }

    /** The tier for sale here, whatever the level of the Hero; 0 when this trainer has nothing beyond the open one. */
    private static int nextTier(Player p, Creature c, ObjectMgr mgr) {
        int next = openTier(p, c, mgr) + 1;
        return TrainerHandler.rowsFor(p, c.entry, mgr).stream()
                .anyMatch(row -> HeroTrainerXp.tierOf(requiredLevel(row, mgr)) >= next) ? next : 0;
    }

    static int spellPrice(TrainerSpell row, ObjectMgr mgr) {
        return HeroTrainerXp.spellPrice(requiredLevel(row, mgr));
    }

    /** Spends from the bar of the current level; never costs a level. */
    static void payXp(Player p, int price, BiConsumer<Integer, byte[]> send) {
        p.experience.xp -= price;
        p.setInt(UpdateFields.PLAYER_XP, p.experience.xp);
        p.dirty = true;
        var bar = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_XP));
        send.accept(bar.opcode(), bar.payload());
    }

    /** The trainer window has no field for an XP price, so the text above the list carries it. */
    static String greeting(Player p, Creature c, ObjectMgr mgr) {
        StringBuilder out = new StringBuilder();
        if (HeroTrainerXp.paysXp(p)) {
            out.append("You have ").append(p.experience.xp).append(" XP. A spell costs ").append(HeroTrainerXp.perLevel())
                    .append(" XP per required level, at least ").append(HeroTrainerXp.spellPrice(0)).append('.');
        } else {
            out.append(TrainerHandler.DEFAULT_GREETING);
        }
        int next = nextTier(p, c, mgr);
        if (next > 0) {
            out.append(" Next: levels ").append(levels(next)).append(", ").append(price(p, next)).append('.');
        }
        return out.toString();
    }

    /** "Open levels 10-19", below the Train option; null when there is nothing to open yet. */
    static GossipMenuItem tierOption(Player p, Creature c, ObjectMgr mgr, int menuId, int index) {
        if (!active(p, c, mgr)) {
            return null;
        }
        int next = nextTier(p, c, mgr);
        if (next == 0 || p.level < HeroTrainerXp.firstLevel(next)) {
            return null;
        }
        boolean xp = HeroTrainerXp.paysXp(p);
        String offer = "Open training for levels " + levels(next) + (xp ? " (" + price(p, next) + ")" : "");
        return new GossipMenuItem(menuId, index, GOSSIP_ICON_TRAINER, offer, GOSSIP_OPTION_OPEN_TIER,
                Content.UNIT_NPC_FLAG_TRAINER, 0, xp ? 0 : HeroTrainerXp.tierPriceCopper(next),
                offer + "?", 0);
    }

    static void openNextTier(Player p, Creature c, ObjectMgr mgr, BiConsumer<Integer, byte[]> send) {
        if (tierOption(p, c, mgr, 0, 0) == null) {
            return;
        }
        int next = nextTier(p, c, mgr);
        boolean xp = HeroTrainerXp.paysXp(p);
        if (xp ? p.experience.xp < HeroTrainerXp.tierPrice(next) : p.money < HeroTrainerXp.tierPriceCopper(next)) {
            send.accept(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(0, 0, 0, 0,
                    "Levels " + levels(next) + " cost " + price(p, next) + (xp ? "; you have " + p.experience.xp + "." : "."), 0));
            send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
            return;
        }
        if (xp) {
            payXp(p, HeroTrainerXp.tierPrice(next), send);
        } else {
            p.setMoney(p.money - HeroTrainerXp.tierPriceCopper(next));
            var coin = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
            send.accept(coin.opcode(), coin.payload());
        }
        p.hero.heroTrainerTiers.open(trainerClass(c, mgr), next);
        p.dirty = true;
        TrainerHandler.sendList(p, c, mgr, send);
    }

    private static int trainerClass(Creature c, ObjectMgr mgr) {
        return mgr.trainerClass.getOrDefault(c.entry, 0);
    }

    private static String levels(int tier) {
        return HeroTrainerXp.firstLevel(tier) + "-" + HeroTrainerXp.lastLevel(tier);
    }

    private static String price(Player p, int tier) {
        return HeroTrainerXp.paysXp(p) ? HeroTrainerXp.tierPrice(tier) + " XP"
                : HeroTrainerXp.tierPriceCopper(tier) / 10_000 + " gold";
    }
}
