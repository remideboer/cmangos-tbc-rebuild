package org.tbc.world.content;

import org.tbc.world.combat.MainhandWeaponStats;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Equipped-item melee/stat/aura sync (CMaNGOS _ApplyItemBonuses / ApplyItemEquipSpell). */
final class EquippedItemBonuses {
    private final Map<Integer, ItemTemplate> templates;
    private final Map<Integer, int[]> onEquipSpellDamageDone = new HashMap<>();

    EquippedItemBonuses(Map<Integer, ItemTemplate> templates) {
        this.templates = templates;
    }

    /** ItemPrototype.h ITEM_SPELLTRIGGER_ON_EQUIP. */
    private static final int ITEM_SPELLTRIGGER_ON_EQUIP = 1;
    /** ItemPrototype.h ITEM_MOD_MANA / HEALTH / AGILITY / STRENGTH / INTELLECT / SPIRIT / STAMINA / HIT_RATING. */
    private static final int ITEM_MOD_MANA = 0;
    private static final int ITEM_MOD_HEALTH = 1;
    private static final int ITEM_MOD_AGILITY = 3;
    private static final int ITEM_MOD_STRENGTH = 4;
    private static final int ITEM_MOD_INTELLECT = 5;
    private static final int ITEM_MOD_SPIRIT = 6;
    private static final int ITEM_MOD_STAMINA = 7;
    private static final int ITEM_MOD_DEFENSE_SKILL_RATING = 12;
    private static final int ITEM_MOD_DODGE_RATING = 13;
    private static final int ITEM_MOD_PARRY_RATING = 14;
    private static final int ITEM_MOD_BLOCK_RATING = 15;
    private static final int ITEM_MOD_HIT_MELEE_RATING = 16;
    private static final int ITEM_MOD_HIT_RANGED_RATING = 17;
    private static final int ITEM_MOD_HIT_SPELL_RATING = 18;
    private static final int ITEM_MOD_CRIT_MELEE_RATING = 19;
    private static final int ITEM_MOD_CRIT_RANGED_RATING = 20;
    private static final int ITEM_MOD_CRIT_SPELL_RATING = 21;
    private static final int ITEM_MOD_HASTE_SPELL_RATING = 30;
    private static final int ITEM_MOD_HIT_RATING = 31;
    private static final int ITEM_MOD_CRIT_RATING = 32;
    private static final int ITEM_MOD_RESILIENCE_RATING = 35;
    private static final int ITEM_MOD_HASTE_RATING = 36;
    private static final int ITEM_MOD_EXPERTISE_RATING = 37;
    /** Unit.h CombatRating â€” ITEM_MOD_HIT_RATING / ITEM_MOD_CRIT_RATING / ITEM_MOD_HASTE_RATING write melee and ranged, not spell. */
    private static final int CR_DEFENSE_SKILL = 1;
    private static final int CR_DODGE = 2;
    private static final int CR_PARRY = 3;
    private static final int CR_BLOCK = 4;
    private static final int CR_HIT_MELEE = 5;
    private static final int CR_HIT_RANGED = 6;
    private static final int CR_HIT_SPELL = 7;
    private static final int CR_CRIT_MELEE = 8;
    private static final int CR_CRIT_RANGED = 9;
    private static final int CR_CRIT_SPELL = 10;
    private static final int CR_CRIT_TAKEN_MELEE = 14;
    private static final int CR_CRIT_TAKEN_RANGED = 15;
    private static final int CR_CRIT_TAKEN_SPELL = 16;
    private static final int CR_HASTE_MELEE = 17;
    private static final int CR_HASTE_RANGED = 18;
    private static final int CR_HASTE_SPELL = 19;
    private static final int CR_EXPERTISE = 23;

