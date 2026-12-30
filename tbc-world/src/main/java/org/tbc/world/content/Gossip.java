package org.tbc.world.content;

import static org.tbc.world.content.Content.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.AuctionHandler;
import org.tbc.world.session.TaxiHandler;
import org.tbc.world.session.TrainerHandler;

/**
 * The menu of an NPC when a player talks to it: the text, the options, the quests, and what a choice opens (CMaNGOS
 * NPCHandler.cpp, GossipDef.cpp).
 *
 * <p>Changes when: a choice in a menu opens something new, or the menu is shown in another way.
 * <p>Works with: {@link Content} (passes the question on), {@link ObjectMgr} (the options that this player sees),
 * {@link QuestGiver} (quests in the menu), {@link TrainerHandler}, {@link Vendor} and {@link TaxiHandler} (windows
 * that a choice opens).
 */
final class Gossip {

    private final ObjectMgr mgr;
    private final NpcAccess npcs;
    private final QuestGiver quests;
    private final Vendor vendor;

    Gossip(ObjectMgr mgr, NpcAccess npcs, QuestGiver quests, Vendor vendor) {
        this.mgr = mgr;
        this.npcs = npcs;
        this.quests = quests;
        this.vendor = vendor;
    }
    public void gossipHello(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature c = npcs.find(p, map, guid, NpcAccess.ANY);
        if (c == null) {
            return;
        }
        // Player::PrepareGossipMenu: a flight master first teaches its own node, and then only quests need a menu.
        if ((c.npcFlags & Content.UNIT_NPC_FLAG_FLIGHTMASTER) != 0 && FlightPaths.stop(mgr, c, p.team) != 0
                && mgr.gossipOptionsFor(p, c, c.gossipMenu(mgr.gossipMenuId(c.entry))).stream()
                        .anyMatch(it -> it.optionId() == GOSSIP_OPTION_TAXIVENDOR)
                && TaxiHandler.discover(p, c, mgr, send) && gossipQuests(p, c).isEmpty()) {
            return;
        }
        send.accept(Opcodes.SMSG_GOSSIP_MESSAGE, encodeGossip(p, c));
    }

    public void gossipSelect(Player p, GameMap map, WowBuffer in, BiConsumer<Integer, byte[]> send) {
        if (in.remaining() < 16) {
            return;
        }
        long guid = in.getU64();
        int menuId = in.getU32();
        int gossipListId = in.getU32();
        Creature c = npcs.find(p, map, guid, NpcAccess.ANY);
        if (c == null) {
            return;
        }
        if (!p.gossip.hasGossipOption(menuId, gossipListId)) {
            return;
        }
        int option = p.gossip.gossipOptionId(gossipListId);
        if (option == GOSSIP_OPTION_VENDOR) {
            if ((c.npcFlags & UNIT_NPC_FLAG_VENDOR) == 0) {
                return;
            }
            send.accept(Opcodes.SMSG_LIST_INVENTORY, vendor.encodeVendorList(p, c));
        } else if (option == GOSSIP_OPTION_TRAINER) {
            TrainerHandler.sendList(p, c, mgr, send);
        } else if (TrainerHandler.selectHeroTier(option, p, c, mgr, send) || Stables.select(option, p, c, send)) {
            return;
        } else if (option == ObjectMgr.GOSSIP_OPTION_UNLEARNTALENTS) {
            send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
            Talents.sendConfirm(c.guid, Talents.resetCost(p), send);
        } else if (option == GOSSIP_OPTION_BANKER) {
            Banker.sendShowBank(c, send);
        } else if (option == GOSSIP_OPTION_TAXIVENDOR) {
            TaxiHandler.sendMenu(p, c, mgr, send);
        } else if (option == GOSSIP_OPTION_INNKEEPER) {
            if ((c.npcFlags & UNIT_NPC_FLAG_INNKEEPER) == 0) {
                return;
            }
            send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
            send.accept(Opcodes.SMSG_BINDER_CONFIRM, encodeBinderConfirm(c));
        } else if (option == GOSSIP_OPTION_AUCTIONEER) {
            if ((c.npcFlags & UNIT_NPC_FLAG_AUCTIONEER) == 0) {
                return;
            }
            AuctionHandler.sendHello(c, send);
        } else if (option == GOSSIP_OPTION_SPIRITHEALER) {
            WowBuffer confirm = new WowBuffer(8);
            confirm.putU64(c.guid);
            send.accept(Opcodes.SMSG_SPIRIT_HEALER_CONFIRM, confirm.array());
        } else if (option == GOSSIP_OPTION_GOSSIP) {
            int poiId = p.gossip.gossipActionPoi(gossipListId);
            if (poiId != 0) {
                PointOfInterest poi = mgr.pointsOfInterest.get(poiId);
                if (poi != null) {
                    send.accept(Opcodes.SMSG_GOSSIP_POI, encodeGossipPoi(poi));
                }
            }
            int next = p.gossip.gossipActionMenu(gossipListId);
            if (next > 0) {
                send.accept(Opcodes.SMSG_GOSSIP_MESSAGE, encodeGossip(p, c, next));
            } else if (next < 0) {
                send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
            }
        }
    }

