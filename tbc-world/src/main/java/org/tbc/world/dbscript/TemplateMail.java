package org.tbc.world.dbscript;

import org.tbc.world.content.ItemStore;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/** MailDraft(mailTemplateId).SendMailTo: text from the client, items from mail_loot_template. */
final class TemplateMail {
    private static final long KEPT_SECS = 30L * 24 * 3600;

    private TemplateMail() {}

    /** @param sender creature entry of the sender; without one there is no mail */
    static void send(World world, int template, int sender, int money, int delaySecs, Player p) {
        if (sender == 0) {
            return;
        }
        Mail m = new Mail();
        m.id = world.characters.nextMailId();
        m.messageType = Mail.MAIL_CREATURE;
        m.sender = sender;
        m.receiver = Guid.low(p.guid);
        m.templateId = template;
        m.money = money;
        m.checked = Mail.MAIL_CHECK_MASK_HAS_BODY;
        long now = world.nowMs() / 1000;
        m.deliverTime = now + Math.max(0, delaySecs);
        m.expireTime = m.deliverTime + KEPT_SECS;
        for (LootRow row : world.objectMgr.dbScriptData.mailLoot(m.templateId)) {
            ItemTemplate t = world.objectMgr.item(row.item());
            if (t != null && world.objectMgr.dbScriptData.random.applyAsInt(100) < Math.abs(row.chance())) {
                Item it = new Item(world.nextItemGuid(), row.item());
                ItemStore.fill(it, t);
                it.count = Math.max(1, row.minCount());
                m.items.add(it);
            }
        }
        world.characters.storeMail(m);
        if (m.deliverTime <= now && p.session != null) {
            p.session.send(Opcodes.SMSG_RECEIVED_MAIL, NpcChat.u32(0));
        }
    }
}