    /** UNIT_FIELD_MIN/MAXDAMAGE + BASEATTACKTIME from weapons; STAT2 / RESISTANCES from _ApplyItemBonuses. */
    void apply(Player p) {
        if (p == null) {
            return;
        }
        if (p.getFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_COMBATREACH) <= 0f) {
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_COMBATREACH, 1.5f);
        }
        syncWeaponAttack(p);
        Item offItem = p.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND);
        ItemTemplate off = equippedTemplate(p, Player.EQUIPMENT_SLOT_OFFHAND);
        if (offItem != null && off != null) {
            offItem.itemClass = off.itemClass;
        }
        // GetWeaponForAttack: Class == ITEM_CLASS_WEAPON only â€” shields must not keep OH swing fields.
        if (off != null && off.itemClass == Player.ITEM_CLASS_WEAPON && off.dmgMax[0] > 0f) {
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, off.dmgMin[0]);
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, off.dmgMax[0]);
            p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1, off.delay > 0 ? off.delay : 2000);
        } else {
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, 0f);
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, 0f);
        }
        int stamina = 0;
        int itemHealth = 0;
        int itemMana = 0;
        int agility = 0;
        int strength = 0;
        int intellect = 0;
        int spirit = 0;
        int armor = 0;
        int holy = 0;
        int fire = 0;
        int nature = 0;
        int frost = 0;
        int shadow = 0;
        int arcane = 0;
        int hitRating = 0;
        int hitMeleeRating = 0;
        int hitRangedRating = 0;
        int spellHitRating = 0;
        int defenseRating = 0;
        int dodgeRating = 0;
        int parryRating = 0;
        int blockRating = 0;
        int critRating = 0;
        int critMeleeRating = 0;
        int critRangedRating = 0;
        int spellCritRating = 0;
        int resilienceRating = 0;
        int hasteRating = 0;
        int spellHasteRating = 0;
        int expertiseRating = 0;
        int shieldBlock = 0;
        float classlessSpeedPenalty = 0f;
        boolean classless = org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p);
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t == null) {
                continue;
            }
            if (classless && t.itemClass == Player.ITEM_CLASS_ARMOR) {
                var mods = org.tbc.world.classless.ArmorPenaltyPolicy.forPiece(p, t);
                armor += mods.armor();
                strength += mods.strength();
                agility += mods.agility();
                classlessSpeedPenalty -= mods.speedPenaltyPct() * 100f;
                shieldBlock += t.block;
                holy += t.holyRes;
                fire += t.fireRes;
                nature += t.natureRes;
                frost += t.frostRes;
                shadow += t.shadowRes;
                arcane += t.arcaneRes;
                for (int i = 0; i < t.statType.length; i++) {
                    if (t.statType[i] == ITEM_MOD_STAMINA) {
                        stamina += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HEALTH) {
                        itemHealth += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_MANA) {
                        itemMana += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_INTELLECT) {
                        intellect += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_SPIRIT) {
                        spirit += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HIT_RATING) {
                        hitRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HIT_MELEE_RATING) {
                        hitMeleeRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HIT_RANGED_RATING) {
                        hitRangedRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HIT_SPELL_RATING) {
                        spellHitRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_CRIT_SPELL_RATING) {
                        spellCritRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HASTE_SPELL_RATING) {
                        spellHasteRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_DEFENSE_SKILL_RATING) {
                        defenseRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_DODGE_RATING) {
                        dodgeRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_PARRY_RATING) {
                        parryRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_BLOCK_RATING) {
                        blockRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_CRIT_RATING) {
                        critRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_CRIT_MELEE_RATING) {
                        critMeleeRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_CRIT_RANGED_RATING) {
                        critRangedRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_RESILIENCE_RATING) {
                        resilienceRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_HASTE_RATING) {
                        hasteRating += t.statValue[i];
                    } else if (t.statType[i] == ITEM_MOD_EXPERTISE_RATING) {
                        expertiseRating += t.statValue[i];
                    }
                }
                continue;
            }
            armor += t.armor;
            shieldBlock += t.block;
            holy += t.holyRes;
            fire += t.fireRes;
            nature += t.natureRes;
            frost += t.frostRes;
            shadow += t.shadowRes;
            arcane += t.arcaneRes;
            for (int i = 0; i < t.statType.length; i++) {
                if (t.statType[i] == ITEM_MOD_STAMINA) {
                    stamina += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HEALTH) {
                    itemHealth += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_MANA) {
                    itemMana += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_AGILITY) {
                    agility += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_STRENGTH) {
                    strength += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_INTELLECT) {
                    intellect += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_SPIRIT) {
                    spirit += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HIT_RATING) {
                    hitRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HIT_MELEE_RATING) {
                    hitMeleeRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HIT_RANGED_RATING) {
                    hitRangedRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HIT_SPELL_RATING) {
                    spellHitRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_CRIT_SPELL_RATING) {
                    spellCritRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HASTE_SPELL_RATING) {
                    spellHasteRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_DEFENSE_SKILL_RATING) {
                    defenseRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_DODGE_RATING) {
                    dodgeRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_PARRY_RATING) {
                    parryRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_BLOCK_RATING) {
                    blockRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_CRIT_RATING) {
                    critRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_CRIT_MELEE_RATING) {
                    critMeleeRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_CRIT_RANGED_RATING) {
                    critRangedRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_RESILIENCE_RATING) {
                    resilienceRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_HASTE_RATING) {
                    hasteRating += t.statValue[i];
                } else if (t.statType[i] == ITEM_MOD_EXPERTISE_RATING) {
                    expertiseRating += t.statValue[i];
                }
            }
        }
        p.applyGearBonuses(stamina, armor, agility, strength, intellect, spirit, itemHealth, itemMana);
        p.setEquipmentSpeedPenaltyPct(classless ? classlessSpeedPenalty : 0f);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES + 1, holy);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES + 2, fire);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES + 3, nature);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES + 4, frost);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES + 5, shadow);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_RESISTANCES + 6, arcane);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_MELEE, hitRating + hitMeleeRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_RANGED, hitRating + hitRangedRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_SPELL, spellHitRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_DEFENSE_SKILL, defenseRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_DODGE, dodgeRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_PARRY, parryRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_BLOCK, blockRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_CRIT_MELEE, critRating + critMeleeRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_CRIT_RANGED, critRating + critRangedRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_CRIT_SPELL, spellCritRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_CRIT_TAKEN_MELEE, resilienceRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_CRIT_TAKEN_RANGED, resilienceRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_CRIT_TAKEN_SPELL, resilienceRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HASTE_MELEE, hasteRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HASTE_RANGED, hasteRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HASTE_SPELL, spellHasteRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_EXPERTISE, expertiseRating);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_SHIELD_BLOCK, shieldBlock);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS, onEquipAttackPower(p));
        applyEquippedItemSpells(p);
        applySpellDamageDoneFields(p);
        p.updateExpertise();
    }

    /**
     * CMaNGOS UpdateSpellDamageBonus (flat ON_EQUIP contributions). Registers known
     * {@code SPELL_AURA_MOD_DAMAGE_DONE} item spells; unknown ids contribute 0 so POS stays cleared.
     */
    private void applySpellDamageDoneFields(Player p) {
        int holy = 0;
        int fire = 0;
        int nature = 0;
        int frost = 0;
        int shadow = 0;
        int arcane = 0;
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t == null) {
                continue;
            }
            for (int i = 0; i < t.spellId.length; i++) {
                if (t.spellTrigger[i] != ITEM_SPELLTRIGGER_ON_EQUIP || t.spellId[i] == 0) {
                    continue;
                }
                int[] bySchool = onEquipSpellDamageDone.get(t.spellId[i]);
                if (bySchool == null) {
                    continue;
                }
                holy += bySchool[1];
                fire += bySchool[2];
                nature += bySchool[3];
                frost += bySchool[4];
                shadow += bySchool[5];
                arcane += bySchool[6];
            }
        }
        p.updateSpellDamageBonusDone(holy, fire, nature, frost, shadow, arcane);
    }

    /** Test / content hook — register flat school bonus for an ON_EQUIP spell. */
    void registerOnEquipSpellDamageDone(int spellId, int school, int amount) {
        if (spellId == 0 || school < 1 || school > 6) {
            return;
        }
        int[] row = onEquipSpellDamageDone.computeIfAbsent(spellId, id -> new int[7]);
        row[school] = amount;
    }

    /** Aura 99 on ON_EQUIP spell 14052 â€” positive half of UNIT_FIELD_ATTACK_POWER_MODS. */
    private int onEquipAttackPower(Player p) {
        int pos = 0;
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t == null) {
                continue;
            }
            for (int i = 0; i < t.spellId.length; i++) {
                if (t.spellTrigger[i] == ITEM_SPELLTRIGGER_ON_EQUIP
                        && t.spellId[i] == Content.SPELL_ATTACK_POWER_60) {
                    pos += Content.SPELL_ATTACK_POWER_60_AMOUNT;
                }
            }
        }
        return pos;
    }

    /** Player::ApplyItemEquipSpell â€” ITEM_SPELLTRIGGER_ON_EQUIP writes UNIT_FIELD_AURA. */
    private void applyEquippedItemSpells(Player p) {
        Set<Integer> wanted = new LinkedHashSet<>();
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t == null) {
                continue;
            }
            for (int i = 0; i < t.spellId.length; i++) {
                if (t.spellId[i] == 0 || t.spellTrigger[i] != ITEM_SPELLTRIGGER_ON_EQUIP) {
                    continue;
                }
                wanted.add(t.spellId[i]);
            }
        }
        p.syncItemEquipAuras(wanted);
    }

    /**
     * Heal mainhand Item weapon line from template and push UNIT_FIELD attack speed/damage.
     * Cheap enough to call before seal procs so SoR handedness matches the client buff tooltip.
     */
    void syncWeaponAttack(Player p) {
        if (p == null) {
            return;
        }
        healEquippedWeaponLine(p, Player.EQUIPMENT_SLOT_MAINHAND);
        healEquippedWeaponLine(p, Player.EQUIPMENT_SLOT_OFFHAND);
        ItemTemplate main = equippedTemplate(p, Player.EQUIPMENT_SLOT_MAINHAND);
        if (main != null && main.dmgMax[0] > 0f) {
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MINDAMAGE, main.dmgMin[0]);
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXDAMAGE, main.dmgMax[0]);
            p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_BASEATTACKTIME, main.delay > 0 ? main.delay : 2000);
        } else {
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MINDAMAGE, 1.0f);
            p.setFloat(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXDAMAGE, 3.0f);
            p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_BASEATTACKTIME, 2000);
        }
    }

    /**
     * Copy subclass / inventoryType / delay / dmg from template. Normalizes InventoryType to
     * {@link SpellEngine#INVTYPE_2HWEAPON} when subclass is a 2H weapon (client $HND / SoR).
     */
    static void applyWeaponProto(Item it, ItemTemplate t) {
        if (it == null || t == null) {
            return;
        }
        it.itemClass = t.itemClass;
        it.subClass = t.subClass;
        it.inventoryType = t.inventoryType;
        it.delay = t.delay;
        it.dmgMin = t.dmgMin[0];
        it.dmgMax = t.dmgMax[0];
        if (MainhandWeaponStats.isTwoHandSubclass(t.subClass)) {
            it.inventoryType = SpellEngine.INVTYPE_2HWEAPON;
        }
    }

    /**
     * Copy inventoryType / delay / dmg from {@link ItemTemplate} onto the equipped {@link Item}
     * whenever the template has a weapon line. Fixes delay-only fills that left inventoryType as
     * 1H (SoR combat log used the 1H formula while the client buff used Item.dbc 2H).
     */
    private void healEquippedWeaponLine(Player p, int slot) {
        Item it = p.itemAt(0, slot);
        if (it == null) {
            return;
        }
        ItemTemplate t = templates.get(it.entry);
        if (t == null || t.delay <= 0) {
            return;
        }
        applyWeaponProto(it, t);
    }

    private ItemTemplate equippedTemplate(Player p, int slot) {
        Item it = p.itemAt(0, slot);
        if (it == null) {
            return null;
        }
        return templates.get(it.entry);
    }
}
