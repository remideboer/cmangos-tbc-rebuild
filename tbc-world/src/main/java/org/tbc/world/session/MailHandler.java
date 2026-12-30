package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.List;

/**
 * What a player does at the mailbox: sending letters and parcels, reading them, taking out items and money, and sending
 * them back.
 *
 * <p>Changes when: the rules or the packets of mail change.
 * <p>Works with: {@link Mail} (a letter and what is in it), {@code CharacterStore} (keeps the mail and finds who it is for),
 * {@link Item} (what is in a parcel).
 */
public final class MailHandler {
    /** For a letter, and for every item in a parcel. */
    public static final int MAIL_POSTAGE = 30;
    /** MailDeliveryDelay: a parcel for another account is an hour on its way. */
    private static final int PARCEL_DELAY_SEC = 3600;
    public static final int MAX_MAIL_ITEMS = 12;
    public static final int MAIL_SEND = 0;
    public static final int MAIL_MONEY_TAKEN = 1;
    public static final int MAIL_ITEM_TAKEN = 2;
    public static final int MAIL_RETURNED_TO_SENDER = 3;
    public static final int MAIL_DELETED = 4;
    public static final int MAIL_MADE_PERMANENT = 5;
    public static final int MAIL_OK = 0;
    public static final int MAIL_ERR_EQUIP = 1;
    static final int EQUIP_ERR_INVENTORY_FULL = 50;
    /** ERR_MAIL_BOUND_ITEM. */
    static final int EQUIP_ERR_MAIL_BOUND_ITEM = 72;
    public static final int MAIL_ERR_SELF = 2;
    public static final int MAIL_ERR_MONEY = 3;
    public static final int MAIL_ERR_NOT_FOUND = 4;
    public static final int MAIL_ERR_INTERNAL = 6;
    public static final int MAIL_ERR_TOO_MANY = 18;
    public static final int MAIL_ERR_ATTACH = 19;
    /** Enchantment slots in a mail or an auction. */
    private static final int MAIL_ENCHANTS = 6;

