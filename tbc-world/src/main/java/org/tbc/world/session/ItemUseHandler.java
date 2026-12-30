package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionTravel;
import org.tbc.world.content.Content;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemBinding;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.LootBag;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Gathering;
import org.tbc.world.spell.Learning;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.Unlocking;
import org.tbc.world.world.SpellHits;
import org.tbc.world.world.World;

/**
 * Using an item: casting its spell, opening, reading or wrapping it, and what is left of it afterwards. Layout:
 * spec/03-protocol/packets/inventory.md
 *
 * <p>Changes when: a click on an item does something else, or uses it up in another way.
 * <p>Works with: {@link SpellEngine} (casts the spell of an item), {@link EquipRules} (may this be used), {@link LootBag} (what
 * is in a box), {@link InventoryHandler} (takes what is used up, and tells why something is refused).
 */
public final class ItemUseHandler {
    private ItemUseHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_READ_ITEM, ItemUseHandler::readItem)
                .register(Opcodes.CMSG_WRAP_ITEM, ItemUseHandler::wrapItem)
                .register(Opcodes.CMSG_USE_ITEM, ItemUseHandler::useItem)
                .register(Opcodes.CMSG_OPEN_ITEM, ItemUseHandler::openItem);
    }

    /** bag, slot. PageText → SMSG_READ_ITEM_OK raw guid. inventory.md */
    public static void readItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int bag = InventoryHandler.bagIndex(in.getU8());
        int slot = in.getU8();
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        if (t == null || t.pageText == 0) {
            return;
        }
        WowBuffer ok = new WowBuffer(8);
        ok.putU64(UpdateBuilder.itemGuid(it));
        s.send(Opcodes.SMSG_READ_ITEM_OK, ok.array());
    }

    /**
     * Same wrap rules as the backpack path. Paper and gift may sit in an equipped bag;
     * the slot clear then goes to that container, and the wrapped flag goes on the item.
     */
    private static void wrapFromContainer(WorldSession s, World world, Player p,
                                          int paperBag, int paperSlot, int itemBag, int itemSlot) {
        Item paper = p.itemAt(paperBag, paperSlot);
        Item gift = p.itemAt(itemBag, itemSlot);
        if (paper == null || gift == null || paper == gift) {
            return;
        }
        if (itemBag == 0 && itemSlot < Player.INVENTORY_SLOT_BAG_START) {
            return;
        }
        if (itemBag != 0 && !InventoryHandler.bagAccepts(p.itemAt(0, itemBag), itemSlot)) {
            return;
        }
        if (paperBag != 0 && !InventoryHandler.bagAccepts(p.itemAt(0, paperBag), paperSlot)) {
            return;
        }
        if (gift.count != 1 || (gift.flags & Content.ITEM_DYNFLAG_WRAPPED) != 0) {
            return;
        }
        if (gift.inventoryType == 18 || gift.soulbound) {
            return;
        }
        ItemTemplate giftTpl = world.objectMgr.item(gift.entry);
        if (giftTpl != null && giftTpl.maxCount > 0) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(paper.entry);
        if (t == null || (t.flags & Content.ITEM_FLAG_IS_WRAPPER) == 0 || t.stackable <= 1) {
            return;
        }
        if (paper.count > 1) {
            paper.count--;
            InventoryHandler.sendItem(s, UpdateBuilder.valuesItem(paper, UpdateFields.ITEM_FIELD_STACK_COUNT));
        } else {
            p.items.remove((int) paper.guid);
            clearHeldSlot(s, p, paperBag, paperSlot);
        }
        gift.flags = Content.ITEM_DYNFLAG_WRAPPED;
        InventoryHandler.sendItem(s, UpdateBuilder.valuesItem(gift, UpdateFields.ITEM_FIELD_FLAGS));
    }

    private static void clearHeldSlot(WorldSession s, Player p, int bag, int slot) {
        if (bag == 0) {
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2;
            p.setGuid(field, 0);
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(pkt.opcode(), pkt.payload());
            return;
        }
        Item holder = p.itemAt(0, bag);
        if (holder != null) {
            InventoryHandler.sendItem(s, UpdateBuilder.valuesItemGuid(holder,
                    UpdateFields.CONTAINER_FIELD_SLOT_1 + slot * 2, 0));
        }
    }

    /** gift_bag, gift_slot, item_bag, item_slot. Consume 1 wrapper; ITEM_DYNFLAG_WRAPPED. inventory.md */
    public static void wrapItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 4) {
            return;
        }
        if (p.channeling) {
            return;
        }
        int giftBag = InventoryHandler.bagIndex(in.getU8());
        int giftSlot = in.getU8();
        int itemBag = InventoryHandler.bagIndex(in.getU8());
        int itemSlot = in.getU8();
        if (giftBag != 0 || itemBag != 0) {
            wrapFromContainer(s, world, p, giftBag, giftSlot, itemBag, itemSlot);
            return;
        }
        Item paper = p.itemAt(giftBag, giftSlot);
        Item gift = p.itemAt(itemBag, itemSlot);
        if (paper == null || gift == null || paper == gift) {
            return;
        }
        if (itemSlot < Player.INVENTORY_SLOT_BAG_START) {
            return;
        }
        if (gift.count != 1) {
            return;
        }
        if ((gift.flags & Content.ITEM_DYNFLAG_WRAPPED) != 0) {
            return;
        }
        if (gift.inventoryType == 18) {
            return;
        }
        if (gift.soulbound) {
            return;
        }
        ItemTemplate giftTpl = world.objectMgr.item(gift.entry);
        if (giftTpl != null && giftTpl.maxCount > 0) {
            return;
        }
        ItemTemplate t = world.objectMgr.item(paper.entry);
        if (t == null || (t.flags & Content.ITEM_FLAG_IS_WRAPPER) == 0 || t.stackable <= 1) {
            return;
        }
        int paperField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + giftSlot * 2;
        int itemField = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + itemSlot * 2;
        if (paper.count > 1) {
            paper.count--;
            p.setGuid(paperField, UpdateBuilder.itemGuid(paper));
        } else {
            p.items.remove((int) paper.guid);
            p.setGuid(paperField, 0);
        }
        gift.flags = Content.ITEM_DYNFLAG_WRAPPED;
        p.setGuid(itemField, UpdateBuilder.itemGuid(gift));
        var pkt = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, paperField, paperField + 1, itemField, itemField + 1));
        s.send(pkt.opcode(), pkt.payload());
    }
    public static final int EQUIP_ERR_LOOT_CANT_LOOT_THAT_NOW = 66;
    /** ItemPrototype.h ITEM_SPELLTRIGGER_ON_USE. */
    public static final int ITEM_SPELLTRIGGER_ON_USE = 0;
    /** ItemPrototype.h INVTYPE_NON_EQUIP. */
    public static final int INVTYPE_NON_EQUIP = 0;

    /** bag, slot. A lockbox stays shut until it is picked. Non-wrapped → SMSG_LOOT_RESPONSE. inventory.md */
    public static void openItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 2) {
            return;
        }
        int bag = InventoryHandler.bagIndex(in.getU8());
        int slot = in.getU8();
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return;
        }
        if ((it.flags & Content.ITEM_DYNFLAG_WRAPPED) != 0) {
            it.flags = 0;
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        if (t != null && t.requiredLevel > p.level) {
            InventoryHandler.sendEquipErr(s, EQUIP_ERR_LOOT_CANT_LOOT_THAT_NOW, it, null);
            return;
        }
        if (t != null && t.lockId != 0 && (it.flags & Content.ITEM_DYNFLAG_UNLOCKED) == 0) {
            InventoryHandler.sendEquipErr(s, InventoryHandler.EQUIP_ERR_ITEM_LOCKED, it, null);
            return;
        }
        s.send(Opcodes.SMSG_LOOT_RESPONSE, LootBag.open(world, p, it));
    }

    /**
     * CMSG_USE_ITEM: bag, slot, spell_index, cast_count, raw item GUID, SpellCastTargets.
     * SpellHandler.cpp HandleUseItemOpcode → Player::CastItemUseSpell → Spell::cast → TakeCastItem.
     */
    public static void useItem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 12) {
            return;
        }
        int bag = InventoryHandler.bagIndex(in.getU8());
        int slot = in.getU8();
        int spellIndex = in.getU8();
        int castCount = in.getU8();
        long itemGuid = in.getU64();
        Item it = p.itemAt(bag, slot);
        if (it == null || UpdateBuilder.itemGuid(it) != itemGuid) {
            return;
        }
        ItemTemplate proto = world.objectMgr.item(it.entry);
        if (proto == null) {
            return;
        }
        if (proto.inventoryType != INVTYPE_NON_EQUIP && it.slot >= Player.EQUIPMENT_SLOT_END) {
            return;
        }
        // Player::CanUseItem: a horse asks for Riding, a potion and a grimoire for a level.
        int refused = p.alive() ? EquipRules.click(p, proto) : EquipRules.DEAD;
        if (refused != EquipRules.OK) {
            InventoryHandler.sendEquipErr(s, refused, it, null, proto.requiredLevel);
            return;
        }
        if (ItemBinding.used(it, proto)) {
            // Without this the client asks again at every use whether the item may be bound.
            InventoryHandler.sendItem(s, UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_FLAGS));
        }
        for (int i = 0; i < proto.spellId.length; i++) {
            int spellId = proto.spellId[i];
            if (spellId == 0 || proto.spellTrigger[i] != ITEM_SPELLTRIGGER_ON_USE || i != spellIndex) {
                continue;
            }
            final int spellSlot = i;
            // WorldObject::IsSpellReady(spell, itemProto): the item slot's category replaces the spell's.
            if (!p.cooldowns.isSpellReady(spellId, world.spells.categories.categoryForItem(proto, spellId),
                    world.nowMs())) {
                world.spells.sendFail(s::send, spellId, SpellEngine.SPELL_FAILED_NOT_READY, castCount);
                return;
            }
            int lesson = Learning.recipe(proto, spellId);
            if (p.spells.contains(lesson)) {
                world.spells.sendFail(s::send, spellId, Learning.SPELL_FAILED_SPELL_LEARNED, castCount);
                return;
            }
            byte[] targets = in.remainingBytes();
            org.tbc.world.map.GameMap map = world.map(p.mapId, p.instanceId);
            var aimedAt = org.tbc.world.spell.SpellCastTargets.read(new WowBuffer(targets), itemGuid);
            if (Gathering.refuses(world, p, map, spellId, castCount, aimedAt, s::send)) {
                return;
            }
            Unit target = world.spells.rules.scriptTargets.aim(map, p, world.spells.catalog.info(spellId),
                    SpellEngine.resolve(p, map, aimedAt.unitGuid));
            int before = target == null ? 0 : target.health();
            p.castItemGuid = itemGuid;
            world.spells.castFromItem(p, map, world.nowMs(), spellId, castCount,
                    new WowBuffer(targets), s::send, () -> {
                        Unlocking.finished(world, map, p, aimedAt, spellId, s::send);
                        Learning.teach(world.spells, p, lesson);
                        if (spellId == SpellEngine.HEARTHSTONE) {
                            // NearTeleportTo homebind — MSG_MOVE_TELEPORT_ACK / SMSG_NEW_WORLD; the companions come along.
                            CompanionTravel.hearth(world, p);
                        }
                        // Player::AddCooldown(spell, itemProto): item_template cooldown columns override Spell.dbc.
                        SpellInfo used = world.spells.catalog.info(spellId);
                        p.cooldowns.add(world.spells.categories.forItem(proto, spellId,
                                used == null ? 0 : used.recoveryMs()), world.nowMs());
                        takeCastItem(s, world, it, proto, spellSlot);
                        if (target instanceof Creature struck) {
                            SpellHits.struck(world, map, p, struck,
                                    world.spells.rules.healthBefore(struck, before), spellId);
                        } else {
                            SpellHits.landed(world, map, p, target, spellId);
                        }
                    });
            p.castItemGuid = 0L;
            return;
        }
        if (org.tbc.world.Deviation.COIN_FROM_ORE.on() && world.coinFromOre.isAssayOre(it.entry)) {
            world.coinFromOre.craft(p, world.map(p.mapId, p.instanceId), it.entry, world.content, s::send);
        }
    }

    /**
     * Spell::TakeCastItem — negative SpellCharges means expendable; after use, DestroyItemCount 1.
     * An unstackable item with more charges loses one of them.
     * Hearthstone charges 0 → no destroy. Food/drink charges −1 → consume one from the stack.
     */
    static void takeCastItem(WorldSession s, World world, Item it, ItemTemplate proto, int spellIndex) {
        if (it == null || proto == null || spellIndex < 0 || spellIndex >= proto.spellCharges.length) {
            return;
        }
        // Only expendable (negative) charges remove the item; positive-charge items later.
        if (proto.spellCharges[spellIndex] >= 0) {
            return;
        }
        Player p = s.player();
        int now = it.charges[spellIndex];
        int left = (now == 0 ? proto.spellCharges[spellIndex] : now) + 1;
        if (proto.stackable == 1 && left < 0) {
            it.charges[spellIndex] = left;
            InventoryHandler.sendItem(s, UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_SPELL_CHARGES + spellIndex));
            return;
        }
        InventoryHandler.remove(s, world, it, 1);
    }
}