    private List<Integer> gossipQuests(Player p, Creature c) {
        List<Integer> out = new ArrayList<>();
        for (int id : mgr.questGivers.getOrDefault(c.entry, List.of())) {
            if (includeGossipQuest(p, c.entry, id, true)) {
                out.add(id);
            }
        }
        for (int id : mgr.questInvolved.getOrDefault(c.entry, List.of())) {
            if (!out.contains(id) && includeGossipQuest(p, c.entry, id, false)) {
                out.add(id);
            }
        }
        return out;
    }

    private boolean includeGossipQuest(Player p, int entry, int questId, boolean fromGiver) {
        QuestTemplate q = mgr.quest(questId);
        if (q == null) {
            return true;
        }
        int slot = slotOf(p, questId);
        if (slot < 0) {
            return fromGiver && quests.canTake(p, q);
        }
        // Incomplete / complete rows come from involved relation (Player::PrepareQuestMenu).
        return quests.involves(entry, questId);
    }

    byte[] encodeGossip(Player p, Creature c) {
        return encodeGossip(p, c, c.gossipMenu(mgr.gossipMenuId(c.entry)));
    }

    byte[] encodeGossip(Player p, Creature c, int menuId) {
        List<GossipMenuItem> items = withHeroTier(p, c, menuId, mgr.gossipOptionsFor(p, c, menuId));
        int[] optionIds = new int[items.size()];
        int[] actionMenus = new int[items.size()];
        int[] actionPois = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            optionIds[i] = items.get(i).optionId();
            actionMenus[i] = items.get(i).actionMenu();
            actionPois[i] = items.get(i).actionPoi();
        }
        p.gossip.prepareGossipMenu(menuId, optionIds, actionMenus, actionPois);
        p.gossip.gossipActionScripts(items.stream().mapToInt(GossipMenuItem::actionScript).toArray());
        WowBuffer b = new WowBuffer(64);
        b.putU64(c.guid);
        b.putU32(menuId);
        b.putU32(mgr.gossipTextId(menuId));
        b.putU32(items.size());
        int index = 0;
        for (GossipMenuItem it : items) {
            b.putU32(index++);
            b.putU8(it.icon());
            b.putU8(it.coded());
            b.putU32(it.boxMoney());
            b.putCString(it.text());
            b.putCString(it.boxText());
        }
        putQuests(b, p, c);
        return b.array();
    }

    /** The quests of {@code c} for {@code p}, below the options of any page. */
    void putQuests(WowBuffer b, Player p, Creature c) {
        List<Integer> quests = gossipQuests(p, c);
        b.putU32(quests.size());
        for (int id : quests) {
            QuestTemplate q = mgr.quest(id);
            b.putU32(id);
            b.putU32(questMenuIcon(p, id, q));
            b.putU32(q == null ? 1 : QuestGiver.shownQuestLevel(q));
            b.putCString(q == null ? "" : q.displayTitle());
        }
    }

    /** Custom: the menu page with Train also offers a Hero the next trainer tier. */
    private List<GossipMenuItem> withHeroTier(Player p, Creature c, int menuId, List<GossipMenuItem> items) {
        if (items.stream().noneMatch(it -> it.optionId() == GOSSIP_OPTION_TRAINER)) {
            return items;
        }
        GossipMenuItem tier = TrainerHandler.heroTierOption(p, c, mgr, menuId, items.size());
        if (tier == null) {
            return items;
        }
        List<GossipMenuItem> out = new ArrayList<>(items);
        out.add(tier);
        return out;
    }

    static byte[] encodeGossipPoi(PointOfInterest poi) {
        WowBuffer b = new WowBuffer(24 + poi.iconName().length());
        b.putU32(poi.flags());
        b.putFloat(poi.x());
        b.putFloat(poi.y());
        b.putU32(poi.icon());
        b.putU32(poi.data());
        b.putCString(poi.iconName());
        return b.array();
    }

    static byte[] encodeBinderConfirm(Creature c) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(c.guid);
        return b.array();
    }

    private int questMenuIcon(Player p, int questId, QuestTemplate q) {
        if (q == null) {
            return DIALOG_STATUS_NONE;
        }
        int slot = slotOf(p, questId);
        return quests.terms.row(p, q, slot >= 0 && quests.objectives.readyToTurnIn(p, slot, q));
    }
}
