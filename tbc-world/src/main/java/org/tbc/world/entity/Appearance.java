package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * What a unit looks like: the model of a shapeshift or a transformation instead of its own, and its size.
 *
 * <p>Changes when: something else can change the model or the size of a unit.
 */
public final class Appearance {
    private final Unit unit;

    Appearance(Unit unit) {
        this.unit = unit;
    }

    /** SPELL_AURA_MOD_SCALE (61) total amount for HandleAuraModScale. */
    private int scaleMod;
    /** SPELL_AURA_MOD_SCALE_2 (239) total amount for HandleAuraModScale. */
    private int scale2Mod;
    private int formModel;

    /** CMaNGOS SPELL_AURA_MOD_SCALE apply/unapply → refresh OBJECT_FIELD_SCALE_X. */
    public void applyScaleMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        scaleMod += apply ? amount : -amount;
        refreshObjectScale();
    }

    /** CMaNGOS SPELL_AURA_MOD_SCALE_2 apply/unapply → refresh OBJECT_FIELD_SCALE_X. */
    public void applyScale2Mod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        scale2Mod += apply ? amount : -amount;
        refreshObjectScale();
    }

    /**
     * CMaNGOS HandleAuraModScale:
     * max(0.1, (100+MOD_SCALE)/100 * (100+MOD_SCALE_2)/100).
     */
    private void refreshObjectScale() {
        float scale = Math.max(0.1f, (100f + scaleMod) / 100f * (100f + scale2Mod) / 100f);
        unit.setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, scale);
    }

    /**
     * CMaNGOS HandleAuraTransform / RestoreDisplayId — set DISPLAYID; on remove restore
     * {@link UpdateFields#UNIT_FIELD_NATIVEDISPLAYID} (stacked transform reapply later).
     */
    public void applyTransform(int displayId, boolean apply) {
        if (apply) {
            if (displayId == 0) {
                return;
            }
            unit.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, displayId);
            return;
        }
        ownShape();
    }

    /** The model of a druid form or Ghost Wolf; 0 is the own body. */
    public void showForm(int model) {
        formModel = model;
        ownShape();
    }

    /** Whether it looks like an animal, a tree or a moonkin. */
    public boolean showsForm() {
        return formModel != 0;
    }

    /** RestoreDisplayId: what the unit looks like without a transform. */
    private void ownShape() {
        unit.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, formModel != 0 ? formModel : unit.getInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID));
    }
}