    private MailHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_SEND_MAIL, PacketOperation.together(MailHandler::sendMail))
                .register(Opcodes.CMSG_GET_MAIL_LIST, MailHandler::getMailList)
                .register(Opcodes.CMSG_MAIL_TAKE_ITEM, PacketOperation.together(MailHandler::takeMailItem))
                .register(Opcodes.CMSG_MAIL_TAKE_MONEY, PacketOperation.together(MailHandler::takeMailMoney))
                .register(Opcodes.CMSG_MAIL_MARK_AS_READ, MailHandler::markMailRead)
                .register(Opcodes.CMSG_MAIL_RETURN_TO_SENDER, PacketOperation.together(MailHandler::returnMailToSender))
                .register(Opcodes.CMSG_MAIL_CREATE_TEXT_ITEM, MailHandler::createMailTextItem)
                .register(Opcodes.MSG_QUERY_NEXT_MAIL_TIME, MailHandler::queryNextMailTime)
                .register(Opcodes.CMSG_MAIL_DELETE, MailHandler::deleteMail);
    }

    public static void sendMail(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        String receiver = in.getCString();
        String subject = in.getCString();
        String body = in.getCString();
        if (in.remaining() >= 8) {
            in.getU32();
            in.getU32();
        }
        int itemCount = in.remaining() > 0 ? in.getU8() : 0;
        if (itemCount > MAX_MAIL_ITEMS) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_TOO_MANY, 0, 0);
            return;
        }
        java.util.ArrayList<Item> attached = new java.util.ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            if (in.remaining() < 9) {
                mailResult(s, 0, MAIL_SEND, MAIL_ERR_ATTACH, 0, 0);
                return;
            }
            in.getU8();
            long itemGuid = in.getU64();
            Item it = s.player().items.get(Guid.low(itemGuid));
            if (it == null) {
                mailResult(s, 0, MAIL_SEND, MAIL_ERR_ATTACH, 0, 0);
                return;
            }
            ItemTemplate t = world.objectMgr.item(it.entry);
            if (it.soulbound || t != null && ((t.flags & AuctionHandler.ITEM_FLAG_CONJURED) != 0 || t.duration != 0)) {
                mailResult(s, 0, MAIL_SEND, MAIL_ERR_EQUIP, EQUIP_ERR_MAIL_BOUND_ITEM, 0);
                return;
            }
            attached.add(it);
        }
        int money = in.remaining() >= 4 ? in.getU32() : 0;
        int cod = in.remaining() >= 4 ? in.getU32() : 0;
        Player p = s.player();
        if (p.name.equalsIgnoreCase(receiver)) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_SELF, 0, 0);
            return;
        }
        Player dest = world.maps.playerByName(receiver);
        if (dest == null) {
            dest = world.characters.storedByName(receiver);
        }
        if (dest == null) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_NOT_FOUND, 0, 0);
            return;
        }
        if (money != 0 && cod != 0) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        int postage = MAIL_POSTAGE * Math.max(1, attached.size());
        if (p.money < (long) postage + Integer.toUnsignedLong(money)) {
            mailResult(s, 0, MAIL_SEND, MAIL_ERR_MONEY, 0, 0);
            return;
        }
        ItemHandover.money(p, -postage - money);
        Mail m = new Mail();
        m.id = world.characters.nextMailId();
        m.sender = Guid.low(p.guid);
        m.receiver = Guid.low(dest.guid);
        m.subject = subject;
        m.body = body;
        m.money = money;
        m.cod = cod;
        m.checked = body.isEmpty() ? 0 : 0x10;
        long now = world.nowMs() / 1000;
        m.deliverTime = attached.isEmpty() || dest.accountId == p.accountId ? now : now + PARCEL_DELAY_SEC;
        m.expireTime = m.deliverTime + 30L * 24 * 3600;
        for (Item it : attached) {
            ItemHandover.leave(p, it);
            m.items.add(it);
        }
        world.characters.storeMail(m);
        world.characters.save(p);
        mailResult(s, m.id, MAIL_SEND, MAIL_OK, 0, 0);
        Player live = world.maps.playerByGuid(dest.guid);
        if (live != null && live.session != null && m.deliverTime <= now) {
            live.session.send(Opcodes.SMSG_RECEIVED_MAIL, u32(0));
        }
    }

    /** Cash on delivery: the receiver pays before the first item, and the sender finds the money in the post. */
    private static void payOnDelivery(World world, Player p, Mail parcel) {
        Mail payment = new Mail();
        payment.id = world.characters.nextMailId();
        payment.sender = Guid.low(p.guid);
        payment.receiver = parcel.sender;
        payment.subject = parcel.subject;
        payment.money = parcel.cod;
        payment.checked = Mail.MAIL_CHECK_MASK_COD_PAYMENT;
        payment.deliverTime = world.nowMs() / 1000;
        payment.expireTime = payment.deliverTime + 30L * 24 * 3600;
        world.characters.storeMail(payment);
        ItemHandover.money(p, -parcel.cod);
        parcel.cod = 0;
        Player sender = world.maps.playerByGuid(Guid.player(parcel.sender));
        if (sender != null && sender.session != null) {
            sender.session.send(Opcodes.SMSG_RECEIVED_MAIL, u32(0));
        }
    }

    public static void getMailList(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() >= 8) {
            in.getU64();
        }
        long now = world.nowMs() / 1000;
        java.util.List<Mail> inbox = world.characters.inbox(Guid.low(s.player().guid), now);
        int n = Math.min(50, inbox.size());
        WowBuffer out = new WowBuffer(8);
        out.putU8(n);
        for (int i = 0; i < n; i++) {
            Mail m = inbox.get(i);
            WowBuffer row = new WowBuffer(128);
            row.putU32(m.id);
            row.putU8(m.messageType);
            if (m.messageType == Mail.MAIL_NORMAL) {
                row.putU64(m.sender);
            } else {
                row.putU32(m.messageType == Mail.MAIL_ITEM ? 0 : m.sender);
            }
            row.putU32(m.cod);
            row.putU32(m.textId);
            if (m.textId != 0) {
                world.objectMgr.itemTexts.put(m.textId, m.body);
            }
            row.putU32(0);
            row.putU32(m.stationery);
            row.putU32(m.money);
            row.putU32(m.checked);
            row.putFloat(Math.max(0f, (m.expireTime - now) / 86400f));
            row.putU32(m.templateId);
            row.putCString(m.subject);
            row.putU8(m.items.size());
            for (int k = 0; k < m.items.size(); k++) {
                Item it = m.items.get(k);
                row.putU8(k);
                row.putU32(Guid.low(it.guid));
                row.putU32(it.entry);
                org.tbc.world.content.RandomProperties.apply(it, world.objectMgr.item(it.entry));
                for (int slot = 0; slot < MAIL_ENCHANTS; slot++) {
                    row.putU32(0);
                    row.putU32(0);
                    row.putU32(it.enchantIn(slot));
                }
                row.putU32(it.randomProperty);
                row.putU32(it.propertySeed);
                row.putU8(it.count);
                row.putU32(0);
                row.putU32(it.durability);
                row.putU32(it.durability);
            }
            byte[] body = row.array();
            out.putU16(body.length);
            out.putBytes(body);
        }
        s.send(Opcodes.SMSG_MAIL_LIST_RESULT, out.array());
    }

    public static void takeMailItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 16) {
            mailResult(s, 0, MAIL_ITEM_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        int itemLow = in.getU32();
        Mail m = world.characters.mail(mailId);
        if (m == null || m.receiver != Guid.low(s.player().guid) || m.state == Mail.MAIL_STATE_DELETED
                || m.deliverTime > world.nowMs() / 1000) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        Player p = s.player();
        if (Integer.toUnsignedLong(m.cod) > p.money) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_MONEY, 0, 0);
            return;
        }
        int bagSlot = p.firstFreeBagSlot();
        if (bagSlot < 0) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_EQUIP, EQUIP_ERR_INVENTORY_FULL, 0);
            return;
        }
        Item taken = null;
        for (int i = 0; i < m.items.size(); i++) {
            if (Guid.low(m.items.get(i).guid) == itemLow) {
                taken = m.items.remove(i);
                break;
            }
        }
        if (taken == null) {
            mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        if (m.cod != 0) {
            payOnDelivery(world, p, m);
        }
        taken.ownerGuid = Guid.low(p.guid);
        taken.bag = 0;
        taken.slot = bagSlot;
        if (taken.displayId == 0) {
            int durability = taken.durability;
            org.tbc.world.content.ItemStore.fill(taken, world.objectMgr.item(taken.entry));
            taken.durability = durability > 0 ? durability : taken.durability;
        }
        p.items.put(Guid.low(taken.guid), taken);
        p.dirty = true;
        p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + bagSlot * 2, UpdateBuilder.itemGuid(taken));
        org.tbc.world.content.StoredItemAnnounce.send(p, taken, s::send);
        world.characters.storeMail(m);
        world.characters.save(p);
        mailResult(s, mailId, MAIL_ITEM_TAKEN, MAIL_OK, itemLow, taken.count);
    }

    /** MailHandler.cpp HandleMailTakeMoney — result then ModifyMoney + COINAGE. */
    public static void takeMailMoney(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_MONEY_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        Mail m = world.characters.mail(mailId);
        long now = world.nowMs() / 1000;
        if (m == null || m.receiver != Guid.low(s.player().guid) || m.deliverTime > now
                || m.state == Mail.MAIL_STATE_DELETED) {
            mailResult(s, mailId, MAIL_MONEY_TAKEN, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        mailResult(s, mailId, MAIL_MONEY_TAKEN, MAIL_OK, 0, 0);
        Player p = s.player();
        p.setMoney(p.money + m.money);
        m.money = 0;
        world.characters.storeMail(m);
        world.characters.save(p);
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(pkt.opcode(), pkt.payload());
    }

    /** MailHandler.cpp HandleQueryNextMailTime — unread senders or float -DAY. */
    public static void queryNextMailTime(WorldSession s, World world, WowBuffer in) {
        long now = world.nowMs() / 1000;
        java.util.List<Mail> inbox = world.characters.inbox(Guid.low(s.player().guid), now);
        java.util.ArrayList<Mail> unread = new java.util.ArrayList<>();
        for (Mail m : inbox) {
            if ((m.checked & Mail.MAIL_CHECK_MASK_READ) != 0) {
                continue;
            }
            unread.add(m);
            if (unread.size() == 3) {
                break;
            }
        }
        WowBuffer out = new WowBuffer(8 + unread.size() * 24);
        if (unread.isEmpty()) {
            out.putFloat(-86400f);
            out.putU32(0);
        } else {
            out.putU32(0);
            out.putU32(unread.size());
            for (Mail m : unread) {
                out.putU64(Guid.player(m.sender));
                out.putU32(m.sender);
                out.putU32(0);
                out.putU32(m.stationery);
                out.putFloat(0f);
            }
        }
        s.send(Opcodes.MSG_QUERY_NEXT_MAIL_TIME, out.array());
    }

    /** MailHandler.cpp HandleMailCreateTextItem — Plain Letter 8383 + MAIL_CHECK_MASK_COPIED. */
    public static void createMailTextItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_MADE_PERMANENT, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        if (in.remaining() >= 4) {
            in.getU32();
        }
        Mail m = world.characters.mail(mailId);
        long now = world.nowMs() / 1000;
        if (m == null || m.receiver != Guid.low(s.player().guid)
                || m.state == Mail.MAIL_STATE_DELETED || m.deliverTime > now
                || m.body == null || m.body.isEmpty()) {
            mailResult(s, mailId, MAIL_MADE_PERMANENT, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        Player p = s.player();
        int bagSlot = p.firstFreeBagSlot();
        if (bagSlot < 0) {
            mailResult(s, mailId, MAIL_MADE_PERMANENT, MAIL_ERR_EQUIP, EQUIP_ERR_INVENTORY_FULL, 0);
            return;
        }
        Item it = new Item(world.characters.nextItemGuid(), Mail.MAIL_BODY_ITEM_TEMPLATE);
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = bagSlot;
        p.items.put(Guid.low(it.guid), it);
        m.checked = m.checked | Mail.MAIL_CHECK_MASK_COPIED;
        m.state = Mail.MAIL_STATE_CHANGED;
        world.characters.storeMail(m);
        s.send(Opcodes.SMSG_ITEM_PUSH_RESULT, encodeItemPush(p, it));
        mailResult(s, mailId, MAIL_MADE_PERMANENT, MAIL_OK, 0, 0);
    }

    /** MailHandler.cpp HandleMailReturnToSender — delete inbox row, mail the original sender. */
    public static void returnMailToSender(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_RETURNED_TO_SENDER, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        if (in.remaining() >= 8) {
            in.getU64();
        }
        Mail m = world.characters.mail(mailId);
        long now = world.nowMs() / 1000;
        if (m == null || m.receiver != Guid.low(s.player().guid)
                || m.state == Mail.MAIL_STATE_DELETED || m.deliverTime > now) {
            mailResult(s, mailId, MAIL_RETURNED_TO_SENDER, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        m.state = Mail.MAIL_STATE_DELETED;
        world.characters.storeMail(m);
        if (m.sender != 0) {
            Mail back = new Mail();
            back.id = world.characters.nextMailId();
            back.sender = Guid.low(s.player().guid);
            back.receiver = m.sender;
            back.subject = m.subject;
            back.body = m.body;
            back.money = m.money;
            back.stationery = m.stationery;
            back.checked = Mail.MAIL_CHECK_MASK_RETURNED;
            Player dest = world.maps.playerByGuid(Guid.player(m.sender));
            long delay = 0;
            if (!m.items.isEmpty() && dest != null && dest.accountId != s.player().accountId) {
                delay = 3600;
            }
            back.deliverTime = now + delay;
            back.expireTime = back.deliverTime + 30L * 24 * 3600;
            back.items.addAll(m.items);
            m.items.clear();
            world.characters.storeMail(m);
            world.characters.storeMail(back);
            if (dest != null && dest.session != null && back.deliverTime <= now) {
                dest.session.send(Opcodes.SMSG_RECEIVED_MAIL, u32(0));
            }
        }
        mailResult(s, mailId, MAIL_RETURNED_TO_SENDER, MAIL_OK, 0, 0);
    }

    /** MailHandler.cpp HandleMailMarkAsRead — OR MAIL_CHECK_MASK_READ; no SMSG. */
    public static void markMailRead(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        Mail m = world.characters.mail(mailId);
        if (m == null || m.receiver != Guid.low(s.player().guid)) {
            return;
        }
        m.checked = m.checked | Mail.MAIL_CHECK_MASK_READ;
        m.state = Mail.MAIL_STATE_CHANGED;
        world.characters.storeMail(m);
    }

    /** MailHandler.cpp HandleMailDelete — COD cannot be deleted; missing mail still MAIL_OK. */
    public static void deleteMail(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            mailResult(s, 0, MAIL_DELETED, MAIL_ERR_INTERNAL, 0, 0);
            return;
        }
        in.getU64();
        int mailId = in.getU32();
        if (in.remaining() >= 4) {
            in.getU32();
        }
        Mail m = world.characters.mail(mailId);
        if (m != null && m.receiver == Guid.low(s.player().guid)) {
            if (m.cod != 0) {
                mailResult(s, mailId, MAIL_DELETED, MAIL_ERR_INTERNAL, 0, 0);
                return;
            }
            m.state = Mail.MAIL_STATE_DELETED;
            world.characters.storeMail(m);
        }
        mailResult(s, mailId, MAIL_DELETED, MAIL_OK, 0, 0);
    }

    private static byte[] encodeItemPush(Player p, Item it) {
        WowBuffer b = new WowBuffer(48);
        b.putU64(p.guid);
        b.putU32(1);
        b.putU32(0);
        b.putU32(1);
        b.putU8(it.bag);
        b.putU32(it.slot);
        b.putU32(it.entry);
        b.putU32(0);
        b.putU32(0);
        b.putU32(it.count);
        b.putU32(it.count);
        return b.array();
    }

    private static void mailResult(WorldSession s, int mailId, int action, int error, int itemLow, int count) {
        WowBuffer b = new WowBuffer(20);
        b.putU32(mailId);
        b.putU32(action);
        b.putU32(error);
        if (error == MAIL_ERR_EQUIP) {
            b.putU32(itemLow); // the inventory error
        } else if (action == MAIL_ITEM_TAKEN && error == MAIL_OK) {
            b.putU32(itemLow);
            b.putU32(count);
        }
        s.send(Opcodes.SMSG_SEND_MAIL_RESULT, b.array());
    }

    static byte[] u32(int... v) {
        WowBuffer b = new WowBuffer(v.length * 4);
        for (int x : v) {
            b.putU32(x);
        }
        return b.array();
    }
}
