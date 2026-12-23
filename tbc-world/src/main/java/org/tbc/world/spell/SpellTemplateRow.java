package org.tbc.world.spell;

/** Parsed spell_template row, including per-effect bonus coefficients. */
record SpellTemplateRow(
        int id, int effect, int aura, int school, int mana,
        int minDmg, int maxDmg, float range,
        int castMs, int gcdMs, int recoveryMs, int durationMs,
        int effect2, int aura2, int min2, int max2,
        int effect3, int aura3, int min3, int max3,
        int procFlag, int triggerSpell,
        int misc1, int misc2, int misc3,
        int amp1, int amp2, int amp3, int powerType,
        float coefficient1, float coefficient2, float coefficient3,
        float apCoefficient1, float apCoefficient2, float apCoefficient3,
        int maxLevel, int spellLevel, int equippedItemClass) {
}
