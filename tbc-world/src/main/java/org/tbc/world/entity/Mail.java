package org.tbc.world.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * One letter in a mailbox, with its money, its items and the time at which it arrives and expires. The numbers are
 * those of the client and of the mail table.
 *
 * <p>Changes when: a letter can carry something new.
 * <p>Works with: {@code SocialHandler} (sends and opens it), {@code MailPersist} (saves it), {@code AuctionSales}
 * (letters of the auction house).
 */
public final class Mail {
    public int id;
    public int sender;
    public int receiver;
    public String subject = "";
    public String body = "";
    /** Under which number the client asks for the body; 0 without one. */
    public int textId;
    public int money;
    public int cod;
    public int checked;
    public int stationery = 41;
    public int state;
    public int messageType;
    /** MailTemplate.dbc id: the client shows the subject and the text of that row. 0 = own text. */
    public int templateId;
    public long deliverTime;
    public long expireTime;
    public final List<Item> items = new ArrayList<>();

    /** The same mail, with its own copy of every item. */
    public Mail copy(UnaryOperator<Item> copyItem) {
        Mail d = new Mail();
        d.id = id;
        d.sender = sender;
        d.receiver = receiver;
        d.subject = subject;
        d.body = body;
        d.textId = textId;
        d.money = money;
        d.cod = cod;
        d.checked = checked;
        d.stationery = stationery;
        d.state = state;
        d.messageType = messageType;
        d.templateId = templateId;
        d.deliverTime = deliverTime;
        d.expireTime = expireTime;
        items.forEach(it -> d.items.add(copyItem.apply(it)));
        return d;
    }

    public static final int MAIL_NORMAL = 0;
    public static final int MAIL_AUCTION = 2;
    public static final int MAIL_CREATURE = 3;
    public static final int MAIL_ITEM = 5;
    public static final int MAIL_STATE_CHANGED = 2;
    public static final int MAIL_STATE_DELETED = 3;
    public static final int MAIL_CHECK_MASK_READ = 0x01;
    public static final int MAIL_CHECK_MASK_RETURNED = 0x02;
    public static final int MAIL_CHECK_MASK_COPIED = 0x04;
    public static final int MAIL_CHECK_MASK_COD_PAYMENT = 0x08;
    public static final int MAIL_CHECK_MASK_HAS_BODY = 0x10;
    public static final int MAIL_STATIONERY_AUCTION = 62;
    public static final int AUCTION_OUTBIDDED = 0;
    public static final int AUCTION_WON = 1;
    public static final int AUCTION_SUCCESSFUL = 2;
    public static final int AUCTION_EXPIRED = 3;
    public static final int AUCTION_CANCELLED_TO_BIDDER = 4;
    public static final int AUCTION_CANCELED = 5;
    public static final int AUCTION_SALE_PENDING = 6;
    /** Mail.h MAIL_BODY_ITEM_TEMPLATE — Plain Letter (not Dusty Unsent Letter 889). */
    public static final int MAIL_BODY_ITEM_TEMPLATE = 8383;
}
