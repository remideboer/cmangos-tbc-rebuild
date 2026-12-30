package org.tbc.world.spell;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.training.FreeEquipment;

/**
 * What the spells in the spellbook let a player wear and wield: Leather, Bows, Dual Wield. They are never cast;
 * knowing them is enough, so this follows the spellbook at login, at a trainer and when a talent is lost.
 *
 * <p>Changes when: a spell gives another right to wear or wield something.
 * <p>Works with: {@link SpellRules} (calls it when the spellbook changes), {@link FreeEquipment} (a setting that lets
 * everyone wear everything), {@link SkillLineAbility} (skills that come with a spell), {@link SpellMiscPackets} (tells
 * the client).
 */
public final class Proficiencies {

    private static final Logger log = LoggerFactory.getLogger(Proficiencies.class);

    /** Kinds of item, one bit for each subclass, and whether the spell gives an off hand weapon. */
    public record Taught(int itemClass, int kinds, boolean dualWield) {
    }

    private final Map<Integer, Taught> taught = new HashMap<>();

    public void put(int spell, Taught what) {
        taught.put(spell, what);
    }

    /** At login the client knows nothing yet. */
    public void login(Player p) {
        follow(p);
        boolean free = FreeEquipment.applies(p);
        tell(p, Player.ITEM_CLASS_WEAPON, free ? FreeEquipment.ALL_WEAPONS : p.weaponProficiency());
        tell(p, Player.ITEM_CLASS_ARMOR, free ? FreeEquipment.ALL_ARMOR : p.armorProficiency());
        if (free) {
            p.skills.updateSkillsForLevel();
        }
    }

    void refresh(Player p) {
        int weapons = p.weaponProficiency();
        int armor = p.armorProficiency();
        follow(p);
        if (FreeEquipment.applies(p)) {
            boolean learned = weapons != p.weaponProficiency() || armor != p.armorProficiency();
            // What was untrained counts in full from now on.
            p.gearStale |= learned;
            practise(p, learned);
            return;
        }
        if (weapons != p.weaponProficiency()) {
            tell(p, Player.ITEM_CLASS_WEAPON, p.weaponProficiency());
        }
        if (armor != p.armorProficiency()) {
            tell(p, Player.ITEM_CLASS_ARMOR, p.armorProficiency());
        }
    }

    /** The skill window and the spellbook follow what the player holds and has learned. */
    private static void practise(Player p, boolean learned) {
        List<Integer> buttons = new ArrayList<>();
        List<Integer> fields = FreeEquipment.takeUp(p, buttons);
        if (learned) {
            fields.addAll(p.skills.updateSkillsForLevel());
        }
        if (p.session == null) {
            return;
        }
        for (int button : buttons) {
            WowBuffer out = new WowBuffer(4);
            out.putU32(button);
            p.session.send(Opcodes.SMSG_LEARNED_SPELL, out.array());
        }
        if (!fields.isEmpty()) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                    fields.stream().distinct().mapToInt(Integer::intValue).toArray()));
            p.session.send(upd.opcode(), upd.payload());
        }
    }

    /** Every weapon skill that a weapon master would teach this class. */
    public List<Integer> weapons(Player p, SkillLineAbility classes) {
        return taught.entrySet().stream().filter(e -> e.getValue().itemClass() == Player.ITEM_CLASS_WEAPON)
                .map(Map.Entry::getKey).filter(spell -> !p.spells.contains(spell))
                .filter(spell -> classes.entriesBySpell(spell).stream()
                        .anyMatch(e -> (e.classMask() & 1 << p.clazz - 1) != 0)).sorted().toList();
    }

    private void follow(Player p) {
        if (taught.isEmpty()) {
            return;
        }
        boolean dualWield = false;
        for (int spell : p.spells) {
            Taught one = taught.get(spell);
            if (one == null) {
                continue;
            }
            dualWield |= one.dualWield();
            if (one.itemClass() == Player.ITEM_CLASS_WEAPON) {
                p.addWeaponProficiency(one.kinds());
            } else if (one.itemClass() == Player.ITEM_CLASS_ARMOR) {
                p.addArmorProficiency(one.kinds());
            }
        }
        p.setCanDualWield(dualWield);
        p.setOffHandIdle(!dualWield && taught.values().stream().anyMatch(Taught::dualWield));
    }

    private static void tell(Player p, int itemClass, int kinds) {
        if (p.session != null && kinds != 0) {
            p.session.send(Opcodes.SMSG_SET_PROFICIENCY, SpellMiscPackets.encodeSetProficiency(itemClass, kinds));
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, EquippedItemClass, EquippedItemSubClassMask, "
                     + SpellEngine.EFFECT_DUAL_WIELD + " IN (Effect1, Effect2, Effect3) AS off_hand FROM spell_template WHERE "
                     + SpellEngine.EFFECT_DUAL_WIELD + " IN (Effect1, Effect2, Effect3) OR "
                     + SpellEngine.EFFECT_PROFICIENCY + " IN (Effect1, Effect2, Effect3)")) {
            while (rs.next()) {
                put(rs.getInt("Id"), new Taught(rs.getInt("EquippedItemClass"),
                        SpellTemplateLoader.sqlInt(rs, "EquippedItemSubClassMask"), rs.getBoolean("off_hand")));
            }
        } catch (Exception e) {
            log.warn("weapon and armor spells not loaded, anyone can wear any kind: {}", e.getMessage());
        }
    }
}
