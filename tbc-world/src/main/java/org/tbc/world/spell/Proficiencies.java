package org.tbc.world.spell;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * What the spells in the spellbook let a player wear and wield: Leather, Bows, Dual Wield. They are never cast;
 * knowing them is enough, so this follows the spellbook at login, at a trainer and when a talent is lost.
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
        tell(p, Player.ITEM_CLASS_WEAPON, p.weaponProficiency());
        tell(p, Player.ITEM_CLASS_ARMOR, p.armorProficiency());
    }

    void refresh(Player p) {
        int weapons = p.weaponProficiency();
        int armor = p.armorProficiency();
        follow(p);
        if (weapons != p.weaponProficiency()) {
            tell(p, Player.ITEM_CLASS_WEAPON, p.weaponProficiency());
        }
        if (armor != p.armorProficiency()) {
            tell(p, Player.ITEM_CLASS_ARMOR, p.armorProficiency());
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
