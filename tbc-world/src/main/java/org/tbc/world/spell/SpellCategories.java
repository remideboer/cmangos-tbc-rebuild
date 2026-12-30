package org.tbc.world.spell;

import org.tbc.world.content.ItemTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Which spells share a cooldown, and how long: the category of a spell in Spell.dbc, unless the item that casts it
 * says otherwise.
 */
public final class SpellCategories {
    private final Map<Integer, int[]> bySpell = new HashMap<>();

    /** Cooldown values Player::AddCooldown uses for one cast. */
    public record Cooldown(int spellId, int recoveryMs, int category, int categoryRecoveryMs, int itemId) {}

    public void put(int spellId, int category, int categoryRecoveryMs) {
        if (category == 0 && categoryRecoveryMs <= 0) {
            bySpell.remove(spellId);
            return;
        }
        bySpell.put(spellId, new int[] {category, Math.max(0, categoryRecoveryMs)});
    }

    /** Spell.dbc Category (0 = none). */
    public int category(int spellId) {
        int[] v = bySpell.get(spellId);
        return v == null ? 0 : v[0];
    }

    /** Spell.dbc CategoryRecoveryTime in ms. */
    public int categoryRecoveryMs(int spellId) {
        int[] v = bySpell.get(spellId);
        return v == null ? 0 : v[1];
    }

    /** Player::AddCooldown without item. */
    public Cooldown forSpell(int spellId, int recoveryMs) {
        return new Cooldown(spellId, recoveryMs, category(spellId), categoryRecoveryMs(spellId), 0);
    }

    /**
     * Player::AddCooldown pickCooldowns: an item spell slot overrides category (when non-zero),
     * RecoveryTime and CategoryRecoveryTime (when &gt;= 0) and records the item id.
     */
    public Cooldown forItem(ItemTemplate proto, int spellId, int recoveryMs) {
        Cooldown cd = forSpell(spellId, recoveryMs);
        if (proto == null) {
            return cd;
        }
        for (int i = 0; i < proto.spellId.length; i++) {
            if (proto.spellId[i] != spellId) {
                continue;
            }
            int category = proto.spellCategory[i] != 0 ? proto.spellCategory[i] : cd.category();
            int rec = proto.spellCooldown[i] >= 0 ? proto.spellCooldown[i] : cd.recoveryMs();
            int catRec = proto.spellCategoryCooldown[i] >= 0 ? proto.spellCategoryCooldown[i] : cd.categoryRecoveryMs();
            return new Cooldown(spellId, rec, category, catRec, proto.entry);
        }
        return cd;
    }

    /** WorldObject::IsSpellReady with item prototype: the item slot's category replaces the spell's. */
    public int categoryForItem(ItemTemplate proto, int spellId) {
        if (proto != null) {
            for (int i = 0; i < proto.spellId.length; i++) {
                if (proto.spellId[i] == spellId) {
                    return proto.spellCategory[i];
                }
            }
        }
        return category(spellId);
    }
}
