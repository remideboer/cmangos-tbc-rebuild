package org.tbc.world.spell;

import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SkillRanks;
import org.tbc.world.content.SpellBook;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.effects.LearningEffects;

/** Spells that a quest, a recipe or a trainer's spell teaches. CMaNGOS Spell::EffectLearnSpell, Player::learnSpell. */
public final class Learning {
    /** SPELL_ID_GENERIC_LEARN: a recipe casts this, and names what it teaches in its second spell. */
    public static final int FROM_ITEM = 483;
    /** SpellDefines.h: the player knows it already. */
    public static final int SPELL_FAILED_SPELL_LEARNED = 0x65;

    private Learning() {
    }

    /** The spell goes into the book, the client hears about it, and what belongs to it comes along. */
    public static void teach(SpellEngine e, Unit target, int spell) {
        if (!(target instanceof Player p) || spell <= 0 || p.spells.contains(spell)) {
            return;
        }
        SkillLineAbility catalog = e.wiring().skillLineAbilities();
        LearningEffects.learnSpell(e, p, spell);
        if (p.session != null) {
            SpellBook.sendLearned(p, catalog, spell, p.session::send);
        }
        SkillRanks.grant(p, catalog, spell, p.session == null ? null : p.session::send);
        e.rules.learnsWith.of(spell).forEach(also -> teach(e, p, also));
    }

    /** What a recipe teaches; 0 for any other item or spell. */
    public static int recipe(ItemTemplate item, int spell) {
        return spell == FROM_ITEM ? item.spellId[1] : 0;
    }
}
